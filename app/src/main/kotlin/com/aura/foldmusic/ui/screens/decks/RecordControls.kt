package com.aura.foldmusic.ui.screens.decks

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** What you press on the record player. Each one does everything the others do. */
enum class RecordControls(val id: String, val title: String, val note: String) {
    KEYS("keys", "Keys", "Three keys that sink in when you press them"),
    HIFI("hifi", "Hi-fi", "A switch to start, and a volume knob you turn"),
    LEVER("lever", "Lever", "Push it sideways to skip, press it to start"),
    GLASS("glass", "Glass", "Signs that light up in the album's color");

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id } ?: KEYS
    }
}

@Composable
internal fun RecordButtons(
    kind: RecordControls, design: TurntableDesign, playing: Boolean, glow: Color, volume: Float,
    onBack: () -> Unit, onStartStop: () -> Unit, onNext: () -> Unit, onVolume: (Float) -> Unit, onDetent: () -> Unit
) {
    Box(Modifier.widthIn(max = 340.dp).fillMaxWidth().height(62.dp), contentAlignment = Alignment.Center) {
        when (kind) {
            RecordControls.KEYS -> KeyStrip(design, playing, onBack, onStartStop, onNext)
            RecordControls.HIFI -> HiFi(design, playing, volume, onBack, onStartStop, onNext, onVolume, onDetent)
            RecordControls.LEVER -> Lever(design, playing, onBack, onStartStop, onNext, onDetent)
            RecordControls.GLASS -> Glass(playing, glow, onBack, onStartStop, onNext)
        }
    }
}

private val TurntableDesign.pale get() = plinth.luminance() > 0.4f

/** What moves is metal: chrome on most, brass on the suitcase. */
private val TurntableDesign.metal
    get() = when (this) {
        TurntableDesign.MIDNIGHT -> Color(0xFF8D929B)
        TurntableDesign.WALNUT -> Color(0xFFD8D0C0)
        TurntableDesign.SUITCASE -> Color(0xFFD9AE5C)
        else -> Color(0xFFC6CACF)
    }

/** Brass would get lost on a pale key. */
private val TurntableDesign.lamp get() = if (this == TurntableDesign.WALNUT || this == TurntableDesign.SUITCASE) Color(0xFFE2471C) else accent

private fun DrawScope.slot(design: TurntableDesign, radius: CornerRadius) {
    val deep = if (design.pale) design.plinth.darker(0.62f) else Color(0xFF17181B)
    drawRoundRect(Color.White.copy(alpha = if (design.pale) 0.70f else 0.14f), Offset(0f, 1.dp.toPx()), size, radius)
    drawRoundRect(Brush.verticalGradient(listOf(deep.darker(0.5f), deep)), cornerRadius = radius)
}

@Composable
private fun Word(text: String, color: Color) =
    Text(text, color = color.copy(alpha = 0.80f), fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, maxLines = 1, softWrap = false)

// ---------------------------------------------------------------------------------------------------------------------
// Keys
// ---------------------------------------------------------------------------------------------------------------------

/** The keys of a record player: three of them side by side, let into the plinth. */
@Composable
private fun KeyStrip(design: TurntableDesign, playing: Boolean, onBack: () -> Unit, onStartStop: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .drawBehind {
                slot(design, CornerRadius(11.dp.toPx()))
            }
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        DeckKey(design, "BACK", "Previous", Modifier.weight(1f), 8.dp, 2.dp, onBack) { drawTransport(it, -1) }
        DeckKey(design, "START · STOP", "Play or pause", Modifier.weight(1.5f), 2.dp, 2.dp, onStartStop, lamp = playing) { drawTransport(it, if (playing) 2 else 0) }
        DeckKey(design, "NEXT", "Next", Modifier.weight(1f), 2.dp, 8.dp, onNext) { drawTransport(it, 1) }
    }
}

