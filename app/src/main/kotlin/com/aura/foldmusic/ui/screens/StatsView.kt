package com.aura.foldmusic.ui.screens

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.HeardArtist
import com.aura.foldmusic.services.HeardMonth
import com.aura.foldmusic.services.HeardSong
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.CoverTile
import com.aura.foldmusic.ui.components.GlassCircleButton
import com.aura.foldmusic.ui.components.SongCover
import com.aura.foldmusic.ui.components.SongRow
import com.aura.foldmusic.ui.components.queueing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.YearMonth
import kotlin.math.min

private val Ink = Color(0xFFF6F2EA)
private val InkSoft = Color(0xFFBDB7AC)

internal fun HeardSong.asTrack() = Track(id = "heard:$title|$artist", title = title, artist = artist, album = "", duration = 0.0, remoteArtworkUrl = url)

/**
 * The front of the month's sleeve: the colors of its best song, and how long you listened set as large as it goes.
 * Drawn as a picture so it can stand on the shelf between the real ones.
 */
internal fun monthSleeve(month: HeardMonth, cover: Bitmap?, side: Int = 640): Bitmap {
    val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val s = side.toFloat()
    val fill = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    val soft = cover?.takeIf { !it.isRecycled }?.let { runCatching { softened(it) }.getOrNull() }
    if (soft != null) c.drawBitmap(soft, null, RectF(0f, 0f, s, s), fill)
    else c.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, s, s, 0xFFC5552F.toInt(), 0xFF40264F.toInt(), android.graphics.Shader.TileMode.CLAMP) })
    c.drawColor(0x66100C0A) // the words are always on something dark enough
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFBF6EC.toInt() }
    fun words(text: String, x: Float, base: Float, size: Float, weight: Int, wide: Float = s * 0.84f, alpha: Int = 255) {
        ink.typeface = Typeface.create(Typeface.SANS_SERIF, weight, false)
        ink.textSize = size
        ink.alpha = alpha
        val w = ink.measureText(text)
        if (w > wide) ink.textSize = size * wide / w
        c.drawText(text, x, base, ink)
    }
    val left = s * 0.08f
    val (number, word) = HeardMonth.big(month.seconds)
    words(month.name, left, s * 0.135f, s * 0.066f, 600)
    ink.letterSpacing = -0.05f
    words(number, left - s * 0.012f, s * 0.60f, s * 0.46f, 800)
    ink.letterSpacing = 0f
    words("$word of music", left, s * 0.71f, s * 0.066f, 600)
    // One line for every day
    val days = YearMonth.parse(month.id).lengthOfMonth()
    val most = (month.days.values.maxOrNull() ?: 0.0).coerceAtLeast(600.0)
    val step = s * 0.84f / days
    for (d in 1..days) {
        val h = ((month.days[d] ?: 0.0) / most).toFloat() * s * 0.13f
        ink.alpha = if (h > 0f) 235 else 90
        c.drawRect(left + (d - 1) * step, s * 0.92f - maxOf(h, s * 0.004f), left + (d - 1) * step + step * 0.58f, s * 0.92f, ink)
    }
    return out
}

/** The same picture, kept up to date without redrawing it all the time. */
@Composable
internal fun rememberMonthSleeve(month: HeardMonth, controller: AuraController, blank: Boolean = false): Bitmap? {
    val best = month.topSongs(1).firstOrNull()
    val art by produceState<Bitmap?>(null, month.id, (month.seconds / 60).toInt(), best?.title) {
        if (month.isEmpty && !blank) { value = null; return@produceState }
        val cover = best?.let { controller.details.findCover(it.asTrack()) }
        value = withContext(Dispatchers.Default) { monthSleeve(month, cover) }
    }
    return art
}

