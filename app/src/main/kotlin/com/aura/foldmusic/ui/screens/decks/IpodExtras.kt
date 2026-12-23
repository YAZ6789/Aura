package com.aura.foldmusic.ui.screens.decks

import androidx.compose.ui.geometry.Size
import com.aura.foldmusic.services.HeardMonth
import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.aura.foldmusic.ui.components.AuraImageCache
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** One cover in Cover Flow. */
internal class FlowItem(val title: String, val subtitle: String, val artUrl: String?, val art: Bitmap?, val find: (suspend () -> Bitmap?)? = null, val open: () -> Unit)

@Composable
internal fun LcdCoverFlow(theme: LcdTheme, items: List<FlowItem>, selected: Int, palette: List<Color>, onTap: (Int) -> Unit) {
    val at by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.92f, stiffness = 170f), label = "flow")
    val context = LocalContext.current
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF050506), Color(0xFF1B1D21)))).clipToBounds()) {
        val cover = if (theme.tall) 158.dp else 128.dp
        val top = if (theme.tall) 40.dp else 16.dp
        val middle = maxWidth / 2 - cover / 2
        val first = (at.toInt() - 4).coerceAtLeast(0)
        val last = (at.toInt() + 5).coerceAtMost(items.lastIndex)
        for (i in first..last) {
            val item = items[i]
            var loaded by remember(item.artUrl, item.title) { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(item.artUrl, item.title) {
                if (item.art == null) loaded = (item.artUrl?.let { AuraImageCache.load(context, it) } ?: item.find?.invoke())?.asImageBitmap()
            }
            val image = remember(item.art) { item.art?.takeIf { !it.isRecycled }?.asImageBitmap() } ?: loaded
            val away = i - at
            val turn = away.coerceIn(-1f, 1f)
            val x = turn * (if (theme.tall) 92f else 78f) + (away - turn) * 30f
            Column(
                Modifier
                    .zIndex(20f - abs(away))
                    .offset(x = middle + x.dp, y = top)
                    .graphicsLayer {
                        rotationY = -turn * 64f
                        cameraDistance = 7f * density
                        val s = 1f - abs(turn) * 0.16f
                        scaleX = s; scaleY = s
                    }
                    .clickable(remember { MutableInteractionSource() }, null) { onTap(i) }
            ) {
                LcdArt(image, palette, cover, theme)
                Box(Modifier.size(cover, 34.dp).clipToBounds()) {
                    LcdArt(image, palette, cover, theme, Modifier.graphicsLayer { scaleY = -1f; alpha = 0.26f })
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF111215)))))
                }
            }
        }
        items.getOrNull(selected)?.let { item ->
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().zIndex(30f).padding(horizontal = 20.dp, vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                LcdText(item.title, Color.White, 15, align = TextAlign.Center)
                LcdText(item.subtitle, Color(0xFFB4BAC3), 13, weight = FontWeight.Medium, align = TextAlign.Center)
            }
        }
    }
}

