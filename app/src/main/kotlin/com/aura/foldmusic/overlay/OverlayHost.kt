package com.aura.foldmusic.overlay

import android.content.ComponentCallbacks
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Display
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
    private val main = Handler(Looper.getMainLooper())

    init {
        context.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) = screenChanged()

            @Deprecated("Deprecated in Java")
            override fun onLowMemory() = Unit
        })
        displays.registerDisplayListener(object : DisplayManager.DisplayListener {
            override fun onDisplayChanged(id: Int) { if (id == Display.DEFAULT_DISPLAY && screen() != knownScreen) screenChanged() }
            override fun onDisplayAdded(id: Int) = Unit
            override fun onDisplayRemoved(id: Int) = Unit
        }, main)
    }

    private val displays get() = context.getSystemService(DisplayManager::class.java)
    private var knownScreen = Point()

    /**
     * The screen that is lit right now. Asked of the display itself: the sizes an app is told in its configuration can
     * still be those of the other screen just after the phone was opened, and then the lights stayed dark.
     */
    private fun screen(): Point = Point().also {
        @Suppress("DEPRECATION") displays.getDisplay(Display.DEFAULT_DISPLAY)?.getRealSize(it)
    }

    /** The inner screen is nearly square, the cover never is. */
    fun isOpen(): Boolean = screen().let { it.x > 0 && maxOf(it.x, it.y) / minOf(it.x, it.y).toFloat() < 1.45f }

    /** Opening, closing or turning the phone, also while another app is in front. */
    private fun screenChanged() {
        knownScreen = screen()
        controller.screenChanged(isOpen())
        fit()
        sync()
    }

    /** Gives the light as much room as it needs: all of the screen, or only the strip along the bottom once it rests there. */
    private fun fit() {
        val v = edgeLightView ?: return
        val now = v.layoutParams as? WindowManager.LayoutParams ?: return
        val next = edgeParams(v)
        if (now.width != next.width || now.height != next.height || now.y != next.y) runCatching { windowManager.updateViewLayout(v, next) }
    }

    /** Puts a layer on the screen, or gives null when the phone won't have it; then it is left alone for a while. */
    private fun <V : View> add(params: WindowManager.LayoutParams, make: () -> V): V? {
        val now = SystemClock.elapsedRealtime()
        if (refusedAt != 0L && now - refusedAt < 10_000L) return null
        return runCatching { make().also { windowManager.addView(it, params) } }
            .onSuccess { refusedAt = 0L }.onFailure { refusedAt = now }.getOrNull()
    }

    fun sync() {
        val state = controller.uiState.value
        if (!state.canDrawOverlays) {
            removeAllOverlays()
            controller.setLightsOverApps(false)
            return
        }
        val gs = state.glowSettings

        if (controller.lights.value.overApps) {
            if (edgeLightView == null) {
                // Putting a layer up in the middle of opening the phone, while one screen is swapped for the other, is asking
                // for one that never shows: it goes up only once Aura is left
                edgeLightView = add(edgeParams(null)) {
                    EdgeLightOverlayView(context, controller.edgeLightState, overApps = true).apply {
                        onRoom = ::fit
                        screenHeight = screen().y
                        onShown = { if (edgeLightView === this) { shown = true; controller.setLightsOverApps(true) } }
                    }
                }
            } else {
                fit()
                edgeLightView?.wakeUpIfNeeded()
            }
        } else takeDown()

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
                var rest = 0f // the part of a pixel not moved yet, or a slow drag would never move it at all
                floatingLyricsBarView = add(params) { makeOverlayComposeView {
                    val ui by controller.uiState.collectAsState()
                    FloatingLyricsBarOverlayContent(
                        state = ui,
                        controller = controller,
                        onDragDeltaY = { dy ->
                            rest -= dy
                            val whole = rest.toInt()
                            rest -= whole
                            params.y = (params.y + whole).coerceIn(dpToPx(24), dpToPx(620))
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

        // As long as this layer can't really be seen, Aura draws the lights itself
        controller.setLightsOverApps(edgeLightView != null && shown)
    }

    /** The light has been drawn on this layer. */
    private var shown = false

    /** The layer goes away. Where Aura takes the light back, it stays a few frames longer, so nobody sees them change over. */
    private fun takeDown() {
        val old = edgeLightView ?: return
        edgeLightView = null
        shown = false
        if (controller.lights.value.isLit) main.postDelayed({ removeViewSafely(old) }, 70L) else removeViewSafely(old)
    }

    /**
     * Crucial Android 13-16 fix: fitInsetsTypes = 0 + FLAG_LAYOUT_IN_SCREEN + FLAG_LAYOUT_NO_LIMITS
     * + LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS ensures the edge light draws 100% flush to ALL 4 physical
     * edges behind both the status bar and the gesture navigation bar!
     */
    private fun edgeParams(v: EdgeLightOverlayView?): WindowManager.LayoutParams {
        val size = screen()
        v?.screenHeight = size.y
        // Before Android 14 the phone always slides a layer that moves to its new place, so there it keeps the whole screen
        val canJump = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        val tall = v?.takeIf { canJump }?.strip(size.x, size.y) ?: size.y
        return WindowManager.LayoutParams(
            size.x,
            tall,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = size.y - tall
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            // Cut down to the strip, the light must stay where it is instead of being seen sliding there from the top
            if (canJump) setCanPlayMoveAnimation(false)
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
        removeViewSafely(edgeLightView); edgeLightView = null; shown = false
        removeViewSafely(floatingLyricsBarView); floatingLyricsBarView = null
    }

    private fun removeViewSafely(v: View?) {
        if (v != null) runCatching { windowManager.removeView(v) }
    }

    private fun dpToPx(dp: Int): Int = (dp * context.resources.displayMetrics.density).toInt()
}
