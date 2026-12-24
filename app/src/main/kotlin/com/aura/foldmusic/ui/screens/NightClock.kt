package com.aura.foldmusic.ui.screens

import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clipToBounds
import kotlin.math.roundToInt
import kotlin.math.max
import kotlin.math.exp
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.collectLatest
import com.aura.foldmusic.ui.components.paced
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.derivedStateOf
import androidx.compose.animation.animateColorAsState
import android.app.AlarmManager
import android.text.format.DateFormat
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraGlyph
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

/** Candle light: nothing blue, so it doesn't wake anyone. */
private val Ember = Color(0xFFFFB07A)

internal fun isNight(now: Calendar = Calendar.getInstance()) = now.get(Calendar.HOUR_OF_DAY).let { it >= 22 || it < 7 }

private val Cream = Color(0xFFFFE9D0)

/** How bright the screen itself is for a light this strong: careful at the low end, everything it has at the top. */
internal fun glassFor(light: Float) = (0.012f + light * light * 0.988f).coerceIn(0.012f, 1f)

/**
 * A clock and a lamp for the nightstand. Half folded, the upper half is a dim clock with the song that's on and the lower
 * half is the lamp. On the closed phone ([onCover]) the light rises from the bottom of the whole screen. A finger sliding
 * up and down makes it brighter and dimmer; a touch brings the few buttons it has.
 */
