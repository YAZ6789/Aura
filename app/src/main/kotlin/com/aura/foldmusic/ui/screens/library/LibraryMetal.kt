package com.aura.foldmusic.ui.screens.library

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.services.AuraHaptics
import com.aura.foldmusic.ui.components.AuraAsyncImage
import com.aura.foldmusic.ui.screens.decks.DeckTexture

// The look of the window: metal, glass, buttons and signs

internal class Feel(private val haptics: AuraHaptics?, private val on: Boolean) {
    fun tap() { haptics?.tap(on) }
    fun key() { haptics?.mechanicalClick(on) }
    fun skip() { haptics?.skip(on) }
    fun detent() { haptics?.faderDetent(on) }
    fun tick(speed: Float = 0f) { haptics?.clickWheelTick(on, speed) }
    fun bump() { haptics?.menuBoundaryBump(on) }
}

@Composable
internal fun Modifier.brushedMetal(): Modifier {
    val look = LocalLook.current
    val sheen = remember(look) { Brush.horizontalGradient(listOf(0.22f, 0f, 0.16f, 0f).map { Color.White.copy(alpha = it * (0.3f + 0.7f * look.gleam)) }) }
    return drawBehind {
        drawRect(look.metal)
        drawRect(sheen)
        drawRect(DeckTexture.brushed, alpha = if (look.dark) 0.5f else 0.8f)
        drawLine(Color.White.copy(alpha = 0.8f * look.gleam), Offset.Zero, Offset(size.width, 0f), 1.5.dp.toPx())
    }
}

@Composable
internal fun MetalTitle(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier, MetalInk, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
    style = TextStyle(shadow = Etched)
)

@Composable
internal fun Modifier.press(label: String, role: Role = Role.Button, source: MutableInteractionSource, enabled: Boolean = true, onClick: () -> Unit) =
    clickable(source, null, enabled, label, role, onClick).semantics { contentDescription = label }

/** Round polished button, as on the original window. */
@Composable
internal fun ChromeButton(label: String, glyph: Glyph, size: Dp, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 1400f), label = "press")
    val look = LocalLook.current
    Box(Modifier.size(maxOf(size, 48.dp)).press(label, source = source, onClick = onClick), Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2
            // Well in the metal, bright rim, then the domed face
            drawCircle(look.well, r)
            drawCircle(look.ring, r - 1.5.dp.toPx())
            val face = r - 2.6.dp.toPx()
            fun c(i: Int) = androidx.compose.ui.graphics.lerp(look.dome[i], Color.Black, depth * 0.16f)
            drawCircle(Brush.verticalGradient(0f to c(0), 0.48f to c(1), 0.52f to c(2), 1f to c(3)), face)
            drawOval(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = look.domeGloss * (1 - depth * 0.6f)), Color.White.copy(alpha = 0.1f * look.domeGloss)), r - face, r),
                Offset(r - face * 0.72f, r - face * 0.94f), Size(face * 1.44f, face * 0.9f)
            )
        }
        GlyphIcon(glyph, look.domeInk, Modifier.size(size * 0.42f).offset(x = if (glyph == Glyph.PLAY) size * 0.03f else 0.dp))
    }
}

/** Small square-ish button sitting flush in the metal. */
@Composable
internal fun MetalButton(label: String, glyph: Glyph, modifier: Modifier = Modifier, on: Boolean = false, ink: Color? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(modifier.size(48.dp).press(label, source = source, enabled = enabled, onClick = onClick).semantics { if (on) selected = true }, Alignment.Center) {
        Box(Modifier.size(34.dp, 30.dp).gel(pressed || on), Alignment.Center) { GlyphIcon(glyph, ink ?: if (on) Color.White else MetalInk.copy(alpha = if (enabled) 1f else 0.38f), Modifier.size(14.dp)) }
    }
}

@Composable
internal fun Modifier.gel(down: Boolean, radius: Dp = 7.dp): Modifier {
    val look = LocalLook.current
    return drawBehind {
        val r = CornerRadius(radius.toPx())
        drawRoundRect(Color.White.copy(alpha = 0.55f * look.gleam), Offset(0f, 1.2.dp.toPx()), size, r)
        drawRoundRect(if (down) look.keyDown else look.key, cornerRadius = r)
        drawRoundRect(look.keyRim, cornerRadius = r, style = Stroke(1.dp.toPx()))
    }
}

