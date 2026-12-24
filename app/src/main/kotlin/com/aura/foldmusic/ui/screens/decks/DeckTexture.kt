package com.aura.foldmusic.ui.screens.decks

import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import kotlin.math.sin
import kotlin.random.Random

internal fun Color.lighter(t: Float) = lerp(this, Color.White, t)
internal fun Color.darker(t: Float) = lerp(this, Color.Black, t)

/** A shadow with a soft edge, falling a little down from what stands at [at]. */
internal fun DrawScope.softShadow(at: Offset, size: Size, corner: Float, reach: Float, alpha: Float) {
    for (i in 9 downTo 1) {
        val g = reach * i / 9
        drawRoundRect(Color.Black.copy(alpha = alpha / 9), at - Offset(g, g - reach * 0.45f), Size(size.width + g * 2, size.height + g * 2), CornerRadius(corner + g))
    }
}

internal fun DrawScope.roundShadow(c: Offset, r: Float, reach: Float) {
    val edge = r / (r + reach)
    drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = 0.55f), edge to Color.Black.copy(alpha = 0.50f), 1f to Color.Transparent, center = c, radius = r + reach), r + reach, c)
}

/** The shadow the edge of an opening throws into it, fading towards the middle. Draw it inside a clip of the opening. */
internal fun DrawScope.softInside(hole: Rect, corner: Float, reach: Float, alpha: Float) {
    for (i in 1..9) drawRoundRect(Color.Black.copy(alpha = alpha / 9), hole.topLeft + Offset(0f, reach * 0.25f), hole.size, CornerRadius(corner), Stroke(reach * 2 * i / 9))
}

/** Small tiling grain textures, generated once, that keep large flat surfaces from looking digital. */
internal object DeckTexture {
    /** Bead-blasted aluminium / paper grain. */
    val blasted: ShaderBrush by lazy { tile(grain(160, 160, 7) { r, _, _ -> r.nextFloat() }) }

    /** Horizontal brushed metal. */
    val brushed: ShaderBrush by lazy {
        val rows = FloatArray(256) { Random(it * 31 + 5).nextFloat() }
        tile(grain(256, 256, 11) { r, _, y -> rows[y] * 0.75f + r.nextFloat() * 0.25f })
    }

    private fun tile(b: ImageBitmap) = ShaderBrush(ImageShader(b, TileMode.Repeated, TileMode.Repeated))

    private fun grain(w: Int, h: Int, seed: Int, f: (Random, Int, Int) -> Float): ImageBitmap {
        val r = Random(seed)
        val px = IntArray(w * h) { i ->
            val v = f(r, i % w, i / w)
            val a = (kotlin.math.abs(v - 0.5f) * 2f * 34f).toInt()
            if (v > 0.5f) (a shl 24) or 0xFFFFFF else (a shl 24)
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private var woodKey: Pair<Size, Color>? = null
    private var woodImage: ImageBitmap? = null

    /** Wood grain stretched over a plinth of the given size; the last one is kept. */
    fun wood(size: Size, base: Color): ImageBitmap {
        woodImage?.let { if (woodKey == size to base) return it }
        val w = 320
        val h = (w * size.height / size.width.coerceAtLeast(1f)).toInt().coerceIn(120, 760)
        val r = Random(21)
        val streak = FloatArray(w) { r.nextFloat() }
        val dark = base.darker(0.50f)
        val light = base.lighter(0.10f)
        val px = IntArray(w * h)
        for (y in 0 until h) {
            val yy = y / 107.0
            val bend = sin(yy * 1.3 + 0.6) * 9 + sin(yy * 3.1) * 2.5
            val drift = sin(0.35 * yy) * 0.8
            for (x in 0 until w) {
                val u = x * 0.5625 + bend
                val ring = sin(u * 0.21 + sin(u * 0.045 + yy * 0.35) * 5.2 + drift) * 0.5 + 0.5
                val f = (u * 2.4 + w) % w
                val i = f.toInt()
                val k = (f - i).toFloat()
                val fine = streak[i] * (1 - k) + streak[(i + 1) % w] * k
                val t = (ring * 0.58 + fine * 0.36 + r.nextFloat() * 0.06).toFloat().coerceIn(0f, 1f)
                fun mix(a: Float, b: Float) = ((a + (b - a) * t) * 255).toInt()
                px[y * w + x] = (0xFF shl 24) or (mix(dark.red, light.red) shl 16) or (mix(dark.green, light.green) shl 8) or mix(dark.blue, light.blue)
            }
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888).asImageBitmap().also {
            woodKey = size to base
            woodImage = it
        }
    }
}
