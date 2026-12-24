package com.aura.foldmusic.ui.screens.settings

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.AuraApplication
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.WallpaperCatalog
import com.aura.foldmusic.rendering.EdgeLightStateBox
import com.aura.foldmusic.rendering.InAppEdgeLightOverlay
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LiveBeat
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.paced
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodControls
import com.aura.foldmusic.ui.screens.decks.IpodEra
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.LcdTheme
import com.aura.foldmusic.ui.screens.decks.RecordStyle
import com.aura.foldmusic.ui.screens.decks.TapeFront
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import androidx.compose.ui.graphics.drawscope.inset
import com.aura.foldmusic.ui.screens.library.ClassicLook
import com.aura.foldmusic.ui.screens.library.DarkLook
import kotlin.math.min

@Composable
internal fun rememberArt(art: Bitmap?): ImageBitmap? = remember(art) { art?.takeIf { !it.isRecycled }?.asImageBitmap() }

@Composable
internal fun ArtThumb(art: Bitmap?, size: Dp, radius: Dp = 12.dp) {
    val image = rememberArt(art)
    Box(Modifier.size(size).clip(RoundedCornerShape(radius)).background(Paper.Raised), contentAlignment = Alignment.Center) {
        if (image != null) Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else AuraIcon(AuraIcons.Music, null, tint = Paper.Soft, size = size * 0.45f)
    }
}

/** Four colors melting into each other: how a set of colors feels, not just what it contains. */
@Composable
internal fun ColorField(colors: List<RGBColor>, playing: Boolean, modifier: Modifier = Modifier) {
    val base by animateColorAsState(ColorLab.backdrop(colors.first()).composeColor, tween(500), label = "field")
    val spots = List(4) { i -> animateColorAsState(colors[i % colors.size].composeColor, tween(500), label = "field$i").value }
    val turn = rememberTurn(playing, 18f)
    Canvas(modifier) {
        val drift = (turn() / 180f).let { if (it <= 1f) it else 2f - it } // there and back
        drawRect(base)
        val reach = size.width * 0.52f
        val at = listOf(
            Offset(0.06f + drift * 0.10f, 0.18f), Offset(0.40f - drift * 0.08f, 0.92f),
            Offset(0.66f + drift * 0.06f, 0.08f), Offset(0.96f - drift * 0.08f, 0.80f)
        )
        spots.forEachIndexed { i, c ->
            val p = Offset(at[i].x * size.width, at[i].y * size.height)
            drawRect(Brush.radialGradient(0f to c, 0.45f to c.copy(alpha = 0.62f), 1f to c.copy(alpha = 0f), center = p, radius = reach))
        }
    }
}

