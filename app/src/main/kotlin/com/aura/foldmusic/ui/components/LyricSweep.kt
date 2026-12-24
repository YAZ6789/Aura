package com.aura.foldmusic.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DoubleState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.services.AuraController
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * The screens hear of the song's position once a second; this fills in every frame between, so words sweep
 * instead of stepping. Reads happen while drawing, so nothing recomposes.
 */
@Composable
fun rememberSmoothTime(time: Double, playing: Boolean): DoubleState {
    val shown = remember { mutableDoubleStateOf(time) }
    val latest by rememberUpdatedState(time)
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var base = latest
        var baseAt = 0L
        var shownAt = 0L
        while (true) {
          Standstill.wait()
          withFrameNanos { now ->
            if (now - shownAt < 15_000_000L) return@withFrameNanos // 60 times a second is smooth enough
            shownAt = now
            if (latest != base || baseAt == 0L) { base = latest; baseAt = now }
            val target = base + ((now - baseAt) / 1e9).coerceAtMost(1.20)
            // Never step back for a tiny correction; do jump for a real seek
            shown.doubleValue = if (target < shown.doubleValue && shown.doubleValue - target < 0.12) shown.doubleValue else target
          }
        }
    }
    LaunchedEffect(playing, time) { if (!playing) shown.doubleValue = time }
    return shown
}

/**
 * The song's position for what creeps along: a progress bar, a counter, the pointer of a dial. It moves five times a second,
 * where everything else hears of each second only. Read it while drawing, or in something small. Out of sight it is [still],
 * and while Aura is closed it waits.
 */
@Composable
internal fun rememberPosition(controller: AuraController, still: Double): DoubleState {
    val at = remember { mutableDoubleStateOf(still) }
    val seen = LocalSeen.current
    val life = LocalLifecycleOwner.current
    LaunchedEffect(controller, seen, life) {
        if (seen) life.repeatOnLifecycle(Lifecycle.State.STARTED) {
            controller.moveOn()
            controller.uiState.map { it.currentTime to it.isPlaying }.distinctUntilChanged().collectLatest { (time, playing) ->
                at.doubleValue = time
                if (!playing) return@collectLatest
                val from = SystemClock.elapsedRealtime()
                // A little longer than a second, in case the news is late
                repeat(6) {
                    delay(200)
                    Standstill.wait()
                    if (controller.isScrubbing) return@collectLatest
                    at.doubleValue = time + (SystemClock.elapsedRealtime() - from) / 1000.0
                }
            }
        }
    }
    LaunchedEffect(still, seen) { if (!seen) at.doubleValue = still }
    return at
}

/** How far through a song of [duration] seconds this is, from 0 to 1. */
internal fun Double.partOf(duration: Double): Float = (this / max(1.0, duration)).toFloat().coerceIn(0f, 1f)

/** One line of lyrics whose words light up from their reading side as they are sung. Works right-to-left too. */
@Composable
fun LyricSweep(
    line: LyricLine,
    time: DoubleState,
    sung: Color,
    waiting: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE
) {
    val measurer = rememberTextMeasurer()
    val shown = remember(line) { if (line.words.isEmpty()) line.text else line.words.joinToString(" ") { it.text } }
    val starts = remember(line) {
        var at = 0
        IntArray(line.words.size) { i -> at.also { at += line.words[i].text.length + 1 } }
    }
    // Measured once per size and reused by drawing, which happens every frame
    val measured = remember { arrayOfNulls<TextLayoutResult>(1) }

    Spacer(
        modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .semantics { text = AnnotatedString(line.text) }
            .drawBehind {
                val text = measured[0] ?: return@drawBehind
                drawText(text, waiting)
                val now = time.doubleValue
                val current = line.words.indexOfLast { now >= it.startTime }
                if (line.words.isEmpty()) { drawText(text, sung); return@drawBehind }
                if (current < 0) return@drawBehind
                val word = line.words[current]
                val part = ((now - word.startTime) / (word.endTime - word.startTime).coerceAtLeast(0.08)).toFloat().coerceIn(0f, 1f)
                val last = (text.layoutInput.text.length - 1).coerceAtLeast(0)
                val from = starts[current].coerceAtMost(last)
                val row = text.getLineForOffset(from)
                val soft = text.layoutInput.style.fontSize.toPx() * 0.45f
                for (r in 0..row) {
                    clipRect(0f, text.getLineTop(r), size.width, text.getLineBottom(r)) {
                        if (r < row) drawText(text, sung) else {
                            val rtl = text.getBidiRunDirection(from) == ResolvedTextDirection.Rtl
                            val a = text.getBoundingBox(from)
                            val b = text.getBoundingBox((from + word.text.length - 1).coerceIn(from, last))
                            val x = if (rtl) a.right + soft - (a.right - b.left + soft * 2) * part else a.left - soft + (b.right - a.left + soft * 2) * part
                            drawText(
                                text,
                                if (rtl) Brush.horizontalGradient(listOf(Color.Transparent, sung), x - soft, x + soft)
                                else Brush.horizontalGradient(listOf(sung, Color.Transparent), x - soft, x + soft),
                                alpha = 1f // otherwise it keeps the faint waiting color's
                            )
                        }
                    }
                }
            }
            .layout { measurable, constraints ->
                val t = measurer.measure(shown, style, TextOverflow.Ellipsis, maxLines = maxLines, constraints = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth))
                measured[0] = t
                val p = measurable.measure(Constraints.fixed(constraints.maxWidth, t.size.height))
                layout(constraints.maxWidth, t.size.height) { p.place(0, 0) }
            }
    )
}
