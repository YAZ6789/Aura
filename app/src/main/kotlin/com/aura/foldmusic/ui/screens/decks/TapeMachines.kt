package com.aura.foldmusic.ui.screens.decks

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.TapeMachine
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.HeardMonth
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.screens.canLike
import com.aura.foldmusic.ui.screens.library.translate
import com.aura.foldmusic.ui.screens.likeWords
import kotlin.math.max

/**
 * The inner screen of the tape player: a boombox or a studio machine, with a switch for A and B on both. They share the
 * tape, so turning one into the other never stops it.
 */
@Composable
internal fun TapeMachineView(state: AuraUiState, controller: AuraController) {
    val on = state.glowSettings.hapticControls
    val tape = rememberTape(state, controller)
    var rack by remember { mutableStateOf(false) }
    val seen = LocalSeen.current
    LaunchedEffect(seen) { if (!seen) rack = false }
    BackHandler(rack) { rack = false }
    val open = { controller.haptics.heavyDeckKey(on); rack = true }
    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            state.glowSettings.tapeMachine, label = "machine",
            transitionSpec = {
                val way = if (targetState > initialState) 1 else -1
                (slideInHorizontally(spring(0.88f, 260f)) { it * way } togetherWith slideOutHorizontally(spring(0.88f, 260f)) { -it * way }) using null
            }
        ) { machine -> if (machine == TapeMachine.BOOMBOX) Boombox(state, controller, tape, open) else StudioMachine(state, controller, tape, open) }
        TapeRack(state, controller, rack) { rack = false }
    }
}

/** A rocker with A on one end and B on the other; the one that is down is lit. */
@Composable
internal fun MachineSwitch(state: AuraUiState, controller: AuraController, light: Color, ink: Color, modifier: Modifier = Modifier) {
    val machine = state.glowSettings.tapeMachine
    val lean = animateFloatAsState(if (machine == TapeMachine.BOOMBOX) -1f else 1f, spring(0.62f, 700f), label = "rocker")
    val measurer = rememberTextMeasurer()
    Column(modifier.clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Change to ${machine.other.title}", role = Role.Switch) {
        controller.haptics.deckSwitchThump(state.glowSettings.hapticControls)
        controller.updateGlowSettings { it.copy(tapeMachine = it.tapeMachine.other) }
    }.semantics { contentDescription = "Tape machine ${if (machine == TapeMachine.BOOMBOX) "A" else "B"}, ${machine.title}" }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(104.dp, 50.dp).drawWithCache {
            val w = size.width
            val h = size.height
            val r = CornerRadius(h * 0.26f)
            val pad = h * 0.09f
            val half = Size((w - pad * 2) / 2, h - pad * 2)
            val inner = CornerRadius(h * 0.19f)
            val style = TextStyle(fontSize = (h * 0.46f).toSp(), fontWeight = FontWeight.Black)
            val dim = listOf("A", "B").map { measurer.measure(it, style.copy(color = Color.White.copy(alpha = 0.42f))) }
            val lit = listOf("A", "B").map { measurer.measure(it, style.copy(color = light.lighter(0.55f), shadow = Shadow(light, blurRadius = h * 0.30f))) }
            val key = Path().apply { addRoundRect(RoundRect(Rect(Offset(pad, pad), Size(half.width * 2, half.height)), inner)) }
            onDrawBehind {
                val t = lean.value
                drawRoundRect(Color.White.copy(alpha = 0.32f), Offset(0f, h * 0.025f), size, r)
                drawRoundRect(Color(0xFF08080A), cornerRadius = r)
                clipPath(key) {
                    for (i in 0..1) {
                        val down = ((if (i == 0) -t else t) + 1f) / 2f
                        val x = pad + half.width * i
                        // The end that is down lies in shade, the other one stands up into the light
                        drawRect(Brush.verticalGradient(listOf(lerp(Color(0xFF5A5D63), Color(0xFF111215), down), lerp(Color(0xFF34363B), Color(0xFF26282C), down)), pad, pad + half.height), Offset(x, pad), half)
                        if (down > 0f) drawRect(Brush.radialGradient(listOf(light.copy(alpha = 0.50f * down.coerceAtMost(1f)), Color.Transparent), Offset(x + half.width / 2, h / 2), half.width * 0.62f), Offset(x, pad), half)
                        val at = Offset(x + (half.width - dim[i].size.width) / 2, (h - dim[i].size.height) / 2)
                        drawText(dim[i], topLeft = at, alpha = (1f - down).coerceIn(0f, 1f))
                        drawText(lit[i], topLeft = at, alpha = down.coerceIn(0f, 1f))
                    }
                    drawRect(Color.Black.copy(alpha = 0.55f), Offset(w / 2 - h * 0.012f, pad), Size(h * 0.024f, half.height))
                }
            }
        })
        Text(machine.title.uppercase(), Modifier.padding(top = 5.dp), color = ink, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, maxLines = 1)
    }
}

