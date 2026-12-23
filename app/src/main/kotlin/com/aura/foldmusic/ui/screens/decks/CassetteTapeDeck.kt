package com.aura.foldmusic.ui.screens.decks

import com.aura.foldmusic.ui.components.LocalSeen
import androidx.compose.runtime.DisposableEffect
import com.aura.foldmusic.ui.components.paced
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.runtime.collectAsState
import com.aura.foldmusic.services.HeardMonth
import com.aura.foldmusic.services.InkLine
import com.aura.foldmusic.services.Mixtape
import com.aura.foldmusic.services.LiveBeat
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.artSpot
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Handwriting for the label; falls back to the normal font for scripts it does not cover. */
private val Pen = FontFamily(Typeface.create("casual", Typeface.BOLD))

/** Everything that moves. Read only while drawing, so the screen is not rebuilt every frame. */
@Stable
private class TapeMotion {
    val left = mutableFloatStateOf(0f)
    val right = mutableFloatStateOf(0f)
    val levelLeft = mutableFloatStateOf(0f)
    val levelRight = mutableFloatStateOf(0f)
    var velocity = 0f
}

/** The closed Fold 8 as a portable tape player: the cassette in its door on top, piano keys below. */
@Composable
fun CassetteTapeDeck(state: AuraUiState, controller: AuraController, onTable: Boolean = false) {
    val on = state.glowSettings.hapticControls
    val haptics = controller.haptics
    val design = CassetteDesign.byId(state.glowSettings.cassetteDesignId)
    val tapes by controller.mixtapes.all.collectAsState()
    val tape = state.glowSettings.tapeId.takeIf { it.isNotEmpty() }?.let { id -> tapes.firstOrNull { it.id == id } }
    val scope = rememberCoroutineScope()
    val motion = remember { TapeMotion() }
    val now by rememberUpdatedState(state)

    val progress = (state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f)
    val playing = state.isPlaying && state.hasActiveTrack

    var wind by remember { mutableIntStateOf(0) }        // -1 rewinding, 1 fast forward
    var reelHeld by remember { mutableStateOf(false) }
    val flip = remember { Animatable(0f) }               // 0 = side A, 180 = side B
    // A wind or a held reel belongs to the song it started on
    fun letGo() { if (wind != 0 || reelHeld) { wind = 0; reelHeld = false; controller.cancelScrubbing() } }
    LaunchedEffect(state.currentTrack?.id) { letGo() }
    DisposableEffect(Unit) { onDispose { letGo() } }
    val sideB = flip.targetValue > 90f

    var notice by remember { mutableStateOf<String?>(null) }
    var noticeTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(noticeTick) { if (noticeTick > 0) { delay(1600); notice = null } }

    val seen = LocalSeen.current
    val moving by rememberUpdatedState(seen && ((playing && !reelHeld) || wind != 0))
    val visible by rememberUpdatedState(seen)
    LaunchedEffect(Unit) {
        // Runs only while something turns; when the tape has stopped and the needles rest, no frames are drawn
        snapshotFlow { visible to moving }.collectLatest { (inSight, wanted) ->
            if (!inSight) return@collectLatest
            var held = 0f
            var ratio = 0f
            var winding = 0
            paced { dt ->
                val s = now
                val target = if (wind != 0) wind * 13f else if (s.isPlaying && s.hasActiveTrack && !reelHeld) 1f else 0f
                motion.velocity += (target - motion.velocity) * (dt * if (wind != 0) 6f else 7f).coerceAtMost(1f)
                if (wind != winding) {
                    winding = wind
                    held = 0f
                    ratio = (s.currentTime / max(1.0, s.duration)).toFloat()
                }
                if (wind != 0) {
                    held += dt
                    val secondsPerSecond = 7f + (held * 16f).coerceAtMost(38f)
                    ratio = (ratio + wind * secondsPerSecond * dt / max(1.0, s.duration).toFloat()).coerceIn(0f, 0.995f)
                    controller.scrubPreview(ratio)
                    haptics.vinylScratchTick(s.glowSettings.hapticControls)
                }
                val p = (s.currentTime / max(1.0, s.duration)).toFloat()
                // Tape passes both reels at the same speed, so the smaller pack turns faster
                val step = motion.velocity * dt * 27f
                motion.left.floatValue = (motion.left.floatValue + step / TapeGeometry.supply(p)) % 360f
                motion.right.floatValue = (motion.right.floatValue + step / TapeGeometry.takeUp(p)) % 360f

                val live = s.isPlaying && s.hasActiveTrack && wind == 0
                val bands = LiveBeat.bands
                val half = bands.size / 2
                val low = if (half > 0) bands.subList(0, half).average().toFloat() else 0f
                val high = if (half > 0) bands.subList(half, bands.size).average().toFloat() else 0f
                fun follow(state: androidx.compose.runtime.MutableFloatState, goal: Float) {
                    val g = if (live) goal.coerceIn(0f, 1f) else 0f
                    state.floatValue += (g - state.floatValue) * (dt * if (g > state.floatValue) 14f else 5f).coerceAtMost(1f)
                }
                follow(motion.levelLeft, LiveBeat.energy * 0.55f + LiveBeat.bass * 0.35f + low * 0.25f)
                follow(motion.levelRight, LiveBeat.energy * 0.65f + LiveBeat.bass * 0.15f + high * 0.40f)
                wanted || abs(motion.velocity) > 0.01f || motion.levelLeft.floatValue > 0.004f || motion.levelRight.floatValue > 0.004f
            }
        }
    }

    fun turnOver() {
        haptics.tapeFlipLatch(on)
        scope.launch { flip.animateTo(if (flip.targetValue > 90f) 0f else 180f, tween(430, easing = FastOutSlowInEasing)) }
    }

    fun changeLook() {
        val next = CassetteDesign.entries[(design.ordinal + 1) % CassetteDesign.entries.size]
        controller.updateGlowSettings { it.copy(cassetteDesignId = next.id) }
        notice = next.title
        noticeTick++
    }

    val door: @Composable (Dp) -> Unit = { width ->
        val pad = width * 0.040f
        val cassetteW = width - pad * 2
        Box(Modifier.size(width, cassetteW * TapeGeometry.HEIGHT + pad * 2).door(design, motion), contentAlignment = Alignment.Center) {
            val glass = remember { Modifier.doorGlass() }
            Box(
                Modifier
                    .size(cassetteW, cassetteW * TapeGeometry.HEIGHT)
                    .semantics { contentDescription = "Cassette. Tap to turn over, turn a reel to move through the song"; onClick { turnOver(); true } }
                    .tapeGestures(
                        mirrored = sideB,
                        onReel = { deg ->
                            if (now.hasActiveTrack) {
                                if (!reelHeld) { reelHeld = true; controller.beginScrubbing() }
                                val s = controller.uiState.value
                                val p = (s.currentTime / max(1.0, s.duration)).toFloat()
                                controller.scrubPreview(((s.currentTime + deg / 360.0 * 14.0) / max(1.0, s.duration)).toFloat())
                                motion.left.floatValue = (motion.left.floatValue + deg * TapeGeometry.EMPTY / TapeGeometry.supply(p) * 1.6f) % 360f
                                motion.right.floatValue = (motion.right.floatValue + deg * TapeGeometry.EMPTY / TapeGeometry.takeUp(p) * 1.6f) % 360f
                            }
                        },
                        onReelEnd = {
                            if (reelHeld) {
                                reelHeld = false
                                haptics.buttonReleaseTick(on)
                                val s = controller.uiState.value
                                controller.endScrubbing((s.currentTime / max(1.0, s.duration)).toFloat())
                            }
                        },
                        tick = { haptics.vinylScratchTick(on) },
                        onTap = { turnOver() },
                        onHoldTitle = { haptics.settingsLongPress(on); controller.openSettings() }
                    )
                    .graphicsLayer {
                        rotationY = flip.value
                        cameraDistance = 26f * density
                        // Lifts out of the door a little as it turns
                        val lift = sin(flip.value * PI / 180).toFloat()
                        scaleX = 1f + 0.05f * lift
                        scaleY = 1f + 0.05f * lift
                    }
            ) {
                val back = flip.value > 90f
                Box(Modifier.fillMaxSize().graphicsLayer { rotationY = if (back) 180f else 0f }) {
                    Cassette(tape?.let { CassetteDesign.byId(it.shell) } ?: design, state, cassetteW, progress, motion, back, tape)
                }
            }
            Box(Modifier.fillMaxSize().then(glass))
        }
    }

    val controls: @Composable (Modifier, Dp) -> Unit = { modifier, unit ->
        Column(modifier, verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth().height(unit * 0.150f), horizontalArrangement = Arrangement.spacedBy(unit * 0.030f)) {
                TapeCounter(design, TapeGeometry.counter(progress), Modifier.width(unit * 0.235f).fillMaxHeight())
                if (design.meter == MeterStyle.NEEDLES) {
                    if (design == CassetteDesign.CHROME) NeedleMeter(design, "L", motion.levelLeft::floatValue, Modifier.weight(1f).fillMaxHeight())
                    NeedleMeter(design, if (design == CassetteDesign.CHROME) "R" else "VU", motion.levelRight::floatValue, Modifier.weight(1f).fillMaxHeight())
                } else {
                    LightMeter(design, motion, Modifier.weight(1f).fillMaxHeight())
                }
            }
            TapeDisplay(design, state, notice, sideB, Modifier.fillMaxWidth().height(unit * 0.195f)) {
                haptics.mechanicalClick(on)
                controller.connectSpotify()
            }
            KeyBed(design, Modifier.fillMaxWidth().height(unit * 0.245f)) { slot ->
                fun startWind(dir: Int) { if (now.hasActiveTrack) { controller.beginScrubbing(); wind = dir } }
                fun endWind() {
                    if (wind == 0) return
                    wind = 0
                    val s = controller.uiState.value
                    controller.endScrubbing((s.currentTime / max(1.0, s.duration)).toFloat())
                }
                val press = { haptics.heavyDeckKey(on) }
                val release = { haptics.buttonReleaseTick(on) }
                PianoKey(design, slot, "Rewind. Tap for previous song, hold to wind back", "REW", KeyGlyph.REWIND, press, release,
                    onTap = { controller.previousTrack() }, onHold = { startWind(-1) }, onHoldEnd = { endWind() })
                PianoKey(design, slot, if (playing) "Pause" else "Play", "PLAY", KeyGlyph.PLAY, press, release, latched = playing, onTap = {
                    when {
                        !now.hasActiveTrack -> controller.connectSpotify()
                        now.isPlaying -> { haptics.keyPop(on); controller.togglePlayPause() }
                        else -> controller.togglePlayPause()
                    }
                })
                PianoKey(design, slot, "Fast forward. Tap for next song, hold to wind ahead", "FF", KeyGlyph.FORWARD, press, release,
                    onTap = { controller.nextTrack() }, onHold = { startWind(1) }, onHoldEnd = { endWind() })
                PianoKey(design, slot, if (playing) "Stop" else "Turn the tape over", "STOP/EJECT", KeyGlyph.STOP, press, release, onTap = {
                    if (now.isPlaying && now.hasActiveTrack) { haptics.keyPop(on); controller.togglePlayPause() } else turnOver()
                })
                PianoKey(design, slot, "Change player", "STYLE", KeyGlyph.STYLE, press, release, special = true, onTap = { changeLook() })
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val w = maxWidth
        val h = maxHeight
        val top = (cutout + 4.dp).coerceAtLeast(h * 0.022f)
        val bottom = if (onTable) 24.dp else 58.dp // clear of the deck-switching swipe strip
        if (w > h * 1.05f) {
            val doorW = min(w * 0.54f, (h - top - bottom) / 0.665f)
            val doorH = doorW * 0.665f
            PlayerBody(design, h, motion)
            Row(Modifier.fillMaxSize().padding(start = 22.dp, end = 22.dp, top = top, bottom = bottom), Arrangement.spacedBy(22.dp), Alignment.CenterVertically) {
                door(doorW)
                BoxWithConstraints(Modifier.weight(1f).height(doorH)) { controls(Modifier.fillMaxSize(), min(maxWidth, maxHeight / 0.66f)) }
            }
        } else {
            val side = w * 0.036f
            val unit = min(w, (h - top - bottom) / 1.33f)
            val doorW = unit - side * 2
            val doorH = (doorW * 0.92f) * TapeGeometry.HEIGHT + doorW * 0.08f
            PlayerBody(design, top + doorH + unit * 0.030f, motion)
            Column(Modifier.fillMaxSize().padding(top = top, bottom = bottom), horizontalAlignment = Alignment.CenterHorizontally) {
                door(doorW)
                Spacer(Modifier.height(unit * 0.055f))
                controls(Modifier.width(doorW).weight(1f), unit)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Touch
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Modifier.tapeGestures(
    mirrored: Boolean,
    onReel: (Float) -> Unit,
    onReelEnd: () -> Unit,
    tick: () -> Unit,
    onTap: () -> Unit,
    onHoldTitle: () -> Unit
): Modifier {
    val flipped by rememberUpdatedState(mirrored)
    val reel by rememberUpdatedState(onReel)
    val reelEnd by rememberUpdatedState(onReelEnd)
    val tickNow by rememberUpdatedState(tick)
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHoldTitle)
    return pointerInput(Unit) {
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            val w = size.width.toFloat()
            val start = first.position / w
            val hubs = listOf(Offset(TapeGeometry.LEFT_X, TapeGeometry.REEL_Y), Offset(TapeGeometry.RIGHT_X, TapeGeometry.REEL_Y))
            val hub = hubs.minBy { (it - start).getDistance() }.takeIf { (it - start).getDistance() < 0.17f }
            val onTitle = start.y < 0.205f
            fun angle(p: Offset) = hub!!.let { (atan2(p.y / w - it.y, p.x / w - it.x) * 180 / PI).toFloat() }

            var last = if (hub != null) angle(first.position) else 0f
            var moved = false
            var since = 0f
            // Null means the finger stayed down and still long enough to count as a hold
            val finished = if (onTitle) withTimeoutOrNull(520) {
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: return@withTimeoutOrNull false
                    if (!c.pressed) return@withTimeoutOrNull true
                    if ((c.position - first.position).getDistance() > viewConfiguration.touchSlop) return@withTimeoutOrNull false
                }
                @Suppress("UNREACHABLE_CODE") false
            } else false
            if (finished == null) { hold(); return@awaitEachGesture }
            if (finished) { tap(); return@awaitEachGesture }

            var lifted = false
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                if (!c.pressed) { lifted = true; break }
                if (!moved && (c.position - first.position).getDistance() > viewConfiguration.touchSlop) moved = true
                if (!moved || hub == null) continue
                c.consume()
                val a = angle(c.position)
                var d = a - last
                if (d > 180) d -= 360
                if (d < -180) d += 360
                last = a
                // Reels of a real tape turn counter-clockwise when it plays (clockwise seen from side B)
                reel(if (flipped) d else -d)
                since += abs(d)
                if (since > 10f) { since = 0f; tickNow() }
            }
            if (moved) reelEnd() else if (lifted && !onTitle) tap()
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Player body and door
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun PlayerBody(design: CassetteDesign, splitAt: Dp, motion: TapeMotion) {
    Box(Modifier.fillMaxSize().drawWithCache {
        val w = size.width
        val h = size.height
        val split = splitAt.toPx().coerceAtMost(h)
        fun metal(c: Color) = Brush.verticalGradient(listOf(c.lighter(0.20f), c, c.darker(0.16f)))
        val upper = metal(design.body)
        val lower = Brush.verticalGradient(listOf(design.lower.lighter(0.18f), design.lower, design.lower.darker(0.22f)), split, h)
        val wood = if (design == CassetteDesign.SEVENTIES) DeckTexture.wood(Size(w, h - split + 1f), design.lower) else null
        val vignette = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent, Color.Black.copy(alpha = 0.20f)), Offset(w * 0.35f, h * 0.10f), h)
        val edge = w * 0.022f
        val sides = Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.38f), edge / w to Color.White.copy(alpha = 0.14f), edge * 2 / w to Color.Transparent,
            1f - edge * 2 / w to Color.Transparent, 1f - edge / w to Color.White.copy(alpha = 0.08f), 1f to Color.Black.copy(alpha = 0.42f)
        )
        onDrawBehind {
            drawRect(upper)
            when (design) {
                CassetteDesign.CHROME -> {
                    drawRect(DeckTexture.brushed, alpha = 1f)
                    seam(split)
                }
                CassetteDesign.BLUE -> {
                    drawRect(DeckTexture.blasted, alpha = 0.8f)
                    drawRect(lower, Offset(0f, split), Size(w, h - split))
                    drawRect(DeckTexture.brushed, Offset(0f, split), Size(w, h - split), alpha = 0.9f)
                    seam(split)
                }
                CassetteDesign.SPORT -> {
                    // Moulded plastic: a soft wide highlight and rubber bumpers down both sides
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.40f), Color.Transparent), 0f, h * 0.10f), size = Size(w, h * 0.10f))
                    drawRect(DeckTexture.blasted, alpha = 0.35f)
                    seam(split)
                }
                CassetteDesign.CLEAR -> {
                    drawInsides(motion.left.floatValue, motion.right.floatValue, split)
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF7B828D).copy(alpha = 0.42f), Color(0xFF363A42).copy(alpha = 0.55f), Color(0xFF24272D).copy(alpha = 0.66f))))
                    drawPath(Path().apply { moveTo(0f, h * 0.60f); lineTo(w, h * 0.36f); lineTo(w, h * 0.50f); lineTo(0f, h * 0.76f); close() }, Color.White.copy(alpha = 0.045f))
                    seam(split)
                }
                CassetteDesign.SEVENTIES -> {
                    drawRect(DeckTexture.blasted, alpha = 0.45f)
                    drawImage(wood!!, dstOffset = androidx.compose.ui.unit.IntOffset(0, split.toInt()), dstSize = IntSize(w.toInt() + 1, (h - split).toInt() + 1))
                    seam(split)
                }
            }
            speaker(design)
            drawRect(vignette)
            drawRect(sides)
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), 0f, edge), size = Size(w, edge))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f)), h - edge * 2, h), Offset(0f, h - edge * 2), Size(w, edge * 2))
        }
    })
}

