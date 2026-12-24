package com.aura.foldmusic.ui.screens.decks

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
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
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.Mixtape
import com.aura.foldmusic.ui.screens.library.translate
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------------------------------
// Player body and door
// ---------------------------------------------------------------------------------------------------------------------

@Composable
internal fun PlayerBody(design: CassetteDesign, colors: List<Color>, splitAt: Dp, speaks: Boolean = true) {
    // Only the clear player shows them; they pass over into those of the next song
    val tint = if (design == CassetteDesign.CLEAR) colors.map { animateColorAsState(it, tween(900), label = "tint").value } else colors
    val measurer = rememberTextMeasurer()
    Box(Modifier.fillMaxSize().drawWithCache {
        val w = size.width
        val h = size.height
        val split = splitAt.toPx().coerceAtMost(h)
        val soft = design == CassetteDesign.WHITE
        val upper = Brush.verticalGradient(if (soft) listOf(design.body.lighter(0.4f), design.body, design.body.darker(0.05f)) else listOf(design.body.lighter(0.20f), design.body, design.body.darker(0.16f)))
        val clear = design == CassetteDesign.CLEAR
        val shade = if (soft) 0.30f else if (clear) 0.45f else 1f
        val vignette = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent, Color.Black.copy(alpha = 0.20f * shade)), Offset(w * 0.35f, h * 0.10f), h)
        val edge = w * 0.022f
        val sides = Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.38f * shade), edge / w to Color.White.copy(alpha = 0.14f), edge * 2 / w to Color.Transparent,
            1f - edge * 2 / w to Color.Transparent, 1f - edge / w to Color.White.copy(alpha = 0.08f), 1f to Color.Black.copy(alpha = 0.42f * shade)
        )
        // Small print, pressed into the body between the door and the controls
        val print = TextStyle(color = design.ink.copy(alpha = 0.80f), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = if (soft) 0.2.sp else 1.1.sp)
        val plate = if (split < h) design.plate.toList().map { measurer.measure(it, print) } else emptyList()
        val margin = w * 0.040f
        val sheen = Brush.linearGradient(0.20f to Color.Transparent, 0.42f to Color.White.copy(alpha = 0.20f), 0.64f to Color.Transparent, start = Offset.Zero, end = Offset(w, h * 0.9f))
        val polished = Brush.horizontalGradient(listOf(Color(0xFF9EA3AA), Color(0xFFF7F8FA), Color(0xFFB4B9C0), Color(0xFFF2F3F5), Color(0xFF8D9299)))
        onDrawBehind {
            drawRect(upper)
            when (design) {
                CassetteDesign.CHROME -> { drawRect(DeckTexture.brushed); if (speaks) bolts(design) }
                CassetteDesign.SPORT -> {
                    // Moulded plastic: a soft wide highlight, and ribbed rubber down both sides
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.40f), Color.Transparent), 0f, h * 0.10f), size = Size(w, h * 0.10f))
                    drawRect(DeckTexture.blasted, alpha = 0.35f)
                }
                // Colored metal: the brushing shows, and the light lies across it in one wide band
                CassetteDesign.RED -> { drawRect(DeckTexture.brushed, alpha = 0.75f); drawRect(sheen); if (speaks) bolts(design) }
                CassetteDesign.CLEAR -> { frosted(tint, split); if (speaks) bolts(design) }
                CassetteDesign.HIFI -> { drawRect(DeckTexture.brushed, alpha = 0.55f); if (speaks) bolts(design) }
                CassetteDesign.WHITE -> drawRect(DeckTexture.blasted, alpha = 0.22f)
            }
            if (soft) drawRect(Color.Black.copy(alpha = 0.10f), Offset(0f, split), Size(w, 1.dp.toPx())) else if (!clear) seam(split)
            if (design == CassetteDesign.HIFI) drawRect(design.accent.copy(alpha = 0.55f), Offset(0f, split + w * 0.004f), Size(w, w * 0.0022f))
            if (design == CassetteDesign.RED) drawRect(polished, Offset(0f, split - w * 0.0035f), Size(w, w * 0.007f))
            if (speaks) speaker(design)
            drawRect(vignette)
            drawRect(sides)
            if (design == CassetteDesign.SPORT) ribs()
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f * if (design == CassetteDesign.HIFI) 0.4f else 1f), Color.Transparent), 0f, edge), size = Size(w, edge))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f * shade)), h - edge * 2, h), Offset(0f, h - edge * 2), Size(w, edge * 2))
            plate.forEachIndexed { i, t ->
                val at = Offset(if (i == 0) margin else w - margin - t.size.width, split + w * 0.0215f - t.size.height / 2)
                if (design.edge > 0.2f) drawText(t, Color.White, at + Offset(0f, 1f), alpha = 0.55f)
                drawText(t, topLeft = at)
            }
        }
    })
}

/** Thick frosted plastic. The song's colors shine through it from inside, all out of focus; the walls catch the light. */
private fun DrawScope.frosted(tint: List<Color>, split: Float) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(tint[0].lighter(0.78f), tint[1].lighter(0.66f), tint[2].lighter(0.58f))))
    fun glow(c: Color, x: Float, y: Float, r: Float) {
        val at = Offset(w * x, h * y)
        drawCircle(Brush.radialGradient(0f to c.copy(alpha = 0.85f), 0.45f to c.copy(alpha = 0.48f), 1f to Color.Transparent, center = at, radius = w * r), w * r, at)
    }
    glow(tint[0], 0.08f, 0.12f, 1.00f)
    glow(tint[1], 1.02f, 0.58f, 0.95f)
    glow(tint[2], 0.10f, 0.96f, 0.90f)
    drawRect(DeckTexture.blasted, alpha = 0.18f)
    // The hollow inside: its walls throw a soft shadow, and the lower edge is lit
    val wall = min(w * 0.024f, 10.dp.toPx())
    val top = if (split < h) split - w * 0.004f else wall
    val room = Rect(wall, top, w - wall, h - wall)
    val corner = w * 0.050f
    clipPath(Path().apply { addRoundRect(RoundRect(room, CornerRadius(corner))) }) {
        drawRect(Color.White.copy(alpha = 0.16f), room.topLeft, room.size)
        softInside(room, corner, w * 0.060f, 0.17f)
        drawRect(
            Brush.linearGradient(0.18f to Color.Transparent, 0.36f to Color.White.copy(alpha = 0.34f), 0.42f to Color.White.copy(alpha = 0.10f), 0.62f to Color.Transparent, start = room.topLeft, end = room.bottomRight),
            room.topLeft, room.size
        )
    }
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.95f)), room.top, room.bottom), room.topLeft, room.size, CornerRadius(corner), style = Stroke(w * 0.0045f))
}

