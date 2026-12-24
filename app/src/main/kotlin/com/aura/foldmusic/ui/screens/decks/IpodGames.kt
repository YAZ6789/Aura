package com.aura.foldmusic.ui.screens.decks

import com.aura.foldmusic.ui.components.LocalSeen
import android.graphics.Bitmap
import com.aura.foldmusic.services.LyricsService
import com.aura.foldmusic.services.LibraryTrack
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.ui.components.AuraImageCache
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/** What the hand should feel, and the ear hear, as something happens in a game. */
/** What the hand feels: a notch of your own movement, its end, then what happens in the game, light to strong. */
internal enum class Feel { MOVE, EDGE, TICK, BOUNCE, HIT, GOOD, BAD }

internal enum class Stage { READY, PLAYING, PAUSED, OVER }

/** The games in Extras. They stay in memory, so leaving one only pauses it. */
internal object IpodGames {
    val brick = BrickGame()
    val blocks = BlocksGame()
    val snake = SnakeGame()
    val tower = TowerGame()
    val quiz = QuizGame("Song Quiz", "songs")
    val albums = QuizGame("Album Quiz", "albums", key = "Cover Quiz")

    fun of(screen: IpodScreen): IpodGame? = when (screen) {
        IpodScreen.BRICK -> brick
        IpodScreen.BLOCKS -> blocks
        IpodScreen.SNAKE -> snake
        IpodScreen.TOWER -> tower
        IpodScreen.QUIZ -> quiz
        IpodScreen.ALBUM_QUIZ -> albums
        else -> null
    }

    /** Where the best scores are kept, by the name of the game. */
    const val SCORES = "aura_ipod_games"
    private fun prefs(context: Context) = context.getSharedPreferences(SCORES, Context.MODE_PRIVATE)
    fun best(context: Context, game: IpodGame) = prefs(context).getInt(game.key, 0)
    fun keep(context: Context, game: IpodGame) {
        if (game.score > best(context, game)) prefs(context).edit().putInt(game.key, game.score).apply()
    }
}

/**
 * One game. Boards are 1 wide and [tall] high, so speeds feel the same on every iPod. The wheel reports where the finger
 * is ([steer]) rather than how far it turned: things on the screen go where the finger goes, on any part of the ring.
 */
internal abstract class IpodGame(val title: String, val how: String) {
    /** The name its best score is kept under. */
    open val key: String = title
    var score by mutableIntStateOf(0)
    var stage by mutableStateOf(Stage.READY)
        protected set
    var note by mutableStateOf("")
        protected set
    var frame by mutableIntStateOf(0)
        private set
    var tall = 0.62f
    var feel: (Feel) -> Unit = {}

    /** True when touching the ring anywhere is a move, so its buttons rest while playing. */
    open val ownsRing: Boolean get() = false
    /** False while there is nothing to play with yet. */
    protected open val canStart: Boolean get() = true

    protected abstract fun begin()
    protected abstract fun center()
    protected abstract fun run(seconds: Float)
    abstract fun DrawScope.paint(look: GameLook)

    /** [at] is the finger on the wheel, -1..1 both ways; [moved] is how far it came since last time; [turned] in degrees. */
    open fun steer(at: Offset, moved: Offset, turned: Float) = Unit
    /** A finger on the screen itself, 0..1 both ways. */
    open fun touch(at: Offset) = Unit
    open fun skip(direction: Int): Boolean = false
    open fun drop(): Boolean = false

    fun press() {
        when (stage) {
            Stage.READY, Stage.OVER -> if (canStart) { score = 0; stage = Stage.PLAYING; begin() }
            Stage.PAUSED -> stage = Stage.PLAYING
            Stage.PLAYING -> center()
        }
    }

    fun pause() { if (stage == Stage.PLAYING) stage = Stage.PAUSED }

    protected fun lose() { stage = Stage.OVER; feel(Feel.BAD) }

    fun advance(seconds: Float) {
        if (stage == Stage.PLAYING) run(seconds)
        frame++
    }
}