/** Speaker openings under the keys: punched holes in metal and plastic, slots in rubber and wood. */
private fun DrawScope.speaker(design: CassetteDesign) {
    val w = size.width
    val mid = size.height - 31.dp.toPx()
    val dark = Brush.verticalGradient(listOf(Color(0xFF050506), Color(0xFF1B1D20)), mid - w * 0.04f, mid + w * 0.04f)
    val light = Color.White.copy(alpha = if (design == CassetteDesign.SEVENTIES || design == CassetteDesign.CLEAR) 0.16f else 0.50f)
    if (design == CassetteDesign.SPORT || design == CassetteDesign.SEVENTIES) {
        val tall = w * 0.0105f
        for (i in -1..1) {
            val at = Offset(w * 0.20f, mid + i * w * 0.0245f - tall / 2)
            drawRoundRect(light, at + Offset(0f, w * 0.0025f), Size(w * 0.60f, tall), CornerRadius(tall))
            drawRoundRect(dark, at, Size(w * 0.60f, tall), CornerRadius(tall))
        }
    } else {
        val step = w * 0.0225f
        for (row in -1..1) for (i in -14..14) {
            if (row != 0 && i == 14) continue
            val c = Offset(w / 2 + (i + if (row != 0) 0.5f else 0f) * step, mid + row * step * 0.87f)
            drawCircle(light, w * 0.0062f, c + Offset(0f, w * 0.0018f))
            drawCircle(dark, w * 0.0062f, c)
        }
    }
}

