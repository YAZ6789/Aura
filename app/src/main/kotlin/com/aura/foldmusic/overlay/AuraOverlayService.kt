package com.aura.foldmusic.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.aura.foldmusic.AuraApplication
import com.aura.foldmusic.MainActivity
import com.aura.foldmusic.rendering.EdgeLightOverlayView
import com.aura.foldmusic.ui.overlays.FloatingLyricsBarOverlayContent

/**
 * Clean, Z Fold 8-native System Overlay Service (NO Dynamic Island, NO desktop clutter):
 * 1) True 100% Full-Screen Click-Through AGSL Edge Lighting across all apps — UNFOLDED ONLY
 *    (automatically turns off when closed onto the cover screen, and uses fitInsetsTypes = 0
 *    so it reaches every single physical corner behind status & navigation bars!).
 * 2) Optional Floating Native Synced Lyrics Bar over Spotify / Apple Music / Home Screen.
 */
class AuraOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var lifecycleOwner: OverlayLifecycleOwner

    private var edgeLightView: EdgeLightOverlayView? = null
    private var floatingLyricsBarView: ComposeView? = null
    private var lyricsBarParams: WindowManager.LayoutParams? = null

    private val controller get() = AuraApplication.instance.controller

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }

        createNotificationChannel()
        startForeground(
            NOTIFICATION_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
        controller.setOverlayServiceRunning(true)
        syncOverlays()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY -> controller.togglePlayPause()
            ACTION_TOGGLE_LIGHTS -> controller.updateGlowSettings { it.copy(isEnabled = !it.isEnabled) }
            ACTION_SLEEP -> {
                controller.minimizeWholeApp()
                stopSelf()
                return START_NOT_STICKY
            }
        }
        syncOverlays()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Automatically detect unfolded vs closed cover screen even while another app is open!
        val unfolded = newConfig.screenWidthDp >= 580
        controller.updateFoldUnfoldedState(unfolded)
        edgeLightView?.let { v ->
            runCatching { windowManager.updateViewLayout(v, buildFullScreenEdgeOverlayParams()) }
        }
        syncOverlays()
    }

    override fun onDestroy() {
        removeAllOverlays()
        lifecycleOwner.onDestroy()
        controller.setOverlayServiceRunning(false)
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun syncOverlays() {
        if (!Settings.canDrawOverlays(this)) {
            removeAllOverlays()
            return
        }
        val state = controller.uiState.value
        val gs = state.glowSettings

        // Check live configuration width so edge lights NEVER show on the closed cover screen,
        // and completely detach overlay whenever music isn't playing (so it never appears over movies!)
        val isUnfoldedNow = resources.configuration.screenWidthDp >= 580
        val hasActiveMusic = !gs.onlyGlowWhilePlaying || state.isPlaying
        val showEdge = gs.isEnabled && gs.showAcrossAllApps && hasActiveMusic && !state.isAppMinimized && isUnfoldedNow

        if (showEdge) {
            if (edgeLightView == null) {
                val view = EdgeLightOverlayView(this, controller.edgeLightState)
                runCatching { windowManager.addView(view, buildFullScreenEdgeOverlayParams()) }
                edgeLightView = view
            } else {
                edgeLightView?.wakeUpIfNeeded()
            }
        } else {
            removeViewSafely(edgeLightView)
            edgeLightView = null
        }

        // Optional System-Wide Floating Native Synced Lyrics Bar
        val showLyricsBar = gs.showFloatingLyricsBar && !state.isAppMinimized
        if (showLyricsBar) {
            if (floatingLyricsBarView == null) {
                val defaultY = dpToPx(86)
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = gs.lyricsBarY ?: defaultY
                }
                lyricsBarParams = params
                val cv = makeOverlayComposeView {
                    val ui by controller.uiState.collectAsState()
                    FloatingLyricsBarOverlayContent(
                        state = ui,
                        controller = controller,
                        onDragDeltaY = { dy ->
                            params.y = (params.y - dy.toInt()).coerceIn(dpToPx(24), dpToPx(620))
                            runCatching { windowManager.updateViewLayout(floatingLyricsBarView, params) }
                        },
                        onDragEnd = {
                            controller.updateGlowSettings { it.copy(lyricsBarY = params.y) }
                        }
                    )
                }
                runCatching { windowManager.addView(cv, params) }
                floatingLyricsBarView = cv
            }
        } else {
            removeViewSafely(floatingLyricsBarView)
            floatingLyricsBarView = null
        }
    }

    /**
     * Crucial Android 13-16 fix: fitInsetsTypes = 0 + FLAG_LAYOUT_IN_SCREEN + FLAG_LAYOUT_NO_LIMITS
     * + LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS ensures the edge light draws 100% flush to ALL 4 physical
     * edges behind both the status bar and the gesture navigation bar!
     */
    private fun buildFullScreenEdgeOverlayParams(): WindowManager.LayoutParams {
        val bounds = windowManager.maximumWindowMetrics.bounds
        return WindowManager.LayoutParams(
            bounds.width(),
            bounds.height(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    private fun makeOverlayComposeView(content: @androidx.compose.runtime.Composable () -> Unit): ComposeView {
        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)
            setContent(content)
        }
    }

    private fun removeAllOverlays() {
        removeViewSafely(edgeLightView); edgeLightView = null
        removeViewSafely(floatingLyricsBarView); floatingLyricsBarView = null
    }

    private fun removeViewSafely(v: View?) {
        if (v != null) runCatching { windowManager.removeView(v) }
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).toInt()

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

        @Volatile
        var instance: AuraOverlayService? = null
            private set
    }
}