/** Ribbed rubber along both sides, so it doesn't slip out of a wet hand. */
private fun DrawScope.ribs() {
    val w = size.width
    val wide = w * 0.024f
    val step = w * 0.0155f
    for (x in listOf(0f, w - wide)) {
        drawRect(Brush.horizontalGradient(listOf(Color(0xFF24262A), Color(0xFF4A4E54), Color(0xFF2A2C30)), x, x + wide), Offset(x, 0f), Size(wide, size.height))
        var y = step / 2
        while (y < size.height) {
            drawRect(Color.Black.copy(alpha = 0.50f), Offset(x, y), Size(wide, step * 0.42f))
            drawRect(Color.White.copy(alpha = 0.16f), Offset(x, y + step * 0.42f), Size(wide, step * 0.12f))
            y += step
        }
    }
}

/** The bolts that hold the front, left and right of the speaker. */
private fun DrawScope.bolts(design: CassetteDesign) {
    val y = size.height - 31.dp.toPx()
    for ((x, turn) in listOf(0.065f to 30f, 0.935f to -20f)) {
        val c = Offset(size.width * x, y)
        if (design != CassetteDesign.HIFI) screw(c, size.width * 0.0125f, turn)
        else {
            drawCircle(Color.Black.copy(alpha = 0.55f), size.width * 0.0145f, c)
            drawCircle(Brush.verticalGradient(listOf(Color(0xFF5A5D63), Color(0xFF232427)), c.y - size.width * 0.012f, c.y + size.width * 0.012f), size.width * 0.012f, c)
            drawCircle(Color(0xFF0C0C0D), size.width * 0.0055f, c)
        }
    }
}

/** Speaker openings under the keys: punched holes, long slots, or a row of short ones standing up. */
private fun DrawScope.speaker(design: CassetteDesign) {
    val w = size.width
    val mid = size.height - 31.dp.toPx()
    val soft = design == CassetteDesign.WHITE
    val dark = Brush.verticalGradient(if (design == CassetteDesign.CLEAR) listOf(Color(0xB3101418), Color(0x80202830)) else if (soft) listOf(Color(0xFF6C6A64), Color(0xFF8D8B84)) else listOf(Color(0xFF050506), Color(0xFF1B1D20)), mid - w * 0.04f, mid + w * 0.04f)
    val light = Color.White.copy(alpha = design.edge)
    if (design == CassetteDesign.SPORT || design == CassetteDesign.HIFI) {
        val tall = w * if (design == CassetteDesign.SPORT) 0.0105f else 0.0045f
        val rows = if (design == CassetteDesign.SPORT) 1 else 2
        for (i in -rows..rows) {
            val at = Offset(w * 0.20f, mid + i * w * (if (rows == 1) 0.0245f else 0.0135f) - tall / 2)
            drawRoundRect(light, at + Offset(0f, w * 0.0025f), Size(w * 0.60f, tall), CornerRadius(tall))
            drawRoundRect(dark, at, Size(w * 0.60f, tall), CornerRadius(tall))
        }
    } else if (design == CassetteDesign.RED) {
        val slot = Size(w * 0.0085f, w * 0.052f)
        for (i in -13..13) {
            val at = Offset(w / 2 + i * w * 0.0225f - slot.width / 2, mid - slot.height / 2)
            drawRoundRect(light, at + Offset(0f, w * 0.0025f), slot, CornerRadius(slot.width))
            drawRoundRect(dark, at, slot, CornerRadius(slot.width))
        }
    } else {
        val step = w * 0.0225f
        for (row in -1..1) for (i in -14..14) {
            // Rows that lie between each other, or a strict grid
            if (!soft && row != 0 && i == 14) continue
            val c = Offset(w / 2 + (i + if (row != 0 && !soft) 0.5f else 0f) * step, mid + row * step * if (soft) 1f else 0.87f)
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

/** Recess the cassette sits in, with the frame around it. */
@Composable
internal fun Modifier.door(design: CassetteDesign): Modifier = drawWithCache {
    val w = size.width
    val r = CornerRadius(w * 0.042f)
    val frame = w * 0.014f
    val inner = CornerRadius(w * 0.032f)
    val rim = when (design) {
        CassetteDesign.CHROME -> listOf(Color(0xFFF7F8FA), Color(0xFF8E949C), Color(0xFFE7E9EC))
        CassetteDesign.SPORT -> listOf(Color(0xFF45484D), Color(0xFF1D1F22), Color(0xFF33363A))
        CassetteDesign.RED -> listOf(Color(0xFFE9EBEE), Color(0xFF7C8189), Color(0xFFD5D8DC))
        CassetteDesign.CLEAR -> listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.80f))
        CassetteDesign.HIFI -> listOf(Color(0xFF4A4C51), Color(0xFF131416), Color(0xFF303236))
        CassetteDesign.WHITE -> listOf(Color(0xFFD5D3CC), Color(0xFFE3E1DA), Color(0xFFFBFAF6))
    }
    val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
    val well = Size(w - frame * 2, size.height - frame * 2)
    val wellPath = Path().apply { addRoundRect(RoundRect(Rect(Offset(frame, frame), well), inner)) }
    val clear = design == CassetteDesign.CLEAR
    val floor = Brush.verticalGradient(if (clear) listOf(Color(0x73101418), Color(0x26202A32)) else listOf(Color(0xFF070809), Color(0xFF1C1E22)))
    onDrawBehind {
        val lip = w * 0.005f
        if (clear) {
            // The color inside goes on behind the cassette
            clipPath(outline, ClipOp.Difference) { softShadow(Offset.Zero, size, r.x, w * 0.030f, 0.34f) }
            drawRoundRect(Brush.verticalGradient(rim), Offset(frame / 2, frame / 2), Size(w - frame, size.height - frame), CornerRadius(w * 0.037f), style = Stroke(frame))
        } else {
            drawRoundRect(Color.Black.copy(alpha = if (design == CassetteDesign.WHITE) 0.12f else 0.40f), Offset(0f, -lip), size, r)
            drawRoundRect(Color.White.copy(alpha = design.edge * 1.1f), Offset(0f, lip), size, r)
            drawRoundRect(Brush.verticalGradient(rim), cornerRadius = r)
        }
        if (design == CassetteDesign.SPORT) for (i in 0..1) drawRoundRect(
            if (i == 0) Color(0xFFDB3B26) else Color.Black.copy(alpha = 0.6f), Offset(frame * 0.42f, frame * 0.42f),
            Size(w - frame * 0.84f, size.height - frame * 0.84f), CornerRadius(w * 0.037f), Stroke(if (i == 0) frame * 0.50f else frame * 0.07f)
        )
        if (design == CassetteDesign.HIFI) drawRoundRect(design.accent.copy(alpha = 0.70f), Offset(frame * 0.8f, frame * 0.8f), Size(w - frame * 1.6f, size.height - frame * 1.6f), CornerRadius(w * 0.034f), Stroke(w * 0.0022f))
        clipPath(wellPath) {
            drawRect(floor)
            if (clear) softInside(Rect(Offset(frame, frame), well), inner.x, w * 0.045f, 0.40f)
            else drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent), frame, frame + w * 0.05f), Offset(0f, frame), Size(w, w * 0.05f))
        }
    }
}