private fun DrawScope.seam(y: Float) {
    if (y >= size.height) return
    val t = size.width * 0.0035f
    drawRect(Color.Black.copy(alpha = 0.38f), Offset(0f, y - t), Size(size.width, t))
    drawRect(Color.White.copy(alpha = 0.32f), Offset(0f, y), Size(size.width, t))
}

/** Motor, belt, gears and board, seen through the smoky case. */
private fun DrawScope.drawInsides(leftTurn: Float, rightTurn: Float, split: Float) {
    val w = size.width
    drawRect(Color(0xFF14161A))
    // Circuit board with copper tracks
    drawRoundRect(Color(0xFF1F5A46), Offset(w * 0.03f, split + w * 0.005f), Size(w * 0.94f, w * 0.56f), CornerRadius(w * 0.02f))
    for (i in 0..13) {
        val y = split + w * (0.03f + i * 0.038f)
        val bend = w * (0.18f + (i * 37 % 50) / 100f)
        drawPath(Path().apply { moveTo(w * 0.05f, y); lineTo(bend, y); lineTo(bend + w * 0.05f, y + w * 0.022f); lineTo(w * 0.95f, y + w * 0.022f) }, Color(0xFF66B08D).copy(alpha = 0.55f), style = Stroke(w * 0.0035f))
        drawCircle(Color(0xFFD9B26A), w * 0.006f, Offset(bend, y))
    }
    val motor = Offset(w * 0.86f, split + w * 0.10f)
    val big = Offset(w * 0.335f, split + w * 0.115f)
    drawPath(Path().apply { moveTo(big.x, big.y - w * 0.095f); lineTo(motor.x, motor.y - w * 0.025f); moveTo(big.x, big.y + w * 0.095f); lineTo(motor.x, motor.y + w * 0.025f) }, Color.Black, style = Stroke(w * 0.007f))
    gear(big, w * 0.105f, 40, Color(0xFFE8E4D8), -rightTurn)
    gear(Offset(w * 0.055f, split + w * 0.075f), w * 0.062f, 24, Color(0xFFD98A3A), leftTurn * 1.7f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFF2F4F6), Color(0xFF8A9099)), motor - Offset(w * 0.02f, w * 0.03f), w * 0.11f), w * 0.075f, motor)
    drawCircle(Color(0xFFB9853F), w * 0.026f, motor)
}

private fun DrawScope.gear(c: Offset, r: Float, teeth: Int, color: Color, turn: Float) {
    drawCircle(Color.Black.copy(alpha = 0.45f), r * 1.06f, c + Offset(0f, r * 0.08f))
    rotate(turn, c) {
        val tooth = Size((2 * PI * r / teeth * 0.5f).toFloat(), r * 0.16f)
        for (i in 0 until teeth) rotate(i * 360f / teeth, c) { drawRect(color, Offset(c.x - tooth.width / 2, c.y - r * 1.06f), tooth) }
        drawCircle(Brush.verticalGradient(listOf(color.lighter(0.25f), color.darker(0.12f)), c.y - r, c.y + r), r * 0.95f, c)
        for (i in 0..4) rotate(i * 72f, c) { drawCircle(Color.Black.copy(alpha = 0.55f), r * 0.17f, c + Offset(0f, -r * 0.58f)) }
        drawCircle(Color(0xFF9AA0A8), r * 0.16f, c)
    }
}

/** Recess the cassette sits in, with the frame around it. */
@Composable
private fun Modifier.door(design: CassetteDesign, motion: TapeMotion): Modifier = drawWithCache {
    val w = size.width
    val r = CornerRadius(w * 0.042f)
    val frame = w * 0.014f
    val inner = CornerRadius(w * 0.032f)
    val rim = when (design) {
        CassetteDesign.CHROME -> listOf(Color(0xFFF7F8FA), Color(0xFF8E949C), Color(0xFFE7E9EC))
        CassetteDesign.BLUE -> listOf(Color(0xFFE6E9ED), Color(0xFF99A0A8), Color(0xFFD2D6DB))
        CassetteDesign.SPORT -> listOf(Color(0xFF45484D), Color(0xFF1D1F22), Color(0xFF33363A))
        CassetteDesign.CLEAR -> listOf(Color(0xFFAEB5BF).copy(alpha = 0.75f), Color(0xFF5B616B).copy(alpha = 0.7f), Color(0xFF8D949E).copy(alpha = 0.7f))
        CassetteDesign.SEVENTIES -> listOf(Color(0xFF5B3823), Color(0xFF2E1B10), Color(0xFF4A2D1B))
    }
    val gasket = design == CassetteDesign.SPORT
    onDrawBehind {
        val lip = w * 0.005f
        drawRoundRect(Color.Black.copy(alpha = 0.40f), Offset(0f, -lip), size, r)
        drawRoundRect(Color.White.copy(alpha = if (design == CassetteDesign.CLEAR) 0.22f else 0.55f), Offset(0f, lip), size, r)
        drawRoundRect(Brush.verticalGradient(rim), cornerRadius = r)
        if (gasket) for (i in 0..1) drawRoundRect(
            if (i == 0) Color(0xFFDB3B26) else Color.Black.copy(alpha = 0.6f), Offset(frame * 0.42f, frame * 0.42f),
            Size(w - frame * 0.84f, size.height - frame * 0.84f), CornerRadius(w * 0.037f), Stroke(if (i == 0) frame * 0.50f else frame * 0.07f)
        )
        val well = Size(w - frame * 2, size.height - frame * 2)
        val wellPath = Path().apply { addRoundRect(RoundRect(Rect(Offset(frame, frame), well), inner)) }
        clipPath(wellPath) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF070809), Color(0xFF1C1E22))))
            if (design == CassetteDesign.CLEAR) {
                gear(Offset(w * 0.5f, size.height * 0.80f), w * 0.10f, 36, Color(0xFFE8E4D8), motion.left.floatValue * 1.2f)
                gear(Offset(w * 0.30f, size.height * 0.86f), w * 0.07f, 26, Color(0xFFD98A3A), -motion.left.floatValue * 1.6f)
                gear(Offset(w * 0.70f, size.height * 0.86f), w * 0.07f, 26, Color(0xFF57A79B), -motion.right.floatValue * 1.6f)
            }
            drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent), frame, frame + w * 0.05f), Offset(0f, frame), Size(w, w * 0.05f))
        }
    }
}

