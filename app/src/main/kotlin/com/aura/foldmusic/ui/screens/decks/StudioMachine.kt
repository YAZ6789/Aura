package com.aura.foldmusic.ui.screens.decks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.artSpot
import com.aura.foldmusic.ui.screens.SyncedLyricsView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val Desk = CassetteDesign.HIFI
private val Print = Color(0xFFE4DFD3)
private val Silver = Color(0xFFC9CDD2)

/** A reel-to-reel machine from a recording studio: two large reels, needles, and the words on a sheet of paper beside it. */
@Composable
internal fun StudioMachine(state: AuraUiState, controller: AuraController, tape: TapeTransport, onTapes: () -> Unit) {
    val colors = remember(state.albumPalette) { printed(state.albumPalette) }
    val counter = TapeGeometry.counter((state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f))
    val motion = tape.motion

    val panel: @Composable (Modifier) -> Unit = { m ->
        Row(m, Arrangement.spacedBy(12.dp)) {
            NeedleMeter("L", motion.levelLeft::floatValue, Modifier.weight(1f).fillMaxHeight())
            NeedleMeter("R", motion.levelRight::floatValue, Modifier.weight(1f).fillMaxHeight())
            Column(Modifier.width(118.dp).fillMaxHeight(), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                TapeCounter(Desk, counter, Modifier.fillMaxWidth().weight(1f))
                Text(
                    if (state.hasActiveTrack) "${formatPlaybackTime(state.currentTime)}  /  ${formatPlaybackTime(state.duration)}" else "No tape", Modifier.padding(top = 6.dp),
                    color = Print.copy(alpha = 0.82f), fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
    val keys: @Composable (Modifier) -> Unit = { TapeKeys(Desk, state, controller, tape, colors, it, onStyle = null, onEject = onTapes) }
    val knob = @Composable { VolumeKnob(state.volume, Silver, Print, Desk.glassInk, Modifier.width(76.dp), controller::updateVolume) { controller.haptics.faderDetent(state.glowSettings.hapticControls) } }
    val heart = @Composable { LikeButton(state, controller, Print, Silver) }
    val tapes = @Composable { TapesButton(Print, Silver, onTapes) }
    val switch = @Composable { MachineSwitch(state, controller, Desk.glassInk, Print) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val w = maxWidth
        val h = maxHeight
        val top = (cutout * 0.55f).coerceAtLeast(16.dp)
        val side = 22.dp
        val bottom = 40.dp
        Box(Modifier.fillMaxSize().drawWithCache {
            val metal = Brush.verticalGradient(listOf(Color(0xFF45484E), Color(0xFF2B2D31), Color(0xFF1B1C1F)))
            val fall = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.30f)), Offset(size.width * 0.3f, 0f), size.maxDimension)
            onDrawBehind { drawRect(metal); drawRect(DeckTexture.blasted, alpha = 0.85f); drawRect(fall) }
        })
        if (w > h * 1.05f) Row(Modifier.fillMaxSize().padding(start = side, end = side, top = top, bottom = bottom), Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(0.655f).fillMaxHeight(), Arrangement.spacedBy(14.dp)) {
                TapeTransportPlate(state, tape, colors, Modifier.fillMaxWidth().weight(1f))
                panel(Modifier.fillMaxWidth().height(104.dp))
                keys(Modifier.fillMaxWidth().height(80.dp))
            }
            Column(Modifier.weight(0.345f).fillMaxHeight(), Arrangement.spacedBy(16.dp)) {
                LyricSheet(state, controller, Modifier.fillMaxWidth().weight(1f))
                Row(Modifier.fillMaxWidth().height(72.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { knob(); heart(); tapes(); switch() }
            }
        } else Column(Modifier.fillMaxSize().padding(start = side, end = side, top = top, bottom = bottom), Arrangement.spacedBy(14.dp)) {
            TapeTransportPlate(state, tape, colors, Modifier.fillMaxWidth().height(min((w - side * 2) * 0.645f, h * 0.46f)))
            panel(Modifier.fillMaxWidth().height(100.dp))
            keys(Modifier.fillMaxWidth().height(80.dp))
            Row(Modifier.fillMaxWidth().weight(1f), Arrangement.spacedBy(20.dp)) {
                LyricSheet(state, controller, Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.width(188.dp).fillMaxHeight(), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) { knob(); tapes() }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) { heart(); switch() }
                }
            }
        }
    }
}