/** Colors of a game on this iPod: bright on a color screen, shades of ink on a one-color one. */
internal class GameLook(val theme: LcdTheme) {
    val color = theme.color
    val fg = if (color) Color(0xFFE9EDF3) else theme.ink
    val faint = fg.copy(alpha = if (color) 0.10f else 0.13f)
    private val paints = listOf(Color(0xFFE5524A), Color(0xFFF2963A), Color(0xFFEFCB3C), Color(0xFF5DBB4B), Color(0xFF3FA6E8), Color(0xFF6C7BEA), Color(0xFFB76BE0))
    fun paint(i: Int): Color = paints[Math.floorMod(i, paints.size)].let { if (color) it else theme.ink.copy(alpha = 0.95f - Math.floorMod(i, 4) * 0.17f) }

    fun DrawScope.block(i: Int, at: Offset, size: Size, round: Float = 0.16f) {
        val r = CornerRadius(min(size.width, size.height) * round)
        val c = paint(i)
        if (color) translate(top = at.y) { drawRoundRect(shade(c, size.height), Offset(at.x, 0f), size, r) }
        else drawRoundRect(c, at, size, r)
    }

    private val shades = HashMap<Pair<Color, Float>, Brush>()
    private fun shade(c: Color, height: Float) = shades.getOrPut(c to height) { Brush.verticalGradient(listOf(c.lighter(0.28f), c, c.darker(0.16f)), 0f, height) }
}

/** The first iPod's own game: keep the ball in the air and clear the wall. */
internal class BrickGame : IpodGame("Brick", "The paddle follows your finger") {
    var paddle by mutableFloatStateOf(0.5f)
        private set
    private var target = 0.5f
    var ball = Offset(0.5f, 0.5f)
        private set
    private var way = Offset(0.4f, -0.9f)
    private var hits = 0
    private var level = 1
    private var lives = 3
    private var serving = false
    private val rows get() = min(4 + level, 7)
    private var wall = BooleanArray(0)

    val paddleWidth get() = (0.25f - level * 0.01f).coerceAtLeast(0.17f)
    private val paddleY get() = tall - 0.040f
    private val speed get() = (0.40f + level * 0.035f).coerceAtMost(0.66f) * (1f + min(hits, 25) * 0.010f)

    override fun begin() { level = 1; lives = 3; build(); serve() }

    private fun build() { wall = BooleanArray(rows * COLUMNS) { true }; hits = 0 }

    private fun serve() {
        serving = false
        ball = Offset(paddle, paddleY - RADIUS)
        way = Offset(if (paddle < 0.5f) 0.42f else -0.42f, -0.91f)
        tell()
    }

    private fun tell() { note = if (serving) "Press the center" else "Level $level   ${"●".repeat(lives)}" }

    override fun center() { if (serving) serve() }

    override fun steer(at: Offset, moved: Offset, turned: Float) { aim(0.5f + at.x / 1.24f) }
    override fun touch(at: Offset) = aim(at.x)
    private var notch = 0
    private fun aim(x: Float) {
        val before = target
        target = x.coerceIn(paddleWidth / 2, 1 - paddleWidth / 2)
        if (target == before) return
        // The paddle runs over small notches, so you feel how far it went without looking
        val now = floor(target / NOTCH).toInt()
        if (target != x) feel(Feel.EDGE) else if (now != notch) feel(Feel.MOVE)
        notch = now
    }

    override fun run(seconds: Float) {
        // Quick enough to feel attached to the finger, smooth enough to hide its trembling
        paddle += (target - paddle) * (1 - exp(-seconds / 0.026f))
        if (serving) { ball = Offset(paddle, paddleY - RADIUS); return }
        val way0 = speed * seconds
        val steps = ceil(way0 / 0.006f).toInt().coerceIn(1, 12)
        repeat(steps) { if (!serving && stage == Stage.PLAYING) hop(way0 / steps) }
    }