/** The real edge lights, running in a small window, so every change shows even while the phone is closed. */
@Composable
internal fun GlowPreview(state: AuraUiState, colors: List<RGBColor>, modifier: Modifier = Modifier, gs: GlowSettings = state.glowSettings, alwaysOn: Boolean = false) {
    val box = remember { EdgeLightStateBox(LiveBeat.sound) }
    box.dress(gs)
    box.isLit = gs.isEnabled || alwaysOn
    box.targetColors = Array(4) { colors.getOrElse(it) { colors.first() }.floatArray }
    box.cornerRadiusDp = 24f
    box.isPlaying = state.isPlaying
    Box(modifier.clip(RoundedCornerShape(24.dp)).background(Color(0xFF0B0B0C)), contentAlignment = Alignment.Center) {
        InAppEdgeLightOverlay(box, Triple(gs, state.isPlaying, colors))
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Small drawings of the outer screen
// ---------------------------------------------------------------------------------------------------------------------

private fun DrawScope.art(image: ImageBitmap?, at: Offset, size: Size, fallback: List<Color>) {
    if (image != null) {
        val side = min(image.width, image.height)
        drawImage(
            image, IntOffset((image.width - side) / 2, (image.height - side) / 2), IntSize(side, side),
            IntOffset(at.x.toInt(), at.y.toInt()), IntSize(size.width.toInt(), size.height.toInt())
        )
    } else drawRect(Brush.linearGradient(fallback, at, Offset(at.x + size.width, at.y + size.height)), at, size)
}

/** The mini player: the cover on top, the song and its keys below. */
@Composable
internal fun MiniDrawing(art: Bitmap?, palette: List<Color>, modifier: Modifier) {
    val image = rememberArt(art)
    Canvas(modifier) {
        val h = size.height
        val w = h * 0.633f
        val x0 = (size.width - w) / 2
        val shape = Path().apply { addRoundRect(RoundRect(Rect(Offset(x0, 0f), Size(w, h)), CornerRadius(w * 0.09f))) }
        clipPath(shape) {
            drawRect(Brush.verticalGradient(listOf(lerp(palette.first(), Color.Black, 0.45f), lerp(palette.last(), Color.Black, 0.72f))), Offset(x0, 0f), Size(w, h))
            art(image, Offset(x0, 0f), Size(w, w), palette)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF111114)), w * 0.55f, w * 1.02f), Offset(x0, w * 0.55f), Size(w, h - w * 0.55f))
        }
        fun bar(y: Float, from: Float, to: Float, tall: Float, alpha: Float) = drawRoundRect(Color.White.copy(alpha = alpha), Offset(x0 + w * from, h * y), Size(w * (to - from), h * tall), CornerRadius(h * tall / 2))
        bar(0.655f, 0.09f, 0.62f, 0.026f, 0.95f)
        bar(0.700f, 0.09f, 0.42f, 0.018f, 0.60f)
        bar(0.750f, 0.09f, 0.91f, 0.011f, 0.24f)
        bar(0.750f, 0.09f, 0.45f, 0.011f, 0.95f)
        val y = h * 0.845f
        val c = x0 + w / 2
        val k = w * 0.062f
        fun arrow(x: Float, way: Float, s: Float) = drawPath(Path().apply { moveTo(x - way * s * 0.8f, y - s); lineTo(x + way * s, y); lineTo(x - way * s * 0.8f, y + s); close() }, Color.White)
        arrow(c, 1f, k * 1.25f)
        for (way in listOf(-1f, 1f)) for (step in 0..1) arrow(c + way * (w * 0.26f + step * k * 1.1f), way, k * 0.62f)
        drawPath(shape, Color.White.copy(alpha = 0.22f), style = Stroke(1.dp.toPx()))
    }
}