/** The brushed plate with the two reels, and the tape running from one to the other past the heads. */
@Composable
private fun TapeTransportPlate(state: AuraUiState, tape: TapeTransport, colors: List<Color>, modifier: Modifier) {
    val at by rememberUpdatedState((state.currentTime / max(1.0, state.duration)).toFloat().coerceIn(0f, 1f))
    val art = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val w = maxWidth
        val h = maxHeight
        val reel = min(w * 0.475f, h * 0.76f)
        // Hub places, in widths of the plate
        val y = (reel / 2 + h * 0.030f) / w
        val hubs = listOf(Offset(0.255f, y), Offset(0.745f, y))
        // How far out the tape reaches on each reel, from the full one to the empty one
        val left = { TapeGeometry.supply(at) / TapeGeometry.FULL * 0.43f }
        val right = { TapeGeometry.takeUp(at) / TapeGeometry.FULL * 0.43f }
        Box(
            Modifier.fillMaxSize().semantics { contentDescription = "Tape reels. Tap to play or pause, turn one to move through the song"; onClick { tape.playOrPause(); true } }
                .tapeGestures(hubs, reel / 2 / w, tape, mirrored = false, onTap = tape::playOrPause)
                .drawWithCache {
                    val pw = size.width
                    val ph = size.height
                    val r = CornerRadius(pw * 0.020f)
                    val plate = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), r)) }
                    val steel = Brush.verticalGradient(listOf(Color(0xFFE6E8EB), Color(0xFFC3C7CC), Color(0xFFA4A9B0)))
                    val sweep = Brush.linearGradient(0.12f to Color.Transparent, 0.34f to Color.White.copy(alpha = 0.34f), 0.52f to Color.Transparent, 0.74f to Color.White.copy(alpha = 0.16f), 0.92f to Color.Transparent, start = Offset.Zero, end = Offset(pw, ph))
                    val d = reel.toPx()
                    val l = hubs[0] * pw
                    val rr = hubs[1] * pw
                    val woundL = wound(l)
                    val woundR = wound(rr)
                    // The heads, with their cover
                    val run = ph * 0.925f
                    val block = Rect(pw * 0.355f, ph * 0.735f, pw * 0.645f, ph * 0.965f)
                    val cover = Brush.verticalGradient(listOf(Color(0xFF55585F), Color(0xFF26282C), Color(0xFF17181B)), block.top, block.bottom)
                    val name = measurer.measure("AURA", TextStyle(color = Color(0xFFF1EEE6), fontSize = (ph * 0.044f).toSp(), fontWeight = FontWeight.Black, letterSpacing = 3.sp))
                    val kind = measurer.measure("STUDIO RECORDER", TextStyle(color = Color(0xFFF1EEE6).copy(alpha = 0.70f), fontSize = (ph * 0.021f).toSp(), fontWeight = FontWeight.Bold, letterSpacing = 1.sp))
                    val roll = pw * 0.021f
                    val rollers = listOf(Offset(pw * 0.085f, run - roll), Offset(pw * 0.300f, run - roll), Offset(pw * 0.700f, run - roll), Offset(pw * 0.915f, run - roll))
                    val brown = Color(0xFF3A2820)
                    onDrawBehind {
                        softShadow(Offset.Zero, size, r.x, pw * 0.020f, 0.45f)
                        drawPath(plate, steel)
                        clipPath(plate) { drawRect(DeckTexture.brushed); drawRect(sweep) }
                        drawRoundRect(Color.White.copy(alpha = 0.80f), Offset(1f, 1f), Size(pw - 2f, ph - 2f), r, Stroke(pw * 0.0022f))
                        for (x in listOf(0.020f, 0.980f)) for (q in listOf(0.032f, 0.968f)) screw(Offset(pw * x, ph * q), pw * 0.0085f, x * 900 + q * 60)
                        // Packs of tape under the reels
                        roundShadow(l + Offset(0f, d * 0.030f), d * 0.49f, d * 0.045f)
                        roundShadow(rr + Offset(0f, d * 0.030f), d * 0.49f, d * 0.045f)
                        val lr = left() * d
                        val r2 = right() * d
                        // The tape comes down on the outside, runs past the heads and goes up again
                        val thick = pw * 0.0042f
                        drawLine(brown, l + Offset(-lr, 0f), rollers[0] + Offset(-roll, 0f), thick)
                        drawLine(brown, Offset(rollers[0].x, run), Offset(rollers[3].x, run), thick)
                        drawLine(brown, rollers[3] + Offset(roll, 0f), rr + Offset(r2, 0f), thick)
                        reelPack(l, lr, woundL)
                        reelPack(rr, r2, woundR)
                        for (c in rollers) roller(c, roll)
                        softShadow(block.topLeft, block.size, pw * 0.012f, pw * 0.012f, 0.42f)
                        drawRoundRect(cover, block.topLeft, block.size, CornerRadius(pw * 0.012f))
                        drawRoundRect(Color.White.copy(alpha = 0.28f), block.topLeft, block.size, CornerRadius(pw * 0.012f), Stroke(pw * 0.0016f))
                        // Three heads look out below the cover
                        for (i in -1..1) {
                            val s = Size(pw * 0.034f, ph * 0.070f)
                            val p = Offset(block.center.x + i * pw * 0.074f - s.width / 2, run - s.height * 0.72f)
                            drawRoundRect(Color(0xFF060607), p - Offset(pw * 0.006f, pw * 0.004f), Size(s.width + pw * 0.012f, s.height + pw * 0.004f), CornerRadius(pw * 0.006f))
                            drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF767B83), Color(0xFFF4F5F7), Color(0xFF8A8F97)), p.x, p.x + s.width), p, s, CornerRadius(pw * 0.006f))
                            drawLine(Color(0xFF2A2C30), Offset(p.x + s.width / 2, p.y + s.height * 0.25f), Offset(p.x + s.width / 2, p.y + s.height), pw * 0.0016f)
                        }
                        drawLine(brown, Offset(block.left, run), Offset(block.right, run), thick)
                        drawText(name, topLeft = Offset(block.center.x - name.size.width / 2, block.top + ph * 0.020f))
                        drawText(kind, topLeft = Offset(block.center.x - kind.size.width / 2, block.top + ph * 0.026f + name.size.height))
                    }
                }
        )
        val corner = { i: Int -> hubs[i].let { Modifier.offset(w * it.x - reel / 2, w * it.y - reel / 2).size(reel) } }
        Reel(art, colors, tape.motion.left, corner(0).then(Modifier.artSpot(InnerScreen.TAPE.name, round = true)))
        Reel(art, colors, tape.motion.right, corner(1))
    }
}