/** Clear door in front of the cassette: one soft reflection, brighter top edge. */
private fun Modifier.doorGlass(): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val f = w * 0.014f
    val clip = Path().apply { addRoundRect(RoundRect(Rect(f, f, w - f, h - f), CornerRadius(w * 0.032f))) }
    val streak = Path().apply { moveTo(w * 0.60f, 0f); lineTo(w * 0.80f, 0f); lineTo(w * 0.46f, h); lineTo(w * 0.26f, h); close() }
    val thin = Path().apply { moveTo(w * 0.835f, 0f); lineTo(w * 0.86f, 0f); lineTo(w * 0.52f, h); lineTo(w * 0.495f, h); close() }
    val sheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.105f), Color.White.copy(alpha = 0.025f)))
    onDrawBehind {
        clipPath(clip) {
            drawPath(streak, sheen)
            drawPath(thin, sheen)
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), f, f + h * 0.05f), size = Size(w, h * 0.07f))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Cassette
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Cassette(design: CassetteDesign, state: AuraUiState, width: Dp, progress: Float, motion: TapeMotion, sideB: Boolean, tape: Mixtape? = null) {
    val clear = design == CassetteDesign.CLEAR
    val art = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val colors = if (tape != null) design.bands else remember(state.albumPalette) {
        val p = state.albumPalette.ifEmpty { RGBColor.defaultPalette }
        // Printed ink on paper: never paler than the paper, never pure black
        List(3) { i -> ColorLab.toLch(p[i % p.size]).let { ColorLab.fromLch(it.l.coerceIn(0.42, 0.76), it.c, it.h).composeColor } }
    }
    // The clock moves all the time: it is read while drawing, so the pictures of shell, label and window are kept
    val at by rememberUpdatedState(progress)
    // Side B is the same tape seen from behind, so the packs swap places and turn the other way
    val well = remember(clear, sideB, motion) {
        Modifier.tapeWell(
            clear,
            { if (sideB) TapeGeometry.takeUp(at) else TapeGeometry.supply(at) },
            { if (sideB) TapeGeometry.supply(at) else TapeGeometry.takeUp(at) },
            { if (sideB) motion.right.floatValue else -motion.left.floatValue },
            { if (sideB) motion.left.floatValue else -motion.right.floatValue }
        )
    }
    val shell = remember(design) { Modifier.cassetteShell(design) }
    val roomy = clear && tape != null
    val label = remember(colors, clear, roomy) { Modifier.paperLabel(colors, clear, roomy) }
    val written = remember(tape?.ink) { tape?.ink?.let { Modifier.ink(it) } }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(shell))
        if (clear) {
            Box(Modifier.fillMaxSize().then(well))
            Box(Modifier.fillMaxSize().then(label))
        } else {
            Box(Modifier.fillMaxSize().then(label))
            Box(Modifier.fillMaxSize().then(well))
        }
        if (tape != null && !sideB && tape.ink.isNotEmpty() && written != null) Box(Modifier.fillMaxSize().then(written))
        LabelWriting(state, width, colors, art, sideB, clear, tape)
    }
}

/** Where a pen can write on the label, in cassette widths. */
internal val TapePaper = Rect(0.155f, 0.034f, 0.932f, 0.240f)

/** The printed bands of a cassette you filled yourself. */
private val CassetteDesign.bands get() = listOf(accent.lighter(0.24f), accent, accent.darker(0.20f))

/** What was written by hand, drawn as one smooth stroke per line. */
private fun Modifier.ink(lines: List<InkLine>): Modifier = drawWithCache {
    val w = size.width
    val pen = Stroke(w * 0.0095f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val strokes = lines.filter { it.points.size >= 2 }.map { l ->
        val p = l.points
        Color(l.color) to Path().apply {
            moveTo(p[0] * w, p[1] * w)
            if (p.size == 2) lineTo(p[0] * w + 0.1f, p[1] * w)
            for (i in 2 until p.size - 1 step 2) quadraticTo(p[i - 2] * w, p[i - 1] * w, (p[i - 2] + p[i]) / 2 * w, (p[i - 1] + p[i + 1]) / 2 * w)
            if (p.size > 2) lineTo(p[p.size - 2] * w, p[p.size - 1] * w)
        }
    }
    onDrawBehind { strokes.forEach { (c, path) -> drawPath(path, c, style = pen) } }
}

/** A mixtape lying on its own, wound back to the start. [writing] is the line under the pen right now. */
@Composable
internal fun MixtapeFace(tape: Mixtape, width: Dp, modifier: Modifier = Modifier, writing: InkLine? = null, hint: Boolean = false) {
    val design = CassetteDesign.byId(tape.shell)
    val clear = design == CassetteDesign.CLEAR
    val colors = design.bands
    val density = LocalDensity.current
    fun at(f: Float) = with(density) { (width * f).toSp() }
    Box(modifier.size(width, width * TapeGeometry.HEIGHT)) {
        Box(Modifier.fillMaxSize().cassetteShell(design))
        val well = Modifier.fillMaxSize().tapeWell(clear, { TapeGeometry.FULL }, { TapeGeometry.EMPTY }, { 12f }, { -20f })
        if (clear) Box(well)
        Box(Modifier.fillMaxSize().paperLabel(colors, clear, true))
        if (!clear) Box(well)
        if (tape.ink.isNotEmpty()) Box(Modifier.fillMaxSize().ink(tape.ink))
        if (writing != null) Box(Modifier.fillMaxSize().ink(listOf(writing)))
        SideLetter("A", width, colors[1])
        if (tape.ink.isEmpty() && writing == null) Box(Modifier.offset(width * 0.170f, width * 0.043f).size(width * 0.755f, width * 0.080f), contentAlignment = Alignment.BottomStart) {
            Text(
                if (hint) "Write here with your finger" else tape.name, color = Color(0xFF1F2B4D).copy(alpha = if (hint) 0.45f else 1f), fontFamily = Pen, fontWeight = FontWeight.Bold,
                fontSize = at(0.052f), lineHeight = at(0.078f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (!clear) Row(
            Modifier.offset(width * 0.080f, width * 0.428f).size(width * 0.84f, width * 0.076f), Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
            val print = TextStyle(color = Color(0xFF5B5348), fontSize = at(0.031f), lineHeight = at(0.036f), fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
            Text(if (tape.ink.isEmpty()) "Side A" else tape.name, Modifier.weight(1f), style = print, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (tape.songs.isNotEmpty()) Text(HeardMonth.words(tape.seconds), style = print)
        }
    }
}

/** Side letter in a printed box. */
@Composable
private fun SideLetter(letter: String, width: Dp, color: Color) = Box(
    Modifier.offset(width * 0.080f, width * 0.060f).size(width * 0.066f).clip(RoundedCornerShape(width * 0.010f)).background(color), contentAlignment = Alignment.Center
) {
    val density = LocalDensity.current
    fun at(f: Float) = with(density) { (width * f).toSp() }
    Text(letter, color = Color.White, fontSize = at(0.050f), lineHeight = at(0.052f), fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
}

private fun Modifier.cassetteShell(design: CassetteDesign): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val clear = design == CassetteDesign.CLEAR
    val base = design.shell
    val dark = base.red + base.green + base.blue < 1.2f
    val r = CornerRadius(w * 0.026f)
    val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
    // Thicker part at the bottom where the heads reach the tape
    val foot = Path().apply { moveTo(w * 0.185f, h); lineTo(w * 0.215f, h * 0.832f); lineTo(w * 0.785f, h * 0.832f); lineTo(w * 0.815f, h); close() }
    val fill = Brush.verticalGradient(listOf(base.lighter(if (dark) 0.14f else 0.25f), base, base.darker(0.14f)))
    onDrawBehind {
        drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(0f, w * 0.010f), size, r)
        if (clear) {
            drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.16f))), cornerRadius = r)
        } else {
            drawRoundRect(fill, cornerRadius = r)
            clipPath(outline) { drawRect(DeckTexture.blasted, alpha = 0.6f) }
        }
        drawPath(foot, Color.White.copy(alpha = if (dark || clear) 0.07f else 0.30f))
        drawPath(foot, Color.Black.copy(alpha = 0.30f), style = Stroke(w * 0.0025f))
        drawLine(Color.White.copy(alpha = if (dark || clear) 0.28f else 0.85f), Offset(w * 0.216f, h * 0.832f + w * 0.0025f), Offset(w * 0.784f, h * 0.832f + w * 0.0025f), w * 0.0025f)
        // Locating holes and the head openings
        for (x in listOf(0.300f, 0.700f)) hole(Offset(w * x, h * 0.918f), w * 0.0165f)
        for (x in listOf(0.405f, 0.595f)) {
            val s = w * 0.022f
            drawRoundRect(Color.Black.copy(alpha = 0.85f), Offset(w * x - s / 2, h * 0.905f - s / 2), Size(s, s), CornerRadius(s * 0.15f))
        }
        screw(Offset(w * 0.5f, h * 0.905f), w * 0.0135f, 25f)
        screw(Offset(w * 0.034f, h * 0.055f), w * 0.0135f, 70f)
        screw(Offset(w * 0.966f, h * 0.055f), w * 0.0135f, 10f)
        screw(Offset(w * 0.034f, h * 0.945f), w * 0.0135f, -20f)
        screw(Offset(w * 0.966f, h * 0.945f), w * 0.0135f, 48f)
        drawRoundRect(Color.White.copy(alpha = if (dark) 0.26f else 0.6f), Offset(w * 0.0015f, w * 0.0015f), Size(w - w * 0.003f, h - w * 0.003f), r, Stroke(w * 0.003f))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)), h * 0.97f, h), Offset(w * 0.02f, h * 0.97f), Size(w * 0.96f, h * 0.03f))
    }
}