    private fun hop(far: Float) {
        var p = ball + way * far
        if (p.x < RADIUS || p.x > 1 - RADIUS) { way = Offset(abs(way.x) * if (p.x < 0.5f) 1 else -1, way.y); p = Offset(p.x.coerceIn(RADIUS, 1 - RADIUS), p.y); feel(Feel.TICK) }
        if (p.y < RADIUS) { way = Offset(way.x, abs(way.y)); p = Offset(p.x, RADIUS); feel(Feel.TICK) }
        if (way.y > 0 && p.y >= paddleY - RADIUS && p.y < paddleY + 0.030f && abs(p.x - paddle) < paddleWidth / 2 + RADIUS + 0.010f) {
            // Where it lands on the paddle decides the angle: straight up from the middle, flatter towards the ends
            val lean = ((p.x - paddle) / (paddleWidth / 2)).coerceIn(-1f, 1f) * 56f
            val a = (if (abs(lean) < 6f) 6f * sign(if (lean == 0f) way.x else lean) else lean) * PI.toFloat() / 180
            way = Offset(sin(a), -cos(a))
            p = Offset(p.x, paddleY - RADIUS); hits++; feel(Feel.BOUNCE)
        }
        val row = ((p.y - TOP) / ROW).let { if (it < 0) -1 else it.toInt() }
        val column = (p.x * COLUMNS).toInt().coerceIn(0, COLUMNS - 1)
        if (row in 0 until rows && wall[row * COLUMNS + column]) {
            wall[row * COLUMNS + column] = false
            // It bounces off the side it came through
            val before = (ball.x * COLUMNS).toInt().coerceIn(0, COLUMNS - 1)
            way = if (before != column) Offset(-way.x, way.y) else Offset(way.x, -way.y)
            p = ball
            score += (rows - row) * 5; feel(Feel.HIT)
            if (wall.none { it }) { level++; build(); serving = true; feel(Feel.GOOD); tell() }
        }
        if (p.y > tall + 0.03f) {
            if (--lives == 0) { tell(); lose() } else { serving = true; feel(Feel.BAD); tell() }
        }
        ball = p
    }

    override fun DrawScope.paint(look: GameLook) {
        val w = size.width
        val gap = w * 0.004f
        for (i in wall.indices) if (wall[i]) with(look) {
            block(i / COLUMNS, Offset(i % COLUMNS * w / COLUMNS + gap, (TOP + i / COLUMNS * ROW) * w + gap), Size(w / COLUMNS - gap * 2, ROW * w - gap * 2), 0.18f)
        }
        drawRoundRect(look.fg, Offset((paddle - paddleWidth / 2) * w, paddleY * w), Size(paddleWidth * w, 0.019f * w), CornerRadius(0.0095f * w))
        val at = if (stage == Stage.READY) Offset(paddle, paddleY - RADIUS) else ball
        drawCircle(look.fg, RADIUS * w, at * w)
    }

    companion object {
        const val COLUMNS = 10
        const val NOTCH = 0.04f
        const val TOP = 0.045f
        const val ROW = 0.042f
        const val RADIUS = 0.0145f
    }
}

/** Falling shapes: slide them with the wheel, turn them with the center, drop them with play. */
internal class BlocksGame : IpodGame("Blocks", "Slide to move, center to turn, play to drop") {
    private val board = IntArray(W * H) { -1 }
    private var shape = 0
    private var cells = emptyList<Pair<Int, Int>>()
    private var x = 0
    private var y = 0
    private var next = 0
    private val bag = ArrayDeque<Int>()
    private var wait = 0f
    private var slide = 0f
    private var lines = 0
    private val level get() = 1 + lines / 8
    private val pace get() = (0.78f * Math.pow(0.84, (level - 1).toDouble()).toFloat()).coerceAtLeast(0.09f)

    private fun draw(): Int { if (bag.isEmpty()) bag += (0..6).shuffled(); return bag.removeFirst() }

    override fun begin() { board.fill(-1); lines = 0; bag.clear(); next = draw(); bring() }

    private fun bring() {
        shape = next; next = draw()
        cells = SHAPES[shape]; x = 3; y = 0; wait = 0f; slide = 0f
        note = "Level $level"
        if (!fits(cells, x, y)) lose()
    }

    private fun fits(c: List<Pair<Int, Int>>, atX: Int, atY: Int) = c.all { (cx, cy) ->
        val px = atX + cx
        val py = atY + cy
        px in 0 until W && py < H && (py < 0 || board[py * W + px] < 0)
    }

    private fun side(d: Int) { if (fits(cells, x + d, y)) { x += d; feel(Feel.MOVE) } else feel(Feel.EDGE) }

    override fun steer(at: Offset, moved: Offset, turned: Float) {
        if (stage != Stage.PLAYING) return
        slide += moved.x
        while (abs(slide) >= NOTCH) { val d = if (slide > 0) 1 else -1; slide -= d * NOTCH; side(d) }
    }

    override fun skip(direction: Int): Boolean { side(direction); return true }

    override fun center() {
        val box = if (shape == 0) 3 else 2
        if (shape == 1) return // a square looks the same all around
        val turned = cells.map { (cx, cy) -> box - cy to cx }
        for ((dx, dy) in listOf(0 to 0, 1 to 0, -1 to 0, 2 to 0, -2 to 0, 0 to -1)) if (fits(turned, x + dx, y + dy)) {
            cells = turned; x += dx; y += dy; feel(Feel.HIT); return
        }
    }