@Composable
private fun DeckKey(
    design: TurntableDesign, word: String, label: String, modifier: Modifier, left: Dp, right: Dp, onClick: () -> Unit,
    lamp: Boolean? = null, glyph: DrawScope.(Color) -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val travel by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 130), label = "key")
    val cap = when (design) {
        TurntableDesign.MIDNIGHT -> Color(0xFF34373F)
        TurntableDesign.WALNUT -> Color(0xFFD8D0C0)
        TurntableDesign.CLUB -> Color(0xFFD5D8DC)
        TurntableDesign.STUDIO -> Color(0xFFF6F5F1)
        TurntableDesign.SUITCASE -> Color(0xFFF1E4C8)
    }
    val print = if (cap.luminance() > 0.4f) Color(0xFF26231F) else design.ink
    Column(
        modifier
            .fillMaxHeight()
            .semantics { contentDescription = label }
            .clickable(source, null, onClick = onClick)
            .drawBehind {
                // The key sinks into its slot and loses its light
                val sink = travel * 2.dp.toPx()
                val l = CornerRadius(left.toPx())
                val r = CornerRadius(right.toPx())
                fun shape(top: Float, bottom: Float) = Path().apply { addRoundRect(RoundRect(0f, top, size.width, bottom, l, r, r, l)) }
                val lip = 3.dp.toPx()
                drawPath(shape(sink, size.height), cap.darker(0.34f))
                drawPath(shape(sink, size.height - lip + sink), Brush.verticalGradient(listOf(cap.lighter(0.16f), cap, cap.darker(0.10f))))
                if (design == TurntableDesign.WALNUT || design == TurntableDesign.CLUB) clipPath(shape(sink, size.height - lip + sink)) { drawRect(DeckTexture.brushed, alpha = 0.5f) }
                drawLine(Color.White.copy(alpha = 0.45f * (1f - travel)), Offset(left.toPx(), sink + 0.7f), Offset(size.width - right.toPx(), sink + 0.7f), 1.dp.toPx())
                drawPath(shape(sink, size.height), Color.Black, alpha = 0.12f * travel)
            }
            .graphicsLayer { translationY = travel * 2.dp.toPx() }
            .padding(bottom = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(width = 44.dp, height = 26.dp).drawBehind { glyph(print) })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            lamp?.let { on ->
                Box(Modifier.size(5.dp).drawBehind {
                    if (on) drawCircle(design.lamp.copy(alpha = 0.35f), size.width)
                    drawCircle(if (on) design.lamp else Color.Black.copy(alpha = 0.35f))
                })
            }
            Word(word, print)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Hi-fi: a volume knob, a flip switch and two push buttons, like the front of an amplifier
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun HiFi(
    design: TurntableDesign, playing: Boolean, volume: Float,
    onBack: () -> Unit, onStartStop: () -> Unit, onNext: () -> Unit, onVolume: (Float) -> Unit, onDetent: () -> Unit
) {
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.Bottom) {
        VolumeKnob(volume, design.metal, design.ink, design.lamp, Modifier.weight(1f), onVolume, onDetent)
        PushButton(design, "BACK", "Previous", Modifier.weight(1f), onBack) { drawTransport(it, -1, 0.14f) }
        FlipSwitch(design, playing, Modifier.weight(1.45f), onStartStop)
        PushButton(design, "NEXT", "Next", Modifier.weight(1f), onNext) { drawTransport(it, 1, 0.14f) }
    }
}

private const val SWEEP = 270f