@Composable
internal fun NightClock(state: AuraUiState, controller: AuraController, upper: Dp, gap: Dp, modifier: Modifier = Modifier, onCover: Boolean = false) {
    val context = LocalContext.current
    val haptics = state.glowSettings.hapticControls
    val on = state.nightClock
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(60_000 - now % 60_000 + 20) } }
    // Where the finger wants the light, and the light itself, which follows closely but never in steps. Both are only
    // read while drawing, so a slide doesn't put the screen together again for every move.
    val wanted = remember { mutableFloatStateOf(state.glowSettings.nightLight) }
    val light = remember { mutableFloatStateOf(state.glowSettings.nightLight) }
    LaunchedEffect(Unit) {
        snapshotFlow { wanted.floatValue != light.floatValue }.collectLatest { behind ->
            if (behind) paced(120) { dt ->
                val left = wanted.floatValue - light.floatValue
                light.floatValue = if (abs(left) < 0.0015f) wanted.floatValue else light.floatValue + left * (1f - exp(-dt / 0.055f))
                light.floatValue != wanted.floatValue
            }
        }
    }
    var touched by remember { mutableIntStateOf(1) }
    var awake by remember { mutableStateOf(true) }
    LaunchedEffect(touched, on) { awake = true; delay(6_000); awake = false }
    val leave = { controller.haptics.mechanicalClick(haptics); controller.setNightClock(false) }
    BackHandler(enabled = on, onBack = leave)

    // The screen itself goes up and down too, and stays on until morning
    val window = LocalActivity.current?.window
    LaunchedEffect(window, on) {
        if (!on || window == null) return@LaunchedEffect
        window.decorView.keepScreenOn = true
        try {
            // The phone smooths this by itself; telling it more often than this only makes the slide stutter
            snapshotFlow { (glassFor(light.floatValue) * 200).roundToInt() }.conflate().collect { glass ->
                window.attributes = window.attributes.apply { screenBrightness = glass / 200f }
                delay(48)
            }
        } finally {
            window.attributes = window.attributes.apply { screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE }
            window.decorView.keepScreenOn = false
        }
    }

    // Everything wanders a little, so a whole night never leaves a mark on the screen
    val minutes = now / 60_000.0
    val driftX = (sin(minutes / 7) * 14).dp
    val driftY = (sin(minutes / 11) * 7).dp

    val clock = remember(now) {
        val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
        DateFormat.format(pattern, Date(now)).toString()
    }
    val date = remember(now) { DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEMMMMd"), Date(now)).toString() }
    val alarm = remember(now) {
        runCatching { context.getSystemService(AlarmManager::class.java).nextAlarmClock?.triggerTime }.getOrNull()
            ?.takeIf { it - now in 0..20 * 3_600_000L }?.let { DateFormat.getTimeFormat(context).format(Date(it)) }
    }

    val slide = Modifier.semantics { contentDescription = "Lamp. Slide up or down" }.pointerInput(onCover) {
        val edge = PlayerSwitcher.EDGE.toPx() // from the bottom of the outer screen, a finger swipes up to the other players
        awaitEachGesture {
            val down = awaitFirstDown()
            if (onCover && down.position.y > size.height - edge) return@awaitEachGesture
            var last = down.position.y
            var slid = false
            var mark = (wanted.floatValue * 20).toInt()
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                if (!c.pressed) break
                if (abs(c.position.y - down.position.y) > viewConfiguration.touchSlop) slid = true
                if (slid) {
                    val before = wanted.floatValue
                    val next = (before - (c.position.y - last) / size.height * if (onCover) 1.7f else 1.25f).coerceIn(0f, 1f)
                    wanted.floatValue = next
                    val notch = (next * 20).toInt()
                    if (next != before && (next == 0f || next == 1f)) controller.haptics.menuBoundaryBump(haptics)
                    else if (notch != mark) controller.haptics.faderDetent(haptics)
                    mark = notch
                    c.consume()
                }
                last = c.position.y
            }
            touched++
            if (slid) controller.updateGlowSettings { it.copy(nightLight = wanted.floatValue) }
        }
    }

    // What is written on the light has to be read on it: amber on black, cream on brown, brown on bright
    val step by remember { derivedStateOf { if (light.floatValue < 0.36f) 0 else if (light.floatValue < 0.68f) 1 else 2 } }
    val ink by animateColorAsState(when (step) { 0 -> Ember; 1 -> Cream; else -> Color(0xFF2A1506) }, tween(260), label = "ink")
    val songInk by animateColorAsState(if (step == 2) Cream else Ember, tween(260), label = "song_ink")
    val keys = @Composable {
        AnimatedVisibility(awake, enter = fadeIn(tween(260)), exit = fadeOut(tween(1200))) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (state.hasActiveTrack) {
                        NightKey(AuraIcons.Previous, "Previous", ink) { touched++; controller.haptics.skip(haptics); controller.previousTrack() }
                        NightKey(if (state.isPlaying) AuraIcons.Pause else AuraIcons.Play, if (state.isPlaying) "Pause" else "Play", ink, 34.dp) { touched++; controller.haptics.mechanicalClick(haptics); controller.togglePlayPause() }
                        NightKey(AuraIcons.Next, "Next", ink) { touched++; controller.haptics.skip(haptics); controller.nextTrack() }
                    }
                    NightKey(AuraIcons.Close, if (onCover) "Leave the night light" else "Leave the night clock", ink, onClick = leave)
                }
                Text("Slide up or down for the light", color = ink.copy(alpha = 0.80f), fontSize = 16.sp)
            }
        }
    }
    val face = @Composable { big: Float ->
        Text(
            clock, color = Ember.copy(alpha = 0.70f), fontSize = big.sp, lineHeight = (big * 1.02f).sp, fontWeight = FontWeight.Light, letterSpacing = (-big * 0.03f).sp, maxLines = 1,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
        Text(date, color = Ember.copy(alpha = 0.50f), fontSize = 20.sp)
    }
    val song = @Composable { modifier: Modifier ->
        Row(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            state.currentArtwork?.takeIf { !it.isRecycled }?.let { art ->
                Image(remember(art) { art.asImageBitmap() }, null, Modifier.size(64.dp).clip(RoundedCornerShape(8.dp)).graphicsLayer { alpha = 0.46f }, contentScale = ContentScale.Crop)
            }
            Column(Modifier.widthIn(max = 380.dp)) {
                Text(state.currentTrack?.title.orEmpty(), color = songInk.copy(alpha = if (step == 2) 0.95f else 0.62f), fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.currentTrack?.artist.orEmpty(), color = songInk.copy(alpha = if (step == 2) 0.82f else 0.50f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val wake = @Composable { modifier: Modifier ->
        if (alarm != null) Row(modifier, Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
            AuraIcon(AuraIcons.Clock, null, tint = Ember.copy(alpha = 0.52f), size = 20.dp)
            Text("Alarm $alarm", color = Ember.copy(alpha = 0.58f), fontSize = 16.sp)
        }
    }

    if (onCover) BoxWithConstraints(modifier.fillMaxSize().clipToBounds().background(Color.Black).then(slide).drawBehind { lamp(light.floatValue, 0.86f) }) {
        val big = minOf(maxWidth.value * 0.27f, maxHeight.value * 0.20f)
        Column(Modifier.align(Alignment.TopCenter).offset(driftX, driftY).padding(top = maxHeight * 0.11f), horizontalAlignment = Alignment.CenterHorizontally) {
            face(big)
            wake(Modifier.padding(top = 12.dp))
            if (state.hasActiveTrack) song(Modifier.padding(start = 34.dp, end = 34.dp, top = 30.dp))
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = maxHeight * 0.13f)) { keys() }
    }
    else Column(modifier.fillMaxSize().background(Color.Black)) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(upper).clickable(remember { MutableInteractionSource() }, null) { touched++ }) {
            val big = minOf(maxWidth.value * 0.25f, maxHeight.value * 0.50f)
            Column(Modifier.align(Alignment.Center).offset(driftX, driftY - 26.dp), horizontalAlignment = Alignment.CenterHorizontally) { face(big) }
            Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().offset(driftX / 2, 0.dp).padding(horizontal = 34.dp, vertical = 22.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                if (state.hasActiveTrack) song(Modifier.weight(1f, fill = false)) else Box(Modifier)
                wake(Modifier.padding(start = 20.dp))
            }
        }
        Box(Modifier.height(gap))
        Box(Modifier.weight(1f).fillMaxWidth().zIndex(-1f).then(slide).drawBehind { lamp(light.floatValue, 1.5f) }) {
            Box(Modifier.align(Alignment.Center)) { keys() }
        }
    }
}

/** Warm light rising from the bottom edge; at its strongest it reaches [far] times the height and fills what it reaches. */
private fun DrawScope.lamp(light: Float, far: Float) {
    val middle = Offset(size.width / 2, size.height * 1.02f)
    val most = max(size.height * far, size.width * 0.80f)
    val reach = size.width * 0.34f + (most - size.width * 0.34f) * light
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFE0B4).copy(alpha = (0.06f + light * 0.98f).coerceAtMost(1f)), 0.30f to Color(0xFFFFBE7C).copy(alpha = (0.045f + light * 0.92f).coerceAtMost(1f)),
            0.64f to Color(0xFFE58A45).copy(alpha = 0.022f + light * 0.62f), 1f to Color.Transparent, center = middle, radius = reach
        ), reach, middle
    )
}

@Composable
private fun NightKey(glyph: AuraGlyph, name: String, tint: Color, size: Dp = 26.dp, onClick: () -> Unit) =
    Box(Modifier.size(64.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) { AuraIcon(glyph, name, tint = tint.copy(alpha = 0.86f), size = size) }