/** Clear door in front of the cassette: one soft reflection, brighter top edge. The clear player has a thick one. */
internal fun Modifier.doorGlass(design: CassetteDesign): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val f = w * 0.014f
    val clip = Path().apply { addRoundRect(RoundRect(Rect(f, f, w - f, h - f), CornerRadius(w * 0.032f))) }
    val streak = Path().apply { moveTo(w * 0.60f, 0f); lineTo(w * 0.80f, 0f); lineTo(w * 0.46f, h); lineTo(w * 0.26f, h); close() }
    val thin = Path().apply { moveTo(w * 0.835f, 0f); lineTo(w * 0.86f, 0f); lineTo(w * 0.52f, h); lineTo(w * 0.495f, h); close() }
    val sheen = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.105f), Color.White.copy(alpha = 0.025f)))
    val soft = Brush.linearGradient(0.34f to Color.Transparent, 0.49f to Color.White.copy(alpha = 0.22f), 0.53f to Color.White.copy(alpha = 0.07f), 0.66f to Color.Transparent, start = Offset(w, 0f), end = Offset(0f, h))
    onDrawBehind {
        if (design == CassetteDesign.CLEAR) clipPath(clip) { drawRect(soft) } // one light that fades out to both sides
        else clipPath(clip) {
            drawPath(streak, sheen)
            drawPath(thin, sheen)
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), f, f + h * 0.05f), size = Size(w, h * 0.07f))
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Counter, meters and display
// ---------------------------------------------------------------------------------------------------------------------

/** A window let into the body: dark lip above, light lip below. */
internal fun DrawScope.inset(fill: Brush, corner: Float, light: Float = 0.5f) {
    val t = size.width.coerceAtMost(size.height * 3) * 0.008f
    val r = CornerRadius(corner)
    drawRoundRect(Color.Black.copy(alpha = 0.40f), Offset(0f, -t), size, r)
    drawRoundRect(Color.White.copy(alpha = light), Offset(0f, t), size, r)
    drawRoundRect(fill, cornerRadius = r)
}

internal fun DrawScope.innerShade(corner: Float, strength: Float = 0.45f) {
    val clip = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }
    clipPath(clip) { drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = strength), Color.Transparent), 0f, size.height * 0.22f), size = Size(size.width, size.height * 0.22f)) }
}

/** Three number wheels. The last one creeps round with the tape and carries the others over. */
@Composable
internal fun TapeCounter(design: CassetteDesign, value: () -> Float, modifier: Modifier, accent: Color = design.accent) {
    val measurer = rememberTextMeasurer()
    val now = value()
    val shown by animateFloatAsState(now, tween(130, easing = androidx.compose.animation.core.LinearEasing), label = "counter")
    Box(modifier.semantics { contentDescription = "Tape counter ${now.toInt()}" }.drawWithCache {
        val h = size.height
        // White wheels with dark numbers on the white player, dark wheels everywhere else
        val pale = design == CassetteDesign.WHITE
        val wheel = if (pale) Color(0xFFF7F5EF) else Color(0xFF17191C)
        val style = TextStyle(color = if (pale) Color(0xFF26272A) else Color(0xFFF6F3EA), fontSize = (h * 0.44f).toSp(), fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
        val last = style.copy(color = Color(0xFFFFFFFF))
        val digits = List(10) { measurer.measure("$it", style) }
        val lastDigits = List(10) { measurer.measure("$it", last) }
        onDrawBehind {
            inset(Brush.verticalGradient(if (pale) listOf(Color(0xFF8E8C86), Color(0xFFBDBBB4)) else listOf(Color(0xFF0B0C0E), Color(0xFF24272B))), h * 0.14f)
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
                val base = if (place == 2) accent.darker(0.10f) else wheel
                val far = base.darker(if (pale) 0.35f else 0.65f)
                drawRect(Brush.verticalGradient(listOf(far, base.lighter(0.16f), base.lighter(0.16f), far), pad, pad + cell.height), Offset(x, pad), cell)
                clipRect(x, pad, x + cell.width, pad + cell.height) {
                    for (k in 0..1) {
                        val n = ((whole.toInt() + k) % 10)
                        val t = (if (place == 2) lastDigits else digits)[n]
                        drawText(t, topLeft = Offset(x + (cell.width - t.size.width) / 2, pad + (cell.height - t.size.height) / 2 + (k - roll) * cell.height * 0.86f))
                    }
                }
                val dim = Color.Black.copy(alpha = if (pale) 0.28f else 0.60f)
                drawRect(Brush.verticalGradient(0f to dim, 0.25f to Color.Transparent, 0.75f to Color.Transparent, 1f to dim, startY = pad, endY = pad + cell.height), Offset(x, pad), cell)
            }
        }
    })
}

@Composable
internal fun NeedleMeter(name: String, level: () -> Float, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val corner = h * 0.14f
        val face = listOf(Color(0xFFFFFBEF), Color(0xFFEFE6CF))
        val ink = Color(0xFF2A2521)
        val pivot = Offset(w / 2, h * 1.35f)
        val reach = h * 1.02f
        val sweep = 36f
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
                drawCircle(Color(0xFF2B2622), h * 0.44f, Offset(w / 2, h * 1.32f))
            }
            innerShade(corner, 0.30f)
            drawPath(glint, Color.White.copy(alpha = 0.16f))
        }
    })
}