@Composable
internal fun VolumeKnob(volume: Float, metal: Color, ink: Color, lamp: Color, modifier: Modifier, onVolume: (Float) -> Unit, onDetent: () -> Unit) {
    var hand by remember { mutableStateOf<Float?>(null) }
    val shown by animateFloatAsState(hand ?: volume, if (hand != null) tween(0) else tween(180), label = "volume")
    val latest by rememberUpdatedState(volume)
    val turn by rememberUpdatedState(onVolume)
    val detent by rememberUpdatedState(onDetent)
    Column(
        modifier
            .semantics(mergeDescendants = true) {
                contentDescription = "Volume"
                progressBarRangeInfo = ProgressBarRangeInfo(volume, 0f..1f)
                setProgress { turn(it.coerceIn(0f, 1f)); true }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown()
                    first.consume()
                    val c = Offset(size.width / 2f, 25.dp.toPx())
                    fun angle(p: Offset) = (atan2(p.y - c.y, p.x - c.x) * 180 / PI).toFloat()
                    var last = first.position
                    var v = latest
                    var step = (v * 20).roundToInt()
                    while (true) {
                        val e = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                        if (!e.pressed) break
                        e.consume()
                        // Right on the middle there is no direction to turn in
                        if (hypot(e.position.x - c.x, e.position.y - c.y) > 7.dp.toPx() && hypot(last.x - c.x, last.y - c.y) > 7.dp.toPx()) {
                            var d = angle(e.position) - angle(last)
                            if (d > 180) d -= 360 else if (d < -180) d += 360
                            v = (v + d / SWEEP).coerceIn(0f, 1f)
                            hand = v
                            val now = (v * 20).roundToInt()
                            if (now != step) { step = now; detent(); turn(v) }
                        }
                        last = e.position
                    }
                    if (hand != null) turn(v)
                    hand = null
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(50.dp).drawBehind {
            val r = size.minDimension / 2
            // A mark for every step around it, lit as far as it is turned
            for (i in 0..10) {
                val a = (135 + SWEEP * i / 10) * PI / 180
                val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                drawLine(if (shown * 10 >= i - 0.05f) lamp else ink.copy(alpha = 0.32f), center + dir * (r * 0.86f), center + dir * (r * 0.99f), 1.6.dp.toPx(), StrokeCap.Round)
            }
            val m = metal
            val k = r * 0.72f
            drawCircle(Color.Black.copy(alpha = 0.40f), k * 1.03f, center + Offset(0f, 2.dp.toPx()))
            drawCircle(m.darker(0.42f), k)
            for (i in 0 until 40) {
                val a = i * 9 * PI / 180 + shown * SWEEP * PI / 180
                val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                drawLine(m.lighter(0.10f).copy(alpha = 0.55f), center + dir * (k * 0.88f), center + dir * k, 1.dp.toPx())
            }
            // Turned metal shines in two opposite wedges that stay put while the knob turns
            drawCircle(Brush.sweepGradient(listOf(m.darker(0.22f), m.lighter(0.40f), m.darker(0.18f), m.lighter(0.30f), m.darker(0.22f)), center), k * 0.84f)
            drawCircle(Color.White.copy(alpha = 0.45f), k * 0.84f, style = Stroke(0.7.dp.toPx()))
            rotate(-135f + SWEEP * shown) {
                drawLine(Color(0xFF1B1C1F), center - Offset(0f, k * 0.76f), center - Offset(0f, k * 0.32f), 2.6.dp.toPx(), StrokeCap.Round)
            }
        })
        Word("VOLUME", ink)
    }
}

@Composable
private fun PushButton(design: TurntableDesign, word: String, label: String, modifier: Modifier, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val travel by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 130), label = "push")
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = label }.clickable(source, null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(50.dp).drawBehind {
            val m = design.metal
            val side = 36.dp.toPx()
            val at = Offset((size.width - side) / 2, (size.height - side) / 2)
            val sink = travel * 1.5.dp.toPx()
            val r = CornerRadius(7.dp.toPx())
            drawRoundRect(Color.Black.copy(alpha = 0.55f), at - Offset(2.dp.toPx(), 2.dp.toPx()), Size(side + 4.dp.toPx(), side + 4.dp.toPx()), CornerRadius(9.dp.toPx()))
            drawRoundRect(m.darker(0.35f), at + Offset(0f, sink), Size(side, side - sink), r)
            drawRoundRect(Brush.verticalGradient(listOf(m.lighter(0.30f), m, m.darker(0.14f)), at.y, at.y + side), at + Offset(0f, sink), Size(side, side - 2.5.dp.toPx()), r)
            drawRoundRect(Color.White.copy(alpha = 0.40f * (1f - travel)), at + Offset(0f, sink), Size(side, side - 2.5.dp.toPx()), r, Stroke(0.7.dp.toPx()))
            drawRoundRect(Color.Black.copy(alpha = 0.14f * travel), at + Offset(0f, sink), Size(side, side - sink), r)
            glyph(Color(0xFF1B1C1F))
        }.graphicsLayer { translationY = travel * 0.5.dp.toPx() })
        Word(word, design.ink)
    }
}

