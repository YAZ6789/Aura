package com.aura.foldmusic.ui.screens.decks

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LiveBeat
import com.aura.foldmusic.services.Mixtape
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.paced
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Everything that moves. Read only while drawing, so the screen is not rebuilt every frame. */
@Stable
internal class TapeMotion {
    val left = mutableFloatStateOf(0f)
    val right = mutableFloatStateOf(0f)
    val levelLeft = mutableFloatStateOf(0f)
    val levelRight = mutableFloatStateOf(0f)
    /** How far the speakers are thrown out: 1 is a hard beat, below 0 they swing back in. */
    val boom = mutableFloatStateOf(0f)
    /** The light of the last beat, which goes out more slowly than the cone moves. */
    val flash = mutableFloatStateOf(0f)
    /** The wave of the last beat, from the rim of the speaker (0) until it is gone (1). */
    val wave = mutableFloatStateOf(1f)
    var velocity = 0f
}

/** What every tape machine can do: turn its reels, wind, let itself be turned by hand, and turn the tape over. */
@Stable
internal class TapeTransport(private val controller: AuraController, private val scope: CoroutineScope) {
    val motion = TapeMotion()
    /** -1 rewinding, 1 fast forward. */
    var wind by mutableIntStateOf(0)
        private set
    var isHeld by mutableStateOf(false)
        private set
    /** 0 is side A, 180 side B. */
    val flip = Animatable(0f)
    val isSideB get() = flip.targetValue > 90f

    private val now get() = controller.uiState.value
    private val on get() = now.glowSettings.hapticControls
    val haptics = controller.haptics
    fun progress(): Float = now.run { (currentTime / max(1.0, duration)).toFloat().coerceIn(0f, 1f) }

    /** A wind or a held reel belongs to the song it started on. */
    fun letGo() { if (wind != 0 || isHeld) { wind = 0; isHeld = false; controller.cancelScrubbing() } }

    fun startWind(dir: Int) { if (now.hasActiveTrack) { controller.beginScrubbing(); wind = dir } }

    fun endWind() {
        if (wind == 0) return
        wind = 0
        controller.endScrubbing(progress())
    }

    /** A finger turns a reel by [deg]; the song goes along. */
    fun turn(deg: Float) {
        if (!now.hasActiveTrack) return
        if (!isHeld) { isHeld = true; controller.beginScrubbing() }
        val s = now
        val p = progress()
        controller.scrubPreview(((s.currentTime + deg / 360.0 * 14.0) / max(1.0, s.duration)).toFloat())
        motion.left.floatValue = (motion.left.floatValue + deg * TapeGeometry.EMPTY / TapeGeometry.supply(p) * 1.6f) % 360f
        motion.right.floatValue = (motion.right.floatValue + deg * TapeGeometry.EMPTY / TapeGeometry.takeUp(p) * 1.6f) % 360f
    }

    fun release() {
        if (!isHeld) return
        isHeld = false
        haptics.buttonReleaseTick(on)
        controller.endScrubbing(progress())
    }

    fun tick() = haptics.vinylScratchTick(on)

    fun turnOver() {
        haptics.tapeFlipLatch(on)
        scope.launch { flip.animateTo(if (isSideB) 0f else 180f, tween(430, easing = FastOutSlowInEasing)) }
    }

    fun playOrPause() = when {
        !now.hasActiveTrack -> controller.connectSpotify()
        now.isPlaying -> { haptics.keyPop(on); controller.togglePlayPause() }
        else -> controller.togglePlayPause()
    }

    fun stopOr(still: () -> Unit) { if (now.isPlaying && now.hasActiveTrack) { haptics.keyPop(on); controller.togglePlayPause() } else still() }

