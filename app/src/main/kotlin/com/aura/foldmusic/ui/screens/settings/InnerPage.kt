package com.aura.foldmusic.ui.screens.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState

@Composable
internal fun InnerPage(state: AuraUiState, controller: AuraController, onOpen: (SettingsCategory) -> Unit) {
    val gs = state.glowSettings

    PageRow(SettingsCategory.WALLPAPERS, gs.wallpaperName(), onOpen)
    Line()
    PageRow(SettingsCategory.LYRICS, gs.lyricsWords(), onOpen)

    Group("iTunes") {
        Box(Modifier.findable("libraryDark")) { Segments(listOf(false to "Classic", true to "Dark"), gs.libraryDark) { v -> controller.updateGlowSettings { it.copy(libraryDark = v) } } }
        SwitchRow("libraryLyrics", "Lyrics on Now Playing", "Off, it shows what comes next", gs.libraryLyrics) { v -> controller.updateGlowSettings { it.copy(libraryLyrics = v) } }
    }
    Group("When I open the phone", "Every player of the outer screen has its own screen in here. Swipe up from the bottom edge to change.") {
        Box(Modifier.findable("innerDefault")) {
            Chips(listOf<Pair<InnerScreen?, String>>(null to "Same as outside") + InnerScreen.entries.map { it to it.title }, gs.innerDefault) { v -> controller.updateGlowSettings { it.copy(innerDefault = v) } }
        }
    }

    Group("Touch and care") {
        SwitchRow("swipe", "Swipe the cover to change songs", "Left or right", gs.swipeArtToSkip) { v -> controller.updateGlowSettings { it.copy(swipeArtToSkip = v) } }
        Line()
        SwitchRow("shift", "Protect the screen", "Moves the clock a tiny bit now and then so it never leaves a mark", gs.oledBurnInShift) { v -> controller.updateGlowSettings { it.copy(oledBurnInShift = v) } }
    }
}

/** Opens a page that lies inside this one. */
@Composable
internal fun PageRow(page: SettingsCategory, note: String?, onOpen: (SettingsCategory) -> Unit) = ActionRow(page.title, note, page.glyph) { onOpen(page) }