@Composable
internal fun IpodDrawing(skin: IpodSkin, oneColor: Boolean, dark: Boolean, art: Bitmap?, palette: List<Color>, modifier: Modifier) {
    val color = skin.era.inColor(oneColor)
    val theme = LcdTheme.of(skin.era, oneColor, dark)
    val body by animateColorAsState(skin.body, tween(320), label = "body")
    val wheel by animateColorAsState(skin.wheel, tween(320), label = "wheel")
    val center by animateColorAsState(skin.center, tween(320), label = "center")
    val screenW by animateFloatAsState(skin.era.screenWidth, tween(320), label = "screen")
    val wheelW by animateFloatAsState(skin.era.wheelWidth, tween(320), label = "wheelw")
    val image = rememberArt(art)
    val era = skin.era
    val tallness by animateFloatAsState(era.screenRatio, tween(320), label = "tallness")
    Canvas(modifier) {
        val h = size.height
        val w = h * 0.597f
        val x0 = (size.width - w) / 2
        val r = CornerRadius(w * 0.09f)
        drawRoundRect(Brush.verticalGradient(listOf(lerp(body, Color.White, 0.14f), body, lerp(body, Color.Black, 0.10f))), Offset(x0, 0f), Size(w, h), r)
        drawRoundRect(Color.White.copy(alpha = 0.28f), Offset(x0, 0f), Size(w, h), r, style = Stroke(1.dp.toPx()))
        // Screen
        val sw = w * screenW
        val sh = sw * tallness
        val sx = x0 + (w - sw) / 2
        val sy = w * 0.09f
        val glass = Path().apply { addRoundRect(RoundRect(Rect(Offset(sx, sy), Size(sw, sh)), CornerRadius(w * 0.02f))) }
        drawPath(glass, Color(0xFF0C0C0D))
        clipPath(glass) {
            val inset = w * 0.02f
            drawRect(if (dark) theme.paper else if (color) IpodEra.CLASSIC.lcdPaper else era.lcdPaper, Offset(sx + inset, sy + inset), Size(sw - inset * 2, sh - inset * 2))
            val ink = if (dark) theme.ink else if (color) Color(0xFF23262B) else Color(0xFF39423E)
            if (era.screenRatio > 1f) {
                art(image, Offset(sx + inset, sy + inset + sh * 0.07f), Size(sw - inset * 2, sw - inset * 2), palette)
                listOf(0.80f to 0.56f, 0.87f to 0.36f).forEach { (y, len) ->
                    drawLine(ink.copy(alpha = if (y < 0.85f) 1f else 0.6f), Offset(sx + sw * (1 - len) / 2, sy + sh * y), Offset(sx + sw * (1 + len) / 2, sy + sh * y), sw * 0.035f, StrokeCap.Round)
                }
                drawLine(ink.copy(alpha = 0.3f), Offset(sx + sw * 0.12f, sy + sh * 0.94f), Offset(sx + sw * 0.88f, sy + sh * 0.94f), sw * 0.03f, StrokeCap.Round)
                return@clipPath
            }
            val side = sh * 0.46f
            val ax = sx + sw * 0.08f
            val ay = sy + sh * 0.25f
            if (color) art(image, Offset(ax, ay), Size(side, side), palette)
            else drawRect(ink.copy(alpha = 0.75f), Offset(ax, ay), Size(side, side))
            val tx = ax + side + sw * 0.07f
            listOf(0.38f to 1f, 0.30f to 0.6f, 0.24f to 0.6f).forEachIndexed { i, (len, a) ->
                drawLine(ink.copy(alpha = a), Offset(tx, ay + side * (0.16f + i * 0.3f)), Offset(tx + sw * len, ay + side * (0.16f + i * 0.3f)), sh * 0.045f, StrokeCap.Round)
            }
            drawLine(ink.copy(alpha = 0.25f), Offset(sx + sw * 0.1f, sy + sh * 0.85f), Offset(sx + sw * 0.9f, sy + sh * 0.85f), sh * 0.05f, StrokeCap.Round)
            drawLine(ink, Offset(sx + sw * 0.1f, sy + sh * 0.85f), Offset(sx + sw * 0.4f, sy + sh * 0.85f), sh * 0.05f, StrokeCap.Round)
        }
        // Wheel
        val rw = w * wheelW / 2
        val c = Offset(x0 + w / 2, h - rw - w * 0.12f)
        if (era.controls == IpodControls.BUTTON_ROW) {
            val by = (sy + sh + c.y - rw) / 2
            repeat(4) { i -> drawCircle(wheel, w * 0.052f, Offset(x0 + w * (0.23f + i * 0.18f), by)); drawCircle(skin.legend, w * 0.02f, Offset(x0 + w * (0.23f + i * 0.18f), by)) }
        }
        drawCircle(Color.Black.copy(alpha = 0.10f), rw + 1.dp.toPx(), c)
        drawCircle(wheel, rw, c)
        drawCircle(Color.Black.copy(alpha = 0.10f), rw * 0.37f + 1.dp.toPx(), c)
        drawCircle(center, rw * 0.37f, c)
        if (era.controls != IpodControls.BUTTON_ROW) {
            val t = 1.6.dp.toPx()
            val d = rw * 0.70f
            val k = rw * 0.09f
            drawLine(skin.legend, Offset(c.x - k * 1.6f, c.y - d), Offset(c.x + k * 1.6f, c.y - d), t * 1.6f, StrokeCap.Round)
            listOf(-1f, 1f).forEach { s ->
                val p = Path().apply { moveTo(c.x + s * (d + k), c.y); lineTo(c.x + s * (d - k * 0.6f), c.y - k); lineTo(c.x + s * (d - k * 0.6f), c.y + k); close() }
                drawPath(p, skin.legend)
            }
            drawLine(skin.legend, Offset(c.x - k * 0.5f, c.y + d - k), Offset(c.x - k * 0.5f, c.y + d + k), t, StrokeCap.Round)
            drawLine(skin.legend, Offset(c.x + k * 0.7f, c.y + d - k), Offset(c.x + k * 0.7f, c.y + d + k), t, StrokeCap.Round)
        }
    }
}

