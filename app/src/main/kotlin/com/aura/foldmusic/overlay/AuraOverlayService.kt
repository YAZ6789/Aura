package com.aura.foldmusic.overlay

import com.aura.foldmusic.TroubleLog
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.aura.foldmusic.AuraApplication
import com.aura.foldmusic.MainActivity

/**
 * Keeps Aura awake while its lights or lyrics are shown over other apps, and carries the notification that controls
 * them. The layers themselves live in [OverlayHost], so nothing is lost when Android won't let this start.
 */
class AuraOverlayService : Service() {

    private val controller get() = AuraApplication.instance.controller

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> controller.togglePlayPause()
            ACTION_TOGGLE_LIGHTS -> controller.updateGlowSettings { it.copy(isEnabled = !it.isEnabled) }
            ACTION_SLEEP -> controller.minimizeWholeApp()
        }
        // Said on every start: Android closes an app that was allowed to start this and then stays silent
        val shown = runCatching {
            createNotificationChannel()
            startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        }.onFailure { TroubleLog.note(it) }.isSuccess
        isStarting = false
        isRunning = shown
        if (shown && controller.wantsOverlayService()) return START_STICKY
        isRunning = false
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val ch = NotificationChannel(
            CHANNEL_ID,
            "Aura Edge Lights",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps Aura's unfolded screen-edge lighting active across all apps"
        }
        mgr.createNotificationChannel(ch)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val playIntent = PendingIntent.getService(
            this, 2,
            Intent(this, AuraOverlayService::class.java).setAction(ACTION_TOGGLE_PLAY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val lightsIntent = PendingIntent.getService(
            this, 3,
            Intent(this, AuraOverlayService::class.java).setAction(ACTION_TOGGLE_LIGHTS),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val sleepIntent = PendingIntent.getService(
            this, 4,
            Intent(this, AuraOverlayService::class.java).setAction(ACTION_SLEEP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Aura for Galaxy Z Fold 8")
            .setContentText("Beat-reactive unfolded edge lighting active")
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Play/Pause", playIntent)
            .addAction(android.R.drawable.btn_star, "Lights", lightsIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Sleep", sleepIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "aura_overlay_service"
        private const val NOTIFICATION_ID = 4100
        private const val ACTION_TOGGLE_PLAY = "com.aura.foldmusic.ACTION_TOGGLE_PLAY"
        private const val ACTION_TOGGLE_LIGHTS = "com.aura.foldmusic.ACTION_TOGGLE_LIGHTS"
        private const val ACTION_SLEEP = "com.aura.foldmusic.ACTION_SLEEP"

        /** Asked for, but Android hasn't called it yet. Stopping it in between would crash the app. */
        private var isStarting = false
        private var isRunning = false
        private var refusedAt = 0L

        /** Starts or stops the service to match [wanted]. Being refused is normal in the background: it is tried again later. */
        fun follow(context: Context, wanted: Boolean) {
            val intent = Intent(context, AuraOverlayService::class.java)
            if (!wanted) {
                if (isRunning) { isRunning = false; runCatching { context.stopService(intent) } }
                return // one that is still starting sees for itself that it isn't needed
            }
            if (isRunning || isStarting) return
            val now = SystemClock.elapsedRealtime()
            if (refusedAt != 0L && now - refusedAt < 15_000L) return
            runCatching { context.startForegroundService(intent) }
                .onSuccess { isStarting = true; refusedAt = 0L }.onFailure { refusedAt = now }
        }

        /** Aura is on screen now, so Android allows it again. */
        fun forgive() { refusedAt = 0L }
    }
}