    /** Runs only while something turns; when the tape has stopped and the needles rest, no frames are drawn. */
    suspend fun run(moving: () -> Boolean) {
        var held = 0f
        var ratio = 0f
        var winding = 0
        var swing = 0f
        var beat = 0L
        paced { dt ->
            val s = now
            val plays = s.isPlaying && s.hasActiveTrack
            val target = if (wind != 0) wind * 13f else if (plays && !isHeld) 1f else 0f
            motion.velocity += (target - motion.velocity) * (dt * if (wind != 0) 6f else 7f).coerceAtMost(1f)
            if (wind != winding) {
                winding = wind
                held = 0f
                ratio = progress()
            }
            if (wind != 0) {
                held += dt
                val secondsPerSecond = 7f + (held * 16f).coerceAtMost(38f)
                ratio = (ratio + wind * secondsPerSecond * dt / max(1.0, s.duration).toFloat()).coerceIn(0f, 0.995f)
                controller.scrubPreview(ratio)
                haptics.vinylScratchTick(s.glowSettings.hapticControls)
            }
            val p = progress()
            // Tape passes both reels at the same speed, so the smaller pack turns faster
            val step = motion.velocity * dt * 27f
            motion.left.floatValue = (motion.left.floatValue + step / TapeGeometry.supply(p)) % 360f
            motion.right.floatValue = (motion.right.floatValue + step / TapeGeometry.takeUp(p)) % 360f

            val live = plays && wind == 0
            val bands = LiveBeat.bands
            val half = bands.size / 2
            var low = 0f
            var high = 0f
            for (i in 0 until half) { low += bands[i] / half; high += bands[half + i] / half }
            fun follow(state: MutableFloatState, goal: Float) {
                val g = if (live) goal.coerceIn(0f, 1f) else 0f
                state.floatValue += (g - state.floatValue) * (dt * if (g > state.floatValue) 14f else 5f).coerceAtMost(1f)
            }
            follow(motion.levelLeft, LiveBeat.energy * 0.55f + LiveBeat.bass * 0.35f + low * 0.25f)
            follow(motion.levelRight, LiveBeat.energy * 0.65f + LiveBeat.bass * 0.15f + high * 0.40f)
            // A cone on a spring: a beat throws it out, and it swings past its place before it comes to rest
            // Heard straight from the source on every frame, as the edge lights do, or it would come late
            val sound = LiveBeat.sound
            val at = SystemClock.elapsedRealtime()
            val last = sound.lastBeat(at)
            val hit = if (at - last < 700L) sound.beat.strength * exp(-(at - last) / 95f) else 0f
            val push = if (live) (hit * 1.15f + sound.bass * 0.18f).coerceIn(0f, 1f) else 0f
            var out = motion.boom.floatValue
            repeat(4) { val t = dt / 4; swing += ((push - out) * 1_300f - swing * 26f) * t; out += swing * t }
            motion.boom.floatValue = out.coerceIn(-0.45f, 1.15f)
            motion.flash.floatValue = (if (live) hit else 0f).coerceAtLeast(motion.flash.floatValue * exp(-dt / 0.13f)).let { if (it < 0.01f) 0f else it }
            if (live && last != beat) { beat = last; motion.wave.floatValue = 0f }
            else if (motion.wave.floatValue < 1f) motion.wave.floatValue = (motion.wave.floatValue + dt / 0.40f).coerceAtMost(1f)
            moving() || abs(motion.velocity) > 0.01f || motion.levelLeft.floatValue > 0.004f || motion.levelRight.floatValue > 0.004f || abs(motion.boom.floatValue) > 0.004f || abs(swing) > 0.05f || motion.flash.floatValue > 0f || motion.wave.floatValue < 1f
        }
    }
}

