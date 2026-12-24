package com.aura.foldmusic.ui.screens.decks

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.partOf
import com.aura.foldmusic.ui.components.rememberPosition
import com.aura.foldmusic.ui.screens.SyncedLyricsView
import kotlin.math.max
import kotlin.math.min

/** The inner screen of the tape player: a big portable radio in its color, with the rack of your mixtapes under it. */
@Composable
internal fun BoomboxView(state: AuraUiState, controller: AuraController) {
    val tape = rememberTape(state, controller)
    var rack by remember { mutableStateOf(false) }
    val seen = LocalSeen.current
    LaunchedEffect(seen) { if (!seen) rack = false }
    BackHandler(rack) { rack = false }
    Box(Modifier.fillMaxSize()) {
        Boombox(state, controller, tape) { controller.haptics.heavyDeckKey(state.glowSettings.hapticControls); rack = true }
        TapeRack(state, controller, rack) { rack = false }
    }
}

/** Two speakers that jump with the beat, the tape between them, and all the words on its display. */
@Composable
private fun Boombox(state: AuraUiState, controller: AuraController, tape: TapeTransport, onTapes: () -> Unit) {
    val design = CassetteDesign.byId(state.glowSettings.cassetteDesignId)
    val colors = remember(state.albumPalette) { printed(state.albumPalette) }
    val (notice, changeLook) = rememberTapeLook(design, controller)
    val mixtape = mixtapeIn(state, controller)
    val position = rememberPosition(controller, state.currentTime)
    val counter = { TapeGeometry.counter(position.doubleValue.partOf(state.duration)) }
    val ink = if (design == CassetteDesign.HIFI) design.ink else design.ink.copy(alpha = 0.88f)
    val metal = if (design == CassetteDesign.HIFI) Color(0xFF8A8D93) else Color(0xFFD4D7DB)
    val light = design.light(colors)

    val door: @Composable (Dp) -> Unit = { TapeDoor(design, state, tape, mixtape, it, InnerScreen.TAPE.name) }
    val keys: @Composable (Modifier) -> Unit = { TapeKeys(design, state, controller, tape, colors, it, changeLook, onTapes) }
    val knob = @Composable { VolumeKnob(state.volume, metal, ink, light, Modifier.width(76.dp), controller::updateVolume) { controller.haptics.faderDetent(state.glowSettings.hapticControls) } }
    val heart = @Composable { LikeButton(state, controller, ink, metal) }
    val tapes = @Composable { TapesButton(ink, metal, onTapes) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val w = maxWidth
        val h = maxHeight
        val top = (cutout * 0.55f).coerceAtLeast(12.dp)
        val side = 26.dp
        val bottom = 40.dp
        PlayerBody(design, colors, h, speaks = false)
        Column(Modifier.fillMaxSize().padding(start = side, end = side, top = top, bottom = bottom), horizontalAlignment = Alignment.CenterHorizontally) {
            Handle(metal, Modifier.fillMaxWidth(0.72f).height(34.dp))
            Spacer(Modifier.height(12.dp))
            if (w > h * 1.05f) {
                BoomDisplay(design, state, controller, notice, tape.isSideB, Modifier.fillMaxWidth().weight(0.44f))
                val inner = w - side * 2
                val speaker = min((h - top - bottom) * 0.44f, inner * 0.32f)
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Speaker(design, colors, tape.motion, Modifier.size(speaker))
                    Column(Modifier.width(inner - speaker * 2 - 36.dp).height(speaker), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                        door(min(inner - speaker * 2 - 36.dp, (speaker - 86.dp) / 0.665f))
                        keys(Modifier.fillMaxWidth().height(76.dp))
                    }
                    Speaker(design, colors, tape.motion, Modifier.size(speaker))
                }
                Row(Modifier.fillMaxWidth().height(72.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TapeLevels(design, tape.motion, colors, counter, 12.dp, Modifier.width(inner * 0.50f).height(58.dp))
                    knob(); heart(); tapes()
                }
            } else {
                BoomDisplay(design, state, controller, notice, tape.isSideB, Modifier.fillMaxWidth().weight(1f))
                val doorW = min((w - side * 2) * 0.60f, h * 0.43f)
                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.width(104.dp).height(doorW * 0.66f), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) { tapes(); heart() }
                    door(doorW)
                    Column(Modifier.width(104.dp).height(doorW * 0.66f), Arrangement.Center, Alignment.CenterHorizontally) { knob() }
                }
                keys(Modifier.fillMaxWidth().height(92.dp))
                val speaker = min((w - side * 2) * 0.355f, h * 0.26f)
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Speaker(design, colors, tape.motion, Modifier.size(speaker))
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                        TapeCounter(design, counter, Modifier.size(94.dp, 60.dp), light)
                        TapeMeters(design, tape.motion, colors, 8.dp, Modifier.fillMaxWidth().height(54.dp))
                    }
                    Speaker(design, colors, tape.motion, Modifier.size(speaker))
                }
            }
        }
    }
}