@Composable
private fun LightMeter(motion: TapeMotion, modifier: Modifier) {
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
        val colors = List(count) { i -> if (i >= 12) Color(0xFFF0472F) else if (i >= 9) Color(0xFFF6B838) else Color(0xFF7CC653) }
        val lamps = top.map { y -> colors.map { c -> Brush.verticalGradient(listOf(c.lighter(0.35f), c), y, y + tall) } }
        onDrawBehind {
            inset(back, corner)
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

/** Two bars of light behind frosted plastic. They have no hard end, the light just fades out. */
@Composable
private fun FrostMeter(colors: List<Color>, motion: TapeMotion, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val corner = h * 0.20f
        val ink = Color(0xFF24292F)
        val names = listOf("L", "R").map { measurer.measure(it, TextStyle(color = ink, fontSize = (h * 0.17f).toSp(), fontWeight = FontWeight.Bold)) }
        val from = h * 0.46f
        val wide = w - from - h * 0.24f
        val tall = h * 0.17f
        val round = CornerRadius(tall / 2)
        val shape = plate(size, corner)
        val light = Brush.horizontalGradient(listOf(colors[0].lighter(0.12f), colors[1].lighter(0.12f), colors[2].lighter(0.25f)), from, from + wide)
        val paths = listOf(h * 0.225f, h * 0.605f).map { y -> Path().apply { addRoundRect(RoundRect(Rect(Offset(from, y), Size(wide, tall)), round)) } }
        onDrawBehind {
            glass(shape, size, corner)
            for (row in 0..1) {
                val y = if (row == 0) h * 0.225f else h * 0.605f
                drawText(names[row], topLeft = Offset(h * 0.20f, y + tall / 2 - names[row].size.height / 2))
                drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(from, y), Size(wide, tall), round)
                drawRoundRect(Color.White.copy(alpha = 0.75f), Offset(from, y + h * 0.012f), Size(wide, tall), round, Stroke(h * 0.010f))
                val end = wide * (if (row == 0) motion.levelLeft else motion.levelRight).floatValue.coerceIn(0f, 1f)
                if (end > 1f) clipPath(paths[row]) {
                    drawRect(light, Offset(from, y), Size(end, tall))
                    // The bright top of the light and its soft end
                    drawRect(Color.White.copy(alpha = 0.30f), Offset(from, y), Size(end, tall * 0.42f))
                    val soft = h * 0.40f
                    translate(Offset(from + end - soft / 2, 0f)) { drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0f)), 0f, soft), Offset(0f, y), Size(soft, tall)) }
                }
            }
        }
    })
}

private fun plate(size: Size, corner: Float) = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(corner))) }

/** A plate of frosted plastic with a rounded edge: a soft shadow around it, light along the top and through the foot. */
private fun DrawScope.glass(shape: Path, plate: Size, corner: Float, tint: Color = Color.White, fill: Float = 0.62f, pressed: Float = 0f) {
    val h = plate.height
    val r = CornerRadius(corner)
    // Only around it: it would show through
    clipPath(shape, ClipOp.Difference) { softShadow(Offset.Zero, plate, corner, h * 0.10f * (1f - pressed * 0.7f), 0.34f) }
    drawRoundRect(Brush.verticalGradient(listOf(tint.copy(alpha = fill + 0.16f), tint.copy(alpha = fill - 0.10f), tint.copy(alpha = fill + 0.06f)), 0f, h), size = plate, cornerRadius = r)
    drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.55f * (1f - pressed)), 0.45f to Color.Transparent, startY = 0f, endY = h), size = plate, cornerRadius = r)
    drawRoundRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.26f * pressed), 0.40f to Color.Transparent, startY = 0f, endY = h), size = plate, cornerRadius = r)
    val line = h * 0.012f
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.75f)), 0f, h), Offset(line / 2, line / 2), Size(plate.width - line, h - line), r, style = Stroke(line))
}

/** Two pointers that slide along one printed scale: left above it, right below. */
@Composable
private fun PointerMeter(motion: TapeMotion, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    Box(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val corner = h * 0.14f
        val from = h * 0.42f
        val wide = w - from - h * 0.26f
        val red = Color(0xFFD9301F)
        val dark = Color(0xFF2A2622)
        val face = Brush.verticalGradient(listOf(Color(0xFFFFF6E0), Color(0xFFF3E2BE)))
        // Lit from behind by a small bulb at each end
        val bulbs = Brush.horizontalGradient(listOf(Color(0xFFFFC46B).copy(alpha = 0.55f), Color.Transparent, Color.Transparent, Color(0xFFFFC46B).copy(alpha = 0.55f)))
        fun words(t: String, c: Color, size: Float) = measurer.measure(t, TextStyle(color = c, fontSize = (h * size).toSp(), fontWeight = FontWeight.Bold))
        val names = listOf("L", "R").map { words(it, dark, 0.17f) }
        val marks = listOf("-20", "-10", "-5", "0", "+3", "+6").mapIndexed { i, t -> words(t, if (i > 2) red else dark, 0.15f) }
        val ys = floatArrayOf(h * 0.24f, h * 0.76f)
        onDrawBehind {
            inset(face, corner)
            drawRoundRect(bulbs, cornerRadius = CornerRadius(corner))
            for (row in 0..1) {
                val y = ys[row]
                drawText(names[row], topLeft = Offset(h * 0.17f, y - names[row].size.height / 2))
                drawLine(dark, Offset(from, y), Offset(from + wide * 0.60f, y), h * 0.014f)
                drawLine(red, Offset(from + wide * 0.60f, y), Offset(from + wide, y), h * 0.045f)
                val into = if (row == 0) 1f else -1f
                for (i in 0..20) {
                    val x = from + wide * i / 20f
                    drawLine(if (i >= 12) red else dark, Offset(x, y), Offset(x, y + into * h * if (i % 4 == 0) 0.095f else 0.055f), h * 0.014f)
                }
            }
            marks.forEachIndexed { i, t -> drawText(t, topLeft = Offset(from + wide * i / 5f - t.size.width / 2, h * 0.5f - t.size.height / 2)) }
            for (row in 0..1) {
                val x = from + wide * (if (row == 0) motion.levelLeft else motion.levelRight).floatValue.coerceIn(0f, 1f)
                val y = ys[row]
                drawRoundRect(Color.Black.copy(alpha = 0.22f), Offset(x - h * 0.030f, y - h * 0.125f), Size(h * 0.085f, h * 0.27f), CornerRadius(h * 0.03f))
                drawRoundRect(Color(0xFF17181A), Offset(x - h * 0.0425f, y - h * 0.14f), Size(h * 0.085f, h * 0.27f), CornerRadius(h * 0.03f))
                drawRect(Color(0xFFFF5A3C), Offset(x - h * 0.012f, y - h * 0.14f), Size(h * 0.024f, h * 0.27f))
            }
            innerShade(corner)
        }
    })
}

/** The holes of the white player glow from behind as loud as the music is: left from above, right from below. */
@Composable
private fun HoleMeter(design: CassetteDesign, motion: TapeMotion, modifier: Modifier) {
    Box(modifier.drawWithCache {
        val step = size.height / 5f
        val across = (size.width / step).toInt()
        val from = size.width - (across - 0.5f) * step
        val r = step * 0.30f
        val warm = Brush.radialGradient(listOf(design.accent.lighter(0.55f), design.accent), Offset(r, r), r * 1.2f)
        onDrawBehind {
            for (row in 0..4) {
                val level = (when { row < 2 -> motion.levelLeft.floatValue; row > 2 -> motion.levelRight.floatValue; else -> (motion.levelLeft.floatValue + motion.levelRight.floatValue) / 2 }) * across
                for (i in 0 until across) {
                    val c = Offset(from + i * step, (row + 0.5f) * step)
                    drawCircle(Color.White.copy(alpha = 0.8f), r, c + Offset(0f, r * 0.22f))
                    drawCircle(Color(0xFF86847D), r, c)
                    val on = (level - i).coerceIn(0f, 1f)
                    if (on > 0.02f) translate(Offset(c.x - r, c.y - r)) { drawCircle(warm, r, Offset(r, r), alpha = on) }
                }
            }
        }
    })
}

