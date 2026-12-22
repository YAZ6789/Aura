package com.aura.foldmusic.overlay

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.aura.foldmusic.rendering.EdgeLightOverlayView
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.ui.overlays.FloatingLyricsBarOverlayContent

/**
 * What Aura shows on top of other apps: the edge lights (open phone only) and the small lyrics bar.
 *
 * It belongs to the app rather than to [AuraOverlayService]. Android may refuse to start that service while Aura is in
 * the background, and the lights should neither crash nor stay dark because of it.
 */
class OverlayHost(private val context: Context, private val controller: AuraController) {

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val lifecycleOwner by lazy { OverlayLifecycleOwner().apply { onCreate() } }

    private var edgeLightView: EdgeLightOverlayView? = null
    private var floatingLyricsBarView: ComposeView? = null
    private var refusedAt = 0L

    init {
        context.registerComponentCallbacks(object : ComponentCallbacks {
            // Opening or closing the phone, also while another app is in front
            override fun onConfigurationChanged(newConfig: Configuration) {
                controller.updateFoldUnfoldedState(newConfig.screenWidthDp >= 580)
                edgeLightView?.let { v -> runCatching { windowManager.updateViewLayout(v, buildFullScreenEdgeOverlayParams()) } }
                sync()
            }

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        })
    }

    /** Puts a layer on the screen, or gives null when the phone won't have it; then it is left alone for a while. */
    private fun <V : View> add(params: WindowManager.LayoutParams, make: () -> V): V? {
        val now = SystemClock.elapsedRealtime()
        if (refusedAt != 0L && now - refusedAt < 10_000L) return null
        return runCatching { make().also { windowManager.addView(it, params) } }
            .onSuccess { refusedAt = 0L }.onFailure { refusedAt = now }.getOrNull()
    }

    fun sync() {
        if (!Settings.canDrawOverlays(context)) {
            removeAllOverlays()
            controller.setOverlayServiceRunning(false)
            return
        }
        val state = controller.uiState.value
        val gs = state.glowSettings

        // Check live configuration width so edge lights NEVER show on the closed cover screen,
        // and completely detach overlay whenever music isn't playing (so it never appears over movies!)
        val isUnfoldedNow = context.resources.configuration.screenWidthDp >= 580
        val hasActiveMusic = !gs.onlyGlowWhilePlaying || state.isPlaying
        val showEdge = gs.isEnabled && gs.showAcrossAllApps && hasActiveMusic && !state.isAppMinimized && isUnfoldedNow

        if (showEdge) {
            if (edgeLightView == null) {
                edgeLightView = add(buildFullScreenEdgeOverlayParams()) { EdgeLightOverlayView(context, controller.edgeLightState, overApps = true) }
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
                floatingLyricsBarView = add(params) { makeOverlayComposeView {
                    val ui by controller.uiState.collectAsState()
                    FloatingLyricsBarOverlayContent(
                        state = ui,
                        controller = controller,
                        onDragDeltaY = { dy ->
                            params.y = (params.y - dy.toInt()).coerceIn(dpToPx(24), dpToPx(620))
                            floatingLyricsBarView?.let { v -> runCatching { windowManager.updateViewLayout(v, params) } }
                        },
                        onDragEnd = {
                            controller.updateGlowSettings { it.copy(lyricsBarY = params.y) }
                        }
                    )
                } }
            }
        } else {
            removeViewSafely(floatingLyricsBarView)
            floatingLyricsBarView = null
        }

        // Aura draws the lights itself where this layer can't
        controller.setOverlayServiceRunning(gs.showAcrossAllApps && (!showEdge || edgeLightView != null))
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
        return ComposeView(context).apply {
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

    private fun dpToPx(dp: Int): Int = (dp * context.resources.displayMetrics.density).toInt()
}
