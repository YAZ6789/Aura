package com.aura.foldmusic.ui.screens

import androidx.compose.runtime.Composable
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.page
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.decks.CassetteTapeDeck
import com.aura.foldmusic.ui.screens.decks.ClassicIpodDeck
import com.aura.foldmusic.ui.screens.decks.VinylTurntableDeck

/** The closed phone: the iPod, the record player, the tape player or the mini player. */
@Composable
fun CoverScreenDecksView(state: AuraUiState, controller: AuraController, onImportLocalAudio: () -> Unit = {}) {
    val decks = CoverDeckStyle.entries
    val deck = state.deck
    PlayerRow(
        decks.map { it.title }, if (state.nightClock) decks.size else deck.ordinal, state, controller,
        covered = state.showSettingsSheet || state.showLibrary,
        hint = (if (deck == CoverDeckStyle.IPOD) "Hold the center button for Settings" else "Hold the player for Settings").takeIf { !state.glowSettings.hintShown },
        onHinted = { controller.updateGlowSettings { it.copy(hintShown = true) } },
        onChoose = { page -> controller.updateGlowSettings { it.copy(coverDeckStyle = decks[page]) } },
        settings = { page -> decks[page].page },
        looks = { page -> state.glowSettings.looksOf(decks[page]) }
    ) { page, shown ->
        when (decks[page]) {
            CoverDeckStyle.VINYL -> VinylTurntableDeck(state = shown, controller = controller)
            CoverDeckStyle.IPOD -> ClassicIpodDeck(state = shown, controller = controller)
            CoverDeckStyle.CASSETTE -> CassetteTapeDeck(state = shown, controller = controller)
            CoverDeckStyle.MINI -> MiniPlayer(state = shown, controller = controller, onImportLocalAudio = onImportLocalAudio)
        }
    }
}
