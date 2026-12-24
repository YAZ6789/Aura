package com.aura.foldmusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.screens.decks.CassetteTapeDeck
import com.aura.foldmusic.ui.screens.decks.ClassicIpodDeck
import com.aura.foldmusic.ui.screens.decks.VinylTurntableDeck
import com.aura.foldmusic.ui.screens.decks.holdForSettings
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull

private val Cream = Color(0xFFFFF3E0)

/**
 * The closed phone: one player fills the outer screen, with no bars or buttons around it. A swipe up from the bottom
 * edge that rests lays all of them side by side, with the night light after them.
 */
@Composable
fun CoverScreenDecksView(state: AuraUiState, controller: AuraController, onImportLocalAudio: () -> Unit = {}) {
    val decks = CoverDeckStyle.entries
    val night = decks.size // one turn past the last player: the night light
    fun chosen() = if (state.nightClock) night else state.glowSettings.coverDeckStyle.ordinal
    val pager = rememberPagerState(initialPage = chosen(), pageCount = { decks.size + 1 })
    val scope = rememberCoroutineScope()
    val switcher = remember(pager) { PlayerSwitcher(pager, scope, controller) }

    // Follows a choice made in Settings
    LaunchedEffect(state.glowSettings.coverDeckStyle, state.nightClock) {
        if (!switcher.isOpen) switcher.glide(chosen())
    }

    LaunchedEffect(switcher) { switcher.feel() }

    // The choice is kept once it has come to rest, and not while the cards still lie there
    LaunchedEffect(switcher) {
        snapshotFlow { if (switcher.isDecided) pager.settledPage else null }.filterNotNull().distinctUntilChanged().drop(1).collect { page ->
            controller.setNightClock(page == night)
            if (page != night) controller.updateGlowSettings { it.copy(coverDeckStyle = decks[page]) }
        }
    }

    // Under Settings or the library, once the page is fully in; back the moment it starts to leave
    val wanted = state.showSettingsSheet || state.showLibrary
    var covered by remember { mutableStateOf(wanted) }
    LaunchedEffect(wanted) { if (wanted) delay(450); covered = wanted }
    // Every player gets ready while nobody waits for it, one at a time, so none has to be put together while the cards slide
    var ready by remember { mutableIntStateOf(1) }
    LaunchedEffect(Unit) { while (ready < night) { delay(1_300); if (switcher.isDecided) ready++ } }
    val calm by controller.calmState.collectAsState()
    val glow = state.activeGlowColors.firstOrNull()?.composeColor ?: Color.Transparent

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF09090C))
            // Behind the cards, a little of the song's color
            .drawWithCache {
                val shine = Brush.radialGradient(listOf(glow.copy(alpha = 0.34f), Color.Transparent), radius = size.height * 0.62f)
                onDrawBehind { if (switcher.showsMore) drawRect(shine, alpha = switcher.shrunk.coerceIn(0f, 1f)) }
            }
            .then(remember(switcher) { switcher.edge() })
    ) {
        HorizontalPager(
            state = pager,
            userScrollEnabled = false,
            beyondViewportPageCount = ready,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            // Only the player in front moves and follows the clock. The others know what is playing and hold still, so the
            // cards slide as finished pictures; once they lie there, each catches up with the time.
            val moves by remember { derivedStateOf { abs(switcher.away(page)) < if (switcher.isOpen) 0.5f else 0.999f } }
            var caughtUp by remember { mutableIntStateOf(0) }
            LaunchedEffect(switcher.isOpen) { if (switcher.isOpen) { delay(420L + 90L * page); caughtUp++ } }
            val still = remember(calm, moves, caughtUp) { calm.copy(currentTime = state.currentTime) }
            val shown = if (moves) state else still

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { switcher.place(page, this) }
                    .then(if (page == night) Modifier else Modifier.holdForSettings(controller))
                    .then(if (moves) Modifier else Modifier.clearAndSetSemantics {}) // not there for a screen reader either
            ) {
              Box(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = if (switcher.showsMore) CompositingStrategy.Offscreen else CompositingStrategy.Auto }) {
                if (page == night) NightClock(shown, controller, 0.dp, 0.dp, onCover = true)
                else CompositionLocalProvider(LocalSeen provides (moves && !covered)) {
                    when (decks[page]) {
                        CoverDeckStyle.VINYL -> VinylTurntableDeck(state = shown, controller = controller)
                        CoverDeckStyle.IPOD -> ClassicIpodDeck(state = shown, controller = controller)
                        CoverDeckStyle.CASSETTE -> CassetteTapeDeck(state = shown, controller = controller)
                        CoverDeckStyle.MINI -> MiniPlayer(state = shown, controller = controller, onImportLocalAudio = onImportLocalAudio)
                    }
                }
              }
              Box(Modifier.fillMaxSize().graphicsLayer { alpha = switcher.shade(page) }.background(Color.Black))
            }
        }

        if (switcher.isOpen) {
            BackHandler { switcher.close(chosen()) }
            Box(Modifier.fillMaxSize().systemGestureExclusion().then(remember(switcher) { switcher.cards() }).semantics { contentDescription = "Players. Slide to look, tap to choose" })
        }
        val front by remember { derivedStateOf { switcher.at.roundToInt() } }
        Text(
            decks.getOrNull(front)?.title ?: "Night light", color = Cream, fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 54.dp).graphicsLayer {
                // One name goes as the next one comes
                alpha = (switcher.shrunk * 5f - 4f).coerceIn(0f, 1f) * (1.6f - 3.2f * abs(switcher.at - front)).coerceIn(0f, 1f)
            }
        )

        Hint(state, controller, visible = !state.glowSettings.hintShown && !switcher.isOpen && !wanted && !state.nightClock, Modifier.align(Alignment.BottomCenter).padding(bottom = 58.dp))
    }
}

/** Said once, on the first player you see: how to get to Settings and to the other players. */
@Composable
private fun Hint(state: AuraUiState, controller: AuraController, visible: Boolean, modifier: Modifier) {
    LaunchedEffect(visible) { if (visible) { delay(8_000); controller.updateGlowSettings { it.copy(hintShown = true) } } }
    AnimatedVisibility(visible, enter = fadeIn(tween(500, delayMillis = 900)), exit = fadeOut(tween(400)), modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xF5111216)).padding(horizontal = 22.dp, vertical = 13.dp)
        ) {
            Text(
                if (state.glowSettings.coverDeckStyle == CoverDeckStyle.IPOD) "Hold the center button for Settings" else "Hold the player for Settings",
                color = Cream, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
            )
            Text("Swipe up from the bottom and rest there to change players", color = Cream.copy(alpha = 0.78f), fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}