/** Up is playing, down is stopped. */
@Composable
private fun FlipSwitch(design: TurntableDesign, playing: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val up by animateFloatAsState(if (playing) 1f else -1f, spring(0.62f, 900f), label = "switch")
    Column(
        modifier.semantics(mergeDescendants = true) { contentDescription = "Play or pause" }.clickable(source, null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(width = 78.dp, height = 50.dp).drawBehind {
            val m = design.metal
            val nut = 14.5.dp.toPx()
            drawCircle(Color.Black.copy(alpha = 0.35f), nut * 1.04f, center + Offset(0f, 1.8.dp.toPx()))
            // The six-sided nut that holds the switch in the plate
            drawPath(Path().apply {
                for (i in 0..5) { val a = (i * 60 + 30) * PI / 180; val p = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * nut; if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
                close()
            }, Brush.verticalGradient(listOf(m.lighter(0.25f), m.darker(0.30f)), center.y - nut, center.y + nut))
            drawCircle(m.darker(0.45f), nut * 0.66f)
            drawCircle(Color(0xFF0D0E10), nut * 0.56f)
            // The bat: thin where it leaves the nut, thick at the tip, shorter while it swings past the middle
            val tip = center - Offset(0f, up * 17.dp.toPx())
            val thin = 2.8.dp.toPx()
            val thick = 5.4.dp.toPx()
            drawCircle(Color.Black.copy(alpha = 0.30f), thick, tip + Offset(1.5.dp.toPx(), 2.5.dp.toPx()))
            drawPath(Path().apply {
                moveTo(center.x - thin, center.y); lineTo(tip.x - thick, tip.y); lineTo(tip.x + thick, tip.y); lineTo(center.x + thin, center.y); close()
            }, Brush.horizontalGradient(listOf(m.darker(0.35f), m.lighter(0.45f), m.darker(0.25f)), center.x - thick, center.x + thick))
            drawCircle(Brush.radialGradient(listOf(Color.White, m, m.darker(0.35f)), tip - Offset(thick * 0.3f, thick * 0.35f), thick * 1.5f), thick, tip)
            // Lamp beside it
            val lamp = Offset(center.x + 27.dp.toPx(), center.y)
            if (playing) drawCircle(design.lamp.copy(alpha = 0.30f), 6.dp.toPx(), lamp)
            drawCircle(Color.Black.copy(alpha = 0.55f), 3.8.dp.toPx(), lamp)
            drawCircle(if (playing) design.lamp else design.lamp.darker(0.65f), 2.8.dp.toPx(), lamp)
        })
        Word("START · STOP", design.ink)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Lever: one sprung handle in a slot
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Lever(design: TurntableDesign, playing: Boolean, onBack: () -> Unit, onStartStop: () -> Unit, onNext: () -> Unit, onDetent: () -> Unit) {
    val scope = rememberCoroutineScope()
    val at = remember { Animatable(0f) }
    val back by rememberUpdatedState(onBack)
    val next by rememberUpdatedState(onNext)
    val detent by rememberUpdatedState(onDetent)
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val travel by animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 130), label = "press")
    fun flick(dir: Float, act: () -> Unit) {
        act()
        scope.launch { at.animateTo(dir, tween(90)); at.animateTo(0f, spring(0.55f, 700f)) }
    }
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .drawBehind { slot(design, CornerRadius(size.height / 2)) }
            .ownsFinger()
            .pointerInput(Unit) {
                // Measured from the slot: the handle itself moves under the finger
                val room = (size.width - 98.dp.toPx()) / 2
                var x = 0f
                var fired = false
                fun home() { scope.launch { at.animateTo(0f, spring(0.55f, 700f)) } }
                detectHorizontalDragGestures(
                    onDragStart = { x = at.value; fired = false },
                    onDragEnd = { home() }, onDragCancel = { home() }
                ) { change, d ->
                    change.consume()
                    x = (x + d / room).coerceIn(-1f, 1f)
                    scope.launch { at.snapTo(x) }
                    // One song for each push; back to the middle before it can go again
                    if (!fired && abs(x) > 0.6f) { fired = true; if (x < 0) back() else next() }
                    if (fired && abs(x) < 0.25f) { fired = false; detent() }
                }
            }
    ) {
        val grip = 92.dp
        val room = with(LocalDensity.current) { (maxWidth - grip - 6.dp).toPx() / 2 }
        Row(Modifier.fillMaxSize()) {
            LeverEnd("BACK", "Previous", -1, { (-at.value).coerceIn(0f, 1f) }, design, Alignment.CenterStart) { flick(-0.8f, back) }
            LeverEnd("NEXT", "Next", 1, { at.value.coerceIn(0f, 1f) }, design, Alignment.CenterEnd) { flick(0.8f, next) }
        }
        Box(
            Modifier
                .align(Alignment.Center)
                .graphicsLayer { translationX = at.value * room; translationY = travel * 1.dp.toPx() }
                .size(grip, 50.dp)
                .semantics { contentDescription = "Play or pause" }
                .clickable(source, null, onClick = onStartStop)
                .drawBehind {
                    val m = design.metal
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(Color.Black.copy(alpha = 0.50f), Offset(0f, 2.dp.toPx() * (1f - travel)), size, r)
                    drawRoundRect(Brush.verticalGradient(listOf(m.lighter(0.42f), m, m.darker(0.28f))), cornerRadius = r)
                    drawRoundRect(DeckTexture.brushed, cornerRadius = r, alpha = 0.45f)
                    drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(0.5f, 0.5f), Size(size.width - 1f, size.height - 1f), r, Stroke(0.8.dp.toPx()))
                    // Ridges for the thumb, either side of the sign
                    for (side in listOf(-1f, 1f)) for (i in 0..2) {
                        val x = center.x + side * (22 + i * 5).dp.toPx()
                        val half = (12 - i * 2).dp.toPx()
                        drawLine(Color.Black.copy(alpha = 0.42f), Offset(x, center.y - half), Offset(x, center.y + half), 1.6.dp.toPx(), StrokeCap.Round)
                        drawLine(Color.White.copy(alpha = 0.60f), Offset(x + 1.3.dp.toPx(), center.y - half), Offset(x + 1.3.dp.toPx(), center.y + half), 0.8.dp.toPx(), StrokeCap.Round)
                    }
                    drawTransport(Color(0xFF1B1C1F), if (playing) 2 else 0, 0.17f)
                    val lamp = Offset(center.x, size.height - 8.dp.toPx())
                    drawCircle(if (playing) design.lamp else Color.Black.copy(alpha = 0.35f), 2.2.dp.toPx(), lamp)
                }
        )
    }
}

