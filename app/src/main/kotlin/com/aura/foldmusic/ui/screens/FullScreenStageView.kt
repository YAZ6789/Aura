package com.aura.foldmusic.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageClockStyle
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.models.WallpaperCatalog
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.rendering.AgslMotionBackdrop
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AudioSpectrumView
import com.aura.foldmusic.ui.components.GlassCircleButton
import com.aura.foldmusic.ui.components.LiquidScrubber
import com.aura.foldmusic.ui.components.MotionArtworkView
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

/**
 * Unfolded Samsung Galaxy Z Fold 8 Full-Screen Immersive Stage!
 * Ultra-clean UI:
 * - ONE single Settings gear button at top-left (replaces the Mac × button and opens the organized Settings Hub)
 * - Live Stage Clock at top-right
 * - Seamless feathered Split Stage (Left Motion Art & Controls | Right Synced Lyrics / Queue / Artist)
 * - Tap the active bottom-right pill again -> Centered Pure Album Art Cinema Mode
 * - Automatically adapts into Flex / Tabletop Mode when half-folded!
 */
@Composable
fun FullScreenStageView(
    state: AuraUiState,
    controller: AuraController,
    foldInfo: FoldDisplayInfo,
    onImportLocalAudio: () -> Unit
) {
    var isRightPanelVisible by remember { mutableStateOf(true) }
    var clockTickMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            clockTickMs = System.currentTimeMillis()
        }
    }

    val accent = state.activeGlowColors.firstOrNull()?.composeColor ?: Color(0xFF38BDF8)
    val showingRightPanel = isRightPanelVisible && !(state.stageRightPanel == StageRightPanel.LYRICS && !state.glowSettings.showLyrics)

    val shiftX = if (state.glowSettings.oledBurnInShift) (sin(clockTickMs / 60_000.0) * 2.5).dp else 0.dp
    val shiftY = if (state.glowSettings.oledBurnInShift) (sin(clockTickMs / 90_000.0) * 2.0).dp else 0.dp

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Layer 1: Dynamic Stage Backdrop
        StageBackdropLayer(state = state, accent = accent)

        // Layer 2: Unfolded Split / Cinema OR Flex Tabletop Stage
        if (foldInfo.posture == FoldPosture.FLEX_TABLETOP && state.glowSettings.flexModeEnabled) {
            FlexTabletopStage(
                state = state,
                controller = controller,
                accent = accent,
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            )
        } else if (showingRightPanel) {
            Row(modifier = Modifier.fillMaxSize()) {
                LeftSplitPlayerStage(
                    state = state,
                    controller = controller,
                    accent = accent,
                    onOpenArtist = {
                        isRightPanelVisible = true
                        controller.setStageRightPanel(StageRightPanel.ARTIST)
                    },
                    modifier = Modifier.weight(0.49f).fillMaxHeight()
                )
                RightContentStage(
                    state = state,
                    controller = controller,
                    onImportLocalAudio = onImportLocalAudio,
                    modifier = Modifier
                        .weight(0.51f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .padding(top = 64.dp, bottom = 84.dp, end = 24.dp)
                )
            }
        } else {
            CenteredCinemaAlbumStage(
                state = state,
                controller = controller,
                accent = accent,
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            )
        }

        // Layer 3: Ultra-Clean Top Bar — ONE Single Settings Gear Button (top-left) + Stage Clock (top-right)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .offset(x = shiftX, y = shiftY)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            GlassCircleButton(
                icon = Icons.Rounded.Settings,
                contentDescription = "Aura Settings",
                size = 38.dp,
                iconSize = 18.dp,
                onClick = {
                    controller.triggerControlHaptic()
                    controller.openSettings()
                }
            )

            Spacer(Modifier.weight(1f))

            if (state.glowSettings.stageClockStyle != StageClockStyle.HIDDEN) {
                val now = remember(clockTickMs) { Date(clockTickMs) }
                val timeStr = remember(clockTickMs) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
                val dateStr = remember(clockTickMs) { SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(now) }

                if (state.glowSettings.stageClockStyle == StageClockStyle.EDITORIAL) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(timeStr, color = Color.White.copy(alpha = 0.95f), fontSize = 28.sp, fontWeight = FontWeight.ExtraLight)
                        Text(dateStr.uppercase(), color = Color.White.copy(alpha = 0.62f), fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.34f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(timeStr, color = Color.White.copy(alpha = 0.95f), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text(dateStr, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp)
                    }
                }
            }
        }

        // Layer 4: Bottom-Right Panel Switcher Dock (Click active Lyrics/Queue/Artist again -> Centered Cinema!)
        if (!(foldInfo.posture == FoldPosture.FLEX_TABLETOP && state.glowSettings.flexModeEnabled)) {
            BottomRightPanelDock(
                showingRightPanel = showingRightPanel,
                activePanel = state.stageRightPanel,
                onSelectPanel = { panel ->
                    controller.triggerControlHaptic()
                    if (showingRightPanel && state.stageRightPanel == panel) {
                        isRightPanelVisible = false
                    } else {
                        if (panel == StageRightPanel.LYRICS) {
                            controller.updateGlowSettings { it.copy(showLyrics = true) }
                        }
                        controller.setStageRightPanel(panel)
                        isRightPanelVisible = true
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 22.dp)
            )
        }
    }
}

