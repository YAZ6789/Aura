package com.aura.foldmusic.rendering

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Hardware-accelerated click-through View rendering all 10 AGSL Screen-Edge Lighting shaders.
 * Used BOTH inside MainActivity AND inside the system-wide WindowManager overlay across all apps!
 * Automatically drops to 30fps in Battery Eco Mode and pauses to 0% GPU when lights fade out.
 */
class EdgeLightOverlayView(
    context: Context,
    private val state: EdgeLightStateBox,
    /** The full-screen layer over every app, as opposed to the one inside Aura. */
    private val overApps: Boolean = false
) : View(context) {

    private val shader = RuntimeShader(AuraAgslShaders.EDGE_LIGHTS_AGSL)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.shader = this@EdgeLightOverlayView.shader
    }

    private val startMs = SystemClock.elapsedRealtime()
    private var lastFrameNanos = 0L

    private val currentColors = Array(4) { i -> state.targetColors[i].copyOf() }
    private var smoothedEnergy = 0f
    private var smoothedBass = 0f
    private var smoothedMid = 0f
    private var smoothedTreble = 0f
    private var smoothedPulse = 0f
    private val smoothedBands = FloatArray(24) { 0.05f }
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

    private val wake: () -> Unit = { post { wakeUpIfNeeded() } }
    private var frameLoopActive = false
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isAttachedToWindow) {
                frameLoopActive = false
                return
            }
            val minIntervalNs = if (state.ecoModeActive) 33_000_000L else 15_000_000L
            if (frameTimeNanos - lastFrameNanos >= minIntervalNs) {
                lastFrameNanos = frameTimeNanos
                invalidate()
            }
            if (needsFrames()) {
                Choreographer.getInstance().postFrameCallback(this)
            } else {
                frameLoopActive = false
                movedAt = 0L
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
        if (!frameLoopActive && isAttachedToWindow && needsFrames()) {
            frameLoopActive = true
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        state.watchers.add(wake)
        frameLoopActive = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onDetachedFromWindow() {
        state.watchers.remove(wake)
        frameLoopActive = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 1f || h <= 1f) return

        moveLight()
        if (dark()) return
        val shouldGlow = state.shouldGlow()
        if (!shouldGlow && currentIntensity < 0.004f) {
            currentIntensity = 0f
            return
        }

        val targets = state.targetColors
        for (i in 0 until 4) {
            val t = if (i < targets.size) targets[i] else floatArrayOf(0.7f, 0.7f, 0.7f)
            currentColors[i][0] += (t[0] - currentColors[i][0]) * 0.06f
            currentColors[i][1] += (t[1] - currentColors[i][1]) * 0.06f
            currentColors[i][2] += (t[2] - currentColors[i][2]) * 0.06f
        }

        val targetIntensity = if (shouldGlow) state.intensity else 0f
        currentIntensity += (targetIntensity - currentIntensity) * 0.11f

        val active = state.audioReactive && state.isPlaying
        val tEnergy = if (active) state.audioEnergy else 0.12f
        val tBass = if (active) state.bassEnergy else 0.08f
        val tMid = if (active) state.midEnergy else 0.08f
        val tTreble = if (active) state.trebleEnergy else 0.08f
        val tPulse = if (active) state.beatPulse else 0.0f

        smoothedEnergy += (tEnergy - smoothedEnergy) * (if (tEnergy > smoothedEnergy) 0.55f else 0.18f)
        smoothedBass += (tBass - smoothedBass) * (if (tBass > smoothedBass) 0.68f else 0.22f)
        smoothedMid += (tMid - smoothedMid) * 0.30f
        smoothedTreble += (tTreble - smoothedTreble) * 0.34f
        smoothedPulse += (tPulse - smoothedPulse) * (if (tPulse > smoothedPulse) 0.88f else 0.24f)

        val liveBands = state.spectrumBands
        for (i in 0 until 24) {
            val targetBand = if (active && i < liveBands.size) liveBands[i] else 0.08f
            val alpha = if (targetBand > smoothedBands[i]) 0.52f else 0.20f
            smoothedBands[i] += (targetBand - smoothedBands[i]) * alpha
        }

        val elapsed = (SystemClock.elapsedRealtime() - startMs) / 1000f
        val density = resources.displayMetrics.density

        shader.setFloatUniform("uResolution", w, h)
        shader.setFloatUniform("uTime", elapsed)
        shader.setFloatUniform("uIntensity", currentIntensity * level)
        shader.setFloatUniform("uFill", fill * fill * (3f - 2f * fill))
        shader.setFloatUniform("uThickness", state.thickness)
        shader.setFloatUniform("uSpeed", state.speed)
        shader.setFloatUniform("uAudioEnergy", smoothedEnergy)
        shader.setFloatUniform("uBassEnergy", smoothedBass)
        shader.setFloatUniform("uMidEnergy", smoothedMid)
        shader.setFloatUniform("uTrebleEnergy", smoothedTreble)
        shader.setFloatUniform("uBeatPulse", smoothedPulse)
        shader.setFloatUniform("uBeatPhase", state.beatPhase)
        shader.setFloatUniform("uCornerRadius", state.cornerRadiusDp * density)
        shader.setFloatUniform("uSoftness", state.softness)
        shader.setFloatUniform("uDirection", state.direction)
        shader.setFloatUniform("uStyle", state.style.toFloat())
        shader.setFloatUniform("uEdgeMask", state.edgeMask.toFloat())

        shader.setFloatUniform("uColor0", currentColors[0][0], currentColors[0][1], currentColors[0][2], 1f)
        shader.setFloatUniform("uColor1", currentColors[1][0], currentColors[1][1], currentColors[1][2], 1f)
        shader.setFloatUniform("uColor2", currentColors[2][0], currentColors[2][1], currentColors[2][2], 1f)
        shader.setFloatUniform("uColor3", currentColors[3][0], currentColors[3][1], currentColors[3][2], 1f)

        shader.setFloatUniform("uSpec0", smoothedBands[0], smoothedBands[1], smoothedBands[2], smoothedBands[3])
        shader.setFloatUniform("uSpec1", smoothedBands[4], smoothedBands[5], smoothedBands[6], smoothedBands[7])
        shader.setFloatUniform("uSpec2", smoothedBands[8], smoothedBands[9], smoothedBands[10], smoothedBands[11])
        shader.setFloatUniform("uSpec3", smoothedBands[12], smoothedBands[13], smoothedBands[14], smoothedBands[15])
        shader.setFloatUniform("uSpec4", smoothedBands[16], smoothedBands[17], smoothedBands[18], smoothedBands[19])
        shader.setFloatUniform("uSpec5", smoothedBands[20], smoothedBands[21], smoothedBands[22], smoothedBands[23])

        canvas.drawRect(0f, 0f, w, h, paint)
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
        update = { view -> view.wakeUpIfNeeded() },
        modifier = modifier.fillMaxSize()
    )
}
