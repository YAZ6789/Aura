package com.aura.foldmusic.ui.screens.decks

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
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

/** What you press on the record player. */
enum class RecordControls(val id: String, val title: String, val note: String) {
    KEYS("keys", "Keys", "Three keys that sink in when you press them"),
    HIFI("hifi", "Hi-fi", "The front of an amplifier, with volume, shuffle and repeat"),
    DJ("dj", "DJ deck", "A big start button, and a fader for the volume"),
    ROUND("round", "Round", "Three round buttons, with a ring in the album's color");

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id } ?: KEYS
    }
}

/** What the buttons show, and what they do. [shuffle] and [repeat] are null while the music app has neither. */
internal class Transport(
    val playing: Boolean, val volume: Float, val shuffle: Boolean?, val repeat: Boolean?,
    val back: () -> Unit, val startStop: () -> Unit, val next: () -> Unit, val turn: (Float) -> Unit, val detent: () -> Unit, val onShuffle: () -> Unit, val onRepeat: () -> Unit
)

@Composable
internal fun RecordButtons(kind: RecordControls, design: TurntableDesign, glow: Color, on: Transport) {
    Box(Modifier.widthIn(max = if (kind == RecordControls.HIFI) 400.dp else 340.dp).fillMaxWidth().height(if (kind == RecordControls.KEYS) 62.dp else 72.dp), contentAlignment = Alignment.Center) {
        when (kind) {
            RecordControls.KEYS -> KeyStrip(design, on)
            RecordControls.HIFI -> HiFi(design, on)
            RecordControls.DJ -> DjDeck(design, on)
            RecordControls.ROUND -> RoundButtons(design, glow, on)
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

/** The color of a key, and of what is printed on it. */
private val TurntableDesign.cap
    get() = when (this) {
        TurntableDesign.MIDNIGHT -> Color(0xFF34373F)
        TurntableDesign.WALNUT -> Color(0xFFD8D0C0)
        TurntableDesign.CLUB -> Color(0xFFD5D8DC)
        TurntableDesign.STUDIO -> Color(0xFFF6F5F1)
        TurntableDesign.SUITCASE -> Color(0xFFF1E4C8)
    }
private val TurntableDesign.print get() = if (cap.luminance() > 0.4f) Color(0xFF26231F) else ink
private val Engraved = Color(0xFF1B1C1F)

/** Brass would get lost on a pale key. */
private val TurntableDesign.lamp get() = if (this == TurntableDesign.WALNUT || this == TurntableDesign.SUITCASE) Color(0xFFE2471C) else accent

private fun DrawScope.slot(design: TurntableDesign, radius: CornerRadius) {
    val deep = if (design.pale) design.plinth.darker(0.62f) else Color(0xFF17181B)
    drawRoundRect(Color.White.copy(alpha = if (design.pale) 0.70f else 0.14f), Offset(0f, 1.dp.toPx()), size, radius)
    drawRoundRect(Brush.verticalGradient(listOf(deep.darker(0.5f), deep)), cornerRadius = radius)
}

/** 0 is up, 1 is pressed in: down at once, and back a little slower. */
@Composable
private fun pressed(source: MutableInteractionSource): State<Float> {
    val down by source.collectIsPressedAsState()
    return animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 130), label = "press")
}

@Composable
private fun Word(text: String, color: Color) =
    Text(text, color = color.copy(alpha = 0.80f), fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, maxLines = 1, softWrap = false)

/** A small lamp that is on or off. */
private fun DrawScope.lamp(color: Color, on: Boolean, at: Offset, r: Float) {
    if (on) drawCircle(color.copy(alpha = 0.32f), r * 2.1f, at)
    drawCircle(Color.Black.copy(alpha = 0.50f), r * 1.3f, at)
    drawCircle(if (on) color else color.darker(0.65f), r, at)
}

// ---------------------------------------------------------------------------------------------------------------------
// Keys
// ---------------------------------------------------------------------------------------------------------------------

/** The keys of a record player: three of them side by side, let into the plinth. */
@Composable
private fun KeyStrip(design: TurntableDesign, on: Transport) {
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
        DeckKey(design, "BACK", "Previous", Modifier.weight(1f), 8.dp, 2.dp, on.back) { drawTransport(it, -1) }
        DeckKey(design, "START · STOP", "Play or pause", Modifier.weight(1.5f), 2.dp, 2.dp, on.startStop, lamp = on.playing) { drawTransport(it, if (on.playing) 2 else 0) }
        DeckKey(design, "NEXT", "Next", Modifier.weight(1f), 2.dp, 8.dp, on.next) { drawTransport(it, 1) }
    }
}

