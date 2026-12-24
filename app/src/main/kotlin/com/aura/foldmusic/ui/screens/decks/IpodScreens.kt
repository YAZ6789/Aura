package com.aura.foldmusic.ui.screens.decks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.BatteryStatus
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.LyricSweep
import com.aura.foldmusic.ui.components.artSpot
import com.aura.foldmusic.ui.components.paced
import com.aura.foldmusic.ui.components.rememberSmoothTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlinx.coroutines.delay

// Everything in this file is laid out on the real iPod's own screen (320 x 240 pixels, or 240 x 320 on the
// tall nano) and scaled up by the deck, so 1.dp here is one iPod pixel on any Fold.

internal class LcdTheme(
    val color: Boolean,
    val paper: Color,
    val ink: Color,
    val inkSoft: Color,
    val headerTop: Color,
    val headerBottom: Color,
    val tall: Boolean = false,
    /** White on black. */
    val dark: Boolean = false
) {
    val background: Brush
        get() = if (color) Brush.verticalGradient(if (dark) listOf(Color(0xFF17191D), paper) else listOf(Color.White, paper))
        else Brush.verticalGradient(listOf(paper.lighter(0.16f), paper))
    val selection: Brush
        get() = if (color) Brush.verticalGradient(listOf(Color(0xFF6FBCF7), Color(0xFF2F83E4), Color(0xFF1A62CB)))
        else Brush.verticalGradient(listOf(ink, ink))
    val onSelection: Color get() = if (color) Color.White else if (dark) paper else paper.lighter(0.2f)
    val barFill: Brush
        get() = if (color) Brush.verticalGradient(listOf(Color(0xFF8FD0FF), Color(0xFF3A92EE), Color(0xFF1D68CE), Color(0xFF3E8FE6)))
        else Brush.verticalGradient(listOf(ink, ink))

    val rule: Color get() = if (!color) ink else if (dark) Color(0xFF3B414A) else Color(0xFF8E9BAA)
    val mark: Color get() = if (!color) ink else if (dark) Color(0xFF62B2FF) else Color(0xFF2576DE)
    val shell: Color get() = if (!color) ink else if (dark) Color(0xFFA7B0BC) else Color(0xFF55606D)
    /** Words as they are sung, still to come, and already past. */
    val sung: Color get() = if (!color) ink else if (dark) Color(0xFF6DBBFF) else Color(0xFF1560C8)
    val waiting: Color get() = if (!color) ink.copy(alpha = 0.45f) else if (dark) Color(0xFF7C8796) else Color(0xFF93A2B4)
    val past: Color get() = if (!color) inkSoft.copy(alpha = 0.6f) else if (dark) Color(0xFF6E7885) else Color(0xFF8C97A7)
    val lyric: Color get() = if (!color) ink else if (dark) Color(0xFFE3E7EC) else Color(0xFF293342)
    val picked: Color get() = if (!color) ink else if (dark) Color(0xFFA9D6FF) else Color(0xFF144DA8)
    val pickedBar: Brush get() = Brush.verticalGradient(if (dark) listOf(Color(0xFF24364B), Color(0xFF1B2B3F)) else listOf(Color(0xFFE3F0FF), Color(0xFFCCE3FF)))
    val page: Brush get() = if (!color) background else SolidColor(if (dark) Color(0xFF0B0C0E) else Color(0xFFF9FBFE))
    val groove: Brush get() = Brush.verticalGradient(if (dark) listOf(Color(0xFF14161A), Color(0xFF2C313A)) else listOf(Color(0xFFB9C3CF), Color(0xFFF1F4F8)))
    val grooveEdge: Color get() = if (!color) ink else if (dark) Color(0xFF5A636F) else Color(0xFF8391A1)

    companion object {
        fun of(era: IpodEra, oneColor: Boolean = false, dark: Boolean = false) = if (era.inColor(oneColor)) {
            if (dark) LcdTheme(true, Color(0xFF060708), Color(0xFFF3F5F8), Color(0xFFA3ACB8), Color(0xFF343942), Color(0xFF17191D), era.screenRatio > 1f, true)
            else LcdTheme(true, IpodEra.CLASSIC.lcdPaper.darker(0.05f), Color(0xFF10151C), Color(0xFF5A6573), Color(0xFFF6F8FB), Color(0xFFC5CFDB), era.screenRatio > 1f)
        } else if (dark) {
            LcdTheme(false, Color(0xFF1B2223), era.lcdPaper.lighter(0.22f), era.lcdPaper.darker(0.12f), Color(0xFF262F30), Color(0xFF262F30), dark = true)
        } else {
            LcdTheme(false, era.lcdPaper, Color(0xFF1A2222), Color(0xFF3E4A49), era.lcdPaper.lighter(0.16f), era.lcdPaper.lighter(0.16f))
        }
    }
}

