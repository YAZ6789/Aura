package com.aura.foldmusic.ui.screens

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import com.aura.foldmusic.ui.components.AuraMark
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min

/** When things happen, in milliseconds. The haptics in AuraHaptics.opening() follow the same score from [LAND]. */
internal object OpeningScore {
    const val LAND = 260f
    val WAVES = floatArrayOf(LAND + 250f, LAND + 370f, LAND + 490f)
    const val WORD = LAND + 520f
    const val PART = 1430f
    const val END = 1900f

    /** Coming back to a running app: starts with the finished logo and parts straight away. */
    const val SHORT_FROM = 1020f
}

/**
 * The opening: a folded record lands, opens at the hinge, and three waves of colour leave it. Then the whole
 * screen parts down the middle, like the phone, and the app is behind it. A tap skips to the parting.
 *
 * [onReveal] gets 0..1 while the screen parts, so the app can come forward behind it.
 */
@Composable
fun AuraOpeningView(
    glow: List<Color>,
    short: Boolean,
    onLand: () -> Unit,
    onReveal: (Float) -> Unit,
    onDone: () -> Unit,
    /** Holds the animation at one moment; used to take pictures of it. */
    frozenAt: Float? = null
) {
    var t by remember { mutableFloatStateOf(frozenAt ?: if (short) OpeningScore.SHORT_FROM else 0f) }
    val land by rememberUpdatedState(onLand)
    val reveal by rememberUpdatedState(onReveal)
    val done by rememberUpdatedState(onDone)

    LaunchedEffect(Unit) {
        if (frozenAt != null) return@LaunchedEffect
        // Let the app behind finish its first, slowest frames before anything moves
        repeat(3) { withFrameNanos { } }
        var last = withFrameNanos { it }
        var landed = false
        if (short) { land(); landed = true }
        while (t < OpeningScore.END) {
            withFrameNanos { now ->
                t += ((now - last) / 1e6f).coerceAtMost(34f)
                last = now
            }
            if (!landed && t >= OpeningScore.LAND) { landed = true; land() }
            if (t > OpeningScore.PART) reveal(part(t))
        }
        reveal(1f)
        done()
    }

    Canvas(
        Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { if (t < OpeningScore.PART) t = OpeningScore.PART } }
    ) {
        val open = part(t)
        if (open <= 0f) scene(t, glow) else {
            val half = size.width / 2
            // Each half takes its side of the picture with it, with a little shade at the seam
            clipRect(right = half - half * open) { translate(-half * open) { scene(t, glow); seam(open, -1) } }
            clipRect(left = half + half * open) { translate(half * open) { scene(t, glow); seam(open, 1) } }
        }
    }
}

private val Drop = CubicBezierEasing(0.5f, 0f, 0.9f, 0.6f)
private val Part = CubicBezierEasing(0.72f, 0f, 0.18f, 1f)

private fun part(t: Float) = Part.transform(((t - OpeningScore.PART) / (OpeningScore.END - OpeningScore.PART)).coerceIn(0f, 1f))

/** 0 to 1 with one soft overshoot, like something light on a good hinge. */
private fun swing(ms: Float): Float = if (ms <= 0f) 0f else 1f - exp(-ms / 95f) * cos(ms / 340f * PI.toFloat() * 1.5f)

private fun DrawScope.seam(open: Float, side: Int) {
    val x = size.width / 2
    val w = size.width * 0.07f
    val shade = listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f * open))
    if (side < 0) drawRect(Brush.horizontalGradient(shade, x - w, x), Offset(x - w, 0f), size.copy(width = w))
    else drawRect(Brush.horizontalGradient(shade.reversed(), x, x + w), Offset(x, 0f), size.copy(width = w))
}

private fun DrawScope.scene(t: Float, glow: List<Color>) {
    drawRect(AuraMark.Ink)
    val side = min(size.width, size.height)
    val r = side * 0.21f
    val c = Offset(center.x, center.y - side * 0.045f)
    val far = hypot(size.width, size.height) / 2

    // Colour washes out from the logo with every wave; the last one stays as a glow in the music's own colours
    for (i in 0..2) {
        val ms = t - OpeningScore.WAVES[i]
        if (ms <= 0f) continue
        val p = 1f - exp(-ms / 330f)
        val color = AuraMark.Waves[i]
        val reach = r + (far - r) * p
        drawCircle(
            Brush.radialGradient(0f to Color.Transparent, 0.62f to Color.Transparent, 0.93f to color.copy(alpha = 0.62f * (1f - p)), 1f to Color.Transparent, center = c, radius = reach),
            reach, c
        )
        drawCircle(color.copy(alpha = (1f - p) * 0.55f), reach * 0.94f, c, style = Stroke(r * 0.03f * (1.4f - p)))
        val mood = glow.getOrElse(i) { color }
        val at = c + Offset(((i - 1) * side * 0.34f), (if (i == 1) -1 else 1) * side * 0.26f)
        drawCircle(Brush.radialGradient(listOf(mood.copy(alpha = 0.52f * p), Color.Transparent), at, side * 0.72f), side * 0.72f, at)
    }

    // The record falls in, small bounce when it lands
    val fall = Drop.transform((t / OpeningScore.LAND).coerceIn(0f, 1f))
    val since = t - OpeningScore.LAND
    val bounce = if (since > 0f) exp(-since / 80f) * cos(since / 38f) * 0.045f else 0f
    val zoom = 1.75f - 0.75f * fall - bounce
    val depth = ((t - OpeningScore.WAVES[0]) / 300f).coerceIn(0f, 1f) // no shadow where the right half has yet to open
    val shown = (t / 170f).coerceIn(0f, 1f)
    drawCircle(
        Brush.radialGradient(0f to Color.Black.copy(alpha = 0.40f * depth), 0.75f to Color.Black.copy(alpha = 0.26f * depth), 1f to Color.Transparent, center = c + Offset(0f, r * 0.10f), radius = r * 1.25f),
        r * 1.25f, c + Offset(0f, r * 0.10f)
    )
    scale(zoom, c) {
        drawPath(AuraMark.halfRecord(c, r), AuraMark.Record, alpha = shown)
        // Its other half lies folded on top and swings open towards the right
        val flap = ((since - 20f) / 230f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        if (flap < 1f) {
            val hinge = c.x - r * AuraMark.GAP
            scale(cos(flap * PI.toFloat() / 2), 1f, Offset(hinge, c.y)) {
                drawPath(AuraMark.halfRecord(c, r), Color(0xFFFFF9EF), alpha = shown)
                drawPath(AuraMark.halfRecord(c, r), Color.Black, alpha = shown * (0.04f + 0.42f * flap))
            }
        }
        with(AuraMark) { for (i in 0..2) wave(i, c, r, swing(t - OpeningScore.WAVES[i])) }
    }
    with(AuraMark) {
        wordmark(Offset(center.x, c.y + r * 1.62f), side * 0.052f, Record) { i ->
            val ms = t - OpeningScore.WORD - i * 55f
            if (ms <= 0f) 0f else 1f - exp(-ms / 90f)
        }
    }
}
