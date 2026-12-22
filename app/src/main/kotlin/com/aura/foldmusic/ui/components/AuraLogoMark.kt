package com.aura.foldmusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Aura's logo: half a record, half the sound leaving it, folded at the hinge. */
object AuraMark {
    val Ink = Color(0xFF111216)
    val Record = Color(0xFFFFF3E0)
    val Waves = listOf(Color(0xFFFFB23E), Color(0xFFFF6A3D), Color(0xFFE8336D))

    // Sizes as fractions of the mark's radius
    const val GAP = 0.059f
    const val HOLE = 0.193f
    const val STROKE = 0.207f
    val WAVE_RADII = listOf(0.326f, 0.611f, 0.896f)

    /** The left half of a record with its hole, around [center]. */
    fun halfRecord(center: Offset, r: Float): Path = Path().apply {
        val x = center.x - r * GAP
        moveTo(x, center.y - r)
        arcTo(Rect(Offset(x, center.y), r), 270f, -180f, false)
        lineTo(x, center.y + r * HOLE)
        arcTo(Rect(Offset(x, center.y), r * HOLE), 90f, 180f, false)
        close()
    }

    /** One of the three waves; [open] 0..1 swings it out from the hinge. */
    fun DrawScope.wave(index: Int, center: Offset, r: Float, open: Float, color: Color = Waves[index], alpha: Float = 1f) {
        if (open <= 0f) return
        val x = center.x + r * GAP
        val radius = r * WAVE_RADII[index]
        drawPath(
            Path().apply {
                val half = r * STROKE / 2
                fun oval(q: Float) = Rect(x - q * open, center.y - q, x + q * open, center.y + q)
                moveTo(x, center.y - radius - half)
                arcTo(oval(radius + half), 270f, 180f, false)
                lineTo(x, center.y + radius - half)
                arcTo(oval(radius - half), 90f, -180f, false)
                close()
            },
            color, alpha
        )
    }

    /** "aura" drawn with the same arcs as the mark. [letter] gives each letter's progress. */
    fun DrawScope.wordmark(center: Offset, height: Float, color: Color, letter: (Int) -> Float) {
        val r = height / 2
        val w = height * 0.215f
        val q = r - w / 2
        val step = floatArrayOf(0f, height + height * 0.36f, height * 2.66f, height * 3.42f)
        val total = height * 4.42f
        val left = center.x - total / 2
        for (i in 0..3) {
            val p = letter(i)
            if (p <= 0f) continue
            val x = left + step[i]
            val y = center.y + (1f - p) * height * 0.7f
            val c = Offset(x + r, y)
            val path = Path()
            when (i) {
                0, 3 -> { // a: a ring and its stem
                    path.addOval(Rect(c, q))
                    path.moveTo(x + height - w / 2, y - r); path.lineTo(x + height - w / 2, y + r)
                }
                1 -> { // u
                    path.moveTo(x + w / 2, y - r); path.lineTo(x + w / 2, y)
                    path.arcTo(Rect(c, q), 180f, -180f, false); path.lineTo(x + height - w / 2, y - r)
                    path.moveTo(x + height - w / 2, y); path.lineTo(x + height - w / 2, y + r)
                }
                else -> { // r
                    path.moveTo(x + w / 2, y + r); path.lineTo(x + w / 2, y - r)
                    path.moveTo(x + w / 2, y); path.arcTo(Rect(c, q), 180f, 108f, false)
                }
            }
            drawPath(path, color, alpha = p.coerceIn(0f, 1f), style = Stroke(w))
        }
    }
}

/** The logo as a small rounded tile, like the app's icon. */
@Composable
fun AuraLogoBadge(size: Dp = 28.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        drawRoundRect(AuraMark.Ink, cornerRadius = CornerRadius(this.size.width * 0.26f))
        val r = this.size.width * 0.375f
        drawPath(AuraMark.halfRecord(center, r), AuraMark.Record)
        with(AuraMark) { for (i in 0..2) wave(i, center, r, 1f) }
    }
}
