package com.aura.foldmusic.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.aura.foldmusic.services.AuraController
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How large a card is, and how far one lies from the next, both in widths of the screen: they overlap a little. */
private const val CARD = 0.64f
private const val STEP = 0.53f
/** How far up the finger goes, in heights of the screen, to make a card of the player. */
private const val PULL = 0.30f
/** How far a card beside the middle turns away, in degrees, and how much smaller it is. */
private const val TURN = 27f
private const val BEHIND = 0.12f
private val ROUND = RoundedCornerShape(44.dp)
/** A finger that rests this long, this far on its way, lays the players out. */
private const val REST_MS = 190L
private const val LIFTED = 0.28f

/** A flick this fast, in cards a second, always gets to the next card, however short it was. */
private const val FLICK = 0.30f
/** How long a flick runs on, in seconds at the speed it was let go with. */
private const val RUN_ON = 0.14f
/** Without a flick, this much of the way is enough to go on to the next. */
private const val NUDGE = 0.22f
/** How near a player has to be to its place, in pages, to be felt arriving. */
private const val ARRIVED = 0.15f

/** How fast a finger went over its last moments, up to the moment it was lifted: one that had come to rest first isn't fast. */
private class Pace {
    private val times = LongArray(16)
    private val places = FloatArray(16)
    private var count = 0

    fun add(time: Long, place: Float) {
        times[count % 16] = time
        places[count % 16] = place
        count++
    }

    fun perSecond(): Float {
        if (count < 2) return 0f
        val end = (count - 1) % 16
        var first = end
        for (i in 1 until minOf(count, 16)) {
            val at = (count - 1 - i) % 16
            if (times[end] - times[at] > 90L) break
            first = at
        }
        val took = times[end] - times[first]
        return if (took <= 0L) 0f else (places[end] - places[first]) * 1000f / took
    }
}

