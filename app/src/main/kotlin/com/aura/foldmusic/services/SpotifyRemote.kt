package com.aura.foldmusic.services

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import com.aura.foldmusic.TroubleLog
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.AuthenticationFailedException
import com.spotify.android.appremote.api.error.CouldNotFindSpotifyApp
import com.spotify.android.appremote.api.error.NotLoggedInException
import com.spotify.android.appremote.api.error.OfflineModeException
import com.spotify.android.appremote.api.error.UserNotAuthorizedException
import com.spotify.protocol.client.CallResult
import com.spotify.protocol.types.Repeat
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** What stands between Aura and Spotify's remote control, in words for the user. */
enum class RemoteProblem(val words: String) {
    LOG_IN_AGAIN("Log in to Spotify once more in Aura's settings, so Aura may like and queue songs."),
    REGISTER("Spotify doesn't know this app yet. Aura's settings show the one step that is missing."),
    SPOTIFY_LOGGED_OUT("Log in to the Spotify app first."),
    OFFLINE("Spotify is in offline mode."),
    NOT_INSTALLED("Spotify isn't installed."),
    SILENT("Spotify isn't answering. Open it once, then try again.")
}

/**
 * Spotify's own remote control. It only gives orders: what is playing, its cover and where the song is are heard from
 * the phone's media sessions ([AuraMediaListenerService]), which keep working when this doesn't.
 */
internal interface SpotifyRemote {
    /** Why the last order couldn't be given; null when it was, even if Spotify never answered it. */
    val problem: RemoteProblem?

    suspend fun queue(uri: String): Boolean
    /** Null when Spotify doesn't say. */
    suspend fun isLiked(uri: String): Boolean?
    suspend fun like(uri: String, on: Boolean): Boolean
    /** Plays a song, or a playlist or album from the song at [index]. */
    suspend fun play(uri: String, index: Int?, shuffle: Boolean): Boolean
    suspend fun shuffle(on: Boolean): Boolean
    /** Starts the list again when it has ended. */
    suspend fun repeat(on: Boolean): Boolean
    suspend fun resume(): Boolean
    /** Whether Spotify lets Aura in at all. */
    suspend fun reach(): Boolean

    /** Aura is on the screen, so a connection may stay open. Otherwise it closes a moment after the last order. */
    fun stay(on: Boolean)
    /** Forgets earlier refusals, after something was changed on Spotify's side. */
    fun tryAgain()
}

/** How Spotify's site knows this copy of Aura: the SHA-1 of the key it was signed with. */
fun fingerprint(context: Context): String = runCatching {
    val signer = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo!!.apkContentsSigners.first()
    MessageDigest.getInstance("SHA-1").digest(signer.toByteArray()).joinToString(":") { "%02X".format(it) }
}.getOrDefault("")

/** Connects when there is something to ask, and never lets Spotify open a window for it. */
internal class AppRemote(private val context: Context, private val clientId: () -> String) : SpotifyRemote {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + TroubleLog.catcher)
    private val connecting = Mutex()
    private var remote: SpotifyAppRemote? = null
    private var restUntil = 0L
    private var stays = false
    private var closing: Job? = null

    override var problem: RemoteProblem? = null
        private set

    override suspend fun queue(uri: String) = ask { it.playerApi.queue(uri) } != null

    override suspend fun isLiked(uri: String) = ask { it.userApi.getLibraryState(uri) }?.isAdded

    override suspend fun like(uri: String, on: Boolean) = ask { if (on) it.userApi.addToLibrary(uri) else it.userApi.removeFromLibrary(uri) } != null

    override suspend fun play(uri: String, index: Int?, shuffle: Boolean): Boolean {
        // Spotify may refuse to shuffle as long as nothing is on that can be shuffled. That is no reason not to play:
        // it is asked once more when the list has started.
        val mixed = !shuffle || shuffle(true)
        val started = ask { if (index == null) it.playerApi.play(uri) else it.playerApi.skipToIndex(uri, index) } != null
        if (started && !mixed) scope.launch { delay(900); shuffle(true) }
        return started
    }

    override suspend fun shuffle(on: Boolean) = ask(1_500) { it.playerApi.setShuffle(on) } != null

    override suspend fun repeat(on: Boolean) = ask(1_500) { it.playerApi.setRepeat(if (on) Repeat.ALL else Repeat.OFF) } != null

    override suspend fun resume() = ask { it.playerApi.resume() } != null

    override suspend fun reach() = connected() != null

    override fun stay(on: Boolean) {
        stays = on
        if (!on) closeSoon()
    }

    override fun tryAgain() {
        restUntil = 0L
        problem = null
    }

    private fun closeSoon() {
        closing?.cancel()
        closing = scope.launch {
            delay(5_000)
            if (!stays) remote?.let { SpotifyAppRemote.disconnect(it) }.also { remote = null }
        }
    }

    private suspend fun <T : Any> ask(ms: Long = 4_000, order: (SpotifyAppRemote) -> CallResult<T>): T? {
        val to = connected() ?: return null
        problem = null
        val answer = withTimeoutOrNull(ms) {
            suspendCancellableCoroutine<T?> { waiting ->
                fun refused() { problem = RemoteProblem.SILENT; if (waiting.isActive) waiting.resume(null) }
                runCatching { order(to).setResultCallback { if (waiting.isActive) waiting.resume(it) }.setErrorCallback { refused() } }.onFailure { refused() }
            }
        }
        if (!stays) closeSoon()
        return answer
    }

    /** One connection at a time. Spotify may never call back, so there is an end to the waiting, and a rest after a no. */
    private suspend fun connected(): SpotifyAppRemote? = connecting.withLock {
        remote?.takeIf { it.isConnected }?.let { return it }
        if (SystemClock.elapsedRealtime() < restUntil) return null
        val params = ConnectionParams.Builder(clientId()).setRedirectUri(SpotifyLibrary.REDIRECT_URI).showAuthView(false).build()
        var why: RemoteProblem? = RemoteProblem.SILENT
        val made = withTimeoutOrNull(6_000) {
            suspendCancellableCoroutine<SpotifyAppRemote?> { waiting ->
                SpotifyAppRemote.connect(context, params, object : Connector.ConnectionListener {
                    override fun onConnected(it: SpotifyAppRemote) = if (waiting.isActive) waiting.resume(it) else SpotifyAppRemote.disconnect(it)
                    override fun onFailure(e: Throwable) {
                        why = problemOf(e)
                        remote = null // also called when a connection that worked is lost
                        if (waiting.isActive) waiting.resume(null)
                    }
                })
            }
        }
        remote = made
        problem = if (made == null) why else null
        // Every play waits for this first, so one that got no answer isn't asked again right away
        if (made == null) restUntil = SystemClock.elapsedRealtime() + if (why == RemoteProblem.REGISTER) 10 * 60_000L else 90_000L
        made
    }

    private fun problemOf(e: Throwable) = when (e) {
        is UserNotAuthorizedException, is AuthenticationFailedException -> RemoteProblem.REGISTER
        is NotLoggedInException -> RemoteProblem.SPOTIFY_LOGGED_OUT
        is OfflineModeException -> RemoteProblem.OFFLINE
        is CouldNotFindSpotifyApp -> RemoteProblem.NOT_INSTALLED
        else -> RemoteProblem.SILENT
    }
}