private fun DrawScope.hole(c: Offset, r: Float) {
    drawCircle(Color.White.copy(alpha = 0.30f), r, c + Offset(0f, r * 0.12f))
    drawCircle(Color(0xFF050506), r, c)
}

private fun DrawScope.screw(c: Offset, r: Float, turn: Float) {
    drawCircle(Color.Black.copy(alpha = 0.45f), r * 1.22f, c)
    drawCircle(Brush.verticalGradient(listOf(Color(0xFFF1F2F4), Color(0xFF7F858D)), c.y - r, c.y + r), r, c)
    rotate(turn, c) {
        drawLine(Color(0xFF33363B), c - Offset(r * 0.62f, 0f), c + Offset(r * 0.62f, 0f), r * 0.26f)
        drawLine(Color(0xFF33363B), c - Offset(0f, r * 0.62f), c + Offset(0f, r * 0.62f), r * 0.26f)
    }
}

private fun Modifier.paperLabel(colors: List<Color>, clear: Boolean, roomy: Boolean = false): Modifier = drawWithCache {
    val w = size.width
    val left = w * 0.062f
    val top = w * 0.030f
    val bottom = if (clear) w * (if (roomy) 0.252f else 0.200f) else w * 0.505f
    val r = CornerRadius(w * 0.014f)
    val area = Size(w - left * 2, bottom - top)
    val clip = Path().apply { addRoundRect(RoundRect(Rect(Offset(left, top), area), r)) }
    val paper = Brush.verticalGradient(listOf(Color(0xFFFBF6E9), Color(0xFFF0E8D5)), top, bottom)
    onDrawBehind {
        drawRoundRect(Color.Black.copy(alpha = 0.30f), Offset(left, top + w * 0.003f), area, r)
        clipPath(clip) {
            drawRect(paper)
            drawRect(DeckTexture.blasted, alpha = 0.35f)
            // Writing lines
            for (y in listOf(0.110f, 0.174f)) drawLine(Color(0xFF8FA3B5).copy(alpha = 0.65f), Offset(w * 0.165f, w * y), Offset(w * 0.93f, w * y), w * 0.0016f)
            if (!clear) {
                // Three printed bands run behind the window
                val band = w * 0.052f
                colors.forEachIndexed { i, c -> drawRect(c, Offset(left, w * 0.252f + band * i), Size(area.width, band + 1f)) }
                drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.10f)), w * 0.252f, w * 0.408f), Offset(left, w * 0.252f), Size(area.width, w * 0.156f))
            } else {
                colors.forEachIndexed { i, c -> drawRect(c, Offset(left + area.width / 3 * i, bottom - w * 0.012f), Size(area.width / 3 + 1f, w * 0.012f)) }
            }
        }
        drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(left, top), area, r, Stroke(w * 0.0015f))
    }
}

/** The two tape packs and hubs, through the label window or, on the clear cassette, the whole shell. */
private fun Modifier.tapeWell(clear: Boolean, leftSize: () -> Float, rightSize: () -> Float, leftTurn: () -> Float, rightTurn: () -> Float): Modifier = drawWithCache {
    val w = size.width
    val cy = TapeGeometry.REEL_Y * w
    val l = Offset(TapeGeometry.LEFT_X * w, cy)
    val r = Offset(TapeGeometry.RIGHT_X * w, cy)
    val half = w * 0.098f
    val window = Rect(l.x - w * 0.112f, cy - half, r.x + w * 0.112f, cy + half)
    val corner = CornerRadius(half)
    val clip = Path().apply { if (clear) addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(w * 0.026f))) else addRoundRect(RoundRect(window, corner)) }
    val rollerY = size.height - w * 0.052f
    val rollerL = Offset(w * 0.060f, rollerY)
    val rollerR = Offset(w * 0.940f, rollerY)
    val floor = Brush.verticalGradient(listOf(Color(0xFF1B1D20), Color(0xFF34373C)), window.top, window.bottom)
    val shade = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), window.top, window.top + w * 0.035f)
    val woundL = wound(l)
    val woundR = wound(r)
    val core = TapeGeometry.CORE * w
    val face = Brush.verticalGradient(listOf(Color(0xFFFFFDF6), Color(0xFFD6D0C2)), cy - core, cy + core)
    val s = w * 0.020f
    fun cap(c: Offset) = Brush.radialGradient(listOf(Color(0xFFF4F5F7), Color(0xFF8D939C), Color(0xFF50555D)), c - Offset(s * 0.35f, s * 0.4f), s * 1.5f)
    val capL = cap(l)
    val capR = cap(r)
    onDrawBehind {
        val leftR = leftSize()
        val rightR = rightSize()
        if (!clear) {
            drawRoundRect(Color.White.copy(alpha = 0.75f), window.topLeft + Offset(0f, w * 0.003f), window.size, corner)
            drawRoundRect(Color.Black.copy(alpha = 0.55f), window.topLeft - Offset(0f, w * 0.002f), window.size, corner)
        }
        clipPath(clip) {
            if (!clear) drawRect(floor, window.topLeft, window.size)
            else {
                // Tape runs from the left pack round the rollers to the right pack
                val brown = Color(0xFF3A2820)
                val t = w * 0.0040f
                drawLine(brown, l + Offset(-leftR * w * 0.995f, w * 0.02f), rollerL + Offset(-w * 0.016f, 0f), t)
                drawLine(brown, rollerL + Offset(0f, w * 0.016f), rollerR + Offset(0f, w * 0.016f), t)
                drawLine(brown, r + Offset(rightR * w * 0.995f, w * 0.02f), rollerR + Offset(w * 0.016f, 0f), t)
                for (c in listOf(rollerL, rollerR)) {
                    drawCircle(Color(0xFFEDEAE0), w * 0.016f, c)
                    drawCircle(Color(0xFF9FA5AD), w * 0.005f, c)
                }
            }
            pack(l, leftR * w, w, woundL)
            pack(r, rightR * w, w, woundR)
            hub(l, w, leftTurn(), face, capL)
            hub(r, w, rightTurn(), face, capR)
            if (!clear) {
                drawRect(shade, window.topLeft, Size(window.width, w * 0.035f))
                drawRect(Color.White.copy(alpha = 0.05f), window.topLeft, Size(window.width, half * 0.9f))
            }
        }
        if (!clear) {
            // Scale printed on the window
            for (i in 0..6) {
                val x = window.center.x + (i - 3) * w * 0.022f
                val tall = if (i % 3 == 0) 0.020f else 0.012f
                drawLine(Color.White.copy(alpha = 0.60f), Offset(x, window.bottom - w * 0.008f), Offset(x, window.bottom - w * (0.008f + tall)), w * 0.0022f)
            }
        }
    }
}