    private fun floor(): Int { var f = y; while (fits(cells, x, f + 1)) f++; return f }

    override fun drop(): Boolean { score += (floor() - y); y = floor(); land(); return true }

    private fun land() {
        cells.forEach { (cx, cy) -> if (y + cy >= 0) board[(y + cy) * W + x + cx] = shape }
        val full = (0 until H).filter { r -> (0 until W).all { board[r * W + it] >= 0 } }
        for (r in full) {
            for (i in r * W + W - 1 downTo W) board[i] = board[i - W]
            for (i in 0 until W) board[i] = -1
        }
        if (full.isNotEmpty()) { score += listOf(0, 100, 300, 500, 800)[full.size] * level; lines += full.size; feel(Feel.GOOD) } else feel(Feel.HIT)
        bring()
    }

    override fun run(seconds: Float) {
        wait += seconds
        val resting = !fits(cells, x, y + 1)
        if (wait < if (resting) maxOf(pace, 0.42f) else pace) return
        wait = 0f
        if (resting) land() else y++
    }

    override fun DrawScope.paint(look: GameLook) {
        val c = min(size.height / (H + 0.4f), size.width * 0.68f / W)
        val left = if (tall > 1f) size.width * 0.04f else (size.width - c * W) / 2
        val top = (size.height - c * H) / 2
        fun cell(i: Int, cx: Int, cy: Int) = with(look) { block(i, Offset(left + cx * c + c * 0.04f, top + cy * c + c * 0.04f), Size(c * 0.92f, c * 0.92f), 0.20f) }
        drawRect(look.faint, Offset(left, top), Size(c * W, c * H))
        drawRect(look.fg.copy(alpha = 0.35f), Offset(left, top), Size(c * W, c * H), style = Stroke(1.dp.toPx()))
        for (i in board.indices) if (board[i] >= 0) cell(board[i], i % W, i / W)
        if (stage == Stage.READY || cells.isEmpty()) return
        val f = floor()
        cells.forEach { (cx, cy) -> drawRoundRect(look.fg.copy(alpha = 0.30f), Offset(left + (x + cx) * c + c * 0.1f, top + (f + cy) * c + c * 0.1f), Size(c * 0.8f, c * 0.8f), CornerRadius(c * 0.16f), Stroke(1.dp.toPx())) }
        cells.forEach { (cx, cy) -> if (y + cy >= 0) cell(shape, x + cx, y + cy) }
        // What comes next, beside the board
        val s = c * 0.8f
        val nx = left + c * W + s * 1.0f
        SHAPES[next].forEach { (cx, cy) -> with(look) { block(next, Offset(nx + cx * s, top + s * 0.6f + cy * s), Size(s * 0.92f, s * 0.92f), 0.20f) } }
    }

    companion object {
        const val W = 10
        const val H = 18
        const val NOTCH = 0.155f
        val SHAPES = listOf(
            listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1), listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1), listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1),
            listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1), listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1), listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1), listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1)
        )
    }
}

/** A snake that eats notes. The wheel is the compass: it goes to the side of the ring you touch. */
internal class SnakeGame : IpodGame("Snake", "Touch the side of the wheel it should go to") {
    private var columns = 20
    private var rows = 12
    private val body = ArrayDeque<Pair<Int, Int>>()
    private var heading = 1 to 0
    private val turns = ArrayDeque<Pair<Int, Int>>()
    private var food = 0 to 0
    private var wait = 0f
    override val ownsRing: Boolean get() = stage == Stage.PLAYING

    override fun begin() {
        columns = if (tall > 0.9f) 13 else 20
        rows = (columns * tall).toInt().coerceAtLeast(6)
        body.clear(); turns.clear()
        for (i in 0..3) body += columns / 2 - i to rows / 2
        heading = 1 to 0; wait = 0f; feed(); note = "Center to pause"
    }

    private fun feed() {
        val free = (0 until columns * rows).map { it % columns to it / columns }.filter { it !in body }
        if (free.isEmpty()) lose() else food = free.random()
    }

    override fun center() = pause()

