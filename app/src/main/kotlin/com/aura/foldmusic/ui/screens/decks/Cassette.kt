package com.aura.foldmusic.ui.screens.decks

import android.graphics.Typeface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.HeardMonth
import com.aura.foldmusic.services.InkLine
import com.aura.foldmusic.services.Mixtape
import com.aura.foldmusic.ui.components.artSpot
import kotlin.math.floor

/** Handwriting for the label; falls back to the normal font for scripts it does not cover. */
internal val Pen = FontFamily(Typeface.create("casual", Typeface.BOLD))
/** The cover's colors as printed ink on paper: never paler than the paper, never pure black. */
internal fun printed(palette: List<RGBColor>): List<Color> {
    val p = palette.ifEmpty { RGBColor.defaultPalette }
    return List(3) { i -> ColorLab.toLch(p[i % p.size]).let { ColorLab.fromLch(it.l.coerceIn(0.42, 0.76), it.c, it.h).composeColor } }
}

@Composable
internal fun Cassette(design: CassetteDesign, state: AuraUiState, width: Dp, progress: Float, motion: TapeMotion, sideB: Boolean, tape: Mixtape? = null, spot: String = CoverDeckStyle.CASSETTE.name) {
    val art = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val colors = if (tape != null) design.bands else remember(state.albumPalette) { printed(state.albumPalette) }
    // The clock moves all the time: it is read while drawing, so the pictures of shell, label and window are kept
    val at by rememberUpdatedState(progress)
    // Side B is the same tape seen from behind, so the packs swap places and turn the other way
    val well = remember(design, sideB, motion) {
        Modifier.tapeWell(
            design,
            { if (sideB) TapeGeometry.takeUp(at) else TapeGeometry.supply(at) },
            { if (sideB) TapeGeometry.supply(at) else TapeGeometry.takeUp(at) },
            { if (sideB) motion.right.floatValue else -motion.left.floatValue },
            { if (sideB) motion.left.floatValue else -motion.right.floatValue }
        )
    }
    val shell = remember(design) { Modifier.cassetteShell(design) }
    val label = remember(colors, design) { Modifier.paperLabel(design, colors) }
    val written = remember(tape?.ink) { tape?.ink?.let { Modifier.ink(it) } }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(shell))
        Box(Modifier.fillMaxSize().then(if (design.hasWindow) well else label))
        Box(Modifier.fillMaxSize().then(if (design.hasWindow) label else well))
        if (tape != null && !sideB && tape.ink.isNotEmpty() && written != null) Box(Modifier.fillMaxSize().then(written))
        LabelWriting(state, width, colors, art, sideB, design, tape, spot)
    }
}

/** Where a pen can write on the label, in cassette widths. */
internal val TapePaper = Rect(0.155f, 0.034f, 0.932f, 0.240f)

/** A cassette whose front is one large window, with a short label stuck across the top of it. */
private val CassetteDesign.hasWindow get() = this == CassetteDesign.CLEAR

