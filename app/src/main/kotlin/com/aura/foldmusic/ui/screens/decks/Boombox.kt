package com.aura.foldmusic.ui.screens.decks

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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import com.aura.foldmusic.ui.screens.SyncedLyricsView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A big portable radio in the color of your tape player: two speakers that move with the bass, all the words on its display. */
@Composable
internal fun Boombox(state: AuraUiState, controller: AuraController, tape: TapeTransport, onTapes: () -> Unit) {
    val design = CassetteDesign.byId(state.glowSettings.cassetteDesignId)
    val colors = remember(state.albumPalette) { printed(state.albumPalette) }
    val (notice, changeLook) = rememberTapeLook(design, controller)
    val mixtape = mixtapeIn(state, controller)
    val counter = TapeGeometry.counter((state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f))
    val ink = if (design == CassetteDesign.HIFI) design.ink else design.ink.copy(alpha = 0.88f)
    val metal = if (design == CassetteDesign.HIFI) Color(0xFF8A8D93) else Color(0xFFD4D7DB)
    val light = design.light(colors)

    val door: @Composable (Dp) -> Unit = { TapeDoor(design, state, tape, mixtape, it, InnerScreen.TAPE.name) }
    val keys: @Composable (Modifier) -> Unit = { TapeKeys(design, state, controller, tape, colors, it, changeLook, onTapes) }
    val knob = @Composable { VolumeKnob(state.volume, metal, ink, light, Modifier.width(76.dp), controller::updateVolume) { controller.haptics.faderDetent(state.glowSettings.hapticControls) } }
    val heart = @Composable { LikeButton(state, controller, ink, metal) }
    val tapes = @Composable { TapesButton(ink, metal, onTapes) }
    val switch = @Composable { MachineSwitch(state, controller, light, ink) }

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
                val speaker = min((h - top - bottom) * 0.42f, inner * 0.31f)
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Speaker(design, colors, tape.motion, Modifier.size(speaker))
                    Column(Modifier.width(inner - speaker * 2 - 36.dp).height(speaker), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                        door(min(inner - speaker * 2 - 36.dp, (speaker - 86.dp) / 0.665f))
                        keys(Modifier.fillMaxWidth().height(76.dp))
                    }
                    Speaker(design, colors, tape.motion, Modifier.size(speaker))
                }
                Row(Modifier.fillMaxWidth().height(72.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    TapeLevels(design, tape.motion, colors, counter, 12.dp, Modifier.width(inner * 0.42f).height(58.dp))
                    knob(); heart(); tapes(); switch()
                }
            } else {
                BoomDisplay(design, state, controller, notice, tape.isSideB, Modifier.fillMaxWidth().weight(1f))
                val doorW = min((w - side * 2) * 0.60f, h * 0.43f)
                Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Column(Modifier.width(104.dp).height(doorW * 0.66f), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) { tapes(); heart() }
                    door(doorW)
                    Column(Modifier.width(104.dp).height(doorW * 0.66f), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) { knob(); switch() }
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

/** A speaker in a metal ring. Only the cone moves, pushed out by the bass; it is one picture that is made larger. */
@Composable
private fun Speaker(design: CassetteDesign, colors: List<Color>, motion: TapeMotion, modifier: Modifier) {
    val ring = when (design) {
        CassetteDesign.SPORT, CassetteDesign.HIFI -> Color(0xFF3A3D42)
        CassetteDesign.WHITE -> Color(0xFFDAD7CF)
        else -> Color(0xFFC9CDD2)
    }
    val paper = when (design) {
        CassetteDesign.HIFI -> Color(0xFFB07A3A)
        CassetteDesign.WHITE -> Color(0xFFBDBAB1)
        CassetteDesign.CLEAR -> Color(0xFF8E9AA5)
        else -> Color(0xFF34373C)
    }
    val cap = when (design) {
        CassetteDesign.CLEAR -> colors[0]
        CassetteDesign.CHROME, CassetteDesign.RED -> Color(0xFFC3C7CC)
        CassetteDesign.HIFI -> Color(0xFF1C1D20)
        else -> design.accent
    }
    Box(modifier.drawWithCache {
        val r = size.minDimension / 2
        val metal = Brush.sweepGradient(listOf(ring.darker(0.25f), ring.lighter(0.55f), ring, ring.darker(0.35f), ring.lighter(0.35f), ring.darker(0.25f)))
        val rubber = Brush.radialGradient(0.70f to Color(0xFF0B0B0D), 0.79f to Color(0xFF3B3D42), 0.84f to Color(0xFF1A1B1E), 0.90f to Color(0xFF08080A), radius = r)
        onDrawBehind {
            softShadow(Offset(center.x - r * 0.98f, center.y - r * 0.98f), Size(r * 1.96f, r * 1.96f), r * 0.98f, r * 0.08f, 0.50f)
            drawCircle(metal, r * 0.985f)
            drawCircle(Color.White.copy(alpha = 0.45f), r * 0.98f, style = Stroke(r * 0.008f))
            drawCircle(Color(0xFF060607), r * 0.905f)
            for (i in 0..5) {
                val a = (i * 60 + 30) * PI / 180
                screw(center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * 0.945f), r * 0.024f, i * 47f)
            }
            drawCircle(rubber, r * 0.895f)
        }
    }) {
        Box(Modifier.fillMaxSize().graphicsLayer { val s = 1f + 0.050f * motion.bass.floatValue; scaleX = s; scaleY = s }.drawWithCache {
            val center = size.center
            val r = size.minDimension / 2 * 0.705f
            // A paper cone: dark in its depth, light where it comes forward at the lower right
            val cone = Brush.radialGradient(0f to paper.darker(0.72f), 0.36f to paper.darker(0.58f), 0.78f to paper, 1f to paper.lighter(0.16f), center = center, radius = r)
            val sheen = Brush.sweepGradient(0f to Color.White.copy(alpha = 0.16f), 0.16f to Color.Transparent, 0.40f to Color.White.copy(alpha = 0.05f), 0.55f to Color.White.copy(alpha = 0.20f), 0.72f to Color.Transparent, 1f to Color.White.copy(alpha = 0.16f))
            val dome = Brush.radialGradient(listOf(cap.lighter(0.62f), cap, cap.darker(0.52f)), center - Offset(r * 0.10f, r * 0.13f), r * 0.44f)
            onDrawBehind {
                drawCircle(cone, r)
                for (i in 0..6) drawCircle(Color.Black.copy(alpha = 0.16f), r * (0.44f + i * 0.082f), style = Stroke(r * 0.007f))
                drawCircle(sheen, r)
                drawCircle(Color.Black.copy(alpha = 0.55f), r, style = Stroke(r * 0.016f))
                roundShadow(center + Offset(0f, r * 0.05f), r * 0.33f, r * 0.13f)
                drawCircle(dome, r * 0.33f)
                drawCircle(Color.White.copy(alpha = 0.26f), r * 0.325f, style = Stroke(r * 0.009f))
            }
        })
    }
}
