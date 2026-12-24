package com.aura.foldmusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.LaptopPlayer
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageClockStyle
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.models.WallpaperCatalog
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.rendering.AgslMotionBackdrop
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LyricsService
import com.aura.foldmusic.services.MusicPlace
import com.aura.foldmusic.ui.components.AudioSpectrumView
import com.aura.foldmusic.ui.components.AuraGlyph
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.GlassCircleButton
import com.aura.foldmusic.ui.components.LiquidScrubber
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.MotionArtworkView
import com.aura.foldmusic.ui.components.Symbols
import com.aura.foldmusic.ui.components.artSpot
import com.aura.foldmusic.ui.screens.decks.CassetteTapeDeck
import com.aura.foldmusic.ui.screens.decks.DeckPlace
import com.aura.foldmusic.ui.screens.decks.VinylTurntableDeck
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import kotlinx.coroutines.delay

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
    val open = { page: MusicPlace -> controller.triggerControlHaptic(); isRightPanelVisible = true; controller.browse(page) }
    val clockTickMs by rememberClock()
    val accent by stageAccent(state)
    val showingRightPanel = isRightPanelVisible && !(state.stageRightPanel == StageRightPanel.LYRICS && !state.glowSettings.showLyrics)

    val windowSize = LocalWindowInfo.current.containerSize
    val isPortrait = windowSize.height > windowSize.width

    val shiftX = if (state.glowSettings.oledBurnInShift) (sin(clockTickMs / 60_000.0) * 2.5).dp else 0.dp
    val shiftY = if (state.glowSettings.oledBurnInShift) (sin(clockTickMs / 90_000.0) * 2.0).dp else 0.dp

    // Once the night clock covers everything, there is nothing left to draw underneath it all night
    var clockIsIn by remember { mutableStateOf(false) }
    LaunchedEffect(state.nightClock) { clockIsIn = false; if (state.nightClock) { delay(1200); clockIsIn = true } }
    val night = clockIsIn && state.nightClock && foldInfo.posture == FoldPosture.FLEX_TABLETOP

    val calm by controller.calmState.collectAsState() // for what doesn't show the time, so it isn't redrawn with the clock
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        // Layer 1: Dynamic Stage Backdrop
        if (!night) StageBackdropLayer(state = calm, accent = accent)

        // Layer 2: Unfolded Split / Cinema OR Flex Tabletop Stage
        val layout = when {
            foldInfo.posture == FoldPosture.FLEX_TABLETOP -> StageLayout.TABLETOP
            foldInfo.posture == FoldPosture.FLEX_BOOK && showingRightPanel -> StageLayout.BOOK
            showingRightPanel && isPortrait -> StageLayout.STACKED
            showingRightPanel -> StageLayout.SPLIT
            else -> StageLayout.COVER
        }
        AnimatedContent(
            targetState = layout,
            transitionSpec = {
                (fadeIn(tween(380, delayMillis = 70)) + scaleIn(spring(0.86f, 260f), initialScale = 0.94f)) togetherWith
                    (fadeOut(tween(200)) + scaleOut(tween(260), targetScale = 1.03f))
            },
            label = "stage_layout",
            modifier = Modifier.fillMaxSize()
        ) { shown ->
        if (night) Unit
        else if (shown == StageLayout.TABLETOP) {
            FlexTabletopStage(
                state = state,
                controller = controller,
                accent = accent,
                hingeTopPx = foldInfo.hingeStartPx,
                hingeBottomPx = foldInfo.hingeEndPx,
                turned = foldInfo.turn != 0,
                modifier = Modifier.fillMaxSize()
            )
        } else if (shown == StageLayout.STACKED) {
            // Phone turned sideways: art and controls on top, lyrics / queue / artist below
            Column(modifier = Modifier.fillMaxSize()) {
                // While you type, the keyboard is where the list would be
                if (isTyping()) Spacer(Modifier.statusBarsPadding().height(72.dp))
                else LeftSplitPlayerStage(
                    state = state,
                    controller = controller,
                    accent = accent,
                    fadeDown = true,
                    onOpen = open,
                    modifier = Modifier.weight(0.52f).fillMaxWidth()
                )
                RightContentStage(
                    state = state,
                    controller = controller,
                    onImportLocalAudio = onImportLocalAudio,
                    modifier = Modifier
                        .weight(0.48f)
                        .fillMaxWidth()
                        .padding(start = 32.dp, end = 32.dp, top = 8.dp)
                        .above(76.dp)
                )
            }
        } else if (shown == StageLayout.BOOK) {
            // Two pages, with nothing near the crease
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val start = with(density) { foldInfo.hingeStartPx.toDp() }
                val end = with(density) { foldInfo.hingeEndPx.toDp() }
                val known = start > maxWidth * 0.25f && end < maxWidth * 0.75f
                val left = if (known) start else maxWidth / 2
                val right = maxWidth - (if (known) end else maxWidth / 2)
                val page = Modifier.fillMaxHeight().padding(vertical = 12.dp)
                Box(Modifier.fillMaxSize().drawWithContent {
                    val at = left.toPx() / size.width
                    val reach = 46.dp.toPx() / size.width
                    drawRect(Brush.horizontalGradient(at - reach to Color.Transparent, at to Color.Black.copy(alpha = 0.55f), at + reach to Color.Transparent))
                })
                LeftSplitPlayerStage(
                    state = state,
                    controller = controller,
                    accent = accent,
                    asPage = true,
                    onOpen = open,
                    modifier = page.width(left).padding(start = 12.dp, end = 14.dp).stagePage()
                )
                RightContentStage(
                    state = state,
                    controller = controller,
                    onImportLocalAudio = onImportLocalAudio,
                    modifier = page.align(Alignment.TopEnd).width(right).padding(start = 14.dp, end = 12.dp).stagePage()
                        .statusBarsPadding().padding(top = 56.dp, start = 20.dp, end = 18.dp).above(72.dp)
                )
            }
        } else if (shown == StageLayout.SPLIT) {
            // Split exactly at the hinge so nothing sits across the crease
            Row(modifier = Modifier.fillMaxSize()) {
                LeftSplitPlayerStage(
                    state = state,
                    controller = controller,
                    accent = accent,
                    onOpen = open,
                    modifier = Modifier.weight(0.5f).fillMaxHeight()
                )
                RightContentStage(
                    state = state,
                    controller = controller,
                    onImportLocalAudio = onImportLocalAudio,
                    modifier = Modifier
                        .weight(0.5f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .padding(top = 64.dp, start = 16.dp, end = 24.dp)
                        .above(84.dp)
                )
            }
        } else {
            CenteredCinemaAlbumStage(
                state = state,
                controller = controller,
                accent = accent,
                onOpen = open,
                modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            )
        }
        }

        // A little shade, so the buttons are still there on a white cover
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(110.dp).background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent))))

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
                icon = Symbols.Settings,
                contentDescription = "Aura Settings",
                size = 38.dp,
                iconSize = 18.dp,
                onClick = {
                    controller.triggerControlHaptic()
                    controller.openSettings()
                }
            )
            Spacer(Modifier.width(10.dp))
            GlassCircleButton(
                icon = AuraIcons.Playlist.vector,
                contentDescription = "Your covers",
                size = 38.dp,
                iconSize = 18.dp,
                onClick = {
                    controller.triggerControlHaptic()
                    controller.openShelf()
                }
            )

            Spacer(Modifier.width(10.dp))
            ConnectKey(state, controller)
            Spacer(Modifier.weight(1f))
            StageClock(state.glowSettings.stageClockStyle, clockTickMs)
        }

        // Layer 4: the buttons at the bottom right; a second tap on the one that is on shows the cover alone
        if (foldInfo.posture != FoldPosture.FLEX_TABLETOP) Row(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 24.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            if (showingRightPanel && state.stageRightPanel == StageRightPanel.LYRICS && state.areLyricsTimed && state.currentLyrics.isNotEmpty()) LyricTiming(state, controller)
            StageDock(
                on = state.stageRightPanel.takeIf { showingRightPanel },
                modifier = Modifier.width(264.dp),
                onSelect = { panel ->
                    controller.triggerControlHaptic()
                    if (showingRightPanel && state.stageRightPanel == panel) {
                        if (state.musicPages[panel].isNullOrEmpty()) isRightPanelVisible = false else controller.browseBack(toStart = true)
                    } else {
                        if (panel == StageRightPanel.LYRICS) {
                            controller.updateGlowSettings { it.copy(showLyrics = true) }
                        }
                        controller.setStageRightPanel(panel)
                        isRightPanelVisible = true
                    }
                }
            )
        }

        // Layer 5: the night clock, over all of it
        AnimatedVisibility(
            state.nightClock && foldInfo.posture == FoldPosture.FLEX_TABLETOP, enter = fadeIn(tween(900)), exit = fadeOut(tween(500)), modifier = Modifier.fillMaxSize()
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val top = with(density) { foldInfo.hingeStartPx.toDp() }
                val gap = with(density) { (foldInfo.hingeEndPx - foldInfo.hingeStartPx).coerceAtLeast(0).toDp() }
                NightClock(state, controller, if (top > maxHeight * 0.25f && top < maxHeight * 0.75f) top else maxHeight / 2, gap)
            }
        }
    }
}