@Composable
internal fun rememberTape(state: AuraUiState, controller: AuraController): TapeTransport {
    val scope = rememberCoroutineScope()
    val tape = remember(controller) { TapeTransport(controller, scope) }
    LaunchedEffect(state.currentTrack?.id) { tape.letGo() }
    DisposableEffect(Unit) { onDispose { tape.letGo() } }
    val seen by rememberUpdatedState(LocalSeen.current)
    val playing by rememberUpdatedState(state.isPlaying && state.hasActiveTrack)
    LaunchedEffect(tape) {
        val moving = { (playing && !tape.isHeld) || tape.wind != 0 }
        snapshotFlow { seen to moving() }.collectLatest { (inSight, _) -> if (inSight) tape.run(moving) }
    }
    return tape
}

/** The cassette in a machine: tap it to turn it over, turn a reel to move through the song. */
@Composable
internal fun CassetteInDoor(design: CassetteDesign, state: AuraUiState, tape: TapeTransport, mixtape: Mixtape?, width: Dp, spot: String) {
    val progress = (state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f)
    Box(
        Modifier
            .size(width, width * TapeGeometry.HEIGHT)
            .semantics { contentDescription = "Cassette. Tap to turn over, turn a reel to move through the song"; onClick { tape.turnOver(); true } }
            .tapeGestures(CassetteHubs, 0.17f, tape, mirrored = tape.isSideB, onTap = tape::turnOver)
            .graphicsLayer {
                rotationY = tape.flip.value
                cameraDistance = 26f * density
                // Lifts out of the door a little as it turns
                val lift = sin(tape.flip.value * PI / 180).toFloat()
                scaleX = 1f + 0.05f * lift
                scaleY = 1f + 0.05f * lift
            }
    ) {
        val back = tape.flip.value > 90f
        Box(Modifier.fillMaxSize().graphicsLayer { rotationY = if (back) 180f else 0f }) {
            Cassette(mixtape?.let { CassetteDesign.byId(it.shell) } ?: design, state, width, progress, tape.motion, back, mixtape, spot)
        }
    }
}

/** The mixtape in the machine, if there is one. */
@Composable
internal fun mixtapeIn(state: AuraUiState, controller: AuraController): Mixtape? {
    val all by controller.mixtapes.all.collectAsState()
    return state.glowSettings.tapeId.takeIf { it.isNotEmpty() }?.let { id -> all.firstOrNull { it.id == id } }
}

private val CassetteHubs = listOf(Offset(TapeGeometry.LEFT_X, TapeGeometry.REEL_Y), Offset(TapeGeometry.RIGHT_X, TapeGeometry.REEL_Y))

/** Turning one of the reels at [hubs] moves through the song, a tap is [onTap]. Places and [reach] are in widths. */
@Composable
internal fun Modifier.tapeGestures(hubs: List<Offset>, reach: Float, tape: TapeTransport, mirrored: Boolean, onTap: () -> Unit): Modifier {
    val flipped by rememberUpdatedState(mirrored)
    val tap by rememberUpdatedState(onTap)
    return pointerInput(tape) {
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false)
            val w = size.width.toFloat()
            val start = first.position / w
            val hub = hubs.minBy { (it - start).getDistance() }.takeIf { (it - start).getDistance() < reach }
            if (hub != null) first.consume()
            fun angle(p: Offset) = hub!!.let { (atan2(p.y / w - it.y, p.x / w - it.x) * 180 / PI).toFloat() }

            var last = if (hub != null) angle(first.position) else 0f
            var moved = false
            var since = 0f
            var lifted = false
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                if (!c.pressed) { lifted = !c.isConsumed; break } // taken: it was a hold that opened Settings
                if (!moved && (c.position - first.position).getDistance() > viewConfiguration.touchSlop) moved = true
                if (!moved || hub == null) continue
                c.consume()
                val a = angle(c.position)
                var d = a - last
                if (d > 180) d -= 360
                if (d < -180) d += 360
                last = a
                // Reels of a real tape turn counter-clockwise when it plays (clockwise seen from side B)
                tape.turn(if (flipped) d else -d)
                since += abs(d)
                if (since > 10f) { since = 0f; tape.tick() }
            }
            if (moved) tape.release() else if (lifted) tap()
        }
    }
}
