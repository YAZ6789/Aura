package com.aura.foldmusic.services

import android.os.Looper
import android.os.Handler
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import com.aura.foldmusic.AuraApplication
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.Track

data class ExternalNowPlaying(
    val source: MusicSourceKind,
    val appDisplayName: String,
    val packageName: String,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Double,
    val elapsed: Double,
    val isPlaying: Boolean,
    val artworkBitmap: Bitmap?,
    val artworkUri: String?,
    /** How fast the position is moving: 0 while buffering or paused. */
    val speed: Float = 1f,
    /** Spotify's address of the song, when the player tells it. */
    val uri: String = ""
)

/**
 * Live Android Media Session listener that syncs with Spotify, Apple Music, YouTube Music,
 * Samsung Music, Tidal, and any other Android music app on the Galaxy Z Fold 8!
 */
class AuraMediaListenerService : NotificationListenerService(), SpotifyOnPhone {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushActiveState()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushActiveState()
        }

        override fun onQueueChanged(queue: MutableList<MediaSession.QueueItem>?) {
            pushActiveState()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private val quiet = Runnable { runCatching { AuraApplication.instance.controller.onExternalMediaCleared() } }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            bindBestController(controllers.orEmpty())
        }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
        mediaSessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val comp = ComponentName(this, AuraMediaListenerService::class.java)
        runCatching {
            mediaSessionManager?.addOnActiveSessionsChangedListener(sessionsChangedListener, comp)
        }
        refreshSessions()
    }

    override fun onListenerDisconnected() {
        clearController()
        runCatching {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsChangedListener)
        }
        if (instance === this) instance = null
        // Nothing more will be heard, so nothing is left playing
        handler.removeCallbacks(quiet)
        quiet.run()
        super.onListenerDisconnected()
    }

    fun refreshSessions() {
        val comp = ComponentName(this, AuraMediaListenerService::class.java)
        val controllers = runCatching {
            mediaSessionManager?.getActiveSessions(comp).orEmpty()
        }.getOrDefault(emptyList())
        bindBestController(controllers)
    }

    // Known video / movie / browser / social apps that should NEVER trigger Aura music lights
    private val blockedVideoPackages = setOf(
        "com.google.android.youtube",
        "com.google.android.youtube.tv",
        "com.netflix.mediaclient",
        "com.disney.disneyplus",
        "com.amazon.avod.thirdpartyclient",
        "com.hbo.hbonow",
        "com.wbd.stream",
        "com.hulu.plus",
        "com.apple.atve.androidtv.appletv",
        "com.cbs.app",
        "com.peacocktv.peacockandroid",
        "com.crunchyroll.crunchyroid",
        "tv.twitch.android.app",
        "org.videolan.vlc",
        "com.mxtech.videoplayer.ad",
        "com.mxtech.videoplayer.pro",
        "com.plexapp.android",
        "org.jellyfin.mobile",
        "org.xbmc.kodi",
        "com.samsung.android.video",
        "com.sec.android.gallery3d",
        "com.google.android.apps.photos",
        "com.android.chrome",
        "com.sec.android.app.sbrowser",
        "org.mozilla.firefox",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.instagram.android",
        "com.facebook.katana",
        "com.twitter.android",
        "com.reddit.frontpage",
        "com.snapchat.android"
    )

    private fun isAllowedMusicController(controller: MediaController): Boolean {
        val pkg = controller.packageName.orEmpty().lowercase()
        if (pkg.isBlank() || pkg == packageName) return false // Aura needs no telling what it plays itself
        if (blockedVideoPackages.contains(pkg)) return false
        if (pkg.contains("video") || pkg.contains("movie") || pkg.contains("browser") || pkg.contains("chrome")) {
            return false
        }
        return true
    }

    private fun bindBestController(controllers: List<MediaController>) {
        val musicOnly = controllers.filter { isAllowedMusicController(it) }
        // Prefer currently playing MUSIC controller, else first music controller with metadata
        val best = musicOnly.firstOrNull { isPlayingState(it.playbackState) }
            ?: musicOnly.firstOrNull { it.packageName == SPOTIFY_PACKAGE && it.metadata != null }
            ?: musicOnly.firstOrNull { it.metadata != null }
            ?: musicOnly.firstOrNull()

        if (best?.sessionToken != activeController?.sessionToken) {
            clearController()
            activeController = best
            activeController?.registerCallback(controllerCallback)
        }
        pushActiveState()
    }

    private fun clearController() {
        runCatching { activeController?.unregisterCallback(controllerCallback) }
        activeController = null
    }

    private fun isPlayingState(state: PlaybackState?): Boolean {
        val s = state?.state ?: return false
        return s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_BUFFERING
    }

    fun pushActiveState() {
        val ctrl = activeController
        val app = runCatching { AuraApplication.instance }.getOrNull() ?: return
        if (ctrl == null) {
            app.controller.onExternalMediaCleared()
            return
        }

        val meta = ctrl.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        handler.removeCallbacks(quiet)
        if (meta == null || title == null) {
            // Between two songs a player can have no name for a moment; only one that stays stopped means the music ended
            if (!isPlayingState(ctrl.playbackState)) handler.postDelayed(quiet, 1500)
            return
        }

        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val album = meta.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
        val durationMs = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(1000L)
        val artBmp = meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART)
        val artUri = meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ART_URI)

        val pb = ctrl.playbackState
        val playing = isPlayingState(pb)
        var elapsedMs = pb?.position ?: 0L
        if (pb?.state == PlaybackState.STATE_PLAYING && pb.lastPositionUpdateTime > 0) {
            val delta = SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime
            elapsedMs += (delta * pb.playbackSpeed).toLong()
        }

        val pkg = ctrl.packageName.orEmpty()
        val (sourceKind, displayName) = classifyPackage(pkg)

        // Songs the player says are coming up (empty when the app doesn't share its queue)
        val queue = ctrl.queue.orEmpty()
        val activeId = pb?.activeQueueItemId ?: -1L
        val activeAt = queue.indexOfFirst { it.queueId == activeId }
        val upcoming = (if (activeAt >= 0) queue.drop(activeAt + 1) else emptyList()).take(40).mapNotNull { q ->
            val t = q.description.title?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val by = q.description.subtitle?.toString().orEmpty()
            q.description.iconBitmap?.let { if (app.controller.covers.peek(t, by) == null) app.controller.covers.keep(t, by, it) }
            Track(
                id = "$QUEUE_ID_PREFIX${q.queueId}",
                title = t,
                artist = by,
                album = "",
                duration = 0.0,
                source = sourceKind,
                remoteArtworkUrl = q.description.iconUri?.toString()
            )
        }
        app.controller.setExternalQueue(upcoming)

        app.controller.applyExternalNowPlaying(
            ExternalNowPlaying(
                source = sourceKind,
                appDisplayName = displayName,
                packageName = pkg,
                title = title,
                artist = artist,
                album = album,
                duration = durationMs / 1000.0,
                elapsed = (elapsedMs / 1000.0).coerceIn(0.0, durationMs / 1000.0),
                isPlaying = playing,
                artworkBitmap = artBmp,
                artworkUri = artUri,
                uri = meta.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)?.takeIf { it.startsWith("spotify:track:") || it.startsWith("spotify:episode:") }.orEmpty(),
                speed = if (pb?.state == PlaybackState.STATE_PLAYING) pb.playbackSpeed.takeIf { it > 0f } ?: 1f else 0f
            )
        )
    }

    fun togglePlayPause() {
        val ctrl = activeController ?: return
        if (isPlayingState(ctrl.playbackState)) {
            ctrl.transportControls.pause()
        } else {
            ctrl.transportControls.play()
        }
    }

    fun skipNext() {
        activeController?.transportControls?.skipToNext()
    }

    fun skipPrevious() {
        activeController?.transportControls?.skipToPrevious()
    }

    fun seekTo(seconds: Double) {
        activeController?.transportControls?.seekTo((seconds * 1000.0).toLong().coerceAtLeast(0L))
    }

    fun playQueueItem(queueId: Long) {
        activeController?.transportControls?.skipToQueueItem(queueId)
    }

    fun playFromSearch(query: String) {
        activeController?.transportControls?.playFromSearch(query, null)
    }

    private fun sessions(): List<MediaController> = runCatching {
        mediaSessionManager?.getActiveSessions(ComponentName(this, AuraMediaListenerService::class.java)).orEmpty()
    }.getOrDefault(emptyList())

    fun hasSession(pkg: String) = sessions().any { it.packageName == pkg }

    private fun spotify() = sessions().firstOrNull { it.packageName == SPOTIFY_PACKAGE }

    override fun heard(): SpotifyOnPhone.Heard? {
        val c = spotify() ?: return null
        val s = c.playbackState
        var at = s?.position ?: 0L
        if (s?.state == PlaybackState.STATE_PLAYING && s.lastPositionUpdateTime > 0) {
            at += ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
        }
        val m = c.metadata
        return SpotifyOnPhone.Heard(
            song = listOf(MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM).joinToString("|") { m?.getString(it).orEmpty() },
            atMs = at,
            playing = isPlayingState(s),
            onThisPhone = c.playbackInfo.playbackType != MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE
        )
    }

    override fun ask(uri: String, asItem: Boolean): Boolean = runCatching {
        val controls = spotify()?.transportControls ?: return false
        if (asItem) controls.playFromMediaId(uri, null) else controls.playFromUri(android.net.Uri.parse(uri), null)
        true
    }.getOrDefault(false)

    /** Silences whatever other app is playing, so the music that was picked has the phone to itself. */
    override fun hushOthers() {
        sessions().filter { it.packageName != SPOTIFY_PACKAGE && it.packageName != packageName && isPlayingState(it.playbackState) }.forEach { runCatching { it.transportControls.pause() } }
    }

    private fun classifyPackage(pkg: String): Pair<MusicSourceKind, String> = when {
        pkg.contains("spotify", ignoreCase = true) -> MusicSourceKind.SPOTIFY to "Spotify"
        pkg.contains("apple.android.music", ignoreCase = true) -> MusicSourceKind.APPLE_MUSIC to "Apple Music"
        pkg.contains("youtube.music", ignoreCase = true) -> MusicSourceKind.YOUTUBE_MUSIC to "YouTube Music"
        pkg.contains("sec.android.app.music", ignoreCase = true) -> MusicSourceKind.SAMSUNG_MUSIC to "Samsung Music"
        else -> MusicSourceKind.SYSTEM_MEDIA to (pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }.ifBlank { "Fold Audio" })
    }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"
        const val QUEUE_ID_PREFIX = "queue:"

        @Volatile
        var instance: AuraMediaListenerService? = null
            private set
    }
}
