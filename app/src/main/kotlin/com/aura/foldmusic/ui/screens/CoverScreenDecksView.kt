package com.aura.foldmusic.ui.screens

import kotlinx.coroutines.delay
import com.aura.foldmusic.ui.components.LocalSeen
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.decks.CassetteTapeDeck
import com.aura.foldmusic.ui.screens.decks.ClassicIpodDeck
import com.aura.foldmusic.ui.screens.decks.VinylTurntableDeck
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** How near a player has to be to its place, in pages, to be felt arriving. */
private const val ARRIVED = 0.15f

/**
 * Samsung Galaxy Z Fold 8 Closed Cover Screen Experience:
 * - 100% FLUSH edge-to-edge hardware decks (ZERO edge lighting, ZERO buttons, ZERO bottom lines/dots!)
 * - 3 handcrafted tactile hardware music decks in a 3D depth-parallax HorizontalPager:
 *   0) Minimalist Vinyl Turntable (sculptural platter + interactive tonearm stick)
 *   1) Classic iPod (navigable LCD + Click Wheel; hold Center Button for Aura Settings)
 *   2) Retro Cassette Walkman (translucent Hi-Bias shells with on-tape color switching & live VU meters)
 * - Completely invisible bottom swipe gesture band (non-blocking for taps on piano keys & controls):
 *   swipe horizontally along the bottom edge to glide smoothly between decks with 3D parallax & haptics.
 */