@Composable
private fun StageBackdropLayer(state: AuraUiState, accent: Color) {
    val gs = state.glowSettings
    val eco = gs.ecoModeOnBattery && state.batteryStatus.isOnBattery

    when (gs.backgroundMode) {
        StageBackgroundMode.ALBUM_ART_MOTION -> {
            Box(modifier = Modifier.fillMaxSize()) {
                AgslMotionBackdrop(
                    colors = state.activeGlowColors,
                    preset = 4,
                    audioEnergy = state.audioEnergy,
                    bassEnergy = state.bassEnergy,
                    ecoMode = eco
                )
                val bmp = state.currentArtwork
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = remember(bmp) { bmp.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.45f,
                        modifier = Modifier.fillMaxSize().blur(42.dp)
                    )
                }
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            }
        }

        StageBackgroundMode.CURATED_WALLPAPER -> {
            val wp = WallpaperCatalog.wallpaper(gs.selectedCuratedWallpaperId) ?: WallpaperCatalog.all.first()
            WallpaperBackdrop(url = wp.imageUrl, state = state, accent = accent)
        }

        StageBackgroundMode.MOTION_WALLPAPER -> {
            val colors = if (gs.wallpaperTintWithGlowColors) state.activeGlowColors else gs.motionWallpaper.previewColors
            Box(modifier = Modifier.fillMaxSize()) {
                AgslMotionBackdrop(
                    colors = colors,
                    preset = gs.motionWallpaper.presetIndex,
                    audioEnergy = state.audioEnergy,
                    bassEnergy = state.bassEnergy,
                    ecoMode = eco
                )
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
            }
        }

        StageBackgroundMode.CUSTOM_IMAGE -> {
            WallpaperBackdrop(url = gs.customWallpaperUri, state = state, accent = accent)
        }
    }
}

@Composable
private fun WallpaperBackdrop(url: String?, state: AuraUiState, accent: Color) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (!url.isNullOrBlank()) {
            MotionArtworkView(
                bitmap = null,
                imageUrl = url,
                fallbackColors = state.activeGlowColors,
                isPlaying = state.isPlaying,
                bassEnergy = state.bassEnergy * 0.5f,
                enableMotion = true,
                cornerRadius = 0.dp,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AgslMotionBackdrop(
                colors = state.activeGlowColors,
                preset = 0,
                audioEnergy = state.audioEnergy,
                bassEnergy = state.bassEnergy
            )
        }
        if (state.glowSettings.wallpaperTintWithGlowColors) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accent.copy(alpha = 0.18f),
                                Color.Black.copy(alpha = 0.34f),
                                (state.activeGlowColors.lastOrNull()?.composeColor ?: Color(0xFF9333EA)).copy(alpha = 0.20f)
                            )
                        )
                    )
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.34f)))
        }
    }
}