/** Wound layers catch the light in two soft wedges that stay still as the reel turns. */
private fun wound(c: Offset) = Brush.sweepGradient(
    0f to Color(0xFF3A2820), 0.12f to Color(0xFF7C5B49), 0.22f to Color(0xFF3A2820), 0.50f to Color(0xFF2B1C16),
    0.62f to Color(0xFF6B4D3D), 0.74f to Color(0xFF33231C), 1f to Color(0xFF3A2820), center = c
)

private fun DrawScope.pack(c: Offset, r: Float, w: Float, layers: Brush) {
    drawCircle(Color.Black.copy(alpha = 0.45f), r + w * 0.004f, c + Offset(0f, w * 0.004f))
    drawCircle(Color(0xFF33231C), r, c)
    drawCircle(layers, r - w * 0.0015f, c)
    var g = TapeGeometry.CORE * w + w * 0.008f
    var i = 0
    while (g < r) {
        drawCircle(Color.Black.copy(alpha = if (i % 4 == 0) 0.22f else 0.10f), g, c, style = Stroke(w * 0.0014f))
        g += w * 0.0058f
        i++
    }
    drawCircle(Color.White.copy(alpha = 0.16f), r - w * 0.001f, c, style = Stroke(w * 0.0018f))
}

private fun DrawScope.hub(c: Offset, w: Float, turn: Float, face: Brush, cap: Brush) {
    val core = TapeGeometry.CORE * w
    val hole = TapeGeometry.HOLE * w
    drawCircle(face, core, c)
    drawCircle(Color.Black.copy(alpha = 0.30f), core, c, style = Stroke(w * 0.002f))
    rotate(turn, c) {
        // Clamp where the tape is fixed, so you can see the hub turning
        drawArc(Color.Black.copy(alpha = 0.22f), -14f, 28f, false, c - Offset(core * 0.83f, core * 0.83f), Size(core * 1.66f, core * 1.66f), style = Stroke(core * 0.17f))
        for (a in listOf(120f, 240f)) rotate(a, c) { drawCircle(Color.Black.copy(alpha = 0.18f), core * 0.07f, c + Offset(core * 0.83f, 0f)) }
        drawCircle(Color(0xFF08090A), hole, c)
        for (i in 0..5) rotate(i * 60f, c) {
            drawRoundRect(Color(0xFFF1ECDF), Offset(c.x - w * 0.0075f, c.y - hole - w * 0.001f), Size(w * 0.015f, w * 0.020f), CornerRadius(w * 0.003f))
        }
        // The player's own drive shaft
        for (i in 0..2) rotate(i * 120f + 30f, c) {
            drawRoundRect(Color(0xFF7C828B), Offset(c.x - w * 0.005f, c.y - w * 0.031f), Size(w * 0.010f, w * 0.024f), CornerRadius(w * 0.003f))
        }
    }
    val s = w * 0.020f
    drawCircle(cap, s, c)
    drawCircle(Color.Black.copy(alpha = 0.40f), hole, c, style = Stroke(w * 0.003f))
}

@Composable
private fun LabelWriting(state: AuraUiState, width: Dp, colors: List<Color>, art: ImageBitmap?, sideB: Boolean, clear: Boolean, tape: Mixtape? = null) {
    val density = LocalDensity.current
    fun at(f: Float) = with(density) { (width * f).toSp() }
    val ink = Color(0xFF1F2B4D)
    val print = Color(0xFF5B5348)
    @Composable
    fun line(text: String, y: Float, size: Float, end: Float, color: Color = ink) = Box(
        Modifier.offset(width * 0.170f, width * y).size(width * (end - 0.170f), width * 0.080f), contentAlignment = Alignment.BottomStart
    ) {
        // People write smaller when a title is long; past that it ends in dots
        val room = (end - 0.170f) / (text.length * size * 0.50f)
        val fit = size * room.coerceIn(0.68f, 1f)
        Text(text, color = color, fontFamily = Pen, fontWeight = FontWeight.Bold, fontSize = at(fit), lineHeight = at(size * 1.5f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

    SideLetter(if (sideB) "B" else "A", width, colors[if (tape != null) 1 else 0])

    val track = state.currentTrack
    val showArt = art != null && !sideB && tape == null
    // On a mixtape side B lists what comes after this song
    val after = tape?.songs?.let { all -> val at = all.indexOfFirst { it.title.equals(track?.title, true) }; all.drop(at + 1).take(2).map { it.title to it.artist } }
    val end = if (showArt) 0.765f else 0.930f
    if (sideB) {
        val next = after ?: state.upcomingTracks.take(2).map { it.title to it.artist }
        if (next.isEmpty()) {
            line(if (tape != null) "That was the last song" else "Nothing queued yet", 0.043f, 0.046f, end)
            line(if (tape != null) tape.name else "Your next songs show up here", 0.109f, 0.038f, end)
        } else next.forEachIndexed { i, (title, artist) -> line("${i + 1}. $title - $artist", 0.044f + i * 0.065f, 0.042f, end) }
    } else if (tape != null) {
        if (tape.ink.isEmpty()) line(tape.name, 0.043f, 0.052f, end)
        Box(Modifier.offset(width * 0.40f, width * 0.25f).size(width * 0.20f).artSpot(CoverDeckStyle.CASSETTE.name)) // where the cover lands when the phone closes
    } else {
        line(track?.title ?: "Blank tape", 0.043f, 0.052f, end)
        line(track?.artist ?: "Play a song to fill it", 0.109f, 0.040f, end)
    }
    if (showArt) Box(
        Modifier.offset(width * 0.785f, width * 0.040f).size(width * 0.143f)
            .drawBehind { drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, size.height * 0.02f)) }
            .background(Color.White).padding(width * 0.004f)
    ) { Image(art, "Album cover", Modifier.fillMaxSize().artSpot(CoverDeckStyle.CASSETTE.name), contentScale = ContentScale.Crop) }

    if (!clear) Row(
        Modifier.offset(width * 0.080f, width * 0.428f).size(width * 0.84f, width * 0.076f),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
    ) {
        val album = track?.album.orEmpty()
        val style = TextStyle(fontFeatureSettings = "tnum")
        Text(
            if (sideB) (if (tape != null) tape.name else if (state.upcomingTracks.isEmpty()) "Side B" else state.upcomingTitle) else if (tape != null && track != null) "${track.title} - ${track.artist}" else album.ifBlank { "Side A" }, color = print, fontSize = at(0.031f), lineHeight = at(0.036f), fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
        )
        if (track != null) Text(formatPlaybackTime(state.duration), color = print, fontSize = at(0.031f), lineHeight = at(0.036f), fontWeight = FontWeight.SemiBold, style = style)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Counter, meters and display
// ---------------------------------------------------------------------------------------------------------------------

/** A window let into the body: dark lip above, light lip below. */
private fun DrawScope.inset(fill: Brush, corner: Float, light: Float = 0.5f) {
    val t = size.width.coerceAtMost(size.height * 3) * 0.008f
    val r = CornerRadius(corner)
    drawRoundRect(Color.Black.copy(alpha = 0.40f), Offset(0f, -t), size, r)
    drawRoundRect(Color.White.copy(alpha = light), Offset(0f, t), size, r)
    drawRoundRect(fill, cornerRadius = r)
}

private fun DrawScope.innerShade(corner: Float, strength: Float = 0.45f) {
    val clip = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }
    clipPath(clip) { drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = strength), Color.Transparent), 0f, size.height * 0.22f), size = Size(size.width, size.height * 0.22f)) }
}