/** The black player shows everything on one glowing display: the counter, both levels, the words and the time. */
@Composable
internal fun GlowPanel(design: CassetteDesign, state: AuraUiState, notice: String?, sideB: Boolean, motion: TapeMotion, counter: () -> Float, modifier: Modifier, onConnect: () -> Unit) {
    val glow = design.glassInk
    BoxWithConstraints(modifier.semantics { contentDescription = "Tape counter ${counter().toInt()}" }.drawBehind {
        val corner = size.height * 0.055f
        inset(Brush.verticalGradient(listOf(design.glass, design.glass.lighter(0.05f))), corner, design.edge)
        // The glass itself glows a little where something is lit
        drawRoundRect(Brush.radialGradient(listOf(glow.copy(alpha = 0.10f), Color.Transparent), Offset(size.width * 0.5f, size.height * 0.62f), size.width * 0.6f), cornerRadius = CornerRadius(corner))
        innerShade(corner, 0.7f)
    }) {
        val density = LocalDensity.current
        val h = maxHeight
        fun at(f: Float) = with(density) { (h * f).toSp() }
        val halo = Shadow(glow.copy(alpha = 0.55f), blurRadius = with(density) { (h * 0.05f).toPx() })
        val small = TextStyle(color = glow.copy(alpha = 0.72f), fontSize = at(0.068f), lineHeight = at(0.082f), fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum", shadow = halo)
        Column(Modifier.fillMaxSize().padding(horizontal = h * 0.085f, vertical = h * 0.075f)) {
            Row(Modifier.fillMaxWidth().height(h * 0.27f), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(h * 0.42f)) {
                    Text("COUNTER", style = small.copy(fontSize = at(0.048f), lineHeight = at(0.058f), letterSpacing = 1.sp))
                    Digits(counter, TextStyle(color = glow, fontFamily = FontFamily.Monospace, fontSize = at(0.17f), lineHeight = at(0.19f), fontWeight = FontWeight.Bold, shadow = halo))
                }
                Bars(design, motion, Modifier.weight(1f).fillMaxHeight())
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (state.hasActiveTrack) Words(state, notice, TextStyle(color = glow, fontSize = at(0.115f), lineHeight = at(0.142f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, shadow = halo), 0.34f)
                else NoMusic(state, notice, glow, h * 0.52f, onConnect)
            }
            if (state.hasActiveTrack) Times(state, sideB, small)
        }
    }
}

/** Two rows of lit bars with the scale of a tape deck between them; the last ones are red. */
@Composable
private fun Bars(design: CassetteDesign, motion: TapeMotion, modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    Box(modifier.drawWithCache {
        val h = size.height
        val count = 26
        val glow = design.glassInk
        val red = Color(0xFFFF4A2E)
        val small = TextStyle(color = glow.copy(alpha = 0.66f), fontSize = (h * 0.20f).toSp(), fontWeight = FontWeight.SemiBold)
        val names = listOf("L", "R").map { measurer.measure(it, small.copy(color = glow)) }
        val marks = listOf("-20" to 0.04f, "-10" to 0.27f, "-5" to 0.47f, "0" to 0.69f, "+3" to 0.84f, "+8" to 0.97f).map { (t, x) -> measurer.measure(t, small) to x }
        val start = h * 0.30f
        val gap = size.width * 0.0065f
        val each = (size.width - start - gap * (count - 1)) / count
        val tall = h * 0.27f
        onDrawBehind {
            for (row in 0..1) {
                val y = if (row == 0) h * 0.04f else h * 0.69f
                drawText(names[row], topLeft = Offset(0f, y + tall / 2 - names[row].size.height / 2))
                val lit = (if (row == 0) motion.levelLeft else motion.levelRight).floatValue * count
                for (i in 0 until count) {
                    val c = if (i >= 18) red else glow
                    val on = (lit - i).coerceIn(0f, 1f)
                    val at = Offset(start + i * (each + gap), y)
                    if (on > 0.02f) drawRect(c.copy(alpha = 0.20f * on), at - Offset(gap, gap * 2), Size(each + gap * 2, tall + gap * 4))
                    drawRect(c.copy(alpha = 0.13f + 0.87f * on), at, Size(each, tall))
                }
            }
            for ((t, x) in marks) drawText(t, topLeft = Offset(start + (size.width - start) * x - t.size.width / 2, h * 0.50f - t.size.height / 2))
        }
    })
}

@Composable
internal fun TapeDisplay(design: CassetteDesign, state: AuraUiState, notice: String?, sideB: Boolean, modifier: Modifier, onConnect: () -> Unit) {
    val lcd = design == CassetteDesign.SPORT || design == CassetteDesign.WHITE
    val ink = design.glassInk
    val glass = design.glass
    BoxWithConstraints(modifier.drawBehind {
        val corner = size.height * 0.11f
        inset(Brush.verticalGradient(if (lcd) listOf(glass.darker(0.08f), glass.lighter(0.10f)) else listOf(glass, glass.lighter(0.07f))), corner)
        innerShade(corner, if (design == CassetteDesign.WHITE) 0.12f else if (lcd) 0.22f else 0.6f)
    }, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val h = maxHeight
        fun at(f: Float) = with(density) { (h * f).toSp() }
        // Letters that light up by themselves have a little glow around them
        val halo = if (design == CassetteDesign.RED) Shadow(ink.copy(alpha = 0.55f), blurRadius = with(density) { (h * 0.09f).toPx() }) else null
        if (!state.hasActiveTrack) { Box(Modifier.padding(horizontal = h * 0.20f)) { NoMusic(state, notice, ink, h, onConnect) }; return@BoxWithConstraints }
        Column(Modifier.fillMaxSize().padding(horizontal = h * 0.17f, vertical = h * 0.10f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Words(state, notice, TextStyle(color = ink, fontSize = at(0.225f), lineHeight = at(0.275f), fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, shadow = halo), if (lcd) 0.50f else 0.46f)
            }
            Times(state, sideB, TextStyle(color = ink.copy(alpha = if (lcd) 0.72f else 0.66f), fontSize = at(0.145f), lineHeight = at(0.17f), fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
        }
    }
}

/** By itself, so that nothing around it is put together again as it counts. */
@Composable
private fun Digits(counter: () -> Float, style: TextStyle) = Text("%03d".format(Locale.US, counter().toInt()), style = style)

/** The line that is sung, word by word, or the title. */
@Composable
private fun Words(state: AuraUiState, notice: String?, style: TextStyle, unsung: Float) {
    val line = state.activeLyricIndex?.let { state.currentLyrics.getOrNull(it) }?.takeIf { it.text.isNotBlank() }
    if (notice != null) Text(notice, style = style, maxLines = 1)
    else if (line != null) {
        val sung = line.words.count { state.effectiveLyricTime >= it.startTime - 0.05 }
        val text = remember(line, sung, style.color) {
            buildAnnotatedString {
                line.words.forEachIndexed { i, w ->
                    withStyle(SpanStyle(color = if (i < sung) style.color else style.color.copy(alpha = unsung))) { append(w.text) }
                    if (i < line.words.lastIndex) append(" ")
                }
            }
        }
        Text(text, style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
    } else Text(if (state.isFetchingLyrics) "Finding lyrics\u2026" else state.currentTrack?.title.orEmpty(), style = style, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun Times(state: AuraUiState, sideB: Boolean, style: TextStyle) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(formatPlaybackTime(state.currentTime), style = style)
    Text(if (sideB) "Side B" else "Side A", style = style)
    Text("-" + formatPlaybackTime(max(0.0, state.duration - state.currentTime)), style = style)
}

/** What the display says before anything plays. [h] is how tall it is. */
@Composable
internal fun NoMusic(state: AuraUiState, notice: String?, ink: Color, h: Dp, onConnect: () -> Unit) {
    val density = LocalDensity.current
    fun at(f: Float) = with(density) { (h * f).toSp() }
    val ready = state.isNotificationAccessEnabled
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(notice ?: if (ready) "Ready to play" else "No music yet", color = ink, fontSize = at(0.23f), lineHeight = at(0.28f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (ready) "Or play a song in any app" else "Connect once, no login needed", color = ink.copy(alpha = 0.70f), fontSize = at(0.145f), lineHeight = at(0.17f), fontWeight = FontWeight.SemiBold, maxLines = 2)
        }
        Text(
            if (ready) "Play Spotify" else "Connect Spotify", color = Color.Black, fontSize = at(0.17f), lineHeight = at(0.20f), fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier.padding(start = 10.dp).clip(RoundedCornerShape(50)).background(Color(0xFF1ED760)).clickable(onClick = onConnect).padding(horizontal = h * 0.19f, vertical = h * 0.13f)
        )
    }
}

/** The counter, and beside it the meters that belong to this player. */
@Composable
internal fun TapeLevels(design: CassetteDesign, motion: TapeMotion, colors: List<Color>, counter: () -> Float, gap: Dp, modifier: Modifier) = Row(modifier, Arrangement.spacedBy(gap)) {
    TapeCounter(design, counter, Modifier.fillMaxHeight().aspectRatio(1.567f), design.light(colors))
    TapeMeters(design, motion, colors, gap, Modifier.weight(1f).fillMaxHeight())
}

@Composable
internal fun TapeMeters(design: CassetteDesign, motion: TapeMotion, colors: List<Color>, gap: Dp, wide: Modifier) {
    when (design.front) {
        TapeFront.NEEDLES -> Row(wide, Arrangement.spacedBy(gap)) {
            NeedleMeter("L", motion.levelLeft::floatValue, Modifier.weight(1f).fillMaxHeight())
            NeedleMeter("R", motion.levelRight::floatValue, Modifier.weight(1f).fillMaxHeight())
        }
        TapeFront.LAMPS -> LightMeter(motion, wide)
        TapeFront.POINTERS -> PointerMeter(motion, wide)
        TapeFront.GLASS -> FrostMeter(colors, motion, wide)
        TapeFront.HOLES -> HoleMeter(design, motion, wide)
        TapeFront.GLOW -> BoxWithConstraints(wide.drawBehind { inset(SolidColor(design.glass), size.height * 0.14f, design.edge) }) {
            Bars(design, motion, Modifier.fillMaxSize().padding(horizontal = maxHeight * 0.17f, vertical = maxHeight * 0.16f))
        }
    }
}

/** What lights up on this player: on the clear one it is the color of the song. */
internal fun CassetteDesign.light(colors: List<Color>) = if (front == TapeFront.GLASS) colors[0] else accent

/** The door with the cassette in it. */
@Composable
internal fun TapeDoor(design: CassetteDesign, state: AuraUiState, tape: TapeTransport, mixtape: Mixtape?, width: Dp, spot: String) {
    val pad = width * 0.040f
    val cassette = width - pad * 2
    Box(Modifier.size(width, cassette * TapeGeometry.HEIGHT + pad * 2).door(design), contentAlignment = Alignment.Center) {
        val glass = remember(design) { Modifier.doorGlass(design) }
        CassetteInDoor(design, state, tape, mixtape, cassette, spot)
        Box(Modifier.fillMaxSize().then(glass))
    }
}

/** The name of the player just after it was changed, and what changes it to the next one. */
@Composable
internal fun rememberTapeLook(design: CassetteDesign, controller: AuraController): Pair<String?, () -> Unit> {
    var notice by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick) { if (tick > 0) { delay(1600); notice = null } }
    return notice to {
        val next = CassetteDesign.entries[(design.ordinal + 1) % CassetteDesign.entries.size]
        controller.updateGlowSettings { it.copy(cassetteDesignId = next.id) }
        notice = next.title
        tick++
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Keys
// ---------------------------------------------------------------------------------------------------------------------

internal enum class KeyGlyph { REWIND, PLAY, FORWARD, STOP, STYLE }

/** The keys of a tape machine. Without [onStyle] the last one is left out; [onEject] is what Stop does once the tape stands still. */
@Composable
internal fun TapeKeys(design: CassetteDesign, state: AuraUiState, controller: AuraController, tape: TapeTransport, colors: List<Color>, modifier: Modifier, onStyle: (() -> Unit)?, onEject: (() -> Unit)? = null) {
    val on = state.glowSettings.hapticControls
    val playing = state.isPlaying && state.hasActiveTrack
    val accent = design.light(colors)
    KeyBed(design, modifier) { slot ->
        val press = { tape.haptics.heavyDeckKey(on) }
        val release = { tape.haptics.buttonReleaseTick(on) }
        TapeKey(design, slot, "Rewind. Tap for previous song, hold to wind back", "REW", KeyGlyph.REWIND, press, release,
            onTap = { controller.previousTrack() }, onHold = { tape.startWind(-1) }, onHoldEnd = tape::endWind)
        TapeKey(design, slot, if (playing) "Pause" else "Play", "PLAY", KeyGlyph.PLAY, press, release, latched = playing, accent = accent, onTap = tape::playOrPause)
        TapeKey(design, slot, "Fast forward. Tap for next song, hold to wind ahead", "FF", KeyGlyph.FORWARD, press, release,
            onTap = { controller.nextTrack() }, onHold = { tape.startWind(1) }, onHoldEnd = tape::endWind)
        TapeKey(design, slot, if (playing) "Stop" else if (onEject != null) "Eject" else "Turn the tape over", "STOP/EJECT", KeyGlyph.STOP, press, release, onTap = { tape.stopOr(onEject ?: tape::turnOver) })
        if (onStyle != null) TapeKey(design, slot, "Change player", "STYLE", KeyGlyph.STYLE, press, release, special = true, accent = accent, onTap = onStyle)
    }
}

@Composable
private fun KeyBed(design: CassetteDesign, modifier: Modifier, keys: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(modifier.drawBehind {
        val corner = size.height * 0.08f
        when (design.front) {
            TapeFront.HOLES, TapeFront.POINTERS, TapeFront.GLASS -> Unit // each key has a hollow of its own
            else -> inset(Brush.verticalGradient(listOf(Color(0xFF050506), Color(0xFF16181B))), corner, design.edge)
        }
    }) {
        val gap = maxWidth * 0.010f
        Row(Modifier.fillMaxSize().padding(gap), Arrangement.spacedBy(gap)) { keys(Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun TapeKey(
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
    special: Boolean = false,
    accent: Color = design.accent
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
                val look = KeyLook(design, accent, legend, glyph, special)
                when (design.front) {
                    TapeFront.HOLES -> roundKey(look, measurer, latched) { travel.coerceIn(0f, 1.1f) }
                    TapeFront.POINTERS -> metalKey(look, measurer, latched) { travel.coerceIn(0f, 1.1f) }
                    TapeFront.GLASS -> glassKey(look, measurer, latched) { travel.coerceIn(0f, 1.1f) }
                    TapeFront.GLOW -> flatKey(look, measurer, latched) { travel.coerceIn(0f, 1.1f) }
                    else -> pianoKey(look, measurer, latched) { travel.coerceIn(0f, 1.1f) }
                }
            }
    )
}

/** How a key looks. What is printed on it goes by its height too, so it doesn't outgrow a wide one. */
private class KeyLook(val design: CassetteDesign, val accent: Color, val legend: String, val glyph: KeyGlyph, val special: Boolean)

/** A big piano key, hinged at the back. */
private fun CacheDrawScope.pianoKey(key: KeyLook, measurer: TextMeasurer, latched: Boolean, travel: () -> Float): DrawResult {
    val design = key.design
    val face = if (key.special) key.accent else design.key
    val ink = if (key.special) Color.White else design.keyInk
    val w = size.width
    val h = size.height
    val unit = min(w, h * 0.82f)
    val text = measurer.measure(key.legend, TextStyle(color = ink.copy(alpha = 0.85f), fontSize = (unit * if (key.legend.length > 6) 0.118f else 0.145f).toSp(), fontWeight = FontWeight.Bold))
    return onDrawBehind {
        val t = travel()
        // As it goes down the front lip disappears and the top falls into shade
        val lip = h * 0.155f * (1f - t * 0.80f)
        val top = h * 0.050f * t
        val body = Size(w, h - top - lip)
        val r = CornerRadius(w * 0.085f)
        val c = face.darker(0.10f * t)
        drawRoundRect(Brush.verticalGradient(listOf(c.darker(0.32f), c.darker(0.55f)), h - lip * 1.6f, h), Offset(0f, h * 0.4f), Size(w, h * 0.6f), r)
        drawRoundRect(Brush.verticalGradient(listOf(c.darker(0.10f), c, c.lighter(0.18f)), top, top + body.height), Offset(0f, top), body, r)
        if (design == CassetteDesign.CHROME) drawRoundRect(DeckTexture.brushed, Offset(0f, top), body, r, alpha = 0.55f)
        // Finger hollow
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.12f), Color.White.copy(alpha = 0.14f)), top + body.height * 0.52f, top + body.height * 0.95f),
            Offset(w * 0.10f, top + body.height * 0.52f), Size(w * 0.80f, body.height * 0.41f), CornerRadius(w * 0.10f)
        )
        drawRoundRect(Color.White.copy(alpha = 0.42f * (1f - t * 0.6f)), Offset(w * 0.008f, top + w * 0.008f), Size(w * 0.984f, body.height - w * 0.016f), r, Stroke(w * 0.014f))
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.42f * t), Color.Transparent), top, top + body.height * 0.35f), Offset(0f, top), Size(w, body.height * 0.35f), r)
        drawText(text, topLeft = Offset((w - text.size.width) / 2, top + body.height * 0.115f))
        drawKeyGlyph(key.glyph, Offset(w / 2, top + body.height * 0.44f), unit * 0.15f, ink)
        if (key.glyph == KeyGlyph.PLAY) lamp(Offset(w / 2, top + body.height * 0.78f), unit * 0.044f, design.accent, latched)
    }
}