    override fun steer(at: Offset, moved: Offset, turned: Float) {
        if (stage != Stage.PLAYING || hypot(at.x, at.y) < 0.30f) return
        // Between two sides it keeps the last one, so it never flickers
        val to = when {
            abs(at.x) > abs(at.y) * 1.2f -> (if (at.x > 0) 1 else -1) to 0
            abs(at.y) > abs(at.x) * 1.2f -> 0 to (if (at.y > 0) 1 else -1)
            else -> return
        }
        val last = turns.lastOrNull() ?: heading
        if (to == last || to.first == -last.first && to.second == -last.second || turns.size > 1) return
        turns += to; feel(Feel.TICK)
    }

    override fun run(seconds: Float) {
        wait += seconds
        if (wait < (0.185f - body.size * 0.0022f).coerceAtLeast(0.085f)) return
        wait = 0f
        turns.removeFirstOrNull()?.let { heading = it }
        val head = Math.floorMod(body.first().first + heading.first, columns) to Math.floorMod(body.first().second + heading.second, rows)
        val eats = head == food
        if (!eats) body.removeLast()
        if (head in body) { body.addFirst(head); lose(); return }
        body.addFirst(head)
        if (eats) { score += 10; feel(Feel.HIT); feed() }
    }

    override fun DrawScope.paint(look: GameLook) {
        val c = min(size.width / columns, size.height / rows)
        val o = Offset((size.width - c * columns) / 2, (size.height - c * rows) / 2)
        drawRect(look.faint, o, Size(c * columns, c * rows))
        if (stage == Stage.READY) return
        body.forEachIndexed { i, (x, y) ->
            val g = c * 0.05f
            val at = o + Offset(x * c + g, y * c + g)
            if (look.color) drawRoundRect(look.paint(3).let { if (i == 0) it.lighter(0.35f) else it.darker(min(i * 0.012f, 0.35f)) }, at, Size(c - g * 2, c - g * 2), CornerRadius(c * 0.32f))
            else drawRoundRect(look.fg.copy(alpha = if (i == 0) 1f else 0.72f), at, Size(c - g * 2, c - g * 2), CornerRadius(c * 0.25f))
        }
        // A little eighth note
        val n = if (look.color) look.paint(1).lighter(0.1f) else look.fg
        val f = o + Offset((food.first + 0.42f) * c, (food.second + 0.70f) * c)
        drawCircle(n, c * 0.21f, f)
        drawLine(n, f + Offset(c * 0.17f, 0f), f + Offset(c * 0.17f, -c * 0.56f), c * 0.10f)
        drawLine(n, f + Offset(c * 0.17f, -c * 0.52f), f + Offset(c * 0.40f, -c * 0.32f), c * 0.12f)
    }
}

/** Stack the sliding floors as straight as you can. Only the center button is needed. */
internal class TowerGame : IpodGame("Tower", "Press the center when the floors line up") {
    private class Floor(val x: Float, val w: Float)
    private val floors = ArrayList<Floor>()
    private var x = 0f
    private var w = 0.42f
    private var dir = 1
    private var view = 0f
    private var streak = 0
    private var glow = 0f
    private var scrap: Floor? = null
    private var scrapY = 0f
    private var scrapV = 0f

    override fun begin() {
        floors.clear(); floors += Floor(0.29f, 0.42f)
        w = 0.42f; x = 0f; dir = 1; view = 0f; streak = 0; scrap = null; glow = 0f; note = ""
    }

    override fun center() {
        val under = floors.last()
        val off = x - under.x
        if (abs(off) < 0.014f) {
            // Spot on: it snaps straight, and a run of three makes it wider again
            streak++
            val wide = if (streak % 3 == 0) min(0.42f, under.w + 0.04f) else under.w
            floors += Floor((under.x - (wide - under.w) / 2).coerceIn(0f, 1 - wide), wide)
            glow = 1f; note = if (streak > 1) "Perfect ×$streak" else "Perfect"; feel(Feel.GOOD)
        } else {
            streak = 0; note = ""
            val left = maxOf(x, under.x)
            val keep = min(x + w, under.x + under.w) - left
            if (keep <= 0f) { scrap = Floor(x, w); scrapY = 0f; scrapV = 0f; lose(); return }
            scrap = if (off > 0) Floor(left + keep, w - keep) else Floor(x, w - keep)
            scrapY = floors.size.toFloat(); scrapV = 0f
            floors += Floor(left, keep); feel(Feel.HIT)
        }
        score = floors.size - 1
        w = floors.last().w
        dir = if (score % 2 == 0) 1 else -1
        x = if (dir > 0) 0f else 1 - w
    }