/** Two or more buttons in one, of which one is pressed in. [content] draws what is on the one with that number, in the ink it is given. */
@Composable
internal fun GelSegments(names: List<String>, chosen: Int, each: Dp, onPick: (Int) -> Unit, content: @Composable (Int, Color) -> Unit) {
    val look = LocalLook.current
    Box(Modifier.height(48.dp), Alignment.Center) {
        Box(Modifier.size(each * names.size, 30.dp).gel(false))
        Row {
            names.forEachIndexed { i, name ->
                val on = i == chosen
                val source = remember { MutableInteractionSource() }
                Box(
                    Modifier.size(each, 48.dp).press(name, Role.Tab, source) { onPick(i) }.semantics { selected = on }.drawBehind {
                        val h = 30.dp.toPx()
                        val top = (size.height - h) / 2
                        if (on) {
                            val left = if (i == 0) CornerRadius(7.dp.toPx()) else CornerRadius.Zero
                            val right = if (i == names.lastIndex) CornerRadius(7.dp.toPx()) else CornerRadius.Zero
                            drawPath(Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(Offset(0f, top), Size(size.width, h)), left, right, right, left)) }, look.keyOn)
                        }
                        if (i < names.lastIndex) drawLine(look.keyRim, Offset(size.width, top + 1), Offset(size.width, top + h - 1), 1.dp.toPx())
                    }, Alignment.Center
                ) { content(i, if (on) Color.White else MetalInk) }
            }
        }
    }
}

@Composable
internal fun GelButton(label: String, glyph: Glyph?, modifier: Modifier = Modifier, blue: Boolean = false, glyphInk: Color? = null, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = if (blue) Color.White else Ink
    Box(modifier.height(48.dp).press(label, source = source, onClick = onClick), Alignment.Center) {
        Row(
            Modifier
                .height(34.dp)
                .then(if (blue) Modifier.aqua(pressed, LocalLook.current.gleam) else Modifier.gel(pressed, 17.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            glyph?.let { GlyphIcon(it, glyphInk ?: ink, Modifier.size(13.dp)) }
            Text(
                label, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                style = if (blue) TextStyle(shadow = Shadow(Color(0x80123E7C), Offset(0f, 2f), 2f)) else TextStyle.Default
            )
        }
    }
}

private fun Modifier.aqua(down: Boolean, gleam: Float) = drawBehind {
    val r = CornerRadius(size.height / 2)
    drawRoundRect(Color.White.copy(alpha = 0.55f * gleam), Offset(0f, 1.2.dp.toPx()), size, r)
    drawRoundRect(
        Brush.verticalGradient(
            if (down) listOf(Color(0xFF1B4E9C), Color(0xFF2F70C4), Color(0xFF4E92DA))
            else listOf(Color(0xFF3F86DC), Color(0xFF2468C6), Color(0xFF3F8EE4), Color(0xFF6DB4F4))
        ), cornerRadius = r
    )
    drawRoundRect(Color(0xFF1B457F), cornerRadius = r, style = Stroke(1.dp.toPx()))
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f)), 1.dp.toPx(), size.height * 0.45f),
        Offset(size.height * 0.28f, 1.6.dp.toPx()), Size(size.width - size.height * 0.56f, size.height * 0.4f), CornerRadius(size.height * 0.2f)
    )
}

/** Follows a finger along a horizontal strip and reports how far along it is. */
internal fun Modifier.slide(insetDp: Dp = 0.dp, onStart: () -> Unit, onMove: (Float) -> Unit, onEnd: () -> Unit) = pointerInput(Unit) {
    val inset = insetDp.toPx()
    fun ratio(x: Float) = ((x - inset) / (size.width - inset * 2).coerceAtLeast(1f)).coerceIn(0f, 1f)
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onStart()
        onMove(ratio(down.position.x))
        try {
            horizontalDrag(down.id) { it.consume(); onMove(ratio(it.position.x)) }
        } finally {
            onEnd()
        }
    }
}

internal fun DrawScope.knob(at: Offset, r: Float) {
    drawCircle(Color.Black.copy(alpha = 0.22f), r + 1, at + Offset(0f, r * 0.2f))
    drawCircle(Color(0xFF63686E), r, at)
    drawCircle(Brush.verticalGradient(listOf(Color.White, Color(0xFFC4C8CC), Color(0xFFF2F3F4)), at.y - r, at.y + r), r - 1.dp.toPx(), at)
}

