package com.aura.foldmusic.services

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.browse.MediaBrowser
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.service.media.MediaBrowserService
import android.util.Base64
import com.aura.foldmusic.R
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.models.Track
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull

/** A playlist, album, artist or "Liked Songs" that can be opened and played. */
@Serializable
data class LibraryCollection(
    val id: String,
    val uri: String,
    val title: String,
    val subtitle: String = "",
    val artworkUrl: String? = null,
    val trackCount: Int = 0
)

@Serializable
data class LibraryTrack(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Double,
    val artworkUrl: String? = null,
    val addedAt: String = "",
    val explicit: Boolean = false,
    /** The first artist only, for grouping songs whose [artist] also names guests. */
    val mainArtist: String = artist,
    /** Where Spotify has it in its playlist or album, counting from 0; -1 when that isn't known. */
    val place: Int = -1
) {
    fun asTrack() = Track(id = uri, title = title, artist = artist, album = album, duration = duration, remoteArtworkUrl = artworkUrl, uri = uri)
}

/** What Spotify has for some [words]: ten of each at most. With [failed] it couldn't be asked. */
data class Found(
    val words: String, val songs: List<LibraryTrack> = emptyList(), val artists: List<LibraryCollection> = emptyList(),
    val albums: List<LibraryCollection> = emptyList(), val playlists: List<LibraryCollection> = emptyList(), val failed: Boolean = false
) {
    val isEmpty: Boolean get() = songs.isEmpty() && artists.isEmpty() && albums.isEmpty() && playlists.isEmpty()
}

data class SpotifyLibraryState(
    val clientId: String = "",
    val isLoggedIn: Boolean = false,
    val userName: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val playlists: List<LibraryCollection> = emptyList(),
    val albums: List<LibraryCollection> = emptyList(),
    val artists: List<LibraryCollection> = emptyList(),
    /** Songs per collection uri; "liked" holds Liked Songs. */
    val tracks: Map<String, List<LibraryTrack>> = emptyMap(),
    /** Albums per artist uri, filled by [SpotifyLibrary.loadArtistAlbums]. */
    val artistAlbums: Map<String, List<LibraryCollection>> = emptyMap(),
    /** The last search, and what was opened without being in your library, by its address. */
    val found: Found? = null,
    val visited: Map<String, LibraryCollection> = emptyMap(),
    /** Collections whose songs are still arriving. */
    val loading: Set<String> = emptySet(),
    /** Why a collection could not be read, in words for the user. */
    val notes: Map<String, String> = emptyMap(),
    /** How the last pick was started, or why it wasn't; shown in settings. */
    val lastStart: String? = null,
    /** What keeps Aura from liking and queueing songs, as far as is known. */
    val remoteProblem: RemoteProblem? = null
) {
    /** A playlist, album or artist Aura has seen, by its address. */
    fun find(uri: String): LibraryCollection? = visited[uri] ?: (playlists.asSequence() + albums + artists + artistAlbums.values.asSequence().flatten()).firstOrNull { it.uri == uri }
}

/** The Spotify app on this phone, as far as Android lets another app hear and steer it. */
interface SpotifyOnPhone {
    data class Heard(val song: String, val atMs: Long, val playing: Boolean, val onThisPhone: Boolean = true)

    /** What Spotify is doing now; null when it isn't running. */
    fun heard(): Heard?
    /** Passes a request on. True only means it was delivered: Spotify is free to ignore it. */
    fun ask(uri: String, asItem: Boolean): Boolean
    fun hushOthers()
}

/** Whether Spotify has really moved to something new since [before]. */
internal fun hasSwitched(before: SpotifyOnPhone.Heard?, now: SpotifyOnPhone.Heard?): Boolean = when {
    now == null || !now.playing -> false
    before == null || now.song != before.song -> true
    now.atMs < before.atMs - 1_500 -> true // the same song, from the top
    else -> !before.playing && now.atMs < 5_000
}

/** Login helpers without any Android or network code, so they can be tested on their own. */
internal object SpotifyAuth {
    const val REMOTE = "app-remote-control"
    const val SCOPES = "playlist-read-private playlist-read-collaborative user-library-read user-follow-read " +
        "user-read-private user-read-playback-state user-modify-playback-state $REMOTE"

    sealed interface Redirect {
        data class Code(val code: String) : Redirect
        data class Failed(val message: String) : Redirect
    }

    fun looksLikeClientId(id: String) = Regex("[0-9a-fA-F]{32}").matches(id)

    fun randomText(bytes: Int = 48): String = encode(ByteArray(bytes).also { SecureRandom().nextBytes(it) })

    fun challenge(verifier: String): String =
        encode(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    private fun encode(b: ByteArray) = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    fun form(vararg fields: Pair<String, String>) = fields.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }

    fun loginUrl(clientId: String, state: String, verifier: String) = "https://accounts.spotify.com/authorize?" + form(
        "client_id" to clientId,
        "response_type" to "code",
        "redirect_uri" to SpotifyLibrary.REDIRECT_URI,
        "state" to state,
        "scope" to SCOPES,
        "code_challenge_method" to "S256",
        "code_challenge" to challenge(verifier)
    )

    fun readRedirect(code: String?, state: String?, error: String?, expectedState: String?): Redirect = when {
        expectedState == null -> Redirect.Failed("That login page had expired. Tap Log in to start again.")
        state != expectedState -> Redirect.Failed("That login didn't match the one Aura started. Tap Log in to try again.")
        error == "access_denied" -> Redirect.Failed("Login was cancelled.")
        error != null || code.isNullOrBlank() -> Redirect.Failed("Spotify didn't finish the login. Tap Log in to try again.")
        else -> Redirect.Code(code)
    }
}

/** Reads Spotify's replies. Anything missing or null is skipped rather than failing the whole page. */
internal object SpotifyJson {
    class Page<T>(val items: List<T>, val received: Int, val total: Int, val hasMore: Boolean, val after: String? = null)

    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun parse(text: String): JsonObject? = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()

    fun JsonElement?.obj(key: String) = (this as? JsonObject)?.get(key) as? JsonObject
    fun JsonElement?.arr(key: String): List<JsonElement> = ((this as? JsonObject)?.get(key) as? JsonArray).orEmpty()
    fun JsonElement?.str(key: String) = ((this as? JsonObject)?.get(key) as? JsonPrimitive)?.contentOrNull
    fun JsonElement?.int(key: String) = str(key)?.toDoubleOrNull()?.toInt() ?: 0
    fun JsonElement?.bool(key: String) = str(key) == "true"