@Composable
internal fun TurntableDrawing(design: TurntableDesign, record: RecordStyle, art: Bitmap?, palette: List<Color>, playing: Boolean, modifier: Modifier) {
    val plinth by animateColorAsState(design.plinth, tween(320), label = "plinth")
    val accent by animateColorAsState(design.accent, tween(320), label = "accent")
    val platter by animateColorAsState(design.platter, tween(320), label = "platter")
    val spin = rememberTurn(playing, 3.6f)
    val image = rememberArt(art)
    val shades = record.swatches(palette)
    Canvas(modifier) {
        val h = size.height
        val w = min(size.width, h * 1.28f)
        val x0 = (size.width - w) / 2
        val round = CornerRadius(h * 0.09f)
        drawRoundRect(Brush.verticalGradient(listOf(lerp(plinth, Color.White, 0.10f), plinth, lerp(plinth, Color.Black, 0.14f))), Offset(x0, 0f), Size(w, h), round)
        drawRoundRect(Color.White.copy(alpha = 0.20f), Offset(x0, 0f), Size(w, h), round, style = Stroke(1.dp.toPx()))
        val c = Offset(x0 + w * 0.41f, h / 2)
        val r = h * 0.42f
        drawCircle(Color.Black.copy(alpha = 0.22f), r + 3.dp.toPx(), c + Offset(0f, 2.dp.toPx()))
        drawCircle(platter, r + 1.5.dp.toPx(), c)
        rotate(spin(), c) {
            val disc = Path().apply { addOval(Rect(c, r * 0.96f)) }
            when (record) {
                RecordStyle.PICTURE -> clipPath(disc) { art(image, c - Offset(r, r), Size(r * 2, r * 2), palette) }
                RecordStyle.SPLATTER -> clipPath(disc) {
                    drawRect(shades[0], c - Offset(r, r), Size(r * 2, r * 2))
                    repeat(26) { i ->
                        val a = i * 2.399f
                        val d = r * (0.32f + 0.62f * ((i * 37) % 26) / 26f)
                        drawCircle(shades[1 + i % 2], r * (0.05f + 0.09f * ((i * 17) % 7) / 7f), c + Offset(kotlin.math.cos(a) * d, kotlin.math.sin(a) * d))
                    }
                }
                else -> drawPath(disc, shades[0])
            }
            val groove = if (record == RecordStyle.BLACK) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.10f)
            repeat(9) { drawCircle(groove, r * (0.44f + it * 0.058f), c, style = Stroke(1f)) }
            val label = Path().apply { addOval(Rect(c, r * 0.33f)) }
            clipPath(label) { art(image, c - Offset(r * 0.33f, r * 0.33f), Size(r * 0.66f, r * 0.66f), palette) }
        }
        drawArc(
            Brush.sweepGradient(0f to Color.Transparent, 0.10f to Color.White.copy(alpha = 0.16f), 0.2f to Color.Transparent, 0.6f to Color.White.copy(alpha = 0.10f), 0.7f to Color.Transparent, center = c),
            0f, 360f, true, c - Offset(r * 0.96f, r * 0.96f), Size(r * 1.92f, r * 1.92f)
        )
        drawCircle(Color(0xFFE8E8E8), r * 0.03f, c)
        // Arm
        val pivot = Offset(x0 + w * 0.87f, h * 0.20f)
        val elbow = Offset(x0 + w * 0.85f, h * 0.62f)
        val needle = c + Offset(r * 0.60f, r * 0.48f)
        drawCircle(Color.Black.copy(alpha = 0.25f), h * 0.085f, pivot + Offset(0f, 2.dp.toPx()))
        drawCircle(lerp(platter, Color.White, 0.2f), h * 0.08f, pivot)
        val arm = Path().apply { moveTo(pivot.x, pivot.y); lineTo(elbow.x, elbow.y); lineTo(needle.x, needle.y) }
        drawPath(arm, Color(0xFFE4E6E9), style = Stroke(h * 0.022f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(accent, h * 0.03f, needle)
        drawCircle(accent, h * 0.035f, pivot)
    }
}

@Composable
internal fun TapeDrawing(design: CassetteDesign, art: Bitmap?, palette: List<Color>, playing: Boolean, modifier: Modifier) {
    val body by animateColorAsState(design.body, tween(320), label = "body")
    val lower by animateColorAsState(design.lower, tween(320), label = "lower")
    val shell by animateColorAsState(design.shell, tween(320), label = "shell")
    val accent by animateColorAsState(design.accent, tween(320), label = "accent")
    val key by animateColorAsState(design.key, tween(320), label = "key")
    val spin = rememberTurn(playing, 4.2f)
    val image = rememberArt(art)
    Canvas(modifier) {
        // The player
        val ph = size.height
        val pw = min(size.width, ph * 1.12f)
        val po = Offset((size.width - pw) / 2, 0f)
        val round = CornerRadius(ph * 0.07f)
        val outline = Path().apply { addRoundRect(RoundRect(Rect(po, Size(pw, ph)), round)) }
        clipPath(outline) {
            drawRect(Brush.verticalGradient(listOf(lerp(body, Color.White, 0.14f), body, lerp(body, Color.Black, 0.08f))), po, Size(pw, ph))
            drawRect(Brush.verticalGradient(listOf(lower, lerp(lower, Color.Black, 0.10f)), ph * 0.74f, ph), po + Offset(0f, ph * 0.74f), Size(pw, ph * 0.26f))
            drawRect(Color.Black.copy(alpha = 0.18f), po + Offset(0f, ph * 0.74f), Size(pw, 1.dp.toPx()))
        }
        drawPath(outline, Color.White.copy(alpha = 0.24f), style = Stroke(1.dp.toPx()))
        val gap = pw * 0.018f
        val kw = (pw * 0.86f - gap * 4) / 5
        repeat(5) { i ->
            val at = po + Offset(pw * 0.07f + i * (kw + gap), ph * 0.80f)
            if (design.front == TapeFront.HOLES) {
                val c = at + Offset(kw / 2, ph * 0.065f)
                drawCircle(Color.Black.copy(alpha = 0.22f), ph * 0.066f, c + Offset(0f, 1.5.dp.toPx()))
                drawCircle(if (i == 1) accent else key, ph * 0.066f, c)
                return@repeat
            }
            drawRoundRect(Color.Black.copy(alpha = 0.28f), at + Offset(0f, 2.dp.toPx()), Size(kw, ph * 0.13f), CornerRadius(ph * 0.02f))
            drawRoundRect(Brush.verticalGradient(listOf(lerp(key, Color.White, 0.22f), key), at.y, at.y + ph * 0.13f), at, Size(kw, ph * 0.13f), CornerRadius(ph * 0.02f))
            if (i == 1) drawCircle(accent, ph * 0.020f, at + Offset(kw / 2, ph * 0.065f))
        }

        // The door and the tape behind it
        val door = po + Offset(pw * 0.07f, ph * 0.07f)
        val doorSize = Size(pw * 0.86f, ph * 0.61f)
        drawRoundRect(Color(0xFF111214), door, doorSize, CornerRadius(ph * 0.04f))
        val h = min(doorSize.height * 0.86f, doorSize.width * 0.92f / 1.58f)
        val w = h * 1.58f
        val o = door + Offset((doorSize.width - w) / 2, (doorSize.height - h) / 2)
        drawRoundRect(Brush.verticalGradient(listOf(lerp(shell, Color.White, 0.16f), shell)), o, Size(w, h), CornerRadius(h * 0.07f))
        drawRoundRect(Color.White.copy(alpha = 0.20f), o, Size(w, h), CornerRadius(h * 0.07f), style = Stroke(1.dp.toPx()))
        val lo = o + Offset(w * 0.06f, h * 0.09f)
        val ls = Size(w * 0.88f, h * 0.64f)
        drawRoundRect(Color(0xFFF2EDE1), lo, ls, CornerRadius(h * 0.04f))
        drawRect(accent, lo + Offset(0f, ls.height * 0.36f), Size(ls.width, ls.height * 0.54f))
        art(image, lo + Offset(w * 0.02f, h * 0.035f), Size(h * 0.16f, h * 0.16f), palette)
        listOf(0.42f, 0.28f).forEachIndexed { i, len ->
            val from = lo + Offset(w * 0.02f + h * 0.21f, h * (0.08f + i * 0.075f))
            drawLine(Color(0xFF3A3732).copy(alpha = if (i == 0) 0.9f else 0.45f), from, from + Offset(w * len, 0f), h * 0.024f, StrokeCap.Round)
        }
        val win = o + Offset(w * 0.21f, h * 0.37f)
        val ws = Size(w * 0.58f, h * 0.26f)
        drawRoundRect(Color(0xFF17161A), win, ws, CornerRadius(ws.height / 2))
        listOf(0.17f to 0.36f, 0.83f to 0.24f).forEach { (x, pack) ->
            val c = win + Offset(ws.width * x, ws.height / 2)
            drawCircle(Color(0xFF4B3A30), ws.height * (0.42f + pack * 0.1f), c)
            drawCircle(Color(0xFFF2EDE1), ws.height * 0.34f, c)
            rotate(spin(), c) {
                repeat(6) { i -> rotate(i * 60f, c) { drawLine(Color(0xFF17161A), c + Offset(0f, -ws.height * 0.30f), c + Offset(0f, -ws.height * 0.19f), h * 0.022f, StrokeCap.Round) } }
            }
        }
        val foot = Path().apply {
            moveTo(o.x + w * 0.20f, o.y + h); lineTo(o.x + w * 0.24f, o.y + h * 0.81f); lineTo(o.x + w * 0.76f, o.y + h * 0.81f); lineTo(o.x + w * 0.80f, o.y + h); close()
        }
        drawPath(foot, Color.Black.copy(alpha = 0.18f))
        // Glass
        drawRoundRect(
            Brush.linearGradient(0f to Color.White.copy(alpha = 0.16f), 0.35f to Color.White.copy(alpha = 0.03f), 0.36f to Color.Transparent, start = door, end = door + Offset(doorSize.width, doorSize.height)),
            door, doorSize, CornerRadius(ph * 0.04f)
        )
    }
}

// The players of the inner screen: all as wide as the open phone

private const val OPEN = 1.32f

/** A box in the middle, as large as fits, in the shape of the open phone; [draw] has it for itself. */
private fun DrawScope.open(draw: DrawScope.() -> Unit) {
    val w = min(size.width, size.height * OPEN)
    val h = w / OPEN
    inset((size.width - w) / 2, (size.height - h) / 2) {
        val round = CornerRadius(h * 0.06f)
        clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), round)) }) { draw() }
        drawRoundRect(Color.White.copy(alpha = 0.22f), cornerRadius = round, style = Stroke(1.dp.toPx()))
    }
}