@Composable
private fun DeckKey(
    design: TurntableDesign, word: String, label: String, modifier: Modifier, left: Dp, right: Dp, onClick: () -> Unit,
    lamp: Boolean? = null, glyph: DrawScope.(Color) -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val travel by pressed(source)
    val cap = design.cap
    val print = design.print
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
// Hi-fi: a metal front with a volume knob, three switches let into it side by side, and two small ones with lamps
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun HiFi(design: TurntableDesign, on: Transport) {
    BoxWithConstraints(
        Modifier.fillMaxSize().drawWithCache {
            val r = CornerRadius(7.dp.toPx())
            val face = Brush.verticalGradient(listOf(design.cap.lighter(0.10f), design.cap, design.cap.darker(0.12f)))
            val rim = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (design.cap.luminance() > 0.4f) 0.85f else 0.30f), Color.Black.copy(alpha = 0.25f)))
            val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, r)) }
            onDrawBehind {
                drawRoundRect(Color.Black.copy(alpha = 0.38f), Offset(0f, 2.5.dp.toPx()), size, r)
                drawRoundRect(face, cornerRadius = r)
                clipPath(outline) { drawRect(DeckTexture.brushed, alpha = if (design == TurntableDesign.STUDIO) 0.35f else 0.70f) }
                drawRoundRect(rim, Offset(0.5f, 0.5f), Size(size.width - 1f, size.height - 1f), r, style = Stroke(1.dp.toPx()))
                val inset = 6.5.dp.toPx()
                for (x in listOf(inset, size.width - inset)) for (y in listOf(inset, size.height - inset)) {
                    drawCircle(design.metal.darker(0.45f), 2.6.dp.toPx(), Offset(x, y))
                    drawCircle(design.metal.lighter(0.12f), 2.1.dp.toPx(), Offset(x, y))
                    drawLine(Color.Black.copy(alpha = 0.65f), Offset(x - 1.3.dp.toPx(), y - 0.8.dp.toPx()), Offset(x + 1.3.dp.toPx(), y + 0.8.dp.toPx()), 0.8.dp.toPx())
                }
            }
        }.padding(horizontal = 6.dp)
    ) {
        // On the lower half of a phone in tent mode there is no room for the small ones
        val small = maxWidth > 290.dp
        val middle = if (maxWidth > 360.dp) 1.35f else 1.1f
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            VolumeKnob(on.volume, design.metal, design.print, design.lamp, Modifier.width(if (small) 62.dp else 54.dp), on.turn, on.detent)
            Row(
                Modifier.weight(1f).fillMaxHeight().drawBehind {
                    // The dark opening the three switches sit in
                    val at = Offset(3.dp.toPx(), 11.dp.toPx())
                    val hole = Size(size.width - 6.dp.toPx(), 38.dp.toPx())
                    val r = CornerRadius(5.dp.toPx())
                    drawRoundRect(Color.White.copy(alpha = if (design.cap.luminance() > 0.4f) 0.80f else 0.16f), at + Offset(0f, 1.dp.toPx()), hole, r)
                    drawRoundRect(Color(0xFF0C0D0F), at, hole, r)
                }.padding(horizontal = 5.dp)
            ) {
                FrontSwitch(design, "BACK", "Previous", Modifier.weight(1f), on.back) { drawTransport(it, -1, 0.17f) }
                FrontSwitch(design, if (on.playing) "PAUSE" else "PLAY", "Play or pause", Modifier.weight(middle), on.startStop, lit = on.playing) { drawTransport(it, if (on.playing) 2 else 0, 0.17f) }
                FrontSwitch(design, "NEXT", "Next", Modifier.weight(1f), on.next) { drawTransport(it, 1, 0.17f) }
            }
            if (small && on.shuffle != null) SmallSwitch(design, "SHUFFLE", "Shuffle", on.shuffle, on.onShuffle)
            if (small && on.repeat != null) SmallSwitch(design, "REPEAT", "Repeat", on.repeat, on.onRepeat)
        }
    }
}

