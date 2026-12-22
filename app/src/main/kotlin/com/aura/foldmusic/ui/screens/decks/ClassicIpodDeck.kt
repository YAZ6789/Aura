package com.aura.foldmusic.ui.screens.decks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.BatteryStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

private enum class IpodFinish(
    val shortLabel: String,
    val bodyTop: Color,
    val bodyMid: Color,
    val bodyBottom: Color,
    val chamferHighlight: Color,
    val chamferShadow: Color,
    val wheelOuterTop: Color,
    val wheelOuterBottom: Color,
    val wheelGroove: Color,
    val centerTop: Color,
    val centerBottom: Color,
    val centerRim: Color,
    val legendColor: Color,
    val pressTint: Color,
    val isGlossy: Boolean,
    val swatchPrimary: Color,
    val swatchWheel: Color
) {
    SPACE_BLACK(
        shortLabel = "Black",
        bodyTop = Color(0xFF23252A),
        bodyMid = Color(0xFF17181C),
        bodyBottom = Color(0xFF0E0F12),
        chamferHighlight = Color(0x42FFFFFF),
        chamferShadow = Color(0x99000000),
        wheelOuterTop = Color(0xFF2B2D33),
        wheelOuterBottom = Color(0xFF1F2126),
        wheelGroove = Color(0xFF0A0B0E),
        centerTop = Color(0xFF1A1C21),
        centerBottom = Color(0xFF23252B),
        centerRim = Color(0xFF3A3D45),
        legendColor = Color(0xFFD5D9E2),
        pressTint = Color(0x2EFFFFFF),
        isGlossy = false,
        swatchPrimary = Color(0xFF1D1F24),
        swatchWheel = Color(0xFF2D3037)
    ),
    CLASSIC_SILVER(
        shortLabel = "Silver",
        bodyTop = Color(0xFFE5E7EC),
        bodyMid = Color(0xFFD2D6DD),
        bodyBottom = Color(0xFFBEC3CC),
        chamferHighlight = Color(0xCCFFFFFF),
        chamferShadow = Color(0x55757C88),
        wheelOuterTop = Color(0xFFFCFDFF),
        wheelOuterBottom = Color(0xFFE9ECF2),
        wheelGroove = Color(0xFFB3B8C2),
        centerTop = Color(0xFFC8CDD6),
        centerBottom = Color(0xFFDDE1E8),
        centerRim = Color(0xFFAEB4BF),
        legendColor = Color(0xFF7B828E),
        pressTint = Color(0x241B2538),
        isGlossy = false,
        swatchPrimary = Color(0xFFD5D9E0),
        swatchWheel = Color(0xFFF8F9FB)
    ),
    U2_SPECIAL(
        shortLabel = "U2 Red",
        bodyTop = Color(0xFF1A1A1F),
        bodyMid = Color(0xFF0D0D11),
        bodyBottom = Color(0xFF050507),
        chamferHighlight = Color(0x52FFFFFF),
        chamferShadow = Color(0xCC000000),
        wheelOuterTop = Color(0xFFE01F2B),
        wheelOuterBottom = Color(0xFFAB0D17),
        wheelGroove = Color(0xFF080203),
        centerTop = Color(0xFF121216),
        centerBottom = Color(0xFF1D1D23),
        centerRim = Color(0xFF421015),
        legendColor = Color(0xFFF5F6FA),
        pressTint = Color(0x38FFFFFF),
        isGlossy = true,
        swatchPrimary = Color(0xFF0C0C10),
        swatchWheel = Color(0xFFD41924)
    )
}

private enum class IpodScreen(val headerTitle: String) {
    MENU("iPod"),
    NOW_PLAYING("Now Playing"),
    LYRICS("Live Lyrics"),
    UP_NEXT("Up Next")
}

private enum class WheelZone {
    NONE,
    TOP,
    LEFT,
    RIGHT,
    BOTTOM,
    CENTER
}

private data class IpodMenuItem(
    val id: String,
    val label: String,
    val trailingBadge: String? = null
)

private val LcdSelectionBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF63B8FF),
        Color(0xFF2882EE),
        Color(0xFF115BCE)
    )
)

private val LcdProgressFillBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF7AC8FF),
        Color(0xFF2E8BF2),
        Color(0xFF1661CE),
        Color(0xFF2B7CE4)
    )
)

private val LcdHeaderBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFF4F7FB),
        Color(0xFFE0E6EE),
        Color(0xFFCBD4DF)
    )
)