/** A flat black key with a slit of light in it. */
private fun CacheDrawScope.flatKey(key: KeyLook, measurer: TextMeasurer, latched: Boolean, travel: () -> Float): DrawResult {
    val design = key.design
    val w = size.width
    val h = size.height
    val unit = min(w, h)
    val ink = if (key.special) design.accent else design.keyInk
    val text = measurer.measure(key.legend, TextStyle(color = design.keyInk.copy(alpha = 0.62f), fontSize = (unit * if (key.legend.length > 6) 0.108f else 0.128f).toSp(), fontWeight = FontWeight.SemiBold, letterSpacing = 0.5.sp))
    val r = CornerRadius(w * 0.045f)
    val slit = Size(w * 0.34f, h * 0.032f)
    return onDrawBehind {
        val t = travel()
        val top = h * 0.045f * t
        val body = Size(w, h * 0.955f)
        drawRoundRect(Color(0xFF070708), Offset(0f, h * 0.10f), Size(w, h * 0.90f), r)
        drawRoundRect(Brush.verticalGradient(listOf(design.key.lighter(0.12f * (1f - t)), design.key.darker(0.16f * t), design.key.darker(0.36f + 0.10f * t)), top, top + body.height), Offset(0f, top), body, r)
        drawRoundRect(DeckTexture.brushed, Offset(0f, top), body, r, alpha = 0.35f)
        drawRoundRect(Color.White.copy(alpha = 0.20f * (1f - t * 0.6f)), Offset(w * 0.006f, top + w * 0.006f), Size(w * 0.988f, body.height - w * 0.012f), r, Stroke(w * 0.010f))
        val at = Offset((w - slit.width) / 2, top + h * 0.13f)
        val lit = if (latched) 1f else if (key.special) 0.55f else 0.16f
        if (latched) drawRoundRect(design.glassInk.copy(alpha = 0.22f), at - Offset(w * 0.035f, h * 0.028f), Size(slit.width + w * 0.07f, slit.height + h * 0.056f), CornerRadius(h * 0.04f))
        drawRoundRect(design.glassInk.copy(alpha = lit), at, slit, CornerRadius(slit.height))
        drawKeyGlyph(key.glyph, Offset(w / 2, top + h * 0.48f), unit * 0.155f, ink)
        drawText(text, topLeft = Offset((w - text.size.width) / 2, top + h * 0.76f))
    }
}

