package com.aura.foldmusic.rendering

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.viewinterop.AndroidView
import com.aura.foldmusic.models.RGBColor

/**
 * Draws one of the moving wallpapers and eases between colours when the song changes.
 */
class MotionBackdropView(context: Context) : View(context) {
    private var shader = RuntimeShader(MotionWallpaperShaders.source(MotionWallpaperShaders.SOFT_COLOR))
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.shader = this@MotionBackdropView.shader
    }

    private val startMs = SystemClock.elapsedRealtime()
    private var lastFrameNanos = 0L

    var targetColors: Array<FloatArray> = RGBColor.defaultPalette.map { it.floatArray }.toTypedArray()
    var preset: Int = MotionWallpaperShaders.SOFT_COLOR
        set(value) {
            if (value == field) return
            field = value
            shader = RuntimeShader(MotionWallpaperShaders.source(value))
            paint.shader = shader
        }
    var audioEnergy: Float = 0f
    var bassEnergy: Float = 0f
    var ecoMode: Boolean = false

    private val currentColors = Array(4) { i -> RGBColor.defaultPalette[i].floatArray.copyOf() }
    private var smoothedEnergy = 0f
    private var smoothedBass = 0f

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isAttachedToWindow) return
            val minIntervalNs = if (ecoMode) 33_000_000L else 16_000_000L
            if (frameTimeNanos - lastFrameNanos >= minIntervalNs) {
                lastFrameNanos = frameTimeNanos
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    override fun onDetachedFromWindow() {
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 1f || h <= 1f) return

        for (i in 0 until 4) {
            val t = if (i < targetColors.size) targetColors[i] else floatArrayOf(0.2f, 0.4f, 0.8f)
            currentColors[i][0] += (t[0] - currentColors[i][0]) * 0.035f
            currentColors[i][1] += (t[1] - currentColors[i][1]) * 0.035f
            currentColors[i][2] += (t[2] - currentColors[i][2]) * 0.035f
        }
        smoothedEnergy += (audioEnergy - smoothedEnergy) * 0.12f
        smoothedBass += (bassEnergy - smoothedBass) * 0.16f

        val elapsed = 40f + (SystemClock.elapsedRealtime() - startMs) / 1000f
        shader.setFloatUniform("uResolution", w, h)
        shader.setFloatUniform("uTime", elapsed)
        shader.setFloatUniform("uAudioEnergy", smoothedEnergy)
        shader.setFloatUniform("uBassEnergy", smoothedBass)
        shader.setFloatUniform("uColor0", currentColors[0][0], currentColors[0][1], currentColors[0][2], 1f)
        shader.setFloatUniform("uColor1", currentColors[1][0], currentColors[1][1], currentColors[1][2], 1f)
        shader.setFloatUniform("uColor2", currentColors[2][0], currentColors[2][1], currentColors[2][2], 1f)
        shader.setFloatUniform("uColor3", currentColors[3][0], currentColors[3][1], currentColors[3][2], 1f)

        canvas.drawRect(0f, 0f, w, h, paint)
    }
}

@Composable
fun AgslMotionBackdrop(
    colors: List<RGBColor>,
    preset: Int,
    audioEnergy: Float,
    bassEnergy: Float,
    ecoMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx -> MotionBackdropView(ctx) },
        update = { view ->
            val arr = Array(4) { idx ->
                colors.getOrElse(idx) { RGBColor.defaultPalette[idx] }.floatArray
            }
            view.targetColors = arr
            view.preset = preset
            view.audioEnergy = audioEnergy
            view.bassEnergy = bassEnergy
            view.ecoMode = ecoMode
        },
        modifier = modifier.fillMaxSize()
    )
}

/** One still frame of a moving wallpaper, cheap enough for a page full of thumbnails. */
@Composable
fun MotionBackdropStill(colors: List<RGBColor>, preset: Int, modifier: Modifier = Modifier, seconds: Float = 46f) {
    val brush = remember(colors, preset, seconds) {
        RuntimeShader(MotionWallpaperShaders.source(preset)).also { shader ->
            shader.setFloatUniform("uTime", seconds)
            shader.setFloatUniform("uAudioEnergy", 0.3f)
            shader.setFloatUniform("uBassEnergy", 0.2f)
            for (i in 0 until 4) {
                val c = colors.getOrElse(i) { RGBColor.defaultPalette[i] }.floatArray
                shader.setFloatUniform("uColor$i", c[0], c[1], c[2], 1f)
            }
        }
    }
    Spacer(modifier.drawWithCache {
        brush.setFloatUniform("uResolution", size.width, size.height)
        val fill = ShaderBrush(brush)
        onDrawBehind { drawRect(fill) }
    })
}