    override fun run(seconds: Float) {
        x += dir * seconds * (0.46f + min(score, 40) * 0.013f)
        if (x < 0f) { x = 0f; dir = 1 }
        if (x > 1 - w) { x = 1 - w; dir = -1 }
        glow = (glow - seconds * 2.2f).coerceAtLeast(0f)
        val top = floors.size - (tall / FLOOR * 0.52f)
        view += (maxOf(0f, top) - view) * (1 - exp(-seconds / 0.16f))
        scrapV += seconds * 34f; scrapY -= scrapV * seconds
    }

    override fun DrawScope.paint(look: GameLook) {
        val s = size.width
        fun y(level: Float) = size.height - (level - view + 1) * FLOOR * s
        fun floor(i: Int, f: Floor, level: Float) = with(look) { block(i / 2, Offset(f.x * s, y(level)), Size(f.w * s, FLOOR * s * 0.94f), 0.14f) }
        for (i in floors.indices) if (i > view - 2) floor(i, floors[i], i.toFloat())
        if (glow > 0f && floors.isNotEmpty()) floors.last().let { drawRoundRect(look.fg.copy(alpha = glow * 0.7f), Offset(it.x * s, y(floors.size - 1f)), Size(it.w * s, FLOOR * s * 0.94f), CornerRadius(FLOOR * s * 0.14f), Stroke(2.dp.toPx())) }
        if (stage == Stage.PLAYING || stage == Stage.PAUSED) {
            scrap?.let { if (scrapY > view - 3) floor(floors.size - 1, it, scrapY) }
            floor(floors.size, Floor(x, w), floors.size.toFloat())
        }
        if (stage == Stage.READY) for (i in 0..4) floor(i, Floor(0.29f + i * 0.012f, 0.42f - i * 0.02f), i.toFloat())
    }

    private companion object { const val FLOOR = 0.058f }
}

/** Something to guess: a song or an album, and the cover it is on. Songs from one album share a [sleeve]. */
internal class QuizItem(val title: String, val artist: String, val sleeve: String, val load: suspend (Context) -> Bitmap?)

/** The songs in all your lists that have a cover, once each. */
internal fun quizSongs(tracks: Map<String, List<LibraryTrack>>): List<QuizItem> {
    val seen = HashSet<String>()
    return tracks.values.flatten().mapNotNull { t ->
        val url = t.artworkUrl ?: return@mapNotNull null
        val title = LyricsService.normalizeTitle(t.title)
        if (!t.uri.startsWith("spotify:track:") || !seen.add("$title|${t.mainArtist}".lowercase())) null
        else QuizItem(title, t.mainArtist.ifBlank { t.artist }, url) { AuraImageCache.load(it, url) }
    }
}

/** A cover seen from very near, slowly drawing back. Which song or album is it? */
internal class QuizGame(title: String, private val noun: String, override val key: String = title) : IpodGame(title, "Whose cover is it? Turn to choose, center to answer") {
    var items: List<QuizItem> = emptyList()
        set(value) { if (value !== field) { field = value; ready = value.mapTo(HashSet()) { it.sleeve }.size >= 4 } }
    var ready by mutableStateOf(false)
        private set
    override val canStart: Boolean get() = ready
    /** Counts the questions, so that the same picture asked twice starts its clock again. */
    var round by mutableIntStateOf(0)
        private set
    /** More songs are still on their way. */
    var loading by mutableStateOf(false)
    val hungry: String get() = if (loading) "Getting your $noun" else "Not enough covers yet"
    val hungryWhy: String get() = if (loading) "Your playlists are being read. This only takes long the first time." else "It needs four $noun from your library, or ones you played."

    var answers by mutableStateOf(listOf<QuizItem>())
        private set
    var right by mutableIntStateOf(0)
        private set
    var chosen by mutableIntStateOf(0)
    var given by mutableStateOf<Int?>(null)
        private set
    var left by mutableFloatStateOf(1f)
        private set
    var focus = TransformOrigin.Center
        private set
    /** Set once the picture is there; the clock waits for it. */
    var shown = false
    private var lives = 3
    private var carry = 0f
    private var rest = 0f
    private var lost = 0
    private val asked = HashSet<QuizItem>()

    override fun begin() { lives = 3; lost = 0; asked.clear(); ask() }