@Composable
fun ClassicIpodDeck(
    state: AuraUiState,
    controller: AuraController
) {
    val view = LocalView.current
    val hapticsOn = state.glowSettings.hapticControls

    var finish by rememberSaveable { mutableStateOf(IpodFinish.SPACE_BLACK) }
    var currentScreen by rememberSaveable { mutableStateOf(IpodScreen.NOW_PLAYING) }
    var menuSelectedIndex by rememberSaveable { mutableIntStateOf(0) }
    var upNextSelectedIndex by remember { mutableIntStateOf(0) }
    var lyricsSelectedIndex by remember { mutableIntStateOf(0) }
    var lyricsManualScrollUntilMs by remember { mutableLongStateOf(0L) }

    // Now Playing wheel modes: Volume overlay vs Diamond Scrub mode
    var isScrubMode by remember { mutableStateOf(false) }
    var isActivelyScrubbing by remember { mutableStateOf(false) }
    var scrubRatio by remember { mutableFloatStateOf(0f) }
    var showVolumeOverlay by remember { mutableStateOf(false) }
    var volumeOverlayTrigger by remember { mutableIntStateOf(0) }
    var localVolume by remember { mutableFloatStateOf(state.volume) }

    // Keep localVolume synced with system volume when not actively spinning volume
    LaunchedEffect(state.volume, showVolumeOverlay) {
        if (!showVolumeOverlay) {
            localVolume = state.volume
        }
    }

    // Auto-dismiss Volume overlay 2.2s after last wheel tick
    LaunchedEffect(volumeOverlayTrigger) {
        if (volumeOverlayTrigger > 0) {
            showVolumeOverlay = true
            delay(2200L)
            showVolumeOverlay = false
        }
    }

    // Sync scrub preview ratio with playback when not actively dragging
    LaunchedEffect(state.currentTime, state.duration, isActivelyScrubbing) {
        if (!isActivelyScrubbing) {
            scrubRatio = (state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f)
        }
    }

    // Reset track-specific indices on track change
    LaunchedEffect(state.currentTrack?.id) {
        upNextSelectedIndex = 0
        lyricsSelectedIndex = state.activeLyricIndex ?: 0
        lyricsManualScrollUntilMs = 0L
        if (isActivelyScrubbing) {
            isActivelyScrubbing = false
        }
    }

    // Keep Up Next highlight in bounds when queue changes
    val upcomingTracks = state.upcomingTracks
    LaunchedEffect(upcomingTracks.size) {
        if (upcomingTracks.isEmpty()) {
            upNextSelectedIndex = 0
        } else if (upNextSelectedIndex > upcomingTracks.lastIndex) {
            upNextSelectedIndex = upcomingTracks.lastIndex
        }
    }

    // Auto-follow live synced lyrics when user is not scrolling with the Click Wheel
    LaunchedEffect(state.activeLyricIndex) {
        val activeIdx = state.activeLyricIndex ?: return@LaunchedEffect
        if (System.currentTimeMillis() > lyricsManualScrollUntilMs) {
            lyricsSelectedIndex = activeIdx
        }
    }

    val artworkBitmap: ImageBitmap? = remember(state.currentArtwork) {
        state.currentArtwork?.asImageBitmap()
    }

    val menuItems = remember(finish, upcomingTracks.size, state.currentLyrics.size) {
        listOf(
            IpodMenuItem("now_playing", "Now Playing"),
            IpodMenuItem(
                id = "lyrics",
                label = "Live Lyrics",
                trailingBadge = if (state.currentLyrics.isNotEmpty()) "${state.currentLyrics.size}" else null
            ),
            IpodMenuItem(
                id = "up_next",
                label = "Up Next",
                trailingBadge = if (upcomingTracks.isNotEmpty()) "${upcomingTracks.size}" else null
            ),
            IpodMenuItem("finish", "Finish: ${finish.shortLabel}"),
            IpodMenuItem("settings", "Aura Settings")
        )
    }

    // Smooth animated hardware colors when switching between Black, Silver, and U2 Red
    val bodyTop by animateColorAsState(finish.bodyTop, tween(380), label = "bodyTop")
    val bodyMid by animateColorAsState(finish.bodyMid, tween(380), label = "bodyMid")
    val bodyBottom by animateColorAsState(finish.bodyBottom, tween(380), label = "bodyBottom")
    val chamferHi by animateColorAsState(finish.chamferHighlight, tween(380), label = "chamferHi")
    val chamferLo by animateColorAsState(finish.chamferShadow, tween(380), label = "chamferLo")

    val onMenuSelect: (Int) -> Unit = { idx ->
        when (idx) {
            0 -> currentScreen = IpodScreen.NOW_PLAYING
            1 -> currentScreen = IpodScreen.LYRICS
            2 -> currentScreen = IpodScreen.UP_NEXT
            3 -> {
                val entries = IpodFinish.entries
                finish = entries[(finish.ordinal + 1) % entries.size]
            }
            4 -> {
                controller.haptics.settingsLongPress(hapticsOn, view)
                controller.openSettings()
            }
        }
    }

    val onWheelTick: (Int) -> Unit = { step ->
        when (currentScreen) {
            IpodScreen.MENU -> {
                val next = (menuSelectedIndex + step).coerceIn(0, menuItems.lastIndex)
                if (next == menuSelectedIndex) {
                    controller.haptics.menuBoundaryBump(hapticsOn, view)
                } else {
                    menuSelectedIndex = next
                }
            }
            IpodScreen.UP_NEXT -> {
                if (upcomingTracks.isNotEmpty()) {
                    val next = (upNextSelectedIndex + step).coerceIn(0, upcomingTracks.lastIndex)
                    if (next == upNextSelectedIndex) {
                        controller.haptics.menuBoundaryBump(hapticsOn, view)
                    } else {
                        upNextSelectedIndex = next
                    }
                }
            }
            IpodScreen.LYRICS -> {
                if (state.currentLyrics.isNotEmpty()) {
                    lyricsManualScrollUntilMs = System.currentTimeMillis() + 4500L
                    val next = (lyricsSelectedIndex + step).coerceIn(0, state.currentLyrics.lastIndex)
                    if (next == lyricsSelectedIndex) {
                        controller.haptics.menuBoundaryBump(hapticsOn, view)
                    } else {
                        lyricsSelectedIndex = next
                    }
                }
            }
            IpodScreen.NOW_PLAYING -> {
                if (isScrubMode) {
                    if (!isActivelyScrubbing) {
                        isActivelyScrubbing = true
                        controller.beginScrubbing()
                    }
                    val nextRatio = (scrubRatio + step * 0.015f).coerceIn(0f, 1f)
                    if (nextRatio == scrubRatio) {
                        controller.haptics.menuBoundaryBump(hapticsOn, view)
                    }
                    scrubRatio = nextRatio
                    controller.scrubPreview(scrubRatio)
                } else {
                    val nextVol = (localVolume + step * 0.035f).coerceIn(0f, 1f)
                    if (nextVol == localVolume) {
                        controller.haptics.menuBoundaryBump(hapticsOn, view)
                    }
                    localVolume = nextVol
                    volumeOverlayTrigger++
                    controller.updateVolume(nextVol)
                }
            }
        }
    }

    val onSpinEnded: () -> Unit = {
        controller.haptics.buttonReleaseTick(hapticsOn, view)
        if (isActivelyScrubbing) {
            isActivelyScrubbing = false
            controller.endScrubbing(scrubRatio)
        }
    }

    val onCenterClick: () -> Unit = {
        when (currentScreen) {
            IpodScreen.MENU -> onMenuSelect(menuSelectedIndex)
            IpodScreen.NOW_PLAYING -> {
                if (isScrubMode) {
                    if (isActivelyScrubbing) {
                        isActivelyScrubbing = false
                        controller.endScrubbing(scrubRatio)
                    }
                    isScrubMode = false
                } else {
                    showVolumeOverlay = false
                    scrubRatio = (state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f)
                    isScrubMode = true
                }
            }
            IpodScreen.UP_NEXT -> {
                upcomingTracks.getOrNull(upNextSelectedIndex)?.let { selected ->
                    controller.selectTrack(selected.id)
                    currentScreen = IpodScreen.NOW_PLAYING
                }
            }
            IpodScreen.LYRICS -> {
                state.currentLyrics.getOrNull(lyricsSelectedIndex)?.let { line ->
                    lyricsManualScrollUntilMs = 0L
                    controller.seekTo(line.timestamp)
                }
            }
        }
    }

    val onZoneClick: (WheelZone) -> Unit = { zone ->
        when (zone) {
            WheelZone.TOP -> {
                if (isActivelyScrubbing) {
                    isActivelyScrubbing = false
                    controller.endScrubbing(scrubRatio)
                }
                isScrubMode = false
                showVolumeOverlay = false
                currentScreen = if (currentScreen == IpodScreen.MENU) {
                    IpodScreen.NOW_PLAYING
                } else {
                    IpodScreen.MENU
                }
            }
            WheelZone.LEFT -> controller.previousTrack()
            WheelZone.RIGHT -> controller.nextTrack()
            WheelZone.BOTTOM -> controller.togglePlayPause()
            WheelZone.CENTER -> onCenterClick()
            WheelZone.NONE -> Unit
        }
    }

    // Full anodized metallic iPod Classic chassis
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bodyTop, bodyMid, bodyBottom)
                )
            )
    ) {
        // Metallic brushed grain, chamfered side bevels, top/bottom hardware contours & U2 gloss
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle anodized aluminum vertical sheen across faceplate curvature
            drawRect(
                brush = Brush.horizontalGradient(
                    0.0f to Color.Black.copy(alpha = 0.24f),
                    0.045f to chamferHi.copy(alpha = chamferHi.alpha * 0.45f),
                    0.16f to Color.Transparent,
                    0.50f to chamferHi.copy(alpha = chamferHi.alpha * 0.16f),
                    0.84f to Color.Transparent,
                    0.955f to chamferHi.copy(alpha = chamferHi.alpha * 0.35f),
                    1.0f to Color.Black.copy(alpha = 0.28f)
                )
            )

            // Brushed aluminum horizontal micro-grain (matte finishes) or polycarbonate gloss (U2)
            if (finish.isGlossy) {
                val glossPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(w * 0.78f, 0f)
                    lineTo(w * 0.26f, h * 0.62f)
                    lineTo(0f, h * 0.48f)
                    close()
                }
                drawPath(
                    path = glossPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.085f),
                            Color.White.copy(alpha = 0.015f),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(w * 0.55f, h * 0.5f)
                    )
                )
            } else {
                val stepY = 5.dp.toPx()
                var y = 0f
                var idx = 0
                while (y < h) {
                    val alpha = if (idx % 2 == 0) 0.018f else 0.010f
                    drawLine(
                        color = if (idx % 3 == 0) Color.White.copy(alpha = alpha) else Color.Black.copy(alpha = alpha),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f
                    )
                    y += stepY
                    idx++
                }
            }

            // Top & bottom machined chamfer contours
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(chamferHi.copy(alpha = chamferHi.alpha * 0.4f), Color.Transparent),
                    startY = 0f,
                    endY = 26.dp.toPx()
                ),
                size = Size(w, 26.dp.toPx())
            )
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, chamferLo.copy(alpha = 0.45f)),
                    startY = h - 34.dp.toPx(),
                    endY = h
                ),
                topLeft = Offset(0f, h - 34.dp.toPx()),
                size = Size(w, 34.dp.toPx())
            )

            // Precision outer anodized rim hairline
            val rimPad = 6.dp.toPx()
            drawRoundRect(
                color = chamferHi.copy(alpha = chamferHi.alpha * 0.35f),
                topLeft = Offset(rimPad, rimPad),
                size = Size(w - rimPad * 2, h - rimPad * 2),
                cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        // Main Cover Screen layout (clean full-frame fit with zero floating gear or bottom button clutter)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 18.dp, bottom = 20.dp, start = 18.dp, end = 18.dp)
        ) {
            val wheelDiameter: Dp = min(262.dp, min(maxWidth - 28.dp, maxHeight * 0.46f))
                .coerceIn(180.dp, 266.dp)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Classic Recessed LCD Screen
                IpodLcdBezel(
                    finish = finish,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 205.dp, max = 335.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        IpodLcdHeaderBar(
                            title = currentScreen.headerTitle,
                            isPlaying = state.isPlaying,
                            hasTrack = state.hasActiveTrack,
                            isScrubMode = currentScreen == IpodScreen.NOW_PLAYING && isScrubMode,
                            isVolumeMode = currentScreen == IpodScreen.NOW_PLAYING && showVolumeOverlay && !isScrubMode,
                            batteryStatus = state.batteryStatus
                        )

                        AnimatedContent(
                            targetState = currentScreen,
                            modifier = Modifier.weight(1f),
                            transitionSpec = {
                                val movingBack = targetState == IpodScreen.MENU && initialState != IpodScreen.MENU
                                if (movingBack) {
                                    (slideInHorizontally(tween(260)) { -it } + fadeIn(tween(220))) togetherWith
                                        (slideOutHorizontally(tween(260)) { it } + fadeOut(tween(180)))
                                } else {
                                    (slideInHorizontally(tween(260)) { it } + fadeIn(tween(220))) togetherWith
                                        (slideOutHorizontally(tween(260)) { -it / 3 } + fadeOut(tween(180)))
                                }
                            },
                            label = "ipodLcdNavigation"
                        ) { screen ->
                            when (screen) {
                                IpodScreen.MENU -> {
                                    IpodMenuScreen(
                                        items = menuItems,
                                        selectedIndex = menuSelectedIndex,
                                        finish = finish,
                                        artworkBitmap = artworkBitmap,
                                        palette = state.albumPalette,
                                        currentTrack = state.currentTrack,
                                        onItemTap = { idx ->
                                            controller.haptics.mechanicalClick(hapticsOn, view)
                                            menuSelectedIndex = idx
                                            onMenuSelect(idx)
                                        }
                                    )
                                }
                                IpodScreen.NOW_PLAYING -> {
                                    IpodNowPlayingScreen(
                                        state = state,
                                        artworkBitmap = artworkBitmap,
                                        isScrubMode = isScrubMode,
                                        scrubRatio = scrubRatio,
                                        showVolumeOverlay = showVolumeOverlay,
                                        displayVolume = localVolume
                                    )
                                }
                                IpodScreen.LYRICS -> {
                                    IpodLyricsScreen(
                                        lyrics = state.currentLyrics,
                                        activeIndex = state.activeLyricIndex,
                                        selectedIndex = lyricsSelectedIndex,
                                        isFetching = state.isFetchingLyrics,
                                        onLineTap = { idx, line ->
                                            controller.haptics.mechanicalClick(hapticsOn, view)
                                            lyricsSelectedIndex = idx
                                            lyricsManualScrollUntilMs = 0L
                                            controller.seekTo(line.timestamp)
                                        }
                                    )
                                }
                                IpodScreen.UP_NEXT -> {
                                    IpodUpNextScreen(
                                        tracks = upcomingTracks,
                                        selectedIndex = upNextSelectedIndex,
                                        onTrackTap = { idx, track ->
                                            controller.haptics.mechanicalClick(hapticsOn, view)
                                            upNextSelectedIndex = idx
                                            controller.selectTrack(track.id)
                                            currentScreen = IpodScreen.NOW_PLAYING
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 2. Iconic Circular Click Wheel with 10° Mechanical Ticks & Hold-Center-for-Settings!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    IpodClickWheel(
                        diameter = wheelDiameter,
                        finish = finish,
                        hapticsEnabled = hapticsOn,
                        onPressDownHaptic = { controller.haptics.buttonReleaseTick(hapticsOn, view) },
                        onTickHaptic = { controller.haptics.clickWheelTick(hapticsOn, view) },
                        onClickHaptic = { controller.haptics.mechanicalClick(hapticsOn, view) },
                        onCenterLongPress = {
                            controller.haptics.settingsLongPress(hapticsOn, view)
                            controller.openSettings()
                        },
                        onWheelTick = onWheelTick,
                        onSpinEnded = onSpinEnded,
                        onZoneClick = onZoneClick
                    )
                }
            }
        }
    }
}

@Composable
private fun IpodLcdBezel(
    finish: IpodFinish,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bezelOuterColor = if (finish == IpodFinish.CLASSIC_SILVER) {
        Color(0xFF8C929D)
    } else {
        Color(0xFF07080A)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(14.dp),
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A0C0F))
            .border(1.5.dp, bezelOuterColor.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
            .padding(5.dp)
    ) {
        // Backlit glass LCD surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(9.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFFFAFBFD), Color(0xFFF0F4F9))
                    )
                )
                .border(0.8.dp, Color(0xFF313844), RoundedCornerShape(9.dp))
        ) {
            content()

            // Subtle diagonal recessed LCD glass gloss overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val glossPath = Path().apply {
                    moveTo(0f, 0f)
                    lineTo(size.width * 0.62f, 0f)
                    lineTo(size.width * 0.24f, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(
                    path = glossPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.03f),
                            Color.Transparent
                        ),
                        start = Offset(0f, 0f),
                        end = Offset(size.width * 0.5f, size.height * 0.7f)
                    )
                )
                // Inner recessed top bezel shadow
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.12f), Color.Transparent),
                        startY = 0f,
                        endY = 5.dp.toPx()
                    ),
                    size = Size(size.width, 5.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun IpodLcdHeaderBar(
    title: String,
    isPlaying: Boolean,
    hasTrack: Boolean,
    isScrubMode: Boolean,
    isVolumeMode: Boolean,
    batteryStatus: BatteryStatus
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(25.dp)
                .background(LcdHeaderBrush)
                .padding(horizontal = 8.dp)
        ) {
            // Left: Play triangle / Pause bars + active wheel mode pill
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Canvas(modifier = Modifier.size(width = 10.dp, height = 11.dp)) {
                    if (isPlaying && hasTrack) {
                        val tri = Path().apply {
                            moveTo(1.dp.toPx(), 1.dp.toPx())
                            lineTo(size.width - 1.dp.toPx(), size.height / 2f)
                            lineTo(1.dp.toPx(), size.height - 1.dp.toPx())
                            close()
                        }
                        drawPath(tri, color = Color(0xFF1D6FE0))
                    } else {
                        val barW = 2.6.dp.toPx()
                        val barColor = if (hasTrack) Color(0xFF425066) else Color(0xFF939FAE)
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(1.dp.toPx(), 1.5.dp.toPx()),
                            size = Size(barW, size.height - 3.dp.toPx()),
                            cornerRadius = CornerRadius(1.dp.toPx())
                        )
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(size.width - barW - 1.dp.toPx(), 1.5.dp.toPx()),
                            size = Size(barW, size.height - 3.dp.toPx()),
                            cornerRadius = CornerRadius(1.dp.toPx())
                        )
                    }
                }

                if (isScrubMode || isVolumeMode) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isScrubMode) Color(0xFF1C73E3) else Color(0xFF4A586B))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (isScrubMode) "SCRUB" else "VOL",
                            color = Color.White,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            lineHeight = 8.sp
                        )
                    }
                }
            }

            // Center: Classic bold title
            Text(
                text = title,
                color = Color(0xFF1A2029),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center)
            )

            // Right: Live green segmented classic iPod battery indicator
            ClassicBatteryIcon(
                batteryStatus = batteryStatus,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        // Crisp header bottom hairline
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xFFA6B1BF))
        )
    }
}

