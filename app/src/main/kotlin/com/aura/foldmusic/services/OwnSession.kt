package com.aura.foldmusic.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import com.aura.foldmusic.AuraApplication
import com.aura.foldmusic.MainActivity
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.models.Track

/** A song Aura plays itself, from a file on this phone. */
data class OwnSong(val track: Track, val cover: Bitmap?, val playing: Boolean, val duration: Double)

/**
 * Shows the phone a song Aura plays itself: on the lock screen, the always-on display, and to headset buttons. It exists
 * only while such a song is in the player, so it never covers the widget of Spotify or another app.
 */
class OwnSession(private val context: Context, private val buttons: MediaSession.Callback) {
    private val notices = context.getSystemService(NotificationManager::class.java)
    private var session: MediaSession? = null
    private var shown: OwnSong? = null

    fun show(song: OwnSong?, at: Double) {
        val before = shown
        shown = song
        if (song == null) {
            if (before == null) return
            session?.release()
            session = null
            OwnMusicService.end(context)
            notices.cancel(NOTICE)
            return
        }
        val s = session ?: MediaSession(context, "Aura").also { it.setCallback(buttons); session = it }
        if (before == null || before.copy(playing = song.playing) != song) s.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, song.track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, song.track.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, song.track.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, (song.duration * 1000).toLong())
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, song.cover)
                .build()
        )
        moved(at)
        s.isActive = true
        if (song.playing) OwnMusicService.play(context) else OwnMusicService.rest()
        notices.notify(NOTICE, notice())
    }

    /** The song goes on from [at], in seconds. */
    fun moved(at: Double) {
        val playing = shown?.playing ?: return
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_SEEK_TO
                )
                .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, (at * 1000).toLong(), if (playing) 1f else 0f)
                .build()
        )
    }

    internal fun notice(): Notification {
        notices.createNotificationChannel(NotificationChannel(CHANNEL, "Playing from this phone", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            context, 11, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(shown?.track?.title)
            .setContentText(shown?.track?.artist)
            .setLargeIcon(shown?.cover)
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setStyle(Notification.MediaStyle().setMediaSession(session?.sessionToken))
            .build()
    }

    internal companion object {
        const val NOTICE = 4200
        private const val CHANNEL = "aura_own_music"
    }
}

/** Keeps Android from stopping a song of your own while Aura is out of sight. */
class OwnMusicService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() { running = this }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        starting = false
        // Said on every start, even one that is no longer needed: Android closes an app that stays silent
        runCatching { startForeground(OwnSession.NOTICE, AuraApplication.instance.controller.ownSession.notice(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK) }
            .onSuccess { inFront = true }.onFailure { TroubleLog.note(it) }
        when (wanted) {
            Wanted.PLAY -> Unit
            Wanted.REST -> rest()
            Wanted.END -> { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { running = null; inFront = false }

    private enum class Wanted { PLAY, REST, END }

    companion object {
        private var running: OwnMusicService? = null
        private var starting = false
        private var inFront = false
        private var wanted = Wanted.END

        fun play(context: Context) {
            wanted = Wanted.PLAY
            if (inFront || starting) return
            runCatching { context.startForegroundService(Intent(context, OwnMusicService::class.java)) }.onSuccess { starting = true }.onFailure { TroubleLog.note(it) }
        }

        /** Paused: the song stays on the lock screen, but may be swiped away. */
        fun rest() {
            wanted = Wanted.REST
            running?.takeIf { inFront }?.stopForeground(Service.STOP_FOREGROUND_DETACH)
            inFront = false
        }

        fun end(context: Context) {
            wanted = Wanted.END
            if (running != null && !starting) context.stopService(Intent(context, OwnMusicService::class.java)) // one still starting stops itself
        }
    }
}