@Composable
internal fun LcdClock(theme: LcdTheme) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000 - now % 1000) } }
    val time = remember(now) { Calendar.getInstance().apply { timeInMillis = now } }
    val hour = time.get(Calendar.HOUR_OF_DAY)
    val night = theme.dark || hour < 6 || hour >= 18 // the face goes dark in the evening
    val face = if (!theme.color) theme.paper.lighter(if (theme.dark) 0.06f else 0.3f) else if (night) Color(0xFF17191D) else Color.White
    val hand = if (!theme.color) theme.ink else if (night) Color.White else Color(0xFF16191E)
    val context = LocalContext.current
    val dial = @Composable {
        Canvas(Modifier.size(136.dp)) {
            val r = size.minDimension / 2
            fun point(turns: Double, length: Float) = center + Offset(sin(turns * 2 * PI).toFloat(), -cos(turns * 2 * PI).toFloat()) * (r * length)
            drawCircle(if (theme.color) Color(0xFF8D98A6) else theme.ink, r)
            drawCircle(face, r * 0.955f)
            for (i in 0 until 60) {
                val big = i % 5 == 0
                drawLine(hand.copy(alpha = if (big) 1f else 0.45f), point(i / 60.0, if (big) 0.80f else 0.86f), point(i / 60.0, 0.90f), r * if (big) 0.040f else 0.014f)
            }
            val s = time.get(Calendar.SECOND)
            val m = time.get(Calendar.MINUTE) + s / 60.0
            val h = hour % 12 + m / 60.0
            drawLine(hand, point(h / 12 + 0.5, 0.12f), point(h / 12, 0.50f), r * 0.085f, StrokeCap.Butt)
            drawLine(hand, point(m / 60 + 0.5, 0.12f), point(m / 60, 0.78f), r * 0.060f, StrokeCap.Butt)
            val red = if (theme.color) Color(0xFFD8322A) else theme.ink
            drawLine(red, point(s / 60.0 + 0.5, 0.20f), point(s / 60.0, 0.82f), r * 0.020f)
            drawCircle(red, r * 0.050f)
        }
    }
    val words = @Composable {
        LcdText(DateFormat.getTimeFormat(context).format(Date(now)), theme.ink, 26)
        Spacer(Modifier.height(4.dp))
        LcdText(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEE"), now).toString(), theme.ink, 15)
        LcdText(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMMd"), now).toString(), theme.inkSoft, 15, weight = FontWeight.Medium)
    }
    if (theme.tall) Column(Modifier.fillMaxSize().background(theme.background), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        dial()
        Column(horizontalAlignment = Alignment.CenterHorizontally) { words() }
    }
    else Row(Modifier.fillMaxSize().background(theme.background).padding(horizontal = 18.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) {
        dial()
        Column(Modifier.weight(1f)) { words() }
    }
}

/** A month of listening: how long, on which days, and to whom. */
@Composable
internal fun LcdListening(theme: LcdTheme, month: HeardMonth, more: Boolean, onTap: () -> Unit) {
    if (month.isEmpty) {
        LcdMessage(theme, month.name, "Aura counts what you listen to from now on. Come back after a few songs.", "Press MENU to go back")
        return
    }
    val (number, word) = HeardMonth.big(month.seconds)
    val sum = @Composable { modifier: Modifier ->
        Column(modifier) {
            LcdText(month.name, theme.inkSoft, 14)
            LcdText(number, theme.ink, 58, Modifier.padding(top = 1.dp))
            LcdText(word, theme.ink, 17)
            DayBars(month, theme.mark, theme.ink.copy(alpha = 0.16f), Modifier.padding(top = 9.dp).fillMaxWidth().height(if (theme.tall) 34.dp else 46.dp))
        }
    }
    val who = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LcdText("Top artists", theme.inkSoft, 14)
            month.topArtists(if (theme.tall) 2 else 4).forEach { a ->
                Column {
                    LcdText(a.name, theme.ink, 15)
                    LcdText(HeardMonth.words(a.seconds), theme.inkSoft, 12, weight = FontWeight.Medium)
                }
            }
        }
    }
    Box(Modifier.fillMaxSize().background(theme.background).clickable(remember { MutableInteractionSource() }, null, onClick = onTap)) {
        if (theme.tall) Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp)) { sum(Modifier.fillMaxWidth()); who(Modifier.fillMaxWidth()) }
        else Row(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 9.dp), Arrangement.spacedBy(18.dp)) { sum(Modifier.weight(1f)); who(Modifier.weight(1f)) }
        LcdText(if (more) "Center: songs. Wheel: months" else "Center: your top songs", theme.inkSoft, 12, Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp), weight = FontWeight.Medium)
    }
}

/** One little bar for every day of the month. */
@Composable
internal fun DayBars(month: HeardMonth, on: Color, off: Color, modifier: Modifier) {
    val days = remember(month.id) { java.time.YearMonth.parse(month.id).lengthOfMonth() }
    Canvas(modifier) {
        val most = (month.days.values.maxOrNull() ?: 0.0).coerceAtLeast(600.0)
        val step = size.width / days
        val w = step * 0.62f
        for (d in 1..days) {
            val h = ((month.days[d] ?: 0.0) / most).toFloat() * size.height
            val x = (d - 1) * step
            drawRect(off, Offset(x, size.height - 1.5.dp.toPx()), Size(w, 1.5.dp.toPx()))
            if (h > 0f) h.coerceAtLeast(2.dp.toPx()).let { drawRect(on, Offset(x, size.height - it), Size(w, it)) }
        }
    }
}
