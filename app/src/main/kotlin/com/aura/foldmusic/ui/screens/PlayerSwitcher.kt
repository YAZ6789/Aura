package com.aura.foldmusic.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.aura.foldmusic.services.AuraController
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** How large a card is, and how far one lies from the next, both in widths of the screen. */
private const val CARD = 0.64f
private const val STEP = 0.70f
/** How far up the finger goes, in heights of the screen, to make a card of the player. */
private const val PULL = 0.30f
private val ROUND = RoundedCornerShape(44.dp)
/** A finger that rests this long, this far on its way, lays the players out. */
private const val REST_MS = 190L
private const val LIFTED = 0.28f

/**
 * Moves between the players of the outer screen. They are the faces of one solid block that turns as a finger slides
 * along the bottom edge; pulled up from it, the player shrinks into a card and the others lie beside it.
 */
@Stable
internal class PlayerSwitcher(val pager: PagerState, private val scope: CoroutineScope, private val controller: AuraController) {
    /** 0 is one player that fills the screen, 1 is a row of cards. */
    private val shrink = Animatable(0f)
    val shrunk get() = shrink.value
    /** The players next to the one in front can be seen too. */
    val showsMore get() = shrink.value > 0.001f
    /** The cards are laid out and wait for a choice. */
    var isOpen by mutableStateOf(false)
        private set

    /** A finger is turning them; where they are now is no choice yet. */
    private var isHeld by mutableStateOf(false)
    /** Come to rest on one player. */
    val isDecided get() = !isOpen && !isHeld && !pager.isScrollInProgress

    private val last get() = pager.pageCount - 1
    private val hapticsOn get() = controller.uiState.value.glowSettings.hapticControls
    /** Where the row is, in pages. */
    val at get() = pager.currentPage + pager.currentPageOffsetFraction

    private fun pull(to: Float) { scope.launch { shrink.snapTo(to) } }

    fun open() {
        isOpen = true
        controller.haptics.settingsLongPress(hapticsOn)
        scope.launch { shrink.animateTo(1f, spring(0.80f, 420f)) }
    }

    /** Goes back to one player: the one in front, or another. */
    fun close(to: Int = at.roundToInt()) {
        go(to)
        isOpen = false
        scope.launch { shrink.animateTo(0f, spring(0.90f, 380f)) }
    }

    private fun go(to: Int) {
        val page = to.coerceIn(0, last)
        // Under way before anybody asks where it came to rest
        if (at != page.toFloat()) scope.launch(start = CoroutineStart.UNDISPATCHED) { pager.animateScrollToPage(page, animationSpec = spring(0.78f, Spring.StiffnessMediumLow)) }
    }

    /** Moves the row with the finger. */
    private fun slide(dx: Float) { scope.launch { pager.scrollBy(if (isOpen) -dx / STEP else -dx * 1.15f) } }

