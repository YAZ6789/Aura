package com.aura.foldmusic.ui.screens.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodEra
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.RecordStyle
import com.aura.foldmusic.ui.screens.decks.TurntableDesign

@Composable
internal fun CoverPage(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    val kit = LocalKit.current
    val deck = gs.coverDeckStyle
    val palette = state.albumPalette.map { it.composeColor }
    val skin = IpodSkin.byId(gs.ipodSkinId)
    val tape = CassetteDesign.byId(gs.cassetteDesignId)

    // Search can land on a design whose deck isn't showing yet
    LaunchedEffect(kit.found) {
        val wanted = when (kit.found) {
            "ipodModel", "ipodFinish", "backlight" -> CoverDeckStyle.IPOD
            "turntable", "record" -> CoverDeckStyle.VINYL
            "tape" -> CoverDeckStyle.CASSETTE
            else -> null
        }
        if (wanted != null && wanted != deck) controller.updateGlowSettings { it.copy(coverDeckStyle = wanted) }
    }

    Box(Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 8.dp, bottom = 20.dp).height(260.dp)) {
        AnimatedContent(
            deck,
            transitionSpec = { (fadeIn(tween(220)) + scaleIn(spring(0.75f, 380f), 0.86f)) togetherWith (fadeOut(tween(140)) + scaleOut(tween(200), 0.92f)) },
            label = "deck"
        ) { d ->
            when (d) {
                CoverDeckStyle.IPOD -> IpodDrawing(skin, state.currentArtwork, palette, Modifier.fillMaxSize())
                CoverDeckStyle.VINYL -> TurntableDrawing(TurntableDesign.byId(gs.turntableDesignId), RecordStyle.byId(gs.recordStyleId), state.currentArtwork, palette, state.isPlaying, Modifier.fillMaxSize().padding(vertical = 8.dp))
                CoverDeckStyle.CASSETTE -> TapeDrawing(tape, state.currentArtwork, palette, state.isPlaying, Modifier.fillMaxSize().padding(vertical = 8.dp))
            }
        }
    }

    Column(Modifier.findable("deck"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Segments(listOf(CoverDeckStyle.IPOD to "iPod", CoverDeckStyle.VINYL to "Record player", CoverDeckStyle.CASSETTE to "Tape"), deck) { d ->
            controller.updateGlowSettings { it.copy(coverDeckStyle = d) }
        }
        Note("On the cover screen, swipe along the bottom edge to switch.", Modifier.padding(horizontal = Edge))
    }

    when (deck) {
        CoverDeckStyle.IPOD -> {
            Group("Model") {
                Box(Modifier.findable("ipodModel")) {
                    Chips(IpodEra.entries.map { it to "${it.title}, ${it.year}" }, skin.era) { era ->
                        controller.updateGlowSettings { it.copy(ipodSkinId = era.skins.first().id) }
                    }
                }
            }
            Group("Color") {
                Box(Modifier.findable("ipodFinish")) {
                    SwatchGrid(skin.era.skins, skin, { it.title }, { listOf(it.body, it.wheel) }) { s -> controller.updateGlowSettings { it.copy(ipodSkinId = s.id) } }
                }
            }
            Group("Screen light", "How long the iPod's screen stays lit after you touch it.") {
                Box(Modifier.findable("backlight")) {
                    Segments(listOf(10 to "10 s", 30 to "30 s", 60 to "1 min", 0 to "Always"), gs.ipodBacklightSeconds) { s -> controller.updateGlowSettings { it.copy(ipodBacklightSeconds = s) } }
                }
            }
        }
        CoverDeckStyle.VINYL -> {
            Group("Design") {
                Box(Modifier.findable("turntable")) {
                    SwatchGrid(TurntableDesign.entries, TurntableDesign.byId(gs.turntableDesignId), { it.title }, { listOf(it.plinth, it.accent) }) { d -> controller.updateGlowSettings { it.copy(turntableDesignId = d.id) } }
                }
            }
            Group("Record") {
                Box(Modifier.findable("record")) {
                    SwatchGrid(RecordStyle.entries, RecordStyle.byId(gs.recordStyleId), { it.title }, { it.swatches(palette) }) { r -> controller.updateGlowSettings { it.copy(recordStyleId = r.id) } }
                }
            }
        }
        CoverDeckStyle.CASSETTE -> Group("Tape player") {
            Box(Modifier.findable("tape")) {
                SwatchGrid(CassetteDesign.entries, tape, { it.title }, { it.swatches }) { t ->
                    controller.updateGlowSettings { it.copy(cassetteDesignId = t.id) }
                }
            }
        }
    }
}