/** The time for the clock in the corner, looked at often enough for one that shows minutes. */
@Composable
internal fun rememberClock(): State<Long> = produceState(System.currentTimeMillis()) { while (true) { delay(15_000); value = System.currentTimeMillis() } }

/** The song's color for the keys, bright enough to be seen on the dark. */
@Composable
internal fun stageAccent(state: AuraUiState): State<Color> = animateColorAsState(
    ColorLab.onDark(state.activeGlowColors.firstOrNull() ?: RGBColor.defaultPalette.first()).composeColor, tween(900), label = "accent"
)

/** Only there while no music app is connected yet. */
@Composable
internal fun ConnectKey(state: AuraUiState, controller: AuraController) {
    if (state.isNotificationAccessEnabled && (state.hasActiveTrack || state.isSpotifyConnected)) return
    Text(
        text = "Connect Spotify",
        color = Color.Black,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color(0xFF1ED760))
            .clickable {
                controller.triggerControlHaptic()
                controller.connectSpotify()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
internal fun StageClock(style: StageClockStyle, at: Long) {
    if (style == StageClockStyle.HIDDEN) return
    val time = remember(at) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(at)) }
    val date = remember(at) { SimpleDateFormat("EEE d MMM", Locale.getDefault()).format(Date(at)) }
    if (style == StageClockStyle.EDITORIAL) {
        Column(horizontalAlignment = Alignment.End) {
            Text(time, color = Color.White.copy(alpha = 0.95f), fontSize = 28.sp, fontWeight = FontWeight.ExtraLight)
            Text(date.uppercase(), color = Color.White.copy(alpha = 0.62f), fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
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
            Text(time, color = Color.White.copy(alpha = 0.95f), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Text(date, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp)
        }
    }
}

/** Swipe left or right for the next or the last song, where that is switched on. */
internal fun Modifier.swipeToSkip(on: Boolean, controller: AuraController) = pointerInput(on) {
    if (!on) return@pointerInput
    var swipe = 0f
    detectHorizontalDragGestures(
        onDragStart = { swipe = 0f },
        onDragEnd = {
            if (swipe < -80f) { controller.triggerControlHaptic(); controller.nextTrack() }
            else if (swipe > 80f) { controller.triggerControlHaptic(); controller.previousTrack() }
        },
        onHorizontalDrag = { change, amt -> change.consume(); swipe += amt }
    )
}

private enum class StageLayout { SPLIT, BOOK, STACKED, COVER, TABLETOP }

private fun Modifier.stagePage() = clip(RoundedCornerShape(28.dp)).background(Color.Black.copy(alpha = 0.26f))
    .border(0.8.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp))

@Composable
internal fun StageBackdropLayer(state: AuraUiState, accent: Color, moves: Boolean = true) {
    val gs = state.glowSettings
    val eco = gs.ecoModeOnBattery && state.batteryStatus.isOnBattery
    val covered = !LocalSeen.current

    Crossfade(gs.backgroundMode, animationSpec = tween(600), label = "backdrop") { mode ->
    when (mode) {
        StageBackgroundMode.ALBUM_ART_MOTION -> {
            Box(modifier = Modifier.fillMaxSize()) {
                AgslMotionBackdrop(
                    colors = state.activeGlowColors,
                    preset = 4,
                    ecoMode = eco,
                    isPlaying = state.isPlaying,
                    resting = covered,
                    still = !moves
                )
                Crossfade(state.currentArtwork, animationSpec = tween(900), label = "backdrop_art") { bmp ->
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = remember(bmp) { bmp.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.45f,
                        modifier = Modifier.fillMaxSize().blur(42.dp)
                    )
                }
                }
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
            }
        }

        StageBackgroundMode.CURATED_WALLPAPER -> {
            val wp = WallpaperCatalog.wallpaper(gs.selectedCuratedWallpaperId) ?: WallpaperCatalog.all.first()
            WallpaperBackdrop(url = wp.imageUrl, state = state, accent = accent, moves = moves)
        }

        StageBackgroundMode.MOTION_WALLPAPER -> {
            val colors = if (gs.wallpaperTintWithGlowColors) state.activeGlowColors else gs.motionWallpaper.previewColors
            Box(modifier = Modifier.fillMaxSize()) {
                AgslMotionBackdrop(
                    colors = colors,
                    preset = gs.motionWallpaper.presetIndex,
                    ecoMode = eco,
                    pieces = gs.wallpaperPieces.amount,
                    strength = gs.wallpaperStrength.toFloat(),
                    isPlaying = state.isPlaying,
                    resting = covered,
                    still = !moves
                )
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
            }
        }

        StageBackgroundMode.CUSTOM_IMAGE -> {
            WallpaperBackdrop(url = gs.customWallpaperUri, state = state, accent = accent, moves = moves)
        }
    }
    }
}