/** Three number wheels. The last one creeps round with the tape and carries the others over. */
@Composable
private fun TapeCounter(design: CassetteDesign, value: Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val shown by animateFloatAsState(value, tween(130, easing = androidx.compose.animation.core.LinearEasing), label = "counter")
    Box(modifier.semantics { contentDescription = "Tape counter ${value.toInt()}" }.drawWithCache {
        val h = size.height
        val style = TextStyle(color = Color(0xFFF6F3EA), fontSize = (h * 0.44f).toSp(), fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
        val last = style.copy(color = Color(0xFFFFFFFF))
        val digits = List(10) { measurer.measure("$it", style) }
        val lastDigits = List(10) { measurer.measure("$it", last) }
        onDrawBehind {
            inset(Brush.verticalGradient(listOf(Color(0xFF0B0C0E), Color(0xFF24272B))), h * 0.14f, if (design.lightInk && design == CassetteDesign.CLEAR) 0.2f else 0.5f)
            val pad = h * 0.14f
            val gap = size.width * 0.022f
            val cell = Size((size.width - pad * 2 - gap * 2) / 3, h - pad * 2)
            for (place in 0..2) {
                val unit = when (place) { 0 -> 100f; 1 -> 10f; else -> 1f }
                val raw = shown.coerceAtLeast(0f) / unit
                val whole = floor(raw)
                // A higher wheel only turns while the one below it goes from 9 to 0
                val roll = if (place == 2) raw - whole else ((raw - whole) * unit - (unit - 1f)).coerceIn(0f, 1f)
                val x = pad + (cell.width + gap) * place
                val base = if (place == 2) design.accent.darker(if (design == CassetteDesign.CLEAR) 0.45f else 0.10f) else Color(0xFF17191C)
                drawRect(Brush.verticalGradient(listOf(base.darker(0.65f), base.lighter(0.16f), base.lighter(0.16f), base.darker(0.65f)), pad, pad + cell.height), Offset(x, pad), cell)
                clipRect(x, pad, x + cell.width, pad + cell.height) {
                    for (k in 0..1) {
                        val n = ((whole.toInt() + k) % 10)
                        val t = (if (place == 2) lastDigits else digits)[n]
                        drawText(t, topLeft = Offset(x + (cell.width - t.size.width) / 2, pad + (cell.height - t.size.height) / 2 + (k - roll) * cell.height * 0.86f))
                    }
                }
                drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.60f), 0.25f to Color.Transparent, 0.75f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.60f), startY = pad, endY = pad + cell.height), Offset(x, pad), cell)
            }
        }
    })
}

@Composable
private fun NeedleMeter(design: CassetteDesign, name: String, level: () -> Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val warm = design == CassetteDesign.SEVENTIES
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val corner = h * 0.14f
        val face = if (warm) listOf(Color(0xFFFFEBC0), Color(0xFFF4C987)) else listOf(Color(0xFFFFFBEF), Color(0xFFEFE6CF))
        val ink = Color(0xFF2A2521)
        val pivot = Offset(w / 2, h * if (warm) 2.30f else 1.35f)
        val reach = h * if (warm) 1.94f else 1.02f
        val sweep = if (warm) 35f else 36f
        val label = measurer.measure(name, TextStyle(color = ink.copy(alpha = 0.75f), fontSize = (h * 0.17f).toSp(), fontWeight = FontWeight.Bold))
        val clip = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }
        fun ray(angle: Float, r: Float) = pivot + Offset(sin(angle * PI / 180).toFloat(), -cos(angle * PI / 180).toFloat()) * r
        val paper = Brush.verticalGradient(face)
        val glint = Path().apply { moveTo(w * 0.62f, 0f); lineTo(w * 0.86f, 0f); lineTo(w * 0.60f, h); lineTo(w * 0.36f, h); close() }
        onDrawBehind {
            inset(paper, corner)
            val box = Rect(pivot - Offset(reach, reach), Size(reach * 2, reach * 2))
            drawArc(ink, -90f - sweep, sweep * 1.36f, false, box.topLeft, box.size, style = Stroke(h * 0.014f))
            drawArc(Color(0xFFCB2B1C), -90f + sweep * 0.36f, sweep * 0.64f, false, box.topLeft, box.size, style = Stroke(h * 0.050f))
            for (i in 0..10) {
                val a = -sweep + sweep * 2 * i / 10
                drawLine(if (a > sweep * 0.36f) Color(0xFFCB2B1C) else ink, ray(a, reach), ray(a, reach + h * if (i % 2 == 0) 0.10f else 0.06f), h * 0.016f)
            }
            drawText(label, topLeft = Offset(h * 0.13f, h * 0.90f - label.size.height))
            clipPath(clip) {
                val a = -sweep * 1.06f + sweep * 2.05f * level().coerceIn(0f, 1f)
                drawLine(Color.Black.copy(alpha = 0.22f), pivot + Offset(h * 0.03f, h * 0.03f), ray(a, reach * 1.05f) + Offset(h * 0.03f, h * 0.03f), h * 0.020f)
                drawLine(Color(0xFF17130F), pivot, ray(a, reach * 1.05f), h * 0.020f, StrokeCap.Round)
                if (!warm) drawCircle(Color(0xFF2B2622), h * 0.44f, Offset(w / 2, h * 1.32f))
            }
            innerShade(corner, 0.30f)
            drawPath(glint, Color.White.copy(alpha = 0.16f))
        }
    })
}

@Composable
private fun LightMeter(design: CassetteDesign, motion: TapeMotion, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    Box(modifier.drawWithCache {
        val h = size.height
        val corner = h * 0.14f
        val names = listOf("L", "R").map { measurer.measure(it, TextStyle(color = Color(0xFFC9CDD3), fontSize = (h * 0.17f).toSp(), fontWeight = FontWeight.Bold)) }
        val back = Brush.verticalGradient(listOf(Color(0xFF0C0D0F), Color(0xFF1E2024)))
        val start = h * 0.42f
        val count = 14
        val tall = h * 0.26f
        val top = floatArrayOf(h * 0.18f, h * 0.56f)
        val colors = List(count) { i -> if (i >= 12) Color(0xFFF0472F) else if (i >= 9) Color(0xFFF6B838) else if (design == CassetteDesign.CLEAR) Color(0xFF57C2B2) else Color(0xFF7CC653) }
        val lamps = top.map { y -> colors.map { c -> Brush.verticalGradient(listOf(c.lighter(0.35f), c), y, y + tall) } }
        onDrawBehind {
            inset(back, corner, if (design == CassetteDesign.CLEAR) 0.2f else 0.5f)
            val gap = size.width * 0.010f
            val each = (size.width - start - h * 0.20f - gap * (count - 1)) / count
            for (row in 0..1) {
                val y = top[row]
                drawText(names[row], topLeft = Offset(h * 0.17f, y + tall / 2 - names[row].size.height / 2))
                val lit = (if (row == 0) motion.levelLeft else motion.levelRight).floatValue * count
                for (i in 0 until count) {
                    val c = colors[i]
                    val on = (lit - i).coerceIn(0f, 1f)
                    val at = Offset(start + i * (each + gap), y)
                    drawRoundRect(c.darker(0.76f), at, Size(each, tall), CornerRadius(each * 0.16f))
                    if (on > 0.02f) drawRoundRect(lamps[row][i], at, Size(each, tall), CornerRadius(each * 0.16f), alpha = on)
                }
            }
            innerShade(corner)
        }
    })
}

