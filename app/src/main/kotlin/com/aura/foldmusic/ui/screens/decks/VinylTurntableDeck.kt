package com.aura.foldmusic.ui.screens.decks

import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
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
import kotlin.math.sin

// -----------------------------------------------------------------------------
// Minimalist Sculptural Turntable Palette (Dieter Rams Braun / Bang & Olufsen)
// -----------------------------------------------------------------------------
private val PlinthTop = Color(0xFF1A1B1F)
private val PlinthMid = Color(0xFF121317)
private val PlinthBottom = Color(0xFF0A0B0E)
private val DeckSurfaceTop = Color(0xFF23252C)
private val DeckSurfaceBottom = Color(0xFF15171C)
private val WarmAmber = Color(0xFFFFA84C)
private val StylusGlow = Color(0xFFFF7A26)
private val InkPrimary = Color(0xFFF3F4F6)
private val InkMuted = Color(0xFF8B92A0)

// Normalized geometry inside the 4:3 sculptural turntable plinth board (width : height = 3 : 4 or 4 : 3)
// Platter centered cleanly to the left-center, articulated tonearm stick on the right
private const val PLATTER_CX = 0.435f
private const val PLATTER_CY = 0.515f
private const val PLATTER_RADIUS_FRAC = 0.405f
private const val VINYL_RATIO = 0.945f
private const val LABEL_RATIO = 0.39f

private const val PIVOT_X = 0.855f
private const val PIVOT_Y = 0.205f
private const val TONEARM_REST_DEG = -5.5f
private const val TONEARM_OUTER_GROOVE_DEG = 13.5f
private const val TONEARM_INNER_GROOVE_DEG = 30.5f

