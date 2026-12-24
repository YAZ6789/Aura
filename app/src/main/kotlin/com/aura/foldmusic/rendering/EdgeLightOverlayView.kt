package com.aura.foldmusic.rendering

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.os.SystemClock
import android.view.Choreographer
import android.view.RoundedCorner
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.ceil

/**
 * Draws the edge lights, both inside Aura and as the layer over other apps, and lets touches through.
 * Everything heard is eased here on the clock of the screen, so the light flows evenly at any frame rate, and a beat
 * that was counted on starts on the very frame it falls on. It draws only the strips that shine, on a smaller canvas; less often while
 * something else has your attention, and not at all while nothing is lit.
 */
class EdgeLightOverlayView(
    context: Context,
    private val state: EdgeLightStateBox,
    /** The full-screen layer over every app, as opposed to the one inside Aura. */
    private val overApps: Boolean = false
) : View(context) {

    private var style = state.style
    /** Those used so far: making one takes longer than a frame. */
    private val shaders = HashMap<Int, RuntimeShader>()
    private fun shaderFor(style: Int) = shaders.getOrPut(style) { RuntimeShader(EdgeLightShaders.source(style)) }
    private var shader = shaderFor(style)
    private val paint = Paint().apply { this.shader = this@EdgeLightOverlayView.shader }

    private var lastFrameNanos = 0L
    private val motion = state.motion

    // ---- What has to be drawn ----

    private val layer = SoftLayer()
    private val parts = ArrayList<Rect>(4)
    /** For tests: everything, in full detail. */
    private var whole = false

    /** The layer over other apps can be cut down to the strip along the bottom; the picture is still as tall as this. */
    var screenHeight = 0
    /** Called when the light has settled along the bottom, or is about to leave it. */
    var onRoom: (() -> Unit)? = null
    private var atBottom = false

    /** Called once the light can really be seen here, so whoever drew it until now may stop. */
    var onShown: (() -> Unit)? = null

    /** How round the corners are, in pixels: as told, or as those of the screen are. */
    private var screenCorner = 0f
    private fun corner() = state.cornerRadiusDp?.let { it * resources.displayMetrics.density } ?: screenCorner
    private fun measureCorner() {
        screenCorner = display?.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius?.toFloat() ?: 0f
    }

    private fun reach(w: Int, h: Int) = minOf(w, h) * (0.010f + state.thickness * 0.050f)
    private fun depth(w: Int, h: Int) =
        ceil(reach(w, h) * EdgeLightShaders.shine(style) + corner() * 0.3f).toInt() + 8

    /** How tall the layer has to be on a screen this big, or null for all of it. */
    fun strip(w: Int, h: Int): Int? = if (overApps && atBottom && state.place == EdgeLightStateBox.BOTTOM) depth(w, h).coerceAtMost(h) else null

    private fun findParts(w: Int, h: Int) {
        parts.clear()
        val d = depth(w, h)
        if (whole || d * 2 >= minOf(w, h)) { parts += Rect(0, 0, w, h); return }
        val risen = motion.fill > 0f
        val top = risen && state.edgeMask < 2
        val bottom = state.edgeMask != 2 || motion.fill < 0.999f
        val from = if (top) d else 0
        val to = if (bottom) h - d else h
        if (top) parts += Rect(0, 0, w, d)
        if (bottom) parts += Rect(0, h - d, w, h)
        if (risen && state.edgeMask % 2 == 0) { parts += Rect(0, from, d, to); parts += Rect(w - d, from, w, to) }
    }

    private var seen = true
    private val wake: () -> Unit = { post { wakeUpIfNeeded() } }
    private var frameLoopActive = false
    private var askedAt = 0L
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            askedAt = SystemClock.uptimeMillis()
            if (!isAttachedToWindow || !seen) {
                frameLoopActive = false
                return
            }
            val minIntervalNs = when {
                (state.ecoModeActive || !state.isPlaying) && !motion.isMoving -> 32_000_000L
                state.calm && !motion.isMoving -> 24_000_000L
                else -> 15_000_000L
            }
            if (frameTimeNanos - lastFrameNanos >= minIntervalNs) {
                lastFrameNanos = frameTimeNanos
                invalidate()
            }
            if (motion.needsFrames) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                frameLoopActive = false
                motion.rest()
                invalidate() // Clear final frame
            }
        }
    }

    init {
        isClickable = false
        isFocusable = false
        setWillNotDraw(false)
    }

    fun wakeUpIfNeeded() {
        if (!isAttachedToWindow) return
        // Opening the phone swaps one screen for the other. Neither a frame that got lost on the way nor an old word
        // about being out of sight may keep the light asleep.
        if (!seen && isShown && windowVisibility == VISIBLE) seen = true
        val lost = frameLoopActive && SystemClock.uptimeMillis() - askedAt > 500L
        if ((!frameLoopActive || lost) && seen && motion.needsFrames) ask()
    }

    private fun ask() {
        frameLoopActive = true
        askedAt = SystemClock.uptimeMillis()
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        measureCorner()
        motion.begin()
        state.watchers.add(wake)
        ask()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        measureCorner() // the other screen has its own
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        seen = isVisible
        if (isVisible) wakeUpIfNeeded()
    }

    override fun onDetachedFromWindow() {
        layer.forget()
        state.watchers.remove(wake)
        frameLoopActive = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val across = width
        val tall = maxOf(height, screenHeight)
        val w = across.toFloat()
        val h = tall.toFloat()
        if (w <= 1f || h <= 1f) return

        motion.move()
        if (motion.isAtBottom != atBottom) { atBottom = motion.isAtBottom; onRoom?.let { post(it) } }
        // Drawn now, on the glass a frame or two later
        onShown?.let { onShown = null; postDelayed(it, 40L) }
        if (!motion.needsFrames) return

        if (state.style != style) {
            style = state.style
            shader = shaderFor(style)
            paint.shader = shader
            motion.newPattern()
        }
        motion.step()

        shader.setFloatUniform("uResolution", w, h)
        shader.setFloatUniform("uFlow", motion.flow)
        shader.setFloatUniform("uDirection", if (state.direction < 0f) -1f else 1f)
        shader.setFloatUniform("uIntensity", motion.intensity * motion.level)
        shader.setFloatUniform("uReach", reach(across, tall))
        shader.setFloatUniform("uSoftness", CRISP + (SOFT - CRISP) * state.feel.coerceIn(0f, 1f))
        shader.setFloatUniform("uCorner", corner().coerceIn(0f, minOf(w, h) * 0.25f))
        shader.setFloatUniform("uMask", state.edgeMask.toFloat())
        shader.setFloatUniform("uFill", motion.fill.let { it * it * (3f - 2f * it) })
        shader.setFloatUniform("uBeat", motion.beat)
        shader.setFloatUniform("uSwell", motion.swell)
        shader.setFloatUniform("uKick", motion.kick)
        shader.setFloatUniform("uBass", motion.bass)
        shader.setFloatUniform("uCut", EdgeLightShaders.depth(style))
        shader.setFloatUniform("uFollow", (if (state.follows > EdgeLightStateBox.VOICE) EdgeLightStateBox.BEAT else state.follows).toFloat())
        shader.setFloatUniform("uVoice", motion.voice)
        shader.setFloatUniform("uTune", motion.tune)
        shader.setFloatUniform("uMid", motion.mid)
        shader.setFloatUniform("uTreble", motion.treble)
        shader.setFloatUniform("uRings", motion.rings[0], motion.rings[1], motion.rings[2])
        shader.setFloatUniform("uRingPower", motion.ringPower[0], motion.ringPower[1], motion.ringPower[2])
        for (i in 0 until 4) motion.colors[i].let { shader.setFloatUniform(COLOR[i], it[0], it[1], it[2], 1f) }
        val bands = motion.bands
        // Neighbouring bands lean on each other a little, so waves stay round
        fun band(i: Int) = bands[i] * 0.6f + (bands[(i - 1).coerceAtLeast(0)] + bands[(i + 1).coerceAtMost(23)]) * 0.2f
        for (g in 0 until 6) shader.setFloatUniform(SPEC[g], band(g * 4), band(g * 4 + 1), band(g * 4 + 2), band(g * 4 + 3))

        findParts(across, tall)
        val shrink = if (whole) 1f else EdgeLightShaders.shrink(style, reach(across, tall))
        val saved = canvas.save()
        canvas.translate(0f, height - h) // cut down, the layer shows the bottom end of the picture
        if (shrink > 1.05f && canvas.isHardwareAccelerated) {
            layer.record(across, tall, shrink, parts, paint)
            layer.draw(canvas, shrink, parts)
        } else parts.forEach { canvas.drawRect(it, paint) }
        canvas.restoreToCount(saved)
    }

    private companion object {
        val COLOR = Array(4) { "uColor$it" }
        val SPEC = Array(6) { "uSpec$it" }

        /** How soft the light ends at both ends of Feel. */
        const val CRISP = 0.22f
        const val SOFT = 0.72f
    }
}

@Composable
fun InAppEdgeLightOverlay(
    state: EdgeLightStateBox,
    wakeTrigger: Any?,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx -> EdgeLightOverlayView(ctx, state) },
        update = { view -> wakeTrigger.let { view.wakeUpIfNeeded() } }, // read here, so that a change to it runs this
        modifier = modifier.fillMaxSize()
    )
}