    /** The picture closest to 300 px wide: sharp in a grid, small enough to load quickly. */
    fun picture(o: JsonElement?): String? {
        val all = o.arr("images").filter { it.str("url") != null }
        return (all.filter { it.int("width") > 0 }.minByOrNull { abs(it.int("width") - 300) } ?: all.firstOrNull())
            .str("url")?.takeIf { it.startsWith("https://") }
    }

    private fun names(o: JsonElement?) = o.arr("artists").mapNotNull { it.str("name")?.takeIf(String::isNotBlank) }.joinToString(", ")

    fun track(o: JsonElement?, addedAt: String = "", album: LibraryCollection? = null, place: Int = -1): LibraryTrack? {
        val uri = o.str("uri") ?: return null
        val title = o.str("name")?.takeIf { it.isNotBlank() } ?: return null
        val isEpisode = o.str("type") == "episode"
        return LibraryTrack(
            id = o.str("id") ?: uri,
            uri = uri,
            title = title,
            artist = if (isEpisode) o.obj("show").str("name").orEmpty() else names(o),
            album = if (isEpisode) "Podcast" else o.obj("album").str("name") ?: album?.title.orEmpty(),
            duration = o.int("duration_ms") / 1000.0,
            artworkUrl = picture(o.obj("album")) ?: picture(o) ?: picture(o.obj("show")) ?: album?.artworkUrl,
            addedAt = addedAt.take(10),
            explicit = o.bool("explicit"),
            mainArtist = if (isEpisode) o.obj("show").str("name").orEmpty() else o.arr("artists").firstNotNullOfOrNull { it.str("name") }.orEmpty(),
            place = place
        )
    }

    /** Playlist entries hold the song in `item` (new name) or `track` (old name and Liked Songs). */
    fun savedTracks(page: JsonObject, from: Int = 0) = page(page) { e, i -> track(e.obj("item") ?: e.obj("track"), e.str("added_at").orEmpty(), place = from + i) }

    fun albumTracks(page: JsonObject, album: LibraryCollection?, from: Int = 0) = page(page) { e, i -> track(e, album = album, place = from + i) }

    fun playlist(o: JsonElement?): LibraryCollection? {
        val uri = o.str("uri") ?: return null
        return LibraryCollection(
            id = o.str("id") ?: return null,
            uri = uri,
            title = o.str("name")?.takeIf { it.isNotBlank() } ?: "Untitled playlist",
            subtitle = o.obj("owner").str("display_name").orEmpty(),
            artworkUrl = picture(o),
            trackCount = (o.obj("items") ?: o.obj("tracks")).int("total")
        )
    }

    fun playlists(page: JsonObject) = page(page) { e, _ -> playlist(e) }
    fun snapshots(page: JsonObject): Map<String, String> =
        page.arr("items").mapNotNull { p -> p.str("uri")?.let { u -> p.str("snapshot_id")?.let { u to it } } }.toMap()

    fun album(o: JsonElement?): LibraryCollection? = LibraryCollection(
        id = o.str("id") ?: return null,
        uri = o.str("uri") ?: return null,
        title = o.str("name").orEmpty(),
        subtitle = names(o),
        artworkUrl = picture(o),
        trackCount = o.int("total_tracks")
    )

    fun savedAlbums(page: JsonObject) = page(page) { e, _ -> album(e.obj("album")) }
    fun artistAlbums(page: JsonObject) = page(page) { e, _ -> album(e) }

    private fun artist(o: JsonElement?) = LibraryCollection(o.str("id") ?: "", o.str("uri") ?: "", o.str("name").orEmpty(), artworkUrl = picture(o)).takeIf { it.id.isNotEmpty() && it.uri.isNotEmpty() }

    fun artists(reply: JsonObject): Page<LibraryCollection> {
        val a = reply.obj("artists") ?: return Page(emptyList(), 0, 0, false)
        val items = a.arr("items").mapNotNull(::artist)
        val after = a.obj("cursors").str("after")
        return Page(items, a.arr("items").size, a.int("total"), after != null && a.str("next") != null, after)
    }

    /** The answer to a search; Spotify leaves gaps in it where something may not be shown. */
    fun found(words: String, reply: JsonObject) = Found(
        words, reply.obj("tracks").arr("items").mapNotNull { track(it) }, reply.obj("artists").arr("items").mapNotNull(::artist),
        reply.obj("albums").arr("items").mapNotNull(::album), reply.obj("playlists").arr("items").mapNotNull(::playlist)
    )

    private fun <T : Any> page(o: JsonObject, read: (JsonElement, Int) -> T?): Page<T> {
        val raw = o.arr("items")
        return Page(raw.mapIndexedNotNull { i, e -> read(e, i) }, raw.size, o.int("total"), o.str("next") != null && raw.isNotEmpty())
    }

    /**
     * This phone among the user's Spotify devices, or null when Spotify isn't running here. A phone that folds open
     * may call itself a tablet. [playingHere] means the active device can only be this one, whatever its name.
     */
    fun phoneDevice(reply: JsonObject, phoneNames: List<String>, playingHere: Boolean = false): String? {
        val all = reply.arr("devices").filter { !it.bool("is_restricted") && it.str("id") != null }
        val handheld = all.filter { d -> listOf("smartphone", "tablet").any { d.str("type").equals(it, true) } }
        fun plain(s: String?) = s.orEmpty().lowercase().filter(Char::isLetterOrDigit)
        val names = phoneNames.map(::plain).filter { it.length > 2 }
        return (handheld.firstOrNull { plain(it.str("name")) in names }
            ?: all.firstOrNull { playingHere && it.bool("is_active") }
            ?: handheld.firstOrNull { it.bool("is_active") }
            ?: handheld.singleOrNull()).str("id")
    }
}

class SpotifyReply(val status: Int, val body: String, val retryAfter: Int? = null)

fun interface SpotifyHttp {
    @Throws(IOException::class)
    fun send(method: String, url: String, headers: Map<String, String>, body: String?): SpotifyReply
}