/** The small print under the window. */
private val CassetteDesign.print get() = if (this == CassetteDesign.HIFI) Color(0xFFD9B46A) else Color(0xFF5B5348)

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
    val colors = design.bands
    val density = LocalDensity.current
    fun at(f: Float) = with(density) { (width * f).toSp() }
    Box(modifier.size(width, width * TapeGeometry.HEIGHT)) {
        Box(Modifier.fillMaxSize().cassetteShell(design))
        val label = Modifier.paperLabel(design, colors)
        val well = Modifier.tapeWell(design, { TapeGeometry.FULL }, { TapeGeometry.EMPTY }, { 12f }, { -20f })
        Box(Modifier.fillMaxSize().then(if (design.hasWindow) well else label))
        Box(Modifier.fillMaxSize().then(if (design.hasWindow) label else well))
        if (tape.ink.isNotEmpty()) Box(Modifier.fillMaxSize().ink(tape.ink))
        if (writing != null) Box(Modifier.fillMaxSize().ink(listOf(writing)))
        SideLetter("A", width, colors[1])
        if (tape.ink.isEmpty() && writing == null) Box(Modifier.offset(width * 0.170f, width * 0.043f).size(width * 0.755f, width * 0.080f), contentAlignment = Alignment.BottomStart) {
            Text(
                if (hint) "Write here with your finger" else tape.name, color = Color(0xFF1F2B4D).copy(alpha = if (hint) 0.45f else 1f), fontFamily = Pen, fontWeight = FontWeight.Bold,
                fontSize = at(0.052f), lineHeight = at(0.078f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        if (!design.hasWindow) Row(
            Modifier.offset(width * 0.080f, width * 0.428f).size(width * 0.84f, width * 0.076f), Arrangement.SpaceBetween, Alignment.CenterVertically
        ) {
            val print = TextStyle(color = design.print, fontSize = at(0.031f), lineHeight = at(0.036f), fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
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
    val base = design.shell
    val dark = base.red + base.green + base.blue < 1.2f
    val r = CornerRadius(w * 0.026f)
    val outline = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
    // Thicker part at the bottom where the heads reach the tape
    val foot = Path().apply { moveTo(w * 0.185f, h); lineTo(w * 0.215f, h * 0.832f); lineTo(w * 0.785f, h * 0.832f); lineTo(w * 0.815f, h); close() }
    val fill = Brush.verticalGradient(listOf(base.lighter(if (dark) 0.14f else 0.25f), base, base.darker(0.14f)))
    onDrawBehind {
        // Under clear plastic its own shadow would show, so there it lies only around it
        if (design.hasWindow) clipPath(outline, ClipOp.Difference) { softShadow(Offset.Zero, size, r.x, w * 0.026f, 0.55f) }
        else drawRoundRect(Color.Black.copy(alpha = 0.55f), Offset(0f, w * 0.010f), size, r)
        drawRoundRect(fill, cornerRadius = r, alpha = if (design.hasWindow) 0.56f else 1f)
        if (!design.hasWindow) clipPath(outline) { drawRect(DeckTexture.blasted, alpha = 0.6f) }
        drawPath(foot, Color.White.copy(alpha = if (dark) 0.07f else 0.30f))
        drawPath(foot, Color.Black.copy(alpha = 0.30f), style = Stroke(w * 0.0025f))
        drawLine(Color.White.copy(alpha = if (dark) 0.28f else 0.85f), Offset(w * 0.216f, h * 0.832f + w * 0.0025f), Offset(w * 0.784f, h * 0.832f + w * 0.0025f), w * 0.0025f)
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

internal fun DrawScope.hole(c: Offset, r: Float) {
    drawCircle(Color.White.copy(alpha = 0.30f), r, c + Offset(0f, r * 0.12f))
    drawCircle(Color(0xFF050506), r, c)
}

internal fun DrawScope.screw(c: Offset, r: Float, turn: Float) {
    drawCircle(Color.Black.copy(alpha = 0.45f), r * 1.22f, c)
    drawCircle(Brush.verticalGradient(listOf(Color(0xFFF1F2F4), Color(0xFF7F858D)), c.y - r, c.y + r), r, c)
    rotate(turn, c) {
        drawLine(Color(0xFF33363B), c - Offset(r * 0.62f, 0f), c + Offset(r * 0.62f, 0f), r * 0.26f)
        drawLine(Color(0xFF33363B), c - Offset(0f, r * 0.62f), c + Offset(0f, r * 0.62f), r * 0.26f)
    }
}

/** The label. The upper part is paper to write on for every cassette; below it each has its own print. */
private fun Modifier.paperLabel(design: CassetteDesign, colors: List<Color>): Modifier = drawWithCache {
    val w = size.width
    val left = w * 0.062f
    val top = w * 0.030f
    val bottom = w * if (design.hasWindow) 0.243f else 0.505f
    val r = CornerRadius(w * 0.014f)
    val area = Size(w - left * 2, bottom - top)
    val clip = Path().apply { addRoundRect(RoundRect(Rect(Offset(left, top), area), r)) }
    val paper = Brush.verticalGradient(if (design == CassetteDesign.WHITE) listOf(Color(0xFFFDFCF9), Color(0xFFF6F4EE)) else listOf(Color(0xFFFBF6E9), Color(0xFFF0E8D5)), top, bottom)
    val band = w * 0.052f
    val print = w * 0.252f
    val gold = Color(0xFFD9B46A)
    val black = Brush.verticalGradient(listOf(Color(0xFF17181A), Color(0xFF26272B)), print, bottom)
    // Stripes that lean, as on a track suit
    val slants = List(3) { i ->
        Path().apply {
            for (x in listOf(left + w * 0.012f + i * w * 0.050f, w - left - w * 0.200f + i * w * 0.050f)) {
                moveTo(x + w * 0.055f, print); lineTo(x + w * 0.092f, print); lineTo(x + w * 0.037f, print + band * 3); lineTo(x, print + band * 3); close()
            }
        }
    }
    val fade = Brush.horizontalGradient(colors, left, w - left)
    onDrawBehind {
        if (design.hasWindow) softShadow(Offset(left, top), area, w * 0.014f, w * 0.030f, 0.42f) else drawRoundRect(Color.Black.copy(alpha = 0.30f), Offset(left, top + w * 0.003f), area, r)
        clipPath(clip) {
            drawRect(paper)
            drawRect(DeckTexture.blasted, alpha = 0.35f)
            // Writing lines
            for (y in listOf(0.110f, 0.174f)) drawLine(Color(0xFF8FA3B5).copy(alpha = 0.65f), Offset(w * 0.165f, w * y), Offset(w * 0.93f, w * y), w * 0.0016f)
            when (design) {
                // Rings that spread from the window like sound
                CassetteDesign.RED -> clipRect(left, print, w - left, print + band * 3) {
                    val c = Offset(w / 2, w * TapeGeometry.REEL_Y)
                    for (i in 6 downTo 0) drawCircle(colors[i % 3], w * (0.300f + i * 0.026f), c, style = Stroke(w * 0.013f))
                }
                CassetteDesign.SPORT -> slants.forEachIndexed { i, p -> drawPath(p, colors[i]) }
                CassetteDesign.HIFI -> {
                    drawRect(black, Offset(left, print - w * 0.006f), Size(area.width, bottom - print + w * 0.006f))
                    drawRect(gold, Offset(left, print - w * 0.006f), Size(area.width, w * 0.004f))
                    colors.forEachIndexed { i, c -> drawRect(c, Offset(left, print + band * (0.85f + i * 0.55f)), Size(area.width, w * 0.007f)) }
                }
                CassetteDesign.CLEAR -> drawRect(fade, Offset(left, bottom - w * 0.010f), Size(area.width, w * 0.010f))
                CassetteDesign.WHITE -> drawRect(colors[0], Offset(left, print), Size(area.width, band * 3))
                CassetteDesign.CHROME -> {
                    // Three printed bands run behind the window
                    colors.forEachIndexed { i, c -> drawRect(c, Offset(left, print + band * i), Size(area.width, band + 1f)) }
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.10f)), print, print + band * 3), Offset(left, print), Size(area.width, band * 3))
                }
            }
        }
        drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(left, top), area, r, Stroke(w * 0.0015f))
    }
}

/** The two tape packs and hubs, seen through the window in the label. */
private fun Modifier.tapeWell(design: CassetteDesign, leftSize: () -> Float, rightSize: () -> Float, leftTurn: () -> Float, rightTurn: () -> Float): Modifier = drawWithCache {
    val w = size.width
    val cy = TapeGeometry.REEL_Y * w
    val l = Offset(TapeGeometry.LEFT_X * w, cy)
    val r = Offset(TapeGeometry.RIGHT_X * w, cy)
    val half = w * 0.098f
    val large = design.hasWindow
    val window = if (large) Rect(w * 0.052f, w * 0.020f, w * 0.948f, w * 0.512f) else Rect(l.x - w * 0.112f, cy - half, r.x + w * 0.112f, cy + half)
    val corner = CornerRadius(if (large) w * 0.022f else half)
    val clip = Path().apply { addRoundRect(RoundRect(window, corner)) }
    val floor = Brush.verticalGradient(if (large) listOf(Color(0xE6202429), Color(0xB35A636C)) else listOf(Color(0xFF1B1D20), Color(0xFF34373C)), window.top, window.bottom)
    // The light of the room in the plastic: strongest in the middle of the sweep, gone at both sides
    val gloss = Brush.linearGradient(0.30f to Color.Transparent, 0.47f to Color.White.copy(alpha = 0.26f), 0.52f to Color.White.copy(alpha = 0.10f), 0.70f to Color.Transparent, start = window.topLeft, end = window.bottomRight)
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
        drawRoundRect(Color.White.copy(alpha = 0.75f), window.topLeft + Offset(0f, w * 0.003f), window.size, corner)
        drawRoundRect(Color.Black.copy(alpha = 0.55f), window.topLeft - Offset(0f, w * 0.002f), window.size, corner)
        clipPath(clip) {
            drawRect(floor, window.topLeft, window.size)
            if (large) {
                roundShadow(l + Offset(0f, w * 0.014f), leftR * w, w * 0.040f)
                roundShadow(r + Offset(0f, w * 0.014f), rightR * w, w * 0.040f)
            }
            pack(l, leftR * w, w, woundL)
            pack(r, rightR * w, w, woundR)
            hub(l, w, leftTurn(), face, capL)
            hub(r, w, rightTurn(), face, capR)
            drawRect(shade, window.topLeft, Size(window.width, w * 0.035f))
            if (large) {
                drawRect(gloss, window.topLeft, window.size)
                softInside(window, corner.x, w * 0.030f, 0.50f)
            } else drawRect(Color.White.copy(alpha = 0.05f), window.topLeft, Size(window.width, half * 0.9f))
        }
        if (large) drawRoundRect(Color.White.copy(alpha = 0.55f), window.topLeft, window.size, corner, Stroke(w * 0.0022f))
        // Scale printed on the window
        for (i in 0..6) {
            val x = window.center.x + (i - 3) * w * 0.022f
            val tall = if (i % 3 == 0) 0.020f else 0.012f
            drawLine(Color.White.copy(alpha = 0.60f), Offset(x, window.bottom - w * 0.008f), Offset(x, window.bottom - w * (0.008f + tall)), w * 0.0022f)
        }
    }
}

/** Wound layers catch the light in two soft wedges that stay still as the reel turns. */
internal fun wound(c: Offset) = Brush.sweepGradient(
    0f to Color(0xFF3A2820), 0.12f to Color(0xFF7C5B49), 0.22f to Color(0xFF3A2820), 0.50f to Color(0xFF2B1C16),
    0.62f to Color(0xFF6B4D3D), 0.74f to Color(0xFF33231C), 1f to Color(0xFF3A2820), center = c
)

internal fun DrawScope.pack(c: Offset, r: Float, w: Float, layers: Brush) {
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

internal fun DrawScope.hub(c: Offset, w: Float, turn: Float, face: Brush, cap: Brush) {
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
private fun LabelWriting(state: AuraUiState, width: Dp, colors: List<Color>, art: ImageBitmap?, sideB: Boolean, design: CassetteDesign, tape: Mixtape?, spot: String) {
    val density = LocalDensity.current
    fun at(f: Float) = with(density) { (width * f).toSp() }
    val ink = Color(0xFF1F2B4D)
    val print = design.print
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
        Box(Modifier.offset(width * 0.40f, width * 0.25f).size(width * 0.20f).artSpot(spot)) // where the cover lands when the phone closes
    } else {
        line(track?.title ?: "Blank tape", 0.043f, 0.052f, end)
        line(track?.artist ?: "Play a song to fill it", 0.109f, 0.040f, end)
    }
    if (showArt) Box(
        Modifier.offset(width * 0.785f, width * 0.040f).size(width * 0.143f)
            .drawBehind { drawRect(Color.Black.copy(alpha = 0.35f), Offset(0f, size.height * 0.02f)) }
            .background(Color.White).padding(width * 0.004f)
    ) { Image(art, "Album cover", Modifier.fillMaxSize().artSpot(spot), contentScale = ContentScale.Crop) }

    // With the large window the small print stands on the label, and a mixtape has no room for it
    if (!design.hasWindow || tape == null) Row(
        if (design.hasWindow) Modifier.offset(width * 0.170f, width * 0.183f).size(width * 0.758f, width * 0.050f) else Modifier.offset(width * 0.080f, width * 0.428f).size(width * 0.84f, width * 0.076f),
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
