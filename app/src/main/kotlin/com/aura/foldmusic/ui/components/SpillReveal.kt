package com.aura.foldmusic.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

private var source: LayoutCoordinates? = null

/** The button the white pours out of. */
fun Modifier.spillSource() = onGloballyPositioned { source = it }

private val Pour = CubicBezierEasing(0.45f, 0.02f, 0.25f, 1f)

/**
 * White spills out of the button until it has filled the screen, and [content] comes up out of it. The page is built
 * while everything is plain white, so the work of building it is never seen as a stutter.
 */
@Composable
fun SpillReveal(visible: Boolean, content: @Composable () -> Unit) {
    val poured = remember { Animatable(if (visible) 1f else 0f) }
    val milk = remember { Animatable(0f) }
    var built by remember { mutableStateOf(visible) }
    var from by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(visible) {
        from = source?.takeIf { it.isAttached }?.boundsInRoot()
        if (visible) {
            if (built && poured.value == 1f) { milk.animateTo(0f, tween(160)); return@LaunchedEffect }
            milk.snapTo(1f)
            poured.animateTo(1f, tween((560 * (1f - poured.value)).toInt().coerceAtLeast(1), easing = Pour))
            built = true
            repeat(3) { withFrameNanos { } }
            milk.animateTo(0f, tween(300))
        } else if (built || poured.value > 0f) {
            if (built) milk.animateTo(1f, tween(130))
            built = false
            milk.snapTo(1f)
            withFrameNanos { }
            poured.animateTo(0f, tween(430, easing = Pour))
            milk.snapTo(0f)
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (built) content()
        if (visible || poured.value > 0f) {
            // Taps go nowhere while it pours
            val busy = milk.value > 0.5f
            Canvas(Modifier.fillMaxSize().then(if (busy) Modifier.pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } } else Modifier)) {
                val a = milk.value
                if (a <= 0f) return@Canvas
                if (poured.value >= 1f) drawRect(Color.White, alpha = a) else spill(from, poured.value)
            }
        }
    }
}

/** A puddle growing out of [from]: long fingers at first, swallowed by the rest as it spreads. */
private fun DrawScope.spill(from: Rect?, p: Float) {
    val start = from ?: Rect(center - Offset(1f, 1f), Size(2f, 2f))
    val c = start.center
    val reach = max(hypot(max(c.x, size.width - c.x), max(c.y, size.height - c.y)), 1f) * 1.12f
    val wild = 0.30f * sin(p.coerceIn(0f, 1f) * PI).toFloat()
    val n = 96
    val dots = List(n) { i ->
        val a = i * 2 * PI / n
        // It pours from the button's own shape, and runs a little faster downhill
        val base = hypot((cos(a) * start.width / 2).toFloat(), (sin(a) * start.height / 2).toFloat())
        val finger = sin(a * 3 + 0.7 + p * 1.6) * 0.45 + sin(a * 5 - 1.1 - p * 2.1) * 0.32 + sin(a * 8 + 2.3) * 0.18
        val r = base * (1f - p) + reach * p * (1f + wild * (finger.toFloat() + 0.30f * sin(a).toFloat()))
        c + Offset((cos(a) * r).toFloat(), (sin(a) * r).toFloat())
    }
    val path = Path()
    for (i in 0 until n) {
        val a = dots[i]
        val mid = (a + dots[(i + 1) % n]) / 2f
        if (i == 0) { val m = (dots[n - 1] + a) / 2f; path.moveTo(m.x, m.y) }
        path.quadraticTo(a.x, a.y, mid.x, mid.y)
    }
    path.close()
    // The last bit fills any gap a slow finger leaves in a corner
    drawPath(path, Color.White, alpha = (p * 12f).coerceIn(0f, 1f))
    if (p > 0.90f) drawRect(Color.White, alpha = (p - 0.90f) * 10f)
}