internal class LcdRow(
    val label: String,
    val detail: String? = null,
    val swatch: List<Color>? = null,
    val checked: Boolean = false,
    val arrow: Boolean = true
)

/** All text on the iPod's screen. */
@Composable
internal fun LcdText(
    text: String,
    color: Color,
    size: Int,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Bold,
    maxLines: Int = 1,
    align: TextAlign = TextAlign.Start,
    /** Slides long text along instead of cutting it off, as an iPod does with the chosen row. */
    marquee: Boolean = false
) {
    Text(
        text = text,
        color = color,
        fontSize = size.sp,
        lineHeight = (size * 1.2f).sp,
        fontWeight = weight,
        fontFamily = FontFamily.SansSerif,
        maxLines = maxLines,
        overflow = if (marquee) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = align,
        style = TextStyle(fontFeatureSettings = "tnum"),
        modifier = if (marquee && LocalSeen.current) modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1600, repeatDelayMillis = 1600) else modifier
    )
}

@Composable
internal fun LcdHeader(theme: LcdTheme, title: String, state: AuraUiState) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .background(Brush.verticalGradient(listOf(theme.headerTop, theme.headerBottom)))
    ) {
        Canvas(Modifier.align(Alignment.CenterStart).padding(start = 9.dp).size(12.dp)) {
            if (!state.hasActiveTrack) return@Canvas
            val c = theme.mark
            if (state.isPlaying) {
                drawPath(Path().apply {
                    moveTo(size.width * 0.1f, 0f); lineTo(size.width, size.height / 2); lineTo(size.width * 0.1f, size.height); close()
                }, c)
            } else {
                drawRect(c, Offset(size.width * 0.08f, 0f), Size(size.width * 0.3f, size.height))
                drawRect(c, Offset(size.width * 0.58f, 0f), Size(size.width * 0.3f, size.height))
            }
        }
        LcdText(title, theme.ink, 15, Modifier.align(Alignment.Center).padding(horizontal = 40.dp))
        LcdBattery(state.batteryStatus, theme, Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(1.dp).background(theme.rule))
    }
}

@Composable
private fun LcdBattery(battery: BatteryStatus, theme: LcdTheme, modifier: Modifier) {
    Canvas(modifier.size(27.dp, 13.dp)) {
        val shell = theme.shell
        val w = size.width - 3.dp.toPx()
        drawRoundRect(shell, size = Size(w, size.height), cornerRadius = CornerRadius(2.dp.toPx()), style = Stroke(1.4.dp.toPx()))
        drawRect(shell, Offset(w, size.height * 0.28f), Size(2.4.dp.toPx(), size.height * 0.44f))
        val pad = 2.4.dp.toPx()
        val level = battery.percentage.coerceIn(0, 100) / 100f
        val fill = when {
            !theme.color -> Brush.verticalGradient(listOf(theme.ink, theme.ink))
            battery.percentage <= 20 && battery.isOnBattery -> Brush.verticalGradient(listOf(Color(0xFFFF8C7C), Color(0xFFD5291B)))
            else -> Brush.verticalGradient(listOf(Color(0xFFA6EE79), Color(0xFF3DAE1F)))
        }
        drawRect(fill, Offset(pad, pad), Size((w - pad * 2) * level, size.height - pad * 2))
    }
}