/** A thick key of clear plastic. While the tape runs, a light in the song's color shines through Play. */
private fun CacheDrawScope.glassKey(key: KeyLook, measurer: TextMeasurer, latched: Boolean, travel: () -> Float): DrawResult {
    val w = size.width
    val h = size.height
    val unit = min(w, h)
    val ink = if (key.special) Color.White else key.design.keyInk
    val text = measurer.measure(key.legend, TextStyle(color = ink.copy(alpha = 0.85f), fontSize = (unit * if (key.legend.length > 6) 0.112f else 0.135f).toSp(), fontWeight = FontWeight.Bold))
    val corner = w * 0.20f
    val plate = Size(w * 0.94f, h * 0.90f)
    val glow = Brush.radialGradient(0f to key.accent.lighter(0.30f), 0.55f to key.accent.copy(alpha = 0.55f), 1f to Color.Transparent, center = Offset(w / 2, h * 0.84f), radius = w * 0.62f)
    val shape = plate(plate, corner)
    return onDrawBehind {
        val t = travel()
        val at = Offset((w - plate.width) / 2, h * 0.015f + h * 0.035f * t)
        translate(at) {
            glass(shape, plate, corner, if (key.special) key.accent.darker(0.16f) else Color.White, if (key.special) 0.80f else 0.60f, t.coerceIn(0f, 1f))
            if (key.glyph == KeyGlyph.PLAY && latched) clipPath(shape) { drawRect(glow, size = plate) }
        }
        drawText(text, topLeft = Offset((w - text.size.width) / 2, at.y + plate.height * 0.13f))
        drawKeyGlyph(key.glyph, Offset(w / 2, at.y + plate.height * 0.52f), unit * 0.155f, ink)
    }
}