@Composable
private fun RowScope.LeverEnd(word: String, label: String, kind: Int, near: () -> Float, design: TurntableDesign, side: Alignment, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = label }.clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        contentAlignment = side
    ) {
        Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(30.dp, 20.dp).drawBehind { drawTransport(lerp(Color(0xFFE9E6E0), design.accent, near()), kind, 0.34f) })
            Word(word, Color(0xFFE9E6E0))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Glass: signs behind a strip of smoked glass
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun Glass(playing: Boolean, glow: Color, onBack: () -> Unit, onStartStop: () -> Unit, onNext: () -> Unit) {
    // A dark cover still has to light up on black
    val light = if (glow.luminance() < 0.22f) lerp(glow, Color.White, 0.45f) else glow
    Row(
        Modifier.fillMaxWidth().height(56.dp).drawBehind {
            val r = CornerRadius(14.dp.toPx())
            drawRoundRect(Color.Black.copy(alpha = 0.30f), Offset(0f, 2.dp.toPx()), size, r)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1C1E22), Color(0xFF08090A))), cornerRadius = r)
            // The room, mirrored across the upper corner
            clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, r)) }) {
                drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width * 0.62f, 0f); lineTo(size.width * 0.46f, size.height); lineTo(0f, size.height); close() },
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f))))
            }
            drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(0.5f, 0.5f), Size(size.width - 1f, size.height - 1f), r, Stroke(0.8.dp.toPx()))
        }
    ) {
        GlassSign("Previous", light, false, onBack) { c -> drawTransport(c, -1, 0.17f) }
        GlassSign("Play or pause", light, playing, onStartStop) { c -> drawTransport(c, if (playing) 2 else 0, 0.20f) }
        GlassSign("Next", light, false, onNext) { c -> drawTransport(c, 1, 0.17f) }
    }
}