@Composable
internal fun LcdList(
    theme: LcdTheme,
    rows: List<LcdRow>,
    selected: Int,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
    rowHeight: Dp = 27.dp,
    /** Adds the highlighted song to the queue; a + at its end does it. */
    onAdd: ((Int) -> Unit)? = null
) {
    val list = rememberLazyListState()
    LaunchedEffect(selected, rows.size) {
        val visible = list.layoutInfo.visibleItemsInfo
        val full = visible.filter {
            it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset
        }.map { it.index }
        if (rows.isNotEmpty() && selected in rows.indices && full.isNotEmpty() && selected !in full) {
            // Scroll by the smallest amount, like a real iPod list
            list.scrollToItem(if (selected < full.first()) selected else (selected - full.size + 1).coerceAtLeast(0))
        }
    }
    val finger = LocalFinger.current
    Box(modifier.fillMaxSize()) {
        LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(rows) { i, row ->
                val sel = i == selected
                val fg = if (sel) theme.onSelection else theme.ink
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeight)
                        .then(if (sel) Modifier.background(theme.selection) else Modifier)
                        .clickable(remember { MutableInteractionSource() }, null) { onTap(i) }
                        .padding(start = 9.dp, end = if (sel && onAdd != null) finger - 4.dp else 9.dp)
                ) {
                    row.swatch?.let { colors ->
                        Canvas(Modifier.size(16.dp)) {
                            drawCircle(colors.first())
                            drawCircle(colors.last(), radius = size.minDimension * 0.26f)
                            drawCircle(if (sel) theme.onSelection else theme.inkSoft, style = Stroke(1.dp.toPx()))
                        }
                    }
                    LcdText(row.label, fg, 16, Modifier.weight(1f), marquee = sel)
                    row.detail?.let { LcdText(it, if (sel) fg else theme.inkSoft, 13, Modifier.widthIn(max = if (theme.tall) 84.dp else 116.dp), weight = FontWeight.Medium) }
                    if (row.checked) {
                        Canvas(Modifier.size(12.dp)) {
                            drawPath(Path().apply {
                                moveTo(0f, size.height * 0.55f); lineTo(size.width * 0.36f, size.height * 0.9f); lineTo(size.width, size.height * 0.1f)
                            }, fg, style = Stroke(2.4.dp.toPx()))
                        }
                    } else if (row.arrow) {
                        Canvas(Modifier.size(6.dp, 11.dp)) {
                            drawPath(Path().apply { moveTo(0f, 0f); lineTo(size.width, size.height / 2); lineTo(0f, size.height) }, fg, style = Stroke(2.dp.toPx()))
                        }
                    }
                }
            }
        }
        if (onAdd != null) LcdAdd(theme, list, selected, Modifier.align(Alignment.TopEnd)) { onAdd(selected) }
    }
}

/** The + at the end of the highlighted row. It reaches a little over the row, because the rows are lower than a finger. */
@Composable
private fun LcdAdd(theme: LcdTheme, list: LazyListState, selected: Int, modifier: Modifier, onTap: () -> Unit) {
    val finger = LocalFinger.current
    val middle by remember(list, selected) { derivedStateOf { list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == selected }?.let { it.offset + it.size / 2 } } }
    var added by remember(selected) { mutableStateOf(false) }
    LaunchedEffect(added) { if (added) { delay(1_500); added = false } }
    if (middle == null) return
    Box(
        modifier.offset { IntOffset(0, (middle ?: 0) - finger.roundToPx() / 2) }.size(finger)
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { added = true; onTap() },
        contentAlignment = Alignment.Center
    ) { AuraIcon(if (added) AuraIcons.Check else AuraIcons.Plus, "Add to queue", tint = theme.onSelection, size = 17.dp) }
}

/** Menus: a full-width list on the older iPods; from 2007 shared with a slowly drifting cover, below the list on the tall nano. */
@Composable
internal fun LcdMenu(theme: LcdTheme, rows: List<LcdRow>, selected: Int, art: ImageBitmap?, palette: List<Color>, split: Boolean, onTap: (Int) -> Unit) {
    when {
        !split -> LcdList(theme, rows, selected, onTap, Modifier.background(theme.background))
        theme.tall -> Column(Modifier.fillMaxSize().background(theme.background)) {
            LcdList(theme, rows, selected, onTap, Modifier.weight(1f))
            DriftingCover(art, palette, theme, 262.dp, Modifier.fillMaxWidth().height(118.dp)) {
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent), 0f, 8.dp.toPx()))
            }
        }
        else -> Row(Modifier.fillMaxSize().background(theme.background)) {
            LcdList(theme, rows, selected, onTap, Modifier.weight(0.54f))
            DriftingCover(art, palette, theme, 232.dp, Modifier.weight(0.46f).fillMaxHeight()) {
                drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), 0f, 9.dp.toPx()))
            }
        }
    }
}