private val urlHttp = SpotifyHttp { method, url, headers, body ->
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 8000
        c.readTimeout = 12000
        c.instanceFollowRedirects = false // never carry the login token to another address
        c.requestMethod = method
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (method != "GET") {
            val bytes = body.orEmpty().toByteArray()
            c.doOutput = true
            c.setFixedLengthStreamingMode(bytes.size)
            c.outputStream.use { it.write(bytes) }
        }
        val status = c.responseCode
        val text = (if (status < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
        SpotifyReply(status, text, c.getHeaderField("Retry-After")?.trim()?.toIntOrNull())
    } finally {
        c.disconnect()
    }
}

internal class SpotifyProblem(message: String, val status: Int = 0) : Exception(message)

/** Small files the phone never backs up, encrypted with a key that never leaves the phone's secure hardware. */
internal open class SecretFiles(private val dir: File) {
    protected open fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }

    fun write(name: String, text: String) {
        val cipher = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(text.toByteArray())
        replace(File(dir, name), Base64.encodeToString(sealed, Base64.NO_WRAP))
    }

    fun read(name: String): String? = runCatching {
        val file = File(dir, name)
        if (!file.exists()) return null
        val sealed = Base64.decode(file.readText(), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 0, 12)) }
        String(cipher.doFinal(sealed, 12, sealed.size - 12))
    }.getOrNull()

    fun delete(name: String) = File(dir, name).delete()

    private companion object {
        const val ALIAS = "aura_spotify_login"
        const val MODE = "AES/GCM/NoPadding"
    }
}

/** Writes beside the old file first, so a crash half way never leaves a broken one. */
private fun replace(file: File, text: String) {
    file.parentFile?.mkdirs()
    val next = File(file.path + ".new")
    next.writeText(text)
    if (!next.renameTo(file)) {
        file.delete()
        next.renameTo(file)
    }
}

/** The user's own Spotify library, read with their login. */
class SpotifyLibrary internal constructor(private val context: Context, private val http: SpotifyHttp, testSecrets: SecretFiles?) {
    constructor(context: Context) : this(context, urlHttp, null)

    companion object {
        const val REDIRECT_URI = "aura-fold-music://spotify-login"
        const val LIKED = "liked"

        private const val API = "https://api.spotify.com/v1"
        private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
        internal const val SESSION = "session"
        internal const val PENDING = "pending"
        private const val MAX_TRACKS = 5000
        private const val MAX_COLLECTIONS = 1000
    }

    @Serializable
    internal data class Session(val clientId: String, val access: String, val refresh: String, val expiresAt: Long, val scopes: String = "") {
        /** Logins from before 4.0 didn't ask for this. */
        val mayControl get() = SpotifyAuth.REMOTE in scopes
        val missing get() = if (mayControl) null else RemoteProblem.LOG_IN_AGAIN
    }

    @Serializable
    internal data class Pending(val clientId: String, val state: String, val verifier: String)

    @Serializable
    private data class Shelf(
        val userId: String = "",
        val userName: String = "",
        val playlists: List<LibraryCollection> = emptyList(),
        val albums: List<LibraryCollection> = emptyList(),
        val artists: List<LibraryCollection> = emptyList()
    )

    /** [version] is Spotify's own change marker for a playlist; [complete] is false when loading was cut short. */
    @Serializable
    private data class SavedTracks(val uri: String, val version: String = "", val complete: Boolean = false, val tracks: List<LibraryTrack> = emptyList())

