package com.aura.foldmusic.ui.screens.decks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.partOf
import com.aura.foldmusic.ui.components.rememberPosition

/** The closed Fold 8 as a portable tape player: the cassette in its door on top, the keys below. */
@Composable
fun CassetteTapeDeck(state: AuraUiState, controller: AuraController, onTable: Boolean = false) {
    val on = state.glowSettings.hapticControls
    val haptics = controller.haptics
    val design = CassetteDesign.byId(state.glowSettings.cassetteDesignId)
    val mixtape = mixtapeIn(state, controller)
    val tape = rememberTape(state, controller)
    val motion = tape.motion
    val position = rememberPosition(controller, state.currentTime)
    val counter = { TapeGeometry.counter(position.doubleValue.partOf(state.duration)) }
    val colors = remember(state.albumPalette) { printed(state.albumPalette) }

    val (notice, changeLook) = rememberTapeLook(design, controller)

    val controls: @Composable (Modifier, Dp) -> Unit = { modifier, unit ->
        val connect = { haptics.mechanicalClick(on); controller.connectSpotify() }
        Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
            if (design.front == TapeFront.GLOW) GlowPanel(design, state, notice, tape.isSideB, motion, counter, Modifier.fillMaxWidth().height(unit * 0.385f), connect)
            else {
                TapeLevels(design, motion, colors, counter, unit * 0.030f, Modifier.fillMaxWidth().height(unit * 0.150f))
                TapeDisplay(design, state, notice, tape.isSideB, Modifier.fillMaxWidth().height(unit * 0.195f), connect)
            }
            TapeKeys(design, state, controller, tape, colors, Modifier.fillMaxWidth().height(unit * 0.245f), changeLook)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val w = maxWidth
        val h = maxHeight
        val top = (cutout + 4.dp).coerceAtLeast(h * 0.022f)
        val bottom = if (onTable) 24.dp else 58.dp // clear of the deck-switching swipe strip
        if (w > h * 1.05f) {
            val doorW = min(w * 0.54f, (h - top - bottom) / 0.665f)
            val doorH = doorW * 0.665f
            PlayerBody(design, colors, h)
            Row(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = top, bottom = bottom), Arrangement.spacedBy(22.dp), Alignment.CenterVertically) {
                TapeDoor(design, state, tape, mixtape, doorW, CoverDeckStyle.CASSETTE.name)
                BoxWithConstraints(Modifier.weight(1f).height(doorH)) { controls(Modifier.fillMaxSize(), min(maxWidth, maxHeight / 0.66f)) }
            }
        } else {
            val side = w * 0.036f
            val unit = min(w, (h - top - bottom) / 1.33f)
            val doorW = unit - side * 2
            val doorH = (doorW * 0.92f) * TapeGeometry.HEIGHT + doorW * 0.08f
            PlayerBody(design, colors, top + doorH + unit * 0.030f)
            Column(Modifier.fillMaxSize().padding(top = top, bottom = bottom), horizontalAlignment = Alignment.CenterHorizontally) {
                TapeDoor(design, state, tape, mixtape, doorW, CoverDeckStyle.CASSETTE.name)
                Spacer(Modifier.height(unit * 0.070f))
                controls(Modifier.width(doorW).weight(1f), unit)
            }
        }
    }
}