    private fun ask() {
        if (!ready || lives <= 0) { lose(); return }
        val fresh = items.filter { it !in asked }.ifEmpty { asked.clear(); items }
        val pick = fresh.random()
        asked += pick
        // Never two answers that could both be right: each comes from another sleeve
        val others = ArrayList<QuizItem>()
        fun fits(q: QuizItem) = q.sleeve != pick.sleeve && !q.title.equals(pick.title, true) && others.none { it.sleeve == q.sleeve || it.title.equals(q.title, true) }
        // Now and then one by the same artist, to make you look twice
        if (Random.nextFloat() < 0.4f) items.filter { it.artist.equals(pick.artist, true) && fits(it) }.randomOrNull()?.let { others += it }
        var tries = 0
        while (others.size < 3 && tries++ < 400) items.random().let { if (fits(it)) others += it }
        if (others.size < 3) for (q in items) if (others.size < 3 && fits(q)) others += q
        if (others.size < 3) { lose(); return }
        answers = (others + pick).shuffled()
        right = answers.indexOf(pick)
        focus = TransformOrigin(0.15f + Random.nextFloat() * 0.7f, 0.15f + Random.nextFloat() * 0.7f)
        chosen = 0; given = null; left = 1f; carry = 0f; shown = false
        note = "●".repeat(lives)
        round++
    }

    /** The picture couldn't be had: that is nobody's fault, so another one is asked. */
    fun missing() {
        if (stage == Stage.OVER || given != null) return // answered, or over: the picture doesn't matter any more
        if (++lost < 8) ask() else lose()
    }

    override fun steer(at: Offset, moved: Offset, turned: Float) {
        if (stage != Stage.PLAYING || given != null) return
        carry += turned
        while (abs(carry) >= 22f) {
            val d = if (carry > 0) 1 else -1
            carry -= d * 22f
            val to = (chosen + d).coerceIn(0, answers.lastIndex)
            if (to != chosen) { chosen = to; feel(Feel.TICK) }
        }
    }

    fun answer(i: Int) { if (stage == Stage.PLAYING && given == null) { chosen = i; reply(i) } }
    override fun center() { if (given == null) reply(chosen) }

    private fun reply(i: Int) {
        given = i; rest = if (i == right) 0.9f else 1.7f
        if (i == right) { score += 10 + (left * 90).toInt(); lost = 0; feel(Feel.GOOD) } else { lives--; note = "●".repeat(lives.coerceAtLeast(0)); feel(Feel.BAD) }
    }

    override fun run(seconds: Float) {
        if (given != null) {
            rest -= seconds
            if (rest <= 0f) { if (lives <= 0) lose() else ask() }
        } else if (shown) {
            left = (left - seconds / 14f).coerceAtLeast(0f)
            if (left == 0f) reply(-1)
        }
    }

    override fun DrawScope.paint(look: GameLook) = Unit
}