@Composable
fun CoverScreenDecksView(
    state: AuraUiState,
    controller: AuraController
) {
    val decks = CoverDeckStyle.entries
    val night = decks.size // one turn past the tape: the night light
    val initialPage = if (state.nightClock) night else decks.indexOf(state.glowSettings.coverDeckStyle).coerceIn(0, decks.lastIndex)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { decks.size + 1 })
    val scope = rememberCoroutineScope()
    val localDensity = LocalDensity.current
    val hapticsOn = state.glowSettings.hapticControls
    val latestHapticsOn by rememberUpdatedState(hapticsOn)

    // Keep pager synced if user changes active deck from Settings Hub
    LaunchedEffect(state.glowSettings.coverDeckStyle, state.nightClock) {
        val target = if (state.nightClock) night else decks.indexOf(state.glowSettings.coverDeckStyle).coerceIn(0, decks.lastIndex)
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    // Felt as the new player comes round into its place. Waiting until the last of the swing has died down feels late.
    LaunchedEffect(pagerState) {
        snapshotFlow { (pagerState.currentPage + pagerState.currentPageOffsetFraction).let { at -> at.roundToInt().takeIf { abs(at - it) < ARRIVED } } }
            .filterNotNull().distinctUntilChanged().drop(1).collect { controller.haptics.deckSwitchThump(latestHapticsOn) }
    }

    // The choice is kept once it has come to rest
    var lastSettledPage by remember { mutableIntStateOf(initialPage) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != lastSettledPage) {
                lastSettledPage = page
                controller.setNightClock(page == night)
                if (page != night) controller.updateGlowSettings { it.copy(coverDeckStyle = decks[page]) }
            }
        }
    }

    val bottomZonePx = with(localDensity) { 52.dp.toPx() }
    // Under Settings or the library, once the page is fully in; back the moment it starts to leave
    val wanted = state.showSettingsSheet || state.showLibrary
    var covered by remember { mutableStateOf(wanted) }
    LaunchedEffect(wanted) { if (wanted) delay(450); covered = wanted }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090C))
            // Keep Android from stealing horizontal swipes near the bottom edge
            .systemGestureExclusion { coords ->
                val h = coords.size.height.toFloat()
                val w = coords.size.width.toFloat()
                Rect(0f, (h - bottomZonePx).coerceAtLeast(0f), w, h)
            }
            // Invisible, tap-transparent bottom horizontal slide detector:
            // Does NOT consume down/taps so Cassette piano keys & Vinyl icons work normally,
            // and claims the gesture seamlessly as soon as you slide horizontally along the bottom!
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val zoneTop = size.height - bottomZonePx
                    if (down.position.y < zoneTop) return@awaitEachGesture

                    var totalDx = 0f
                    var totalDy = 0f
                    var lockedHorizontal = false
                    val startPage = pagerState.currentPage
                    var lastDetentSlot = startPage

                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (lockedHorizontal) {
                                val rawPage = pagerState.currentPage + pagerState.currentPageOffsetFraction
                                val target = when {
                                    totalDx < -48f -> (startPage + 1).coerceAtMost(night)
                                    totalDx > 48f -> (startPage - 1).coerceAtLeast(0)
                                    else -> rawPage.roundToInt().coerceIn(0, night)
                                }
                                if (target == startPage) {
                                    controller.haptics.buttonReleaseTick(latestHapticsOn)
                                }
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        page = target,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                            break
                        }

                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y

                        if (!lockedHorizontal) {
                            if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                                // Vertical gesture — bail out immediately so child views handle it
                                break
                            }
                            if (abs(totalDx) > touchSlop * 0.85f && abs(totalDx) > abs(totalDy) * 1.15f) {
                                lockedHorizontal = true
                                lastDetentSlot = startPage
                                controller.haptics.faderDetent(latestHapticsOn)
                            }
                        }

                        if (lockedHorizontal) {
                            change.consume()
                            val dx = delta.x
                            if (dx != 0f) {
                                scope.launch {
                                    pagerState.scrollBy(-dx * 1.15f)
                                }
                                val nearest = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                    .roundToInt()
                                    .coerceIn(0, night)
                                if (nearest != lastDetentSlot) {
                                    lastDetentSlot = nearest
                                    controller.haptics.faderDetent(latestHapticsOn)
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // The three players and the night light are faces of one solid block: sliding along the bottom turns it
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            // A player that is out of sight rests, and starts up again as it comes into view
            val inView by remember { derivedStateOf { abs(pagerState.currentPage - page + pagerState.currentPageOffsetFraction) < 0.999f } }
            var resting by remember { mutableStateOf<AuraUiState?>(null) }
            val shown = if (inView) { resting = null; state } else resting ?: state.copy(isPlaying = false).also { resting = it }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val offset = (pagerState.currentPage - page + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                        transformOrigin = TransformOrigin(if (offset > 0f) 1f else 0f, 0.5f)
                        rotationY = offset * -62f
                        cameraDistance = 22f * density
                        val back = 1f - 0.10f * sin(abs(offset) * PI.toFloat())
                        scaleX = back
                        scaleY = back
                    }
                    .drawWithContent {
                        drawContent()
                        // The face turning away falls into shadow
                        val turned = abs(pagerState.currentPage - page + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                        if (turned > 0.001f) drawRect(Color.Black, alpha = turned * 0.62f)
                    }
            ) {
                if (page == night) NightClock(state, controller, 0.dp, 0.dp, onCover = true)
                else CompositionLocalProvider(LocalSeen provides (inView && !covered)) {
                    when (decks[page]) {
                        CoverDeckStyle.VINYL -> VinylTurntableDeck(state = shown, controller = controller)
                        CoverDeckStyle.IPOD -> ClassicIpodDeck(state = shown, controller = controller)
                        CoverDeckStyle.CASSETTE -> CassetteTapeDeck(state = shown, controller = controller)
                    }
                }
            }
        }

        val turning by remember { derivedStateOf { pagerState.isScrollInProgress || abs(pagerState.currentPageOffsetFraction) > 0.002f } }
        AnimatedVisibility(
            visible = turning,
            enter = fadeIn(tween(120)) + slideInVertically(spring(0.7f, 500f)) { it },
            exit = fadeOut(tween(420, delayMillis = 350)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 58.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.clip(CircleShape).background(Color(0xD9111216)).padding(horizontal = 20.dp, vertical = 11.dp)
            ) {
                for (i in 0..night) {
                    val near = 1f - abs(pagerState.currentPage + pagerState.currentPageOffsetFraction - i).coerceIn(0f, 1f)
                    Text(
                        when (decks.getOrNull(i)) { CoverDeckStyle.VINYL -> "Record"; CoverDeckStyle.IPOD -> "iPod"; CoverDeckStyle.CASSETTE -> "Tape"; null -> "Night" },
                        color = Color(0xFFFFF3E0).copy(alpha = 0.45f + 0.55f * near), fontSize = 15.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
