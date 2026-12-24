package com.aura.foldmusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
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

/** How near a player has to be to its place, in pages, to be felt arriving. */
private const val ARRIVED = 0.15f

private val Cream = Color(0xFFFFF3E0)

/**
 * The closed phone: one player fills the outer screen, with no bars, buttons or edge lights around it. The others, and
 * the night light after them, are a slide along the bottom edge away, or a swipe up from it that rests.
 */
@Composable
fun CoverScreenDecksView(state: AuraUiState, controller: AuraController, onImportLocalAudio: () -> Unit = {}) {
    val decks = CoverDeckStyle.entries
    val night = decks.size // one turn past the last player: the night light
    fun chosen() = if (state.nightClock) night else state.glowSettings.coverDeckStyle.ordinal
    val pager = rememberPagerState(initialPage = chosen(), pageCount = { decks.size + 1 })
    val scope = rememberCoroutineScope()
    val switcher = remember(pager) { PlayerSwitcher(pager, scope, controller) }
    val hapticsOn by rememberUpdatedState(state.glowSettings.hapticControls)

    // Follows a choice made in Settings
    LaunchedEffect(state.glowSettings.coverDeckStyle, state.nightClock) {
        if (pager.currentPage != chosen() && !pager.isScrollInProgress) pager.animateScrollToPage(chosen(), animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
    }

    // Felt as the new player comes round into its place. Waiting until the last of the swing has died down feels late.
    LaunchedEffect(switcher) {
        snapshotFlow { switcher.at.roundToInt().takeIf { abs(switcher.at - it) < ARRIVED } }.filterNotNull().distinctUntilChanged().drop(1).collect {
            if (switcher.isOpen) controller.haptics.faderDetent(hapticsOn) else controller.haptics.deckSwitchThump(hapticsOn)
        }
    }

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
    val edge = with(LocalDensity.current) { PlayerSwitcher.EDGE.toPx() }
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
            // Keep Android from stealing horizontal swipes near the bottom edge
            .systemGestureExclusion { Rect(0f, (it.size.height - edge).coerceAtLeast(0f), it.size.width.toFloat(), it.size.height.toFloat()) }
            .then(remember(switcher) { switcher.edge() })
    ) {
        HorizontalPager(
            state = pager,
            userScrollEnabled = false,
            beyondViewportPageCount = 1,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            // A player that is out of sight rests, and starts up again as it comes into view. The cards beside the middle
            // show what is playing, but only the one in front moves.
            val inView by remember { derivedStateOf { switcher.showsMore || abs(switcher.away(page)) < 0.999f } }
            val moves by remember { derivedStateOf { abs(switcher.away(page)) < if (switcher.isOpen) 0.5f else 0.999f } }
            var resting by remember { mutableStateOf<AuraUiState?>(null) }
            val shown = if (inView) { resting = null; state } else resting ?: state.copy(isPlaying = false).also { resting = it }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { switcher.place(page, this) }
                    .then(if (page == night) Modifier else Modifier.holdForSettings(controller))
                    .drawWithContent {
                        drawContent()
                        val shade = switcher.shade(page)
                        if (shade > 0.001f) drawRect(Color.Black, alpha = shade)
                    }
            ) {
                if (page == night) NightClock(state, controller, 0.dp, 0.dp, onCover = true)
                else CompositionLocalProvider(LocalSeen provides (moves && !covered)) {
                    when (decks[page]) {
                        CoverDeckStyle.VINYL -> VinylTurntableDeck(state = shown, controller = controller)
                        CoverDeckStyle.IPOD -> ClassicIpodDeck(state = shown, controller = controller)
                        CoverDeckStyle.CASSETTE -> CassetteTapeDeck(state = shown, controller = controller)
                        CoverDeckStyle.MINI -> MiniPlayer(state = shown, controller = controller, onImportLocalAudio = onImportLocalAudio)
                    }
                }
            }
        }

        if (switcher.isOpen) {
            BackHandler { switcher.close(chosen()) }
            Box(Modifier.fillMaxSize().then(remember(switcher) { switcher.cards() }).semantics { contentDescription = "Players. Slide to look, tap to choose" })
        }
        val front by remember { derivedStateOf { switcher.at.roundToInt() } }
        Text(
            decks.getOrNull(front)?.title ?: "Night light", color = Cream, fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 54.dp).graphicsLayer { alpha = (switcher.shrunk * 5f - 4f).coerceIn(0f, 1f) }
        )

        val moving by remember { derivedStateOf { switcher.isOpen || pager.isScrollInProgress || abs(pager.currentPageOffsetFraction) > 0.002f } }
        AnimatedVisibility(
            visible = moving,
            enter = fadeIn(tween(120)) + slideInVertically(spring(0.7f, 500f)) { it },
            exit = fadeOut(tween(420, delayMillis = 350)),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 54.dp)
        ) {
            Row(Modifier.clip(CircleShape).background(Color(0xD9111216)).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                for (i in 0..night) {
                    val near by animateFloatAsState(if (i == front) 1f else 0f, tween(160), label = "name")
                    Box(
                        Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(CircleShape).clickable(enabled = switcher.isOpen) { controller.haptics.tap(hapticsOn); switcher.close(i) }.padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(decks.getOrNull(i)?.short ?: "Night", color = Cream.copy(alpha = 0.55f + 0.45f * near), fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        Hint(state, controller, visible = !state.glowSettings.hintShown && !moving && !wanted && !state.nightClock, Modifier.align(Alignment.BottomCenter).padding(bottom = 58.dp))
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