@Composable
internal fun Modifier.ruled(rowDp: Dp = 48.dp): Modifier {
    val stripe = LocalLook.current.stripe
    return drawBehind {
        val h = rowDp.toPx()
        var y = h
        while (y < size.height) { drawRect(stripe, Offset(0f, y), Size(size.width, minOf(h, size.height - y))); y += h * 2 }
    }
}

/** The striped "working on it" bar. */
@Composable
internal fun BarberPole(modifier: Modifier) {
    val move by rememberInfiniteTransition(label = "pole").animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "pole")
    Canvas(modifier.clip(RoundedCornerShape(50)).semantics { contentDescription = "Loading" }) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFBBD9F8), Color(0xFFE8F4FF), Color(0xFFA5CDF5))))
        val w = size.height * 1.7f
        var x = -w * 2 + move * w
        while (x < size.width + w) {
            drawPath(Path().apply { moveTo(x, size.height); lineTo(x + w / 2, size.height); lineTo(x + w / 2 + size.height, 0f); lineTo(x + size.height, 0f); close() },
                Brush.verticalGradient(listOf(Color(0xFF3F86DC), Color(0xFF66AAF0), Color(0xFF2468C6))))
            x += w
        }
        drawRoundRect(Color(0xFF6C7C90), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
    }
}

@Composable
internal fun CoverArt(url: String?, title: String, modifier: Modifier) {
    Box(modifier) {
        BlankCover(title, Modifier.fillMaxSize())
        if (!url.isNullOrBlank()) AuraAsyncImage(url, null, modifier = Modifier.fillMaxSize())
    }
}

/** A plain sleeve in a colour of its own, for covers that are missing or still loading. */
@Composable
internal fun BlankCover(title: String, modifier: Modifier) {
    val hue = remember(title) { ((title.hashCode() % 360) + 360) % 360f }
    Canvas(modifier) {
        drawRect(Brush.linearGradient(listOf(Color.hsv(hue, 0.30f, 0.80f), Color.hsv((hue + 28) % 360f, 0.46f, 0.50f)), Offset.Zero, Offset(size.width, size.height)))
        val g = size.minDimension * 0.42f
        translate(Offset((size.width - g) / 2, (size.height - g) / 2)) { glyph(Glyph.NOTE, Color.White.copy(alpha = 0.72f), Size(g, g)) }
    }
}

internal inline fun DrawScope.translate(by: Offset, block: DrawScope.() -> Unit) {
    drawContext.transform.translate(by.x, by.y)
    block()
    drawContext.transform.translate(-by.x, -by.y)
}

internal enum class SourceIcon { NOW, QUEUE, HEART, DISC, PERSON, NOTE, PLAYLIST, SMART }

internal fun heart(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.5f, h * 0.93f)
    cubicTo(w * 0.12f, h * 0.64f, 0f, h * 0.46f, 0f, h * 0.29f)
    cubicTo(0f, h * 0.02f, w * 0.38f, -h * 0.04f, w * 0.5f, h * 0.24f)
    cubicTo(w * 0.62f, -h * 0.04f, w, h * 0.02f, w, h * 0.29f)
    cubicTo(w, h * 0.46f, w * 0.88f, h * 0.64f, w * 0.5f, h * 0.93f)
    close()
}