@Composable
private fun ClassicBatteryIcon(
    batteryStatus: BatteryStatus,
    modifier: Modifier = Modifier
) {
    val pct = batteryStatus.percentage.coerceIn(0, 100)
    val isCharging = !batteryStatus.isOnBattery

    Canvas(modifier = modifier.size(width = 25.dp, height = 11.dp)) {
        val bodyW = size.width - 2.6.dp.toPx()
        val bodyH = size.height
        val strokeW = 1.dp.toPx()

        // Outer metallic shell
        drawRoundRect(
            color = Color(0xFF5A6573),
            topLeft = Offset(0f, 0f),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(2.dp.toPx()),
            style = Stroke(width = strokeW)
        )
        // Inner white cavity
        drawRoundRect(
            color = Color(0xFFF6F9FC),
            topLeft = Offset(strokeW, strokeW),
            size = Size(bodyW - strokeW * 2, bodyH - strokeW * 2),
            cornerRadius = CornerRadius(1.2.dp.toPx())
        )
        // Positive battery terminal nub
        drawRoundRect(
            color = Color(0xFF5A6573),
            topLeft = Offset(bodyW + 0.4.dp.toPx(), bodyH * 0.27f),
            size = Size(2.dp.toPx(), bodyH * 0.46f),
            cornerRadius = CornerRadius(1.dp.toPx())
        )

        // 4 classic segmented green bars
        val segments = 4
        val activeSegments = when {
            pct >= 80 -> 4
            pct >= 55 -> 3
            pct >= 28 -> 2
            pct >= 6 -> 1
            else -> 0
        }
        val innerPad = 2.dp.toPx()
        val gap = 1.1.dp.toPx()
        val usableW = bodyW - innerPad * 2
        val segW = (usableW - gap * (segments - 1)) / segments
        val segH = bodyH - innerPad * 2

        val fillBrush = when {
            pct <= 20 && !isCharging -> Brush.verticalGradient(
                listOf(Color(0xFFFF7A7A), Color(0xFFD92626))
            )
            else -> Brush.verticalGradient(
                listOf(Color(0xFF8BE85E), Color(0xFF39B51F), Color(0xFF288B14))
            )
        }

        for (i in 0 until activeSegments) {
            val left = innerPad + i * (segW + gap)
            drawRoundRect(
                brush = fillBrush,
                topLeft = Offset(left, innerPad),
                size = Size(segW, segH),
                cornerRadius = CornerRadius(0.7.dp.toPx())
            )
        }

        // Subtle charging bolt overlay if plugged in
        if (isCharging) {
            val cx = bodyW * 0.5f
            val bolt = Path().apply {
                moveTo(cx + 1.2.dp.toPx(), 1.2.dp.toPx())
                lineTo(cx - 2.2.dp.toPx(), bodyH * 0.54f)
                lineTo(cx + 0.3.dp.toPx(), bodyH * 0.54f)
                lineTo(cx - 1.2.dp.toPx(), bodyH - 1.2.dp.toPx())
                lineTo(cx + 2.4.dp.toPx(), bodyH * 0.45f)
                lineTo(cx - 0.2.dp.toPx(), bodyH * 0.45f)
                close()
            }
            drawPath(bolt, color = Color(0xFF142910))
        }
    }
}

