package com.aura.foldmusic.rendering

import com.aura.foldmusic.services.LiveBeat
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
import com.aura.foldmusic.models.RGBColor
import kotlin.math.abs
import kotlin.math.exp

/**
 * Draws one of the moving wallpapers and eases between colours when the song changes. It draws on a smaller canvas, and
 * rests while it can't be seen.
 */
class MotionBackdropView(context: Context) : View(context) {
    private var shader = RuntimeShader(MotionWallpaperShaders.source(MotionWallpaperShaders.SOFT_COLOR))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.shader = this@MotionBackdropView.shader
    }

    private var time = 40f
    private var drawnAt = 0L
    private var lastFrameNanos = 0L
    private val layer = SoftLayer()
    private val all = listOf(Rect())
    private var seen = true
    private var looping = false

    /** Something lies over all of it, so it holds still. */
    var resting = false
        set(value) { field = value; if (!value) wake() }
    var isPlaying = true
    /** Chosen to stand still: only another color or look still eases in, and then nothing is drawn any more. */
    var still = false
        set(value) { field = value; if (shownStrength < 0f) pace = if (value) 0f else 1f }
    private var pace = 1f
    private var settled = false

    var targetColors: Array<FloatArray> = RGBColor.defaultPalette.map { it.floatArray }.toTypedArray()
    var preset: Int = MotionWallpaperShaders.SOFT_COLOR
        set(value) {
            if (value == field) return
            field = value
            shader = RuntimeShader(MotionWallpaperShaders.source(value))
            paint.shader = shader
        }
    var ecoMode: Boolean = false
    var pieces = 0.4f
    var strength = 0.8f
    private var shownPieces = -1f
    private var shownStrength = -1f

    private val currentColors = Array(4) { i -> RGBColor.defaultPalette[i].floatArray.copyOf() }
    private var smoothedEnergy = 0f
    private var smoothedBass = 0f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            looping = isAttachedToWindow && seen && !resting && !(still && settled)
            if (!looping) { drawnAt = 0L; return }
            // The soft ones move so slowly that half the frames look the same
            val slow = ecoMode || !isPlaying || !hasWindowFocus() || MotionWallpaperShaders.shrink(preset) >= 3f
            if (frameTimeNanos - lastFrameNanos >= if (slow) 32_000_000L else 15_000_000L) {
                lastFrameNanos = frameTimeNanos
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Something about it may have changed. */
    fun wake() {
        settled = false
        if (looping || !isAttachedToWindow || !seen || resting) return
        looping = true
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        wake()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        seen = isVisible
        if (isVisible) wake()
    }

    override fun onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        looping = false
        layer.forget()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 1f || h <= 1f) return

        val now = SystemClock.elapsedRealtime()
        val dt = if (drawnAt == 0L) 0f else (now - drawnAt).coerceIn(0L, 100L) / 1000f
        drawnAt = now
        fun part(seconds: Float) = 1f - exp(-dt / seconds)
        pace += ((if (still) 0f else 1f) - pace) * part(0.5f)
        time += dt * pace
        val turning = part(0.45f)
        var left = 0f
        for (i in 0 until 4) {
            val t = if (i < targetColors.size) targetColors[i] else floatArrayOf(0.2f, 0.4f, 0.8f)
            for (c in 0 until 3) {
                left = maxOf(left, abs(t[c] - currentColors[i][c]))
                currentColors[i][c] += (t[c] - currentColors[i][c]) * turning
            }
        }
        smoothedEnergy += (LiveBeat.energy * pace - smoothedEnergy) * part(0.125f)
        smoothedBass += (LiveBeat.bass * pace - smoothedBass) * part(0.092f)

        shader.setFloatUniform("uResolution", w, h)
        shader.setFloatUniform("uTime", time)
        // New choices ease in, so you see what they do
        shownPieces = if (shownPieces < 0f) pieces else shownPieces + (pieces - shownPieces) * part(0.19f)
        shownStrength = if (shownStrength < 0f) strength else shownStrength + (strength - shownStrength) * part(0.15f)
        settled = maxOf(left, abs(pieces - shownPieces), abs(strength - shownStrength)) < 0.004f && pace < 0.01f && smoothedEnergy < 0.01f && smoothedBass < 0.01f
        shader.setFloatUniform("uPieces", shownPieces)
        shader.setFloatUniform("uStrength", shownStrength)
        shader.setFloatUniform("uAudioEnergy", smoothedEnergy)
        shader.setFloatUniform("uBassEnergy", smoothedBass)
        shader.setFloatUniform("uColor0", currentColors[0][0], currentColors[0][1], currentColors[0][2], 1f)
        shader.setFloatUniform("uColor1", currentColors[1][0], currentColors[1][1], currentColors[1][2], 1f)
        shader.setFloatUniform("uColor2", currentColors[2][0], currentColors[2][1], currentColors[2][2], 1f)
        shader.setFloatUniform("uColor3", currentColors[3][0], currentColors[3][1], currentColors[3][2], 1f)

        val shrink = MotionWallpaperShaders.shrink(preset)
        all[0].set(0, 0, width, height)
        if (canvas.isHardwareAccelerated) {
            layer.record(width, height, shrink, all, paint)
            layer.draw(canvas, shrink, all)
        } else canvas.drawRect(all[0], paint)
    }
}

@Composable
fun AgslMotionBackdrop(
    colors: List<RGBColor>,
    preset: Int,
    ecoMode: Boolean = false,
    modifier: Modifier = Modifier,
    pieces: Float = 0.4f,
    strength: Float = 1f,
    isPlaying: Boolean = true,
    resting: Boolean = false,
    still: Boolean = false
) {
    AndroidView(
        factory = { ctx -> MotionBackdropView(ctx) },
        update = { view ->
            val arr = Array(4) { idx ->
                colors.getOrElse(idx) { RGBColor.defaultPalette[idx] }.floatArray
            }
            view.targetColors = arr
            view.preset = preset
            view.ecoMode = ecoMode
            view.pieces = pieces
            view.strength = strength
            view.isPlaying = isPlaying
            view.still = still
            view.resting = resting
            view.wake()
        },
        modifier = modifier.fillMaxSize()
    )
}