private fun DrawScope.reelPack(c: Offset, r: Float, layers: Brush) {
    drawCircle(Color(0xFF33231C), r, c)
    drawCircle(layers, r * 0.996f, c)
    for (i in 1..13) drawCircle(Color.Black.copy(alpha = if (i % 4 == 0) 0.24f else 0.11f), r * (1f - i * 0.042f), c, style = Stroke(r * 0.0045f))
    drawCircle(Color.White.copy(alpha = 0.18f), r * 0.995f, c, style = Stroke(r * 0.006f))
}

private fun DrawScope.roller(c: Offset, r: Float) {
    roundShadow(c + Offset(0f, r * 0.14f), r, r * 0.30f)
    drawCircle(Brush.sweepGradient(listOf(Color(0xFF7D828A), Color(0xFFF6F7F8), Color(0xFF8E939B), Color(0xFFE6E8EB), Color(0xFF7D828A)), c), r, c)
    drawCircle(Color(0xFF3A3D42), r * 0.40f, c)
    drawCircle(Color(0xFFB9BDC3), r * 0.24f, c)
}

/** An aluminium reel with three windows, and the cover on its hub. It is one picture that is turned; the light on it stays. */
@Composable
private fun Reel(art: ImageBitmap?, colors: List<Color>, turn: MutableFloatState, modifier: Modifier) {
    Box(modifier) {
        Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = -turn.floatValue }.drawWithCache {
            val center = size.center
            val r = size.minDimension / 2 * 0.985f
            val flange = Path().apply {
                fillType = PathFillType.EvenOdd
                addOval(Rect(center, r))
                for (i in 0..2) window(center, r * 0.455f, r * 0.865f, i * 120f - 90f + 14f, 92f, r * 0.055f)
            }
            val metal = Brush.linearGradient(listOf(Color(0xFFF2F3F5), Color(0xFFBFC3C9), Color(0xFFDDE0E3), Color(0xFFAEB3BA)), Offset.Zero, Offset(size.width, size.height))
            val hub = Path().apply { addOval(Rect(center, r * 0.335f)) }
            val print = Brush.linearGradient(colors, center - Offset(r * 0.33f, r * 0.33f), center + Offset(r * 0.33f, r * 0.33f))
            onDrawBehind {
                drawPath(flange, metal)
                drawPath(flange, Color.Black.copy(alpha = 0.34f), style = Stroke(r * 0.008f))
                drawCircle(Color.White.copy(alpha = 0.60f), r * 0.985f, style = Stroke(r * 0.010f))
                drawCircle(Color.Black.copy(alpha = 0.22f), r * 0.93f, style = Stroke(r * 0.006f))
                for (i in 0..2) screw(center + dir(i * 120f - 90f + 0f) * (r * 0.395f), r * 0.024f, i * 35f)
                // The cover, as a round label
                drawCircle(Color.Black.copy(alpha = 0.40f), r * 0.350f)
                clipPath(hub) {
                    if (art != null) {
                        val cut = min(art.width, art.height)
                        drawImage(
                            art, IntOffset((art.width - cut) / 2, (art.height - cut) / 2), IntSize(cut, cut),
                            IntOffset((center.x - r * 0.335f).toInt(), (center.y - r * 0.335f).toInt()), IntSize((r * 0.67f).toInt() + 1, (r * 0.67f).toInt() + 1), filterQuality = FilterQuality.High
                        )
                    } else drawRect(print)
                }
                drawCircle(Color.White.copy(alpha = 0.75f), r * 0.335f, style = Stroke(r * 0.009f))
            }
        })
        // What the light does on it doesn't turn along: two soft wedges, and the lock in the middle
        Box(Modifier.fillMaxSize().drawWithCache {
            val center = size.center
            val r = size.minDimension / 2 * 0.985f
            val shine = Brush.sweepGradient(
                0f to Color.Transparent, 0.10f to Color.White.copy(alpha = 0.26f), 0.20f to Color.Transparent, 0.50f to Color.Transparent,
                0.61f to Color.White.copy(alpha = 0.30f), 0.72f to Color.Transparent, 1f to Color.Transparent
            )
            val lock = Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFB6BAC1), Color(0xFF6E737B)), center - Offset(r * 0.03f, r * 0.04f), r * 0.12f)
            onDrawBehind {
                drawCircle(shine, r)
                roundShadow(center + Offset(0f, r * 0.014f), r * 0.085f, r * 0.035f)
                drawCircle(lock, r * 0.085f)
                for (i in 0..2) drawLine(Color(0xFF3A3D42), center, center + dir(i * 120f - 90f) * (r * 0.070f), r * 0.013f, StrokeCap.Round)
            }
        })
    }
}

