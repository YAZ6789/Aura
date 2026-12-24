package com.aura.foldmusic.ui.screens.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.LaptopPlayer
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.HingeReadout
import kotlin.math.roundToInt

/** What Aura does while the phone stands half open. */
@Composable
internal fun TentPage(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings

    SwitchRow("flex", "Tent mode", "Stand the phone half open like a laptop, or hold it like a book", gs.flexModeEnabled) { v -> controller.updateGlowSettings { it.copy(flexModeEnabled = v) } }
    Note(
        when {
            !HingeReadout.hasSensor -> "This phone doesn't tell apps its hinge angle, so this only works if the system reports it."
            else -> HingeReadout.angle?.let { "Hinge now: ${it.roundToInt()}°. It starts below 158°." } ?: "Fold the phone a little to see its angle here."
        }, Modifier.padding(horizontal = Edge).padding(bottom = 12.dp)
    )
    if (!gs.flexModeEnabled) return

    Group("On the lower half") {
        Box(Modifier.findable("flexPlayer")) {
            Segments(LaptopPlayer.entries.map { it to if (it == LaptopPlayer.PLAIN) "Plain" else it.title }, gs.laptopPlayer) { v -> controller.updateGlowSettings { it.copy(laptopPlayer = v) } }
        }
    }
    Group("At night") {
        SwitchRow("nightClock", "Night clock by itself", "From 10 at night to 7, when the phone is left standing alone for three minutes. The moon button starts it any time.", gs.nightClockAlone) { v -> controller.updateGlowSettings { it.copy(nightClockAlone = v) } }
    }
}