@Composable
private fun WallpaperBackdrop(url: String?, state: AuraUiState, accent: Color, moves: Boolean) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (!url.isNullOrBlank()) {
            MotionArtworkView(
                bitmap = null,
                imageUrl = url,
                fallbackColors = state.activeGlowColors,
                isPlaying = state.isPlaying && moves,
                enableMotion = true,
                cornerRadius = 0.dp,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AgslMotionBackdrop(
                colors = state.activeGlowColors,
                preset = 0,
                isPlaying = state.isPlaying,
                still = !moves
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

/** The cover from edge to edge, melting into the background to the right or downwards. */
@Composable
internal fun FadingArt(state: AuraUiState, fadeDown: Boolean, modifier: Modifier, moves: Boolean = true, shade: @Composable () -> Unit = {}) {
    Box(
        modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = if (fadeDown) Brush.verticalGradient(
                        0.0f to Color.Black,
                        0.78f to Color.Black,
                        1.0f to Color.Transparent
                    ) else Brush.horizontalGradient(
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
            enableMotion = moves,
            cornerRadius = 0.dp,
            modifier = Modifier.fillMaxSize()
        )
        shade()
    }
}

@Composable
private fun LeftSplitPlayerStage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    onOpen: (MusicPlace) -> Unit,
    modifier: Modifier = Modifier,
    fadeDown: Boolean = false,
    asPage: Boolean = false
) {
    Box(modifier = modifier.swipeToSkip(state.glowSettings.swipeArtToSkip, controller)) {
        if (state.glowSettings.backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION && !asPage) {
            FadingArt(state, fadeDown, Modifier.fillMaxSize().artSpot(InnerScreen.PLAYER.name)) {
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
                modifier = Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 264.dp, top = if (fadeDown) 40.dp else 72.dp, start = 28.dp, end = 28.dp)
            ) {
                MotionArtworkView(
                    bitmap = state.currentArtwork,
                    fallbackColors = state.activeGlowColors,
                    isPlaying = state.isPlaying,
                    enableMotion = true,
                    cornerRadius = 28.dp,
                    modifier = Modifier
                        .sizeIn(maxWidth = 380.dp, maxHeight = 380.dp)
                        .aspectRatio(1f)
                        .artSpot(InnerScreen.PLAYER.name)
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
                )
            }
        }

        StageControlsBlock(
            state = state,
            controller = controller,
            accent = accent,
            onOpen = onOpen,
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
    onOpen: (MusicPlace) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier.padding(start = 40.dp, end = 40.dp, top = 60.dp, bottom = 76.dp)
    ) {
        MotionArtworkView(
            bitmap = state.currentArtwork,
            fallbackColors = state.activeGlowColors,
            isPlaying = state.isPlaying,
            enableMotion = true,
            cornerRadius = 30.dp,
            modifier = Modifier
                .weight(1f, fill = false)
                .sizeIn(maxWidth = 460.dp, maxHeight = 460.dp)
                .aspectRatio(1f)
                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(30.dp))
                .swipeToSkip(state.glowSettings.swipeArtToSkip, controller)
        )
        Spacer(Modifier.height(24.dp))
        StageControlsBlock(
            state = state,
            controller = controller,
            accent = accent,
            centered = true,
            onOpen = onOpen,
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
        )
    }
}

/** Standing like a laptop: cover and lyrics on the half that faces you, something to touch on the half that lies flat. */
@Composable
private fun FlexTabletopStage(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    hingeTopPx: Int,
    hingeBottomPx: Int,
    turned: Boolean,
    modifier: Modifier = Modifier
) {
    // Left alone at night, it becomes a night clock by itself
    var touches by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current
    val elsewhere = state.showSettingsSheet || state.showStats || state.tapeOnDesk != null
    LaunchedEffect(touches, state.nightClock, state.glowSettings.nightClockAlone, elsewhere) {
        if (state.nightClock || !state.glowSettings.nightClockAlone || elsewhere) return@LaunchedEffect
        // Only while Aura is the thing on the screen: the three minutes start again when you come back to it
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { delay(180_000); if (isNight()) controller.setNightClock(true) }
        }
    }
    val touch = Modifier.pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial); touches++ } }
    BoxWithConstraints(modifier = modifier.then(touch)) {
        val density = LocalDensity.current
        val hingeTop = with(density) { hingeTopPx.toDp() }
        val hingeGap = with(density) { (hingeBottomPx - hingeTopPx).coerceAtLeast(0).toDp() }
        val upperHeight = if (hingeTop > maxHeight * 0.25f && hingeTop < maxHeight * 0.75f) hingeTop else maxHeight / 2
        val player = state.glowSettings.laptopPlayer
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.height(upperHeight).fillMaxWidth()) {
                val words = state.glowSettings.showLyrics // switched off, the cover sits in the middle here too
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                    modifier = Modifier.fillMaxSize().statusBarsPadding().padding(start = 28.dp, end = 28.dp, top = 68.dp, bottom = 20.dp)
                ) {
                    MotionArtworkView(
                        bitmap = state.currentArtwork,
                        fallbackColors = state.activeGlowColors,
                        isPlaying = state.isPlaying,
                        enableMotion = true,
                        cornerRadius = 24.dp,
                        modifier = (if (words) Modifier.weight(0.85f) else Modifier)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                            .swipeToSkip(state.glowSettings.swipeArtToSkip, controller)
                    )
                    if (words) Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        SyncedLyricsView(state = state, controller = controller, compactMode = true)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 14.dp)) {
                    // The plain controls below have their own heart, next to the song
                    if (player != LaptopPlayer.PLAIN && canLike(state, controller)) GlassCircleButton(
                        icon = (if (state.isLiked == true) AuraIcons.HeartFilled else AuraIcons.Heart).vector, contentDescription = likeWords(state), size = 48.dp, iconSize = 20.dp,
                        tint = if (state.isLiked == true) LikedRed else Color.White, onClick = controller::toggleLike
                    )
                    GlassCircleButton(
                        icon = AuraIcons.Moon.vector, contentDescription = "Night clock", size = 48.dp, iconSize = 20.dp,
                        onClick = { controller.triggerControlHaptic(); controller.setNightClock(true) }
                    )
                    if (turned) GlassCircleButton(
                        icon = Symbols.ScreenRotation, contentDescription = "Turn upside down", size = 48.dp, iconSize = 20.dp,
                        onClick = { controller.triggerControlHaptic(); controller.updateGlowSettings { it.copy(flexFlipped = !it.flexFlipped) } }
                    )
                    GlassCircleButton(
                        icon = when (player.next) { LaptopPlayer.RECORD -> AuraIcons.RecordPlayer; LaptopPlayer.TAPE -> AuraIcons.Tape; LaptopPlayer.PLAIN -> AuraIcons.Sliders }.vector,
                        contentDescription = "Show the ${player.next.title.lowercase()}", size = 48.dp, iconSize = 20.dp,
                        onClick = { controller.triggerControlHaptic(); controller.updateGlowSettings { it.copy(laptopPlayer = it.laptopPlayer.next) } }
                    )
                }
            }
            Spacer(Modifier.height(hingeGap))
            Crossfade(player, animationSpec = tween(320), label = "flex_lower", modifier = Modifier.weight(1f).fillMaxWidth()) { shown ->
                if (shown == LaptopPlayer.RECORD) VinylTurntableDeck(state, controller, DeckPlace.TABLE)
                else if (shown == LaptopPlayer.TAPE) CassetteTapeDeck(state = state, controller = controller, onTable = true)
                else Column(
                    verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 18.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.44f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                        .padding(24.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.currentTrack?.title ?: "Nothing playing", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(state.currentTrack?.artist ?: "Start a song in Spotify or any music app", color = Color.White.copy(alpha = 0.70f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (canLike(state, controller)) HeartKey(state, controller)
                        AudioSpectrumView(colors = state.activeGlowColors, isPlaying = state.isPlaying, barCount = 10, maxHeight = 24.dp)
                    }
                    StageControlsBlock(state = state, controller = controller, accent = accent, showHeader = false)
                }
            }
        }
    }
}

