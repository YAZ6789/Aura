package com.aura.foldmusic.ui.screens.decks

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraLogoBadge
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

// Industrial Walkman Chassis + Sleek Chromium CrO2 Graphite Tape Palette
private val ChassisTop = Color(0xFF20232A)
private val ChassisMid = Color(0xFF15181E)
private val ChassisBottom = Color(0xFF0E1015)
private val AmberLedOn = Color(0xFFFFA726)
private val RedLedOn = Color(0xFFFF3D3D)
private val PlayGreenLed = Color(0xFF34D399)
private val TeOrange = Color(0xFFFF6B1A)
private val PaperInk = Color(0xFF141820)
private val PaperSubInk = Color(0xFF4B5565)
private val TapeGraphiteDark = Color(0xFF0F1218)
private val TapeGraphiteMid = Color(0xFF1B212C)
private val TapeGraphiteHighlight = Color(0xFF343F52)

private data class CassettePalette(
    val code: String,
    val name: String,
    val shellTop: Color,
    val shellMid: Color,
    val shellBottom: Color,
    val shellBorder: Color,
    val labelTop: Color,
    val labelMid: Color,
    val labelBottom: Color,
    val labelBorder: Color,
    val stripe1: Color,
    val stripe2: Color,
    val stripe3: Color,
    val stripe4: Color,
    val primaryAccent: Color,
    val hubRimLight: Color,
    val hubRimDark: Color
)

private fun resolveCassettePalette(
    index: Int,
    albumPrimary: Color,
    albumSecondary: Color
): CassettePalette {
    val safeIdx = ((index % 5) + 5) % 5
    return when (safeIdx) {
        // 0: Crystal Cyan — vibrant translucent ice-cyan retro-modern cassette
        0 -> CassettePalette(
            code = "ICE-90",
            name = "Crystal Cyan",
            shellTop = Color(0xFF184A5E),
            shellMid = Color(0xFF0D2B3A),
            shellBottom = Color(0xFF143C4F),
            shellBorder = Color(0xFF67E8F9),
            labelTop = Color(0xFFF6FAFD),
            labelMid = Color(0xFFEDF4FA),
            labelBottom = Color(0xFFE1ECF5),
            labelBorder = Color(0xFFB5CCE0),
            stripe1 = Color(0xFF0F172A),
            stripe2 = Color(0xFF06B6D4),
            stripe3 = Color(0xFF3B82F6),
            stripe4 = Color(0xFF67E8F9),
            primaryAccent = Color(0xFF22D3EE),
            hubRimLight = Color(0xFFF5FAFF),
            hubRimDark = Color(0xFFCDE2F2)
        )
        // 1: Walkman Cobalt — iconic translucent sapphire blue + Sports yellow stripes
        1 -> CassettePalette(
            code = "SPORTS-90",
            name = "Walkman Cobalt",
            shellTop = Color(0xFF1D3A7A),
            shellMid = Color(0xFF10204A),
            shellBottom = Color(0xFF172F66),
            shellBorder = Color(0xFF93C5FD),
            labelTop = Color(0xFFFAFBFD),
            labelMid = Color(0xFFF1F4F9),
            labelBottom = Color(0xFFE5EAF3),
            labelBorder = Color(0xFFBAC6DC),
            stripe1 = Color(0xFF1E3A8A),
            stripe2 = Color(0xFFFACC15),
            stripe3 = Color(0xFF2563EB),
            stripe4 = Color(0xFF38BDF8),
            primaryAccent = Color(0xFFFACC15),
            hubRimLight = Color(0xFFFFFBEB),
            hubRimDark = Color(0xFFE5E7EB)
        )
        // 2: TE Tangerine — frosted smoke shell + vivid Teenage Engineering orange
        2 -> CassettePalette(
            code = "OP-90",
            name = "TE Tangerine",
            shellTop = Color(0xFF2E3440),
            shellMid = Color(0xFF1B1F27),
            shellBottom = Color(0xFF262B36),
            shellBorder = Color(0xFFFF9A5C),
            labelTop = Color(0xFFFAF8F5),
            labelMid = Color(0xFFF3EFE8),
            labelBottom = Color(0xFFE9E3D8),
            labelBorder = Color(0xFFD0C7B8),
            stripe1 = Color(0xFF181A20),
            stripe2 = Color(0xFFFF6B1A),
            stripe3 = Color(0xFFEF4444),
            stripe4 = Color(0xFFF59E0B),
            primaryAccent = Color(0xFFFF6B1A),
            hubRimLight = Color(0xFFF8FAFC),
            hubRimDark = Color(0xFFD5DAE2)
        )
        // 3: Sakura Neon — vibrant translucent magenta-violet shell + pink/cyan stripes
        3 -> CassettePalette(
            code = "POP-90",
            name = "Sakura Neon",
            shellTop = Color(0xFF561D4C),
            shellMid = Color(0xFF2E0F2C),
            shellBottom = Color(0xFF471841),
            shellBorder = Color(0xFFF9A8D4),
            labelTop = Color(0xFFFFF7FB),
            labelMid = Color(0xFFFCEEF6),
            labelBottom = Color(0xFFF5E1EE),
            labelBorder = Color(0xFFE2BDD4),
            stripe1 = Color(0xFF2E1065),
            stripe2 = Color(0xFFF43F8E),
            stripe3 = Color(0xFFA855F7),
            stripe4 = Color(0xFF22D3EE),
            primaryAccent = Color(0xFFF472B6),
            hubRimLight = Color(0xFFFFF5FA),
            hubRimDark = Color(0xFFF1D4E5)
        )
        // 4: Album Sync — translucent shell dynamically infused with live album artwork colors!
        else -> {
            val sTop = Color(
                red = (albumPrimary.red * 0.36f + 0.09f).coerceIn(0f, 1f),
                green = (albumPrimary.green * 0.36f + 0.10f).coerceIn(0f, 1f),
                blue = (albumPrimary.blue * 0.36f + 0.13f).coerceIn(0f, 1f),
                alpha = 1f
            )
            val sMid = Color(
                red = (albumPrimary.red * 0.20f + 0.05f).coerceIn(0f, 1f),
                green = (albumPrimary.green * 0.20f + 0.06f).coerceIn(0f, 1f),
                blue = (albumPrimary.blue * 0.20f + 0.08f).coerceIn(0f, 1f),
                alpha = 1f
            )
            val sBot = Color(
                red = (albumSecondary.red * 0.30f + 0.08f).coerceIn(0f, 1f),
                green = (albumSecondary.green * 0.30f + 0.09f).coerceIn(0f, 1f),
                blue = (albumSecondary.blue * 0.30f + 0.12f).coerceIn(0f, 1f),
                alpha = 1f
            )
            CassettePalette(
                code = "SYNC-90",
                name = "Album Sync",
                shellTop = sTop,
                shellMid = sMid,
                shellBottom = sBot,
                shellBorder = albumPrimary,
                labelTop = Color(0xFFF8FAFC),
                labelMid = Color(0xFFF1F5F9),
                labelBottom = Color(0xFFE6ECF3),
                labelBorder = Color(0xFFC2CEDC),
                stripe1 = Color(0xFF111827),
                stripe2 = albumPrimary,
                stripe3 = albumSecondary,
                stripe4 = Color(0xFF38BDF8),
                primaryAccent = albumPrimary,
                hubRimLight = Color(0xFFF8FAFC),
                hubRimDark = Color(0xFFD5DCE5)
            )
        }
    }
}

