package com.aura.foldmusic.ui.screens.settings

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.AlbumColorMood
import com.aura.foldmusic.models.ColorMix
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowColorPreset
import com.aura.foldmusic.models.PaletteExtractor
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.applyGlowPreset
import com.aura.foldmusic.services.shuffleRandomGlowColors
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The four colors each feel gives for this cover, worked out off the main thread. */
@Composable
private fun rememberMoods(art: Bitmap?, fallback: List<RGBColor>): Map<AlbumColorMood, List<RGBColor>> =
    produceState(emptyMap(), art) {
        value = if (art == null) emptyMap() else withContext(Dispatchers.Default) {
            AlbumColorMood.entries.associateWith { PaletteExtractor.extract(art, it, fallback) }
        }
    }.value

@Composable
internal fun ColorsPage(state: AuraUiState, controller: AuraController, onEditMix: (ColorMix?) -> Unit) {
    val gs = state.glowSettings
    val kit = LocalKit.current
    var tab by remember(gs.colorMode) { mutableStateOf(gs.colorMode) }
    // Search can point at a tab without changing your colors
    remember(kit.found) {
        when (kit.found) {
            "mood" -> tab = GlowColorMode.ALBUM_ART
            "everySong", "drift", "shake" -> tab = GlowColorMode.RANDOM
            "mixes", "presets" -> tab = GlowColorMode.CUSTOM
        }
    }

    Box(Modifier.padding(horizontal = Edge).padding(top = 8.dp, bottom = 20.dp).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(24.dp))) {
        ColorField(state.activeGlowColors, state.isPlaying, Modifier.fillMaxSize())
        Box(Modifier.align(Alignment.BottomStart).padding(16.dp)) { ArtThumb(state.currentArtwork, 64.dp) }
    }

    Column(Modifier.findable("source")) {
        Segments(listOf(GlowColorMode.ALBUM_ART to "Album cover", GlowColorMode.RANDOM to "Surprise", GlowColorMode.CUSTOM to "Your own"), tab) { m ->
            tab = m
            controller.updateGlowSettings { it.copy(colorMode = m) }
        }
    }

    when (tab) {
        GlowColorMode.ALBUM_ART -> {
            val moods = rememberMoods(state.currentArtwork, state.albumPalette)
            Group("Feel", if (state.currentArtwork != null) "How this cover's colors come out." else "Play a song to see its colors here.") {
                Column(Modifier.findable("mood").padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlbumColorMood.entries.forEach { mood ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth()
                                .pickable(gs.albumColorMood == mood && gs.colorMode == GlowColorMode.ALBUM_ART) {
                                    kit.mark()
                                    controller.updateGlowSettings { it.copy(albumColorMood = mood, colorMode = GlowColorMode.ALBUM_ART) }
                                }
                                .height(72.dp).padding(start = 18.dp, end = 12.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Label(mood.title)
                                Note(mood.detail, maxLines = 1)
                            }
                            Strip(moods[mood].orEmpty(), Modifier.width(152.dp).height(48.dp))
                        }
                    }
                }
            }
        }
        GlowColorMode.RANDOM -> {
            Group {
                ButtonsRow { PillButton("New colors", Modifier.weight(1f), AuraIcons.Surprise) { controller.shuffleRandomGlowColors() } }
            }
            Group {
                SwitchRow("everySong", "New colors with every song", on = gs.autoShuffleRandomOnTrackChange) { v -> controller.updateGlowSettings { it.copy(autoShuffleRandomOnTrackChange = v) } }
                Line()
                SwitchRow("drift", "Slowly drift between colors", on = gs.autoCycleRandomColors) { v -> controller.updateGlowSettings { it.copy(autoCycleRandomColors = v) } }
                Line()
                SwitchRow("shake", "Shake for new colors", "Whichever colors you use, a quick shake gives you surprise ones", gs.shakeToShuffleColors) { v -> controller.updateGlowSettings { it.copy(shakeToShuffleColors = v) } }
            }
        }
        GlowColorMode.CUSTOM -> {
            val using = gs.colorMode == GlowColorMode.CUSTOM
            Group("Your mixes", if (gs.savedMixes.isEmpty()) "Pick four colors of your own and give them a name." else null) {
                Column(Modifier.findable("mixes"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    gs.savedMixes.forEach { mix ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = Edge).fillMaxWidth()
                                .pickable(using && gs.customColors == mix.colors) {
                                    kit.mark()
                                    controller.updateGlowSettings { it.copy(colorMode = GlowColorMode.CUSTOM, customColors = mix.colors) }
                                }
                                .height(72.dp).padding(start = 12.dp, end = 6.dp)
                        ) {
                            Strip(mix.colors, Modifier.width(112.dp).height(48.dp))
                            Label(mix.name, Modifier.weight(1f).padding(horizontal = 14.dp), maxLines = 1)
                            RoundButton(AuraIcons.Pencil, "Edit ${mix.name}", filled = false) { onEditMix(mix) }
                        }
                    }
                    ButtonsRow { PillButton("Make a mix", Modifier.weight(1f), AuraIcons.Plus, strong = gs.savedMixes.isEmpty()) { onEditMix(null) } }
                }
            }
            Group("Ready-made") {
                Column(Modifier.findable("presets").padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    GlowColorPreset.allPresets.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { preset ->
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(Modifier.fillMaxWidth().pickable(using && gs.customColors == preset.colors) { kit.mark(); controller.applyGlowPreset(preset) }.padding(6.dp)) {
                                        Strip(preset.colors, Modifier.fillMaxWidth().height(48.dp))
                                    }
                                    Text(preset.name, color = Paper.Soft, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

/** Colors side by side in one rounded bar. */
@Composable
internal fun Strip(colors: List<RGBColor>, modifier: Modifier, radius: Dp = 11.dp) {
    Row(modifier.clip(RoundedCornerShape(radius)).background(Paper.Base)) {
        colors.forEach { Box(Modifier.weight(1f).fillMaxHeight().background(it.composeColor)) }
    }
}