@Composable
private fun DriftingCover(art: ImageBitmap?, palette: List<Color>, theme: LcdTheme, size: Dp, modifier: Modifier, shade: DrawScope.() -> Unit) {
    // There and back in half a minute, so slow that 30 steps a second are plenty
    val t = remember { mutableFloatStateOf(0f) }
    val at0 = remember { floatArrayOf(0f) }
    val seen = LocalSeen.current
    LaunchedEffect(seen) {
        if (!seen) return@LaunchedEffect
        var at = at0[0]
        paced(30) { dt -> at = (at + dt / 28f) % 1f; at0[0] = at; t.floatValue = 0.5f - 0.5f * cos(at * 2f * PI.toFloat()); true }
    }
    Box(modifier.clipToBounds().background(Color.Black).drawWithContent { drawContent(); shade() }) {
        LcdArt(
            art, palette, size, theme,
            Modifier.wrapContentSize(Alignment.Center, unbounded = true).graphicsLayer {
                val s = 1.02f + t.floatValue * 0.16f
                scaleX = s; scaleY = s
                val far = (t.floatValue - 0.5f) * 58f * density
                if (theme.tall) translationY = far else translationX = far
            }
        )
    }
}

@Composable
internal fun LcdArt(art: ImageBitmap?, palette: List<Color>, size: Dp, theme: LcdTheme, modifier: Modifier = Modifier, height: Dp = size) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size, height).background(
            if (theme.color) Brush.linearGradient(palette.take(3).ifEmpty { listOf(Color.Gray, Color.DarkGray) }.let { if (it.size < 2) it + it else it })
            else Brush.verticalGradient(listOf(theme.paper.darker(0.12f), theme.paper.darker(0.28f)))
        )
    ) {
        if (art != null) {
            val tint = remember(theme) { when {
                theme.color -> null
                theme.dark -> lcdTint(theme.paper, theme.ink) // the light parts of a cover stay light
                else -> lcdTint(theme.ink, theme.paper.lighter(0.2f))
            } }
            Image(art, "Album cover", Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = tint)
        } else {
            LcdText("♪", if (theme.color) Color.White else theme.ink, 44)
        }
    }
}

/** How much of the iPod's screen a finger needs: 48 dp of the real phone, in the pixels of the iPod. */
internal val LocalFinger = compositionLocalOf { 48.dp }

private val HeartRed = Color(0xFFE8334C)

/** Where the real iPod had its stars. Only for the finger: the wheel and its buttons do what they always did. */
@Composable
private fun LcdHeart(theme: LcdTheme, liked: Boolean, onTap: () -> Unit) {
    val pop by animateFloatAsState(if (liked) 1f else 0f, spring(0.38f, 420f), label = "heart")
    Box(
        Modifier.size(LocalFinger.current).toggleable(liked, remember { MutableInteractionSource() }, null, role = Role.Checkbox) { onTap() },
        contentAlignment = Alignment.Center
    ) {
        AuraIcon(
            if (liked) AuraIcons.HeartFilled else AuraIcons.Heart, "Like this song",
            Modifier.graphicsLayer { val s = 1f + 0.16f * pop; scaleX = s; scaleY = s },
            tint = if (!theme.color) theme.ink else if (liked) HeartRed else theme.inkSoft, size = 21.dp
        )
    }
}