@Composable
private fun IpodMenuScreen(
    items: List<IpodMenuItem>,
    selectedIndex: Int,
    finish: IpodFinish,
    artworkBitmap: ImageBitmap?,
    palette: List<RGBColor>,
    currentTrack: Track?,
    onItemTap: (Int) -> Unit
) {
    // Subtle dynamic tilt shift as the user scrolls menu rows
    val animatedTiltY by animateFloatAsState(
        targetValue = -16f + (selectedIndex * 2.5f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "menuCoverTilt"
    )

    Row(modifier = Modifier.fillMaxSize()) {
        // Left 54%: Classic iPod menu list with glossy blue selection bar
        Column(
            modifier = Modifier
                .weight(0.54f)
                .fillMaxHeight()
                .background(Color(0xFFFDFEFF))
                .padding(vertical = 4.dp)
        ) {
            items.forEachIndexed { idx, item ->
                val isSelected = idx == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .then(
                            if (isSelected) {
                                Modifier.background(LcdSelectionBrush)
                            } else {
                                Modifier.background(Color.Transparent)
                            }
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onItemTap(idx) }
                        .padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.label,
                        color = if (isSelected) Color.White else Color(0xFF181E27),
                        fontSize = 12.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (item.trailingBadge != null) {
                        Text(
                            text = item.trailingBadge,
                            color = if (isSelected) Color.White.copy(alpha = 0.88f) else Color(0xFF7B8697),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(end = 2.dp)
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = if (isSelected) Color.White else Color(0xFF9AA5B5),
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (!isSelected && idx < items.lastIndex && idx + 1 != selectedIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 9.dp)
                            .height(0.5.dp)
                            .background(Color(0xFFE3E8F0))
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Subtle classic footer hint
            Text(
                text = "Spin wheel · Click center",
                color = Color(0xFF8B96A6),
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }

        // Crisp vertical split-screen hairline
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .background(Color(0xFFC8D1DE))
        )

        // Right 46%: Animated tilted Album Cover preview + floor reflection
        Box(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFEDF1F7),
                            Color(0xFFE1E7F0),
                            Color(0xFFD5DCE7)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                TiltedAlbumArtWithReflection(
                    bitmap = artworkBitmap,
                    palette = palette,
                    artSize = 96.dp,
                    rotationY = animatedTiltY,
                    floorFadeColor = Color(0xFFD8DFE9)
                )

                Spacer(modifier = Modifier.height(6.dp))

                if (selectedIndex == 3) {
                    // Miniature hardware swatch pill when highlighting Finish
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.78f))
                            .border(0.7.dp, Color(0xFFBDC7D6), RoundedCornerShape(10.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(finish.swatchPrimary)
                                .border(1.5.dp, finish.swatchWheel, CircleShape)
                        )
                        Text(
                            text = finish.shortLabel,
                            color = Color(0xFF1F2733),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Text(
                        text = currentTrack?.title ?: "Aura iPod Classic",
                        color = Color(0xFF2B3442),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun IpodNowPlayingScreen(
    state: AuraUiState,
    artworkBitmap: ImageBitmap?,
    isScrubMode: Boolean,
    scrubRatio: Float,
    showVolumeOverlay: Boolean,
    displayVolume: Float
) {
    val track = state.currentTrack
    val totalTracks = state.tracks.size
    val trackNumber = if (totalTracks > 0 && state.currentIndex in state.tracks.indices) {
        state.currentIndex + 1
    } else 0

    val activeLyricText = remember(state.currentLyrics, state.activeLyricIndex) {
        state.activeLyricIndex?.let { idx -> state.currentLyrics.getOrNull(idx)?.text }
    }

    val effectiveDuration = max(1.0, state.duration)
    val progressRatio = if (isScrubMode) {
        scrubRatio
    } else {
        (state.currentTime / effectiveDuration).toFloat().coerceIn(0f, 1f)
    }
    val elapsedSec = if (isScrubMode) scrubRatio * effectiveDuration else state.currentTime
    val remainingSec = max(0.0, effectiveDuration - elapsedSec)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFCFDFF), Color(0xFFF1F5FA), Color(0xFFE7EDF5))
                )
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Upper split: Tilted 3D Cover Art on Left + Metadata & Lyric Ticker on Right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Tilted 3D Cover Art (rotationY = 14f) with subtle floor reflection
            Box(
                modifier = Modifier.padding(end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                TiltedAlbumArtWithReflection(
                    bitmap = artworkBitmap,
                    palette = state.albumPalette,
                    artSize = 104.dp,
                    rotationY = 14f,
                    floorFadeColor = Color(0xFFEDF2F8)
                )
            }

            // Right: Counter, Title, Artist, Album & Live 1-line Synced Lyric Ticker
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (totalTracks > 0) "$trackNumber of $totalTracks" else "Ready",
                    color = Color(0xFF6B7788),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = track?.title ?: "No Track Playing",
                    color = Color(0xFF0F151E),
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = track?.artist ?: state.activeAppDisplayName,
                    color = Color(0xFF3E4A5C),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (!track?.album.isNullOrBlank()) {
                    Text(
                        text = track?.album.orEmpty(),
                        color = Color(0xFF6F7B8C),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Subtle 1-line live synced lyric preview ticker
                if (!activeLyricText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    AnimatedContent(
                        targetState = activeLyricText,
                        transitionSpec = {
                            fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                        },
                        label = "ipodLyricTicker"
                    ) { line ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0x16257BE8))
                                .padding(horizontal = 6.dp, vertical = 2.5.dp)
                        ) {
                            Text(
                                text = "♪ $line",
                                color = Color(0xFF1A5DBB),
                                fontSize = 10.sp,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Bottom: Glossy Blue Progress Bar / Volume Bar / Diamond Scrub Bar
        val barMode = when {
            isScrubMode -> 2
            showVolumeOverlay -> 1
            else -> 0
        }

        AnimatedContent(
            targetState = barMode,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(140)) },
            label = "ipodBottomBar"
        ) { mode ->
            when (mode) {
                1 -> ClassicVolumeBar(volume = displayVolume)
                2 -> ClassicDiamondScrubBar(
                    ratio = progressRatio,
                    elapsedText = formatPlaybackTime(elapsedSec),
                    remainingText = "-${formatPlaybackTime(remainingSec)}"
                )
                else -> ClassicProgressBar(
                    ratio = progressRatio,
                    elapsedText = formatPlaybackTime(elapsedSec),
                    remainingText = "-${formatPlaybackTime(remainingSec)}"
                )
            }
        }
    }
}

@Composable
private fun ClassicProgressBar(
    ratio: Float,
    elapsedText: String,
    remainingText: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = elapsedText,
                color = Color(0xFF26303E),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(11.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFC9D2DF), Color(0xFFE7ECF3), Color(0xFFF5F8FC))
                        )
                    )
                    .border(0.7.dp, Color(0xFFA5B0C0), RoundedCornerShape(3.dp))
            ) {
                val fillFraction = ratio.coerceIn(0f, 1f)
                if (fillFraction > 0.002f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fillFraction)
                            .background(LcdProgressFillBrush)
                    ) {
                        // Top specular gloss highlight
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .background(Color.White.copy(alpha = 0.28f))
                        )
                    }
                }
            }

            Text(
                text = remainingText,
                color = Color(0xFF26303E),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun ClassicVolumeBar(volume: Float) {
    val clamped = volume.coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.VolumeDown,
            contentDescription = "Volume Down",
            tint = Color(0xFF394657),
            modifier = Modifier.size(16.dp)
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFFC5CFD9), Color(0xFFE6ECF3), Color(0xFFF6F9FC))
                    )
                )
                .border(0.8.dp, Color(0xFF9EAAC0), RoundedCornerShape(3.dp))
        ) {
            if (clamped > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(clamped)
                        .background(LcdProgressFillBrush)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.5.dp)
                            .background(Color.White.copy(alpha = 0.34f))
                    )
                }
            }
        }

        Icon(
            imageVector = Icons.Rounded.VolumeUp,
            contentDescription = "Volume Up",
            tint = Color(0xFF394657),
            modifier = Modifier.size(16.dp)
        )

        Text(
            text = "${(clamped * 100).toInt()}%",
            color = Color(0xFF1D6FE0),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(28.dp),
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun ClassicDiamondScrubBar(
    ratio: Float,
    elapsedText: String,
    remainingText: String
) {
    val clamped = ratio.coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = elapsedText,
            color = Color(0xFF165ECC),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(16.dp)
        ) {
            val trackH = 8.dp.toPx()
            val trackTop = (size.height - trackH) / 2f
            val corner = CornerRadius(2.5.dp.toPx())

            // Recessed silver trough
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFBCC6D4), Color(0xFFE7EDF5), Color(0xFFF6F9FC)),
                    startY = trackTop,
                    endY = trackTop + trackH
                ),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color(0xFF99A6B8),
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackH),
                cornerRadius = corner,
                style = Stroke(width = 0.8.dp.toPx())
            )

            val padX = 7.dp.toPx()
            val usableW = max(1f, size.width - padX * 2)
            val diamondX = padX + usableW * clamped
            val centerY = size.height / 2f

            // Subtle blue trail up to diamond
            if (diamondX > 2f) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF81CBFF), Color(0xFF2882EE)),
                        startY = trackTop,
                        endY = trackTop + trackH
                    ),
                    topLeft = Offset(0f, trackTop),
                    size = Size(diamondX.coerceAtMost(size.width), trackH),
                    cornerRadius = corner
                )
            }

            // Faceted classic iPod scrub diamond marker
            val halfW = 6.5.dp.toPx()
            val halfH = 7.dp.toPx()
            val diamond = Path().apply {
                moveTo(diamondX, centerY - halfH)
                lineTo(diamondX + halfW, centerY)
                lineTo(diamondX, centerY + halfH)
                lineTo(diamondX - halfW, centerY)
                close()
            }
            drawPath(
                path = diamond,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF9BD8FF), Color(0xFF1F7CEB), Color(0xFF0D4BB3)),
                    startY = centerY - halfH,
                    endY = centerY + halfH
                )
            )
            drawPath(
                path = diamond,
                color = Color(0xFF0A3A8C),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        Text(
            text = remainingText,
            color = Color(0xFF165ECC),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

@Composable
private fun IpodLyricsScreen(
    lyrics: List<LyricLine>,
    activeIndex: Int?,
    selectedIndex: Int,
    isFetching: Boolean,
    onLineTap: (Int, LyricLine) -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(selectedIndex, lyrics.size) {
        if (lyrics.isNotEmpty() && selectedIndex in lyrics.indices) {
            val target = (selectedIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    if (lyrics.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF9FBFE))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color(0xFF9AA6B8),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isFetching) "Fetching Synced Lyrics…" else "No Synced Lyrics",
                    color = Color(0xFF2C3645),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isFetching) "Checking offline vault & lyrics service" else "Play a song or import an .LRC file",
                    color = Color(0xFF7B8798),
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9FBFE)),
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        itemsIndexed(lyrics, key = { idx, line -> "${line.id}_$idx" }) { idx, line ->
            val isLiveActive = idx == activeIndex
            val isWheelSelected = idx == selectedIndex
            val isPast = activeIndex != null && idx < activeIndex

            val rowBg = when {
                isWheelSelected && isLiveActive -> LcdSelectionBrush
                isWheelSelected -> Brush.verticalGradient(
                    listOf(Color(0xFFE3F0FF), Color(0xFFCCE3FF))
                )
                isLiveActive -> Brush.verticalGradient(
                    listOf(Color(0xFFEDF5FF), Color(0xFFDCEBFF))
                )
                else -> null
            }

            val textColor = when {
                isWheelSelected && isLiveActive -> Color.White
                isLiveActive -> Color(0xFF1058C4)
                isWheelSelected -> Color(0xFF144DA8)
                isPast -> Color(0xFF8C97A7)
                else -> Color(0xFF293342)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .then(if (rowBg != null) Modifier.background(rowBg) else Modifier)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onLineTap(idx, line) }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                Text(
                    text = line.text,
                    color = textColor,
                    fontSize = if (isLiveActive) 12.5.sp else 11.5.sp,
                    fontWeight = if (isLiveActive || isWheelSelected) FontWeight.Bold else FontWeight.Medium,
                    lineHeight = 15.5.sp
                )
            }
        }
    }
}