@Composable
private fun LeftSplitPlayerStage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    onOpenArtist: () -> Unit,
    modifier: Modifier = Modifier
) {
    var swipeAccum by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier.pointerInput(state.glowSettings.swipeArtToSkip) {
            if (!state.glowSettings.swipeArtToSkip) return@pointerInput
            detectHorizontalDragGestures(
                onDragStart = { swipeAccum = 0f },
                onDragEnd = {
                    if (swipeAccum < -80f) { controller.triggerControlHaptic(); controller.nextTrack() }
                    else if (swipeAccum > 80f) { controller.triggerControlHaptic(); controller.previousTrack() }
                },
                onHorizontalDrag = { change, amt -> change.consume(); swipeAccum += amt }
            )
        }
    ) {
        if (state.glowSettings.backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0.0f to Color.Black,
                                0.68f to Color.Black,
                                1.0f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
            ) {
                MotionArtworkView(
                    bitmap = state.currentArtwork,
                    fallbackColors = state.activeGlowColors,
                    isPlaying = state.isPlaying,
                    bassEnergy = state.bassEnergy,
                    enableMotion = true,
                    cornerRadius = 0.dp,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.42f to Color.Transparent,
                                0.84f to Color.Black.copy(alpha = 0.72f),
                                1.0f to Color.Black.copy(alpha = 0.88f)
                            )
                        )
                )
            }
        } else {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().padding(bottom = 175.dp, top = 64.dp, start = 28.dp, end = 28.dp)
            ) {
                MotionArtworkView(
                    bitmap = state.currentArtwork,
                    fallbackColors = state.activeGlowColors,
                    isPlaying = state.isPlaying,
                    bassEnergy = state.bassEnergy,
                    enableMotion = true,
                    cornerRadius = 28.dp,
                    modifier = Modifier
                        .size(310.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
                )
            }
        }

        StageControlsBlock(
            state = state,
            controller = controller,
            accent = accent,
            onArtistClick = onOpenArtist,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 28.dp)
        )
    }
}

@Composable
private fun CenteredCinemaAlbumStage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(horizontal = 40.dp, vertical = 68.dp)
    ) {
        MotionArtworkView(
            bitmap = state.currentArtwork,
            fallbackColors = state.activeGlowColors,
            isPlaying = state.isPlaying,
            bassEnergy = state.bassEnergy,
            enableMotion = true,
            cornerRadius = 30.dp,
            modifier = Modifier
                .size(340.dp)
                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(30.dp))
        )
        Spacer(Modifier.height(24.dp))
        StageControlsBlock(
            state = state,
            controller = controller,
            accent = accent,
            centered = true,
            onArtistClick = {},
            modifier = Modifier.width(480.dp)
        )
    }
}

@Composable
private fun FlexTabletopStage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(top = 56.dp, bottom = 18.dp, start = 24.dp, end = 24.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            MotionArtworkView(
                bitmap = state.currentArtwork,
                fallbackColors = state.activeGlowColors,
                isPlaying = state.isPlaying,
                bassEnergy = state.bassEnergy,
                enableMotion = true,
                cornerRadius = 24.dp,
                modifier = Modifier
                    .size(210.dp)
                    .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            )
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                SyncedLyricsView(state = state, controller = controller, compactMode = true)
            }
        }

        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp).height(1.dp).background(Color.White.copy(alpha = 0.14f)))

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.Black.copy(alpha = 0.44f))
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(state.currentTrack?.title ?: "Flex Mode Ready", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(state.currentTrack?.artist ?: "Galaxy Z Fold Tabletop Deck", color = Color.White.copy(alpha = 0.70f), fontSize = 14.sp, maxLines = 1)
                }
                AudioSpectrumView(bands = state.spectrumBands, colors = state.activeGlowColors, isPlaying = state.isPlaying, barCount = 10, maxHeight = 24.dp)
            }
            StageControlsBlock(state = state, controller = controller, accent = accent, showHeader = false, onArtistClick = {})
        }
    }
}

