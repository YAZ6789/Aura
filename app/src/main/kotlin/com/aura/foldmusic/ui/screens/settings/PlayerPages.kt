package com.aura.foldmusic.ui.screens.settings

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.page
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodEra
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.RecordControls
import com.aura.foldmusic.ui.screens.decks.RecordControlsSample
import com.aura.foldmusic.ui.screens.decks.RecordStyle
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import com.aura.foldmusic.widget.WidgetArt
import com.aura.foldmusic.widget.WidgetKind
import com.aura.foldmusic.widget.WidgetSync

/** The page of one player. All of them go the same way: how it looks now, its designs, what it does, its light, and what it shares with the others. */
@Composable
internal fun PlayerPage(page: SettingsCategory, state: AuraUiState, controller: AuraController, onOpen: (SettingsCategory) -> Unit) {
    PlayerPicture(page, state, Modifier.fillMaxWidth().padding(horizontal = Edge).padding(top = 8.dp, bottom = 4.dp).height(230.dp))
    PutThere(page, state, controller)
    when (page) {
        SettingsCategory.INNER_RECORD -> {
            RecordLooks(state, controller)
            Box(Modifier.findable("covers")) { Group("Your covers", "Take the record off and slide it into its sleeve: all your covers come out of it. Pick one, then close the phone or play it there.") {} }
            Shared(InnerScreen.RECORD, "Warm, like the lamp next to it", state, controller, onOpen)
        }
        SettingsCategory.INNER_ITUNES -> {
            Group("Design") {
                Box(Modifier.findable("libraryDark")) { Segments(listOf(false to "Classic", true to "Dark"), state.glowSettings.libraryDark) { v -> controller.updateGlowSettings { it.copy(libraryDark = v) } } }
            }
            Group("Now Playing") {
                SwitchRow("libraryLyrics", "Lyrics", "Off, it shows what comes next", state.glowSettings.libraryLyrics) { v -> controller.updateGlowSettings { it.copy(libraryLyrics = v) } }
                Line()
                OwnLight(InnerScreen.ITUNES, "Light and soft, or deep when iTunes is dark", state, controller)
            }
        }
        SettingsCategory.INNER_TAPE -> {
            TapeLooks(state, controller)
            Shared(InnerScreen.TAPE, "Bars like its level lamps", state, controller, onOpen)
        }
        SettingsCategory.INNER_PLAYER -> {
            Group("Design") {
                PageRow(SettingsCategory.WALLPAPERS, state, onOpen)
                Line()
                PageRow(SettingsCategory.EDGE_LIGHTING, state, onOpen)
                Line()
                PageRow(SettingsCategory.LYRICS, state, onOpen)
            }
            Group("Touch and care") {
                SwipeRow(state, controller)
                Line()
                SwitchRow("shift", "Protect the screen", "Moves the clock a tiny bit now and then so it never leaves a mark", state.glowSettings.oledBurnInShift) { v -> controller.updateGlowSettings { it.copy(oledBurnInShift = v) } }
            }
        }
        SettingsCategory.OUTER_RECORD -> RecordLooks(state, controller)
        SettingsCategory.OUTER_TAPE -> TapeLooks(state, controller)
        SettingsCategory.OUTER_IPOD -> IpodLooks(state, controller)
        SettingsCategory.OUTER_MINI -> {
            MiniLooks(state, controller)
            Group("Touch and lyrics") {
                SwipeRow(state, controller)
                Line()
                PageRow(SettingsCategory.LYRICS, state, onOpen)
            }
        }
        else -> Unit
    }
}

/** Puts this player on its screen, while another one is there. */
@Composable
private fun PutThere(page: SettingsCategory, state: AuraUiState, controller: AuraController) {
    val outer = CoverDeckStyle.entries.firstOrNull { it.page == page }
    val inner = InnerScreen.entries.firstOrNull { it.page == page }
    val away = if (outer != null) outer != state.deck else state.innerIsOn && inner != state.inner // the inner screen can only change while it is there
    if (away) Box(Modifier.padding(top = 14.dp)) {
        ButtonsRow {
            PillButton(if (outer != null) "Put it on the outer screen" else "Put it on the inner screen", Modifier.weight(1f), strong = false) {
                if (outer != null) controller.updateGlowSettings { it.copy(coverDeckStyle = outer) } else if (inner != null) controller.show(inner)
            }
        }
    }
}

/** The light of a player of the inner screen, and the lyrics, which are the same everywhere. */
@Composable
private fun Shared(screen: InnerScreen, light: String, state: AuraUiState, controller: AuraController, onOpen: (SettingsCategory) -> Unit) = Group("Light and lyrics") {
    OwnLight(screen, light, state, controller)
    Line()
    PageRow(SettingsCategory.LYRICS, state, onOpen)
}

@Composable
private fun OwnLight(screen: InnerScreen, note: String, state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    SwitchRow("light${screen.name}", "Edge light", note, gs.isEnabled && screen in gs.ownLights) { v ->
        // One of them on its own can't shine while all lights are off
        controller.updateGlowSettings { it.copy(ownLights = if (v) it.ownLights + screen else it.ownLights - screen, isEnabled = it.isEnabled || v) }
    }
}

@Composable
private fun SwipeRow(state: AuraUiState, controller: AuraController) =
    SwitchRow("swipe", "Swipe the cover to change songs", "Left or right", state.glowSettings.swipeArtToSkip) { v -> controller.updateGlowSettings { it.copy(swipeArtToSkip = v) } }

private const val BOTH = "The same inside and outside."

@Composable
private fun RecordLooks(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    val kit = LocalKit.current
    val palette = state.albumPalette.map { it.composeColor }
    val design = TurntableDesign.byId(gs.turntableDesignId)
    Group("Design", BOTH) {
        Box(Modifier.findable("turntable")) {
            SwatchGrid(TurntableDesign.entries, design, { it.title }, { listOf(it.plinth, it.accent) }) { d -> controller.updateGlowSettings { it.copy(turntableDesignId = d.id) } }
        }
    }
    Group("Record") {
        Box(Modifier.findable("record")) {
            SwatchGrid(RecordStyle.entries, RecordStyle.byId(gs.recordStyleId), { it.title }, { it.swatches(palette) }) { r -> controller.updateGlowSettings { it.copy(recordStyleId = r.id) } }
        }
    }
    Group("Buttons") {
        Column(Modifier.findable("recordButtons").padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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

@Composable
private fun TapeLooks(state: AuraUiState, controller: AuraController) = Group("Design", BOTH) {
    Box(Modifier.findable("tape")) {
        SwatchGrid(CassetteDesign.entries, CassetteDesign.byId(state.glowSettings.cassetteDesignId), { it.title }, { it.swatches }) { t -> controller.updateGlowSettings { it.copy(cassetteDesignId = t.id) } }
    }
}

@Composable
private fun IpodLooks(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    val skin = IpodSkin.byId(gs.ipodSkinId)
    Group("Model") {
        Box(Modifier.findable("ipodModel")) {
            Chips(IpodEra.entries.map { it to "${it.title}, ${it.year}" }, skin.era) { era -> controller.updateGlowSettings { it.copy(ipodSkinId = era.skins.first().id) } }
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

/** The three widgets, each drawn the way it will look on the home screen. */
@Composable
internal fun WidgetsPage(state: AuraUiState, controller: AuraController) {
    val context = LocalContext.current
    var kind by rememberSaveable { mutableStateOf(WidgetKind.NANO) }
    Column(Modifier.findable("widgets"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Note("Pick a look here, and the ones already on your home screen change with it.", Modifier.padding(horizontal = Edge))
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