/** Opens the rack with your mixtapes. */
@Composable
internal fun TapesButton(ink: Color, metal: Color, onClick: () -> Unit) = RoundButton("TAPES", "Your mixtapes", ink, metal, onClick) {
    Box(Modifier.fillMaxSize().drawBehind { drawKeyGlyph(KeyGlyph.STYLE, center, size.minDimension * 0.16f, Color(0xFF24262A)) })
}

/** Adds the song to the Liked Songs. Not there for music that isn't Spotify's. */
@Composable
internal fun LikeButton(state: AuraUiState, controller: AuraController, ink: Color, metal: Color) {
    if (!canLike(state, controller)) return
    val liked = state.isLiked == true
    RoundButton("LIKE", likeWords(state), ink, metal, controller::toggleLike) {
        AuraIcon(if (liked) AuraIcons.HeartFilled else AuraIcons.Heart, null, tint = if (liked) Color(0xFFE0304E) else Color(0xFF24262A), size = 24.dp)
    }
}

/** A turned metal button with its name under it. */
@Composable
private fun RoundButton(name: String, does: String, ink: Color, metal: Color, onClick: () -> Unit, mark: @Composable () -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val down by touch.collectIsPressedAsState()
    val press by animateFloatAsState(if (down) 1f else 0f, spring(0.60f, 1400f), label = "press")
    Column(Modifier.width(64.dp).clickable(touch, null, onClickLabel = does, role = Role.Button, onClick = onClick).semantics { contentDescription = does }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(50.dp).drawBehind {
            val r = size.minDimension / 2
            drawCircle(Color.White.copy(alpha = 0.30f), r * 0.96f, center + Offset(0f, r * 0.05f))
            drawCircle(Color(0xFF0A0A0C), r * 0.96f)
            val k = 1f - 0.05f * press
            drawCircle(Brush.verticalGradient(listOf(metal.lighter(0.45f - 0.35f * press), metal.darker(0.22f))), r * 0.85f * k)
            drawCircle(Brush.verticalGradient(listOf(metal.darker(0.06f + 0.14f * press), metal.lighter(0.30f))), r * 0.76f * k)
        }.graphicsLayer { val k = 1f - 0.08f * press; scaleX = k; scaleY = k }, contentAlignment = Alignment.Center) { mark() }
        Text(name, Modifier.padding(top = 5.dp).clearAndSetSemantics {}, color = ink, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
    }
}