/** The board, the score above it, and a word on what to do whenever it stands still. */
@Composable
internal fun LcdGame(theme: LcdTheme, game: IpodGame, palette: List<Color>, onFeel: (Feel) -> Unit) {
    val context = LocalContext.current
    val look = remember(theme) { GameLook(theme) }
    game.feel = onFeel
    val seen = LocalSeen.current
    LaunchedEffect(game, seen) { if (!seen) game.pause() }
    val running = game.stage == Stage.PLAYING && seen
    LaunchedEffect(game, running) {
        game.advance(0f)
        if (!running) return@LaunchedEffect // the board stands still, and so does the phone
        var last = 0L
        while (true) withFrameNanos { t ->
            val gap = (t - last) / 1e9f
            // Coming back after a while: wait for the player
            if (last != 0L) if (gap > 0.7f) game.pause() else game.advance(gap.coerceAtMost(0.034f))
            last = t
        }
    }
    DisposableEffect(game) { onDispose { game.pause() } }
    var best by remember(game) { mutableIntStateOf(IpodGames.best(context, game)) }
    LaunchedEffect(game.stage) { if (game.stage == Stage.OVER) { IpodGames.keep(context, game); best = IpodGames.best(context, game) } }

    val background = if (theme.color) Brush.verticalGradient(listOf(Color(0xFF0D1015), Color(0xFF212835))) else theme.background
    Column(Modifier.fillMaxSize().background(background)) {
        Row(Modifier.fillMaxWidth().height(19.dp).padding(horizontal = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            LcdText("${game.score}", look.fg, 14)
            LcdText(if (game.stage == Stage.PLAYING) game.note else if (best > 0) "Best $best" else "", look.fg, 13)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            if (game is QuizGame) QuizBoard(theme, look, game, palette)
            else Canvas(Modifier.fillMaxSize().pointerInput(game) {
                // The screen itself works too: slide on it, or tap it like the center button
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    var slid = false
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                        if (!change.pressed) { if (!slid) game.press(); break }
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) slid = true
                        if (slid) { change.consume(); game.touch(Offset(change.position.x / size.width, change.position.y / size.height)) }
                    }
                }
            }) {
                game.frame // redraw with every step
                game.tall = size.height / size.width
                with(game) { paint(look) }
            }
            if (game.stage != Stage.PLAYING) Column(
                Modifier.align(Alignment.Center).padding(horizontal = 18.dp).background(if (theme.color) Color(0xE6141821) else theme.paper.lighter(0.2f)).padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val hungry = game is QuizGame && !game.ready
                LcdText(when { hungry -> game.hungry; game.stage == Stage.OVER -> if (game.score > 0 && game.score >= best) "New best: ${game.score}" else "Game over: ${game.score}"; game.stage == Stage.PAUSED -> "Paused"; else -> game.title }, look.fg, 18, maxLines = 2, align = TextAlign.Center)
                LcdText(if (hungry) game.hungryWhy else if (game.stage == Stage.READY) game.how else "Press the center to ${if (game.stage == Stage.PAUSED) "go on" else "play again"}", look.fg.copy(alpha = 0.8f), 14, weight = FontWeight.Medium, maxLines = 3, align = TextAlign.Center)
                if (game.stage == Stage.READY && !hungry) LcdText("Press the center to start", look.fg.copy(alpha = 0.8f), 14, weight = FontWeight.Medium, align = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun QuizBoard(theme: LcdTheme, look: GameLook, game: QuizGame, palette: List<Color>) {
    val item = game.answers.getOrNull(game.right) ?: return
    val context = LocalContext.current
    val round = game.round
    var loaded by remember(round) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(round, game.stage == Stage.READY) {
        loaded = item.load(context)?.takeIf { !it.isRecycled }?.asImageBitmap()
        if (loaded != null) game.shown = true else if (game.stage != Stage.READY) game.missing()
    }
    val side = if (theme.tall) 118.dp else 124.dp
    val picture = @Composable {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(side).clipToBounds()) {
                if (game.stage != Stage.READY) LcdArt(loaded, palette, side, theme, Modifier.graphicsLayer {
                    val near = if (game.given != null) 0f else game.left
                    val s = 1f + 5.5f * near * near
                    scaleX = s; scaleY = s; transformOrigin = game.focus
                })
            }
            Canvas(Modifier.size(side, 5.dp)) {
                drawRect(look.faint)
                drawRect(look.fg.copy(alpha = 0.8f), size = Size(size.width * game.left, size.height))
            }
        }
    }
    val choices = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            game.answers.forEachIndexed { i, a ->
                val given = game.given
                val good = given != null && i == game.right
                val bad = given == i && !good
                val on = i == game.chosen && given == null
                val back = when {
                    !theme.color -> if (good || on) theme.selection else null
                    good -> Brush.verticalGradient(listOf(Color(0xFF58B84A), Color(0xFF3B9433)))
                    bad -> Brush.verticalGradient(listOf(Color(0xFFDD5148), Color(0xFFB4342C)))
                    on -> theme.selection
                    else -> null
                }
                Box(
                    Modifier.fillMaxWidth().height(33.dp).background(back ?: Brush.verticalGradient(listOf(look.faint, look.faint)))
                        .pointerInput(game, i) { awaitEachGesture { awaitFirstDown().consume(); do { val e = awaitPointerEvent() } while (e.changes.any { it.pressed }); game.answer(i) } }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val ink = if (back != null) theme.onSelection else look.fg
                    Column {
                        LcdText((if (bad && !theme.color) "✕ " else "") + a.title, ink, 13, marquee = on)
                        LcdText(a.artist, ink.copy(alpha = 0.78f), 11, weight = FontWeight.Medium)
                    }
                }
            }
        }
    }
    if (theme.tall) Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { picture(); choices(Modifier.fillMaxWidth()) }
    else Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { picture(); choices(Modifier.weight(1f)) }
}