@Composable
internal fun LcdNowPlaying(
    theme: LcdTheme,
    state: AuraUiState,
    art: ImageBitmap?,
    palette: List<Color>,
    scrubbing: Boolean,
    ratio: () -> Float,
    volume: Float?,
    /** Null when the song can't be liked. */
    onLike: (() -> Unit)?
) {
    val track = state.currentTrack
    val heart: @Composable () -> Unit = { if (onLike != null) LcdHeart(theme, state.isLiked == true, onLike) }
    val lyrics = state.currentLyrics
    val art1 = Modifier.artSpot(CoverDeckStyle.IPOD.name)
    if (theme.tall) {
        // The cover fills the width; it makes room for the words when there are any
        val cover by animateDpAsState(if (lyrics.isEmpty()) 224.dp else 172.dp, tween(420), label = "cover")
        Column(Modifier.fillMaxSize().background(theme.background), horizontalAlignment = Alignment.CenterHorizontally) {
            LcdArt(art, palette, 240.dp, theme, art1, cover)
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 10.dp).padding(top = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onLike != null) Spacer(Modifier.width(LocalFinger.current)) // so the names stay in the middle
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        LcdText(track?.title.orEmpty(), theme.ink, 17, align = TextAlign.Center, marquee = true)
                        LcdText(track?.artist.orEmpty(), theme.inkSoft, 14, weight = FontWeight.Medium, align = TextAlign.Center)
                    }
                    heart()
                }
                if (lyrics.isNotEmpty()) SungLines(theme, state, 15, 2, TextAlign.Center, Modifier.weight(1f).padding(top = 4.dp))
            }
            Box(Modifier.padding(horizontal = 10.dp)) { LcdBar(theme, state, scrubbing, ratio, volume) }
            Spacer(Modifier.height(7.dp))
        }
        return
    }
    Column(Modifier.fillMaxSize().background(theme.background).padding(horizontal = 12.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 6.dp)
        ) {
            LcdArt(art, palette, 142.dp, theme, art1.border(1.dp, if (theme.color) (if (theme.dark) Color(0x40FFFFFF) else Color(0x55000000)) else theme.ink.copy(alpha = 0.7f)))
            if (lyrics.isEmpty()) Column(Modifier.weight(1f)) {
                LcdText(track?.title.orEmpty(), theme.ink, 18, maxLines = if (onLike == null) 3 else 2)
                Spacer(Modifier.height(4.dp))
                LcdText(track?.artist.orEmpty(), theme.ink, 15, weight = FontWeight.Medium, maxLines = if (onLike == null) 2 else 1)
                LcdText(track?.album.orEmpty(), theme.inkSoft, 14, weight = FontWeight.Medium, maxLines = if (onLike == null) 2 else 1)
                Box(Modifier.offset(x = (-8).dp)) { heart() } // the icon in line with the words, its touch area around it
            } else Column(Modifier.weight(1f).height(142.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        LcdText(track?.title.orEmpty(), theme.ink, 17, marquee = true)
                        LcdText(track?.artist.orEmpty(), theme.inkSoft, 14, weight = FontWeight.Medium)
                    }
                    heart()
                }
                SungLines(theme, state, 15, 3, TextAlign.Start, Modifier.weight(1f).padding(top = 7.dp))
            }
        }
        LcdBar(theme, state, scrubbing, ratio, volume)
        Spacer(Modifier.height(9.dp))
    }
}

/** The line being sung, filling with color word by word, and the next one waiting faintly under it. */
@Composable
private fun SungLines(theme: LcdTheme, state: AuraUiState, size: Int, lines: Int, align: TextAlign, modifier: Modifier) {
    val time = rememberSmoothTime(state.effectiveLyricTime, state.isPlaying)
    val lyrics = state.currentLyrics
    val at = state.activeLyricIndex ?: -1
    val sung = theme.sung
    val waiting = theme.waiting
    AnimatedContent(
        at,
        modifier = modifier.fillMaxWidth().clipToBounds(),
        transitionSpec = { (fadeIn(tween(240)) + slideInVertically(tween(300)) { it / 4 }) togetherWith (fadeOut(tween(140)) + slideOutVertically(tween(300)) { -it / 4 }) },
        label = "lyric"
    ) { i ->
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            lyrics.getOrNull(i)?.takeIf { it.text.isNotBlank() }?.let { LyricSweep(it, time, sung, waiting, lcdStyle(size, align), maxLines = lines) }
            lyrics.getOrNull(i + 1)?.takeIf { it.text.isNotBlank() }?.let {
                LcdText(it.text, waiting.copy(alpha = waiting.alpha * 0.75f), size - 2, Modifier.fillMaxWidth(), FontWeight.Medium, maxLines = lines - 1, align = align)
            }
        }
    }
}

internal fun lcdStyle(size: Int, align: TextAlign = TextAlign.Start) =
    TextStyle(fontSize = size.sp, lineHeight = (size * 1.22f).sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif, textAlign = align)

@Composable
private fun LcdBar(theme: LcdTheme, state: AuraUiState, scrubbing: Boolean, ratio: () -> Float, volume: Float?) {
    val live by rememberUpdatedState(ratio)
    val second by remember(state.duration) { derivedStateOf { floor(live() * state.duration + 0.001) } }
    val left = if (volume != null) "Vol" else formatPlaybackTime(second)
    val right = if (volume != null) "${(volume * 100).toInt()}" else "-" + formatPlaybackTime((state.duration - second - 0.001).coerceAtLeast(0.0))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LcdText(left, theme.ink, 13)
        Canvas(Modifier.weight(1f).height(14.dp)) {
            val v = (volume ?: live()).coerceIn(0f, 1f)
            val inset = 2.dp.toPx()
            val bar = Size(size.width, size.height - inset * 2)
            val at = Offset(0f, inset)
            if (theme.color) drawRect(theme.groove, at, bar)
            drawRect(theme.grooveEdge, at, bar, style = Stroke(1.2.dp.toPx()))
            if (scrubbing && volume == null) {
                val x = (size.width * v).coerceIn(size.height / 2, size.width - size.height / 2)
                drawPath(Path().apply {
                    moveTo(x, 0f); lineTo(x + size.height / 2, size.height / 2); lineTo(x, size.height); lineTo(x - size.height / 2, size.height / 2); close()
                }, theme.barFill)
            } else {
                drawRect(theme.barFill, at, Size(bar.width * v, bar.height))
            }
        }
        LcdText(right, theme.ink, 13)
    }
}