/** The carrying handle, folded down into its groove. */
@Composable
private fun Handle(metal: Color, modifier: Modifier) = Box(modifier.drawBehind {
    val h = size.height
    val w = size.width
    drawRoundRect(Color.White.copy(alpha = 0.35f), Offset(0f, h * 0.05f), size, CornerRadius(h / 2))
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF08080A), Color(0xFF26282C))), cornerRadius = CornerRadius(h / 2))
    val bar = h * 0.46f
    val at = Offset(h * 0.32f, (h - bar) / 2)
    drawRoundRect(Color.Black.copy(alpha = 0.60f), at + Offset(0f, h * 0.10f), Size(w - h * 0.64f, bar), CornerRadius(bar / 2))
    drawRoundRect(Brush.verticalGradient(listOf(metal.lighter(0.55f), metal, metal.darker(0.48f), metal.darker(0.20f)), at.y, at.y + bar), at, Size(w - h * 0.64f, bar), CornerRadius(bar / 2))
    // The soft grip in the middle
    val grip = Size(w * 0.44f, bar * 1.16f)
    val g = Offset((w - grip.width) / 2, (h - grip.height) / 2)
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF4B4E54), Color(0xFF1C1D20), Color(0xFF111214)), g.y, g.y + grip.height), g, grip, CornerRadius(bar * 0.35f))
    var x = g.x + bar * 0.6f
    while (x < g.x + grip.width - bar * 0.5f) { drawLine(Color.Black.copy(alpha = 0.55f), Offset(x, g.y + bar * 0.12f), Offset(x, g.y + grip.height - bar * 0.12f), bar * 0.10f); x += bar * 0.34f }
})

/** What plays on the left, the words as they are sung on the right, and where the song is along the bottom. */
@Composable
private fun BoomDisplay(design: CassetteDesign, state: AuraUiState, controller: AuraController, notice: String?, sideB: Boolean, modifier: Modifier) {
    val ink = design.glassInk
    BoxWithConstraints(modifier.drawBehind {
        val corner = 16.dp.toPx()
        inset(Brush.verticalGradient(listOf(design.glass.darker(0.04f), design.glass.lighter(0.07f))), corner, design.edge)
        innerShade(corner, if (design.front == TapeFront.LAMPS || design.front == TapeFront.HOLES) 0.18f else 0.55f)
    }.padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 6.dp)) {
        if (!state.hasActiveTrack) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NoMusic(state, notice, ink, 96.dp) { controller.connectSpotify() } }; return@BoxWithConstraints }
        val words = state.glowSettings.showLyrics
        val roomy = maxHeight > 150.dp
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().weight(1f), Arrangement.spacedBy(22.dp)) {
                Column(Modifier.weight(if (words) 0.38f else 1f).fillMaxHeight(), Arrangement.Center) {
                    Text(notice ?: state.currentTrack?.title.orEmpty(), color = ink, fontSize = 23.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, maxLines = if (roomy) 2 else 1, overflow = TextOverflow.Ellipsis)
                    Text(state.currentTrack?.artist.orEmpty(), Modifier.padding(top = 2.dp), color = ink.copy(alpha = 0.76f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${formatPlaybackTime(state.currentTime)}   -${formatPlaybackTime(max(0.0, state.duration - state.currentTime))}   Side ${if (sideB) "B" else "A"}", Modifier.padding(top = 8.dp),
                        color = ink.copy(alpha = 0.76f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                if (words) key(design) { SyncedLyricsView(state, controller, compactMode = true, Modifier.weight(0.62f).fillMaxHeight(), ink) }
            }
            SongDial(state, controller, ink, if (design.front == TapeFront.GLOW) Color(0xFFFF4A2E) else design.accent, Modifier.fillMaxWidth().height(48.dp))
        }
    }
}