@Composable
internal fun RightContentStage(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = state.stageRightPanel,
        transitionSpec = {
            val side = if (targetState.ordinal > initialState.ordinal) 1 else -1
            (fadeIn(tween(260, delayMillis = 60)) + slideInHorizontally(spring(0.9f, 380f)) { it / 9 * side }) togetherWith
                (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { -it / 12 * side })
        },
        label = "right_panel",
        modifier = modifier
    ) { panel ->
        val calm by controller.calmState.collectAsState() // only the lyrics follow the time
        when (panel) {
            StageRightPanel.LYRICS -> SyncedLyricsView(state = state, controller = controller, compactMode = false)
            StageRightPanel.QUEUE -> QueueView(state = calm, controller = controller, onImportLocalAudio = onImportLocalAudio)
            StageRightPanel.MUSIC, StageRightPanel.SEARCH -> MusicBrowser(calm, controller, search = panel == StageRightPanel.SEARCH)
        }
    }
}

/** Whether there is a heart by the song: only for Spotify's, and once you are logged in. */
@Composable
internal fun canLike(state: AuraUiState, controller: AuraController): Boolean {
    val library by controller.spotify.state.collectAsState()
    return library.isLoggedIn && controller.canLike(state)
}

private val LikedRed = Color(0xFFFF4D67)