/**
 * Full-screen lyrics as an iPod list: pale paper, the line being sung in the blue bar, lines already sung in
 * grey. Inside the bar the words brighten as they are sung. One-colour iPods use a dark bar on green paper.
 */
@Composable
internal fun LcdLyrics(theme: LcdTheme, state: AuraUiState, selected: Int, browsing: Boolean, onTap: (Int) -> Unit) {
    val lyrics = state.currentLyrics
    val active = state.activeLyricIndex
    val time = rememberSmoothTime(state.effectiveLyricTime, state.isPlaying)
    BoxWithConstraints(Modifier.fillMaxSize().background(theme.page)) {
        if (lyrics.isEmpty()) {
            LcdText(
                if (state.isFetchingLyrics) "Looking for lyrics…" else if (state.hasActiveTrack) "No lyrics for this song" else "Play a song to see its lyrics",
                theme.inkSoft, 16, Modifier.align(Alignment.Center).padding(24.dp), maxLines = 3, align = TextAlign.Center
            )
            return@BoxWithConstraints
        }
        val list = rememberLazyListState((selected - 2).coerceIn(lyrics.indices))
        val rest = constraints.maxHeight * 0.30f
        LaunchedEffect(selected, lyrics) {
            if (selected !in lyrics.indices) return@LaunchedEffect
            val row = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == selected }
            if (row == null) list.scrollToItem((selected - 2).coerceAtLeast(0))
            else list.animateScrollBy(row.offset - rest, spring(dampingRatio = 1f, stiffness = 90f))
        }
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 8.dp, bottom = maxHeight * 0.5f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(lyrics, key = { _, line -> line.id }) { i, line ->
                val sung = i == active
                val picked = browsing && i == selected
                val bar by animateFloatAsState(if (sung) 1f else 0f, tween(if (sung) 160 else 320), label = "bar")
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (theme.color) 5.dp else 0.dp))
                        .drawBehind {
                            if (picked && !sung) {
                                if (theme.color) drawRect(theme.pickedBar)
                                else drawRect(theme.ink, style = Stroke(2.dp.toPx()))
                            }
                            if (bar > 0f) drawRect(if (theme.color) LyricBar else theme.selection, alpha = bar)
                        }
                        .clickable(remember { MutableInteractionSource() }, null) { onTap(i) }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    when {
                        sung -> LyricSweep(line, time, theme.onSelection, if (theme.color) Color(0xFFBFDCFF) else theme.onSelection.copy(alpha = 0.6f), lcdStyle(17), maxLines = 4)
                        else -> LcdText(
                            line.text,
                            when {
                                picked -> theme.picked
                                active != null && i < active -> theme.past
                                else -> theme.lyric
                            },
                            16, maxLines = 4, weight = if (picked) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

private val LyricBar = Brush.verticalGradient(listOf(Color(0xFF63B8FF), Color(0xFF2882EE), Color(0xFF115BCE)))

@Composable
internal fun LcdMessage(theme: LcdTheme, title: String, body: String, action: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxSize().background(theme.background).padding(horizontal = 22.dp)
    ) {
        LcdText(title, theme.ink, 20, align = TextAlign.Center)
        Spacer(Modifier.height(7.dp))
        LcdText(body, theme.inkSoft, 15, weight = FontWeight.Medium, maxLines = 5, align = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        LcdText(action, theme.onSelection, 15, Modifier.background(theme.selection).padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

/** The big letter shown while a long list flies past. */
@Composable
internal fun LcdLetter(letter: Char) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xC0101318)), contentAlignment = Alignment.Center) {
            LcdText(letter.uppercase(), Color.White, 46)
        }
    }
}
