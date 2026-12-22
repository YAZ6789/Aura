package com.aura.foldmusic.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.decks.CassetteTapeDeck
import com.aura.foldmusic.ui.screens.decks.ClassicIpodDeck
import com.aura.foldmusic.ui.screens.decks.VinylTurntableDeck
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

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
    val initialPage = decks.indexOf(state.glowSettings.coverDeckStyle).coerceIn(0, decks.lastIndex)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { decks.size })
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val localDensity = LocalDensity.current
    val hapticsOn = state.glowSettings.hapticControls
    val latestHapticsOn by rememberUpdatedState(hapticsOn)

    // Keep pager synced if user changes active deck from Settings Hub
    LaunchedEffect(state.glowSettings.coverDeckStyle) {
        val target = decks.indexOf(state.glowSettings.coverDeckStyle).coerceIn(0, decks.lastIndex)
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    // Persist chosen deck & fire deep lock-in thump when settled page changes
    var lastSettledPage by remember { mutableIntStateOf(initialPage) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            if (page != lastSettledPage) {
                lastSettledPage = page
                controller.haptics.deckSwitchThump(latestHapticsOn, view)
                controller.updateGlowSettings { it.copy(coverDeckStyle = decks[page]) }
            }
        }
    }

    val bottomZonePx = with(localDensity) { 108.dp.toPx() }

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
                                    totalDx < -48f -> (startPage + 1).coerceAtMost(decks.lastIndex)
                                    totalDx > 48f -> (startPage - 1).coerceAtLeast(0)
                                    else -> rawPage.roundToInt().coerceIn(0, decks.lastIndex)
                                }
                                if (target == startPage) {
                                    controller.haptics.buttonReleaseTick(latestHapticsOn, view)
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
                                controller.haptics.faderDetent(latestHapticsOn, view)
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
                                    .coerceIn(0, decks.lastIndex)
                                if (nearest != lastDetentSlot) {
                                    lastDetentSlot = nearest
                                    controller.haptics.faderDetent(latestHapticsOn, view)
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // 3D Depth-Parallax HorizontalPager (userScrollEnabled = false so platter/wheel/reels never conflict!)
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
            val absOffset = abs(pageOffset).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - absOffset * 0.10f
                        scaleX = scale
                        scaleY = scale
                        alpha = 1f - absOffset * 0.38f
                        rotationY = pageOffset * -12f
                        cameraDistance = 15f * density
                    }
            ) {
                when (decks[page]) {
                    CoverDeckStyle.VINYL -> VinylTurntableDeck(state = state, controller = controller)
                    CoverDeckStyle.IPOD -> ClassicIpodDeck(state = state, controller = controller)
                    CoverDeckStyle.CASSETTE -> CassetteTapeDeck(state = state, controller = controller)
                }
            }
        }
    }
}