@Composable
private fun IpodUpNextScreen(
    tracks: List<Track>,
    selectedIndex: Int,
    onTrackTap: (Int, Track) -> Unit
) {
    val listState = rememberLazyListState()

    LaunchedEffect(selectedIndex, tracks.size) {
        if (tracks.isNotEmpty() && selectedIndex in tracks.indices) {
            val target = (selectedIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    if (tracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF9FBFE))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color(0xFF9AA6B8),
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Up Next is Empty",
                    color = Color(0xFF2C3645),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Tracks played or imported appear here",
                    color = Color(0xFF7B8798),
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFDFEFF)),
        contentPadding = PaddingValues(vertical = 3.dp)
    ) {
        itemsIndexed(tracks, key = { idx, track -> "${track.id}_$idx" }) { idx, track ->
            val isSelected = idx == selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isSelected) Modifier.background(LcdSelectionBrush)
                        else Modifier.background(Color.Transparent)
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onTrackTap(idx, track) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = if (isSelected) Color.White else Color(0xFF171E28),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        color = if (isSelected) Color.White.copy(alpha = 0.85f) else Color(0xFF6B7789),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    text = formatPlaybackTime(track.duration),
                    color = if (isSelected) Color.White.copy(alpha = 0.9f) else Color(0xFF7A8698),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )

                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = if (isSelected) Color.White else Color(0xFFA2AEBF),
                    modifier = Modifier.size(15.dp)
                )
            }

            if (!isSelected && idx < tracks.lastIndex && idx + 1 != selectedIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .height(0.5.dp)
                        .background(Color(0xFFE5EAF2))
                )
            }
        }
    }
}

