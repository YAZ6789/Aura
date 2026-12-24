package com.aura.foldmusic.ui.screens.decks

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A speaker in a metal ring that you can see the beat in. The paper cone is thrown out and swings back, its cap a little
 * further; the ring lights up and throws its light on the box around it, and a wave runs out from the rim. All of it is
 * drawn once and then only moved, so a beat costs next to nothing.
 */
@Composable
internal fun Speaker(design: CassetteDesign, colors: List<Color>, light: Color, motion: TapeMotion, modifier: Modifier) {
    val ring = when (design) {
        CassetteDesign.SPORT, CassetteDesign.HIFI -> Color(0xFF3A3D42)
        CassetteDesign.WHITE -> Color(0xFFDAD7CF)
        else -> Color(0xFFC9CDD2)
    }
    val paper = when (design) {
        CassetteDesign.HIFI -> Color(0xFFB07A3A)
        CassetteDesign.WHITE -> Color(0xFFBDBAB1)
        CassetteDesign.CLEAR -> Color(0xFF8E9AA5)
        else -> Color(0xFF34373C)
    }
    val cap = when (design) {
        CassetteDesign.CLEAR -> colors[0]
        CassetteDesign.CHROME, CassetteDesign.RED -> Color(0xFFC3C7CC)
        CassetteDesign.HIFI -> Color(0xFF1C1D20)
        else -> design.accent
    }
    Box(modifier.zIndex(-1f).drawWithCache {
        val r = size.minDimension / 2
        val metal = Brush.sweepGradient(listOf(ring.darker(0.25f), ring.lighter(0.55f), ring, ring.darker(0.35f), ring.lighter(0.35f), ring.darker(0.25f)))
        val rubber = Brush.radialGradient(0.70f to Color(0xFF0B0B0D), 0.79f to Color(0xFF3B3D42), 0.84f to Color(0xFF1A1B1E), 0.90f to Color(0xFF08080A), radius = r)
        val spill = Brush.radialGradient(0.60f to light, 0.72f to light.copy(alpha = 0.55f), 1f to Color.Transparent, radius = r * SPILL)
        val lamp = Brush.radialGradient(0.84f to Color.Transparent, 0.895f to light, 0.915f to light.lighter(0.72f), 0.935f to light, 0.985f to Color.Transparent, radius = r)
        val bright = light.lighter(0.45f)
        onDrawBehind {
            val hit = motion.flash.floatValue.coerceIn(0f, 1f)
            if (hit > 0.02f) drawCircle(spill, r * SPILL, alpha = hit)
            softShadow(Offset(center.x - r * 0.98f, center.y - r * 0.98f), Size(r * 1.96f, r * 1.96f), r * 0.98f, r * 0.08f, 0.50f)
            drawCircle(metal, r * 0.985f)
            drawCircle(Color.White.copy(alpha = 0.45f), r * 0.98f, style = Stroke(r * 0.008f))
            drawCircle(Color(0xFF060607), r * 0.905f)
            for (i in 0..5) {
                val a = (i * 60 + 30) * PI / 180
                screw(center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.945f), r * 0.024f, i * 47f)
            }
            drawCircle(rubber, r * 0.895f)
            if (hit > 0.02f) drawCircle(lamp, r, alpha = hit)
            val gone = motion.wave.floatValue
            if (gone < 1f) drawCircle(bright, r * (1f + 0.50f * gone), alpha = 0.90f * (1f - gone) * (1f - gone), style = Stroke(r * (0.075f - 0.05f * gone)))
        }
    }) {
        Box(Modifier.fillMaxSize().graphicsLayer { val s = 1f + 0.24f * motion.boom.floatValue; scaleX = s; scaleY = s }.drawWithCache {
            val center = size.center
            val r = size.minDimension / 2 * CONE
            // A paper cone: dark in its depth, light where it comes forward at the lower right
            val cone = Brush.radialGradient(0f to paper.darker(0.72f), 0.36f to paper.darker(0.58f), 0.78f to paper, 1f to paper.lighter(0.16f), center = center, radius = r)
            val sheen = Brush.sweepGradient(0f to Color.White.copy(alpha = 0.16f), 0.16f to Color.Transparent, 0.40f to Color.White.copy(alpha = 0.05f), 0.55f to Color.White.copy(alpha = 0.20f), 0.72f to Color.Transparent, 1f to Color.White.copy(alpha = 0.16f))
            // Pushed out, the paper comes up into the light
            val near = Brush.radialGradient(0.30f to light.copy(alpha = 0.10f), 0.75f to light.lighter(0.5f).copy(alpha = 0.42f), 1f to light.copy(alpha = 0.62f), center = center, radius = r)
            onDrawBehind {
                drawCircle(cone, r)
                for (i in 0..6) drawCircle(Color.Black.copy(alpha = 0.16f), r * (0.44f + i * 0.082f), style = Stroke(r * 0.007f))
                drawCircle(sheen, r)
                drawCircle(near, r, alpha = motion.flash.floatValue.coerceIn(0f, 1f))
                drawCircle(Color.Black.copy(alpha = 0.55f), r, style = Stroke(r * 0.016f))
            }
        })
        Box(Modifier.fillMaxSize().graphicsLayer { val s = 1f + 0.52f * motion.boom.floatValue; scaleX = s; scaleY = s }.drawWithCache {
            val center = size.center
            val r = size.minDimension / 2 * CONE
            val dome = Brush.radialGradient(listOf(cap.lighter(0.62f), cap, cap.darker(0.52f)), center - Offset(r * 0.10f, r * 0.13f), r * 0.44f)
            onDrawBehind {
                roundShadow(center + Offset(0f, r * 0.05f), r * 0.33f, r * 0.13f)
                drawCircle(dome, r * 0.33f)
                drawCircle(Color.White.copy(alpha = 0.26f), r * 0.325f, style = Stroke(r * 0.009f))
            }
        })
    }
}

/** How large the paper is, in radii of the speaker. The rubber around it leaves room to swing. */
private const val CONE = 0.705f
/** How far its light falls on the box. */
private const val SPILL = 1.60f
