package com.aura.foldmusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DevicesFold
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.BeatReactivityMode
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowColorPreset
import com.aura.foldmusic.models.GlowEdgeMask
import com.aura.foldmusic.models.GlowMotionStyle
import com.aura.foldmusic.models.MotionWallpaperPreset
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageClockStyle
import com.aura.foldmusic.models.WallpaperCatalog
import com.aura.foldmusic.models.WallpaperCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraAsyncImage
import com.aura.foldmusic.ui.components.AuraColorWheelView
import com.aura.foldmusic.ui.components.AuraLogoBadge
import com.aura.foldmusic.ui.components.GlassCircleButton

/**
 * Unified, calm, drill-down Settings Hub designed specifically for Galaxy Z Fold 8!
 * Opened from the single top-left Settings gear button — zero overcrowded desktop dialogs.
 */
@Composable
fun AuraSettingsHubView(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onImportLrcFile: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationListenerPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = state.activeGlowColors.firstOrNull()?.composeColor ?: Color(0xFF38BDF8)
    val category = state.selectedSettingsCategory

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF111115).copy(alpha = 0.97f))
    ) {
        // Clean Navigation Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            if (category != null) {
                GlassCircleButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    size = 34.dp,
                    iconSize = 18.dp,
                    onClick = {
                        controller.triggerControlHaptic()
                        controller.selectSettingsCategory(null)
                    }
                )
            } else {
                AuraLogoBadge(size = 30.dp)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category?.title ?: "Aura Settings",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = category?.subtitle ?: "Galaxy Z Fold 8",
                    color = Color.White.copy(alpha = 0.54f),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            GlassCircleButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close Settings",
                size = 34.dp,
                iconSize = 16.dp,
                onClick = {
                    controller.triggerControlHaptic()
                    onClose()
                }
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.09f))

        AnimatedContent(
            targetState = category,
            transitionSpec = {
                val forward = targetState != null
                (slideInHorizontally { if (forward) it / 3 else -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { if (forward) -it / 3 else it / 3 } + fadeOut())
            },
            label = "settings_drilldown",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) { currentCat ->
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                when (currentCat) {
                    null -> SettingsHomeMenu(
                        state = state,
                        controller = controller,
                        accent = accent,
                        onOpenCategory = {
                            controller.triggerControlHaptic()
                            controller.selectSettingsCategory(it)
                        }
                    )
                    SettingsCategory.EDGE_LIGHTING -> EdgeLightingPage(
                        state = state,
                        controller = controller,
                        accent = accent,
                        onRequestAudioPermission = onRequestAudioPermission
                    )
                    SettingsCategory.WALLPAPERS -> WallpapersPage(
                        state = state,
                        controller = controller,
                        accent = accent,
                        onPickCustomWallpaper = onPickCustomWallpaper
                    )
                    SettingsCategory.COVER_DECKS -> CoverDecksPage(
                        state = state,
                        controller = controller,
                        accent = accent
                    )
                    SettingsCategory.LYRICS_VAULT -> LyricsAndVaultPage(
                        state = state,
                        controller = controller,
                        onImportLocalAudio = onImportLocalAudio,
                        onImportLrcFile = onImportLrcFile
                    )
                    SettingsCategory.FOLD_POWER -> FoldSyncPowerPage(
                        state = state,
                        controller = controller,
                        accent = accent,
                        onRequestOverlayPermission = onRequestOverlayPermission,
                        onRequestNotificationListenerPermission = onRequestNotificationListenerPermission,
                        onRequestAudioPermission = onRequestAudioPermission
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SettingsHomeMenu(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    onOpenCategory: (SettingsCategory) -> Unit
) {
    val gs = state.glowSettings

    // Quick Master Toggle Card for Unfolded Edge Lighting
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Brush.sweepGradient(state.activeGlowColors.map { it.composeColor }))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Unfolded Edge Lighting", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${gs.motionStyle.title} · Off on Cover Screen",
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 11.5.sp
            )
        }
        HubSwitch(checked = gs.isEnabled) { v -> controller.updateGlowSettings { it.copy(isEnabled = v) } }
    }

    // One-tap Setup Prompt if Music Sync or Draw Over Apps isn't enabled yet
    if (!state.isNotificationAccessEnabled || !state.canDrawOverlays) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.16f))
                .border(0.9.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .clickable { onOpenCategory(SettingsCategory.FOLD_POWER) }
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Finish Z Fold Setup", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Enable Music Sync & Draw Over Apps for Spotify + full-screen lights",
                    color = Color.White.copy(alpha = 0.76f),
                    fontSize = 11.sp
                )
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = Color.White)
        }
    }

    // 5 Clean Drill-Down Category Cards
    val rows = listOf(
        Triple(SettingsCategory.EDGE_LIGHTING, Icons.Rounded.AutoAwesome, Color(0xFF38BDF8)),
        Triple(SettingsCategory.WALLPAPERS, Icons.Rounded.PhotoLibrary, Color(0xFFA855F7)),
        Triple(SettingsCategory.COVER_DECKS, Icons.Rounded.Album, Color(0xFFF59E0B)),
        Triple(SettingsCategory.LYRICS_VAULT, Icons.Rounded.Subtitles, Color(0xFF22C55E)),
        Triple(SettingsCategory.FOLD_POWER, Icons.Rounded.DevicesFold, Color(0xFFEC4899))
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
    ) {
        rows.forEachIndexed { idx, (cat, icon, tint) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenCategory(cat) }
                    .padding(horizontal = 16.dp, vertical = 15.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tint.copy(alpha = 0.18f))
                ) {
                    Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(cat.title, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(cat.subtitle, color = Color.White.copy(alpha = 0.54f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.42f), modifier = Modifier.size(20.dp))
            }
            if (idx < rows.lastIndex) {
                HorizontalDivider(
                    color = Color.White.copy(alpha = 0.07f),
                    modifier = Modifier.padding(start = 64.dp)
                )
            }
        }
    }
}