/** A capsule of turned metal, standing in a dark slot; a small lamp at its foot shows that it is in. */
private fun CacheDrawScope.metalKey(key: KeyLook, measurer: TextMeasurer, latched: Boolean, travel: () -> Float): DrawResult {
    val design = key.design
    val w = size.width
    val h = size.height
    val unit = min(w, h)
    val face = if (key.special) Color(0xFF2B2D31) else design.key
    val ink = if (key.special) Color.White else design.keyInk
    val text = measurer.measure(key.legend, TextStyle(color = ink.copy(alpha = 0.80f), fontSize = (unit * if (key.legend.length > 6) 0.112f else 0.135f).toSp(), fontWeight = FontWeight.Bold))
    val rim = w * 0.050f
    val round = min(w, h) * 0.42f
    return onDrawBehind {
        val t = travel()
        drawRoundRect(Color.White.copy(alpha = 0.38f), Offset(w * 0.010f, h * 0.012f), Size(w * 0.98f, h * 0.988f), CornerRadius(round))
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF0A0506), Color(0xFF2A0B0E))), Offset(w * 0.010f, 0f), Size(w * 0.98f, h * 0.988f), CornerRadius(round))
        val sunk = h * 0.022f * t
        val at = Offset(w * 0.010f + rim, rim * 0.8f + sunk)
        val body = Size(w * 0.98f - rim * 2, h * 0.988f - rim * 2.1f - sunk)
        val r = CornerRadius(round - rim)
        val c = face.darker(0.12f * t)
        drawRoundRect(c.darker(0.55f), at + Offset(0f, rim * 0.55f * (1f - t)), body, r)
        drawRoundRect(Brush.horizontalGradient(listOf(c.darker(0.22f), c.lighter(0.55f), c, c.darker(0.06f), c.lighter(0.35f), c.darker(0.26f)), at.x, at.x + body.width), at, body, r)
        drawRoundRect(DeckTexture.brushed, at, body, r, alpha = 0.70f)
        drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f * (1f - t)), Color.Transparent, Color.Black.copy(alpha = 0.20f)), at.y, at.y + body.height), at, body, r)
        drawRoundRect(Color.White.copy(alpha = 0.50f), at + Offset(w * 0.006f, w * 0.006f), Size(body.width - w * 0.012f, body.height - w * 0.012f), r, Stroke(w * 0.010f))
        drawText(text, topLeft = Offset((w - text.size.width) / 2, at.y + body.height * 0.17f))
        drawKeyGlyph(key.glyph, Offset(w / 2, at.y + body.height * 0.52f), unit * 0.155f, ink)
        if (key.glyph == KeyGlyph.PLAY) lamp(Offset(w / 2, at.y + body.height * 0.82f), unit * 0.044f, design.accent, latched)
    }
}

/** A round key that sinks into the white front, hollow for the fingertip. Play is the one in color. */
private fun CacheDrawScope.roundKey(key: KeyLook, measurer: TextMeasurer, latched: Boolean, travel: () -> Float): DrawResult {
    val design = key.design
    val w = size.width
    val h = size.height
    val unit = min(w, h)
    val play = key.glyph == KeyGlyph.PLAY
    val face = if (play) design.accent else design.key
    val ink = if (play) Color.White else design.keyInk
    val text = measurer.measure(key.legend.lowercase(), TextStyle(color = design.ink, fontSize = (unit * 0.135f).toSp(), fontWeight = FontWeight.Medium))
    val r = min(w * 0.455f, h * 0.385f)
    val c = Offset(w / 2, r + h * 0.03f)
    return onDrawBehind {
        val t = travel()
        val k = r * (1f - 0.035f * t)
        // The hollow it stands in, its shadow, and the key
        drawCircle(Color.White, r * 1.05f, c + Offset(0f, r * 0.055f))
        drawCircle(Color(0xFFB9B7AF), r * 1.05f, c)
        drawCircle(Color.Black.copy(alpha = 0.26f * (1f - t)), k, c + Offset(0f, r * 0.07f))
        val tone = face.darker(0.07f * t)
        drawCircle(Brush.verticalGradient(listOf(tone.lighter(0.22f), tone.darker(0.06f)), c.y - k, c.y + k), k, c)
        drawCircle(Brush.verticalGradient(listOf(tone.darker(0.13f), tone.lighter(0.28f)), c.y - k * 0.8f, c.y + k * 0.8f), k * 0.80f, c)
        drawKeyGlyph(key.glyph, c, r * 0.29f, ink)
        if (play && latched) drawCircle(Color.White.copy(alpha = 0.85f), r * 0.90f, c, style = Stroke(r * 0.035f))
        drawText(text, topLeft = Offset((w - text.size.width) / 2, h * 0.985f - text.size.height))
    }
}

private fun DrawScope.lamp(c: Offset, r: Float, color: Color, on: Boolean) {
    drawCircle(Color.Black.copy(alpha = 0.40f), r * 1.32f, c)
    drawCircle(if (on) color else color.darker(0.62f), r, c)
    if (on) drawCircle(Color.White.copy(alpha = 0.75f), r * 0.36f, c - Offset(r * 0.27f, r * 0.32f))
}

internal fun DrawScope.drawKeyGlyph(glyph: KeyGlyph, c: Offset, s: Float, color: Color) {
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