/** One of the three in the dark opening. [lit] has a strip of light across its top while the music plays. */
@Composable
private fun FrontSwitch(design: TurntableDesign, word: String, label: String, modifier: Modifier, onClick: () -> Unit, lit: Boolean? = null, glyph: DrawScope.(Color) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val travel by pressed(source)
    Column(
        modifier.fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = label }.clickable(source, null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.padding(start = 1.dp, end = 1.dp, top = 13.dp).fillMaxWidth().height(34.dp).drawBehind {
            val m = design.metal
            val r = CornerRadius(3.5.dp.toPx())
            val sink = travel * 1.5.dp.toPx()
            val face = Size(size.width, size.height - 2.5.dp.toPx())
            drawRoundRect(m.darker(0.45f), Offset(0f, sink), Size(size.width, size.height - sink), r)
            drawRoundRect(Brush.verticalGradient(listOf(m.lighter(0.38f), m.lighter(0.08f), m.darker(0.12f))), Offset(0f, sink), face, r)
            drawRoundRect(Color.White.copy(alpha = 0.55f * (1f - travel)), Offset(0.5f, sink + 0.5f), Size(face.width - 1f, face.height - 1f), r, Stroke(0.7.dp.toPx()))
            drawRoundRect(Color.Black.copy(alpha = 0.16f * travel), Offset(0f, sink), face, r)
            if (lit != null) {
                val strip = Size(20.dp.toPx(), 2.6.dp.toPx())
                val at = Offset((size.width - strip.width) / 2, sink + 3.6.dp.toPx())
                if (lit) drawRoundRect(design.lamp.copy(alpha = 0.30f), at - Offset(2.dp.toPx(), 2.dp.toPx()), Size(strip.width + 4.dp.toPx(), strip.height + 4.dp.toPx()), CornerRadius(3.dp.toPx()))
                drawRoundRect(if (lit) design.lamp else Color(0xFF3A3B3E), at, strip, CornerRadius(strip.height / 2))
            }
        }.graphicsLayer { translationY = travel * 1.5.dp.toPx() + (if (lit != null) 2.dp.toPx() else 0f) }.drawBehind { glyph(Engraved) })
        Spacer(Modifier.height(5.dp))
        Word(word, design.print)
    }
}

/** A small round one with a lamp over it that says whether it is on. */
@Composable
private fun SmallSwitch(design: TurntableDesign, word: String, label: String, on: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val travel by pressed(source)
    Column(
        Modifier.width(48.dp).fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = label }.toggleable(on, source, null, role = Role.Switch) { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.padding(top = 5.dp).size(48.dp, 47.dp).drawBehind {
            lamp(design.lamp, on, Offset(center.x, 6.dp.toPx()), 2.3.dp.toPx())
            val at = Offset(center.x, 29.dp.toPx())
            val m = design.metal
            val r = 11.dp.toPx()
            drawCircle(Color(0xFF0C0D0F), r + 2.dp.toPx(), at)
            drawCircle(Brush.verticalGradient(listOf(m.lighter(0.42f), m, m.darker(0.22f)), at.y - r, at.y + r), r - travel * 0.6.dp.toPx(), at)
            // Turned on a lathe: a shallow dish in the middle
            drawCircle(Brush.verticalGradient(listOf(m.darker(0.16f), m.lighter(0.26f)), at.y - r * 0.68f, at.y + r * 0.68f), r * 0.66f, at)
            drawCircle(Color.Black.copy(alpha = 0.18f * travel), r, at)
        })
        Word(word, design.print)
    }
}