// =========================================================================
// PAGE 1: EDGE LIGHTING
// =========================================================================

@Composable
private fun EdgeLightingPage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    onRequestAudioPermission: () -> Unit
) {
    val gs = state.glowSettings

    HubToggleRow("Enable Unfolded Edge Lights", "Automatically off when closed on cover screen", gs.isEnabled) { v ->
        controller.updateGlowSettings { it.copy(isEnabled = v) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(state.activeGlowColors.map { it.composeColor }))
    )

    // Color Mode
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        GlowColorMode.entries.forEach { mode ->
            val sel = gs.colorMode == mode
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.09f))
                    .clickable { controller.updateGlowSettings { it.copy(colorMode = mode) } }
                    .padding(vertical = 9.dp)
            ) {
                Text(mode.title, color = if (sel) Color.Black else Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }

    when (gs.colorMode) {
        GlowColorMode.ALBUM_ART -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                state.albumPalette.forEach { rgb ->
                    Box(modifier = Modifier.weight(1f).height(26.dp).clip(RoundedCornerShape(8.dp)).background(rgb.composeColor))
                }
            }
            HubSlider("Album Vibrancy (0% = True Cover)", gs.albumColorVibrancy.toFloat(), 0f..1f, accent) { v ->
                controller.updateGlowSettings { it.copy(albumColorVibrancy = v.toDouble()) }
            }
        }
        GlowColorMode.RANDOM -> {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { controller.shuffleRandomGlowColors() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("Shuffle Colors Now", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text("Auto-morph", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, modifier = Modifier.padding(end = 8.dp))
                HubSwitch(gs.autoCycleRandomColors) { v -> controller.updateGlowSettings { it.copy(autoCycleRandomColors = v) } }
            }
        }
        GlowColorMode.CUSTOM -> {
            AuraColorWheelView(
                colors = gs.customColors,
                onColorsChanged = { next ->
                    controller.updateGlowSettings { it.copy(colorMode = GlowColorMode.CUSTOM, customColors = next) }
                },
                modifier = Modifier.fillMaxWidth()
            )
            HubSection("12 CURATED PALETTES")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GlowColorPreset.allPresets.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { preset ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable { controller.applyGlowPreset(preset) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy((-3).dp)) {
                                    preset.colors.take(4).forEach { c ->
                                        Box(modifier = Modifier.size(11.dp).clip(CircleShape).background(c.composeColor))
                                    }
                                }
                                Text(preset.name, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    HubSection("10 GPU LIGHTING STYLES")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        GlowMotionStyle.entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                pair.forEach { style ->
                    val sel = gs.motionStyle == style
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (sel) Color.White else Color.White.copy(alpha = 0.09f))
                            .clickable { controller.updateGlowSettings { it.copy(motionStyle = style) } }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(style.title, color = if (sel) Color.Black else Color.White.copy(alpha = 0.86f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }

    HubSection("ACTIVE EDGES & TUNING")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        GlowEdgeMask.entries.forEach { mask ->
            val sel = gs.edgeMask == mask
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.09f))
                    .clickable { controller.updateGlowSettings { it.copy(edgeMask = mask) } }
                    .padding(vertical = 8.dp, horizontal = 4.dp)
            ) {
                Text(mask.title, color = if (sel) Color.Black else Color.White.copy(alpha = 0.84f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }

    HubSlider("Brightness", gs.intensity.toFloat(), 0.15f..1.25f, accent) { v -> controller.updateGlowSettings { it.copy(intensity = v.toDouble()) } }
    HubSlider("Edge Spread / Thickness", gs.thickness.toFloat(), 0.10f..1.0f, accent) { v -> controller.updateGlowSettings { it.copy(thickness = v.toDouble()) } }
    HubSlider("Softness (Crisp ↔ Mist)", gs.softness.toFloat(), 0f..1f, accent) { v -> controller.updateGlowSettings { it.copy(softness = v.toDouble()) } }
    HubSlider("Motion Speed", gs.speed.toFloat(), 0.05f..1.6f, accent) { v -> controller.updateGlowSettings { it.copy(speed = v.toDouble()) } }
    HubSlider("Unfolded Corner Curve (${gs.unfoldedCornerRadius.toInt()}dp)", (gs.unfoldedCornerRadius / 48.0).toFloat(), 0f..1f, accent) { v ->
        controller.updateGlowSettings { it.copy(unfoldedCornerRadius = v * 48.0) }
    }

    HubSection("BEAT REACTIVITY")
    HubToggleRow("React to Live Beat", "Pulse edge lights to drums, bass & tempo", gs.audioReactive) { v ->
        controller.updateGlowSettings { it.copy(audioReactive = v) }
    }

    if (gs.audioReactive) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(if (state.isLiveBeatTapActive) Color(0xFF22C55E) else Color(0xFFF97316)))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.isLiveBeatTapActive) "Live Audio · ~${state.estimatedBPM.toInt()} BPM" else "Audio Standby",
                    color = Color.White.copy(alpha = 0.8f), fontSize = 11.5.sp, modifier = Modifier.weight(1f)
                )
                if (!state.hasAudioPermission) {
                    Box(modifier = Modifier.clip(CircleShape).background(accent).clickable(onClick = onRequestAudioPermission).padding(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("Allow Audio", color = Color.Black, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            HubMeter("Kick Drum", state.beatPulse, Color(0xFFEC4899))
            HubMeter("Sub-Bass", state.bassEnergy, Color(0xFF22D3EE))
            HubMeter("Snare / Highs", state.snareHit, Color(0xFFFACC15))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            BeatReactivityMode.entries.forEach { mode ->
                val sel = gs.beatReactivityMode == mode
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (sel) Color.White else Color.White.copy(alpha = 0.09f))
                        .clickable { controller.updateGlowSettings { it.copy(beatReactivityMode = mode) } }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    Text(mode.title, color = if (sel) Color.Black else Color.White.copy(alpha = 0.84f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        HubSlider("Kick Sensitivity", gs.kickSensitivity.toFloat(), 0f..1f, accent) { v -> controller.updateGlowSettings { it.copy(kickSensitivity = v.toDouble()) } }
    }

    HubToggleRow("Glow Over Music Apps (Unfolded)", "Opt-in edge lights outside Aura (movies & video players are automatically blocked)", gs.showAcrossAllApps) { v ->
        controller.updateGlowSettings { it.copy(showAcrossAllApps = v) }
    }
    HubToggleRow("Only Glow While Music Plays", "Drops GPU to 0% when paused", gs.onlyGlowWhilePlaying) { v ->
        controller.updateGlowSettings { it.copy(onlyGlowWhilePlaying = v) }
    }
    HubToggleRow("Reverse Orbit Direction", "Spin edge lights counter-clockwise", gs.reverseDirection) { v ->
        controller.updateGlowSettings { it.copy(reverseDirection = v) }
    }
}

// =========================================================================
// PAGE 2: WALLPAPERS & STAGE
// =========================================================================

@Composable
private fun WallpapersPage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    onPickCustomWallpaper: () -> Unit
) {
    val gs = state.glowSettings
    var filter by remember { mutableStateOf(WallpaperCategory.ALL) }

    HubSection("STAGE BACKGROUND MODE")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        StageBackgroundMode.entries.forEach { mode ->
            val sel = gs.backgroundMode == mode
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.09f))
                    .clickable {
                        if (mode == StageBackgroundMode.CUSTOM_IMAGE) onPickCustomWallpaper()
                        else controller.updateGlowSettings { it.copy(backgroundMode = mode) }
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(mode.title, color = if (sel) Color.Black else Color.White.copy(alpha = 0.86f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    HubSection("STAGE CLOCK & LOOK")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        StageClockStyle.entries.forEach { style ->
            val sel = gs.stageClockStyle == style
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.09f))
                    .clickable { controller.updateGlowSettings { it.copy(stageClockStyle = style) } }
                    .padding(vertical = 9.dp)
            ) {
                Text(style.title, color = if (sel) Color.Black else Color.White.copy(alpha = 0.85f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    HubToggleRow("Show Live Lyrics Panel", "When off, Full-Screen Stage centers the album art", gs.showLyrics) { v ->
        controller.updateGlowSettings { it.copy(showLyrics = v) }
    }
    HubToggleRow("Tint Wallpapers with Glow Colors", "Blends album or chosen colors subtly into the wallpaper", gs.wallpaperTintWithGlowColors) { v ->
        controller.updateGlowSettings { it.copy(wallpaperTintWithGlowColors = v) }
    }

    HubSection("8 LIVE GPU MOTION WALLPAPERS")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MotionWallpaperPreset.entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { preset ->
                    val isSel = gs.backgroundMode == StageBackgroundMode.MOTION_WALLPAPER && gs.motionWallpaper == preset
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                controller.updateGlowSettings {
                                    it.copy(motionWallpaper = preset, backgroundMode = StageBackgroundMode.MOTION_WALLPAPER)
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(preset.previewColors.map { it.composeColor }))
                                .border(if (isSel) 2.dp else 0.6.dp, Color.White.copy(alpha = if (isSel) 1f else 0.2f), RoundedCornerShape(10.dp))
                        )
                        Text(preset.title, color = Color.White.copy(alpha = if (isSel) 1f else 0.72f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        HubSection("56 HD WALLPAPERS", modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassCircleButton(Icons.Rounded.ChevronLeft, size = 28.dp, iconSize = 16.dp, onClick = { controller.previousCuratedWallpaper() })
            GlassCircleButton(Icons.Rounded.ChevronRight, size = 28.dp, iconSize = 16.dp, onClick = { controller.nextCuratedWallpaper() })
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        WallpaperCategory.entries.forEach { cat ->
            val sel = filter == cat
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.10f))
                    .clickable { filter = cat }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(cat.title, color = if (sel) Color.Black else Color.White.copy(alpha = 0.84f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    val list = if (filter == WallpaperCategory.ALL) WallpaperCatalog.all else WallpaperCatalog.all.filter { it.category == filter }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { wp ->
                    val isSel = gs.backgroundMode == StageBackgroundMode.CURATED_WALLPAPER && gs.selectedCuratedWallpaperId == wp.id
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f).clickable { controller.selectCuratedWallpaper(wp) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(if (isSel) 2.dp else 0.7.dp, if (isSel) Color.White else Color.White.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                        ) {
                            AuraAsyncImage(model = wp.thumbnailUrl, contentDescription = wp.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(wp.title, color = Color.White.copy(alpha = if (isSel) 1f else 0.78f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (isSel) Icon(Icons.Rounded.CheckCircle, null, tint = accent, modifier = Modifier.size(12.dp))
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// =========================================================================
// PAGE 3: COVER SCREEN HARDWARE DECKS & HAPTICS
// =========================================================================

@Composable
private fun CoverDecksPage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color
) {
    val gs = state.glowSettings

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(14.dp)
    ) {
        Text(
            text = "When your Galaxy Z Fold 8 is closed, Aura disables edge lighting and becomes a tactile hardware music deck. Swipe along the bottom edge to switch between Vinyl, iPod & Cassette — hold the iPod center button (or Vinyl nameplate / Cassette header) anytime to open Settings, and tap the Cassette's colored stripe to change tape colors.",
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 12.sp
        )
    }

    HubSection("ACTIVE COVER SCREEN DECK")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val descriptions = mapOf(
            CoverDeckStyle.VINYL to "Spinning vinyl platter you can touch-scrub with groove ticks & articulated tonearm",
            CoverDeckStyle.IPOD to "Brushed-metal Classic iPod with real circular Click Wheel & authentic mechanical ticks",
            CoverDeckStyle.CASSETTE to "Translucent tape deck with twin live-transfer spools & heavy mechanical push-keys"
        )
        CoverDeckStyle.entries.forEach { style ->
            val sel = gs.coverDeckStyle == style
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (sel) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f))
                    .border(if (sel) 1.4.dp else 0.7.dp, if (sel) accent else Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .clickable {
                        controller.haptics.deckSwitchThump(gs.hapticControls)
                        controller.updateGlowSettings { it.copy(coverDeckStyle = style) }
                    }
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(style.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(descriptions[style].orEmpty(), color = Color.White.copy(alpha = 0.60f), fontSize = 11.5.sp)
                }
                if (sel) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = accent, modifier = Modifier.size(20.dp))
                }
            }
        }
    }

    HubSection("TACTILE HAPTICS (Z FOLD LINEAR MOTOR)")
    HubToggleRow("Hardware Deck Haptics", "Click wheel ticks, vinyl groove scratch & heavy cassette keys", gs.hapticControls) { v ->
        controller.updateGlowSettings { it.copy(hapticControls = v) }
    }
    HubToggleRow("Beat Kick Haptic Pulse", "Subtle linear tap on strong drum kicks while playing", gs.hapticBeatFeedback) { v ->
        controller.updateGlowSettings { it.copy(hapticBeatFeedback = v) }
    }
}

// =========================================================================
// PAGE 4: LYRICS & OFFLINE VAULT
// =========================================================================

@Composable
private fun LyricsAndVaultPage(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    onImportLrcFile: () -> Unit
) {
    val gs = state.glowSettings

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.CloudDone, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(19.dp))
            Text("Offline Cover Art & Lyrics Vault", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            text = "Cached offline on your Z Fold: ${state.vaultStats.cachedLyricsCount} synced lyrics · ${state.vaultStats.cachedArtworkCount} cover arts · ${state.vaultStats.cachedArtistsCount} artists.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .clickable(onClick = onImportLrcFile)
                    .padding(vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.Subtitles, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import .LRC", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable(onClick = onImportLocalAudio)
                    .padding(vertical = 10.dp)
            ) {
                Icon(Icons.Rounded.FolderOpen, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Local Audio", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .clickable { controller.clearOfflineVault() }
                .padding(vertical = 9.dp)
        ) {
            Icon(Icons.Rounded.DeleteOutline, null, tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text("Clear Offline Vault Cache", color = Color.White.copy(alpha = 0.78f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    HubToggleRow(
        "Floating Native Synced Lyrics Bar",
        "Shows live karaoke lyrics over Spotify, Apple Music, or Home Screen",
        gs.showFloatingLyricsBar
    ) { v -> controller.updateGlowSettings { it.copy(showFloatingLyricsBar = v) } }
}

// =========================================================================
// PAGE 5: FOLD, SYNC & POWER
// =========================================================================

@Composable
private fun FoldSyncPowerPage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationListenerPermission: () -> Unit,
    onRequestAudioPermission: () -> Unit
) {
    val gs = state.glowSettings
    val bat = state.batteryStatus

    HubSection("ANDROID SYSTEM PERMISSIONS")
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(14.dp)
    ) {
        HubPermissionRow("Live Music Sync (Spotify / Apple Music)", state.isNotificationAccessEnabled, accent, onRequestNotificationListenerPermission)
        HubPermissionRow("Draw Over Other Apps (Full-Screen Lights)", state.canDrawOverlays, accent, onRequestOverlayPermission)
        HubPermissionRow("Live Audio FFT & Beat Detection", state.hasAudioPermission, accent, onRequestAudioPermission)
    }

    HubSection("GALAXY Z FOLD 8 BEHAVIOR")
    HubToggleRow("Flex / Tabletop Mode (Half-Folded)", "Splits cleanly at the hinge: Art & Lyrics above, tactile deck below", gs.flexModeEnabled) { v ->
        controller.updateGlowSettings { it.copy(flexModeEnabled = v) }
    }
    HubToggleRow("Keep Screen Awake in Stage", "Great for desk & nightstand Flex Mode display", gs.keepScreenOnInStage) { v ->
        controller.updateGlowSettings { it.copy(keepScreenOnInStage = v) }
    }
    HubToggleRow("AMOLED Burn-In Protection Shift", "Subtle micro-drift on clock during long sessions", gs.oledBurnInShift) { v ->
        controller.updateGlowSettings { it.copy(oledBurnInShift = v) }
    }
    HubToggleRow("Swipe Artwork Left / Right to Skip", "Quick track skipping gesture on unfolded stage art", gs.swipeArtToSkip) { v ->
        controller.updateGlowSettings { it.copy(swipeArtToSkip = v) }
    }
    HubToggleRow("Shake Z Fold to Shuffle Edge Colors", "Quick wrist shake generates a fresh palette", gs.shakeToShuffleColors) { v ->
        controller.updateGlowSettings { it.copy(shakeToShuffleColors = v) }
    }
    HubToggleRow("Auto-Pause Lights When Screen Locks", "Instant 0% GPU power when locked or in pocket", gs.pauseLightsWhenScreenOff) { v ->
        controller.updateGlowSettings { it.copy(pauseLightsWhenScreenOff = v) }
    }

    HubSection("BATTERY & POWER GUARD")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.07f))
            .padding(14.dp)
    ) {
        Icon(
            imageVector = if (bat.isOnBattery) Icons.Rounded.BatteryStd else Icons.Rounded.BatteryChargingFull,
            contentDescription = null,
            tint = Color(0xFF22C55E),
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(if (bat.isOnBattery) "On Battery · ${bat.percentage}%" else "Plugged In · ${bat.percentage}%", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(if (bat.isOnBattery && gs.ecoModeOnBattery) "30fps Eco Mode Active" else "Full 60fps AGSL Performance", color = Color.White.copy(alpha = 0.58f), fontSize = 11.sp)
        }
    }

    HubToggleRow("Eco Mode When Unplugged", "Smooth 30fps edge lights on battery (~50% less power)", gs.ecoModeOnBattery) { v ->
        controller.updateGlowSettings { it.copy(ecoModeOnBattery = v) }
    }
    HubToggleRow("Low-Battery Alert (${gs.lowBatteryThreshold}%)", "Notifies you when unplugged at or below threshold", gs.lowBatteryAlertEnabled) { v ->
        controller.updateGlowSettings { it.copy(lowBatteryAlertEnabled = v) }
    }
    if (gs.lowBatteryAlertEnabled) {
        Slider(
            value = gs.lowBatteryThreshold.toFloat(),
            onValueChange = { v -> controller.updateGlowSettings { it.copy(lowBatteryThreshold = (v / 5f).toInt() * 5) } },
            valueRange = 5f..50f,
            steps = 8,
            colors = SliderDefaults.colors(thumbColor = Color(0xFFF97316), activeTrackColor = Color(0xFFF97316))
        )
        HubToggleRow("Auto-Sleep Lights Below ${gs.lowBatteryThreshold}%", "Automatically switches off edge lighting to save battery", gs.autoSleepOnLowBattery) { v ->
            controller.updateGlowSettings { it.copy(autoSleepOnLowBattery = v) }
        }
    }

    HubSection("QUICK LAUNCH MUSIC APPS")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(
            "Spotify" to "com.spotify.music",
            "Apple Music" to "com.apple.android.music",
            "YT Music" to "com.google.android.apps.youtube.music",
            "Samsung" to "com.sec.android.app.music"
        ).forEach { (label, pkg) ->
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable { controller.launchMusicApp(pkg) }
                    .padding(vertical = 9.dp, horizontal = 4.dp)
            ) {
                Text(label, color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

// =========================================================================
// REUSABLE CLEAN HUB CONTROLS
// =========================================================================

@Composable
private fun HubSection(title: String, modifier: Modifier = Modifier) {
    Text(title, color = Color.White.copy(alpha = 0.48f), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, modifier = modifier)
}

@Composable
private fun HubToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color.White.copy(alpha = 0.54f), fontSize = 11.sp)
        }
        HubSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun HubSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.Black,
            checkedTrackColor = Color.White,
            uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
            uncheckedTrackColor = Color.White.copy(alpha = 0.18f),
            uncheckedBorderColor = Color.Transparent
        )
    )
}

@Composable
private fun HubSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, accent: Color, onValueChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(label, color = Color.White.copy(alpha = 0.84f), fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            Text("${(value * 100).toInt()}%", color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = accent, inactiveTrackColor = Color.White.copy(alpha = 0.16f))
        )
    }
}

@Composable
private fun HubMeter(label: String, level: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = Color.White.copy(alpha = 0.72f), fontSize = 10.5.sp, modifier = Modifier.width(84.dp))
        Box(modifier = Modifier.weight(1f).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.10f))) {
            Box(modifier = Modifier.fillMaxWidth(level.coerceIn(0.03f, 1f)).height(6.dp).clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun HubPermissionRow(title: String, granted: Boolean, accent: Color, onEnable: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (granted) {
            Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFF22C55E), modifier = Modifier.size(18.dp))
        } else {
            Box(modifier = Modifier.clip(CircleShape).background(accent).clickable(onClick = onEnable).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text("Enable", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
