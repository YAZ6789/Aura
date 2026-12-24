package com.aura.foldmusic.ui.components

import android.view.Display
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Where the album cover currently sits on each screen, so it can fly there when the phone opens or closes. */
object ArtSpots {
    const val STAGE = "stage"
    const val SHELF = "shelf"
    internal class Spot(val at: LayoutCoordinates, val round: Boolean)
    internal val spots = HashMap<String, Spot>()
}

/** Where the cover is when the phone starts to change over, and at most how far it gets before the screen is lit. */
private const val START = 0.22f
private const val LIT = 0.42f

fun Modifier.artSpot(key: String, round: Boolean = false) = onGloballyPositioned { ArtSpots.spots[key] = ArtSpots.Spot(it, round) }

/**
 * Opening or closing the phone carries the album cover across: closing, it fills the outer screen and shrinks onto
 * the record, iPod or tape; opening, it grows out from the crease into its place on the inner screen.
 */
@Composable
fun FoldMorph(open: Boolean, target: String, art: ImageBitmap?, enabled: Boolean, onLand: () -> Unit) {
    val view = LocalView.current
    val travel = remember { Animatable(1f) }
    var shownFor by remember { mutableStateOf(open) }
    // Covers the very first frame on the new screen, before the animation has had a chance to start
    val waiting = shownFor != open && enabled && art != null

    LaunchedEffect(open) {
        if (shownFor == open) return@LaunchedEffect
        if (enabled && art != null) {
            travel.snapTo(START)
            shownFor = open
            // The other screen needs a moment to light up. The cover keeps creeping forward meanwhile, so the first
            // thing you see is already moving, part of the way there.
            val creep = launch { travel.animateTo(LIT, tween(900, easing = LinearOutSlowInEasing)) }
            var waited = 0
            while (view.display?.state != Display.STATE_ON && waited < 2_500) { delay(8); waited += 8 }
            creep.cancelAndJoin()
            // Leaves at full speed and settles; the hand has already done the first half
            travel.animateTo(1f, tween(if (open) 430 else 480, easing = CubicBezierEasing(0.12f, 0.62f, 0.10f, 1f)))
            onLand()
        } else {
            travel.snapTo(1f) // whatever was in flight is put away
            shownFor = open
        }
    }

    if (art == null || (!waiting && travel.value >= 1f)) return
    Canvas(Modifier.fillMaxSize()) {
        val p = if (waiting) START else travel.value
        val spot = ArtSpots.spots[target]?.takeIf { it.at.isAttached }
        val full = Rect(Offset.Zero, size)
        val to = spot?.at?.let { c ->
            var root = c
            while (true) root = root.parentLayoutCoordinates ?: break
            root.localBoundingBoxOf(c, clipBounds = false)
        }?.takeIf { it.width > 1f } ?: Rect(center, size.minDimension * 0.25f)
        val from = if (open) Rect(center, size.minDimension * 0.24f) else full
        val r = lerp(from, to, p)
        val startRadius = if (open) size.minDimension * 0.04f else 0f
        val endRadius = if (spot?.round == true) to.width / 2 else 0f
        val fade = ((p - 0.80f) / 0.20f).coerceIn(0f, 1f)

        if (!open) drawRect(Color.Black, alpha = (1f - p * 1.8f).coerceIn(0f, 1f))
        clipPath(Path().apply { addRoundRect(RoundRect(r, CornerRadius(startRadius + (endRadius - startRadius) * p))) }) {
            val k = max(r.width / art.width, r.height / art.height)
            val s = Size(art.width * k, art.height * k)
            drawImage(
                art, dstOffset = IntOffset((r.center.x - s.width / 2).roundToInt(), (r.center.y - s.height / 2).roundToInt()),
                dstSize = IntSize(s.width.roundToInt(), s.height.roundToInt()), alpha = 1f - fade
            )
        }
    }
}
