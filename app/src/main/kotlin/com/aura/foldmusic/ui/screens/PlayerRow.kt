package com.aura.foldmusic.ui.screens

import android.view.WindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.Standstill
import com.aura.foldmusic.ui.screens.decks.holdForSettings
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull

internal val CardInk = Color(0xFFFFF3E0)

/**
 * The players of the outer screen, or the screens of the inner one: one fills the phone, with no bars or buttons around it.
 * A swipe up from the bottom edge that rests lays all of them side by side, with the night light after them.
 *
 * [names] are those of the players and [chosen] is the one to show; the night light comes when its clock is on. [covered]
 * is true while something lies over them. When they are not [free], the one in front stays there.
 */
@Composable
internal fun PlayerRow(
    names: List<String>, chosen: Int, state: AuraUiState, controller: AuraController, covered: Boolean, hint: String?, onHinted: () -> Unit,
    onChoose: (Int) -> Unit, free: Boolean = true, settings: (Int) -> SettingsCategory?, looks: (Int) -> List<CardLook> = { emptyList() }, onCards: ((Boolean) -> Unit)? = null, reach: Reach = Reach.OUTER, page: @Composable (Int, AuraUiState) -> Unit
) {
    val night = names.size // one turn past the last player: the night light
    val target by rememberUpdatedState(chosen)
    val pager = rememberPagerState(initialPage = chosen, pageCount = { names.size + 1 })
    val scope = rememberCoroutineScope()
    val switcher = remember(pager) { PlayerSwitcher(pager, scope, controller, reach) }
    val choose by rememberUpdatedState(onChoose)

    // Follows a choice made elsewhere
    LaunchedEffect(chosen) { if (!switcher.isOpen) switcher.glide(chosen) }
    LaunchedEffect(switcher) { switcher.feel() }
    LaunchedEffect(switcher) { switcher.live() }

    // The choice is kept once it has come to rest, and not while the cards still lie there
    LaunchedEffect(switcher) {
        snapshotFlow { if (switcher.isDecided) pager.settledPage else null }.filterNotNull().distinctUntilChanged().drop(1).collect { page ->
            if (page == target) return@collect
            controller.setNightClock(page == night)
            if (page != night) choose(page)
        }
    }

    // Said when the cards lie there, and again once one of them has been chosen
    if (onCards != null) LaunchedEffect(switcher) {
        try {
            snapshotFlow { if (switcher.isOpen) true else if (switcher.isDecided) false else null }.filterNotNull().distinctUntilChanged().collect { onCards(it) }
        } finally { onCards(false) }
    }

    // Under something else, once that is fully in; back the moment it starts to leave
    var hidden by remember { mutableStateOf(covered) }
    LaunchedEffect(covered) { if (covered) delay(450); hidden = covered }
    // Every player gets ready while nobody waits for it, one at a time, so none has to be put together while the cards slide
    var ready by remember { mutableIntStateOf(1) }
    LaunchedEffect(Unit) { delay(1_300); while (ready < night) { if (switcher.isDecided) ready++; delay(600) } }
    val calm by controller.calmState.collectAsState()
    val view = LocalView.current
    // The page as it was when the row began to move. Not a state: whoever shows it is redrawn anyway when it matters
    val last = remember { arrayOf(state) }
    if (!switcher.holdsStill) last[0] = state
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
            .then(if (free) remember(switcher) {
                switcher.edge { view.rootWindowInsets?.getInsetsIgnoringVisibility(WindowInsets.Type.mandatorySystemGestures() or WindowInsets.Type.navigationBars())?.bottom ?: 0 }
            } else Modifier)
    ) {
        HorizontalPager(
            state = pager,
            userScrollEnabled = false,
            beyondViewportPageCount = ready,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            // Only the player in front moves and follows the clock. The others know what is playing and hold still; once the
            // cards lie there, each catches up with the time.
            val alive by remember { derivedStateOf { switcher.front == page } }
            val inFront by remember { derivedStateOf { switcher.at.roundToInt() == page } }
            var caughtUp by remember { mutableIntStateOf(0) }
            LaunchedEffect(switcher.isOpen) { if (switcher.isOpen) { delay(420L + 90L * page); Standstill.wait(); caughtUp++ } }
            val still = remember(calm, alive, caughtUp) { calm.copy(currentTime = state.currentTime) }
            val shown = if (alive) last[0] else still

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (inFront) 1f else 0f)
                    .graphicsLayer { switcher.place(page, this) }
                    .then((if (page == night) null else settings(page))?.let { Modifier.holdForSettings(controller, it) } ?: Modifier)
                    .then(if (alive) Modifier else Modifier.clearAndSetSemantics {}) // not there for a screen reader either
            ) {
              Box(Modifier.fillMaxSize().graphicsLayer { clip = true; compositingStrategy = if (switcher.isPicture(page)) CompositingStrategy.Offscreen else CompositingStrategy.Auto }) {
                if (page == night) NightClock(shown, controller, 0.dp, 0.dp, whole = true)
                else CompositionLocalProvider(LocalSeen provides (alive && !hidden)) { page(page, shown) }
              }
              Box(Modifier.fillMaxSize().graphicsLayer { alpha = switcher.shade(page) }.background(Color.Black))
            }
        }

        if (switcher.isOpen) {
            BackHandler { switcher.close(chosen) }
            Box(Modifier.fillMaxSize().systemGestureExclusion().then(remember(switcher) { switcher.cards() }).semantics { contentDescription = "Players. Slide to look, tap to choose" })
        }
        val front by remember { derivedStateOf { switcher.at.roundToInt() } }
        Text(
            names.getOrNull(front) ?: "Night light", color = CardInk, fontSize = 24.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 54.dp).graphicsLayer {
                // One name goes as the next one comes
                alpha = switcher.label(front)
            }
        )
        // Put together once the row rests, and then faded in
        val laid by remember { derivedStateOf { switcher.isOpen || switcher.shrunk > 0.8f } }
        val at = switcher.front
        if (laid && at < night) key(at) {
            val come = remember { Animatable(0f) }
            LaunchedEffect(Unit) { come.animateTo(1f, tween(170)) }
            CardLooks(remember(state.glowSettings) { looks(at) }, controller, Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = switcher.label(at) * come.value })
        }

        Hint(hint, onHinted, visible = hint != null && free && !switcher.isOpen && !covered && chosen != night, reach, Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
    }
}

/** Said once, on the first player you see: how to get to Settings and to the other players. */
@Composable
private fun Hint(words: String?, onHinted: () -> Unit, visible: Boolean, reach: Reach, modifier: Modifier) {
    LaunchedEffect(visible) { if (visible) { delay(8_000); onHinted() } }
    val said = remember { words }
    AnimatedVisibility(visible, enter = fadeIn(tween(500, delayMillis = 900)), exit = fadeOut(tween(400)), modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xF5111216)).padding(horizontal = 22.dp, vertical = 13.dp)
        ) {
            Text((words ?: said).orEmpty(), color = CardInk, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Text("Swipe up from the bottom${if (reach.flicks) "" else " and rest there"} to change players", color = CardInk.copy(alpha = 0.78f), fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}
