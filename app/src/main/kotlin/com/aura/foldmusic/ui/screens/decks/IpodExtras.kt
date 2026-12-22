package com.aura.foldmusic.ui.screens.decks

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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import kotlin.math.sign

/** One cover in Cover Flow. */
internal class FlowItem(val title: String, val subtitle: String, val artUrl: String?, val art: Bitmap?, val open: () -> Unit)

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
            var loaded by remember(item.artUrl) { mutableStateOf<ImageBitmap?>(null) }
            LaunchedEffect(item.artUrl) {
                if (item.art == null && item.artUrl != null) loaded = AuraImageCache.load(context, item.artUrl)?.asImageBitmap()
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
    val night = hour < 6 || hour >= 18 // the face goes dark in the evening
    val face = if (!theme.color) theme.paper.lighter(0.3f) else if (night) Color(0xFF17191D) else Color.White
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

/** The hidden game from the first iPod: turn the wheel to move the paddle. */
internal class BrickGame {
    var paddle by mutableFloatStateOf(0.5f)
    var ball by mutableStateOf(Offset(0.5f, 0.86f))
    var score by mutableIntStateOf(0)
    var lives by mutableIntStateOf(3)
    var running by mutableStateOf(false)
    val bricks = mutableStateListOf<Boolean>().apply { repeat(COLUMNS * ROWS) { add(true) } }
    private var speed = Offset(0.34f, -0.52f)

    val over: Boolean get() = lives == 0
    val cleared: Boolean get() = bricks.none { it }

    fun move(step: Int) { paddle = (paddle + step * 0.045f).coerceIn(PADDLE / 2, 1 - PADDLE / 2) }

    /** The centre button serves the ball, or starts again when the game is over. */
    fun serve() {
        if (running) return
        if (over || cleared) {
            for (i in bricks.indices) bricks[i] = true
            if (over) score = 0
            lives = 3
        }
        ball = Offset(paddle, PADDLE_Y - 0.03f)
        speed = Offset(if (paddle < 0.5f) 0.30f else -0.30f, -0.55f)
        running = true
    }

    /** Moves the ball; [onHit] is called with true for a brick, false for a wall or the paddle. */
    fun advance(seconds: Float, onHit: (Boolean) -> Unit) {
        if (!running) { ball = Offset(paddle, PADDLE_Y - 0.03f); return }
        val old = ball
        var p = ball + speed * seconds
        if (p.x < 0.02f || p.x > 0.98f) { speed = Offset(abs(speed.x) * if (p.x < 0.5f) 1 else -1, speed.y); p = Offset(p.x.coerceIn(0.02f, 0.98f), p.y); onHit(false) }
        if (p.y < 0.03f) { speed = Offset(speed.x, abs(speed.y)); p = Offset(p.x, 0.03f); onHit(false) }
        if (speed.y > 0 && old.y <= PADDLE_Y && p.y >= PADDLE_Y - 0.02f && abs(p.x - paddle) < PADDLE / 2 + 0.02f) {
            // Where it lands on the paddle decides the angle
            speed = Offset(((p.x - paddle) / (PADDLE / 2) * 0.62f).let { if (abs(it) < 0.08f) 0.08f * sign(speed.x) else it }, -abs(speed.y) - 0.004f)
            p = Offset(p.x, PADDLE_Y - 0.02f); onHit(false)
        }
        val row = ((p.y - TOP) / ROW_HEIGHT).let { if (it < 0) -1 else it.toInt() }
        val column = (p.x * COLUMNS).toInt().coerceIn(0, COLUMNS - 1)
        if (row in 0 until ROWS && bricks[row * COLUMNS + column]) {
            bricks[row * COLUMNS + column] = false
            speed = Offset(speed.x, -speed.y); score += (ROWS - row) * 5; onHit(true)
            if (cleared) running = false
        }
        if (p.y > 1f) { lives--; running = false }
        ball = p
    }

    companion object {
        const val COLUMNS = 10
        const val ROWS = 5
        const val TOP = 0.10f
        const val ROW_HEIGHT = 0.062f
        const val PADDLE = 0.19f
        const val PADDLE_Y = 0.92f
    }
}

@Composable
internal fun LcdBrick(theme: LcdTheme, game: BrickGame, onHit: (Boolean) -> Unit) {
    LaunchedEffect(game) {
        var last = 0L
        while (true) withFrameNanos { t ->
            if (last != 0L) game.advance(((t - last) / 1e9f).coerceAtMost(0.03f), onHit)
            last = t
        }
    }
    val colors = listOf(Color(0xFFD9453B), Color(0xFFEB8A2C), Color(0xFFE9C22E), Color(0xFF57AE3F), Color(0xFF3A86DB))
    Box(Modifier.fillMaxSize().background(if (theme.color) Brush.verticalGradient(listOf(Color(0xFF101318), Color(0xFF232A36))) else theme.background)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val gap = 1.dp.toPx()
            for (r in 0 until BrickGame.ROWS) for (c in 0 until BrickGame.COLUMNS) if (game.bricks[r * BrickGame.COLUMNS + c]) {
                val at = Offset(c * w / BrickGame.COLUMNS + gap, (BrickGame.TOP + r * BrickGame.ROW_HEIGHT) * h + gap)
                val s = Size(w / BrickGame.COLUMNS - gap * 2, BrickGame.ROW_HEIGHT * h - gap * 2)
                if (theme.color) {
                    drawRect(Brush.verticalGradient(listOf(colors[r].lighter(0.25f), colors[r].darker(0.12f)), at.y, at.y + s.height), at, s)
                } else drawRect(theme.ink.copy(alpha = 1f - r * 0.14f), at, s)
            }
            val fg = if (theme.color) Color(0xFFE9EDF3) else theme.ink
            drawRect(fg, Offset((game.paddle - BrickGame.PADDLE / 2) * w, BrickGame.PADDLE_Y * h), Size(BrickGame.PADDLE * w, 6.dp.toPx()))
            drawCircle(fg, 4.2.dp.toPx(), Offset(game.ball.x * w, game.ball.y * h))
        }
        val fg = if (theme.color) Color.White else theme.ink
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            LcdText("Score ${game.score}", fg, 13)
            LcdText("Lives ${game.lives}", fg, 13)
        }
        if (!game.running) LcdText(
            when { game.over -> "Game over. Press the center to play again"; game.cleared -> "All clear! Press the center"; else -> "Press the center, then turn the wheel" },
            fg, 15, Modifier.align(Alignment.Center).padding(top = 60.dp, start = 26.dp, end = 26.dp), maxLines = 2, align = TextAlign.Center
        )
    }
}