/** Something with its own shading, at a place given in parts of the whole. */
private fun DrawScope.part(x: Float, y: Float, w: Float, h: Float, brush: Brush, round: Float = 0f) =
    inset(size.width * x, size.height * y, size.width * (1 - x - w), size.height * (1 - y - h)) { drawRoundRect(brush, cornerRadius = CornerRadius(size.height * round)) }

private fun DrawScope.words(color: Color, x: Float, y: Float, w: Float, h: Float = 0.022f) =
    drawRoundRect(color, Offset(size.width * x, size.height * y), Size(size.width * w, size.height * h), CornerRadius(size.height * h / 2))

/** iTunes: the metal with its display, the sources, and a cover beside its songs. */
@Composable
internal fun LibraryDrawing(dark: Boolean, art: Bitmap?, palette: List<Color>, modifier: Modifier) {
    val look = if (dark) DarkLook else ClassicLook
    val image = rememberArt(art)
    Canvas(modifier) {
        open {
            drawRect(look.paper)
            part(0f, 0f, 1f, 0.22f, look.metal)
            val dome = Brush.verticalGradient(look.dome)
            for ((i, r) in listOf(0.040f, 0.055f, 0.040f).withIndex()) part(0.055f + i * 0.085f - r / 2, 0.11f - r * OPEN / 2, r, r * OPEN, dome, 0.5f)
            part(0.33f, 0.045f, 0.38f, 0.13f, look.lcd, 0.12f)
            words(look.lcdInk, 0.43f, 0.080f, 0.18f)
            words(look.lcdSoft, 0.38f, 0.128f, 0.28f, 0.012f)
            drawRect(look.source, Offset(0f, size.height * 0.22f), Size(size.width * 0.24f, size.height * 0.69f))
            drawRect(look.accent, Offset(0f, size.height * 0.365f), Size(size.width * 0.24f, size.height * 0.068f))
            for (i in 0..6) words(if (i == 2) Color.White else look.inkSoft.copy(alpha = 0.70f), 0.035f, 0.265f + i * 0.0625f, listOf(0.10f, 0.13f, 0.15f, 0.11f, 0.14f, 0.09f, 0.12f)[i], 0.018f)
            for (i in 0..9) {
                val y = 0.22f + i * 0.069f
                if (i % 2 == 1) drawRect(look.stripe, Offset(size.width * 0.24f, size.height * y), Size(size.width * 0.76f, size.height * 0.069f))
                words(look.ink.copy(alpha = 0.80f), 0.47f, y + 0.026f, listOf(0.17f, 0.22f, 0.14f, 0.19f, 0.24f)[i % 5], 0.018f)
                words(look.inkSoft.copy(alpha = 0.60f), 0.78f, y + 0.026f, 0.13f, 0.018f)
            }
            art(image, Offset(size.width * 0.265f, size.height * 0.25f), Size(size.width * 0.17f, size.width * 0.17f), palette)
            drawLine(look.line, Offset(size.width * 0.24f, size.height * 0.22f), Offset(size.width * 0.24f, size.height * 0.91f), 1.dp.toPx())
            part(0f, 0.91f, 1f, 0.09f, look.foot)
        }
    }
}