@Composable
private fun TiltedAlbumArtWithReflection(
    bitmap: ImageBitmap?,
    palette: List<RGBColor>,
    artSize: Dp,
    rotationY: Float,
    floorFadeColor: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer {
            this.rotationY = rotationY
            cameraDistance = 14f * density
        }
    ) {
        // Primary album artwork square
        AlbumArtTile(
            bitmap = bitmap,
            palette = palette,
            size = artSize,
            modifier = Modifier
                .shadow(6.dp, RoundedCornerShape(4.dp))
                .clip(RoundedCornerShape(4.dp))
                .border(0.8.dp, Color.Black.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
        )

        // Subtle mirrored floor reflection
        Box(
            modifier = Modifier
                .width(artSize)
                .height(20.dp)
                .padding(top = 1.dp)
                .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
        ) {
            Box(
                modifier = Modifier
                    .size(artSize)
                    .graphicsLayer {
                        scaleY = -1f
                        alpha = 0.32f
                    }
            ) {
                AlbumArtTile(
                    bitmap = bitmap,
                    palette = palette,
                    size = artSize
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                floorFadeColor.copy(alpha = 0.22f),
                                floorFadeColor.copy(alpha = 0.88f),
                                floorFadeColor
                            )
                        )
                    )
            )
        }
    }
}