private fun dir(degrees: Float) = (degrees * PI / 180).let { Offset(cos(it).toFloat(), sin(it).toFloat()) }

/** A window of a reel: part of a ring from [inner] to [outer], with rounded corners. */
private fun Path.window(c: Offset, inner: Float, outer: Float, from: Float, sweep: Float, round: Float) {
    fun deg(r: Float) = (round / r * 180 / PI).toFloat()
    fun at(r: Float, a: Float) = c + dir(a) * r
    val to = from + sweep
    val o = deg(outer)
    val i = deg(inner)
    at(outer, from + o).let { moveTo(it.x, it.y) }
    arcTo(Rect(c, outer), from + o, sweep - o * 2, false)
    fun corner(over: Offset, end: Offset) = quadraticTo(over.x, over.y, end.x, end.y)
    corner(at(outer, to), at(outer - round, to))
    at(inner + round, to).let { lineTo(it.x, it.y) }
    corner(at(inner, to), at(inner, to - i))
    arcTo(Rect(c, inner), to - i, -(sweep - i * 2), false)
    corner(at(inner, from), at(inner + round, from))
    at(outer - round, from).let { lineTo(it.x, it.y) }
    corner(at(outer, from), at(outer, from + o))
    close()
}

/** The words, written on a sheet that is stuck to the machine with two strips of tape. */
@Composable
private fun LyricSheet(state: AuraUiState, controller: AuraController, modifier: Modifier) {
    val pen = Color(0xFF1F2B4D)
    Column(modifier.drawWithCache {
        val w = size.width
        val h = size.height
        val paper = Brush.linearGradient(listOf(Color(0xFFFFFCF3), Color(0xFFF3ECDB)), Offset.Zero, Offset(w, h))
        val strip = Size(74.dp.toPx(), 22.dp.toPx())
        val line = 31.dp.toPx()
        onDrawBehind {
            softShadow(Offset(0f, 0f), size, 3.dp.toPx(), 13.dp.toPx(), 0.55f)
            drawRoundRect(paper, cornerRadius = CornerRadius(3.dp.toPx()))
            drawRect(DeckTexture.blasted, alpha = 0.30f)
            var y = 84.dp.toPx()
            while (y < h - 8.dp.toPx()) { drawLine(Color(0xFF8FA3B5).copy(alpha = 0.34f), Offset(0f, y), Offset(w, y), 1f); y += line }
            drawLine(Color(0xFFD9705F).copy(alpha = 0.55f), Offset(30.dp.toPx(), 0f), Offset(30.dp.toPx(), h), 1.4f)
            for ((x, turn) in listOf(w * 0.16f to -7f, w * 0.84f to 6f)) rotate(turn, Offset(x, 0f)) {
                drawRect(Color.Black.copy(alpha = 0.14f), Offset(x - strip.width / 2, -strip.height * 0.42f), strip)
                drawRect(Color(0xE6E9D9A6), Offset(x - strip.width / 2, -strip.height / 2), strip)
            }
        }
    }.padding(start = 38.dp, end = 14.dp, top = 22.dp, bottom = 10.dp)) {
        if (!state.hasActiveTrack) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { SheetStart(state, controller, pen) }; return@Column }
        Text(state.currentTrack?.title.orEmpty(), color = pen, fontFamily = Pen, fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(state.currentTrack?.artist.orEmpty(), color = pen.copy(alpha = 0.76f), fontFamily = Pen, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (state.glowSettings.showLyrics) SyncedLyricsView(state, controller, compactMode = true, Modifier.weight(1f).padding(top = 6.dp), pen, Pen)
        else for ((i, t) in state.upcomingTracks.take(6).withIndex()) Text("${i + 1}. ${t.title}", Modifier.padding(top = 9.dp), color = pen, fontFamily = Pen, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The empty sheet says how to begin. */
@Composable
private fun SheetStart(state: AuraUiState, controller: AuraController, pen: Color) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val ready = state.isNotificationAccessEnabled
    Text(if (ready) "Ready to play" else "No music yet", color = pen, fontFamily = Pen, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    Text(if (ready) "Or play a song in any app" else "Connect once, no login needed", color = pen.copy(alpha = 0.76f), fontFamily = Pen, fontSize = 17.sp, textAlign = TextAlign.Center)
    Text(
        if (ready) "Play Spotify" else "Connect Spotify", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(CircleShape).background(Color(0xFF1ED760)).clickable { controller.connectSpotify() }.padding(horizontal = 24.dp, vertical = 14.dp)
    )
}
