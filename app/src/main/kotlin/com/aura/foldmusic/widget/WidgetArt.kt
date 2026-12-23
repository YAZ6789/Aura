package com.aura.foldmusic.widget

import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.aura.foldmusic.ui.screens.decks.ArmGeometry
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.DeckTexture
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.RecordStyle
import com.aura.foldmusic.ui.screens.decks.TapeGeometry
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import com.aura.foldmusic.ui.screens.decks.darker
import com.aura.foldmusic.ui.screens.decks.drawArm
import com.aura.foldmusic.ui.screens.decks.lighter
import com.aura.foldmusic.ui.screens.decks.tubeLight
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

internal enum class WidgetKind { RECORD, NANO, TAPE }

internal enum class WidgetKey { PREVIOUS, PLAY, NEXT }

/** Everything a widget shows; a new picture is drawn only when this changes. */
internal data class WidgetLook(
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val palette: List<Color>,
    val playing: Boolean,
    /** In twentieths of the song. */
    val progress: Int,
    val turntable: TurntableDesign,
    val record: RecordStyle,
    val nano: IpodSkin,
    val tape: CassetteDesign,
    val dark: Boolean = false
) {
    val hasSong get() = title.isNotEmpty()
    val at get() = progress / 20f
}

/** Home screen widgets can only show pictures, so each player is drawn here, together with where its buttons are. */
internal object WidgetArt {

    /** Button areas in dp for a widget of [w] x [h] dp; larger than what is drawn, so they are easy to hit. */
    fun keys(kind: WidgetKind, w: Float, h: Float): Map<WidgetKey, Rect> = when (kind) {
        WidgetKind.RECORD -> {
            val p = RecordPlan(w, h)
            val half = (p.gap / 2).coerceAtMost(30f)
            WidgetKey.entries.associateWith { k -> Rect(p.key(k) - Offset(half, 26f), p.key(k) + Offset(half, 26f)) }
        }
        WidgetKind.NANO -> {
            val n = NanoPlan(w, h)
            val r = n.wheel
            val c = n.center
            val third = r * 0.42f
            mapOf(
                WidgetKey.PREVIOUS to Rect((n.body.left - 26f).coerceAtLeast(0f), c.y - r, c.x - third, c.y + r),
                WidgetKey.PLAY to Rect(c.x - third, c.y - third, c.x + third, min(h, n.body.bottom)),
                WidgetKey.NEXT to Rect(c.x + third, c.y - r, (n.body.right + 26f).coerceAtMost(w), c.y + r)
            )
        }
        WidgetKind.TAPE -> {
            val b = tapeBox(w, h)
            val y = b.top + b.height * 0.72f
            fun x(f: Float) = b.left + b.width * f
            mapOf(
                WidgetKey.PREVIOUS to Rect(x(0.14f), y, x(0.41f), b.bottom),
                WidgetKey.PLAY to Rect(x(0.41f), y, x(0.59f), b.bottom),
                WidgetKey.NEXT to Rect(x(0.59f), y, x(0.86f), b.bottom)
            )
        }
    }

