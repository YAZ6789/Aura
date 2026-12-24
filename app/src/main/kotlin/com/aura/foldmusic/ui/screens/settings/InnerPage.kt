package com.aura.foldmusic.ui.screens.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.LaptopPlayer
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.TapeMachine
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.HingeReadout
import kotlin.math.roundToInt

@Composable
internal fun InnerPage(state: AuraUiState, controller: AuraController, onOpen: (SettingsCategory) -> Unit) {
    val gs = state.glowSettings

    PageRow(SettingsCategory.WALLPAPERS, gs.wallpaperName(), onOpen)
    Line()
    PageRow(SettingsCategory.LYRICS, gs.lyricsWords(), onOpen)

    Group("iTunes") { Box(Modifier.findable("libraryDark")) { Segments(listOf(false to "Classic", true to "Dark"), gs.libraryDark) { v -> controller.updateGlowSettings { it.copy(libraryDark = v) } } } }
    Group("Tape machine") { Box(Modifier.findable("tapeMachine")) { Segments(TapeMachine.entries.map { it to it.title }, gs.tapeMachine) { v -> controller.updateGlowSettings { it.copy(tapeMachine = v) } } } }
    Group("When I open the phone", "Every player of the outer screen has its own screen in here. Swipe up from the bottom edge and rest there to change.") {
        Box(Modifier.findable("innerDefault")) {
            Chips(listOf<Pair<InnerScreen?, String>>(null to "Same as outside") + InnerScreen.entries.map { it to it.title }, gs.innerDefault) { v -> controller.updateGlowSettings { it.copy(innerDefault = v) } }
        }
    }

    Group("Half-folded") {
        SwitchRow("flex", "Half-folded mode", "Stand the phone like a laptop, or hold it like a book", gs.flexModeEnabled) { v -> controller.updateGlowSettings { it.copy(flexModeEnabled = v) } }
        if (gs.flexModeEnabled) {
            Note(
                when {
                    !HingeReadout.hasSensor -> "This phone doesn't tell apps its hinge angle, so this only works if the system reports it."
                    else -> HingeReadout.angle?.let { "Hinge now: ${it.roundToInt()}°. It starts below 158°." } ?: "Fold the phone a little to see its angle here."
                }, Modifier.padding(horizontal = Edge).padding(bottom = 12.dp)
            )
            Line()
            Label("On the lower half", Modifier.padding(horizontal = Edge, vertical = 12.dp))
            Box(Modifier.findable("flexPlayer")) {
                Segments(LaptopPlayer.entries.map { it to if (it == LaptopPlayer.PLAIN) "Plain" else it.title }, gs.laptopPlayer) { v -> controller.updateGlowSettings { it.copy(laptopPlayer = v) } }
            }
            Box(Modifier.height(14.dp))
            Line()
            SwitchRow("nightClock", "Night clock by itself", "From 10 at night to 7, when the half-folded phone is left alone for three minutes. The moon button starts it any time.", gs.nightClockAlone) { v -> controller.updateGlowSettings { it.copy(nightClockAlone = v) } }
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
