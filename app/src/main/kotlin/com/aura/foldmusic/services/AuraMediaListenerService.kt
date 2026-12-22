package com.aura.foldmusic.services

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import com.aura.foldmusic.AuraApplication
import com.aura.foldmusic.models.MusicSourceKind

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
    val artworkUri: String?
)

/**
 * Live Android Media Session listener that syncs with Spotify, Apple Music, YouTube Music,
 * Samsung Music, Tidal, and any other Android music app on the Galaxy Z Fold 8!
 */
class AuraMediaListenerService : NotificationListenerService() {

    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val controllerCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) {
            pushActiveState()
        }

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            pushActiveState()
        }

        override fun onSessionDestroyed() {
            refreshSessions()
        }
    }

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
        if (pkg.isBlank()) return false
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

        val meta = ctrl.metadata ?: return
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: return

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
        if (pb != null && playing && pb.lastPositionUpdateTime > 0) {
            val delta = SystemClock.elapsedRealtime() - pb.lastPositionUpdateTime
            elapsedMs += (delta * pb.playbackSpeed).toLong()
        }

        val pkg = ctrl.packageName.orEmpty()
        val (sourceKind, displayName) = classifyPackage(pkg)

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
                artworkUri = artUri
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

    private fun classifyPackage(pkg: String): Pair<MusicSourceKind, String> = when {
        pkg.contains("spotify", ignoreCase = true) -> MusicSourceKind.SPOTIFY to "Spotify"
        pkg.contains("apple.android.music", ignoreCase = true) -> MusicSourceKind.APPLE_MUSIC to "Apple Music"
        pkg.contains("youtube.music", ignoreCase = true) -> MusicSourceKind.YOUTUBE_MUSIC to "YouTube Music"
        pkg.contains("sec.android.app.music", ignoreCase = true) -> MusicSourceKind.SAMSUNG_MUSIC to "Samsung Music"
        else -> MusicSourceKind.SYSTEM_MEDIA to (pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }.ifBlank { "Fold Audio" })
    }

    companion object {
        @Volatile
        var instance: AuraMediaListenerService? = null
            private set
    }
}
