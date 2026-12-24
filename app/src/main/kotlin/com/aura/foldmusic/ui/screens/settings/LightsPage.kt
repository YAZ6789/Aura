package com.aura.foldmusic.ui.screens.settings

import com.aura.foldmusic.services.LiveBeat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.AlbumColorMood
import com.aura.foldmusic.models.BeatReactivityMode
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowEdgeMask
import com.aura.foldmusic.models.GlowMotionStyle
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.Dark
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import kotlin.math.roundToInt

/** Stays above the scrolling part, so you see the lights while you move the sliders. */
@Composable
internal fun LightsHeader(state: AuraUiState) {
    GlowPreview(state, state.activeGlowColors, Modifier.padding(horizontal = Edge).padding(top = 4.dp, bottom = 10.dp).fillMaxWidth().height(168.dp))
}

@Composable
internal fun LightsPage(
    state: AuraUiState,
    controller: AuraController,
    onOpen: (SettingsCategory) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    val gs = state.glowSettings
    val kit = LocalKit.current
    val dark = controller.lights.collectAsState().value.dark

    SwitchRow(
        "lights", "Edge lights",
        if (dark == null || dark == Dark.SWITCHED_OFF) "A glow around the inner screen, in the colors of the music" else dark.words(gs.lowBatteryThreshold),
        gs.isEnabled
    ) { v -> controller.updateGlowSettings { it.copy(isEnabled = v) } }
    Line()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().clickable { kit.tap(); onOpen(SettingsCategory.COLORS) }.heightIn(min = 60.dp).padding(horizontal = Edge)
    ) {
        Label("Colors", Modifier.weight(1f))
        Dots(state.activeGlowColors.map { it.composeColor })
        AuraIcon(AuraIcons.Chevron, null, tint = Paper.Soft, size = 18.dp)
    }
    // How strong the cover's colors come out, right where you see the lights
    if (gs.colorMode == GlowColorMode.ALBUM_ART) Box(Modifier.padding(top = 4.dp, bottom = 12.dp)) {
        Segments(AlbumColorMood.entries.map { it to it.title }, gs.albumColorMood) { m -> controller.updateGlowSettings { it.copy(albumColorMood = m) } }
    }

    Group("Style", gs.motionStyle.note) {
        Box(Modifier.findable("lightStyle")) {
            Chips(GlowMotionStyle.entries.map { it to it.title }, gs.motionStyle) { s -> controller.updateGlowSettings { it.copy(motionStyle = s) } }
        }
    }
    Group("Sides") {
        Box(Modifier.findable("sides")) {
            Segments(
                listOf(GlowEdgeMask.ALL_FOUR to "All", GlowEdgeMask.TOP_BOTTOM to "Top, bottom", GlowEdgeMask.LEFT_RIGHT to "Left, right", GlowEdgeMask.BOTTOM_ONLY to "Bottom"),
                gs.edgeMask
            ) { m -> controller.updateGlowSettings { it.copy(edgeMask = m) } }
        }
    }
    Group {
        SliderRow("brightness", "Brightness", gs.intensity.toFloat(), 0.15f..1.25f, Usual.brightness) { v -> controller.updateGlowSettings { it.copy(intensity = v.toDouble()) } }
        SliderRow("size", "Size", gs.thickness.toFloat(), 0.10f..1f, Usual.size) { v -> controller.updateGlowSettings { it.copy(thickness = v.toDouble()) } }
        SliderRow("speed", "Speed", gs.speed.toFloat(), 0.05f..1.6f, Usual.speed) { v -> controller.updateGlowSettings { it.copy(speed = v.toDouble()) } }
        val feel = gs.feel.toFloat()
        SliderRow("feel", "Feel", feel, suggested = Usual.feel, shown = when (feel) { 0f -> "Snappy"; 0.5f -> "In between"; 1f -> "Smooth"; else -> "${(feel * 100).roundToInt()}% smooth" }) { v ->
            controller.updateGlowSettings { it.copy(feel = v.toDouble()) }
        }
        Ends("Jumps with the music, crisp", "Flows, soft")
    }

    Group("Music") {
        SwitchRow("beat", "Move with the beat", on = gs.audioReactive) { v -> controller.updateGlowSettings { it.copy(audioReactive = v) } }
        if (gs.audioReactive) {
            if (!state.hasAudioPermission) AccessRow("Let Aura hear the music", "Without it, the lights guess the beat", false, onRequestAudioPermission)
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.findable("beatPart")) {
                    Chips(BeatReactivityMode.entries.map { it to it.title }, gs.beatReactivityMode) { m -> controller.updateGlowSettings { it.copy(beatReactivityMode = m) } }
                }
                Note(gs.beatReactivityMode.note, Modifier.padding(horizontal = Edge))
                SliderRow("sensitivity", "Sensitivity", gs.kickSensitivity.toFloat(), suggested = Usual.sensitivity) { v -> controller.updateGlowSettings { it.copy(kickSensitivity = v.toDouble()) } }
                BeatLights(state)
            }
        }
    }

    More(setOf("everyApp", "whilePlaying", "reverse", "corners", "screenOff")) {
        SwitchRow("everyApp", "Show over other apps", "Keeps the glow on when you leave Aura", gs.showAcrossAllApps) { v ->
            controller.updateGlowSettings { it.copy(showAcrossAllApps = v) }
            if (v && !state.canDrawOverlays) onRequestOverlayPermission()
        }
        if (gs.showAcrossAllApps && !state.canDrawOverlays) AccessRow("Allow Aura on top", "Your phone needs you to turn this on", false, onRequestOverlayPermission)
        if (gs.showAcrossAllApps) Box(Modifier.padding(top = 4.dp, bottom = 14.dp)) {
            Segments(listOf(true to "Bottom edge only", false to "Same as in Aura"), gs.outsideBottomOnly) { v -> controller.updateGlowSettings { it.copy(outsideBottomOnly = v) } }
        }
        Line()
        SwitchRow("whilePlaying", "Only while music plays", on = gs.onlyGlowWhilePlaying) { v -> controller.updateGlowSettings { it.copy(onlyGlowWhilePlaying = v) } }
        Line()
        SwitchRow("reverse", "Turn the other way", on = gs.reverseDirection) { v -> controller.updateGlowSettings { it.copy(reverseDirection = v) } }
        Line()
        SwitchRow("screenOff", "Rest when the screen is off", on = gs.pauseLightsWhenScreenOff) { v -> controller.updateGlowSettings { it.copy(pauseLightsWhenScreenOff = v) } }
        Line()
        SliderRow("corners", "Corner roundness", gs.unfoldedCornerRadius.toFloat(), 0f..48f, Usual.corners) { v -> controller.updateGlowSettings { it.copy(unfoldedCornerRadius = v.roundToInt().toDouble()) } }
    }
}

/** Three dots that jump with what Aura hears, one for each thing the lights can follow. */
@Composable
private fun BeatLights(state: AuraUiState) {
    val kit = LocalKit.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp), modifier = Modifier.padding(horizontal = Edge, vertical = 6.dp)) {
        listOf("Beat" to LiveBeat.pulse, "Bass" to LiveBeat.bass, "Voice" to LiveBeat.voice).forEach { (name, level) ->
            val v by animateFloatAsState(level.coerceIn(0f, 1f), spring(0.6f, 1200f), label = name)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(16.dp).scale(0.6f + v * 0.7f).clip(CircleShape).background(androidx.compose.ui.graphics.lerp(Paper.Track, kit.accent, v)))
                Note(name)
            }
        }
        if (state.isPlaying && LiveBeat.isHeard) Note("${LiveBeat.tempo.roundToInt()} beats a minute", maxLines = 1)
    }
}