@Composable
private fun AlbumArtTile(
    bitmap: ImageBitmap?,
    palette: List<RGBColor>,
    size: Dp,
    modifier: Modifier = Modifier
) {
    val c1 = palette.getOrNull(0)?.composeColor ?: Color(0xFF38BDF8)
    val c2 = palette.getOrNull(1)?.composeColor ?: Color(0xFF6366F1)
    val c3 = palette.getOrNull(2)?.composeColor ?: Color(0xFF1E293B)

    Box(
        modifier = modifier
            .size(size)
            .aspectRatio(1f)
            .background(
                Brush.linearGradient(colors = listOf(c1, c2, c3))
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Album Cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(size * 0.42f)
            )
        }
    }
}

@Composable
private fun IpodClickWheel(
    diameter: Dp,
    finish: IpodFinish,
    hapticsEnabled: Boolean,
    onPressDownHaptic: () -> Unit,
    onTickHaptic: () -> Unit,
    onClickHaptic: () -> Unit,
    onCenterLongPress: () -> Unit,
    onWheelTick: (Int) -> Unit,
    onSpinEnded: () -> Unit,
    onZoneClick: (WheelZone) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pressedZone by remember { mutableStateOf(WheelZone.NONE) }
    var isSpinning by remember { mutableStateOf(false) }

    // Always capture fresh callbacks without restarting pointerInput
    val latestOnPressDownHaptic by rememberUpdatedState(onPressDownHaptic)
    val latestOnTickHaptic by rememberUpdatedState(onTickHaptic)
    val latestOnClickHaptic by rememberUpdatedState(onClickHaptic)
    val latestOnCenterLongPress by rememberUpdatedState(onCenterLongPress)
    val latestOnWheelTick by rememberUpdatedState(onWheelTick)
    val latestOnSpinEnded by rememberUpdatedState(onSpinEnded)
    val latestOnZoneClick by rememberUpdatedState(onZoneClick)
    val latestHapticsEnabled by rememberUpdatedState(hapticsEnabled)

    val wheelTop by animateColorAsState(finish.wheelOuterTop, tween(380), label = "wheelTop")
    val wheelBottom by animateColorAsState(finish.wheelOuterBottom, tween(380), label = "wheelBottom")
    val wheelGroove by animateColorAsState(finish.wheelGroove, tween(380), label = "wheelGroove")
    val centerTop by animateColorAsState(finish.centerTop, tween(380), label = "centerTop")
    val centerBottom by animateColorAsState(finish.centerBottom, tween(380), label = "centerBottom")
    val centerRim by animateColorAsState(finish.centerRim, tween(380), label = "centerRim")
    val legendColor by animateColorAsState(finish.legendColor, tween(380), label = "legendColor")

    val centerButtonScale by animateFloatAsState(
        targetValue = if (pressedZone == WheelZone.CENTER) 0.945f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "centerBtnScale"
    )

    val ringTiltX by animateFloatAsState(
        targetValue = when (pressedZone) {
            WheelZone.TOP -> 4f
            WheelZone.BOTTOM -> -4f
            else -> 0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "ringTiltX"
    )
    val ringTiltY by animateFloatAsState(
        targetValue = when (pressedZone) {
            WheelZone.LEFT -> -4f
            WheelZone.RIGHT -> 4f
            else -> 0f
        },
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "ringTiltY"
    )

    Box(
        modifier = Modifier
            .size(diameter)
            .graphicsLayer {
                rotationX = ringTiltX
                rotationY = ringTiltY
                cameraDistance = 16f * density
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = minOf(cx, cy)
                    val centerR = outerR * 0.355f

                    val startDx = down.position.x - cx
                    val startDy = down.position.y - cy
                    val startDist = hypot(startDx, startDy)
                    if (startDist > outerR) return@awaitEachGesture

                    val startedInCenter = startDist <= centerR
                    val startZone = if (startedInCenter) {
                        WheelZone.CENTER
                    } else {
                        angleToCardinalZone(atan2(startDy, startDx) * (180f / PI.toFloat()))
                    }

                    down.consume()
                    pressedZone = startZone
                    if (latestHapticsEnabled) {
                        latestOnPressDownHaptic()
                    }

                    var lastAngleDeg = atan2(startDy, startDx) * (180f / PI.toFloat())
                    var accumulatedDeg = 0f
                    var totalMovePx = 0f
                    var hasSpun = false
                    var centerLongPressFired = false
                    var lastPos = down.position
                    val pointerId = down.id

                    // Hold down the Center Select Button (~460ms) to open Aura Settings!
                    var longPressJob: Job? = if (startedInCenter) {
                        scope.launch {
                            delay(460L)
                            if (pressedZone == WheelZone.CENTER) {
                                centerLongPressFired = true
                                pressedZone = WheelZone.NONE
                                latestOnCenterLongPress()
                            }
                        }
                    } else null

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break

                        if (!change.pressed) {
                            break
                        }

                        if (change.positionChanged()) {
                            change.consume()
                            val pos = change.position
                            val stepDist = hypot(pos.x - lastPos.x, pos.y - lastPos.y)
                            totalMovePx += stepDist
                            lastPos = pos

                            if (startedInCenter) {
                                if (!centerLongPressFired) {
                                    val distNow = hypot(pos.x - cx, pos.y - cy)
                                    val stillInCenter = distNow <= centerR * 1.45f
                                    pressedZone = if (stillInCenter) WheelZone.CENTER else WheelZone.NONE
                                    if (!stillInCenter) {
                                        longPressJob?.cancel()
                                    }
                                }
                            } else {
                                val dx = pos.x - cx
                                val dy = pos.y - cy
                                val curDist = hypot(dx, dy)
                                val curAngleDeg = atan2(dy, dx) * (180f / PI.toFloat())

                                if (totalMovePx > 10f && curDist > centerR * 0.52f) {
                                    if (!hasSpun) {
                                        hasSpun = true
                                        isSpinning = true
                                        pressedZone = WheelZone.NONE
                                        lastAngleDeg = curAngleDeg
                                    } else {
                                        var delta = curAngleDeg - lastAngleDeg
                                        while (delta > 180f) delta -= 360f
                                        while (delta <= -180f) delta += 360f

                                        // Guard against wild angle jumps near dead center; crisp 10° tick steps!
                                        if (abs(delta) < 85f) {
                                            accumulatedDeg += delta
                                            while (abs(accumulatedDeg) >= 10f) {
                                                val dir = if (accumulatedDeg > 0f) 1 else -1
                                                accumulatedDeg -= dir * 10f
                                                if (latestHapticsEnabled) {
                                                    latestOnTickHaptic()
                                                }
                                                latestOnWheelTick(dir)
                                            }
                                        }
                                        lastAngleDeg = curAngleDeg
                                    }
                                }
                            }
                        }
                    }

                    longPressJob?.cancel()
                    val finalZone = pressedZone
                    pressedZone = WheelZone.NONE

                    if (centerLongPressFired) {
                        // Already opened Aura Settings on hold — suppress short click!
                    } else if (hasSpun) {
                        isSpinning = false
                        latestOnSpinEnded()
                    } else if (finalZone != WheelZone.NONE) {
                        if (latestHapticsEnabled) {
                            latestOnClickHaptic()
                        }
                        latestOnZoneClick(finalZone)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Outer Click Wheel ring surface + recessed seam + cardinal press depression arcs
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer recessed groove shadow
            drawCircle(
                color = wheelGroove,
                radius = radius,
                center = center
            )

            // Main tactile matte Click Wheel ring
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(wheelTop, wheelBottom),
                    startY = 0f,
                    endY = size.height
                ),
                radius = radius - 1.5.dp.toPx(),
                center = center
            )

            // Subtle concentric radial touch-surface shading
            drawCircle(
                brush = Brush.radialGradient(
                    0.35f to Color.Black.copy(alpha = 0.08f),
                    0.55f to Color.Transparent,
                    0.92f to Color.White.copy(alpha = if (finish == IpodFinish.CLASSIC_SILVER) 0.14f else 0.05f),
                    1.0f to Color.Black.copy(alpha = 0.18f),
                    center = center,
                    radius = radius
                ),
                radius = radius - 1.5.dp.toPx(),
                center = center
            )

            // Subtle ring glow while actively spinning
            if (isSpinning) {
                drawCircle(
                    color = finish.pressTint.copy(alpha = finish.pressTint.alpha * 0.55f),
                    radius = radius - 12.dp.toPx(),
                    center = center,
                    style = Stroke(width = 22.dp.toPx())
                )
            }

            // Visual press depression wedge for the 4 outer click zones
            val activeArcStart = when (pressedZone) {
                WheelZone.TOP -> -135f
                WheelZone.RIGHT -> -45f
                WheelZone.BOTTOM -> 45f
                WheelZone.LEFT -> 135f
                else -> null
            }
            if (activeArcStart != null) {
                val strokeW = radius * 0.62f
                val arcInset = strokeW / 2f + 2.dp.toPx()
                drawArc(
                    color = finish.pressTint,
                    startAngle = activeArcStart,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = Size(size.width - arcInset * 2, size.height - arcInset * 2),
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                )
            }

            // Inner groove around concave center button
            drawCircle(
                color = wheelGroove.copy(alpha = 0.72f),
                radius = radius * 0.365f,
                center = center
            )
        }

        // Top Legend: MENU
        Text(
            text = "MENU",
            color = legendColor.copy(alpha = if (pressedZone == WheelZone.TOP) 1f else 0.90f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.4.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = diameter * 0.095f)
        )

        // Left Legend: Previous
        Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous Track",
            tint = legendColor.copy(alpha = if (pressedZone == WheelZone.LEFT) 1f else 0.90f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = diameter * 0.088f)
                .size(23.dp)
        )

        // Right Legend: Next
        Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = "Next Track",
            tint = legendColor.copy(alpha = if (pressedZone == WheelZone.RIGHT) 1f else 0.90f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = diameter * 0.088f)
                .size(23.dp)
        )

        // Bottom Legend: Classic iPod Play/Pause (▶ ❚❚)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = diameter * 0.090f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = legendColor.copy(alpha = if (pressedZone == WheelZone.BOTTOM) 1f else 0.90f),
                modifier = Modifier.size(18.dp)
            )
            Icon(
                imageVector = Icons.Rounded.Pause,
                contentDescription = "Pause",
                tint = legendColor.copy(alpha = if (pressedZone == WheelZone.BOTTOM) 1f else 0.90f),
                modifier = Modifier.size(16.dp)
            )
        }

        // Recessed Concave Center Select Button
        Box(
            modifier = Modifier
                .size(diameter * 0.352f)
                .graphicsLayer {
                    scaleX = centerButtonScale
                    scaleY = centerButtonScale
                }
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(centerTop, centerBottom)
                    )
                )
                .border(1.dp, centerRim.copy(alpha = 0.8f), CircleShape)
        ) {
            // Subtle concave dish inner shadow & bottom lip highlight
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = if (pressedZone == WheelZone.CENTER) 0.28f else 0.14f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.10f)
                        )
                    ),
                    radius = r,
                    center = c
                )
            }
        }
    }
}

private fun angleToCardinalZone(angleDeg: Float): WheelZone {
    return when {
        angleDeg in -135f..-45f -> WheelZone.TOP
        angleDeg in 45f..135f -> WheelZone.BOTTOM
        angleDeg in -45f..45f -> WheelZone.RIGHT
        else -> WheelZone.LEFT
    }
}
