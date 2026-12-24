package com.aura.foldmusic.ui.screens.settings

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.aura.foldmusic.ui.screens.decks.RecordControlsSample
import com.aura.foldmusic.ui.screens.decks.RecordControls
import android.widget.Toast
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodEra
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.RecordStyle
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.asImageBitmap
import com.aura.foldmusic.widget.WidgetArt
import com.aura.foldmusic.widget.WidgetKind
import com.aura.foldmusic.widget.WidgetSync

@Composable
internal fun OuterPage(state: AuraUiState, controller: AuraController, onOpen: (SettingsCategory) -> Unit) {
    val gs = state.glowSettings
    val kit = LocalKit.current
    val deck = gs.coverDeckStyle
    val palette = state.albumPalette.map { it.composeColor }
    val skin = IpodSkin.byId(gs.ipodSkinId)
    val tape = CassetteDesign.byId(gs.cassetteDesignId)

    // Which player's designs are on the page. Search can point at another one without changing what the outer screen shows.
    var shown by remember(deck) { mutableStateOf(deck) }
    remember(kit.found) {
        when (kit.found) {
            "ipodModel", "ipodFinish", "ipodScreen", "ipodDark", "backlight" -> shown = CoverDeckStyle.IPOD
            "turntable", "record", "recordButtons" -> shown = CoverDeckStyle.VINYL
            "tape" -> shown = CoverDeckStyle.CASSETTE
            "miniBackground", "miniMoves", "miniLights" -> shown = CoverDeckStyle.MINI
        }
    }

    Box(Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 8.dp, bottom = 20.dp).height(260.dp)) {
        AnimatedContent(
            shown,
            transitionSpec = { (fadeIn(tween(220)) + scaleIn(spring(0.75f, 380f), 0.86f)) togetherWith (fadeOut(tween(140)) + scaleOut(tween(200), 0.92f)) },
            label = "deck"
        ) { d ->
            when (d) {
                CoverDeckStyle.IPOD -> IpodDrawing(skin, gs.ipodOneColor, gs.ipodDarkScreen, state.currentArtwork, palette, Modifier.fillMaxSize())
                CoverDeckStyle.VINYL -> TurntableDrawing(TurntableDesign.byId(gs.turntableDesignId), RecordStyle.byId(gs.recordStyleId), state.currentArtwork, palette, state.isPlaying, Modifier.fillMaxSize().padding(vertical = 8.dp))
                CoverDeckStyle.CASSETTE -> TapeDrawing(tape, state.currentArtwork, palette, state.isPlaying, Modifier.fillMaxSize().padding(vertical = 8.dp))
                CoverDeckStyle.MINI -> MiniDrawing(state.currentArtwork, palette, Modifier.fillMaxSize())
            }
        }
    }

    Column(Modifier.findable("deck"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Segments(CoverDeckStyle.entries.map { it to it.short }, shown) { d ->
            shown = d
            controller.updateGlowSettings { it.copy(coverDeckStyle = d) }
        }
        Note("On the outer screen, swipe up from the bottom edge and rest there to change players.", Modifier.padding(horizontal = Edge))
    }

    when (shown) {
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
            Group("Screen", if (skin.era.colorScreen) null else "This iPod really had a black-and-white one.") {
                Box(Modifier.findable("ipodDark")) {
                    Segments(listOf(false to "White", true to "Black"), gs.ipodDarkScreen) { v -> controller.updateGlowSettings { it.copy(ipodDarkScreen = v) } }
                }
                if (!skin.era.colorScreen) Box(Modifier.padding(top = 10.dp).findable("ipodScreen")) {
                    Segments(listOf(false to "Color", true to "Black and white"), gs.ipodOneColor) { v -> controller.updateGlowSettings { it.copy(ipodOneColor = v) } }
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
            Group("Buttons") {
                Column(Modifier.findable("recordButtons").padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val design = TurntableDesign.byId(gs.turntableDesignId)
                    RecordControls.entries.forEach { kind ->
                        Column(Modifier.fillMaxWidth().pickable(kind == RecordControls.byId(gs.recordControlsId)) { kit.mark(); controller.updateGlowSettings { it.copy(recordControlsId = kind.id) } }) {
                            Box(Modifier.fillMaxWidth()) {
                                RecordControlsSample(kind, design, palette.firstOrNull() ?: design.accent, state.volume, Modifier.fillMaxWidth().clearAndSetSemantics {}.padding(4.dp).clip(RoundedCornerShape(12.dp)))
                                // Only a picture here: touching it chooses it
                                Box(Modifier.matchParentSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } })
                            }
                            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 12.dp)) {
                                Label(kind.title)
                                Note(kind.note)
                            }
                        }
                    }
                }
            }
        }
        CoverDeckStyle.MINI -> {
            MiniLooks(state, controller)
            Group("From the inner screen") {
                if (gs.miniBackground == null) { PageRow(SettingsCategory.WALLPAPERS, gs.wallpaperName(), onOpen); Line() }
                PageRow(SettingsCategory.LYRICS, gs.lyricsWords(), onOpen)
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

    Group("Closing the phone") {
        Label("What I see then", Modifier.padding(horizontal = Edge).padding(bottom = 10.dp))
        Box(Modifier.findable("outerDefault").padding(bottom = 14.dp)) {
            Chips(listOf<Pair<CoverDeckStyle?, String>>(null to "Same as inside") + CoverDeckStyle.entries.map { it to it.title }, gs.outerDefault) { v -> controller.updateGlowSettings { it.copy(outerDefault = v) } }
        }
        Line()
        SwitchRow("stayOpen", "Stay open when I close the phone", "Aura goes straight to the outer screen, no swipe needed", gs.stayOpenWhenClosed) { v -> controller.updateGlowSettings { it.copy(stayOpenWhenClosed = v) } }
        Line()
        Column(Modifier.findable("nightLight").fillMaxWidth().padding(horizontal = Edge, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Label("Night light")
            Note("It comes after the last player. Slide up or down for the light. On the iPod it is also under Extras.")
        }
    }

    Widgets(state, controller)
}

/** The three widgets, each drawn the way it will look on the home screen. */
@Composable
private fun Widgets(state: AuraUiState, controller: AuraController) {
    val context = LocalContext.current
    var kind by rememberSaveable { mutableStateOf(WidgetKind.NANO) }
    Group("Widgets", "Small players for your home screen. Pick a look here, and the ones already there change with it.") {
        Column(Modifier.findable("widgets"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Segments(listOf(WidgetKind.NANO to "iPod nano", WidgetKind.TAPE to "Tape", WidgetKind.RECORD to "Record player"), kind) { kind = it }
            val look = WidgetSync.look(state)
            Box(Modifier.fillMaxWidth().height(230.dp).padding(horizontal = Edge), contentAlignment = Alignment.Center) {
                val (w, h) = if (kind == WidgetKind.NANO) 128f to 224f else 270f to 170f
                val picture = remember(kind, look) { WidgetArt.draw(kind, look, w, h, 2.6f).asImageBitmap() }
                Image(picture, "How the widget looks", Modifier.size(w.dp, h.dp))
            }
            when (kind) {
                WidgetKind.NANO -> SwatchGrid(IpodEra.NANO.skins, look.nano, { it.title }, { listOf(it.body, it.wheel) }) { s -> controller.updateGlowSettings { it.copy(widgetNanoId = s.id) } }
                WidgetKind.TAPE -> SwatchGrid(CassetteDesign.entries, look.tape, { it.title }, { it.swatches }) { t -> controller.updateGlowSettings { it.copy(widgetTapeId = t.id) } }
                WidgetKind.RECORD -> SwatchGrid(TurntableDesign.entries, look.turntable, { it.title }, { listOf(it.plinth, it.accent) }) { t -> controller.updateGlowSettings { it.copy(widgetTurntableId = t.id) } }
            }
            ButtonsRow {
                PillButton("Add to home screen", Modifier.weight(1f), AuraIcons.Plus) {
                    if (!WidgetSync.offer(context, WidgetSync.all.first { it.kind == kind })) Toast.makeText(context, "Hold an empty spot on your home screen, then pick Widgets and Aura", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