internal fun likeWords(state: AuraUiState) = if (state.isLiked == true) "Remove from Liked Songs" else "Add to Liked Songs"

@Composable
internal fun HeartKey(state: AuraUiState, controller: AuraController, ink: Color = Color.White) {
    val liked = state.isLiked == true
    StageKey((if (liked) AuraIcons.HeartFilled else AuraIcons.Heart).vector, likeWords(state), 27, tint = if (liked) LikedRed else ink.copy(alpha = 0.80f), onClick = controller::toggleLike)
}

@Composable
internal fun StageControlsBlock(
    state: AuraUiState,
    controller: AuraController,
    accent: Color,
    centered: Boolean = false,
    showHeader: Boolean = true,
    showVolume: Boolean = true,
    onOpen: (MusicPlace) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        if (showHeader) Row(verticalAlignment = Alignment.CenterVertically) {
            val heart = canLike(state, controller)
            if (heart && centered) Spacer(Modifier.size(52.dp))
            AnimatedContent(
                targetState = state.currentTrack?.let { Triple(it.title, it.artist, it.album) },
                transitionSpec = { (fadeIn(tween(320, 90)) + slideInVertically(spring(0.85f, 300f)) { it / 3 }) togetherWith (fadeOut(tween(160)) + slideOutVertically(tween(220)) { -it / 4 }) },
                contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
                label = "song", modifier = Modifier.weight(1f)
            ) { song ->
            Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
                Text(
                    text = song?.first ?: "Nothing playing",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SongBy(song, 16, onOpen)
            }
            }
            if (heart) Box(Modifier.offset(x = 12.dp)) { HeartKey(state, controller) } // the icon ends where the line below ends
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.fillMaxWidth()) {
            LiquidScrubber(
                progress = if (state.duration > 0) (state.currentTime / state.duration).toFloat() else 0f,
                accentColor = accent,
                barHeight = 6.dp,
                onScrubBegan = { controller.beginScrubbing() },
                onScrubChanged = { controller.scrubPreview(it) },
                onScrubEnded = { controller.endScrubbing(it) },
                onScrubCancelled = { controller.cancelScrubbing() }
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(formatPlaybackTime(state.currentTime), color = Color.White.copy(alpha = 0.70f), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                Text("-${formatPlaybackTime((state.duration - state.currentTime).coerceAtLeast(0.0))}", color = Color.White.copy(alpha = 0.70f), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
            }
        }

        val haptics = state.glowSettings.hapticControls
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            if (state.canShuffle) StageKey(Symbols.Shuffle, "Shuffle", 21, tint = if (state.isShuffleEnabled) accent else Color.White.copy(alpha = 0.68f)) {
                controller.haptics.toggle(!state.isShuffleEnabled, haptics); controller.toggleShuffle()
            } else Spacer(Modifier.size(52.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                StageKey(Symbols.SkipPrevious, "Previous", 36, lean = -1) { controller.haptics.skip(haptics); controller.previousTrack() }
                StageKey(if (state.isPlaying) Symbols.Pause else Symbols.PlayArrow, if (state.isPlaying) "Pause" else "Play", 52) {
                    controller.haptics.mechanicalClick(haptics); controller.togglePlayPause()
                }
                StageKey(Symbols.SkipNext, "Next", 36, lean = 1) { controller.haptics.skip(haptics); controller.nextTrack() }
            }
            if (state.canShuffle) StageKey(Symbols.Repeat, "Repeat", 21, tint = if (state.isRepeatEnabled) accent else Color.White.copy(alpha = 0.68f)) {
                controller.haptics.toggle(!state.isRepeatEnabled, haptics); controller.toggleRepeat()
            } else Spacer(Modifier.size(52.dp))
        }

        if (showVolume) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Icon(Symbols.VolumeDown, null, tint = Color.White.copy(alpha = 0.60f), modifier = Modifier.size(16.dp))
            LiquidScrubber(
                progress = state.volume,
                accentColor = Color.White,
                barHeight = 4.5.dp,
                onScrubChanged = { controller.updateVolume(it) },
                onScrubEnded = { controller.updateVolume(it) },
                modifier = Modifier.weight(1f)
            )
            Icon(Symbols.VolumeUp, null, tint = Color.White.copy(alpha = 0.60f), modifier = Modifier.size(16.dp))
        }
    }
}