/** A month of listening as an open record: the sleeve on the left, what was on it on the right. */
@Composable
fun StatsView(state: AuraUiState, controller: AuraController) {
    val ids by controller.stats.ids.collectAsState()
    val current by controller.stats.month.collectAsState()
    var at by remember { mutableIntStateOf(0) }
    val id = ids.getOrNull(at) ?: current.id
    val month by produceState(current, id, current) { value = if (id == current.id) current else controller.stats.load(id) }
    val haptics = state.glowSettings.hapticControls
    fun click() = controller.haptics.mechanicalClick(haptics)
    val close = { click(); controller.showStats(false) }
    BackHandler(onBack = close)
    val front = rememberMonthSleeve(month, controller, blank = true)

    Box(Modifier.fillMaxSize().background(Color(0xFF0D0C0B)).pointerInput(Unit) { detectTapGestures { } }) {
        Crossfade(front, animationSpec = tween(600), label = "room") { f ->
            if (f != null) Image(remember(f) { softened(f).asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.42f)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x990D0C0B), Color(0xCC0D0C0B)))))

        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            val wide = maxWidth > maxHeight
            val sleeve = @Composable { side: Dp ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MonthRecord(front, side)
                    Row(Modifier.padding(top = 22.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        if (ids.size > 1) GlassCircleButton(AuraIcons.Back.vector, "Earlier month", 48.dp, 20.dp, tint = if (at < ids.lastIndex) Color.White else Color.White.copy(alpha = 0.35f), onClick = { if (at < ids.lastIndex) { controller.haptics.faderDetent(haptics); at++ } })
                        if (month.topSongs(1).isNotEmpty()) Text(
                            "Play these songs", Modifier.clip(CircleShape).background(Ink).clickable { click(); controller.showStats(false); controller.playMonth(month) }.padding(horizontal = 24.dp, vertical = 14.dp),
                            color = Color(0xFF14120F), fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                        )
                        if (ids.size > 1) GlassCircleButton(AuraIcons.Chevron.vector, "Later month", 48.dp, 20.dp, tint = if (at > 0) Color.White else Color.White.copy(alpha = 0.35f), onClick = { if (at > 0) { controller.haptics.faderDetent(haptics); at-- } })
                    }
                }
            }
            val list = @Composable { modifier: Modifier ->
                LazyColumn(modifier.softEnd(0.93f), contentPadding = PaddingValues(top = 26.dp, bottom = 40.dp)) {
                    if (month.isEmpty) item {
                        Text("Nothing here yet. Aura counts what you listen to from now on, and only on this phone.", Modifier.padding(start = 6.dp, end = 6.dp, top = if (wide) 150.dp else 6.dp), color = InkSoft, fontSize = 17.sp, lineHeight = 24.sp)
                    } else {
                        item { Head("Artists") }
                        item {
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.spacedBy(8.dp)) {
                                val top = month.topArtists(4)
                                top.forEach { a -> ArtistFace(a, controller, Modifier.weight(1f)) }
                                repeat(4 - top.size) { Box(Modifier.weight(1f)) }
                            }
                        }
                        item { Head("Songs") }
                        itemsIndexed(month.topSongs(20), key = { _, s -> "${s.title}|${s.artist}" }) { i, s ->
                            val song = remember(s.title, s.artist) { s.asTrack() }
                            SongRow(
                                s.title, s.artist, { click(); controller.showStats(false); controller.playByName(s.title, s.artist) }, onHold = controller.queueing(song),
                                cover = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("${i + 1}", Modifier.width(32.dp), color = InkSoft, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                        SongCover(controller, song, 52.dp)
                                    }
                                },
                                end = {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(HeardMonth.words(s.seconds), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                        Text(if (s.plays == 1) "once" else "${s.plays} times", color = InkSoft, fontSize = 14.sp)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            if (wide) Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(0.5f).fillMaxHeight(), contentAlignment = Alignment.Center) { sleeve(min(this@BoxWithConstraints.maxWidth.value * 0.355f, this@BoxWithConstraints.maxHeight.value * 0.62f).dp) }
                list(Modifier.weight(0.5f).fillMaxHeight().padding(start = 10.dp, end = 76.dp))
            } else Column(Modifier.fillMaxSize().padding(top = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                sleeve((this@BoxWithConstraints.maxHeight.value * 0.36f).dp)
                list(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp))
            }
            GlassCircleButton(AuraIcons.Close.vector, "Close", 48.dp, 20.dp, onClick = close, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp))
        }
    }
}

@Composable
private fun Head(text: String) = Text(text, Modifier.padding(start = 6.dp, top = 10.dp, bottom = 4.dp), color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)

/** The sleeve with its record a hand's width out. */
@Composable
private fun MonthRecord(front: Bitmap?, side: Dp) = Box(Modifier.width(side * 1.16f)) {
    PulledRecord(Sleeve("month", "", "", art = front), side * 0.97f, Modifier.offset(x = side * 0.19f, y = side * 0.015f))
    Box(Modifier.size(side).shadow(22.dp, RoundedCornerShape(5.dp)).clip(RoundedCornerShape(5.dp)).background(Color(0xFF2A2420))) {
        Crossfade(front, animationSpec = tween(420), label = "front") { f -> if (f != null) Image(remember(f) { f.asImageBitmap() }, null, Modifier.fillMaxSize()) }
    }
}

@Composable
private fun ArtistFace(a: HeardArtist, controller: AuraController, modifier: Modifier) {
    val context = LocalContext.current
    var face by remember(a.name) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(a.name) {
        face = controller.spotify.findArtist(a.name)?.artworkUrl?.let { AuraImageCache.load(context, it) } ?: controller.details.findCover(a.best.asTrack())
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        CoverTile(face, a.name, 76.dp, corner = 38.dp)
        Text(a.name, Modifier.padding(top = 8.dp), color = Ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(HeardMonth.words(a.seconds), color = InkSoft, fontSize = 14.sp, maxLines = 1)
    }
}
