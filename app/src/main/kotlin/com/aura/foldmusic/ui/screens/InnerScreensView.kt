package com.aura.foldmusic.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.page
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.screens.decks.BoomboxView
import com.aura.foldmusic.ui.screens.decks.DeckPlace
import com.aura.foldmusic.ui.screens.decks.VinylTurntableDeck
import com.aura.foldmusic.ui.screens.library.LibraryView

/** The open phone: a screen for every player of the outer one. In tent mode it is always the big player. */
@Composable
internal fun InnerScreensView(state: AuraUiState, inner: InnerScreen, controller: AuraController, foldInfo: FoldDisplayInfo, onImportLocalAudio: () -> Unit) {
    val screens = InnerScreen.entries
    val calm by controller.calmState.collectAsState() // for those that don't show the time, or look it up themselves
    // Nothing moves here while the month or the tape desk lies over it
    val covered = state.showStats || state.tapeOnDesk != null
    // The night light has its place on a phone that stands like a laptop, and otherwise the whole screen
    val night = state.nightClock && foldInfo.posture != FoldPosture.FLEX_TABLETOP
    Crossfade(foldInfo.isFlex && !night && inner != InnerScreen.PLAYER, animationSpec = tween(420), label = "inner") { halfFolded ->
        if (halfFolded) CompositionLocalProvider(LocalSeen provides !covered) { FullScreenStageView(state, controller, foldInfo, onImportLocalAudio) }
        else PlayerRow(
            screens.map { it.title }, if (night) screens.size else inner.ordinal, state, controller, covered,
            hint = (if (inner == InnerScreen.ITUNES) "Every player has its own screen in here" else "Hold the player for Settings").takeIf { !state.glowSettings.innerHintShown },
            onHinted = { controller.updateGlowSettings { it.copy(innerHintShown = true) } },
            onChoose = { controller.show(screens[it]) }, free = !foldInfo.isFlex,
            settings = { screens[it].takeIf { s -> s == InnerScreen.RECORD || s == InnerScreen.TAPE }?.page }, // the big player does it itself, and iTunes has a button
            looks = { state.glowSettings.looksOf(screens[it]) }, onCards = controller::setChoosing, reach = Reach.INNER
        ) { page, shown ->
            when (screens[page]) {
                InnerScreen.RECORD -> VinylTurntableDeck(shown, controller, DeckPlace.INNER)
                InnerScreen.ITUNES -> LibraryView(calm, controller, isUnfolded = true)
                InnerScreen.TAPE -> BoomboxView(shown, controller)
                InnerScreen.PLAYER -> FullScreenStageView(shown, controller, foldInfo, onImportLocalAudio)
            }
        }
    }
}