/**
 * Moves between the players of the outer screen. A finger that swipes up from the bottom edge shrinks the player into a
 * card, and once it rests there the others lie beside it: a row that runs on with a flick and clicks into place at every
 * card.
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
    /** Come to rest on one player. */
    val isDecided get() = !isOpen && !pager.isScrollInProgress

    private var gliding: Job? = null
    /** How far the finger that lifts the card carries it to the side. */
    private val drift = Animatable(0f)
    private var bumped = false
    private val last get() = pager.pageCount - 1
    private val hapticsOn get() = controller.uiState.value.glowSettings.hapticControls
    /** Where the row is, in pages. */
    val at get() = pager.currentPage + pager.currentPageOffsetFraction

    private fun pull(to: Float, aside: Float) { scope.launch { shrink.snapTo(to); drift.snapTo(aside) } }
    private fun settle() { scope.launch { drift.animateTo(0f, spring(0.78f, 420f)) } }

    fun open() {
        isOpen = true
        controller.haptics.settingsLongPress(hapticsOn)
        settle()
        scope.launch { shrink.animateTo(1f, spring(0.80f, 420f)) }
    }

    /** Goes back to one player: the one in front, or another. */
    fun close(to: Int = at.roundToInt()) {
        glide(to)
        isOpen = false
        settle()
        scope.launch { shrink.animateTo(0f, spring(0.90f, 380f)) }
    }

    /** Runs to [page] in one movement, going on from [speed] in pages a second. */
    fun glide(page: Int, speed: Float = 0f) {
        val to = page.coerceIn(0, last)
        gliding?.cancel()
        if (at == to.toFloat()) return
        // Under way before anybody asks where it came to rest
        gliding = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            val width = pager.layoutInfo.run { pageSize + pageSpacing }.toFloat()
            pager.scroll {
                var gone = 0f
                animate(0f, (to - at) * width, speed * width, spring(0.88f, 230f)) { v, _ -> gone += scrollBy(v - gone) }
            }
            if (at != to.toFloat()) pager.scrollToPage(to)
        }
    }

    /** Moves the row with the finger, at once and exactly as far. The first and the last card can be felt as the end. */
    private fun slide(dx: Float) {
        val moved = pager.dispatchRawDelta(-dx / STEP)
        if (moved != 0f) bumped = false
        else if (abs(dx) > 1f && !bumped) { bumped = true; controller.haptics.menuBoundaryBump(hapticsOn) }
    }

    /** The finger lets go of the row, which was at [from] when it took it. */
    private fun letGo(from: Float, pixels: Float, width: Int) {
        val speed = -pixels / (width * STEP)
        val now = at
        val on = (now + speed * RUN_ON).roundToInt()
        glide(
            when {
                speed > FLICK -> maxOf(on, ceil(now - 0.02f).toInt())
                speed < -FLICK -> minOf(on, floor(now + 0.02f).toInt())
                now - from > NUDGE -> ceil(now - NUDGE).toInt()
                from - now > NUDGE -> floor(now + NUDGE).toInt()
                else -> now.roundToInt()
            }, speed
        )
    }

    /** A click for every card that comes by, and a firmer one for a player that fills the screen. */
    suspend fun feel() {
        var felt = at.roundToInt()
        var was = at
        snapshotFlow { at }.collect { now ->
            val near = now.roundToInt()
            val passed = near != felt && (abs(now - near) < ARRIVED || abs(near - felt) > 1 || (was - near) * (now - near) <= 0f)
            was = now
            if (!passed) return@collect
            felt = near
            if (isOpen) controller.haptics.mechanicalClick(hapticsOn) else controller.haptics.deckSwitchThump(hapticsOn)
        }
    }

    /** A swipe up from the bottom edge that rests lays the players out. Everything else goes through to whatever lies there. */
    fun edge(): Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (isOpen || down.position.y < size.height - EDGE.toPx()) return@awaitEachGesture
            val slop = viewConfiguration.touchSlop
            val start = pager.currentPage
            val speed = Pace()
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
                speed.add(now, c.position.x)
                if (!c.pressed) break
                way = c.position - down.position
                if (!up) {
                    if (abs(way.x) > slop && abs(way.x) > abs(way.y) || way.y > slop) return@awaitEachGesture
                    if (-way.y <= slop) continue
                    up = true
                }
                c.consume()
                if ((c.position - rested).getDistance() > slop) { rested = c.position; restedAt = now }
                // Without lifting the finger, the row can be slid on
                if (isOpen) slide(c.positionChangeIgnoreConsumed().x) else pull(pulled(), way.x)
            }
            if (isOpen) letGo(start.toFloat(), speed.perSecond(), size.width)
            else if (up) close(start) // let go on the way: nothing happened
        }
    }

    /** The row of cards: slide or flick it, tap the card you want, or tap beside them to go back. */
    fun cards(): Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            val first = awaitFirstDown()
            // A finger on a running row stops it, and then isn't a tap
            val caught = gliding?.isActive == true && abs(at - at.roundToInt()) > 0.03f
            gliding?.cancel()
            val from = at
            val speed = Pace()
            var way = Offset.Zero
            var sliding = caught
            var lifted = false
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                speed.add(c.uptimeMillis, c.position.x)
                way = c.position - first.position
                if (!c.pressed) { lifted = !c.isConsumed; break }
                if (!sliding && abs(way.x) > viewConfiguration.touchSlop && abs(way.x) > abs(way.y)) sliding = true
                if (sliding) { slide(c.positionChange().x); c.consume() }
            }
            when {
                sliding -> letGo(from, speed.perSecond(), size.width)
                lifted && way.y > size.height * 0.10f -> close()
                !lifted || way.getDistance() > viewConfiguration.touchSlop -> glide(at.roundToInt())
                else -> {
                    // The one in front lies over the others
                    val x = first.position.x / size.width - 0.5f
                    val card = if (abs(x) < CARD / 2) 0 else if (x > 0) 1 else -1
                    val onCard = abs(first.position.y / size.height - 0.5f + RISE) < CARD / 2
                    controller.haptics.tap(hapticsOn)
                    close(at.roundToInt() + if (onCard) card else 0)
                }
            }
        }
    }

    /** How far [page] is from the middle: 0 is in front, 1 or -1 the next one. */
    fun away(page: Int) = pager.currentPage - page + pager.currentPageOffsetFraction

    /** Puts [page] where it belongs, as wide as the screen, as a card, or on its way between the two. */
    fun place(page: Int, layer: GraphicsLayerScope) = with(layer) {
        val p = shrink.value
        val d = away(page)
        val beside = d.coerceIn(-1f, 1f)
        val s = lerp(1f, CARD * (1f - BEHIND * abs(beside)), p)
        scaleX = s
        scaleY = s
        // The cards beside the middle stand back and turn towards it, as you leaf through them
        rotationY = p * beside * TURN
        cameraDistance = 15f * density
        shadowElevation = p * (1f - 0.5f * abs(beside)) * 30.dp.toPx()
        translationX = p * (d * (1f - STEP) * size.width + drift.value)
        translationY = -p * RISE * size.height
        clip = p > 0f
        shape = ROUND // at full size it falls together with the corners of the screen
    }

    /** How clear what is written about [page] is: there once the cards lie, and gone before the next one is in front. */
    fun label(page: Int) = (shrink.value * 5f - 4f).coerceIn(0f, 1f) * (1.6f - 3.2f * abs(at - page)).coerceIn(0f, 1f)

    /** How dark [page] is: a card beside the middle a little. */
    fun shade(page: Int) = abs(away(page)).coerceIn(0f, 1f) * 0.42f * shrink.value

    companion object {
        /** The strip along the bottom where a swipe up begins. */
        val EDGE = 52.dp
        /** How far above the middle the cards lie, in heights of the screen. */
        private const val RISE = 0.045f
    }
}