/**
 * Retro Cassette Walkman Tape Deck (Sony WM-DD / Teenage Engineering meets Translucent Hi-Bias Tape)
 * Crafted for the tall Samsung Galaxy Z Fold 8 cover screen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CassetteTapeDeck(
    state: AuraUiState,
    controller: AuraController
) {
    val view = LocalView.current
    val hapticsOn = state.glowSettings.hapticControls
    val albumPrimary = state.activeGlowColors.firstOrNull()?.composeColor ?: Color(0xFF22D3EE)
    val albumSecondary = state.activeGlowColors.getOrNull(1)?.composeColor ?: Color(0xFF818CF8)

    val themeIndex = state.glowSettings.cassetteThemeIndex
    val targetPalette = remember(themeIndex, albumPrimary, albumSecondary) {
        resolveCassettePalette(themeIndex, albumPrimary, albumSecondary)
    }

    // Smoothly crossfade all shell & stripe colors when user taps the tape's color stripe!
    val animShellTop by animateColorAsState(targetPalette.shellTop, tween(340), label = "shellTop")
    val animShellMid by animateColorAsState(targetPalette.shellMid, tween(340), label = "shellMid")
    val animShellBottom by animateColorAsState(targetPalette.shellBottom, tween(340), label = "shellBottom")
    val animShellBorder by animateColorAsState(targetPalette.shellBorder, tween(340), label = "shellBorder")
    val animPrimaryAccent by animateColorAsState(targetPalette.primaryAccent, tween(340), label = "tapeAccent")
    val animStripe2 by animateColorAsState(targetPalette.stripe2, tween(340), label = "stripe2")
    val animStripe3 by animateColorAsState(targetPalette.stripe3, tween(340), label = "stripe3")
    val animStripe4 by animateColorAsState(targetPalette.stripe4, tween(340), label = "stripe4")

    val palette = targetPalette.copy(
        shellTop = animShellTop,
        shellMid = animShellMid,
        shellBottom = animShellBottom,
        shellBorder = animShellBorder,
        primaryAccent = animPrimaryAccent,
        stripe2 = animStripe2,
        stripe3 = animStripe3,
        stripe4 = animStripe4
    )

    val onCycleCassetteColor: () -> Unit = {
        controller.haptics.mechanicalClick(hapticsOn, view)
        controller.updateGlowSettings {
            it.copy(cassetteThemeIndex = (it.cassetteThemeIndex + 1) % 5)
        }
    }

    var isSideB by remember { mutableStateOf(false) }
    var dolbyNrEnabled by remember { mutableStateOf(true) }
    var isManualScrubbing by remember { mutableStateOf(false) }
    var scrubDirection by remember { mutableIntStateOf(0) } // -1 rewind, 0 idle, +1 forward

    val progress = remember(state.currentTime, state.duration) {
        if (state.duration > 0.0) (state.currentTime / state.duration).toFloat().coerceIn(0f, 1f) else 0.18f
    }
    val latestProgress by rememberUpdatedState(progress)
    val latestManualScrubbing by rememberUpdatedState(isManualScrubbing)

    // Continuous physics-accurate twin reel angles (never snap back on pause!)
    var leftReelAngleDeg by remember { mutableFloatStateOf(12f) }
    var rightReelAngleDeg by remember { mutableFloatStateOf(48f) }

    LaunchedEffect(state.isPlaying) {
        if (!state.isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L && !latestManualScrubbing) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val p = latestProgress
                    // Smaller tape pack rotates faster to maintain constant linear tape velocity
                    val leftRadiusNorm = sqrt(0.24f + (1f - p) * 0.76f)
                    val rightRadiusNorm = sqrt(0.24f + p * 0.76f)
                    val baseDegPerSec = 78f
                    leftReelAngleDeg = (leftReelAngleDeg + dt * baseDegPerSec / leftRadiusNorm) % 360f
                    rightReelAngleDeg = (rightReelAngleDeg + dt * baseDegPerSec / rightRadiusNorm) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    // 3D Cassette Flip animation (Side A <-> Side B)
    val flipAngle by animateFloatAsState(
        targetValue = if (isSideB) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 170f),
        label = "cassette_flip_3d"
    )

    // Live Analog VU Needle Ballistic Springs (Left = Bass, Right = Overall Energy + Snare)
    val leftVuTarget = if (state.isPlaying) {
        (state.bassEnergy * 0.90f + state.beatPulse * 0.25f).coerceIn(0.06f, 1.04f)
    } else {
        0.02f
    }
    val rightVuTarget = if (state.isPlaying) {
        (state.audioEnergy * 0.76f + state.snareHit * 0.46f).coerceIn(0.06f, 1.04f)
    } else {
        0.02f
    }

    val leftVuNeedle by animateFloatAsState(
        targetValue = leftVuTarget,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 230f),
        label = "vu_left_needle"
    )
    val rightVuNeedle by animateFloatAsState(
        targetValue = rightVuTarget,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 245f),
        label = "vu_right_needle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ChassisTop, ChassisMid, ChassisBottom)))
    ) {
        // Brushed anodized aluminum chassis grain + machined corner screws
        BrushedMetalChassisBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 14.dp, bottom = 18.dp, start = 14.dp, end = 14.dp)
        ) {
            // 1. WALKMAN FACEPLATE HEADER: LEDs + Brand Engraving + Mechanical Rolling Tape Counter
            //    (Hold down header/counter for Aura Settings!)
            WalkmanHeaderStrip(
                isPlaying = state.isPlaying,
                dolbyNrEnabled = dolbyNrEnabled,
                currentTimeSeconds = state.currentTime,
                isSideB = isSideB,
                accentColor = palette.primaryAccent,
                onToggleDolby = {
                    controller.haptics.mechanicalClick(hapticsOn, view)
                    dolbyNrEnabled = !dolbyNrEnabled
                },
                onLongPressSettings = {
                    controller.haptics.settingsLongPress(hapticsOn, view)
                    controller.openSettings()
                }
            )

            Spacer(Modifier.height(8.dp))

            // 2. TWIN ILLUMINATED ANALOG VU NEEDLE METERS (L / R)
            TwinAnalogVuMeterBay(
                leftLevel = leftVuNeedle,
                rightLevel = rightVuNeedle,
                isPowered = state.isPlaying,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            )

            Spacer(Modifier.height(10.dp))

            // 3. RECESSED CASSETTE BAY + 3D FLIPPABLE SMOKED-ACRYLIC CASSETTE TAPE
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF0A0B0D), Color(0xFF121316), Color(0xFF09090B))
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.85f), Color.White.copy(alpha = 0.12f))
                        ),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                // Subtle cassette-well interior deck markings (visible briefly during 3D flip!)
                CassetteCompartmentWell(modifier = Modifier.fillMaxSize())

                val density = LocalDensity.current.density
                val midFlipSin = sin(flipAngle * PI / 180.0).toFloat().coerceIn(0f, 1f)
                val flipLiftScale = 1f - 0.055f * midFlipSin
                val showSideB = flipAngle > 90f

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .graphicsLayer {
                            rotationY = flipAngle
                            cameraDistance = 16f * density
                            scaleX = flipLiftScale
                            scaleY = flipLiftScale
                        }
                ) {
                    if (!showSideB) {
                        CassetteShellSideA(
                            state = state,
                            palette = palette,
                            progress = progress,
                            leftReelAngleDeg = leftReelAngleDeg,
                            rightReelAngleDeg = rightReelAngleDeg,
                            isManualScrubbing = isManualScrubbing,
                            scrubDirection = scrubDirection,
                            onCycleColorway = onCycleCassetteColor,
                            onScrubStart = {
                                isManualScrubbing = true
                                scrubDirection = 0
                                controller.haptics.buttonReleaseTick(hapticsOn, view)
                                controller.beginScrubbing()
                            },
                            onScrubDelta = { deltaSec, spinDeltaDeg, fireTick ->
                                leftReelAngleDeg = (leftReelAngleDeg + spinDeltaDeg) % 360f
                                rightReelAngleDeg = (rightReelAngleDeg + spinDeltaDeg) % 360f
                                scrubDirection = if (deltaSec >= 0.0) 1 else -1
                                if (fireTick) {
                                    controller.haptics.clickWheelTick(hapticsOn, view)
                                }
                                val live = controller.uiState.value
                                if (live.duration > 0.0) {
                                    val nextRatio = ((live.currentTime + deltaSec) / live.duration)
                                        .toFloat()
                                        .coerceIn(0f, 1f)
                                    controller.scrubPreview(nextRatio)
                                }
                            },
                            onScrubEnd = {
                                isManualScrubbing = false
                                scrubDirection = 0
                                controller.haptics.buttonReleaseTick(hapticsOn, view)
                                val live = controller.uiState.value
                                val ratio = if (live.duration > 0.0) {
                                    (live.currentTime / live.duration).toFloat().coerceIn(0f, 1f)
                                } else 0f
                                controller.endScrubbing(ratio)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationY = 180f }
                        ) {
                            CassetteShellSideB(
                                state = state,
                                palette = palette,
                                progress = progress,
                                isPlaying = state.isPlaying,
                                onCycleColorway = onCycleCassetteColor,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // 4. CHUNKY 3D PIANO-STYLE MECHANICAL DECK KEYS (REW | PLAY | PAUSE | FF | FLIP)
            MechanicalPianoKeyBed(
                isPlaying = state.isPlaying,
                isSideB = isSideB,
                accent = palette.primaryAccent,
                onKeyReleaseHaptic = { controller.haptics.buttonReleaseTick(hapticsOn, view) },
                onRewind = {
                    controller.haptics.heavyDeckKey(hapticsOn, view)
                    controller.previousTrack()
                },
                onPlay = {
                    controller.haptics.heavyDeckKey(hapticsOn, view)
                    if (!state.isPlaying) {
                        controller.togglePlayPause()
                    }
                },
                onPause = {
                    controller.haptics.heavyDeckKey(hapticsOn, view)
                    if (state.isPlaying) {
                        controller.togglePlayPause()
                    }
                },
                onFastForward = {
                    controller.haptics.heavyDeckKey(hapticsOn, view)
                    controller.nextTrack()
                },
                onFlip = {
                    controller.haptics.tapeFlipLatch(hapticsOn, view)
                    isSideB = !isSideB
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

// =========================================================================
// 1. BRUSHED METAL CHASSIS BACKDROP & FACEPLATE HEADER
// =========================================================================

@Composable
private fun BrushedMetalChassisBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        // Horizontal brushed anodized aluminum grain
        val lineCount = 110
        val stepY = size.height / lineCount
        for (i in 0 until lineCount) {
            val y = i * stepY
            val alpha = if (i % 3 == 0) 0.032f else if (i % 2 == 0) 0.016f else 0.008f
            drawLine(
                color = Color.White.copy(alpha = alpha),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
        }

        // Subtle metallic edge highlight along outer rails
        drawLine(
            color = Color.White.copy(alpha = 0.09f),
            start = Offset(1.5f, 0f),
            end = Offset(1.5f, size.height),
            strokeWidth = 2f
        )
        drawLine(
            color = Color.Black.copy(alpha = 0.45f),
            start = Offset(size.width - 1.5f, 0f),
            end = Offset(size.width - 1.5f, size.height),
            strokeWidth = 2f
        )

        // 4 Machined Chassis Corner Screws (positioned neatly inside deck housing margins)
        val screwInsetX = 12.dp.toPx()
        val topScrewY = 92.dp.toPx()
        val bottomScrewY = size.height - 96.dp.toPx()
        val screwR = 4.2.dp.toPx()
        drawPhilipsScrew(Offset(screwInsetX, topScrewY), screwR, angleDeg = 22f)
        drawPhilipsScrew(Offset(size.width - screwInsetX, topScrewY), screwR, angleDeg = 68f)
        drawPhilipsScrew(Offset(screwInsetX, bottomScrewY), screwR, angleDeg = 14f)
        drawPhilipsScrew(Offset(size.width - screwInsetX, bottomScrewY), screwR, angleDeg = 50f)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WalkmanHeaderStrip(
    isPlaying: Boolean,
    dolbyNrEnabled: Boolean,
    currentTimeSeconds: Double,
    isSideB: Boolean,
    accentColor: Color,
    onToggleDolby: () -> Unit,
    onLongPressSettings: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF1F2126), Color(0xFF15161A)))
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.55f))
                ),
                shape = RoundedCornerShape(12.dp)
            )
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = onLongPressSettings
            )
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        // Left: Walkman Model Silkscreen + Status LEDs
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "WM-DD9",
                    color = Color(0xFFE5E7EB),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.6.sp,
                    fontFamily = FontFamily.Monospace
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isSideB) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                        .border(
                            0.6.dp,
                            if (isSideB) accentColor.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f),
                            RoundedCornerShape(3.dp)
                        )
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (isSideB) "SIDE B" else "SIDE A",
                        color = if (isSideB) accentColor else Color(0xFFD1D5DB),
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HardwareLedIndicator(
                    label = "PLAY",
                    lit = isPlaying,
                    litColor = PlayGreenLed
                )
                HardwareLedIndicator(
                    label = "DOLBY NR",
                    lit = dolbyNrEnabled,
                    litColor = AmberLedOn,
                    modifier = Modifier.clickable(onClick = onToggleDolby)
                )
            }
        }

        // Right: Recessed Mechanical Rolling Digit Tape Counter (00:00)
        MechanicalRollingTapeCounter(seconds = currentTimeSeconds)
    }
}

@Composable
private fun HardwareLedIndicator(
    label: String,
    lit: Boolean,
    litColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(10.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                if (lit) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to litColor.copy(alpha = 0.85f),
                            0.55f to litColor.copy(alpha = 0.30f),
                            1.0f to Color.Transparent
                        ),
                        radius = size.minDimension * 0.75f,
                        center = c
                    )
                }
                // Dark recessed LED bezel
                drawCircle(color = Color(0xFF090A0C), radius = size.minDimension * 0.38f, center = c)
                // Jewel LED dome
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to if (lit) Color.White.copy(alpha = 0.92f) else Color(0xFF3F3F46),
                        0.45f to if (lit) litColor else Color(0xFF27272A),
                        1.0f to if (lit) litColor.copy(alpha = 0.65f) else Color(0xFF141417)
                    ),
                    radius = size.minDimension * 0.28f,
                    center = c
                )
            }
        }
        Text(
            text = label,
            color = if (lit) Color(0xFFE5E7EB) else Color(0xFF71717A),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun MechanicalRollingTapeCounter(seconds: Double) {
    val clamped = max(0, seconds.toInt())
    val mins = (clamped / 60) % 100
    val secs = clamped % 60
    val d0 = mins / 10
    val d1 = mins % 10
    val d2 = secs / 10
    val d3 = secs % 10

    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "TAPE COUNTER",
            color = Color(0xFF8E929B),
            fontSize = 7.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            fontFamily = FontFamily.Monospace
        )
        // Recessed mechanical drum housing
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF060608))
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.Black, Color.White.copy(alpha = 0.16f))
                    ),
                    shape = RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 5.dp, vertical = 3.dp)
        ) {
            RollingDigitWheel(digit = d0)
            RollingDigitWheel(digit = d1)
            Text(
                text = ":",
                color = Color(0xFFE2DDD3),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 1.dp)
            )
            RollingDigitWheel(digit = d2)
            RollingDigitWheel(digit = d3)
        }
    }
}

@Composable
private fun RollingDigitWheel(digit: Int) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(15.dp)
            .height(21.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFF0A0A0C),
                    0.22f to Color(0xFF1F2024),
                    0.50f to Color(0xFF282A30),
                    0.78f to Color(0xFF1B1C20),
                    1.0f to Color(0xFF070709)
                )
            )
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(3.dp))
    ) {
        AnimatedContent(
            targetState = digit,
            transitionSpec = {
                (slideInVertically(tween(180)) { -it } + fadeIn(tween(140))) togetherWith
                    (slideOutVertically(tween(180)) { it } + fadeOut(tween(120)))
            },
            label = "counter_wheel"
        ) { value ->
            Text(
                text = value.toString(),
                color = Color(0xFFF3EFE6),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

// =========================================================================
// 2. TWIN ILLUMINATED ANALOG VU NEEDLE METERS (L / R)
// =========================================================================

@Composable
private fun TwinAnalogVuMeterBay(
    leftLevel: Float,
    rightLevel: Float,
    isPowered: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val tickTextPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF231D15).toArgb()
            textSize = with(density) { 8.5.sp.toPx() }
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val redTextPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFFC81E1E).toArgb()
            textSize = with(density) { 8.5.sp.toPx() }
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }
    val vuStampPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF292118).toArgb()
            textSize = with(density) { 12.sp.toPx() }
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
    }
    val channelStampPaint = remember(density) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF5A4933).toArgb()
            textSize = with(density) { 8.sp.toPx() }
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A0B0D))
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.85f), Color.White.copy(alpha = 0.16f))
                ),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(6.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            SingleAnalogVuMeter(
                channelLabel = "CH-L",
                level = leftLevel,
                isPowered = isPowered,
                tickTextPaint = tickTextPaint,
                redTextPaint = redTextPaint,
                vuStampPaint = vuStampPaint,
                channelStampPaint = channelStampPaint,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            SingleAnalogVuMeter(
                channelLabel = "CH-R",
                level = rightLevel,
                isPowered = isPowered,
                tickTextPaint = tickTextPaint,
                redTextPaint = redTextPaint,
                vuStampPaint = vuStampPaint,
                channelStampPaint = channelStampPaint,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun SingleAnalogVuMeter(
    channelLabel: String,
    level: Float,
    isPowered: Boolean,
    tickTextPaint: Paint,
    redTextPaint: Paint,
    vuStampPaint: Paint,
    channelStampPaint: Paint,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .border(1.dp, Color(0xFF2B2823), RoundedCornerShape(9.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val clampedLevel = level.coerceIn(0f, 1.06f)

            // Warm backlit incandescent amber-ivory meter face
            val lampCenter = Offset(w * 0.5f, h * 0.88f)
            val faceColors = if (isPowered) {
                listOf(
                    Color(0xFFFFF8E1),
                    Color(0xFFF6DFAB),
                    Color(0xFFDCAE63)
                )
            } else {
                listOf(
                    Color(0xFFD9C7A3),
                    Color(0xFFC2AC82),
                    Color(0xFF9C845B)
                )
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = faceColors,
                    center = lampCenter,
                    radius = w * 0.92f
                )
            )

            // Subtle warm top hood shadow inside glass housing
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.28f),
                    0.22f to Color.Transparent,
                    0.85f to Color.Transparent,
                    1.0f to Color.Black.copy(alpha = 0.34f)
                )
            )

            // Pivot below the bottom edge for authentic sweeping galvanometer arc
            val pivot = Offset(w * 0.5f, h * 1.24f)
            val arcRadius = min(h * 0.92f, w * 0.54f)
            val startDeg = -43f // -20 dB
            val endDeg = 43f    // +3 dB
            val zeroDbNorm = 0.72f
            val zeroDbDeg = startDeg + (endDeg - startDeg) * zeroDbNorm

            // Scale base arc (black from -20 to 0 dB)
            drawArc(
                color = Color(0xFF261E16),
                startAngle = -90f + startDeg,
                sweepAngle = zeroDbDeg - startDeg,
                useCenter = false,
                topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Butt)
            )

            // Red peak zone arc (0 dB to +3 dB)
            drawArc(
                color = Color(0xFFD12020),
                startAngle = -90f + zeroDbDeg,
                sweepAngle = endDeg - zeroDbDeg,
                useCenter = false,
                topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
                size = Size(arcRadius * 2f, arcRadius * 2f),
                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Butt)
            )

            // Major & minor VU scale ticks
            val majorMarks = listOf(
                0.00f to "-20",
                0.24f to "-10",
                0.42f to "-7",
                0.56f to "-3",
                0.72f to "0",
                0.86f to "+1",
                1.00f to "+3"
            )
            val minorMarks = listOf(0.12f, 0.33f, 0.49f, 0.64f, 0.79f, 0.93f)

            minorMarks.forEach { norm ->
                val deg = startDeg + (endDeg - startDeg) * norm
                val rad = Math.toRadians((deg - 90f).toDouble())
                val isRed = norm > zeroDbNorm
                val inner = arcRadius - 3.dp.toPx()
                val outer = arcRadius + 3.5.dp.toPx()
                drawLine(
                    color = if (isRed) Color(0xFFD12020) else Color(0xFF33281E),
                    start = Offset(pivot.x + (cos(rad) * inner).toFloat(), pivot.y + (sin(rad) * inner).toFloat()),
                    end = Offset(pivot.x + (cos(rad) * outer).toFloat(), pivot.y + (sin(rad) * outer).toFloat()),
                    strokeWidth = 1.dp.toPx()
                )
            }

            majorMarks.forEach { (norm, label) ->
                val deg = startDeg + (endDeg - startDeg) * norm
                val rad = Math.toRadians((deg - 90f).toDouble())
                val isRed = norm >= zeroDbNorm
                val inner = arcRadius - 3.5.dp.toPx()
                val outer = arcRadius + 6.5.dp.toPx()
                drawLine(
                    color = if (isRed) Color(0xFFD12020) else Color(0xFF221A13),
                    start = Offset(pivot.x + (cos(rad) * inner).toFloat(), pivot.y + (sin(rad) * inner).toFloat()),
                    end = Offset(pivot.x + (cos(rad) * outer).toFloat(), pivot.y + (sin(rad) * outer).toFloat()),
                    strokeWidth = 1.6.dp.toPx()
                )
                // Draw selective clean labels so they never crowd on narrow cover screens
                if (label in listOf("-20", "-10", "-3", "0", "+3")) {
                    val labelR = arcRadius + 13.5.dp.toPx()
                    val lx = pivot.x + (cos(rad) * labelR).toFloat()
                    val ly = pivot.y + (sin(rad) * labelR).toFloat() + 3.dp.toPx()
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawText(
                            label,
                            lx,
                            ly,
                            if (isRed) redTextPaint else tickTextPaint
                        )
                    }
                }
            }

            // Classic "VU" & Channel Stamp
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawText("VU", w * 0.5f, h * 0.72f, vuStampPaint)
                canvas.nativeCanvas.drawText(channelLabel, 7.dp.toPx(), h - 7.dp.toPx(), channelStampPaint)
            }

            // Peak Overload micro-LED in top-right corner of meter face
            val isPeaking = isPowered && clampedLevel > 0.78f
            val peakCenter = Offset(w - 10.dp.toPx(), 10.dp.toPx())
            if (isPeaking) {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(RedLedOn.copy(alpha = 0.85f), Color.Transparent)
                    ),
                    radius = 7.5.dp.toPx(),
                    center = peakCenter
                )
            }
            drawCircle(
                color = if (isPeaking) RedLedOn else Color(0xFF5D2620),
                radius = 2.6.dp.toPx(),
                center = peakCenter
            )

            // Animated Moving-Coil Galvanometer Needle + Cast Shadow
            val needleDeg = startDeg + (endDeg - startDeg) * clampedLevel
            val needleRad = Math.toRadians((needleDeg - 90f).toDouble())
            val needleTipR = arcRadius + 4.dp.toPx()
            val tip = Offset(
                pivot.x + (cos(needleRad) * needleTipR).toFloat(),
                pivot.y + (sin(needleRad) * needleTipR).toFloat()
            )
            // Soft cast shadow on ivory face
            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = Offset(pivot.x + 2.dp.toPx(), pivot.y + 1.dp.toPx()),
                end = Offset(tip.x + 2.5.dp.toPx(), tip.y + 2.dp.toPx()),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Tapered dark-steel needle
            drawLine(
                color = Color(0xFF1A1614),
                start = pivot,
                end = tip,
                strokeWidth = 1.9.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Crimson tip highlight
            val redTipStart = Offset(
                pivot.x + (cos(needleRad) * (needleTipR - 14.dp.toPx())).toFloat(),
                pivot.y + (sin(needleRad) * (needleTipR - 14.dp.toPx())).toFloat()
            )
            drawLine(
                color = Color(0xFFDC2626),
                start = redTipStart,
                end = tip,
                strokeWidth = 2.1.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Bottom half-round black bakelite pivot cap
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFF3E3D42), Color(0xFF141417)),
                    center = Offset(w * 0.5f, h - 1.dp.toPx()),
                    radius = 16.dp.toPx()
                ),
                radius = 15.dp.toPx(),
                center = Offset(w * 0.5f, h + 4.dp.toPx())
            )

            // Curved glass specular highlight across upper-left
            val glarePath = Path().apply {
                moveTo(0f, 0f)
                lineTo(w * 0.72f, 0f)
                lineTo(w * 0.35f, h * 0.38f)
                lineTo(0f, h * 0.26f)
                close()
            }
            drawPath(
                path = glarePath,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.45f, h * 0.42f)
                )
            )
        }
    }
}

// =========================================================================
// 3. INTERACTIVE SMOKED-ACRYLIC CASSETTE TAPE (SIDE A & 3D FLIP SIDE B)
// =========================================================================

@Composable
private fun CassetteCompartmentWell(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        // Interior deck backing plate with subtle spindle sockets visible during flip
        val leftSpindle = Offset(size.width * 0.28f, size.height * 0.56f)
        val rightSpindle = Offset(size.width * 0.72f, size.height * 0.56f)
        val r = 22.dp.toPx()
        listOf(leftSpindle, rightSpindle).forEach { c ->
            drawCircle(color = Color.White.copy(alpha = 0.04f), radius = r, center = c, style = Stroke(1.5.dp.toPx()))
            drawCircle(color = Color.White.copy(alpha = 0.06f), radius = 7.dp.toPx(), center = c)
        }
    }
}

@Composable
private fun CassetteShellSideA(
    state: AuraUiState,
    palette: CassettePalette,
    progress: Float,
    leftReelAngleDeg: Float,
    rightReelAngleDeg: Float,
    isManualScrubbing: Boolean,
    scrubDirection: Int,
    onCycleColorway: () -> Unit,
    onScrubStart: () -> Unit,
    onScrubDelta: (deltaSec: Double, spinDeltaDeg: Float, fireTick: Boolean) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shellShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .shadow(18.dp, shellShape, ambientColor = palette.primaryAccent.copy(alpha = 0.25f), spotColor = Color.Black)
            .clip(shellShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.shellTop, palette.shellMid, palette.shellBottom)
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    listOf(palette.shellBorder.copy(alpha = 0.42f), palette.shellBorder.copy(alpha = 0.10f))
                ),
                shape = shellShape
            )
    ) {
        // Translucent polycarbonate internal molded ribs + specular glare + 4 corner Philips screws
        CassetteShellHardwareOverlay(
            tint = palette.shellBorder,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 13.dp, end = 13.dp, top = 12.dp, bottom = 0.dp)
        ) {
            // CRISP HI-BIAS PAPER LABEL WITH CLEVER ON-TAPE COLOR-STRIPE SWITCHER!
            VintagePaperCassetteLabel(
                state = state,
                palette = palette,
                onCycleColorway = onCycleColorway,
                modifier = Modifier.fillMaxWidth()
            )

            // CRYSTAL-CLEAR ACRYLIC TAPE WINDOW WITH OBSIDIAN CHROME TAPE & PENCIL-WIND SCRUBBING
            InteractiveTapeWindow(
                progress = progress,
                leftReelAngleDeg = leftReelAngleDeg,
                rightReelAngleDeg = rightReelAngleDeg,
                palette = palette,
                isManualScrubbing = isManualScrubbing,
                scrubDirection = scrubDirection,
                onScrubStart = onScrubStart,
                onScrubDelta = onScrubDelta,
                onScrubEnd = onScrubEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp)
            )

            // MOLDED BOTTOM TRAPEZOID TAPE-HEAD BRIDGE (Pinch Rollers + Capstans + Center Screw)
            TrapezoidTapeHeadBridge(
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(34.dp)
                    .align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun CassetteShellSideB(
    state: AuraUiState,
    palette: CassettePalette,
    progress: Float,
    isPlaying: Boolean,
    onCycleColorway: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shellShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .shadow(18.dp, shellShape, ambientColor = palette.primaryAccent.copy(alpha = 0.25f), spotColor = Color.Black)
            .clip(shellShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.shellTop, palette.shellMid, palette.shellBottom)
                )
            )
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    listOf(palette.shellBorder.copy(alpha = 0.42f), palette.shellBorder.copy(alpha = 0.10f))
                ),
                shape = shellShape
            )
    ) {
        CassetteShellHardwareOverlay(
            tint = palette.shellBorder,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 13.dp, end = 13.dp, top = 12.dp, bottom = 0.dp)
        ) {
            // LINED CASSETTE J-CARD NOTE PAPER WITH LIVE SYNCED LYRICS
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.verticalGradient(listOf(palette.labelTop, palette.labelBottom))
                    )
                    .border(1.dp, palette.labelBorder, RoundedCornerShape(10.dp))
            ) {
                // Ruled J-card notebook lines & vertical accent margin rule
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val lineSpacing = 22.dp.toPx()
                    var y = 36.dp.toPx()
                    while (y < size.height - 10.dp.toPx()) {
                        drawLine(
                            color = Color(0xFF6B8BAE).copy(alpha = 0.24f),
                            start = Offset(8.dp.toPx(), y),
                            end = Offset(size.width - 8.dp.toPx(), y),
                            strokeWidth = 1.dp.toPx()
                        )
                        y += lineSpacing
                    }
                    // Left J-card margin stripe synced to cassette colorway
                    drawLine(
                        color = palette.primaryAccent.copy(alpha = 0.55f),
                        start = Offset(18.dp.toPx(), 28.dp.toPx()),
                        end = Offset(18.dp.toPx(), size.height - 8.dp.toPx()),
                        strokeWidth = 1.4.dp.toPx()
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    // Side B J-Card Header (tap tape-code badge to cycle cassette shell color!)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onCycleColorway
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.primaryAccent)
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            ) {
                                Text(
                                    text = "SIDE B",
                                    color = Color(0xFF0A0C10),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.9.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                            Text(
                                text = "LYRICS · ${palette.code}",
                                color = PaperSubInk,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (isPlaying) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryAccent)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    Text(
                        text = buildString {
                            append(state.currentTrack?.title ?: "AURA MIXTAPE VOL. 1")
                            state.currentTrack?.artist?.takeIf { it.isNotBlank() }?.let {
                                append(" — ")
                                append(it)
                            }
                        },
                        color = PaperSubInk,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(start = 12.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    // Live Synced Lyrics Area
                    val activeIdx = state.activeLyricIndex
                    val prevLine = activeIdx?.takeIf { it > 0 }?.let { state.currentLyrics.getOrNull(it - 1)?.text }
                    val curLine = activeIdx?.let { state.currentLyrics.getOrNull(it)?.text }
                    val nextLine = activeIdx?.let { state.currentLyrics.getOrNull(it + 1)?.text }

                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(start = 12.dp, end = 4.dp)
                    ) {
                        if (curLine != null) {
                            AnimatedContent(
                                targetState = Triple(prevLine, curLine, nextLine),
                                transitionSpec = {
                                    (slideInVertically(tween(240)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                        (slideOutVertically(tween(200)) { -it / 3 } + fadeOut(tween(160)))
                                },
                                label = "side_b_lyrics"
                            ) { (prev, active, next) ->
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (!prev.isNullOrBlank()) {
                                        Text(
                                            text = prev,
                                            color = PaperSubInk.copy(alpha = 0.48f),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(palette.primaryAccent.copy(alpha = 0.18f))
                                            .padding(horizontal = 7.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = active,
                                            color = PaperInk,
                                            fontSize = 15.sp,
                                            lineHeight = 19.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!next.isNullOrBlank()) {
                                        Text(
                                            text = next,
                                            color = PaperSubInk.copy(alpha = 0.76f),
                                            fontSize = 12.5.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (state.isFetchingLyrics) "Scanning liner notes..." else "No synced lyrics on this tape",
                                    color = PaperInk,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontStyle = FontStyle.Italic
                                )
                                Text(
                                    text = state.currentTrack?.album?.takeIf { it.isNotBlank() }
                                        ?: "Play a track to display live lyrics on Side B.",
                                    color = PaperSubInk,
                                    fontSize = 11.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "BPM ${state.estimatedBPM.toInt()} · ${state.activeSource.title.uppercase()}",
                                    color = PaperSubInk.copy(alpha = 0.7f),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }

                    // Bottom Mini Progress Ribbon on Side B J-Card
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, top = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1F1B18).copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress.coerceAtLeast(0.03f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(palette.primaryAccent)
                            )
                        }
                        Text(
                            text = formatPlaybackTime(state.currentTime),
                            color = PaperSubInk,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Matching Molded Bottom Trapezoid Tape-Head Bridge
            TrapezoidTapeHeadBridge(
                palette = palette,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(34.dp)
                    .align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun CassetteShellHardwareOverlay(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        // Translucent crystal-polycarbonate internal reinforcement ribs & soft sheen
        val ribColor = tint.copy(alpha = 0.08f)
        drawRoundRect(
            color = ribColor,
            topLeft = Offset(7.dp.toPx(), 7.dp.toPx()),
            size = Size(size.width - 14.dp.toPx(), size.height - 14.dp.toPx()),
            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )
        // Diagonal translucent acrylic highlight sheen across upper shell
        val shellSheen = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width * 0.62f, 0f)
            lineTo(size.width * 0.24f, size.height * 0.45f)
            lineTo(0f, size.height * 0.30f)
            close()
        }
        drawPath(
            path = shellSheen,
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.11f), Color.Transparent),
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.45f, size.height * 0.40f)
            )
        )
        // Crisp specular rim across top edge
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, tint.copy(alpha = 0.32f), Color.Transparent)
            ),
            start = Offset(20.dp.toPx(), 1.5.dp.toPx()),
            end = Offset(size.width - 20.dp.toPx(), 1.5.dp.toPx()),
            strokeWidth = 1.6.dp.toPx()
        )

        // 4 Corner Tiny Silver Philips Screws (the 5th center screw is on the bottom bridge)
        val inset = 9.5.dp.toPx()
        val screwR = 3.7.dp.toPx()
        drawPhilipsScrew(Offset(inset, inset), screwR, angleDeg = 18f)
        drawPhilipsScrew(Offset(size.width - inset, inset), screwR, angleDeg = 72f)
        drawPhilipsScrew(Offset(inset, size.height - inset), screwR, angleDeg = 42f)
        drawPhilipsScrew(Offset(size.width - inset, size.height - inset), screwR, angleDeg = 12f)
    }
}

@Composable
private fun VintagePaperCassetteLabel(
    state: AuraUiState,
    palette: CassettePalette,
    onCycleColorway: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labelShape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(labelShape)
            .background(
                Brush.verticalGradient(listOf(palette.labelTop, palette.labelMid, palette.labelBottom))
            )
            .border(1.dp, palette.labelBorder, labelShape)
    ) {
        // CLEVER ON-TAPE COLOR SWITCHER: Tap the iconic racing-stripe bar or tape-type code to swap cassette shells!
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCycleColorway
                )
        ) {
            // Retro Multi-Band Racing Accent Stripes across top edge
            Row(modifier = Modifier.fillMaxWidth().height(7.dp)) {
                Box(Modifier.weight(1.1f).fillMaxHeight().background(palette.stripe1))
                Box(Modifier.weight(1.15f).fillMaxHeight().background(palette.stripe2))
                Box(Modifier.weight(0.95f).fillMaxHeight().background(palette.stripe3))
                Box(Modifier.weight(0.75f).fillMaxHeight().background(palette.stripe4))
            }

            // Top vintage tape spec micro-header with tactile color-dot switcher badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(palette.stripe1)
                            .padding(horizontal = 4.5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "A",
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = "SIDE A · ${palette.code}",
                        color = PaperInk,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                // Clever embedded cassette colorway pill (looks like an authentic tape-type badge!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PaperInk.copy(alpha = 0.08f))
                        .border(0.7.dp, PaperInk.copy(alpha = 0.16f), CircleShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(palette.stripe2))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(palette.stripe3))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(palette.stripe4))
                    Text(
                        text = palette.name.uppercase(),
                        color = PaperInk.copy(alpha = 0.85f),
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 7.dp)
        ) {

            // Printed Album Cover Thumbnail + Track Title & Artist
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF1C1917))
                        .border(1.dp, Color(0xFF1C1917).copy(alpha = 0.28f), RoundedCornerShape(6.dp))
                ) {
                    val bmp = state.currentArtwork
                    if (bmp != null && !bmp.isRecycled) {
                        Image(
                            bitmap = remember(bmp) { bmp.asImageBitmap() },
                            contentDescription = "Album Cover",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AuraLogoBadge(size = 46.dp)
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = state.currentTrack?.title ?: "AURA SA-90 MIXTAPE",
                        color = PaperInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    // Ruled vintage cassette index line
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.8.dp)
                            .background(PaperInk.copy(alpha = 0.16f))
                    )
                    Text(
                        text = state.currentTrack?.artist ?: "Drag reels to pencil-wind tape",
                        color = PaperSubInk,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun InteractiveTapeWindow(
    progress: Float,
    leftReelAngleDeg: Float,
    rightReelAngleDeg: Float,
    palette: CassettePalette,
    isManualScrubbing: Boolean,
    scrubDirection: Int,
    onScrubStart: () -> Unit,
    onScrubDelta: (deltaSec: Double, spinDeltaDeg: Float, fireTick: Boolean) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnStart by rememberUpdatedState(onScrubStart)
    val latestOnDelta by rememberUpdatedState(onScrubDelta)
    val latestOnEnd by rememberUpdatedState(onScrubEnd)

    var lastAngle by remember { mutableFloatStateOf(0f) }
    var activeReelIndex by remember { mutableIntStateOf(0) } // 0 = horizontal slide, 1 = left reel, 2 = right reel
    var ratchetAccum by remember { mutableFloatStateOf(0f) }
    var lastTickBucket by remember { mutableIntStateOf(0) }

    val windowShape = RoundedCornerShape(14.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(windowShape)
            .background(Color(0xFF070A0F))
            .border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.9f), palette.shellBorder.copy(alpha = 0.28f))
                ),
                shape = windowShape
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { startPos ->
                        val leftCenter = Offset(size.width * 0.255f, size.height * 0.50f)
                        val rightCenter = Offset(size.width * 0.745f, size.height * 0.50f)
                        val reelZoneR = size.height * 0.48f
                        val distL = hypot(startPos.x - leftCenter.x, startPos.y - leftCenter.y)
                        val distR = hypot(startPos.x - rightCenter.x, startPos.y - rightCenter.y)
                        activeReelIndex = when {
                            distL <= reelZoneR -> {
                                lastAngle = atan2(startPos.y - leftCenter.y, startPos.x - leftCenter.x)
                                1
                            }
                            distR <= reelZoneR -> {
                                lastAngle = atan2(startPos.y - rightCenter.y, startPos.x - rightCenter.x)
                                2
                            }
                            else -> 0
                        }
                        ratchetAccum = 0f
                        lastTickBucket = 0
                        latestOnStart()
                    },
                    onDragEnd = { latestOnEnd() },
                    onDragCancel = { latestOnEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val pos = change.position
                        val leftCenter = Offset(size.width * 0.255f, size.height * 0.50f)
                        val rightCenter = Offset(size.width * 0.745f, size.height * 0.50f)

                        var deltaSec = 0.0
                        var spinDeg = 0f

                        if (activeReelIndex == 1 || activeReelIndex == 2) {
                            val pivot = if (activeReelIndex == 1) leftCenter else rightCenter
                            val dist = hypot(pos.x - pivot.x, pos.y - pivot.y)
                            if (dist > 8f) {
                                val angle = atan2(pos.y - pivot.y, pos.x - pivot.x)
                                var deltaRad = angle - lastAngle
                                if (deltaRad > PI) deltaRad -= (2.0 * PI).toFloat()
                                if (deltaRad < -PI) deltaRad += (2.0 * PI).toFloat()
                                lastAngle = angle
                                val deg = (deltaRad * 180f / PI.toFloat())
                                // Blend circular pencil-wind with fallback if user slides straight across
                                if (abs(deg) > 0.3f && abs(deg) < 55f) {
                                    spinDeg = deg
                                    deltaSec = (deg / 360.0) * 16.0
                                } else {
                                    spinDeg = dragAmount.x * 1.25f
                                    deltaSec = dragAmount.x * 0.16
                                }
                            } else {
                                spinDeg = dragAmount.x * 1.25f
                                deltaSec = dragAmount.x * 0.16
                            }
                        } else {
                            // Horizontal tape-window slide scrubbing
                            spinDeg = dragAmount.x * 1.45f
                            deltaSec = dragAmount.x * 0.20
                        }

                        ratchetAccum += spinDeg
                        // Crisp 9° tactile ratchet ticks while pencil-winding reels!
                        val bucket = (ratchetAccum / 9f).toInt()
                        val fireTick = bucket != lastTickBucket
                        if (fireTick) lastTickBucket = bucket

                        latestOnDelta(deltaSec, spinDeg, fireTick)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Recessed dark crystal-acrylic inner chamber gradient with subtle shell color glow
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(
                        Color(0xFF06080D),
                        palette.shellMid.copy(alpha = 0.55f),
                        Color(0xFF070A10)
                    )
                )
            )

            val leftCenter = Offset(w * 0.255f, h * 0.50f)
            val rightCenter = Offset(w * 0.745f, h * 0.50f)
            val maxSpoolR = (h * 0.44f).coerceAtMost(w * 0.23f)
            val minHubR = maxSpoolR * 0.43f

            // Area-preserving physical tape spool radius transfer (left supply -> right take-up)
            val minArea = minHubR * minHubR
            val maxArea = maxSpoolR * maxSpoolR
            val leftTapeR = sqrt(minArea + (1f - progress) * (maxArea - minArea))
            val rightTapeR = sqrt(minArea + progress * (maxArea - minArea))

            // Draw sleek dark chromium-graphite CrO2 magnetic tape packs (zero muddy brown!)
            drawTapePack(center = leftCenter, outerR = leftTapeR, hubR = minHubR, sheenTint = palette.primaryAccent)
            drawTapePack(center = rightCenter, outerR = rightTapeR, hubR = minHubR, sheenTint = palette.primaryAccent)

            // Bottom chrome guide rollers inside lower corners of tape window
            val leftGuide = Offset(w * 0.10f, h * 0.87f)
            val rightGuide = Offset(w * 0.90f, h * 0.87f)
            val guideR = 4.dp.toPx()

            // Taut glossy graphite CrO2 tape ribbon path from left spool -> left guide -> right guide -> right spool
            val tapePath = Path().apply {
                moveTo(leftCenter.x - leftTapeR * 0.65f, leftCenter.y + leftTapeR * 0.72f)
                lineTo(leftGuide.x, leftGuide.y)
                lineTo(rightGuide.x, rightGuide.y)
                lineTo(rightCenter.x + rightTapeR * 0.65f, rightCenter.y + rightTapeR * 0.72f)
            }
            drawPath(
                path = tapePath,
                color = Color(0xFF283140),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = tapePath,
                color = palette.primaryAccent.copy(alpha = 0.42f),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            )

            // Draw small guide roller pins
            listOf(leftGuide, rightGuide).forEach { g ->
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFE5E7EB), Color(0xFF52525B)), center = g, radius = guideR),
                    radius = guideR,
                    center = g
                )
            }

            // Twin 6-tooth crisp spinning reel hubs
            drawCassetteReelHub(
                center = leftCenter,
                hubR = minHubR,
                angleDeg = leftReelAngleDeg,
                rimLight = palette.hubRimLight,
                rimDark = palette.hubRimDark
            )
            drawCassetteReelHub(
                center = rightCenter,
                hubR = minHubR,
                angleDeg = rightReelAngleDeg,
                rimLight = palette.hubRimLight,
                rimDark = palette.hubRimDark
            )

            // Center acrylic bridge viewing window + silkscreened progress scale (0..50..100)
            val barW = w * 0.25f
            val barX = (w - barW) / 2f
            val barY = h * 0.50f

            // Fine white silkscreen scale ticks above progress gauge
            for (t in 0..8) {
                val tx = barX + barW * (t / 8f)
                val tickH = if (t % 4 == 0) 6.dp.toPx() else 3.5.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = if (t % 4 == 0) 0.44f else 0.22f),
                    start = Offset(tx, barY - 11.dp.toPx()),
                    end = Offset(tx, barY - 11.dp.toPx() + tickH),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Center tape travel bar
            drawRoundRect(
                color = Color.White.copy(alpha = 0.14f),
                topLeft = Offset(barX, barY),
                size = Size(barW, 5.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawRoundRect(
                color = if (isManualScrubbing) palette.stripe2 else palette.primaryAccent,
                topLeft = Offset(barX, barY),
                size = Size(barW * progress.coerceAtLeast(0.04f), 5.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )

            // Crystal-clear acrylic window diagonal glare reflection
            val glare = Path().apply {
                moveTo(w * 0.06f, 0f)
                lineTo(w * 0.36f, 0f)
                lineTo(w * 0.18f, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = glare,
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                    start = Offset(0f, 0f),
                    end = Offset(w * 0.30f, h)
                )
            )
        }

        // Live Pencil-Wind Scrubbing Badge
        if (isManualScrubbing) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.82f))
                    .border(0.8.dp, palette.primaryAccent.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (scrubDirection < 0) "◀◀ WINDING" else "WINDING ▶▶",
                    color = palette.primaryAccent,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

private fun DrawScope.drawTapePack(
    center: Offset,
    outerR: Float,
    hubR: Float,
    sheenTint: Color
) {
    // Sleek dark obsidian-graphite CrO2 magnetic tape spool with subtle cool metallic sheen
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to TapeGraphiteDark,
            0.62f to TapeGraphiteMid,
            0.88f to TapeGraphiteDark,
            1.0f to TapeGraphiteHighlight,
            center = center,
            radius = outerR.coerceAtLeast(1f)
        ),
        radius = outerR,
        center = center
    )
    // Subtle concentric wound tape layers with faint colorway specular glint
    val bandCount = 5
    val span = (outerR - hubR).coerceAtLeast(0f)
    if (span > 4f) {
        for (i in 1..bandCount) {
            val rr = hubR + span * (i / (bandCount + 0.5f))
            drawCircle(
                color = if (i % 2 == 0) sheenTint.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.045f),
                radius = rr,
                center = center,
                style = Stroke(width = 1f)
            )
        }
    }
}

private fun DrawScope.drawCassetteReelHub(
    center: Offset,
    hubR: Float,
    angleDeg: Float,
    rimLight: Color,
    rimDark: Color
) {
    // Molded crisp pearl-white reel hub rim
    drawCircle(
        brush = Brush.radialGradient(
            listOf(rimLight, rimDark),
            center = center,
            radius = hubR
        ),
        radius = hubR,
        center = center
    )
    // Inner recessed spindle cavity
    drawCircle(color = Color(0xFF0E1117), radius = hubR * 0.62f, center = center)

    // 6 crisp inward-pointing molded reel drive teeth
    for (tooth in 0 until 6) {
        val a = Math.toRadians((angleDeg + tooth * 60f).toDouble())
        val innerR = hubR * 0.40f
        val outerR = hubR * 0.72f
        drawLine(
            color = rimLight,
            start = Offset(center.x + (cos(a) * innerR).toFloat(), center.y + (sin(a) * innerR).toFloat()),
            end = Offset(center.x + (cos(a) * outerR).toFloat(), center.y + (sin(a) * outerR).toFloat()),
            strokeWidth = (hubR * 0.21f).coerceAtLeast(3.5f),
            cap = StrokeCap.Butt
        )
    }

    // Center drive spindle shaft glint
    drawCircle(
        color = Color(0xFF252A34),
        radius = hubR * 0.30f,
        center = center
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.20f),
        radius = hubR * 0.30f,
        center = center,
        style = Stroke(width = 1.dp.toPx())
    )
}

@Composable
private fun TrapezoidTapeHeadBridge(
    palette: CassettePalette,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val insetTop = w * 0.07f

        // Molded trapezoid tape-head bridge housing tinted to match translucent shell
        val trapPath = Path().apply {
            moveTo(insetTop, 0f)
            lineTo(w - insetTop, 0f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = trapPath,
            brush = Brush.verticalGradient(
                listOf(palette.shellMid.copy(alpha = 0.92f), Color(0xFF0B0D12))
            )
        )
        drawPath(
            path = trapPath,
            color = palette.shellBorder.copy(alpha = 0.25f),
            style = Stroke(width = 1.dp.toPx())
        )

        // Visible taut dark graphite CrO2 tape ribbon passing behind center magnetic read-head pad
        drawRect(
            color = TapeGraphiteHighlight,
            topLeft = Offset(w * 0.38f, h * 0.56f),
            size = Size(w * 0.24f, 4.5.dp.toPx())
        )
        // Brushed metallic pressure pad spring clip
        drawRoundRect(
            color = Color(0xFF94A3B8),
            topLeft = Offset(w * 0.455f, h * 0.52f),
            size = Size(w * 0.09f, 7.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        // 5th Tiny Silver Philips Center Screw right above pressure pad
        drawPhilipsScrew(Offset(w * 0.50f, h * 0.27f), radius = 3.3.dp.toPx(), angleDeg = 35f)

        // Outer alignment guide wells (dark precision circles)
        listOf(w * 0.17f, w * 0.83f).forEach { gx ->
            drawCircle(color = Color(0xFF060606), radius = 5.2.dp.toPx(), center = Offset(gx, h * 0.56f))
            drawCircle(
                color = Color.White.copy(alpha = 0.18f),
                radius = 5.2.dp.toPx(),
                center = Offset(gx, h * 0.56f),
                style = Stroke(0.9.dp.toPx())
            )
        }

        // Twin Chrome Pinch Rollers & Polished Steel Capstan Pins
        listOf(w * 0.31f, w * 0.69f).forEach { cx ->
            val center = Offset(cx, h * 0.60f)
            // Dark rubber pinch roller ring
            drawCircle(color = Color(0xFF1A1A1E), radius = 6.2.dp.toPx(), center = center)
            // Chrome metallic roller collar
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFF3F4F6), Color(0xFF9CA3AF), Color(0xFF3F3F46)),
                    center = Offset(center.x - 1.dp.toPx(), center.y - 1.dp.toPx()),
                    radius = 4.6.dp.toPx()
                ),
                radius = 4.2.dp.toPx(),
                center = center
            )
            // Capstan steel center pin
            drawCircle(color = Color(0xFF1F2024), radius = 1.6.dp.toPx(), center = center)
        }
    }
}

private fun DrawScope.drawPhilipsScrew(
    center: Offset,
    radius: Float,
    angleDeg: Float
) {
    // Dark countersunk screw recess
    drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = radius * 1.18f, center = center)
    // Brushed silver metallic screw head
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFE5E7EB), Color(0xFF9CA3AF), Color(0xFF52525B)),
            center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
            radius = radius * 1.3f
        ),
        radius = radius,
        center = center
    )
    // Cross Philips slot (+)
    val slotLen = radius * 0.62f
    listOf(angleDeg, angleDeg + 90f).forEach { deg ->
        val rad = Math.toRadians(deg.toDouble())
        val dx = (cos(rad) * slotLen).toFloat()
        val dy = (sin(rad) * slotLen).toFloat()
        drawLine(
            color = Color(0xFF27272A),
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = (radius * 0.32f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
    }
}

// =========================================================================
// 4. CHUNKY 3D PIANO-STYLE MECHANICAL DECK KEYS (REW | PLAY | PAUSE | FF | FLIP)
// =========================================================================

@Composable
private fun MechanicalPianoKeyBed(
    isPlaying: Boolean,
    isSideB: Boolean,
    accent: Color,
    onKeyReleaseHaptic: () -> Unit,
    onRewind: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onFastForward: () -> Unit,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Recessed aluminum mechanical key-bed housing
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF090A0C))
            .border(
                width = 1.2.dp,
                brush = Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.9f), Color.White.copy(alpha = 0.14f))
                ),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(6.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            PianoMechanicalKey(
                icon = Icons.Rounded.FastRewind,
                label = "REW",
                isLatched = false,
                indicatorColor = Color.Transparent,
                onReleaseHaptic = onKeyReleaseHaptic,
                modifier = Modifier.weight(1f),
                onClick = onRewind
            )
            PianoMechanicalKey(
                icon = Icons.Rounded.PlayArrow,
                label = "PLAY",
                isLatched = isPlaying,
                indicatorColor = PlayGreenLed,
                accentTint = if (isPlaying) PlayGreenLed else Color.White,
                onReleaseHaptic = onKeyReleaseHaptic,
                modifier = Modifier.weight(1.18f),
                onClick = onPlay
            )
            PianoMechanicalKey(
                icon = Icons.Rounded.Pause,
                label = "PAUSE",
                isLatched = false,
                indicatorColor = if (!isPlaying) AmberLedOn.copy(alpha = 0.65f) else Color.Transparent,
                onReleaseHaptic = onKeyReleaseHaptic,
                modifier = Modifier.weight(1f),
                onClick = onPause
            )
            PianoMechanicalKey(
                icon = Icons.Rounded.FastForward,
                label = "FF",
                isLatched = false,
                indicatorColor = Color.Transparent,
                onReleaseHaptic = onKeyReleaseHaptic,
                modifier = Modifier.weight(1f),
                onClick = onFastForward
            )
            PianoMechanicalKey(
                icon = Icons.Rounded.Eject,
                label = "FLIP",
                isLatched = isSideB,
                indicatorColor = accent,
                accentTint = accent,
                onReleaseHaptic = onKeyReleaseHaptic,
                modifier = Modifier.weight(1.04f),
                onClick = onFlip
            )
        }
    }
}

@Composable
private fun PianoMechanicalKey(
    icon: ImageVector,
    label: String,
    isLatched: Boolean,
    indicatorColor: Color,
    accentTint: Color = Color.White,
    onReleaseHaptic: () -> Unit = {},
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var wasPressed by remember { mutableStateOf(false) }
    LaunchedEffect(isPressed) {
        if (wasPressed && !isPressed) {
            onReleaseHaptic()
        }
        wasPressed = isPressed
    }
    val physicallyDepressed = isPressed || isLatched

    val keyTravelY by animateDpAsState(
        targetValue = if (physicallyDepressed) 4.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 540f),
        label = "piano_key_travel"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 560f),
        label = "piano_key_scale"
    )

    val keyShape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .height(68.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        // Fixed dark bottom mechanical key-skirt / shadow block
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 5.dp)
                .clip(keyShape)
                .background(Color(0xFF0E0F12))
                .border(0.8.dp, Color.Black.copy(alpha = 0.8f), keyShape)
        )

        // Movable 3D beveled brushed-metal piano keycap
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .height(63.dp)
                .offset(y = keyTravelY)
                .clip(keyShape)
                .background(
                    if (physicallyDepressed) {
                        Brush.verticalGradient(
                            listOf(Color(0xFF23252A), Color(0xFF1A1B1F), Color(0xFF151619))
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(Color(0xFF3E4149), Color(0xFF2C2E35), Color(0xFF222429))
                        )
                    }
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        if (physicallyDepressed) {
                            listOf(
                                if (isLatched) indicatorColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.12f),
                                Color.Black.copy(alpha = 0.65f)
                            )
                        } else {
                            listOf(Color.White.copy(alpha = 0.28f), Color.Black.copy(alpha = 0.55f))
                        }
                    ),
                    shape = keyShape
                )
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            // Embedded glowing status bar at top ridge of keycap
            Box(
                modifier = Modifier
                    .width(22.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(
                        if (indicatorColor != Color.Transparent) indicatorColor
                        else Color.White.copy(alpha = 0.10f)
                    )
            )

            // Crisp Transport Icon
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isLatched) accentTint else Color(0xFFF3F4F6),
                modifier = Modifier.size(22.dp)
            )

            // Engraved Monospace Key Legend + tactile micro-ridge
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = label,
                    color = if (isLatched) accentTint else Color(0xFFB4B7C0),
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                // Tactile Walkman keycap grip groove
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .height(1.2.dp)
                        .background(Color.White.copy(alpha = if (physicallyDepressed) 0.08f else 0.16f))
                )
            }
        }
    }
}