/** The boombox: a display along the top, a speaker on each side, and the tape above its keys. */
@Composable
internal fun BoomboxDrawing(design: CassetteDesign, art: Bitmap?, palette: List<Color>, playing: Boolean, modifier: Modifier) {
    val body by animateColorAsState(design.body, tween(320), label = "body")
    val accent by animateColorAsState(design.accent, tween(320), label = "accent")
    val spin = rememberTurn(playing, 4.2f)
    val image = rememberArt(art)
    Canvas(modifier) {
        open {
            val w = size.width
            val h = size.height
            drawRect(Brush.verticalGradient(listOf(lerp(body, Color.White, 0.16f), body, lerp(body, Color.Black, 0.12f))))
            part(0.14f, 0.04f, 0.72f, 0.05f, Brush.verticalGradient(listOf(Color(0xFF0B0B0D), Color(0xFF3A3D42))), 0.5f)
            part(0.05f, 0.14f, 0.90f, 0.27f, Brush.verticalGradient(listOf(design.glass, lerp(design.glass, Color.White, 0.10f))), 0.14f)
            words(design.glassInk, 0.09f, 0.225f, 0.20f, 0.030f)
            words(design.glassInk.copy(alpha = 0.6f), 0.09f, 0.29f, 0.13f)
            for ((i, len) in listOf(0.34f, 0.40f, 0.29f).withIndex()) words(design.glassInk.copy(alpha = if (i == 1) 1f else 0.45f), 0.48f, 0.19f + i * 0.068f, len, 0.026f)
            for (x in listOf(0.205f, 0.795f)) {
                val c = Offset(w * x, h * 0.695f)
                val r = w * 0.155f
                drawCircle(Color.Black.copy(alpha = 0.30f), r * 1.05f, c + Offset(0f, 2.dp.toPx()))
                drawCircle(Brush.verticalGradient(listOf(Color(0xFFD9DCE0), Color(0xFF6B6F75)), c.y - r, c.y + r), r, c)
                drawCircle(Color(0xFF111214), r * 0.88f, c)
                drawCircle(Brush.radialGradient(listOf(Color(0xFF3A3C41), Color(0xFF1A1B1E)), c, r * 0.76f), r * 0.76f, c)
                for (k in 1..3) drawCircle(Color.Black.copy(alpha = 0.35f), r * (0.36f + k * 0.10f), c, style = Stroke(1f))
                drawCircle(Brush.radialGradient(listOf(Color(0xFF6E727A), Color(0xFF26282C)), c - Offset(r * 0.08f, r * 0.10f), r * 0.32f), r * 0.28f, c)
            }
            // The tape behind its door
            part(0.385f, 0.50f, 0.23f, 0.245f, Brush.verticalGradient(listOf(Color(0xFF111214), Color(0xFF1C1D20))), 0.08f)
            val o = Offset(w * 0.40f, h * 0.522f)
            val t = Size(w * 0.20f, h * 0.20f)
            drawRoundRect(design.shell, o, t, CornerRadius(h * 0.014f))
            drawRect(Color(0xFFF2EDE1), o + Offset(t.width * 0.07f, t.height * 0.10f), Size(t.width * 0.86f, t.height * 0.62f))
            drawRect(accent, o + Offset(t.width * 0.07f, t.height * 0.34f), Size(t.width * 0.86f, t.height * 0.32f))
            art(image, o + Offset(t.width * 0.10f, t.height * 0.13f), Size(t.height * 0.18f, t.height * 0.18f), palette)
            for (x in listOf(0.30f, 0.70f)) {
                val c = o + Offset(t.width * x, t.height * 0.50f)
                drawCircle(Color(0xFF17161A), t.height * 0.13f, c)
                rotate(spin(), c) { for (a in 0..2) rotate(a * 120f, c) { drawLine(Color(0xFFF2EDE1), c + Offset(0f, -t.height * 0.09f), c + Offset(0f, -t.height * 0.04f), t.height * 0.035f, StrokeCap.Round) } }
            }
            val key = Brush.verticalGradient(listOf(lerp(design.key, Color.White, 0.22f), design.key))
            for (i in 0..4) part(0.385f + i * 0.047f, 0.79f, 0.042f, 0.10f, key, 0.16f)
            drawCircle(accent, h * 0.013f, Offset(w * 0.453f, h * 0.84f))
        }
    }
}