private const val SWEEP = 270f

/** What a screen reader hears of the volume, and how it changes it. */
private fun Modifier.volumeValue(volume: Float, turn: (Float) -> Unit) = semantics(mergeDescendants = true) {
    contentDescription = "Volume"
    progressBarRangeInfo = ProgressBarRangeInfo(volume, 0f..1f)
    setProgress { turn(it.coerceIn(0f, 1f)); true }
}

@Composable
internal fun VolumeKnob(volume: Float, metal: Color, ink: Color, lamp: Color, modifier: Modifier, onVolume: (Float) -> Unit, onDetent: () -> Unit) {
    var hand by remember { mutableStateOf<Float?>(null) }
    val shown by animateFloatAsState(hand ?: volume, if (hand != null) tween(0) else tween(180), label = "volume")
    val latest by rememberUpdatedState(volume)
    val turn by rememberUpdatedState(onVolume)
    val detent by rememberUpdatedState(onDetent)
    Column(
        modifier
            .volumeValue(volume, turn)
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

// ---------------------------------------------------------------------------------------------------------------------
// DJ deck: a big start button and two round ones, as beside the platter of a club's record player, and a fader
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun DjDeck(design: TurntableDesign, on: Transport) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fader = maxWidth > 290.dp
        Row(Modifier.fillMaxSize(), if (fader) Arrangement.Start else Arrangement.SpaceBetween, Alignment.CenterVertically) {
            StartStop(design, on)
            Spacer(Modifier.width(8.dp))
            RoundKey(design, "BACK", "Previous", on.back) { drawTransport(it, -1, 0.15f) }
            RoundKey(design, "NEXT", "Next", on.next) { drawTransport(it, 1, 0.15f) }
            if (fader) VolumeFader(design, on, Modifier.padding(start = 8.dp).weight(1f))
        }
    }
}

@Composable
private fun StartStop(design: TurntableDesign, on: Transport) {
    val source = remember { MutableInteractionSource() }
    val travel by pressed(source)
    val light by animateFloatAsState(if (on.playing) 1f else 0f, tween(260), label = "light")
    Column(
        Modifier.size(82.dp, 64.dp).semantics(mergeDescendants = true) { contentDescription = "Play or pause" }.clickable(source, null, onClick = on.startStop).drawBehind {
            val m = design.metal
            val gap = 3.dp.toPx()
            val r = CornerRadius(5.dp.toPx())
            val sink = travel * 1.6.dp.toPx()
            // Light comes up through the gap around it while the record turns
            if (light > 0.01f) drawRoundRect(design.lamp.copy(alpha = 0.22f * light), Offset(-gap, -gap), Size(size.width + gap * 2, size.height + gap * 2), CornerRadius(10.dp.toPx()))
            drawRoundRect(lerp(Color(0xFF0C0D0F), design.lamp, light * 0.85f), cornerRadius = CornerRadius(7.dp.toPx()))
            val at = Offset(gap, gap + sink)
            val face = Size(size.width - gap * 2, size.height - gap * 2 - 2.dp.toPx())
            drawRoundRect(m.darker(0.45f), at, Size(face.width, size.height - gap * 2 - sink), r)
            drawRoundRect(Brush.linearGradient(listOf(m.lighter(0.42f), m, m.darker(0.12f)), at, at + Offset(face.width, face.height)), at, face, r)
            drawRoundRect(Color.White.copy(alpha = 0.60f * (1f - travel)), at + Offset(0.5f, 0.5f), Size(face.width - 1f, face.height - 1f), r, Stroke(0.8.dp.toPx()))
            drawRoundRect(Color.Black.copy(alpha = 0.14f * travel), at, face, r)
        }.graphicsLayer { translationY = travel * 1.6.dp.toPx() },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(44.dp, 26.dp).drawBehind { drawTransport(Engraved, if (on.playing) 2 else 0, 0.34f) })
        Word("START · STOP", Engraved)
    }
}