internal fun DrawScope.sourceIcon(icon: SourceIcon) {
    val w = size.width
    val h = size.height
    fun shade(light: Long, dark: Long) = Brush.verticalGradient(listOf(Color(light), Color(dark)))
    val rim = Stroke(1.dp.toPx())
    when (icon) {
        SourceIcon.HEART -> { drawPath(heart(w, h), shade(0xFFFF8A8F, 0xFFD02238)); drawPath(heart(w, h), Color(0xFF9E1226), style = rim) }
        SourceIcon.DISC -> {
            drawCircle(shade(0xFFF7F9FB, 0xFF9FABB9)); drawCircle(Color(0xFF5E6B7A), style = rim)
            drawArc(Color(0x665AA9F0), -60f, 50f, true); drawArc(Color(0x66F0A35A), 120f, 50f, true)
            drawCircle(Color(0xFF5E6B7A), w * 0.17f, style = rim); drawCircle(Color.White, w * 0.12f)
        }
        SourceIcon.PERSON -> {
            val body = Path().apply { moveTo(w * 0.08f, h); cubicTo(w * 0.08f, h * 0.5f, w * 0.92f, h * 0.5f, w * 0.92f, h); close() }
            drawPath(body, shade(0xFF8ACB8E, 0xFF2F8444)); drawPath(body, Color(0xFF1E5E30), style = rim)
            drawCircle(shade(0xFFFFE0BC, 0xFFE0A468), w * 0.24f, Offset(w / 2, h * 0.32f)); drawCircle(Color(0xFF9C6530), w * 0.24f, Offset(w / 2, h * 0.32f), style = rim)
        }
        SourceIcon.NOTE -> { drawRoundRect(shade(0xFFB79BEE, 0xFF6A41B8), cornerRadius = CornerRadius(w * 0.22f)); drawRoundRect(Color(0xFF472785), cornerRadius = CornerRadius(w * 0.22f), style = rim); translate(Offset(w * 0.2f, h * 0.2f)) { glyph(Glyph.NOTE, Color.White, Size(w * 0.6f, h * 0.6f)) } }
        SourceIcon.PLAYLIST -> {
            val at = Offset(w * 0.1f, 0f)
            val s = Size(w * 0.8f, h)
            drawRoundRect(shade(0xFFFFFFFF, 0xFFD3E2F5), at, s, CornerRadius(w * 0.08f)); drawRoundRect(Color(0xFF5A7CA8), at, s, CornerRadius(w * 0.08f), style = rim)
            for (i in 0..3) { val y = h * (0.21f + i * 0.2f); drawLine(Color(0xFF3F78C4), Offset(w * 0.26f, y), Offset(w * (if (i == 3) 0.56f else 0.75f), y), 1.6.dp.toPx(), StrokeCap.Round) }
        }
        // The gear of the lists that fill themselves
        SourceIcon.SMART -> {
            drawRoundRect(shade(0xFFC7A4EE, 0xFF7A4BC0), cornerRadius = CornerRadius(w * 0.22f)); drawRoundRect(Color(0xFF4F2C86), cornerRadius = CornerRadius(w * 0.22f), style = rim)
            translate(Offset(w * 0.18f, h * 0.18f)) { glyph(Glyph.GEAR, Color.White, Size(w * 0.64f, h * 0.64f)) }
        }
        SourceIcon.NOW -> {
            drawRoundRect(shade(0xFFFFC46B, 0xFFE07A1E), cornerRadius = CornerRadius(w * 0.22f)); drawRoundRect(Color(0xFF9A4E0C), cornerRadius = CornerRadius(w * 0.22f), style = rim)
            translate(Offset(w * 0.2f, h * 0.2f)) { glyph(Glyph.SPEAKER, Color.White, Size(w * 0.68f, h * 0.6f)) }
        }
        SourceIcon.QUEUE -> {
            drawRoundRect(shade(0xFF8FC1F7, 0xFF2A69C4), cornerRadius = CornerRadius(w * 0.22f)); drawRoundRect(Color(0xFF1B4688), cornerRadius = CornerRadius(w * 0.22f), style = rim)
            drawPath(Path().apply { moveTo(w * 0.36f, h * 0.25f); lineTo(w * 0.76f, h * 0.5f); lineTo(w * 0.36f, h * 0.75f); close() }, Color.White)
        }
    }
}

internal enum class Glyph { PLAY, PAUSE, NEXT, PREVIOUS, NOTE, SPEAKER, QUIET, LIST, GRID, FLOW, BROWSE, SEARCH, CLOSE, BACK, FORWARD, SHUFFLE, HEART, MOON, SUN, GEAR, ART, REPEAT, BURST, POD, BESIDE }

@Composable
internal fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier) = Canvas(modifier) { glyph(glyph, color, size) }

