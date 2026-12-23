package com.aura.foldmusic.rendering

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.sin

/**
 * Draws the edge lights, both inside Aura and as the layer over other apps, and lets touches through.
 * The sound arrives in steps, about twenty times a second; everything is eased here on the clock of the screen, so the
 * light flows evenly at any frame rate. It draws only the strips that shine, on a smaller canvas; less often while
 * something else has your attention, and not at all while nothing is lit.
 */
class EdgeLightOverlayView(
    context: Context,
    private val state: EdgeLightStateBox,
    /** The full-screen layer over every app, as opposed to the one inside Aura. */
    private val overApps: Boolean = false
) : View(context) {

    private var style = state.style
    private var shader = RuntimeShader(EdgeLightShaders.source(style))
    private val paint = Paint().apply { this.shader = this@EdgeLightOverlayView.shader }

    private var lastFrameNanos = 0L
    private var drawnAt = 0L
    private var flow = 0f
    private var tempo = 1f

    private val currentColors = Array(4) { i -> state.targetColors[i].copyOf() }
    private var beat = 0f
    private var swell = 0f
    private var kick = 0f
    private var bass = 0.08f
    private var mid = 0f
    private var treble = 0f
    private val bands = FloatArray(24) { 0.05f }

    // The last three beats, each travelling its own way: how far (0 to 1) and how strong
    private val rings = FloatArray(3) { 1f }
    private val ringPower = FloatArray(3)
    private var nextRing = 0
    private var usualBeat = 0.2f
    private var sinceRing = 10f
    private var currentIntensity = 0f

    // How far up the light reaches (0 = only the bottom, 1 = all the way to the top middle) and how strong it is
    private var fill = if (state.place == EdgeLightStateBox.FULL) 1f else 0f
    private var level = if (state.place == EdgeLightStateBox.HIDDEN) 0f else 1f
    private var movedAt = 0L

    private fun hidden() = state.place == EdgeLightStateBox.HIDDEN || (overApps && state.isLaptop)
    private fun dark() = hidden() && level <= 0f
    private fun needsFrames() = !dark() && (state.shouldGlow() || currentIntensity >= 0.004f)

    private fun moveLight() {
        val now = SystemClock.elapsedRealtime()
        val dt = if (movedAt == 0L) 0f else (now - movedAt).coerceAtMost(60L) / 1000f
        movedAt = now
        fun toward(v: Float, to: Float, seconds: Float) = if (v < to) minOf(to, v + dt / seconds) else maxOf(to, v - dt / seconds)
        when {
            hidden() -> { level = toward(level, 0f, 0.35f); if (level <= 0f) fill = 0f }
            state.place == EdgeLightStateBox.BOTTOM -> { level = toward(level, 1f, 0.6f); fill = toward(fill, 0f, 2.6f) }
            else -> { level = toward(level, 1f, 0.5f); fill = toward(fill, 1f, 1.5f) }
        }
    }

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

    /** Takes over from the light inside Aura: starts all around, and sinks to where it belongs from there. */
    fun startFull() { fill = 1f; level = 1f }

    private fun reach(w: Int, h: Int) = minOf(w, h) * (0.010f + state.thickness * 0.050f)
    private fun depth(w: Int, h: Int) =
        ceil(reach(w, h) * EdgeLightShaders.shine(style) + state.cornerRadiusDp * resources.displayMetrics.density * 0.3f).toInt() + 8

    /** How tall the layer has to be on a screen this big, or null for all of it. */
    fun strip(w: Int, h: Int): Int? = if (overApps && atBottom && state.place == EdgeLightStateBox.BOTTOM) depth(w, h).coerceAtMost(h) else null

    private fun findParts(w: Int, h: Int) {
        parts.clear()
        val d = depth(w, h)
        if (whole || d * 2 >= minOf(w, h)) { parts += Rect(0, 0, w, h); return }
        val risen = fill > 0f
        val top = risen && state.edgeMask < 2
        val bottom = state.edgeMask != 2 || fill < 0.999f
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
                state.ecoModeActive || !state.isPlaying -> 32_000_000L
                state.calm -> 24_000_000L
                else -> 15_000_000L
            }
            if (frameTimeNanos - lastFrameNanos >= minIntervalNs) {
                lastFrameNanos = frameTimeNanos
                invalidate()
            }
            if (needsFrames()) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                frameLoopActive = false
                movedAt = 0L
                drawnAt = 0L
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
        if ((!frameLoopActive || lost) && seen && needsFrames()) ask()
    }

    private fun ask() {
        frameLoopActive = true
        askedAt = SystemClock.uptimeMillis()
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        state.watchers.add(wake)
        ask()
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

        moveLight()
        val settled = state.place == EdgeLightStateBox.BOTTOM && fill <= 0f
        if (settled != atBottom) { atBottom = settled; onRoom?.let { post(it) } }
        if (dark()) return
        val shouldGlow = state.shouldGlow()
        if (!shouldGlow && currentIntensity < 0.004f) {
            currentIntensity = 0f
            return
        }

        step()

        val density = resources.displayMetrics.density
        shader.setFloatUniform("uResolution", w, h)
        shader.setFloatUniform("uFlow", flow)
        shader.setFloatUniform("uDirection", if (state.direction < 0f) -1f else 1f)
        shader.setFloatUniform("uIntensity", currentIntensity * level)
        shader.setFloatUniform("uReach", reach(across, tall))
        shader.setFloatUniform("uSoftness", state.softness.coerceIn(0f, 1f))
        shader.setFloatUniform("uCorner", (state.cornerRadiusDp * density).coerceIn(0f, minOf(w, h) * 0.25f))
        shader.setFloatUniform("uMask", state.edgeMask.toFloat())
        shader.setFloatUniform("uFill", fill * fill * (3f - 2f * fill))
        shader.setFloatUniform("uBeat", beat)
        shader.setFloatUniform("uSwell", swell)
        shader.setFloatUniform("uKick", kick)
        shader.setFloatUniform("uBass", bass)
        shader.setFloatUniform("uCut", EdgeLightShaders.depth(style))
        shader.setFloatUniform("uMid", mid)
        shader.setFloatUniform("uTreble", treble)
        shader.setFloatUniform("uRings", rings[0], rings[1], rings[2])
        shader.setFloatUniform("uRingPower", ringPower[0], ringPower[1], ringPower[2])
        for (i in 0 until 4) shader.setFloatUniform(COLOR[i], currentColors[i][0], currentColors[i][1], currentColors[i][2], 1f)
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

    /** Moves everything on by the time since the last frame. */
    private fun step() {
        val now = SystemClock.elapsedRealtime()
        val dt = if (drawnAt == 0L) 0f else (now - drawnAt).coerceIn(0L, 100L) / 1000f
        drawnAt = now
        if (state.style != style) {
            style = state.style
            shader = RuntimeShader(EdgeLightShaders.source(style))
            paint.shader = shader
            currentIntensity *= 0.15f // the new one fades in
        }
        listen(dt, state.shouldGlow())
    }

    /** Eases everything towards what is heard now: quick to rise, slow to sink. */
    private fun listen(dt: Float, shouldGlow: Boolean) {
        fun ease(v: Float, to: Float, up: Float, down: Float = up) = v + (to - v) * (1f - exp(-dt / (if (to > v) up else down)))

        for (i in 0 until 4) for (c in 0 until 3) {
            val t = state.targetColors.getOrNull(i)?.getOrNull(c) ?: 0.7f
            currentColors[i][c] = ease(currentColors[i][c], t, 0.28f)
        }
        currentIntensity = ease(currentIntensity, if (shouldGlow) state.intensity else 0f, 0.16f)

        val hears = state.audioReactive && state.isPlaying
        val pulse = if (hears) state.beatPulse else 0f
        beat = ease(beat, pulse, 0.020f, 0.15f)
        kick = ease(kick, pulse, 0.008f, 0.055f)
        bass = ease(bass, if (hears) state.swell else 0.08f, 0.012f, 0.060f)
        swell = ease(swell, if (hears) state.swell else 0.10f, 0.070f, 0.30f)
        mid = ease(mid, if (hears) state.midEnergy else 0.10f, 0.080f, 0.25f)
        treble = ease(treble, if (hears) state.trebleEnergy else 0.15f, 0.050f, 0.22f)
        tempo = ease(tempo, if (hears) (0.72f + 0.28f * state.tempo / 120f) * (0.85f + 0.45f * state.audioEnergy) else 0.6f, 0.8f)
        flow = (flow + dt * (state.speed / 0.65f) * tempo * if (state.direction < 0f) -1f else 1f) % 8192f

        val live = state.spectrumBands
        for (i in 0 until 24) {
            // High notes are always weaker, so they get a little help; at rest a slow swell keeps the waves alive
            val to = if (hears) ((live.getOrNull(i) ?: 0f) * (0.86f + i * 0.030f)).coerceAtMost(1f) else 0.10f + 0.06f * sin(flow * 0.7f + i * 0.55f)
            bands[i] = ease(bands[i], to, 0.055f, 0.24f)
        }

        // A beat stands out from the ones before it; without music, a quiet one now and then
        sinceRing += dt
        val strong = pulse > 0.30f && pulse > usualBeat + 0.16f && sinceRing > 0.30f
        usualBeat = ease(usualBeat, pulse, 0.45f)
        if (strong || (!hears && sinceRing > 3.4f) || (hears && sinceRing > 2.6f)) {
            sinceRing = 0f
            rings[nextRing] = 0f
            ringPower[nextRing] = if (strong) 0.55f + 0.45f * pulse else 0.38f
            nextRing = (nextRing + 1) % 3
        }
        val pace = 0.62f + 0.38f * (state.speed / 0.65f)
        for (i in 0 until 3) rings[i] = (rings[i] + dt * pace / 1.25f).coerceAtMost(1f)
    }

    private companion object {
        val COLOR = Array(4) { "uColor$it" }
        val SPEC = Array(6) { "uSpec$it" }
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