    fun draw(kind: WidgetKind, look: WidgetLook, wDp: Float, hDp: Float, scale: Float): Bitmap {
        val w = (wDp * scale).roundToInt().coerceAtLeast(1)
        val h = (hDp * scale).roundToInt().coerceAtLeast(1)
        val picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        // Covers straight from the graphics memory can't be drawn into a picture
        val art = look.art?.takeIf { !it.isRecycled }?.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }?.asImageBitmap()
        CanvasDrawScope().draw(Density(scale), LayoutDirection.Ltr, Canvas(picture.asImageBitmap()), Size(w.toFloat(), h.toFloat())) {
            when (kind) {
                WidgetKind.RECORD -> record(look, art, wDp, hDp)
                WidgetKind.NANO -> nano(look, art, wDp, hDp)
                WidgetKind.TAPE -> tape(look, art, wDp, hDp)
            }
        }
        return picture
    }

    // ---- Record player ------------------------------------------------------------------------------------------------

    /** Wide: the record on the left, words and buttons on the right. Otherwise the buttons sit under the record. */
    private class RecordPlan(val w: Float, val h: Float) {
        val wide = w / h > 1.28f
        private val under = if (wide || h - w * 0.86f * ArmGeometry.HEIGHT < 100f) 54f else 100f
        val words = wide || under > 60f
        val stage = if (wide) min(h / ArmGeometry.HEIGHT, w * 0.54f) else min(w, (h - under) / ArmGeometry.HEIGHT)
        val stageAt = if (wide) Offset(2f, (h - stage * ArmGeometry.HEIGHT) / 2) else Offset((w - stage) / 2, 2f + (h - under - stage * ArmGeometry.HEIGHT).coerceAtLeast(0f) / 2)
        val panel = if (wide) Rect(stageAt.x + stage, 0f, w - 12f, h) else Rect(16f, stageAt.y + stage * ArmGeometry.HEIGHT, w - 16f, h)
        val gap = (panel.width / 3).coerceAtMost(62f)
        val keyY = if (wide) h * 0.68f else h - 30f
        fun key(k: WidgetKey) = Offset(panel.center.x + (k.ordinal - 1) * gap, keyY)
    }

    private fun DrawScope.record(look: WidgetLook, art: ImageBitmap?, wDp: Float, hDp: Float) {
        val p = RecordPlan(wDp, hDp)
        val d = look.turntable
        val round = CornerRadius(26f * density)
        val box = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), round)) }
        clipPath(box) {
            val base = d.plinth
            if (d == TurntableDesign.WALNUT) {
                drawImage(DeckTexture.wood(size, base), dstSize = IntSize(size.width.toInt() + 1, size.height.toInt() + 1))
            } else {
                drawRect(Brush.verticalGradient(listOf(base.lighter(0.10f), base, base.darker(0.18f))))
                drawRect(if (d == TurntableDesign.CLUB) DeckTexture.brushed else DeckTexture.blasted, alpha = if (d == TurntableDesign.CLUB) 0.9f else 0.30f)
            }
        }
        drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = round, style = Stroke(density))

        val s = p.stage * density
        translate(p.stageAt.x * density, p.stageAt.y * density) {
            val c = ArmGeometry.spindle * s
            val r = ArmGeometry.PLATTER * s
            val pl = d.platter
            drawCircle(Brush.radialGradient(0.86f to Color.Black.copy(alpha = 0.55f), 1f to Color.Transparent, center = c + Offset(0f, s * 0.016f), radius = r * 1.09f), r * 1.09f, c + Offset(0f, s * 0.016f))
            drawCircle(Brush.sweepGradient(listOf(pl.darker(0.35f), pl.lighter(0.55f), pl.darker(0.25f), pl.darker(0.5f), pl.lighter(0.40f), pl.darker(0.2f), pl.darker(0.35f)), c), r, c)
            val v = ArmGeometry.VINYL * s
            val disc = Path().apply { addOval(Rect(c, v)) }
            val shades = look.record.swatches(look.palette)
            when (look.record) {
                RecordStyle.BLACK -> drawCircle(Brush.radialGradient(listOf(Color(0xFF1C1D21), Color(0xFF0B0C0E)), c, v), v, c)
                RecordStyle.TINTED -> drawCircle(shades[0].darker(0.12f), v, c)
                RecordStyle.PICTURE -> clipPath(disc) { cover(art, Rect(c, v), look.palette) }
                RecordStyle.SPLATTER -> clipPath(disc) {
                    drawRect(shades[0], c - Offset(v, v), Size(v * 2, v * 2))
                    for (i in 0 until 64) {
                        val a = i * 2.399f
                        val from = v * (0.42f + 0.35f * ((i * 37) % 23) / 23f)
                        val to = v * (0.80f + 0.22f * ((i * 17) % 11) / 11f)
                        val dir = Offset(cos(a), sin(a))
                        drawLine(shades[1 + i % 2], c + dir * from, c + dir * to, v * (0.010f + 0.035f * ((i * 13) % 7) / 7f), StrokeCap.Round)
                    }
                }
            }
            val light = look.record == RecordStyle.BLACK
            for (i in 0 until 22) drawCircle((if (light) Color.White else Color.Black).copy(alpha = if (i % 6 == 0) 0.11f else 0.045f), v * (0.44f + i * 0.0255f), c, style = Stroke(density * 0.6f))
            drawCircle(
                Brush.sweepGradient(0f to Color.Transparent, 0.10f to Color.White.copy(alpha = 0.20f), 0.20f to Color.Transparent, 0.5f to Color.Transparent, 0.60f to Color.White.copy(alpha = 0.15f), 0.70f to Color.Transparent, 1f to Color.Transparent, center = c), v, c
            )
            val l = ArmGeometry.LABEL * s
            if (look.record != RecordStyle.PICTURE) clipPath(Path().apply { addOval(Rect(c, l)) }) { cover(art, Rect(c, l), look.palette) }
            drawCircle(Color(0xFFE6E6E6), s * 0.009f, c)
        }
        // The arm works in units of the canvas width, so it gets a canvas the size of the record player
        val stage = Size(s, s * ArmGeometry.HEIGHT)
        translate(p.stageAt.x * density, p.stageAt.y * density) {
            val whole = drawContext.size
            drawContext.size = stage
            drawArm(d, if (look.playing) ArmGeometry.angleForProgress(look.at) else ArmGeometry.REST, look.playing, false)
            drawContext.size = whole
        }

        if (p.words) {
            val x = p.panel.center.x * density
            val room = p.panel.width * density
            val y = (if (p.wide) p.h * 0.33f else p.h - 78f) * density
            words(look.title.ifEmpty { "Nothing playing" }, x, y, room, 14f, d.ink, bold = true)
            words(look.artist.ifEmpty { "Tap to open Aura" }, x, y + 19f * density, room, 12f, d.inkSoft)
        }
        val round2 = (if (p.wide) 17f else 18f).coerceAtMost(p.gap * 0.42f) * density
        WidgetKey.entries.forEach { k ->
            val c = p.key(k) * density
            val dark = d == TurntableDesign.MIDNIGHT || d == TurntableDesign.WALNUT || d == TurntableDesign.SUITCASE
            drawCircle(Color.Black.copy(alpha = 0.25f), round2, c + Offset(0f, 1.5f * density))
            drawCircle(Brush.verticalGradient(if (dark) listOf(d.plinth.lighter(0.16f), d.plinth.darker(0.25f)) else listOf(Color.White, Color(0xFFD9DBDE)), c.y - round2, c.y + round2), round2, c)
            drawCircle(if (k == WidgetKey.PLAY && look.playing) d.accent else Color.White.copy(alpha = 0.22f), round2, c, style = Stroke(1.2f * density))
            key(k, look.playing, c, round2 * 0.42f, d.ink)
        }
    }

    // ---- iPod nano ----------------------------------------------------------------------------------------------------

    private class NanoPlan(w: Float, h: Float) {
        private val tall = min(h, w / RATIO)
        val body = Rect(Offset((w - tall * RATIO) / 2, (h - tall) / 2), Size(tall * RATIO, tall))
        val wheel = body.width * 0.385f
        val center = Offset(body.center.x, body.bottom - body.width * 0.50f)

        companion object { const val RATIO = 0.475f }
    }

    private fun DrawScope.nano(look: WidgetLook, art: ImageBitmap?, wDp: Float, hDp: Float) {
        val p = NanoPlan(wDp, hDp)
        val skin = look.nano
        val b = Rect(p.body.topLeft * density, p.body.size * density)
        val w = b.width
        val round = CornerRadius(w * 0.085f)
        // Curved aluminium, lit the same way as the big one
        drawRoundRect(Brush.horizontalGradient(*tubeLight(skin.body, 1f), startX = b.left, endX = b.right), b.topLeft, b.size, round)
        drawRoundRect(DeckTexture.blasted, b.topLeft, b.size, round, alpha = 0.22f)
        drawRoundRect(Color.White.copy(alpha = 0.12f), b.topLeft, b.size, round, style = Stroke(density * 0.8f))

        // Screen
        val glass = Rect(Offset(b.left + w * 0.075f, b.top + w * 0.085f), Size(w * 0.85f, w * 1.13f))
        drawRoundRect(Color(0xFF050506), glass.topLeft, glass.size, CornerRadius(w * 0.03f))
        val m = w * 0.030f
        val lcd = Rect(glass.left + m, glass.top + m, glass.right - m, glass.bottom - m)
        clipPath(Path().apply { addRect(lcd) }) {
            val dark = look.dark
            drawRect(if (dark) Color(0xFF0B0C0E) else Color(0xFFF7F9FC), lcd.topLeft, lcd.size)
            val bar = w * 0.105f
            drawRect(Brush.verticalGradient(if (dark) listOf(Color(0xFF343942), Color(0xFF17191D)) else listOf(Color(0xFFFDFDFE), Color(0xFFC9CFD8)), lcd.top, lcd.top + bar), lcd.topLeft, Size(lcd.width, bar))
            val mark = Offset(lcd.left + bar * 0.62f, lcd.top + bar / 2)
            key(WidgetKey.PLAY, !look.playing, mark, bar * 0.24f, if (dark) Color(0xFF62B2FF) else Color(0xFF2B6FD0))
            val cell = Size(bar * 0.95f, bar * 0.46f)
            val at = Offset(lcd.right - bar * 0.35f - cell.width, lcd.top + (bar - cell.height) / 2)
            drawRoundRect(Color(0xFF5DBB4A), at, cell, CornerRadius(cell.height * 0.2f))
            drawRoundRect(if (dark) Color(0xFFA7B0BC) else Color(0xFF4B525B), at, cell, CornerRadius(cell.height * 0.2f), style = Stroke(density * 0.6f))
            val foot = w * 0.245f
            val picture = Rect(lcd.left, lcd.top + bar, lcd.right, lcd.bottom - foot)
            clipPath(Path().apply { addRect(picture) }) { cover(art, Rect(picture.center, picture.width / 2), look.palette) }
            val x = lcd.center.x
            val base = lcd.bottom - foot
            words(look.title.ifEmpty { "Nothing playing" }, x, base + w * 0.092f, lcd.width * 0.92f, w * 0.082f / density, if (dark) Color(0xFFF3F5F8) else Color(0xFF15181C), bold = true)
            words(look.artist.ifEmpty { "Tap to open" }, x, base + w * 0.172f, lcd.width * 0.92f, w * 0.070f / density, if (dark) Color(0xFFA3ACB8) else Color(0xFF5B636D))
            val line = Rect(lcd.left + w * 0.05f, lcd.bottom - w * 0.046f, lcd.right - w * 0.05f, lcd.bottom - w * 0.024f)
            drawRect(if (dark) Color(0xFF2C313A) else Color(0xFFC4CBD4), line.topLeft, line.size)
            drawRect(Color(0xFF2B6FD0), line.topLeft, Size(line.width * look.at, line.height))
        }
        drawPath(Path().apply { moveTo(glass.left, glass.top); lineTo(glass.right, glass.top); lineTo(glass.left + glass.width * 0.35f, glass.bottom); lineTo(glass.left, glass.bottom); close() }, Color.White.copy(alpha = 0.055f))

        // Wheel
        val c = p.center * density
        val r = p.wheel * density
        drawCircle(Color.Black.copy(alpha = 0.22f), r + density * 0.8f, c)
        drawCircle(Brush.verticalGradient(listOf(skin.wheel, skin.wheel.darker(0.05f)), c.y - r, c.y + r), r, c)
        val inner = r * 0.36f
        drawCircle(Color.Black.copy(alpha = 0.20f), inner + density * 0.8f, c)
        drawCircle(Brush.horizontalGradient(listOf(skin.body.darker(0.10f), skin.body.lighter(0.18f), skin.body.darker(0.06f)), c.x - inner, c.x + inner), inner, c)
        val out = r * 0.70f
        words("MENU", c.x, c.y - out + r * 0.075f, r, r * 0.20f / density, skin.legend, bold = true)
        key(WidgetKey.PREVIOUS, false, c - Offset(out, 0f), r * 0.115f, skin.legend)
        key(WidgetKey.NEXT, false, c + Offset(out, 0f), r * 0.115f, skin.legend)
        val pp = c + Offset(0f, out)
        key(WidgetKey.PLAY, false, pp - Offset(r * 0.10f, 0f), r * 0.10f, skin.legend)
        key(WidgetKey.PLAY, true, pp + Offset(r * 0.12f, 0f), r * 0.10f, skin.legend)
    }

    // ---- Cassette -----------------------------------------------------------------------------------------------------

    private fun tapeBox(w: Float, h: Float): Rect {
        val wide = min(w, h / TapeGeometry.HEIGHT)
        return Rect(Offset((w - wide) / 2, (h - wide * TapeGeometry.HEIGHT) / 2), Size(wide, wide * TapeGeometry.HEIGHT))
    }

    private fun DrawScope.tape(look: WidgetLook, art: ImageBitmap?, wDp: Float, hDp: Float) {
        val dp = tapeBox(wDp, hDp)
        val b = Rect(dp.topLeft * density, dp.size * density)
        val w = b.width
        fun at(x: Float, y: Float) = b.topLeft + Offset(x, y) * w
        val shell = look.tape.shell
        val lightShell = shell.red * 0.3f + shell.green * 0.59f + shell.blue * 0.11f > 0.5f
        val mark = if (lightShell) Color(0xFF2A2C30) else Color(0xFFF3F0E8)
        val round = CornerRadius(w * 0.035f)
        drawRoundRect(Brush.verticalGradient(listOf(shell.lighter(0.16f), shell, shell.darker(0.16f)), b.top, b.bottom), b.topLeft, b.size, round)
        drawRoundRect(DeckTexture.blasted, b.topLeft, b.size, round, alpha = 0.45f)
        drawRoundRect(Color.White.copy(alpha = 0.24f), b.topLeft, b.size, round, style = Stroke(density * 0.9f))
        for ((x, y) in listOf(0.032f to 0.034f, 0.968f to 0.034f, 0.032f to 0.601f, 0.968f to 0.601f)) {
            drawCircle(Color.Black.copy(alpha = 0.32f), w * 0.012f, at(x, y))
            drawLine(Color.White.copy(alpha = 0.30f), at(x - 0.007f, y), at(x + 0.007f, y), w * 0.003f)
        }

        // Paper label, with the album's colors as its stripes
        val label = Rect(at(0.065f, 0.052f), at(0.935f, 0.463f))
        val paper = Path().apply { addRoundRect(RoundRect(label, CornerRadius(w * 0.016f))) }
        clipPath(paper) {
            drawRect(Color(0xFFF4EFE3), label.topLeft, label.size)
            val stripes = look.palette.ifEmpty { listOf(look.tape.accent) }.take(3)
            stripes.forEachIndexed { i, c -> drawRect(c, Offset(label.left, at(0f, 0.200f + i * 0.088f).y), Size(label.width, w * 0.089f)) }
            drawLine(Color(0x55423C31), at(0.205f, 0.128f), at(0.910f, 0.128f), density * 0.6f)
            drawLine(Color(0x55423C31), at(0.205f, 0.184f), at(0.910f, 0.184f), density * 0.6f)
        }
        val thumb = Rect(at(0.082f, 0.068f), Size(w * 0.112f, w * 0.112f))
        clipPath(Path().apply { addRoundRect(RoundRect(thumb, CornerRadius(w * 0.008f))) }) { cover(art, Rect(thumb.center, thumb.width / 2), look.palette) }
        words(look.title.ifEmpty { "Nothing playing" }, at(0.215f, 0f).x, at(0f, 0.120f).y, w * 0.69f, w * 0.050f / density, Color(0xFF26221C), hand = true, left = true)
        words(look.artist.ifEmpty { "Tap to open Aura" }, at(0.215f, 0f).x, at(0f, 0.176f).y, w * 0.69f, w * 0.040f / density, Color(0xFF5E574B), hand = true, left = true)

        // Window with both reels; the tape moves from the left one to the right one
        val window = Rect(at(0.195f, 0.232f), at(0.805f, 0.428f))
        val hole = Path().apply { addRoundRect(RoundRect(window, CornerRadius(window.height / 2))) }
        drawPath(hole, Color(0xFF121214))
        val reels = listOf(TapeGeometry.LEFT_X to TapeGeometry.supply(look.at), TapeGeometry.RIGHT_X to TapeGeometry.takeUp(look.at))
        clipPath(hole) {
            reels.forEach { (x, r) ->
                drawCircle(Brush.radialGradient(listOf(Color(0xFF5A4334), Color(0xFF3B2B21)), at(x, TapeGeometry.REEL_Y), r * w), r * w, at(x, TapeGeometry.REEL_Y))
                for (i in 1..4) drawCircle(Color.Black.copy(alpha = 0.16f), r * w * (1f - i * 0.10f), at(x, TapeGeometry.REEL_Y), style = Stroke(density * 0.5f))
            }
            drawRect(Brush.linearGradient(0f to Color.White.copy(alpha = 0.16f), 0.45f to Color.Transparent, start = window.topLeft, end = window.bottomRight), window.topLeft, window.size)
        }
        reels.forEachIndexed { i, (x, _) ->
            val c = at(x, TapeGeometry.REEL_Y)
            drawCircle(Color(0xFFF1ECE0), w * TapeGeometry.CORE * 0.86f, c)
            drawCircle(Color(0xFF17171A), w * TapeGeometry.HOLE, c)
            rotate(look.progress * 21f + i * 30f, c) {
                repeat(6) { k -> rotate(k * 60f, c) { drawLine(Color(0xFFF1ECE0), c - Offset(0f, w * TapeGeometry.HOLE * 1.02f), c - Offset(0f, w * TapeGeometry.HOLE * 0.60f), w * 0.012f) } }
            }
        }
        drawPath(hole, Color.Black.copy(alpha = 0.4f), style = Stroke(density))

        // The thicker foot carries the buttons
        val foot = Path().apply {
            val a = at(0.165f, TapeGeometry.HEIGHT); val c = at(0.205f, 0.485f); val e = at(0.795f, 0.485f); val f = at(0.835f, TapeGeometry.HEIGHT)
            moveTo(a.x, a.y); lineTo(c.x, c.y); lineTo(e.x, e.y); lineTo(f.x, f.y); close()
        }
        drawPath(foot, if (lightShell) Color.Black.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.07f))
        drawPath(foot, Color.Black.copy(alpha = 0.25f), style = Stroke(density * 0.8f))
        key(WidgetKey.PREVIOUS, false, at(0.305f, 0.560f), w * 0.026f, mark)
        key(WidgetKey.PLAY, look.playing, at(0.5f, 0.560f), w * 0.034f, mark)
        key(WidgetKey.NEXT, false, at(0.695f, 0.560f), w * 0.026f, mark)
    }

    // ---- Shared -------------------------------------------------------------------------------------------------------

    private fun DrawScope.cover(image: ImageBitmap?, to: Rect, palette: List<Color>) {
        if (image == null) {
            val a = palette.getOrElse(0) { Color(0xFF6B7F99) }
            drawRect(Brush.linearGradient(listOf(a, palette.getOrElse(1) { a.darker(0.4f) }), to.topLeft, to.bottomRight), to.topLeft, to.size)
            return
        }
        val side = min(image.width, image.height)
        drawImage(
            image, IntOffset((image.width - side) / 2, (image.height - side) / 2), IntSize(side, side),
            IntOffset(to.left.roundToInt(), to.top.roundToInt()), IntSize(to.width.roundToInt() + 1, to.height.roundToInt() + 1)
        )
    }

    /** One line of text; [y] is the baseline, [size] is in dp. */
    private fun DrawScope.words(text: String, x: Float, y: Float, room: Float, size: Float, color: Color, bold: Boolean = false, hand: Boolean = false, left: Boolean = false) {
        val px = size * density // worked out here: inside apply, "density" would be the paint's own
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            textSize = px
            this.color = color.toArgb()
            typeface = if (hand) Typeface.create("casual", Typeface.BOLD) else Typeface.create(Typeface.DEFAULT, if (bold) 700 else 500, false)
        }
        val shown = TextUtils.ellipsize(text, paint, room, TextUtils.TruncateAt.END).toString()
        drawContext.canvas.nativeCanvas.drawText(shown, if (left) x else x - paint.measureText(shown) / 2, y, paint)
    }

    private fun DrawScope.key(k: WidgetKey, playing: Boolean, c: Offset, s: Float, color: Color) {
        fun arrow(x: Float, dir: Float, wide: Float) = drawPath(Path().apply {
            moveTo(x - dir * wide / 2, c.y - s); lineTo(x + dir * wide / 2, c.y); lineTo(x - dir * wide / 2, c.y + s); close()
        }, color)
        when (k) {
            WidgetKey.PLAY -> if (playing) for (d in listOf(-1f, 1f)) drawRect(color, Offset(c.x + d * s * 0.52f - s * 0.24f, c.y - s), Size(s * 0.48f, s * 2))
            else arrow(c.x + s * 0.12f, 1f, s * 1.7f)
            else -> {
                val dir = if (k == WidgetKey.NEXT) 1f else -1f
                arrow(c.x - dir * s * 0.75f, dir, s * 1.4f)
                arrow(c.x + dir * s * 0.55f, dir, s * 1.4f)
                drawRect(color, Offset(c.x + dir * s * 1.42f - s * 0.16f, c.y - s), Size(s * 0.32f, s * 2))
            }
        }
    }
}