/** The big player: the cover melting into its wallpaper, and the words beside it. */
@Composable
internal fun StageDrawing(gs: GlowSettings, art: Bitmap?, palette: List<Color>, modifier: Modifier) {
    val image = rememberArt(art)
    val colors = if (gs.backgroundMode == StageBackgroundMode.MOTION_WALLPAPER) gs.motionWallpaper.previewColors.map { it.composeColor } else palette
    val photo by produceState<ImageBitmap?>(null, gs.backgroundMode, gs.selectedCuratedWallpaperId, gs.customWallpaperUri) {
        val url = when (gs.backgroundMode) {
            StageBackgroundMode.CURATED_WALLPAPER -> WallpaperCatalog.all.firstOrNull { it.id == gs.selectedCuratedWallpaperId }?.thumbnailUrl
            StageBackgroundMode.CUSTOM_IMAGE -> gs.customWallpaperUri
            else -> null
        }
        value = url?.let { AuraImageCache.load(AuraApplication.instance, it) }?.asImageBitmap()
    }
    Canvas(modifier) {
        open {
            val w = size.width
            val h = size.height
            drawRect(Brush.linearGradient(listOf(lerp(colors.last(), Color.Black, 0.55f), lerp(colors.first(), Color.Black, 0.25f), lerp(colors[colors.size / 2], Color.Black, 0.60f))))
            photo?.let { p ->
                val k = kotlin.math.max(w / p.width, h / p.height)
                val part = IntSize((w / k).toInt(), (h / k).toInt())
                drawImage(p, IntOffset((p.width - part.width) / 2, (p.height - part.height) / 2), part, dstSize = IntSize(w.toInt(), h.toInt()))
                drawRect(Color.Black, alpha = 0.40f)
            }
            if (gs.backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION) drawIntoLayer {
                art(image, Offset(-h * 0.06f, 0f), Size(h, h), palette)
                drawRect(Brush.horizontalGradient(0.44f to Color.Black, 0.70f to Color.Transparent, endX = w), blendMode = BlendMode.DstIn)
            } else clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(w * 0.08f, h * 0.12f), Size(h * 0.46f, h * 0.46f)), CornerRadius(h * 0.05f))) }) {
                art(image, Offset(w * 0.08f, h * 0.12f), Size(h * 0.46f, h * 0.46f), palette)
            }
            part(0f, 0.5f, 0.6f, 0.5f, Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))))
            words(Color.White, 0.07f, 0.68f, 0.24f, 0.034f)
            words(Color.White.copy(alpha = 0.6f), 0.07f, 0.735f, 0.17f)
            words(Color.White.copy(alpha = 0.28f), 0.07f, 0.795f, 0.38f, 0.012f)
            words(Color.White, 0.07f, 0.795f, 0.15f, 0.012f)
            val y = h * 0.885f
            fun arrow(x: Float, way: Float, s: Float) = drawPath(Path().apply { moveTo(x - way * s * 0.8f, y - s); lineTo(x + way * s, y); lineTo(x - way * s * 0.8f, y + s); close() }, Color.White)
            arrow(w * 0.26f, 1f, h * 0.036f)
            for (way in listOf(-1f, 1f)) for (step in 0..1) arrow(w * 0.26f + way * (w * 0.095f + step * h * 0.030f), way, h * 0.018f)
            if (gs.showLyrics) for ((i, len) in listOf(0.30f, 0.24f, 0.33f, 0.27f, 0.20f).withIndex()) words(Color.White.copy(alpha = if (i == 2) 1f else 0.40f), 0.60f, 0.25f + i * 0.105f, len, 0.040f)
        }
    }
}

/** Draws on a layer of its own, so that parts of it can be faded out. */
private fun DrawScope.drawIntoLayer(draw: DrawScope.() -> Unit) {
    drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
    draw()
    drawContext.canvas.restore()
}

/** Degrees gone round, once in [seconds] while [on]. It stays where it got to, and costs nothing standing still. */
@Composable
private fun rememberTurn(on: Boolean, seconds: Float): () -> Float {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on) { if (on) paced { dt -> angle.floatValue = (angle.floatValue + dt * 360f / seconds) % 360f; true } }
    return { angle.floatValue }
}