@Composable
private fun RightContentStage(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        when (state.stageRightPanel) {
            StageRightPanel.LYRICS -> SyncedLyricsView(state = state, controller = controller, compactMode = false)
            StageRightPanel.QUEUE -> QueueView(state = state, controller = controller, onImportLocalAudio = onImportLocalAudio)
            StageRightPanel.ARTIST -> ArtistDrawerView(state = state, controller = controller, onImportLocalAudio = onImportLocalAudio)
        }
    }
}

@Composable
private fun StageControlsBlock(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    centered: Boolean = false,
    showHeader: Boolean = true,
    onArtistClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        if (showHeader) {
            Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
                Text(
                    text = state.currentTrack?.title ?: "Waiting for Music",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = state.currentTrack?.artist ?: "",
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = onArtistClick)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
            LiquidScrubber(
                progress = if (state.duration > 0) (state.currentTime / state.duration).toFloat() else 0f,
                accentColor = accent,
                barHeight = 6.dp,
                onScrubBegan = { controller.beginScrubbing() },
                onScrubChanged = { controller.scrubPreview(it) },
                onScrubEnded = { controller.endScrubbing(it) }
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(formatPlaybackTime(state.currentTime), color = Color.White.copy(alpha = 0.70f), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                Text("-${formatPlaybackTime((state.duration - state.currentTime).coerceAtLeast(0.0))}", color = Color.White.copy(alpha = 0.70f), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Icon(
                Icons.Rounded.Shuffle, "Shuffle",
                tint = if (state.isShuffleEnabled) accent else Color.White.copy(alpha = 0.68f),
                modifier = Modifier.size(20.dp).clickable { controller.toggleShuffle() }
            )
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(34.dp).clickable { controller.triggerControlHaptic(); controller.previousTrack() })
                Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(48.dp).clickable { controller.triggerControlHaptic(); controller.togglePlayPause() })
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp).clickable { controller.triggerControlHaptic(); controller.nextTrack() })
            }
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Rounded.Repeat, "Repeat",
                tint = if (state.isRepeatEnabled) accent else Color.White.copy(alpha = 0.68f),
                modifier = Modifier.size(20.dp).clickable { controller.toggleRepeat() }
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.AutoMirrored.Rounded.VolumeDown, null, tint = Color.White.copy(alpha = 0.60f), modifier = Modifier.size(16.dp))
            LiquidScrubber(
                progress = state.volume,
                accentColor = Color.White,
                barHeight = 4.5.dp,
                onScrubChanged = { controller.updateVolume(it) },
                onScrubEnded = { controller.updateVolume(it) },
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.60f), modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun BottomRightPanelDock(
    showingRightPanel: Boolean,
    activePanel: StageRightPanel,
    onSelectPanel: (StageRightPanel) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .padding(6.dp)
    ) {
        StageRightPanel.entries.forEach { panel ->
            val selected = showingRightPanel && activePanel == panel
            val icon = when (panel) {
                StageRightPanel.LYRICS -> Icons.Rounded.FormatQuote
                StageRightPanel.QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
                StageRightPanel.ARTIST -> Icons.Rounded.Mic
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (selected) Color.White else Color.White.copy(alpha = 0.14f))
                    .clickable { onSelectPanel(panel) }
                    .padding(horizontal = if (selected) 14.dp else 11.dp, vertical = 9.dp)
            ) {
                Icon(icon, panel.label, tint = if (selected) Color.Black else Color.White.copy(alpha = 0.86f), modifier = Modifier.size(16.dp))
                if (selected) {
                    Text(panel.label, color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