internal fun DrawScope.glyph(glyph: Glyph, color: Color, box: Size) {
    val w = box.width
    val h = box.height
    val line = Stroke(w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun tri(x: Float, y: Float, tw: Float, th: Float, right: Boolean = true) = drawPath(Path().apply {
        if (right) { moveTo(x, y); lineTo(x + tw, y + th / 2); lineTo(x, y + th) } else { moveTo(x + tw, y); lineTo(x, y + th / 2); lineTo(x + tw, y + th) }
        close()
    }, color)
    fun rect(x: Float, y: Float, rw: Float, rh: Float) = drawRect(color, Offset(x * w, y * h), Size(rw * w, rh * h))
    when (glyph) {
        Glyph.PLAY -> tri(w * 0.12f, 0f, w * 0.84f, h)
        Glyph.PAUSE -> { rect(0.14f, 0.04f, 0.26f, 0.92f); rect(0.60f, 0.04f, 0.26f, 0.92f) }
        Glyph.NEXT -> { tri(0f, h * 0.14f, w * 0.44f, h * 0.72f); tri(w * 0.42f, h * 0.14f, w * 0.44f, h * 0.72f); rect(0.86f, 0.14f, 0.13f, 0.72f) }
        Glyph.PREVIOUS -> { rect(0.01f, 0.14f, 0.13f, 0.72f); tri(w * 0.14f, h * 0.14f, w * 0.44f, h * 0.72f, false); tri(w * 0.56f, h * 0.14f, w * 0.44f, h * 0.72f, false) }
        Glyph.NOTE -> {
            drawOval(color, Offset(w * 0.06f, h * 0.68f), Size(w * 0.34f, h * 0.27f)); drawOval(color, Offset(w * 0.58f, h * 0.58f), Size(w * 0.34f, h * 0.27f))
            rect(0.31f, 0.16f, 0.09f, 0.66f); rect(0.83f, 0.06f, 0.09f, 0.66f)
            drawPath(Path().apply { moveTo(w * 0.31f, h * 0.16f); lineTo(w * 0.92f, h * 0.04f); lineTo(w * 0.92f, h * 0.24f); lineTo(w * 0.31f, h * 0.36f); close() }, color)
        }
        Glyph.SPEAKER, Glyph.QUIET -> {
            drawPath(Path().apply { moveTo(0f, h * 0.34f); lineTo(w * 0.2f, h * 0.34f); lineTo(w * 0.46f, h * 0.1f); lineTo(w * 0.46f, h * 0.9f); lineTo(w * 0.2f, h * 0.66f); lineTo(0f, h * 0.66f); close() }, color)
            val s = Stroke(w * 0.1f, cap = StrokeCap.Round)
            if (glyph == Glyph.SPEAKER) {
                drawArc(color, -42f, 84f, false, Offset(w * 0.34f, h * 0.29f), Size(w * 0.38f, h * 0.42f), style = s)
                drawArc(color, -46f, 92f, false, Offset(w * 0.26f, h * 0.1f), Size(w * 0.7f, h * 0.8f), style = s)
            }
        }
        Glyph.LIST -> for (i in 0..3) rect(0f, 0.08f + i * 0.25f, 1f, 0.11f)
        Glyph.GRID -> for (x in 0..1) for (y in 0..1) rect(x * 0.56f, y * 0.56f, 0.44f, 0.44f)
        Glyph.FLOW -> {
            rect(0.29f, 0.14f, 0.42f, 0.72f)
            for (left in listOf(true, false)) drawPath(Path().apply {
                fun x(v: Float) = if (left) v * w else (1 - v) * w
                moveTo(x(0f), h * 0.12f); lineTo(x(0.2f), h * 0.24f); lineTo(x(0.2f), h * 0.76f); lineTo(x(0f), h * 0.88f); close()
            }, color)
        }
        Glyph.BROWSE -> {
            drawRect(color, Offset(w * 0.05f, h * 0.1f), Size(w * 0.9f, h * 0.8f), style = Stroke(w * 0.1f))
            rect(0.05f, 0.5f, 0.9f, 0.1f); rect(0.45f, 0.1f, 0.1f, 0.45f)
        }
        Glyph.SEARCH -> { drawCircle(color, w * 0.34f, Offset(w * 0.42f, h * 0.42f), style = line); drawLine(color, Offset(w * 0.68f, h * 0.68f), Offset(w * 0.95f, h * 0.95f), w * 0.15f, StrokeCap.Round) }
        Glyph.CLOSE -> { val s = w * 0.17f; drawLine(color, Offset(w * 0.08f, h * 0.08f), Offset(w * 0.92f, h * 0.92f), s, StrokeCap.Round); drawLine(color, Offset(w * 0.92f, h * 0.08f), Offset(w * 0.08f, h * 0.92f), s, StrokeCap.Round) }
        Glyph.BACK -> tri(w * 0.08f, h * 0.04f, w * 0.72f, h * 0.92f, false)
        Glyph.FORWARD -> drawPath(Path().apply { moveTo(w * 0.3f, h * 0.08f); lineTo(w * 0.72f, h * 0.5f); lineTo(w * 0.3f, h * 0.92f) }, color, style = Stroke(w * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Glyph.HEART -> drawPath(heart(w, h), color)
        Glyph.MOON -> drawPath(Path().apply { moveTo(w * 0.42f, h * 0.04f); cubicTo(w * 0.24f, h * 0.44f, w * 0.52f, h * 0.80f, w * 0.96f, h * 0.68f); cubicTo(w * 0.72f, h * 1.10f, w * 0.06f, h * 1.02f, w * 0.04f, h * 0.50f); cubicTo(w * 0.04f, h * 0.24f, w * 0.20f, h * 0.08f, w * 0.42f, h * 0.04f); close() }, color)
        Glyph.SUN -> {
            drawCircle(color, w * 0.24f, Offset(w / 2, h / 2))
            for (i in 0..7) rotate(i * 45f, Offset(w / 2, h / 2)) { drawLine(color, Offset(w / 2, h * 0.02f), Offset(w / 2, h * 0.14f), w * 0.11f, StrokeCap.Round) }
        }
        Glyph.GEAR -> {
            for (i in 0..7) rotate(i * 45f, Offset(w / 2, h / 2)) { rect(0.40f, 0f, 0.20f, 0.24f) }
            drawCircle(color, w * 0.27f, Offset(w / 2, h / 2), style = Stroke(w * 0.22f))
        }
        // A sleeve with its record looking out
        Glyph.ART -> { drawCircle(color, w * 0.30f, Offset(w * 0.66f, h * 0.5f), style = Stroke(w * 0.10f)); drawRect(color, Offset(0f, h * 0.14f), Size(w * 0.68f, h * 0.72f)) }
        // An album beside its songs
        Glyph.BESIDE -> { rect(0f, 0.10f, 0.42f, 0.46f); for (i in 0..3) rect(0.54f, 0.10f + i * 0.23f, 0.46f, 0.11f) }
        Glyph.REPEAT -> for (up in listOf(true, false)) rotate(if (up) 0f else 180f, Offset(w / 2, h / 2)) {
            drawPath(Path().apply { moveTo(w * 0.05f, h * 0.52f); lineTo(w * 0.05f, h * 0.36f); quadraticTo(w * 0.05f, h * 0.20f, w * 0.22f, h * 0.20f); lineTo(w * 0.70f, h * 0.20f) }, color, style = Stroke(w * 0.13f))
            drawPath(Path().apply { moveTo(w * 0.66f, 0f); lineTo(w * 0.96f, h * 0.20f); lineTo(w * 0.66f, h * 0.40f); close() }, color)
        }
        Glyph.BURST -> {
            drawCircle(color, w * 0.13f, Offset(w / 2, h / 2))
            for (i in 0..11) rotate(i * 30f, Offset(w / 2, h / 2)) { drawLine(color, Offset(w / 2, h * if (i % 2 == 0) 0f else 0.12f), Offset(w / 2, h * 0.27f), w * 0.08f, StrokeCap.Round) }
        }
        Glyph.POD -> {
            drawRoundRect(color, Offset(w * 0.18f, 0f), Size(w * 0.64f, h), CornerRadius(w * 0.12f), style = Stroke(w * 0.10f))
            rect(0.32f, 0.15f, 0.36f, 0.24f); drawCircle(color, w * 0.17f, Offset(w / 2, h * 0.68f), style = Stroke(w * 0.10f))
        }
        Glyph.SHUFFLE -> {
            for (up in listOf(true, false)) {
                fun y(v: Float) = (if (up) v else 1 - v) * h
                drawPath(Path().apply { moveTo(0f, y(0.78f)); lineTo(w * 0.2f, y(0.78f)); cubicTo(w * 0.5f, y(0.78f), w * 0.44f, y(0.22f), w * 0.72f, y(0.22f)) }, color, style = Stroke(w * 0.12f))
                drawPath(Path().apply { moveTo(w * 0.7f, y(0f)); lineTo(w, y(0.22f)); lineTo(w * 0.7f, y(0.44f)); close() }, color)
            }
        }
    }
}