@Composable
private fun TapeDisplay(design: CassetteDesign, state: AuraUiState, notice: String?, sideB: Boolean, modifier: Modifier, onConnect: () -> Unit) {
    val lcd = design == CassetteDesign.BLUE || design == CassetteDesign.SPORT
    val ink = design.glassInk
    val soft = ink.copy(alpha = if (lcd) 0.72f else 0.66f)
    BoxWithConstraints(modifier.drawBehind {
        val corner = size.height * 0.11f
        inset(
            Brush.verticalGradient(if (lcd) listOf(design.glass.darker(0.10f), design.glass.lighter(0.10f)) else listOf(design.glass, design.glass.lighter(0.07f))),
            corner, if (design == CassetteDesign.CLEAR || design == CassetteDesign.SEVENTIES) 0.20f else 0.5f
        )
        innerShade(corner, if (lcd) 0.24f else 0.6f)
    }, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val h = maxHeight
        fun at(f: Float) = with(density) { (h * f).toSp() }
        val small = TextStyle(color = soft, fontSize = at(0.145f), lineHeight = at(0.17f), fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
        if (!state.hasActiveTrack) {
            val ready = state.isNotificationAccessEnabled
            Row(Modifier.fillMaxSize().padding(horizontal = h * 0.20f), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(notice ?: if (ready) "Ready to play" else "No music yet", color = ink, fontSize = at(0.23f), lineHeight = at(0.28f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (ready) "Or play a song in any app" else "Connect once, no login needed", style = small, maxLines = 2)
                }
                Text(
                    if (ready) "Play Spotify" else "Connect Spotify", color = Color.Black, fontSize = at(0.17f), lineHeight = at(0.20f), fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(Color(0xFF1ED760)).clickable(onClick = onConnect).padding(horizontal = h * 0.19f, vertical = h * 0.13f)
                )
            }
            return@BoxWithConstraints
        }
        Column(Modifier.fillMaxSize().padding(start = h * 0.17f, end = h * 0.17f, top = h * 0.10f, bottom = h * 0.10f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val line = state.activeLyricIndex?.let { state.currentLyrics.getOrNull(it) }?.takeIf { it.text.isNotBlank() }
                val big = TextStyle(color = ink, fontSize = at(0.225f), lineHeight = at(0.275f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                if (notice != null) Text(notice, style = big, maxLines = 1)
                else if (line != null) {
                    val sung = line.words.count { state.effectiveLyricTime >= it.startTime - 0.05 }
                    val text = remember(line, sung, design) {
                        buildAnnotatedString {
                            line.words.forEachIndexed { i, w ->
                                withStyle(SpanStyle(color = if (i < sung) ink else ink.copy(alpha = if (lcd) 0.50f else 0.46f))) { append(w.text) }
                                if (i < line.words.lastIndex) append(" ")
                            }
                        }
                    }
                    Text(text, style = big, maxLines = 2, overflow = TextOverflow.Ellipsis)
                } else Text(if (state.isFetchingLyrics) "Finding lyrics…" else state.currentTrack?.title.orEmpty(), style = big, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(formatPlaybackTime(state.currentTime), style = small)
                Text(if (sideB) "Side B" else "Side A", style = small)
                Text("-" + formatPlaybackTime(max(0.0, state.duration - state.currentTime)), style = small)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Keys
// ---------------------------------------------------------------------------------------------------------------------

private enum class KeyGlyph { REWIND, PLAY, FORWARD, STOP, STYLE }

@Composable
private fun KeyBed(design: CassetteDesign, modifier: Modifier, keys: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(modifier.drawBehind {
        inset(Brush.verticalGradient(listOf(Color(0xFF050506), Color(0xFF16181B))), size.height * 0.08f, if (design == CassetteDesign.CLEAR || design == CassetteDesign.SEVENTIES) 0.2f else 0.5f)
    }) {
        val gap = maxWidth * 0.010f
        Row(Modifier.fillMaxSize().padding(gap), Arrangement.spacedBy(gap)) { keys(Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun PianoKey(
    design: CassetteDesign,
    modifier: Modifier,
    description: String,
    legend: String,
    glyph: KeyGlyph,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    onTap: () -> Unit,
    onHold: (() -> Unit)? = null,
    onHoldEnd: () -> Unit = {},
    latched: Boolean = false,
    special: Boolean = false
) {
    val measurer = rememberTextMeasurer()
    var down by remember { mutableStateOf(false) }
    val travel by animateFloatAsState(
        if (down) 1f else if (latched) 0.72f else 0f,
        if (down) spring(1f, 3000f) else spring(0.45f, 900f), label = "key"
    )
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    val tap by rememberUpdatedState(onTap)
    val hold by rememberUpdatedState(onHold)
    val holdEnd by rememberUpdatedState(onHoldEnd)

    val face = if (special) design.accent else design.key
    val ink = when {
        special -> if (design == CassetteDesign.CLEAR) Color(0xFF0E2320) else Color.White
        else -> design.keyInk
    }
    Box(
        modifier
            .semantics { contentDescription = description; onClick { onTap(); true } }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    first.consume()
                    down = true
                    press()
                    suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.lift(): Boolean {
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: return false
                            if (c.isConsumed) return false // the deck is being swiped away
                            if (!c.pressed) return c.position.x in 0f..size.width.toFloat() && c.position.y in -size.height * 0.3f..size.height * 1.3f
                        }
                    }
                    try {
                        val canHold = hold != null
                        val quick = if (canHold) withTimeoutOrNull(340) { lift() } else lift()
                        if (quick == null) {
                            hold?.invoke()
                            lift()
                        } else if (quick) tap()
                    } finally {
                        down = false
                        holdEnd()
                    }
                    release()
                }
            }
            .drawWithCache {
                val w = size.width
                val h = size.height
                val text = measurer.measure(legend, TextStyle(color = ink.copy(alpha = 0.85f), fontSize = (w * if (legend.length > 6) 0.118f else 0.145f).toSp(), fontWeight = FontWeight.Bold))
                onDrawBehind {
                    val t = travel.coerceIn(0f, 1.1f)
                    // Hinged at the back: as it goes down the front lip disappears and the top falls into shade
                    val lip = h * 0.155f * (1f - t * 0.80f)
                    val top = h * 0.050f * t
                    val body = Size(w, h - top - lip)
                    val r = CornerRadius(w * 0.085f)
                    val c = face.darker(0.10f * t)
                    drawRoundRect(Brush.verticalGradient(listOf(c.darker(0.32f), c.darker(0.55f)), h - lip * 1.6f, h), Offset(0f, h * 0.4f), Size(w, h * 0.6f), r)
                    drawRoundRect(Brush.verticalGradient(listOf(c.darker(0.10f), c, c.lighter(0.18f)), top, top + body.height), Offset(0f, top), body, r)
                    if (design == CassetteDesign.CHROME || design == CassetteDesign.BLUE) drawRoundRect(DeckTexture.brushed, Offset(0f, top), body, r, alpha = 0.55f)
                    // Finger hollow
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.12f), Color.White.copy(alpha = 0.14f)), top + body.height * 0.52f, top + body.height * 0.95f),
                        Offset(w * 0.10f, top + body.height * 0.52f), Size(w * 0.80f, body.height * 0.41f), CornerRadius(w * 0.10f)
                    )
                    drawRoundRect(Color.White.copy(alpha = 0.42f * (1f - t * 0.6f)), Offset(w * 0.008f, top + w * 0.008f), Size(w * 0.984f, body.height - w * 0.016f), r, Stroke(w * 0.014f))
                    drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.42f * t), Color.Transparent), top, top + body.height * 0.35f), Offset(0f, top), Size(w, body.height * 0.35f), r)
                    drawText(text, topLeft = Offset((w - text.size.width) / 2, top + body.height * 0.115f))
                    drawKeyGlyph(glyph, Offset(w / 2, top + body.height * 0.44f), w * 0.15f, ink)
                    if (glyph == KeyGlyph.PLAY) {
                        val lamp = Offset(w / 2, top + body.height * 0.78f)
                        drawCircle(Color.Black.copy(alpha = 0.40f), w * 0.058f, lamp)
                        drawCircle(if (latched) design.accent else design.accent.darker(0.62f), w * 0.044f, lamp)
                        if (latched) drawCircle(Color.White.copy(alpha = 0.75f), w * 0.016f, lamp - Offset(w * 0.012f, w * 0.014f))
                    }
                }
            }
    )
}

private fun DrawScope.drawKeyGlyph(glyph: KeyGlyph, c: Offset, s: Float, color: Color) {
    fun tri(x: Float, dir: Float, k: Float = 1f) = drawPath(Path().apply {
        moveTo(x, c.y - s * 0.72f * k); lineTo(x + dir * s * 1.1f * k, c.y); lineTo(x, c.y + s * 0.72f * k); close()
    }, color)
    when (glyph) {
        KeyGlyph.REWIND -> { tri(c.x + s * 1.1f, -1f); tri(c.x, -1f) }
        KeyGlyph.FORWARD -> { tri(c.x - s * 1.1f, 1f); tri(c.x, 1f) }
        KeyGlyph.PLAY -> tri(c.x - s * 0.62f, 1f, 1.2f)
        KeyGlyph.STOP -> {
            drawPath(Path().apply { moveTo(c.x - s * 0.85f, c.y + s * 0.02f); lineTo(c.x, c.y - s * 0.82f); lineTo(c.x + s * 0.85f, c.y + s * 0.02f); close() }, color)
            drawRect(color, Offset(c.x - s * 0.85f, c.y + s * 0.28f), Size(s * 1.7f, s * 0.40f))
        }
        KeyGlyph.STYLE -> {
            val st = Stroke(s * 0.20f)
            drawRoundRect(color, Offset(c.x - s * 1.15f, c.y - s * 0.75f), Size(s * 2.3f, s * 1.5f), CornerRadius(s * 0.22f), st)
            for (d in listOf(-0.48f, 0.48f)) drawCircle(color, s * 0.25f, c + Offset(s * d, 0f), style = Stroke(s * 0.17f))
        }
    }
}
