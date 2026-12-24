package com.aura.foldmusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

private var source: LayoutCoordinates? = null

/** The button the color pours out of. */
internal fun Modifier.spillSource() = onGloballyPositioned { source = it }

private val Pour = CubicBezierEasing(0.45f, 0.02f, 0.25f, 1f)

/**
 * A change of look that is poured: the [milk] of the new one spills out of the button until it has filled the screen, and
 * [content] comes up out of it in its new colors. It changes while everything is one plain color, so the work of that is
 * never seen as a stutter.
 */
@Composable
internal fun <T> Spill(target: T, milk: (T) -> Color, content: @Composable (T) -> Unit) {
    var shown by remember { mutableStateOf(target) }
    val poured = remember { Animatable(0f) }
    val cover = remember { Animatable(0f) }
    val puddle = remember { Puddle() }
    val seen = LocalSeen.current

    LaunchedEffect(target) {
        if (target == shown && cover.value == 0f) return@LaunchedEffect
        if (!seen) { shown = target; cover.snapTo(0f); return@LaunchedEffect }
        puddle.from = source?.takeIf { it.isAttached }?.boundsInRoot()
        puddle.color = milk(target)
        poured.snapTo(0f)
        cover.snapTo(1f)
        poured.animateTo(1f, tween(560, easing = Pour))
        shown = target
        repeat(3) { withFrameNanos { } }
        cover.animateTo(0f, tween(300))
    }

    Box(Modifier.fillMaxSize().onGloballyPositioned { puddle.at = it.positionInRoot() }) {
        content(shown)
        val pours by remember { derivedStateOf { cover.value > 0f } }
        // Taps go nowhere while it pours
        if (pours) Canvas(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
            if (poured.value >= 1f) drawRect(puddle.color, alpha = cover.value) else with(puddle) { spill(poured.value) }
        }
    }
}

/** A puddle growing out of [from]: long fingers at first, swallowed by the rest as it spreads. */
private class Puddle {
    var from: Rect? = null
    var at = Offset.Zero
    var color = Color.White
    private val path = Path()
    private val xs = FloatArray(DROPS)
    private val ys = FloatArray(DROPS)

    fun DrawScope.spill(p: Float) {
        val start = from?.translate(-at) ?: Rect(center, 1f)
        val c = start.center
        val reach = hypot(max(c.x, size.width - c.x), max(c.y, size.height - c.y)) * 1.12f
        val wild = 0.30f * sin(p * PI.toFloat())
        for (i in 0 until DROPS) {
            val a = i * 2 * PI.toFloat() / DROPS
            // It pours from the button's own shape, and runs a little faster downhill
            val base = hypot(cos(a) * start.width / 2, sin(a) * start.height / 2)
            val finger = sin(a * 3 + 0.7f + p * 1.6f) * 0.45f + sin(a * 5 - 1.1f - p * 2.1f) * 0.32f + sin(a * 8 + 2.3f) * 0.18f
            val r = base * (1f - p) + reach * p * (1f + wild * (finger + 0.30f * sin(a)))
            xs[i] = c.x + cos(a) * r
            ys[i] = c.y + sin(a) * r
        }
        path.rewind()
        path.moveTo((xs[DROPS - 1] + xs[0]) / 2, (ys[DROPS - 1] + ys[0]) / 2)
        for (i in 0 until DROPS) { val n = (i + 1) % DROPS; path.quadraticTo(xs[i], ys[i], (xs[i] + xs[n]) / 2, (ys[i] + ys[n]) / 2) }
        path.close()
        drawPath(path, color, alpha = (p * 12f).coerceIn(0f, 1f))
        // The last bit fills any gap a slow finger leaves in a corner
        if (p > 0.90f) drawRect(color, alpha = (p - 0.90f) * 10f)
    }

    private companion object { const val DROPS = 96 }
}