/** The mixtapes you made, standing side by side. A tap puts one in and plays it. */
@Composable
private fun TapeRack(state: AuraUiState, controller: AuraController, open: Boolean, onClose: () -> Unit) {
    val on = state.glowSettings.hapticControls
    val dim by animateFloatAsState(if (open) 0.55f else 0f, tween(280), label = "dim")
    if (open || dim > 0f) Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = dim) }.clickable(remember { MutableInteractionSource() }, null, enabled = open, onClickLabel = "Close", onClick = onClose))
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(open, enter = slideInVertically(spring(0.86f, 340f)) { it }, exit = slideOutVertically(tween(240)) { it }) {
            val tapes by controller.mixtapes.all.collectAsState()
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(Brush.verticalGradient(listOf(Color(0xFF2A2724), Color(0xFF171513))))
                    .ownsFinger().padding(top = 18.dp, bottom = 34.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Your mixtapes", Modifier.weight(1f), color = Color(0xFFF4EFE4), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Make one", color = Color(0xFF1B1A18), fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(CircleShape).background(Color(0xFFF4EFE4)).clickable { controller.haptics.mechanicalClick(on); onClose(); controller.editTape(controller.mixtapes.new()) }.padding(horizontal = 20.dp, vertical = 14.dp)
                    )
                }
                if (tapes.isEmpty()) Text(
                    "None yet. Make one, write on it with your finger, and it stands here.", Modifier.padding(horizontal = 28.dp, vertical = 34.dp),
                    color = Color(0xFFF4EFE4).copy(alpha = 0.74f), fontSize = 16.sp
                ) else LazyRow(contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    items(tapes, key = { it.id }) { t ->
                        val inside = t.id == state.glowSettings.tapeId
                        Column(Modifier.width(232.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = t.songs.isNotEmpty(), onClickLabel = "Play ${t.name}") { onClose(); controller.haptics.heavyDeckKey(on); controller.playTape(t) }.padding(4.dp)) {
                            MixtapeFace(t, 224.dp)
                            Text(t.name, Modifier.padding(top = 10.dp), color = Color(0xFFF4EFE4), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (inside) "In the machine" else if (t.songs.isEmpty()) "Still empty" else "${t.songs.size} ${if (t.songs.size == 1) "song" else "songs"}, ${HeardMonth.words(t.seconds)}",
                                color = Color(0xFFF4EFE4).copy(alpha = 0.70f), fontSize = 14.sp, maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Where the song is, as the dial of a radio: slide the pointer, or tap a spot. */
@Composable
internal fun SongDial(state: AuraUiState, controller: AuraController, ink: Color, pointer: Color, modifier: Modifier) {
    val on = state.glowSettings.hapticControls
    val measurer = rememberTextMeasurer()
    val at by rememberUpdatedState((state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f))
    val minutes = (state.duration / 60).toInt()
    val every = if (minutes > 20) 10 else if (minutes > 8) 2 else 1
    Box(modifier.semantics {
        contentDescription = "Song position"
        progressBarRangeInfo = ProgressBarRangeInfo(at, 0f..1f)
        setProgress { controller.seekTo(it.coerceIn(0f, 1f) * state.duration); true }
    }.pointerInput(controller) {
        awaitEachGesture {
            val first = awaitFirstDown()
            first.consume()
            if (!controller.uiState.value.hasActiveTrack) return@awaitEachGesture
            fun ratio(x: Float) = (x / size.width).coerceIn(0f, 0.995f)
            var last = ratio(first.position.x)
            var step = (last * 60).toInt()
            controller.beginScrubbing()
            controller.scrubPreview(last)
            controller.haptics.mechanicalClick(on)
            try {
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                    if (!c.pressed) break
                    c.consume()
                    last = ratio(c.position.x)
                    controller.scrubPreview(last)
                    val now = (last * 60).toInt()
                    if (now != step) { step = now; controller.haptics.faderDetent(on) }
                }
            } finally { controller.endScrubbing(last) }
        }
    }.drawWithCache {
        val w = size.width
        val h = size.height
        val style = TextStyle(color = ink.copy(alpha = 0.74f), fontSize = (h * 0.30f).toSp(), fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
        val steps = (state.duration / 15).toInt().coerceIn(0, 480)
        val x = { seconds: Double -> (w * seconds / max(1.0, state.duration)).toFloat() }
        val marks = if (state.duration > 1) (0..minutes step every).map { measurer.measure("$it:00", style) to x(it * 60.0) }.filter { (t, p) -> p + t.size.width / 2 < w } else emptyList()
        val glow = Brush.horizontalGradient(listOf(Color.Transparent, pointer.copy(alpha = 0.50f), Color.Transparent), 0f, h * 0.7f)
        onDrawBehind {
            drawLine(ink.copy(alpha = 0.45f), Offset(0f, h * 0.30f), Offset(w, h * 0.30f), h * 0.022f)
            for (i in 0..steps) {
                if (minutes > 20 && i % 4 != 0) continue
                val p = x(i * 15.0)
                drawLine(ink.copy(alpha = if (i % 4 == 0) 0.90f else 0.45f), Offset(p, h * 0.30f), Offset(p, h * if (i % 4 == 0) 0.12f else 0.20f), h * 0.026f)
            }
            for ((t, p) in marks) drawText(t, topLeft = Offset((p - t.size.width / 2).coerceAtLeast(0f), h * 0.44f))
            val p = w * at
            translate(Offset(p - h * 0.35f, 0f)) { drawRect(glow, size = Size(h * 0.7f, h * 0.52f)) }
            drawRoundRect(pointer, Offset(p - h * 0.028f, 0f), Size(h * 0.056f, h * 0.52f), CornerRadius(h * 0.03f))
        }
    })
}