    private val _state = MutableStateFlow(SpotifyLibraryState())
    val state: StateFlow<SpotifyLibraryState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + com.aura.foldmusic.TroubleLog.catcher)
    private val prefs = context.getSharedPreferences("aura_spotify", Context.MODE_PRIVATE)
    private val dir = File(context.noBackupFilesDir, "spotify")
    private val secrets = testSecrets ?: SecretFiles(dir)
    private val json = SpotifyJson.json

    @Volatile private var session: Session? = null
    /** Goes up on every login and logout, so answers to older requests are thrown away. */
    @Volatile private var epoch = 0
    private val tokenLock = Mutex()
    private val lines = Semaphore(2)
    private var userId = ""
    private val versions = ConcurrentHashMap<String, String>()
    private val fresh = ConcurrentHashMap.newKeySet<String>()
    private val jobs = HashMap<String, Job>()
    @Volatile private var quotaUntil = 0L
    private var refreshedAt = 0L

    /** Everything that needs the saved login waits for this. */
    private val opening: Job

    init {
        _state.update { it.copy(clientId = prefs.getString("client_id", "").orEmpty().ifEmpty { context.getString(R.string.spotify_client_id) }, isLoggedIn = prefs.getBoolean("logged_in", false)) }
        opening = scope.launch {
            val saved = withContext(Dispatchers.IO) { secrets.read(SESSION)?.let { runCatching { json.decodeFromString<Session>(it) }.getOrNull() } }
            val shelf = withContext(Dispatchers.IO) { readJson<Shelf>(File(dir, "library.json")) } ?: Shelf()
            if (epoch != 0) return@launch // a login finished first
            session = saved
            userId = shelf.userId
            prefs.edit().putBoolean("logged_in", saved != null).apply()
            _state.update {
                if (saved == null) it.copy(isLoggedIn = false)
                else it.copy(isLoggedIn = true, remoteProblem = saved.missing, userName = shelf.userName, playlists = shelf.playlists, albums = shelf.albums, artists = shelf.artists)
            }
        }
    }

    // ---- Login -----------------------------------------------------------------------------------------------------

    private fun keepClientId(id: String) {
        prefs.edit().putString("client_id", id).apply()
        _state.update { it.copy(clientId = id, error = null) }
    }

    /** From a backup: saves you the setup, unless Aura knows one already. */
    internal fun restoreClientId(id: String) { if (_state.value.clientId.isEmpty() && SpotifyAuth.looksLikeClientId(id)) keepClientId(id) }

    /** Saves the Client ID and opens Spotify's login page. */
    fun logIn(clientId: String) {
        val id = clientId.trim()
        if (!SpotifyAuth.looksLikeClientId(id)) {
            _state.update { it.copy(error = "That doesn't look like a Client ID. It's 32 letters and numbers, from your app's page on Spotify's developer site.") }
            return
        }
        keepClientId(id)
        scope.launch {
            val pending = Pending(id, SpotifyAuth.randomText(24), SpotifyAuth.randomText())
            val opened = runCatching {
                // Saved first: Android may close Aura while the browser is in front
                withContext(Dispatchers.IO) { secrets.write(PENDING, json.encodeToString(Pending.serializer(), pending)) }
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(SpotifyAuth.loginUrl(id, pending.state, pending.verifier)))
                        .addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.isSuccess
            if (!opened) _state.update { it.copy(error = "Couldn't open a web browser for Spotify's login page.") }
        }
    }

    /** Finishes login; returns true when [uri] was ours. */
    fun handleRedirect(uri: Uri?): Boolean {
        val ours = Uri.parse(REDIRECT_URI)
        if (uri == null || !uri.isHierarchical || uri.scheme != ours.scheme || uri.host != ours.host) return false
        scope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                opening.join()
                val pending = withContext(Dispatchers.IO) { secrets.read(PENDING)?.let { runCatching { json.decodeFromString<Pending>(it) }.getOrNull() } }
                val result = SpotifyAuth.readRedirect(uri.getQueryParameter("code"), uri.getQueryParameter("state"), uri.getQueryParameter("error"), pending?.state)
                if (result is SpotifyAuth.Redirect.Failed || pending == null) {
                    // Android can deliver the same link twice; an old one must not disturb a working login
                    if (pending == null && session != null) return@launch
                    throw SpotifyProblem((result as? SpotifyAuth.Redirect.Failed)?.message ?: "Tap Log in to try again.")
                }
                withContext(Dispatchers.IO) { secrets.delete(PENDING) } // one use only
                val reply = send(
                    "POST", TOKEN_URL, mapOf("Content-Type" to "application/x-www-form-urlencoded"),
                    SpotifyAuth.form(
                        "grant_type" to "authorization_code", "code" to (result as SpotifyAuth.Redirect.Code).code,
                        "redirect_uri" to REDIRECT_URI, "client_id" to pending.clientId, "code_verifier" to pending.verifier
                    )
                )
                val next = readTokens(reply, pending.clientId, null, SpotifyAuth.SCOPES)
                    ?: throw SpotifyProblem("Spotify didn't accept the login. Check the Client ID and the redirect address, then try again.")
                forget()
                remote.tryAgain()
                saveSession(next)
                _state.update { SpotifyLibraryState(clientId = pending.clientId, isLoggedIn = true, remoteProblem = next.missing) }
                refresh()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = words(e)) }
            } finally {
                if (jobs["refresh"]?.isActive != true) _state.update { it.copy(isLoading = false) }
            }
        }
        return true
    }

    fun logOut() = endSession(null)

    private fun endSession(message: String?) {
        forget()
        secrets.delete(SESSION)
        prefs.edit().putBoolean("logged_in", false).apply()
        _state.update { SpotifyLibraryState(clientId = it.clientId, error = message) }
    }

    /** Drops everything that belongs to the current account. */
    private fun forget() {
        epoch++
        session = null
        userId = ""
        quotaUntil = 0L
        refreshedAt = 0L
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        versions.clear()
        fresh.clear()
        dir.listFiles()?.filter { it.name.endsWith(".json") }?.forEach { it.delete() }
    }

    private suspend fun saveSession(s: Session) {
        session = s
        prefs.edit().putBoolean("logged_in", true).apply()
        withContext(Dispatchers.IO) {
            fun write() = secrets.write(SESSION, json.encodeToString(Session.serializer(), s))
            runCatching { write() }.recoverCatching { write() }.onFailure { TroubleLog.note(it) } // a second try before giving up
        }
        if (session == null) secrets.delete(SESSION) // logged out while saving
    }

    private fun readTokens(reply: SpotifyReply, clientId: String, oldRefresh: String?, oldScopes: String): Session? = with(SpotifyJson) {
        if (reply.status != 200) return null
        val o = parse(reply.body)
        val access = o.str("access_token") ?: return null
        val refresh = o.str("refresh_token") ?: oldRefresh ?: return null
        Session(clientId, access, refresh, System.currentTimeMillis() + o.int("expires_in").coerceAtLeast(60) * 1000L, o.str("scope") ?: oldScopes)
    }

    /** A token that still works. [rejected] is one Spotify just refused. Callers queue here, so only one asks for a new token. */
    private suspend fun token(rejected: String? = null): String = tokenLock.withLock {
        val s = session ?: throw SpotifyProblem("Log in to Spotify first.")
        if (s.access != rejected && s.expiresAt - System.currentTimeMillis() > 60_000) return s.access
        val at = epoch
        // Once asked, the answer is taken in whatever happens to the one who asked (a second tap, a closed page): Spotify
        // may already have dropped the old login, and losing the new one logs you out and empties the library
        withContext(NonCancellable) {
            val reply = send(
                "POST", TOKEN_URL, mapOf("Content-Type" to "application/x-www-form-urlencoded"),
                SpotifyAuth.form("grant_type" to "refresh_token", "refresh_token" to s.refresh, "client_id" to s.clientId)
            )
            if (at != epoch) throw CancellationException("Logged out")
            val next = readTokens(reply, s.clientId, s.refresh, s.scopes)
            if (next == null) {
                if (reply.status in 400..401) {
                    val message = "Your Spotify login ran out. Log in again to see your library."
                    scope.launch { if (at == epoch) endSession(message) }
                    throw SpotifyProblem(message, 401)
                }
                throw SpotifyProblem("Spotify isn't answering right now. Try again in a minute.", reply.status)
            }
            saveSession(next)
            next.access
        }
    }

    // ---- Requests --------------------------------------------------------------------------------------------------

    private suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): SpotifyReply = withContext(Dispatchers.IO) {
        try {
            http.send(method, url, headers, body)
        } catch (e: IOException) {
            throw SpotifyProblem("Can't reach Spotify. Check your internet connection.")
        }
    }

    private suspend fun api(path: String, method: String = "GET", body: JsonObject? = null): JsonObject? = lines.withPermit { request(path, method, body) }

    private suspend fun request(path: String, method: String, body: JsonObject?): JsonObject? {
        val at = epoch
        var refused: String? = null
        var waits = 0
        while (true) {
            val wait = (quotaUntil - System.currentTimeMillis()) / 1000
            if (wait > 0) throw SpotifyProblem("Spotify's limit for your app is used up. It opens again in ${duration(wait)}. Songs you've already loaded still work.", 429)
            val token = token(refused)
            val headers = buildMap {
                put("Authorization", "Bearer $token")
                if (method != "GET") put("Content-Type", "application/json")
            }
            val reply = send(method, API + path, headers, body?.toString())
            if (at != epoch) throw CancellationException("Logged out")
            when (reply.status) {
                in 200..299 -> return SpotifyJson.parse(reply.body)
                401 -> {
                    if (refused != null) throw SpotifyProblem("Spotify wants you to log in again.", 401)
                    refused = token
                }
                429 -> {
                    val pause = (reply.retryAfter ?: 2).coerceAtLeast(1)
                    val quota = with(SpotifyJson) { parse(reply.body).obj("error").str("reason") } == "QUOTA_EXCEEDED"
                    if (quota) quotaUntil = System.currentTimeMillis() + (reply.retryAfter ?: 3600) * 1000L
                    else if (++waits > 3 || pause > 20) throw SpotifyProblem("Spotify asked Aura to slow down. Try again in ${duration(pause.toLong())}.", 429)
                    else delay(pause * 1000L)
                }
                403 -> throw SpotifyProblem(
                    "Spotify said no. The account that made the Client ID needs Spotify Premium, and any other account has to be added under User Management on Spotify's developer site.", 403
                )
                404 -> throw SpotifyProblem("Spotify couldn't find that.", 404)
                else -> throw SpotifyProblem("Spotify isn't answering right now. Try again in a minute.", reply.status)
            }
        }
    }

    private fun duration(seconds: Long) = when {
        seconds <= 1 -> "a second"
        seconds < 90 -> "$seconds seconds"
        seconds < 5400 -> "${(seconds + 59) / 60} minutes"
        else -> "${(seconds + 3599) / 3600} hours"
    }

    private fun words(e: Exception) = (e as? SpotifyProblem)?.message ?: "Something went wrong with Spotify. Try again."

    /** Runs [work] unless the same job is already running. */
    private fun once(name: String, work: suspend () -> Unit) {
        if (jobs[name]?.isActive == true) return
        jobs[name] = scope.launch {
            opening.join()
            if (session != null) work()
        }
    }

    // ---- Library ---------------------------------------------------------------------------------------------------

    /** Refreshes unless that already happened a few minutes ago, to stay well inside Spotify's request limits. */
    fun refreshIfOld() {
        if (refreshedAt == 0L || SystemClock.elapsedRealtime() - refreshedAt > 10 * 60_000L) refresh()
    }

    fun refresh() = once("refresh") {
        val at = epoch
        _state.update { it.copy(isLoading = true, error = null) }
        fresh.clear()
        val problems = ArrayList<Exception>()
        suspend fun part(work: suspend () -> Unit) {
            // One part failing (say, artists) shouldn't hide the others
            if (problems.any { (it as? SpotifyProblem)?.status in setOf(0, 401, 429) }) return
            try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) { problems += e }
        }
        try {
            part {
                val me = api("/me")
                with(SpotifyJson) {
                    userId = me.str("id").orEmpty()
                    _state.update { it.copy(userName = me.str("display_name") ?: me.str("id").orEmpty()) }
                }
            }
            part {
                collect({ api("/me/playlists?limit=50&offset=$it") }, { versions.putAll(SpotifyJson.snapshots(it)); SpotifyJson.playlists(it) }, { it.playlists }) { s, v -> s.copy(playlists = v) }
            }
            part { collect({ api("/me/albums?limit=50&offset=$it") }, SpotifyJson::savedAlbums, { it.albums }) { s, v -> s.copy(albums = v) } }
            part {
                val all = ArrayList<LibraryCollection>()
                var after: String? = null
                do {
                    val page = SpotifyJson.artists(api("/me/following?type=artist&limit=50" + after?.let { "&after=$it" }.orEmpty()) ?: break)
                    all += page.items
                    after = page.after
                } while (page.hasMore && all.size < MAX_COLLECTIONS)
                _state.update { it.copy(artists = all.distinctBy { a -> a.uri }.sortedBy { a -> a.title.lowercase() }) }
            }
            if (at == epoch) {
                saveShelf()
                if (problems.isEmpty()) refreshedAt = SystemClock.elapsedRealtime()
            }
        } finally {
            if (at == epoch) _state.update { it.copy(isLoading = false, error = problems.firstOrNull()?.let(::words)) }
        }
    }

    /** Reads every page. New entries show as they arrive, and old ones stay until the last page is in. */
    private suspend fun collect(
        load: suspend (Int) -> JsonObject?,
        read: (JsonObject) -> SpotifyJson.Page<LibraryCollection>,
        current: (SpotifyLibraryState) -> List<LibraryCollection>,
        put: (SpotifyLibraryState, List<LibraryCollection>) -> SpotifyLibraryState
    ) {
        val all = LinkedHashMap<String, LibraryCollection>()
        var offset = 0
        do {
            val page = read(load(offset) ?: break)
            page.items.forEach { all[it.uri] = it }
            offset += page.received
            val more = page.hasMore && offset < MAX_COLLECTIONS
            _state.update { s -> put(s, all.values + if (more) current(s).filter { it.uri !in all } else emptyList()) }
        } while (more)
    }

    private suspend fun saveShelf() {
        val s = _state.value
        val shelf = Shelf(userId, s.userName, s.playlists, s.albums, s.artists)
        withContext(Dispatchers.IO) { runCatching { replace(File(dir, "library.json"), json.encodeToString(Shelf.serializer(), shelf)) } }
    }

    private inline fun <reified T> readJson(f: File): T? = runCatching { json.decodeFromString<T>(f.readText()) }.getOrNull()

    private fun trackFile(uri: String) = File(
        dir, "tracks_" + MessageDigest.getInstance("SHA-256").digest(uri.toByteArray()).take(10).joinToString("") { "%02x".format(it) } + ".json"
    )

    /** Looks at an album or a playlist that needn't be in your library, and gets its songs. */
    fun visit(c: LibraryCollection) {
        _state.update { if (c.uri == LIKED || it.find(c.uri) != null) it else it.copy(visited = it.visited + (c.uri to c)) }
        loadTracks(c.uri)
    }

    /** Loads the songs of a playlist or album into [SpotifyLibraryState.tracks]. For an artist, loads their albums. */
    fun loadTracks(collectionUri: String) {
        if (collectionUri.startsWith("spotify:artist:")) return loadArtistAlbums(collectionUri)
        fetch(collectionUri) { loadTracksNow(collectionUri) }
    }

    /** One load per collection at a time, and none when it's already up to date. */
    private fun fetch(uri: String, work: suspend () -> Unit) {
        if (uri in fresh) return
        once(uri) {
            val at = epoch
            _state.update { it.copy(loading = it.loading + uri, notes = it.notes - uri) }
            try {
                work()
                fresh += uri
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val note = if ((e as? SpotifyProblem)?.status == 404) "Spotify doesn't share the song list of this playlist. You can still play it."
                else words(e)
                _state.update { it.copy(notes = it.notes + (uri to note)) }
            } finally {
                if (at == epoch) _state.update { it.copy(loading = it.loading - uri) }
            }
        }
    }

    private suspend fun loadTracksNow(uri: String) {
        val file = trackFile(uri)
        val saved = withContext(Dispatchers.IO) { readJson<SavedTracks>(file) }?.takeIf { it.uri == uri }
        fun show(list: List<LibraryTrack>) = _state.update { it.copy(tracks = it.tracks + (uri to list)) }
        if (saved != null && saved.tracks.isNotEmpty()) show(saved.tracks)

        val id = uri.substringAfterLast(':')
        val isAlbum = uri.startsWith("spotify:album:")
        // A running refresh is about to tell whether this playlist changed; waiting for it can save a full download
        if (saved != null && !isAlbum && uri != LIKED && versions[uri] == null) jobs["refresh"]?.join()
        val version = versions[uri].orEmpty()
        // Albums never change, and a playlist with the same marker hasn't either: nothing to ask Spotify for
        if (saved?.complete == true && (isAlbum || (version.isNotEmpty() && version == saved.version))) return

        val album = if (isAlbum) _state.value.find(uri) else null
        val all = ArrayList<LibraryTrack>()
        var offset = 0
        var more: Boolean
        do {
            val page = when {
                uri == LIKED -> api("/me/tracks?limit=50&offset=$offset")?.let { SpotifyJson.savedTracks(it, offset) }
                isAlbum -> api("/albums/$id/tracks?limit=50&offset=$offset")?.let { SpotifyJson.albumTracks(it, album, offset) }
                else -> api("/playlists/$id/items?limit=100&offset=$offset&additional_types=track,episode")?.let { SpotifyJson.savedTracks(it, offset) }
            } ?: throw SpotifyProblem("Spotify sent an empty answer. Try again.")
            all += page.items
            offset += page.received
            // Liked Songs has no marker: when the newest page and the total match, the rest does too
            if (uri == LIKED && offset == page.received && saved?.complete == true && saved.tracks.size == page.total && saved.tracks.take(all.size) == all) return
            more = page.hasMore && all.size < MAX_TRACKS
            // Keep a longer saved list on screen until the new one is complete
            if (!more || all.size >= (saved?.tracks?.size ?: 0)) show(all.toList())
        } while (more)
        withContext(Dispatchers.IO) {
            runCatching { replace(file, json.encodeToString(SavedTracks.serializer(), SavedTracks(uri, version, true, all))) }
        }
    }

    /** Loads an artist's albums and singles into [SpotifyLibraryState.artistAlbums]. */
    fun loadArtistAlbums(artistUri: String) = fetch(artistUri) {
        val all = LinkedHashMap<String, LibraryCollection>()
        var offset = 0
        do {
            // Spotify allows ten at a time here
            val page = SpotifyJson.artistAlbums(
                api("/artists/${artistUri.substringAfterLast(':')}/albums?include_groups=album,single&limit=10&offset=$offset") ?: break
            )
            page.items.forEach { all[it.uri] = it }
            offset += page.received
            _state.update { it.copy(artistAlbums = it.artistAlbums + (artistUri to all.values.toList())) }
        } while (page.hasMore && offset < 50)
    }

    /**
     * Brings in Liked Songs and every playlist, one after the other. Lists saved on the phone show at once; the rest
     * follow gently, and it stops for today when Spotify's limit is reached.
     */
    fun loadEverySong() = once("every") {
        if (_state.value.playlists.isEmpty()) { refreshIfOld(); jobs["refresh"]?.join() }
        val all = listOf(LIKED) + _state.value.playlists.map { it.uri }
        val saved = withContext(Dispatchers.IO) {
            all.filter { it !in _state.value.tracks }.mapNotNull { uri -> readJson<SavedTracks>(trackFile(uri))?.takeIf { it.uri == uri && it.tracks.isNotEmpty() }?.let { uri to it.tracks } }
        }
        if (saved.isNotEmpty()) _state.update { it.copy(tracks = saved.toMap() + it.tracks) }
        var failed = 0
        for (uri in all) {
            if (uri in fresh) continue
            loadTracks(uri)
            jobs[uri]?.join()
            failed = if (uri in fresh) 0 else failed + 1
            if (failed >= 3 || quotaUntil > System.currentTimeMillis()) break
            delay(200)
        }
    }

    private suspend fun ask(path: String): JsonObject? {
        opening.join()
        if (session == null) return null
        return try { api(path) } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
    }

    /** What Spotify plays next, with covers. Empty without a login. */
    suspend fun queue(): List<LibraryTrack> = with(SpotifyJson) { ask("/me/player/queue").arr("queue").mapNotNull { track(it) } }

    /** The artist with exactly this name, with their picture. */
    suspend fun findArtist(name: String): LibraryCollection? {
        fun List<LibraryCollection>.named() = firstOrNull { it.title.equals(name, true) }
        _state.value.artists.named()?.let { return it }
        val reply = ask("/search?type=artist&limit=5&q=" + URLEncoder.encode(name, "UTF-8")) ?: return null
        return SpotifyJson.artists(reply).items.named()
    }

    /** An album by its name, from your library or from all that Spotify has. */
    suspend fun findAlbum(title: String, artist: String): LibraryCollection? {
        val by = LyricsService.normalizeArtist(artist)
        fun List<LibraryCollection>.named() = filter { it.title.equals(title, true) || LyricsService.normalizeTitle(it.title).equals(LyricsService.normalizeTitle(title), true) }
            .let { same -> same.firstOrNull { it.subtitle.contains(by, true) } }
        _state.value.run { albums + artistAlbums.values.flatten() }.named()?.let { return it }
        val reply = ask("/search?type=album&limit=10&q=" + URLEncoder.encode("$title $by", "UTF-8")) ?: return null
        return SpotifyJson.found(title, reply).albums.run { named() ?: firstOrNull { it.title.equals(title, true) } }
    }

    /** Looks for [words] in everything Spotify has. The answer comes in [SpotifyLibraryState.found]. */
    suspend fun search(words: String) {
        val asked = words.trim()
        if (asked.length < 2 || _state.value.found?.let { it.words == asked && !it.failed } == true) return
        val reply = ask("/search?type=track,artist,album,playlist&limit=10&q=" + URLEncoder.encode(asked, "UTF-8"))
        _state.update { it.copy(found = if (reply == null) Found(asked, failed = true) else SpotifyJson.found(asked, reply)) }
    }

    suspend fun findSong(title: String, artist: String): LibraryTrack? {
        val by = LyricsService.normalizeArtist(artist)
        val name = LyricsService.normalizeTitle(title)
        val reply = ask("/search?type=track&limit=5&q=" + URLEncoder.encode("$name $by", "UTF-8")) ?: return null
        val found = with(SpotifyJson) { reply.obj("tracks").arr("items").mapNotNull { track(it) } }.filter { it.artist.contains(by, true) }
        return found.firstOrNull { LyricsService.normalizeTitle(it.title).equals(name, true) } ?: found.firstOrNull()
    }

    /** Songs that belong together only in Aura, such as a mixtape: "aura:…" to its songs. */
    val lists = ConcurrentHashMap<String, List<LibraryTrack>>()

    fun clearError() = _state.update { it.copy(error = null) }

    // ---- Playing ---------------------------------------------------------------------------------------------------

    /** Replaced in tests. */
    internal var phone: () -> SpotifyOnPhone? = { AuraMediaListenerService.instance }

    /**
     * Plays a collection, optionally starting at one of its songs, over whatever is on now. Each way of asking is
     * checked by listening whether the music really changed; if not, the next way is tried. [done] hears the outcome.
     */
    fun play(collectionUri: String, trackUri: String? = null, shuffle: Boolean = false, done: (Boolean) -> Unit = {}) {
        jobs.remove("play")?.cancel()
        jobs["play"] = scope.launch {
            _state.update { it.copy(error = null) }
            val how = start(collectionUri, trackUri, shuffle)
            _state.update { it.copy(lastStart = how ?: "Spotify didn't start it.${refusal?.let { r -> " $r" }.orEmpty()}") }
            if (how == null) _state.update { it.copy(error = refusal ?: "Spotify didn't start the music. Open the Spotify app once, then try again.") }
            done(how != null)
        }
    }

    /** Why the account couldn't be used, from the latest try. */
    private var refusal: String? = null

    private suspend fun start(collection: String, track: String?, shuffle: Boolean): String? {
        refusal = null
        var before = phone()?.heard()
        val count = _state.value.find(collection)?.trackCount ?: 0
        // A shuffled list begins anywhere, also when Spotify turns out not to shuffle it
        val any = if (shuffle && track == null && count > 1) Random.nextInt(count) else null
        phone()?.hushOthers()
        // Without music access there's nothing to listen with, so a yes from Spotify has to do
        suspend fun switched(ms: Long, unheard: Boolean = false): Boolean {
            var waited = 0L
            while (waited < ms) {
                val p = phone() ?: return unheard
                if (hasSwitched(before, p.heard())) return true
                delay(150)
                waited += 150
            }
            return false
        }
        // Spotify sometimes starts such a list at another song than the one that was asked for
        suspend fun rightSong(song: LibraryTrack): Boolean {
            repeat(12) {
                val p = phone() ?: return true
                val title = p.heard()?.song?.substringBefore('|').orEmpty()
                if (LyricsService.normalizeTitle(title).equals(LyricsService.normalizeTitle(song.title), true)) return true
                delay(150)
            }
            before = phone()?.heard()
            return false
        }
        suspend fun byRemote(): Boolean {
            val order = remoteOrder(collection, track, songsOf(collection), count) ?: return false
            if (!mayControl() || !remote.play(order.uri, order.index ?: any, shuffle).also { hearRemote() } || !switched(4_000, unheard = true)) return false
            return order.index == null || rightSong(songsOf(collection).first { it.uri == track })
        }
        suspend fun account() = session != null && playHere(collection, track, shuffle, any) && switched(5_000, unheard = true)

        opening.join()
        if (byRemote()) return "Started by Spotify's remote control."
        if (account()) return "Started through your Spotify account."
        // Spotify isn't awake on this phone yet, or said no: ask the app itself
        val uri = track ?: if (collection == LIKED) "spotify:user:$userId:collection" else lists[collection]?.firstOrNull()?.uri ?: collection
        suspend fun app() = listOf(false, true).any { asItem -> phone()?.ask(uri, asItem) == true && switched(1_200) }
        if (app()) return "Started by the Spotify app."
        // Wake Spotify quietly and give it some seconds. Its window never opens by itself.
        if (before == null && wake()) repeat(5) {
            delay(900)
            if (account()) return "Started through your Spotify account, after waking Spotify."
        }
        if (before == null && app()) return "Started by the Spotify app, after waking it."
        return null
    }

    private fun songsOf(collection: String) = lists[collection] ?: _state.value.tracks[collection].orEmpty()

    // ---- Remote control --------------------------------------------------------------------------------------------

    /** Replaced in tests. */
    internal var remote: SpotifyRemote = AppRemote(context) { _state.value.clientId }

    private suspend fun mayControl(): Boolean { opening.join(); return session?.mayControl == true }

    /** Passes on what the remote control has just found out, for the settings page. */
    private fun hearRemote() { val now = remote.problem; if (_state.value.remoteProblem != now) _state.update { it.copy(remoteProblem = now) } }

    private fun whyNot() = when {
        session == null -> "Log in under Settings, Spotify and music, to like and queue songs from Aura."
        else -> (_state.value.remoteProblem ?: RemoteProblem.SILENT).words
    }

    /** Aura is on the screen: the remote control may stay connected. */
    fun stayConnected(on: Boolean) = remote.stay(on)

    /** Looks again whether Spotify lets Aura control it. */
    fun checkRemote() {
        scope.launch {
            if (!mayControl()) return@launch
            remote.tryAgain()
            remote.reach()
            hearRemote()
        }
    }

    /** Puts a song next in Spotify's queue. Gives null when it's there, else why not. */
    suspend fun addToQueue(uri: String): String? {
        if (mayControl()) {
            val added = remote.queue(uri)
            hearRemote()
            if (added) return null
            if (remote.problem == null) return RemoteProblem.SILENT.words // it may still have arrived: asking twice could add it twice
        }
        if (session == null) return whyNot()
        // The account can do this too, as long as Spotify is playing somewhere
        return try {
            request("/me/player/queue?uri=" + URLEncoder.encode(uri, "UTF-8"), "POST", null)
            null
        } catch (e: CancellationException) { throw e } catch (e: Exception) { if ((e as? SpotifyProblem)?.status == 404) "Start a song in Spotify first." else words(e) }
    }

    /** Whether a song is among your Liked Songs; null when that can't be told. */
    suspend fun isLiked(uri: String): Boolean? {
        val told = if (mayControl()) remote.isLiked(uri).also { hearRemote() } else null
        return told ?: if (_state.value.tracks[LIKED]?.any { it.uri == uri } == true) true else null
    }

    /** Likes a song, or takes that back. Gives null when it's done, else why not. */
    suspend fun like(uri: String, on: Boolean): String? {
        if (!mayControl()) return whyNot()
        val done = remote.like(uri, on)
        hearRemote()
        if (!done) return whyNot()
        fresh -= LIKED // the list on the phone is out of date now
        return null
    }

    /** Switches shuffle or repeat. Answers why not, or null when it's done. */
    suspend fun shuffle(on: Boolean) = tell { remote.shuffle(on) }
    suspend fun repeat(on: Boolean) = tell { remote.repeat(on) }

    private suspend fun tell(order: suspend () -> Boolean): String? {
        if (!mayControl()) return whyNot()
        return if (order().also { hearRemote() }) null else whyNot()
    }

    /** Asks Spotify to go on with what it played last, without showing itself. */
    suspend fun resume(): Boolean = mayControl() && remote.resume().also { hearRemote() }

    private var browser: MediaBrowser? = null

    /** Starts the Spotify app without showing it, the way a car or watch does. False when that isn't possible. */
    fun wake(): Boolean {
        if (browser != null) return true
        val service = runCatching {
            context.packageManager.queryIntentServices(Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(AuraMediaListenerService.SPOTIFY_PACKAGE), 0)
        }.getOrNull()?.firstOrNull()?.serviceInfo ?: return false
        return runCatching {
            var mine: MediaBrowser? = null
            fun drop() { runCatching { mine?.disconnect() }; if (browser === mine) browser = null }
            mine = MediaBrowser(context, ComponentName(service.packageName, service.name), object : MediaBrowser.ConnectionCallback() {
                override fun onConnectionFailed() = drop()
                override fun onConnectionSuspended() = drop()
            }, null)
            browser = mine
            mine.connect()
            scope.launch { delay(60_000); drop() }
        }.onFailure { browser = null }.isSuccess
    }

    private suspend fun playHere(collection: String, track: String?, shuffle: Boolean, at: Int?): Boolean = try {
        val names = listOf(Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME).orEmpty(), Build.MODEL.orEmpty())
        val now = phone()?.heard()
        // Straight through: a song shouldn't wait in line behind playlists that are still loading
        val device = request("/me/player/devices", "GET", null)?.let { SpotifyJson.phoneDevice(it, names, now?.playing == true && now.onThisPhone) }
        if (device == null) false else {
            val on = "device_id=" + URLEncoder.encode(device, "UTF-8")
            if (shuffle) runCatching { request("/me/player/shuffle?state=true&$on", "PUT", null) }.onFailure { if (it is CancellationException) throw it }
            request("/me/player/play?$on", "PUT", playBody(collection, track, shuffle, songsOf(collection), at))
            true
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        refusal = words(e)
        false
    }

    /** Opens a playlist, album, artist or song in the Spotify app. */
    fun openInSpotify(uri: String): Boolean = runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(AuraMediaListenerService.SPOTIFY_PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

internal class RemoteOrder(val uri: String, val index: Int?)

/**
 * What to ask the remote control for, or null when it can't do this: it only knows Spotify's own lists, and needs the
 * place of the song in them. [count] is how many songs Spotify says the list has.
 */
internal fun remoteOrder(collection: String, track: String?, songs: List<LibraryTrack>, count: Int): RemoteOrder? {
    if (collection == SpotifyLibrary.LIKED || collection.startsWith("aura:")) return songs.singleOrNull()?.takeIf { collection != SpotifyLibrary.LIKED }?.let { RemoteOrder(it.uri, null) }
    if (track == null) return RemoteOrder(collection, null)
    val at = songs.indexOfFirst { it.uri == track }
    val place = songs.getOrNull(at)?.place?.takeIf { it >= 0 } ?: at.takeIf { songs.size == count } ?: return null
    return if (place < 0) null else RemoteOrder(collection, place)
}

/** Liked Songs and mixtapes can't be played as a collection through the API, so their [songs] are sent as a list instead. [at] is where a list without a chosen song begins. */
internal fun playBody(collection: String, track: String?, shuffle: Boolean, songs: List<LibraryTrack>, at: Int? = null): JsonObject = buildJsonObject {
    if (collection == SpotifyLibrary.LIKED || collection.startsWith("aura:")) {
        val uris = songs.map { it.uri }.filter { it.startsWith("spotify:track:") }
        val from = uris.indexOf(track).coerceAtLeast(0)
        val list = if (shuffle && track == null) uris.shuffled() else uris.drop(from)
        put("uris", buildJsonArray { list.take(100).ifEmpty { listOfNotNull(track) }.forEach { add(JsonPrimitive(it)) } })
    } else {
        put("context_uri", JsonPrimitive(collection))
        // Artists don't take a starting song
        if (!collection.startsWith("spotify:artist:") && (track != null || at != null)) put("offset", buildJsonObject { if (track != null) put("uri", JsonPrimitive(track)) else put("position", JsonPrimitive(at)) })
    }
}