@Composable
private fun RoundKey(design: TurntableDesign, word: String, label: String, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val travel by pressed(source)
    Column(
        Modifier.width(54.dp).fillMaxHeight().semantics(mergeDescendants = true) { contentDescription = label }.clickable(source, null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(48.dp).drawBehind {
            val m = design.metal
            val r = 20.dp.toPx()
            val at = center + Offset(0f, travel * 1.2.dp.toPx())
            drawCircle(Color(0xFF0C0D0F), r + 2.dp.toPx(), center)
            drawCircle(m.darker(0.45f), r, center + Offset(0f, 1.2.dp.toPx()))
            drawCircle(Brush.linearGradient(listOf(m.lighter(0.42f), m, m.darker(0.14f)), at - Offset(r, r), at + Offset(r, r)), r, at)
            drawCircle(Color.White.copy(alpha = 0.55f * (1f - travel)), r - 0.5.dp.toPx(), at, style = Stroke(0.8.dp.toPx()))
            drawCircle(Color.Black.copy(alpha = 0.14f * travel), r, at)
        }.graphicsLayer { translationY = travel * 1.2.dp.toPx() }.drawBehind { glyph(Engraved) })
        Word(word, design.ink)
    }
}

/** Slides like the pitch of a real one, and sets the volume. */
@Composable
private fun VolumeFader(design: TurntableDesign, on: Transport, modifier: Modifier) {
    var hand by remember { mutableStateOf<Float?>(null) }
    val shown by animateFloatAsState(hand ?: on.volume, if (hand != null) tween(0) else tween(180), label = "volume")
    val now by rememberUpdatedState(on)
    Column(
        modifier.fillMaxHeight().volumeValue(on.volume) { now.turn(it) }.pointerInput(Unit) {
            val half = 11.dp.toPx()
            awaitEachGesture {
                val first = awaitFirstDown()
                first.consume()
                val way = size.width - half * 2
                var v = now.volume
                // Taken by its cap it stays under the finger; touched beside it, it comes there
                val off = (first.position.x - half - v * way).let { if (abs(it) < half * 2) it else 0f }
                var step = (v * 20).roundToInt()
                fun to(x: Float) {
                    v = ((x - off - half) / way).coerceIn(0f, 1f)
                    hand = v
                    val at = (v * 20).roundToInt()
                    if (at != step) { step = at; now.detent(); now.turn(v) }
                }
                if (off == 0f) to(first.position.x)
                while (true) {
                    val e = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                    if (!e.pressed) break
                    e.consume()
                    to(e.position.x)
                }
                if (hand != null) now.turn(v)
                hand = null
            }
        },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.fillMaxWidth().height(48.dp).drawBehind {
            val w = 22.dp.toPx()
            val way = size.width - w
            for (i in 0..10) {
                val x = w / 2 + way * i / 10
                val long = if (i % 5 == 0) 5.dp.toPx() else 3.dp.toPx()
                for (side in listOf(-1f, 1f)) drawLine(design.ink.copy(alpha = if (i % 5 == 0) 0.75f else 0.40f), Offset(x, center.y + side * 10.dp.toPx()), Offset(x, center.y + side * (10.dp.toPx() + long)), 1.dp.toPx())
            }
            val slit = Size(size.width - w * 0.4f, 5.dp.toPx())
            val at = Offset(w * 0.2f, center.y - slit.height / 2)
            drawRoundRect(Color.White.copy(alpha = if (design.pale) 0.75f else 0.16f), at + Offset(0f, 1.dp.toPx()), slit, CornerRadius(slit.height / 2))
            drawRoundRect(Color(0xFF0A0B0C), at, slit, CornerRadius(slit.height / 2))
            drawRoundRect(design.lamp.copy(alpha = 0.85f), Offset(w / 2, center.y - 1.dp.toPx()), Size(way * shown, 2.dp.toPx()), CornerRadius(1.dp.toPx()))
            // The cap: ridged for the finger, with a line that shows where it stands
            val x = way * shown
            val cap = Size(w, 34.dp.toPx())
            val top = center.y - cap.height / 2
            val r = CornerRadius(3.dp.toPx())
            drawRoundRect(Color.Black.copy(alpha = 0.40f), Offset(x + 1.dp.toPx(), top + 2.5.dp.toPx()), cap, r)
            drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF4A4C51), Color(0xFF2A2B2F), Color(0xFF17181A)), x, x + w), Offset(x, top), cap, r)
            for (i in listOf(-3, -2, 2, 3)) drawLine(Color.White.copy(alpha = 0.16f), Offset(x + w / 2 + i * 2.6.dp.toPx(), top + 4.dp.toPx()), Offset(x + w / 2 + i * 2.6.dp.toPx(), top + cap.height - 4.dp.toPx()), 0.9.dp.toPx())
            drawLine(Color.White, Offset(x + w / 2, top + 3.dp.toPx()), Offset(x + w / 2, top + cap.height - 3.dp.toPx()), 1.8.dp.toPx())
            drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(x + 0.5f, top + 0.5f), Size(cap.width - 1f, cap.height - 1f), r, Stroke(0.7.dp.toPx()))
        })
        Word("VOLUME", design.ink)
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Round: three hollowed buttons, the middle one in a ring of light
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun RoundButtons(design: TurntableDesign, glow: Color, on: Transport) {
    // A dark cover still has to light up
    val light = if (glow.luminance() < 0.22f) lerp(glow, Color.White, 0.45f) else glow
    Row(Modifier.widthIn(max = 270.dp).fillMaxSize(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
        HollowButton(design, "Previous", 52.dp, null, on.back) { drawTransport(it, -1, 0.16f) }
        HollowButton(design, "Play or pause", 72.dp, light.takeIf { on.playing }, on.startStop) { drawTransport(it, if (on.playing) 2 else 0, 0.17f) }
        HollowButton(design, "Next", 52.dp, null, on.next) { drawTransport(it, 1, 0.16f) }
    }
}

@Composable
private fun HollowButton(design: TurntableDesign, label: String, side: Dp, light: Color?, onClick: () -> Unit, glyph: DrawScope.(Color) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val travel by pressed(source)
    val on by animateFloatAsState(if (light != null) 1f else 0f, tween(420), label = "light")
    val kept = remember { arrayOf(Color.Transparent) }
    if (light != null) kept[0] = light
    Box(
        Modifier.size(side).semantics { contentDescription = label }.clickable(source, null, onClick = onClick).drawBehind {
            val c = design.cap
            val r = size.minDimension / 2 - 4.dp.toPx()
            if (on > 0.01f) drawCircle(Brush.radialGradient(0.70f to kept[0].copy(alpha = 0.42f * on), 1f to Color.Transparent, center = center, radius = r + 9.dp.toPx()), r + 9.dp.toPx())
            drawCircle(lerp(if (design.pale) design.plinth.darker(0.55f) else Color(0xFF08090A), kept[0], on), r + 2.6.dp.toPx())
            // The rim stands up, the inside is hollow: the light falls the other way round on it
            drawCircle(Brush.verticalGradient(listOf(c.lighter(0.30f), c.darker(0.22f)), center.y - r, center.y + r), r)
            val inner = r * (0.86f - 0.02f * travel)
            drawCircle(Brush.verticalGradient(listOf(c.darker(0.20f + 0.10f * travel), c.lighter(0.10f)), center.y - inner, center.y + inner), inner)
            glyph(design.print)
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

/** One set of buttons on its own piece of plinth, for choosing between them. */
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
        RecordButtons(kind, design, glow, Transport(true, volume, shuffle = true, repeat = false, none, none, none, {}, none, none, none))
    }
}
