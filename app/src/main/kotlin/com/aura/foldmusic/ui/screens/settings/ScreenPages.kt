package com.aura.foldmusic.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.page
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.RecordStyle
import com.aura.foldmusic.ui.screens.decks.TurntableDesign

/** The inner screen: its players, each with a page of its own, and what comes up when the phone opens. */
@Composable
internal fun InnerPage(state: AuraUiState, controller: AuraController, onOpen: (SettingsCategory) -> Unit) {
    val gs = state.glowSettings
    PlayerTiles("inside", InnerScreen.entries.map { it.page }, state.innerPlayer.page, state, onOpen)
    Group("When I open the phone") {
        Box(Modifier.findable("innerDefault")) {
            Chips(listOf<Pair<InnerScreen?, String>>(null to "Same as outside") + InnerScreen.entries.map { it to it.title }, gs.innerDefault) { v -> controller.updateGlowSettings { it.copy(innerDefault = v) } }
        }
    }
}

/** The outer screen, put together the same way. */
@Composable
internal fun OuterPage(state: AuraUiState, controller: AuraController, onOpen: (SettingsCategory) -> Unit) {
    val gs = state.glowSettings
    PlayerTiles("deck", CoverDeckStyle.entries.map { it.page }, state.deck.page, state, onOpen)
    Group("When I close the phone") {
        Box(Modifier.findable("outerDefault").padding(bottom = 10.dp)) {
            Chips(listOf<Pair<CoverDeckStyle?, String>>(null to "Same as inside") + CoverDeckStyle.entries.map { it to it.title }, gs.outerDefault) { v -> controller.updateGlowSettings { it.copy(outerDefault = v) } }
        }
        SwitchRow("stayOpen", "Stay open when I close the phone", "Aura goes straight to the outer screen, no swipe needed", gs.stayOpenWhenClosed) { v -> controller.updateGlowSettings { it.copy(stayOpenWhenClosed = v) } }
    }
    Box(Modifier.findable("nightLight")) { Group("Night light", "It comes after the last player. Slide up or down for the light. On the iPod it is also under Extras.") {} }
    Group("Home screen") { PageRow(SettingsCategory.WIDGETS, state, onOpen) }
}

/** The players of a screen as they look now, two in a row. A tap opens the page of one. */
@Composable
private fun PlayerTiles(key: String, pages: List<SettingsCategory>, on: SettingsCategory, state: AuraUiState, onOpen: (SettingsCategory) -> Unit) {
    val kit = LocalKit.current
    Column(Modifier.findable(key).padding(horizontal = Edge).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Note("Tap a player to change it. To switch, swipe up from the bottom edge and rest there.", Modifier.padding(bottom = 4.dp))
        pages.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { page ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Paper.Raised).clickable(role = Role.Button) { kit.tap(); onOpen(page) }.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 12.dp)
                    ) {
                        PlayerPicture(page, state, Modifier.fillMaxWidth().height(112.dp))
                        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Label(page.title, Modifier.weight(1f), maxLines = 1, weight = FontWeight.Medium)
                            if (page == on) Text(
                                "On now", color = kit.onAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                                modifier = Modifier.clip(CircleShape).background(kit.accent).padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Note(page.status(state), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** A player in its colors of now, small on its tile and large on its page. */
@Composable
internal fun PlayerPicture(page: SettingsCategory, state: AuraUiState, modifier: Modifier) {
    val gs = state.glowSettings
    val art = state.currentArtwork
    val palette = remember(state.albumPalette) { state.albumPalette.map { it.composeColor } }
    when (page) {
        SettingsCategory.INNER_RECORD, SettingsCategory.OUTER_RECORD -> TurntableDrawing(TurntableDesign.byId(gs.turntableDesignId), RecordStyle.byId(gs.recordStyleId), art, palette, state.isPlaying, modifier)
        SettingsCategory.INNER_ITUNES -> LibraryDrawing(gs.libraryDark, art, palette, modifier)
        SettingsCategory.INNER_TAPE -> BoomboxDrawing(CassetteDesign.byId(gs.cassetteDesignId), art, palette, state.isPlaying, modifier)
        SettingsCategory.INNER_PLAYER -> StageDrawing(gs, art, palette, modifier)
        SettingsCategory.OUTER_IPOD -> IpodDrawing(IpodSkin.byId(gs.ipodSkinId), gs.ipodOneColor, gs.ipodDarkScreen, art, palette, modifier)
        SettingsCategory.OUTER_TAPE -> TapeDrawing(CassetteDesign.byId(gs.cassetteDesignId), art, palette, state.isPlaying, modifier)
        SettingsCategory.OUTER_MINI -> MiniDrawing(art, palette, modifier)
        else -> Unit
    }
}

/** Opens a page that belongs here, and says what it is set to. */
@Composable
internal fun PageRow(page: SettingsCategory, state: AuraUiState, onOpen: (SettingsCategory) -> Unit) = ActionRow(page.title, page.status(state), page.glyph) { onOpen(page) }