/** A control that gives under the finger; skip buttons also lean the way they go. */
@Composable
private fun StageKey(icon: ImageVector, name: String, size: Int, tint: Color = Color.White, lean: Int = 0, onClick: () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val press by animateFloatAsState(if (down) 1f else 0f, spring(dampingRatio = if (down) 0.9f else 0.42f, stiffness = if (down) 1800f else 520f), label = "press")
    val color by animateColorAsState(tint, tween(260), label = "tint")
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(maxOf(52, size + 18).dp)
            .clickable(touch, null, onClickLabel = name, onClick = onClick)
            .graphicsLayer { val s = 1f - 0.16f * press; scaleX = s; scaleY = s; translationX = lean * press * 5.dp.toPx() }
    ) {
        AnimatedContent(
            icon, transitionSpec = { (fadeIn(tween(140)) + scaleIn(spring(0.55f, 600f), 0.55f)) togetherWith (fadeOut(tween(90)) + scaleOut(tween(120), 0.6f)) }, label = "icon"
        ) { Icon(it, name, tint = color, modifier = Modifier.size(size.dp)) }
    }
}

/** Who a song (name, artist, album) is by and what it is on. A tap on either opens its page. */
@Composable
internal fun SongBy(song: Triple<String, String, String>?, size: Int, onOpen: (MusicPlace) -> Unit) {
    val ink = Color.White.copy(alpha = 0.80f)
    if (song == null) { Text("Start a song in Spotify or any music app", color = ink, fontSize = size.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis); return }
    val (title, artist, album) = song
    val by = remember(artist) { LyricsService.normalizeArtist(artist) }
    // On a single, the album would only say the name of the song again
    val shows = album.isNotBlank() && by.isNotBlank() && !LyricsService.normalizeTitle(album).equals(LyricsService.normalizeTitle(title), true)
    Row {
        Text(
            artist, color = ink, fontSize = size.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            // A long name leaves room for the album
            modifier = Modifier.layout { it, room -> it.measure(if (shows) room.copy(maxWidth = room.maxWidth * 5 / 8) else room).run { layout(width, height) { place(0, 0) } } }
                .clickable(remember { MutableInteractionSource() }, null, enabled = by.isNotBlank(), onClickLabel = "Open the artist") { onOpen(MusicPlace.Artist(by)) }
        )
        if (shows) Text(
            " · $album", color = ink, fontSize = size.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Open the album") { onOpen(MusicPlace.Album(album, artist)) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun isTyping(): Boolean = WindowInsets.isImeVisible

/** Ends above the [buttons], or above the keyboard while that is there. */
@Composable
internal fun Modifier.above(buttons: Dp): Modifier = windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars.add(WindowInsets(bottom = buttons))).only(WindowInsetsSides.Bottom))

/** Lyrics, up next, music and search, standing free on the background, with a light behind the one that is [on]. [end] adds one of its own. */
@Composable
internal fun StageDock(on: StageRightPanel?, onSelect: (StageRightPanel) -> Unit, modifier: Modifier = Modifier, end: (@Composable RowScope.() -> Unit)? = null) {
    val keys = StageRightPanel.entries
    val count = keys.size + if (end != null) 1 else 0
    val last = remember { intArrayOf(on?.ordinal ?: 0) }
    if (on != null) last[0] = on.ordinal
    val place by animateFloatAsState(last[0].toFloat(), spring(0.78f, 420f), label = "dock_place")
    val lit by animateFloatAsState(if (on != null) 1f else 0f, tween(220), label = "dock_lit")
    Row(
        modifier.height(48.dp).drawBehind {
            val pill = Size(58.dp.toPx(), 40.dp.toPx())
            drawRoundRect(Color.White.copy(alpha = 0.20f * lit), Offset(size.width / count * (place + 0.5f) - pill.width / 2, (size.height - pill.height) / 2), pill, CornerRadius(pill.height / 2))
        }
    ) {
        keys.forEach { panel ->
            val icon = when (panel) {
                StageRightPanel.LYRICS -> AuraIcons.Lyrics
                StageRightPanel.QUEUE -> AuraIcons.Playlist
                StageRightPanel.MUSIC -> AuraIcons.Music
                StageRightPanel.SEARCH -> AuraIcons.Search
            }
            DockKey(icon, panel.label, panel == on) { onSelect(panel) }
        }
        end?.invoke(this)
    }
}

@Composable
internal fun RowScope.DockKey(icon: AuraGlyph, name: String, on: Boolean = false, onClick: () -> Unit) {
    val ink by animateColorAsState(Color.White.copy(alpha = if (on) 1f else 0.74f), tween(220), label = "dock_ink")
    Box(
        Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null, role = Role.Tab, onClick = onClick).semantics { selected = on },
        contentAlignment = Alignment.Center
    ) { Icon(icon.vector, name, Modifier.size(24.dp), tint = ink) }
}