@Composable
private fun RowScope.GlassSign(label: String, light: Color, lit: Boolean, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    // Lights at once, and dies away slowly like a filament
    val on by animateFloatAsState(if (down || lit) 1f else 0f, tween(if (down) 60 else 520), label = "light")
    Box(
        Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = label }.clickable(source, null, onClick = onClick).drawBehind {
            if (on > 0.01f) drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.50f * on), light.copy(alpha = 0.14f * on), Color.Transparent), center, size.height * 0.62f), size.height * 0.62f)
            glyph(lerp(Color.White.copy(alpha = 0.72f), lerp(light, Color.White, 0.45f), on))
        }
    )
}

/** -1 previous, 0 play, 1 next, 2 pause */
private fun DrawScope.drawTransport(color: Color, kind: Int, scale: Float = 0.30f) {
    val s = size.minDimension * scale
    fun tri(x: Float, dir: Float, k: Float = 1f) = drawPath(Path().apply {
        moveTo(x, center.y - s * k); lineTo(x + dir * s * 1.5f * k, center.y); lineTo(x, center.y + s * k); close()
    }, color)
    when (kind) {
        0 -> tri(center.x - s * 0.75f, 1f, 1.2f)
        2 -> for (x in listOf(-0.95f, 0.30f)) drawRect(color, Offset(center.x + s * x, center.y - s * 1.1f), Size(s * 0.65f, s * 2.2f))
        1 -> { tri(center.x - s * 0.95f, 1f); drawRect(color, Offset(center.x + s * 0.6f, center.y - s), Size(s * 0.36f, s * 2)) }
        -1 -> { tri(center.x + s * 0.95f, -1f); drawRect(color, Offset(center.x - s * 0.96f, center.y - s), Size(s * 0.36f, s * 2)) }
    }
}

/** One set of controls on its own piece of plinth, for choosing between them. */
@Composable
internal fun RecordControlsSample(kind: RecordControls, design: TurntableDesign, glow: Color, volume: Float, modifier: Modifier) {
    val none = {}
    Box(modifier.drawWithCache {
        val wood = if (design == TurntableDesign.WALNUT) DeckTexture.wood(size, design.plinth) else null
        val base = Brush.verticalGradient(listOf(design.plinth.lighter(0.06f), design.plinth.darker(0.14f)))
        onDrawBehind {
            if (wood != null) drawImage(wood, dstSize = IntSize(size.width.toInt() + 1, size.height.toInt() + 1)) else drawRect(base)
            if (design == TurntableDesign.CLUB) drawRect(DeckTexture.brushed, alpha = 0.95f)
        }
    }.padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
        RecordButtons(kind, design, true, glow, volume, none, none, none, {}, none)
    }
}