    /**
     * Everything that starts at the bottom edge. Along it turns to the next player; up from it, and resting there, lays
     * them all out. Taps go through to whatever lies there.
     */
    fun edge(): Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (isOpen || down.position.y < size.height - EDGE.toPx()) return@awaitEachGesture
            val slop = viewConfiguration.touchSlop
            val start = pager.currentPage
            var notch = start
            var along = false
            var up = false
            var way = Offset.Zero
            var rested = down.position
            var restedAt = down.uptimeMillis
            var now = down.uptimeMillis
            fun pulled() = (-way.y / (size.height * PULL)).coerceIn(0f, 1f)
            while (true) {
                val event = if (up && !isOpen && pulled() > LIFTED) withTimeoutOrNull((REST_MS - (now - restedAt)).coerceAtLeast(1L)) { awaitPointerEvent(PointerEventPass.Initial) }
                    else awaitPointerEvent(PointerEventPass.Initial)
                if (event == null) { open(); continue }
                val c = event.changes.firstOrNull { it.id == down.id } ?: break
                now = c.uptimeMillis
                if (!c.pressed) break
                way = c.position - down.position
                if (!along && !up) {
                    if (abs(way.x) > slop * 0.85f && abs(way.x) > abs(way.y) * 1.15f) { along = true; isHeld = true; controller.haptics.faderDetent(hapticsOn) }
                    else if (-way.y > slop && -way.y > abs(way.x)) up = true
                    else if (way.y > slop) return@awaitEachGesture
                }
                if (!along && !up) continue
                c.consume()
                if ((c.position - rested).getDistance() > slop) { rested = c.position; restedAt = now }
                if (along || isOpen) {
                    slide(c.positionChangeIgnoreConsumed().x)
                    val nearest = at.roundToInt().coerceIn(0, last)
                    if (nearest != notch) { notch = nearest; if (!isOpen) controller.haptics.faderDetent(hapticsOn) } // cards are felt as they arrive
                } else pull(pulled())
            }
            when {
                isOpen -> go(at.roundToInt())
                along -> {
                    val to = if (way.x < -48f) start + 1 else if (way.x > 48f) start - 1 else at.roundToInt()
                    if (to == start) controller.haptics.buttonReleaseTick(hapticsOn)
                    go(to)
                    isHeld = false
                }
                up -> close(start) // let go on the way: nothing happened
            }
        }
    }

    /** The row of cards: slide it, tap the card you want, or tap beside them to go back. */
    fun cards(): Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val first = awaitFirstDown()
            val speed = VelocityTracker()
            var way = Offset.Zero
            var sliding = false
            var lifted = false
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                speed.addPosition(c.uptimeMillis, c.position)
                way = c.position - first.position
                if (!c.pressed) { lifted = !c.isConsumed; break }
                if (!sliding && abs(way.x) > viewConfiguration.touchSlop && abs(way.x) > abs(way.y)) sliding = true
                if (sliding) { slide(c.positionChange().x); c.consume() }
            }
            when {
                sliding -> go((at - speed.calculateVelocity().x / size.width * 0.18f).roundToInt())
                !lifted -> Unit
                way.y > size.height * 0.10f -> close()
                way.getDistance() > viewConfiguration.touchSlop -> Unit
                else -> {
                    val card = ((first.position.x / size.width - 0.5f) / STEP).roundToInt()
                    val onCard = abs(first.position.y / size.height - 0.5f + RISE) < CARD / 2
                    controller.haptics.tap(hapticsOn)
                    close(at.roundToInt() + if (onCard) card else 0)
                }
            }
        }
    }

    /** How far [page] is turned away from the front: 0 faces you, 1 or -1 is the next face. */
    fun away(page: Int) = pager.currentPage - page + pager.currentPageOffsetFraction

    /** Puts [page] where it belongs, as a face of the block, as a card, or on its way between the two. */
    fun place(page: Int, layer: GraphicsLayerScope) = with(layer) {
        val p = shrink.value
        val offset = away(page)
        val turn = offset.coerceIn(-1f, 1f)
        val face = 1f - 0.10f * sin(abs(turn) * PI.toFloat())
        val s = lerp(face, CARD, p)
        val hinge = lerp(if (turn > 0f) 1f else 0f, 0.5f, p)
        transformOrigin = TransformOrigin(hinge, 0.5f)
        rotationY = turn * -62f * (1f - p)
        cameraDistance = 22f * density
        scaleX = s
        scaleY = s
        translationX = (p * offset * (1f - STEP) + (0.5f - hinge) * (face - s)) * size.width // shrinks around its own middle
        translationY = -p * RISE * size.height
        clip = p > 0f
        shape = ROUND // at full size it falls together with the corners of the screen
    }

    /** How dark [page] is: a face turning away falls into shadow, a card beside the middle only a little. */
    fun shade(page: Int) = abs(away(page)).coerceIn(0f, 1f) * lerp(0.62f, 0.34f, shrink.value)

    companion object {
        /** The strip along the bottom that belongs to moving between players. */
        val EDGE = 52.dp
        /** How far above the middle the cards lie, in heights of the screen. */
        private const val RISE = 0.03f
    }
}