/**
 * Minimalist Sculptural Vinyl Record Player for the Galaxy Z Fold 8 Cover Screen:
 * - Clean, calm Bang & Olufsen / Dieter Rams industrial design (zero busy bottom buttons!)
 * - Crisp 4:3 proportioned turntable board centered seamlessly on the satin anodized plinth
 * - Physical tonearm ("the stick") interaction:
 *     * Swing the stick onto the record -> starts playing with a crisp needle-drop haptic
 *     * Lift/swing the stick off the record -> immediately stops playing with tactile click
 *     * Tap the stick or vinyl -> smoothly drops/lifts the needle
 *     * Circular drag on the vinyl -> live groove-by-groove tactile scrubbing
 * - Whisper-clean minimal track title, thin hairline progress, and subtle prev/next controls
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VinylTurntableDeck(
    state: AuraUiState,
    controller: AuraController
) {
    val view = LocalView.current
    val hapticsOn = state.glowSettings.hapticControls
    val accent = state.activeGlowColors.firstOrNull()?.composeColor ?: WarmAmber

    // Smooth direct-drive platter rotation physics
    var platterAngleDeg by remember { mutableFloatStateOf(0f) }
    var angularVelDegPerSec by remember { mutableFloatStateOf(0f) }
    var isScratching by remember { mutableStateOf(false) }

    // Interactive tonearm ("stick") drag state
    var tonearmDragOffsetDeg by remember { mutableFloatStateOf(0f) }
    var isDraggingTonearm by remember { mutableStateOf(false) }

    val latestIsPlaying by rememberUpdatedState(state.isPlaying)
    val latestIsScratching by rememberUpdatedState(isScratching)

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (!latestIsScratching) {
                        val targetVel = if (latestIsPlaying) 44f else 0f
                        val accel = if (targetVel > angularVelDegPerSec) 6.0f else 4.2f
                        angularVelDegPerSec += (targetVel - angularVelDegPerSec) * (accel * dt).coerceIn(0f, 1f)
                        if (abs(angularVelDegPerSec) < 0.08f && targetVel == 0f) angularVelDegPerSec = 0f
                        platterAngleDeg = (platterAngleDeg + angularVelDegPerSec * dt) % 360f
                    } else {
                        angularVelDegPerSec = 0f
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    val trackProgress = if (state.duration > 0.0) {
        (state.currentTime / state.duration).toFloat().coerceIn(0f, 1f)
    } else 0f

    val targetTonearmAngle = if (state.isPlaying) {
        TONEARM_OUTER_GROOVE_DEG + (TONEARM_INNER_GROOVE_DEG - TONEARM_OUTER_GROOVE_DEG) * trackProgress
    } else {
        TONEARM_REST_DEG
    }

    val animatedTonearmBase by animateFloatAsState(
        targetValue = targetTonearmAngle,
        animationSpec = spring(dampingRatio = 0.76f, stiffness = 195f),
        label = "minimal_tonearm_swing"
    )
    val renderedTonearmAngle = (animatedTonearmBase + tonearmDragOffsetDeg)
        .coerceIn(TONEARM_REST_DEG - 5f, TONEARM_INNER_GROOVE_DEG + 5f)

    val statusDotColor by animateColorAsState(
        targetValue = if (state.isPlaying) WarmAmber else Color(0xFF3E424D),
        animationSpec = tween(260),
        label = "turntable_power_dot"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(PlinthTop, PlinthMid, PlinthBottom))
            )
    ) {
        // Ultra-subtle satin anodized metallic micro-grain (calm, clean, zero clutter)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.045f), Color.Transparent),
                    center = Offset(size.width * 0.42f, size.height * 0.30f),
                    radius = size.width * 0.95f
                )
            )
            if (state.isPlaying) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(size.width * 0.45f, size.height * 0.42f),
                        radius = size.width * 0.72f
                    ),
                    radius = size.width * 0.72f,
                    center = Offset(size.width * 0.45f, size.height * 0.42f)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 18.dp, bottom = 22.dp, start = 18.dp, end = 18.dp)
        ) {
            // 1. Minimalist Engraved Top Wordmark (hold down to open Aura Settings!)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                        onLongClick = {
                            controller.haptics.settingsLongPress(hapticsOn, view)
                            controller.openSettings()
                        }
                    )
                    .padding(vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(statusDotColor)
                        .then(
                            if (state.isPlaying) {
                                Modifier.shadow(8.dp, CircleShape, ambientColor = WarmAmber, spotColor = WarmAmber)
                            } else Modifier
                        )
                )
                Text(
                    text = if (state.isPlaying) "TURNTABLE · PLAYING" else "TURNTABLE · STANDBY",
                    color = InkMuted.copy(alpha = 0.80f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.0.sp
                )
            }

            // 2. HERO SCULPTURAL 4:3 TURNTABLE PLINTH DECK (Vinyl Record + Interactive Tonearm Stick)
            BoxWithConstraints(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Clean 4:3 sculptural turntable board proportion that fits both narrow cover & 4:3 fold displays!
                val boardShape = RoundedCornerShape(28.dp)
                val maxBoardW = maxWidth
                val maxBoardH = maxHeight
                // Prefer a sleek 3:4 portrait board on tall cover screen or 4:3 landscape board when wider
                val targetRatio = if (maxBoardW > maxBoardH * 1.05f) 4f / 3f else 3f / 3.75f
                val boardW = min(maxBoardW, maxBoardH * targetRatio)
                val boardH = (boardW / targetRatio).coerceAtMost(maxBoardH)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(boardW)
                        .height(boardH)
                        .shadow(
                            elevation = 24.dp,
                            shape = boardShape,
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                        .clip(boardShape)
                        .background(
                            Brush.verticalGradient(listOf(DeckSurfaceTop, DeckSurfaceBottom))
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.16f),
                                    Color.White.copy(alpha = 0.04f)
                                )
                            ),
                            shape = boardShape
                        )
                ) {
                    val stageSize = min(boardW, boardH)
                    MinimalTurntableStage(
                        stageSize = stageSize,
                        state = state,
                        controller = controller,
                        view = view,
                        hapticsOn = hapticsOn,
                        accent = accent,
                        platterAngleDeg = platterAngleDeg,
                        renderedTonearmAngle = renderedTonearmAngle,
                        isScratching = isScratching,
                        isDraggingTonearm = isDraggingTonearm,
                        trackProgress = trackProgress,
                        onScratchStart = { isScratching = true },
                        onScratchDelta = { deltaDeg ->
                            platterAngleDeg = (platterAngleDeg + deltaDeg) % 360f
                        },
                        onScratchEnd = { isScratching = false },
                        onTonearmDragStart = { isDraggingTonearm = true },
                        onTonearmDragDelta = { deltaDeg ->
                            tonearmDragOffsetDeg = (tonearmDragOffsetDeg + deltaDeg).coerceIn(-22f, 22f)
                        },
                        onTonearmDragEnd = { targetPlaying ->
                            isDraggingTonearm = false
                            tonearmDragOffsetDeg = 0f
                            if (targetPlaying != state.isPlaying) {
                                controller.haptics.needleDrop(hapticsOn, view)
                                controller.togglePlayPause()
                            } else {
                                controller.haptics.buttonReleaseTick(hapticsOn, view)
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // 3. CALM MINIMAL LOWER INFO + WHISPER-CLEAN PREV / NEXT (NO BUSY BUTTON CONSOLE!)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            ) {
                // Clean airy track title + artist
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.currentTrack?.title ?: "Place the arm on the record",
                        color = InkPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = state.currentTrack?.artist
                            ?: if (state.isPlaying) "Lift tonearm off record to stop" else "Slide tonearm onto vinyl to play",
                        color = InkMuted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                // Hairline progress bar + subtle elapsed/remaining time
                Column(
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(trackProgress.coerceAtLeast(0.015f))
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(listOf(WarmAmber.copy(alpha = 0.85f), accent))
                                )
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = formatPlaybackTime(state.currentTime),
                            color = InkMuted.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "-${formatPlaybackTime((state.duration - state.currentTime).coerceAtLeast(0.0))}",
                            color = InkMuted.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                // Whisper-clean minimal Prev / Next flanking a tiny status pill (NO big clunky buttons!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    MinimalIconTap(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous",
                        onReleaseHaptic = { controller.haptics.buttonReleaseTick(hapticsOn, view) },
                        onClick = {
                            controller.haptics.mechanicalClick(hapticsOn, view)
                            controller.previousTrack()
                        }
                    )

                    Text(
                        text = if (state.isPlaying) "33⅓ RPM" else "NEEDLE UP",
                        color = if (state.isPlaying) WarmAmber.copy(alpha = 0.85f) else InkMuted.copy(alpha = 0.65f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.6.sp,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            controller.haptics.needleDrop(hapticsOn, view)
                            controller.togglePlayPause()
                        }
                    )

                    MinimalIconTap(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        onReleaseHaptic = { controller.haptics.buttonReleaseTick(hapticsOn, view) },
                        onClick = {
                            controller.haptics.mechanicalClick(hapticsOn, view)
                            controller.nextTrack()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalIconTap(
    icon: ImageVector,
    contentDescription: String,
    onReleaseHaptic: () -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var wasPressed by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (wasPressed && !pressed) onReleaseHaptic()
        wasPressed = pressed
    }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.72f),
        label = "min_icon_scale"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = InkPrimary.copy(alpha = if (pressed) 1f else 0.78f),
            modifier = Modifier.size(26.dp)
        )
    }
}

// =============================================================================
// SCULPTURAL VINYL PLATTER + DIRECT-INTERACTION TONEARM STICK STAGE
// =============================================================================

@Composable
private fun MinimalTurntableStage(
    stageSize: Dp,
    state: AuraUiState,
    controller: AuraController,
    view: View,
    hapticsOn: Boolean,
    accent: Color,
    platterAngleDeg: Float,
    renderedTonearmAngle: Float,
    isScratching: Boolean,
    isDraggingTonearm: Boolean,
    trackProgress: Float,
    onScratchStart: () -> Unit,
    onScratchDelta: (Float) -> Unit,
    onScratchEnd: () -> Unit,
    onTonearmDragStart: () -> Unit,
    onTonearmDragDelta: (Float) -> Unit,
    onTonearmDragEnd: (targetPlaying: Boolean) -> Unit
) {
    val density = LocalDensity.current
    val latestHapticsOn by rememberUpdatedState(hapticsOn)
    val latestIsPlaying by rememberUpdatedState(state.isPlaying)
    val latestTonearmAngle by rememberUpdatedState(renderedTonearmAngle)
    val latestView by rememberUpdatedState(view)

    val labelDiameterDp = stageSize * (PLATTER_RADIUS_FRAC * VINYL_RATIO * LABEL_RATIO * 2f)
    val labelOffsetX = stageSize * PLATTER_CX - labelDiameterDp / 2f
    val labelOffsetY = stageSize * PLATTER_CY - labelDiameterDp / 2f

    Box(
        modifier = Modifier
            .size(stageSize)
            .pointerInput(controller) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val s = size.width.toFloat().coerceAtLeast(1f)
                    val cx = s * PLATTER_CX
                    val cy = s * PLATTER_CY
                    val platterR = s * PLATTER_RADIUS_FRAC

                    // Generous hit area along the entire tonearm stick + headshell + gimbal
                    val pivot = Offset(s * PIVOT_X, s * PIVOT_Y)
                    val armRad = (latestTonearmAngle * PI / 180.0).toFloat()
                    val armTipLocal = Offset(-0.01f * s, 0.56f * s)
                    val armTip = Offset(
                        pivot.x + armTipLocal.x * cos(armRad) - armTipLocal.y * sin(armRad),
                        pivot.y + armTipLocal.x * sin(armRad) + armTipLocal.y * cos(armRad)
                    )
                    val distToTonearm = pointToSegmentDistance(down.position, pivot, armTip)
                    val distToPivot = hypot(down.position.x - pivot.x, down.position.y - pivot.y)
                    val distToPlatterCenter = hypot(down.position.x - cx, down.position.y - cy)

                    val tonearmHitThreshold = with(density) { 36.dp.toPx() }
                    val touchedTonearm = distToTonearm <= tonearmHitThreshold || distToPivot <= tonearmHitThreshold * 1.15f
                    val touchedPlatter = !touchedTonearm && distToPlatterCenter <= platterR * 1.08f

                    if (!touchedTonearm && !touchedPlatter) return@awaitEachGesture

                    var totalMovePx = 0f
                    var didDrag = false

                    if (touchedTonearm) {
                        var accumAngleDelta = 0f
                        var tonearmTickBucket = 0
                        val startAngle = latestTonearmAngle

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!didDrag) {
                                    // Crisp tap on the tonearm stick -> drop or lift needle!
                                    controller.haptics.needleDrop(latestHapticsOn, latestView)
                                    controller.togglePlayPause()
                                } else {
                                    // Look at where the user left the stick:
                                    // Over the vinyl (> 6°) = PLAY; pulled off the record (<= 6°) = STOP!
                                    val finalAngle = startAngle + accumAngleDelta
                                    val wantPlaying = when {
                                        latestIsPlaying && accumAngleDelta < -4.5f -> false
                                        !latestIsPlaying && accumAngleDelta > 4.5f -> true
                                        else -> finalAngle > 6.5f
                                    }
                                    onTonearmDragEnd(wantPlaying)
                                }
                                break
                            }
                            val delta = change.positionChange()
                            totalMovePx += hypot(delta.x, delta.y)
                            if (!didDrag && totalMovePx > touchSlop * 0.55f) {
                                didDrag = true
                                controller.haptics.buttonReleaseTick(latestHapticsOn, latestView)
                                onTonearmDragStart()
                            }
                            if (didDrag) {
                                change.consume()
                                // Dragging left swings stick onto grooves (+deg); dragging right lifts stick off record (-deg)!
                                val degDelta = (-delta.x / (s * 0.42f)) * 52f
                                accumAngleDelta += degDelta
                                val bucket = (accumAngleDelta / 4f).toInt()
                                if (bucket != tonearmTickBucket) {
                                    tonearmTickBucket = bucket
                                    controller.haptics.clickWheelTick(latestHapticsOn, latestView)
                                }
                                onTonearmDragDelta(degDelta)
                            }
                        }
                    } else {
                        // Direct Vinyl Record Touch: circular scratch & seek OR quick tap to drop/lift needle
                        var lastAngle = atan2(down.position.y - cy, down.position.x - cx)
                        var scratchAccumDeg = 0f
                        var scratchTickBucket = 0

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!didDrag) {
                                    controller.haptics.needleDrop(latestHapticsOn, latestView)
                                    controller.togglePlayPause()
                                } else {
                                    controller.haptics.buttonReleaseTick(latestHapticsOn, latestView)
                                    val curState = controller.uiState.value
                                    val finalRatio = if (curState.duration > 0.0) {
                                        (curState.currentTime / curState.duration).toFloat().coerceIn(0f, 1f)
                                    } else 0f
                                    controller.endScrubbing(finalRatio)
                                    onScratchEnd()
                                }
                                break
                            }
                            val move = change.positionChange()
                            totalMovePx += hypot(move.x, move.y)
                            if (!didDrag && totalMovePx > touchSlop * 0.65f) {
                                didDrag = true
                                controller.haptics.buttonReleaseTick(latestHapticsOn, latestView)
                                onScratchStart()
                                controller.beginScrubbing()
                                lastAngle = atan2(change.position.y - cy, change.position.x - cx)
                            }
                            if (didDrag) {
                                change.consume()
                                val angle = atan2(change.position.y - cy, change.position.x - cx)
                                var deltaRad = angle - lastAngle
                                if (deltaRad > PI) deltaRad -= (2.0 * PI).toFloat()
                                if (deltaRad < -PI) deltaRad += (2.0 * PI).toFloat()
                                lastAngle = angle

                                val deltaDeg = deltaRad * 180f / PI.toFloat()
                                scratchAccumDeg += deltaDeg
                                onScratchDelta(deltaDeg)

                                // Crisp tactile vinyl groove tick every 8° of rotation
                                val bucket = (scratchAccumDeg / 8f).toInt()
                                if (bucket != scratchTickBucket) {
                                    scratchTickBucket = bucket
                                    controller.haptics.vinylScratchTick(latestHapticsOn, latestView)
                                }

                                val curState = controller.uiState.value
                                if (curState.duration > 0.0) {
                                    val deltaSec = (deltaDeg / 360.0) * 18.0
                                    val nextRatio = ((curState.currentTime + deltaSec) / curState.duration)
                                        .toFloat()
                                        .coerceIn(0f, 1f)
                                    controller.scrubPreview(nextRatio)
                                }
                            }
                        }
                    }
                }
            }
    ) {
        // Layer A: Machined Aluminum Platter & High-Gloss Grooved Black LP Vinyl
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = size.minDimension
            val center = Offset(s * PLATTER_CX, s * PLATTER_CY)
            val platterR = s * PLATTER_RADIUS_FRAC
            val vinylR = platterR * VINYL_RATIO

            drawMinimalPlatterAndVinyl(
                center = center,
                platterR = platterR,
                vinylR = vinylR,
                platterAngleDeg = platterAngleDeg,
                trackProgress = trackProgress,
                accent = accent,
                isPlaying = state.isPlaying,
                isScratching = isScratching
            )
        }

        // Layer B: Spinning Circular Album Art Center Label + Machined Chrome Spindle
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = labelOffsetX, y = labelOffsetY)
                .size(labelDiameterDp)
                .graphicsLayer { rotationZ = platterAngleDeg }
                .clip(CircleShape)
                .background(Color(0xFF14161B))
                .border(1.2.dp, Color.White.copy(alpha = 0.20f), CircleShape)
        ) {
            val bmp = state.currentArtwork
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = remember(bmp) { bmp.asImageBitmap() },
                    contentDescription = "Vinyl Center Label",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AuraLogoBadge(
                    size = labelDiameterDp,
                    modifier = Modifier.clip(CircleShape)
                )
            }

            // Embossed paper pressing ring + center chrome spindle pin
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val c = Offset(size.width / 2f, size.height / 2f)

                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1.0f to Color.Black.copy(alpha = 0.42f),
                        center = c,
                        radius = r
                    ),
                    radius = r,
                    center = c
                )
                drawCircle(
                    color = Color.Black.copy(alpha = 0.28f),
                    radius = r * 0.40f,
                    center = c,
                    style = Stroke(width = 1.8f)
                )

                val spindleR = r * 0.145f
                drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = spindleR * 1.38f, center = c)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFF6F8FC), Color(0xFFB3B9C4), Color(0xFF3E434D)),
                        center = c - Offset(spindleR * 0.3f, spindleR * 0.3f),
                        radius = spindleR * 1.4f
                    ),
                    radius = spindleR,
                    center = c
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.50f),
                    radius = spindleR,
                    center = c,
                    style = Stroke(width = 0.8f)
                )
            }
        }

        // Layer C: Clean Sculptural Brushed-Chrome Tonearm Stick (Drag on/off record to play/stop!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val s = size.minDimension
            val pivot = Offset(s * PIVOT_X, s * PIVOT_Y)

            drawMinimalTonearmRest(pivot = pivot, stagePx = s)
            drawMinimalSculpturalTonearm(
                pivot = pivot,
                stagePx = s,
                rotationDeg = renderedTonearmAngle,
                isPlaying = state.isPlaying,
                isDragging = isDraggingTonearm,
                accent = accent
            )
        }
    }
}

private fun DrawScope.drawMinimalPlatterAndVinyl(
    center: Offset,
    platterR: Float,
    vinylR: Float,
    platterAngleDeg: Float,
    trackProgress: Float,
    accent: Color,
    isPlaying: Boolean,
    isScratching: Boolean
) {
    // Deep recessed well shadow under platter
    val wellCenter = center + Offset(0f, 3.dp.toPx())
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color(0xFF060709),
            0.88f to Color(0xFF060709),
            0.97f to Color.Black.copy(alpha = 0.80f),
            1.0f to Color.Transparent,
            center = wellCenter,
            radius = platterR * 1.07f
        ),
        radius = platterR * 1.07f,
        center = wellCenter
    )

    // Clean machined silver-aluminum platter bevel rim (no noisy dot clusters!)
    drawCircle(
        brush = Brush.sweepGradient(
            0.00f to Color(0xFF555B66),
            0.15f to Color(0xFFA9B0BC),
            0.30f to Color(0xFF3A3F49),
            0.55f to Color(0xFF282C33),
            0.70f to Color(0xFF939AA6),
            0.85f to Color(0xFF434853),
            1.00f to Color(0xFF555B66),
            center = center
        ),
        radius = platterR,
        center = center
    )

    // Deep gloss-black LP vinyl disc
    drawCircle(
        brush = Brush.radialGradient(
            0.0f to Color(0xFF0A0B0E),
            0.55f to Color(0xFF101216),
            0.86f to Color(0xFF0B0C0F),
            0.96f to Color(0xFF181B22),
            1.0f to Color(0xFF08090C),
            center = center,
            radius = vinylR
        ),
        radius = vinylR,
        center = center
    )

    // Authentic concentric micro-grooves + subtle track-break bands
    val labelR = vinylR * LABEL_RATIO
    val grooveStart = labelR * 1.14f
    val grooveEnd = vinylR * 0.965f
    val grooveCount = 46
    for (i in 0 until grooveCount) {
        val frac = i.toFloat() / (grooveCount - 1)
        val r = grooveStart + (grooveEnd - grooveStart) * frac
        val isTrackBreak = i == 11 || i == 23 || i == 35
        drawCircle(
            color = if (isTrackBreak) Color.Black.copy(alpha = 0.65f) else Color.White.copy(alpha = if (i % 3 == 0) 0.055f else 0.025f),
            radius = r,
            center = center,
            style = Stroke(width = if (isTrackBreak) 2.2f else 0.85f)
        )
    }

    // Subtle glowing active groove ring showing where the needle currently reads
    if (isPlaying || isScratching) {
        val needleR = grooveEnd - (grooveEnd - grooveStart) * trackProgress.coerceIn(0f, 1f)
        drawCircle(
            color = accent.copy(alpha = if (isScratching) 0.42f else 0.22f),
            radius = needleR,
            center = center,
            style = Stroke(width = 1.6f)
        )
    }

    // Realistic dual-cone anisotropic vinyl light reflection (subtly wobbles with rotation!)
    val sheenWobble = sin(platterAngleDeg * PI / 180.0).toFloat() * 2.5f
    rotate(degrees = -34f + sheenWobble, pivot = center) {
        drawCircle(
            brush = Brush.sweepGradient(
                0.00f to Color.Transparent,
                0.07f to Color.White.copy(alpha = 0.14f),
                0.15f to Color.Transparent,
                0.48f to Color.Transparent,
                0.57f to Color.White.copy(alpha = 0.12f),
                0.65f to Color.Transparent,
                1.00f to Color.Transparent,
                center = center
            ),
            radius = vinylR * 0.96f,
            center = center
        )
    }

    // Crisp outer vinyl bevel highlight
    drawCircle(
        color = Color.White.copy(alpha = 0.16f),
        radius = vinylR,
        center = center,
        style = Stroke(width = 1.0f)
    )
}

private fun DrawScope.drawMinimalTonearmRest(
    pivot: Offset,
    stagePx: Float
) {
    // Minimalist resting dock cradle along right edge
    val restX = pivot.x + stagePx * 0.032f
    val restY = pivot.y + stagePx * 0.34f
    val cradleCenter = Offset(restX, restY)
    drawCircle(
        color = Color(0xFF0A0B0E),
        radius = stagePx * 0.024f,
        center = cradleCenter
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.16f),
        radius = stagePx * 0.024f,
        center = cradleCenter,
        style = Stroke(width = 1.2f)
    )
}

private fun DrawScope.drawMinimalSculpturalTonearm(
    pivot: Offset,
    stagePx: Float,
    rotationDeg: Float,
    isPlaying: Boolean,
    isDragging: Boolean,
    accent: Color
) {
    // Machined circular gimbal base housing
    val baseR = stagePx * 0.095f
    drawCircle(
        color = Color.Black.copy(alpha = 0.65f),
        radius = baseR * 1.10f,
        center = pivot + Offset(0f, 3.dp.toPx())
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF3E434E), Color(0xFF1F2229), Color(0xFF121419)),
            center = pivot - Offset(baseR * 0.25f, baseR * 0.25f),
            radius = baseR * 1.3f
        ),
        radius = baseR,
        center = pivot
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.20f),
        radius = baseR,
        center = pivot,
        style = Stroke(width = 1.1f)
    )

    // Articulated rotating S-curve brushed-chrome tonearm stick + sculptural headshell
    rotate(degrees = rotationDeg, pivot = pivot) {
        val tubeStart = Offset(pivot.x, pivot.y - stagePx * 0.10f)
        val armPath = Path().apply {
            moveTo(tubeStart.x, tubeStart.y)
            lineTo(pivot.x, pivot.y + stagePx * 0.19f)
            cubicTo(
                pivot.x, pivot.y + stagePx * 0.30f,
                pivot.x + stagePx * 0.055f, pivot.y + stagePx * 0.34f,
                pivot.x + stagePx * 0.030f, pivot.y + stagePx * 0.45f
            )
            lineTo(pivot.x - stagePx * 0.015f, pivot.y + stagePx * 0.54f)
        }

        // Soft floating drop shadow onto the platter & vinyl
        drawPath(
            path = armPath,
            color = Color.Black.copy(alpha = if (isDragging) 0.58f else 0.42f),
            style = Stroke(width = stagePx * 0.032f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Brushed chrome aluminum tonearm tube
        drawPath(
            path = armPath,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF8C93A0), Color(0xFFF3F5F8), Color(0xFF6B717D)),
                startX = pivot.x - stagePx * 0.04f,
                endX = pivot.x + stagePx * 0.07f
            ),
            style = Stroke(width = stagePx * 0.024f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Minimalist cylindrical counterweight at back of stick
        val cwW = stagePx * 0.055f
        val cwH = stagePx * 0.070f
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF525864), Color(0xFFD9DEE6), Color(0xFF3E434D)),
                startX = pivot.x - cwW / 2f,
                endX = pivot.x + cwW / 2f
            ),
            topLeft = Offset(pivot.x - cwW / 2f, pivot.y - stagePx * 0.125f),
            size = Size(cwW, cwH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )

        // Center gimbal pivot cap
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFE5E9F0), Color(0xFF6A707C), Color(0xFF282B33)),
                center = pivot - Offset(2.dp.toPx(), 2.dp.toPx()),
                radius = stagePx * 0.046f
            ),
            radius = stagePx * 0.038f,
            center = pivot
        )

        // Sculptural matte-black angled headshell + curved finger-lift handle
        val headCenter = Offset(pivot.x - stagePx * 0.022f, pivot.y + stagePx * 0.555f)
        rotate(degrees = 18f, pivot = headCenter) {
            val hsW = stagePx * 0.068f
            val hsH = stagePx * 0.115f
            val hsTopLeft = Offset(headCenter.x - hsW / 2f, headCenter.y - hsH / 2f)

            // Headshell drop shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.62f),
                topLeft = hsTopLeft + Offset(2.dp.toPx(), 4.dp.toPx()),
                size = Size(hsW, hsH),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
            // Matte anodized headshell body
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(Color(0xFF343842), Color(0xFF17191F))),
                topLeft = hsTopLeft,
                size = Size(hsW, hsH),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
            )
            drawRoundRect(
                color = if (isDragging) WarmAmber.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.24f),
                topLeft = hsTopLeft,
                size = Size(hsW, hsH),
                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                style = Stroke(width = if (isDragging) 1.6f else 1.0f)
            )

            // Curved chrome finger-lift cue lever on the right side of the headshell
            val liftPath = Path().apply {
                moveTo(hsTopLeft.x + hsW, headCenter.y - hsH * 0.12f)
                quadraticTo(
                    hsTopLeft.x + hsW + stagePx * 0.055f, headCenter.y - hsH * 0.02f,
                    hsTopLeft.x + hsW + stagePx * 0.048f, headCenter.y + hsH * 0.25f
                )
            }
            drawPath(
                path = liftPath,
                color = Color(0xFFE5E9F0),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )

            // Tiny glowing stylus indicator dot at the needle tip when riding the record
            val tipCenter = Offset(headCenter.x, hsTopLeft.y + hsH - 4.dp.toPx())
            if (isPlaying || isDragging) {
                drawCircle(
                    color = StylusGlow.copy(alpha = 0.55f),
                    radius = 6.dp.toPx(),
                    center = tipCenter
                )
            }
            drawCircle(
                color = if (isPlaying) WarmAmber else Color(0xFF525866),
                radius = 2.4.dp.toPx(),
                center = tipCenter
            )
        }
    }
}

private fun pointToSegmentDistance(p: Offset, a: Offset, b: Offset): Float {
    val vx = b.x - a.x
    val vy = b.y - a.y
    val wx = p.x - a.x
    val wy = p.y - a.y
    val lenSq = vx * vx + vy * vy
    val t = if (lenSq <= 1e-4f) 0f else ((wx * vx + wy * vy) / lenSq).coerceIn(0f, 1f)
    val projX = a.x + t * vx
    val projY = a.y + t * vy
    return hypot(p.x - projX, p.y - projY)
}
