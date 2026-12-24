package com.aura.foldmusic.ui.screens.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.ui.components.artSpot
import com.aura.foldmusic.ui.components.spillSource
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// The bar along the top of the window, and the player on the outer screen

@Composable
private fun Transport(now: LibraryNow, actions: LibraryActions, feel: Feel, small: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ChromeButton("Previous song", Glyph.PREVIOUS, if (small) 38.dp else 42.dp) { feel.skip(); actions.previous() }
        ChromeButton(if (now.isPlaying) "Pause" else "Play", if (now.isPlaying) Glyph.PAUSE else Glyph.PLAY, if (small) 48.dp else 54.dp) { feel.key(); actions.togglePlay() }
        ChromeButton("Next song", Glyph.NEXT, if (small) 38.dp else 42.dp) { feel.skip(); actions.next() }
    }
}

@Composable
internal fun Toolbar(now: LibraryNow, time: () -> Double, actions: LibraryActions, feel: Feel, wide: Boolean, query: String, onNow: () -> Unit, onQuery: (String) -> Unit) {
    val dark = LocalLook.current.dark
    val light = @Composable { MetalButton(if (dark) "Classic look" else "Dark look", if (dark) Glyph.SUN else Glyph.MOON, Modifier.spillSource()) { feel.key(); actions.dark(!dark) } }
    val like = @Composable { LikeKey(now, actions, feel) }
    val settings = @Composable { MetalButton("Aura Settings", Glyph.GEAR) { feel.tap(); actions.settings() } }
    if (wide) Row(Modifier.fillMaxWidth().height(94.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Transport(now, actions, feel)
        Spacer(Modifier.width(10.dp))
        VolumeSlider(now.volume, actions, feel, Modifier.width(112.dp))
        Spacer(Modifier.width(14.dp))
        LcdDisplay(now, time, actions, feel, onNow, Modifier.weight(1f).height(74.dp))
        if (now.canLike) like() else Spacer(Modifier.width(14.dp))
        SearchField(query, Modifier.width(150.dp), onQuery)
        Spacer(Modifier.width(4.dp))
        light()
        settings()
    } else Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Transport(now, actions, feel)
            Spacer(Modifier.width(12.dp))
            LcdDisplay(now, time, actions, feel, onNow, Modifier.weight(1f).height(74.dp))
            Spacer(Modifier.width(4.dp))
            light()
            settings()
        }
        Row(Modifier.padding(end = 6.dp, top = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            VolumeSlider(now.volume, actions, feel, Modifier.width(186.dp).padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            like()
            SearchField(query, Modifier.width(280.dp), onQuery)
        }
    }
}

@Composable
private fun VolumeSlider(level: Float, actions: LibraryActions, feel: Feel, modifier: Modifier) {
    var held by remember { mutableStateOf<Float?>(null) }
    val step = remember { intArrayOf(-1) }
    val shown = held ?: level
    val gleam = LocalLook.current.gleam
    Row(modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(Glyph.QUIET, MetalInk, Modifier.size(13.dp))
        Canvas(
            Modifier.weight(1f).fillMaxHeight().semantics { contentDescription = "Volume ${(shown * 100).roundToInt()} percent" }
                .slide(9.dp, onStart = { step[0] = (level * 10).roundToInt() }, onMove = {
                    held = it
                    actions.volume(it)
                    val s = (it * 10).roundToInt()
                    if (s != step[0]) { step[0] = s; if (s == 0 || s == 10) feel.bump() else feel.detent() }
                }, onEnd = { held = null })
        ) {
            val y = size.height / 2
            val inset = 9.dp.toPx()
            val h = 5.dp.toPx()
            val r = CornerRadius(h / 2)
            drawRoundRect(Color.White.copy(alpha = 0.6f * gleam), Offset(inset - 2, y - h / 2 + 1.2.dp.toPx()), Size(size.width - inset * 2 + 4, h), r)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF5E6368), Color(0xFF9BA0A5)), y - h / 2, y + h / 2), Offset(inset - 2, y - h / 2), Size(size.width - inset * 2 + 4, h), r)
            knob(Offset(inset + (size.width - inset * 2) * shown, y), 8.dp.toPx())
        }
        GlyphIcon(Glyph.SPEAKER, MetalInk, Modifier.size(16.dp))
    }
}

@Composable
internal fun SearchField(query: String, modifier: Modifier, onQuery: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val look = LocalLook.current
    BasicTextField(
        query, onQuery, modifier.height(44.dp),
        singleLine = true,
        textStyle = TextStyle(color = Ink, fontSize = 15.sp),
        cursorBrush = SolidColor(look.accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { field ->
            Row(
                Modifier.padding(vertical = 5.dp).drawBehind {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(Color.White.copy(alpha = 0.6f * look.gleam), Offset(0f, 1.2.dp.toPx()), size, r)
                    drawRoundRect(look.field, cornerRadius = r)
                    drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent), 0f, 7.dp.toPx()), cornerRadius = r)
                    drawRoundRect(look.fieldRim, cornerRadius = r, style = Stroke(1.dp.toPx()))
                }.padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlyphIcon(Glyph.SEARCH, InkSoft, Modifier.size(14.dp))
                Box(Modifier.weight(1f).padding(horizontal = 8.dp), Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search", color = InkSoft, fontSize = 15.sp, maxLines = 1)
                    field()
                }
                if (query.isNotEmpty()) Box(
                    Modifier.size(40.dp, 34.dp).clickable(onClickLabel = "Clear search") { onQuery(""); focus.clearFocus() }.semantics { contentDescription = "Clear search" },
                    Alignment.Center
                ) {
                    Canvas(Modifier.size(17.dp)) { drawCircle(Color(0xFF8D939A)) }
                    GlyphIcon(Glyph.CLOSE, Color.White, Modifier.size(7.dp))
                }
            }
        }
    )
}

@Composable
private fun Modifier.lcd(radius: Dp = 10.dp): Modifier {
    val look = LocalLook.current
    return drawBehind {
        val r = CornerRadius(radius.toPx())
        drawRoundRect(Color.White.copy(alpha = 0.7f * look.gleam), Offset(0f, 1.5.dp.toPx()), size, r)
        drawRoundRect(look.lcd, cornerRadius = r)
        if (look.dark) drawRoundRect(Brush.radialGradient(listOf(look.lcdInk.copy(alpha = 0.13f), Color.Transparent), center, size.width * 0.5f), cornerRadius = r) // the lamp behind it
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent), 0f, 8.dp.toPx()), cornerRadius = r)
        drawRoundRect(look.lcdRim, cornerRadius = r, style = Stroke(1.2.dp.toPx()))
    }
}

@Composable
private fun LcdLine(text: String, size: Int, color: Color = LcdInk, weight: FontWeight = FontWeight.Medium, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center) = Text(
    text, modifier, color, fontSize = size.sp, fontWeight = weight, textAlign = align, maxLines = 1, overflow = TextOverflow.Ellipsis,
    style = TextStyle(fontFeatureSettings = "tnum", shadow = if (LocalLook.current.dark) Shadow(color.copy(alpha = 0.55f), blurRadius = 9f) else null)
)

@Composable
private fun LcdDisplay(now: LibraryNow, time: () -> Double, actions: LibraryActions, feel: Feel, onNow: () -> Unit, modifier: Modifier) {
    Box(modifier.lcd()) {
        if (now.title.isBlank()) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                LcdLine("Aura Library", 16, weight = FontWeight.SemiBold)
                LcdLine("Tap a song to start", 13, LcdSoft)
            }
            return@Box
        }
        // The second line takes turns between artist and album, like the original
        var turn by remember(now.title) { mutableIntStateOf(0) }
        val second = listOf(now.artist, now.album).filter { it.isNotBlank() }
        LaunchedEffect(now.title, second.size) { while (second.size > 1) { delay(5000); turn++ } }
        Column(Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Show the song", onClick = onNow).padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            LcdLine(now.title, 15, weight = FontWeight.SemiBold)
            Crossfade(second.getOrNull(turn % second.size.coerceAtLeast(1)).orEmpty(), animationSpec = tween(450), label = "line") { LcdLine(it, 12, LcdSoft, modifier = Modifier.fillMaxWidth()) }
        }
        LcdScrubber(now, time, actions, feel, Modifier.align(Alignment.BottomCenter).fillMaxWidth())
    }
}

@Composable
private fun LcdScrubber(now: LibraryNow, time: () -> Double, actions: LibraryActions, feel: Feel, modifier: Modifier) {
    val total = now.duration.coerceAtLeast(1.0)
    val at = remember { floatArrayOf(0f, -1f) }
    val second by remember(time) { derivedStateOf { time().toInt() } }
    val ink = LcdInk
    Row(modifier.height(44.dp).padding(horizontal = 12.dp).padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        LcdLine(formatPlaybackTime(second.toDouble()), 11, modifier = Modifier.width(38.dp), align = TextAlign.Left)
        Canvas(
            Modifier.weight(1f).height(28.dp).semantics { contentDescription = "Position in song" }
                .slide(5.dp, onStart = { actions.scrubStart() }, onMove = {
                    at[0] = it
                    actions.scrub(it)
                    val step = (it * 24).roundToInt().toFloat()
                    if (step != at[1]) { if (at[1] >= 0) feel.detent(); at[1] = step }
                }, onEnd = { at[1] = -1f; actions.scrubEnd(at[0]) })
        ) {
            val y = size.height / 2
            val h = 7.dp.toPx()
            val inset = 5.dp.toPx()
            val w = size.width - inset * 2
            val x = inset + w * (time() / total).toFloat().coerceIn(0f, 1f)
            drawRect(ink, Offset(inset - 1, y - h / 2), Size(w + 2, h), style = Stroke(1.dp.toPx()))
            drawRect(ink.copy(alpha = 0.32f), Offset(inset, y - h / 2 + 1), Size(x - inset, h - 2))
            val d = 5.dp.toPx()
            drawPath(Path().apply { moveTo(x, y - d); lineTo(x + d, y); lineTo(x, y + d); lineTo(x - d, y); close() }, ink)
        }
        LcdLine("-" + formatPlaybackTime((total - second).coerceAtLeast(0.0)), 11, modifier = Modifier.width(42.dp), align = TextAlign.Right)
    }
}

/** Now playing along the bottom of the outer screen. */
@Composable
internal fun CompactPlayer(now: LibraryNow, time: () -> Double, actions: LibraryActions, feel: Feel, onNow: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(80.dp).padding(start = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).height(60.dp).lcd(8.dp).clickable(remember { MutableInteractionSource() }, null, enabled = now.title.isNotBlank(), onClickLabel = "Show the song", onClick = onNow).padding(start = 6.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (now.title.isNotBlank()) {
                NowArt(now, Modifier.size(46.dp).border(1.dp, LcdInk.copy(alpha = 0.5f)))
                Spacer(Modifier.width(9.dp))
            }
            Column(Modifier.weight(1f)) {
                LcdLine(now.title.ifBlank { "Tap a song to start" }, 14, weight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), align = if (now.title.isBlank()) TextAlign.Center else TextAlign.Left)
                if (now.title.isNotBlank()) {
                    LcdLine(now.artist, 12, LcdSoft, modifier = Modifier.fillMaxWidth(), align = TextAlign.Left)
                    val ink = LcdInk
                    Canvas(Modifier.fillMaxWidth().padding(top = 4.dp).height(5.dp)) {
                        drawRect(ink, style = Stroke(1.dp.toPx()))
                        drawRect(ink.copy(alpha = 0.55f), size = Size(size.width * (time() / now.duration.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f), size.height))
                    }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Transport(now, actions, feel, small = true)
    }
}

@Composable
internal fun NowArt(now: LibraryNow, modifier: Modifier) {
    Crossfade(now.artwork, modifier, tween(350), label = "art") { art ->
        if (art != null) Image(art, "Album cover", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else BlankCover(now.title, Modifier.fillMaxSize())
    }
}

@Composable
internal fun NowPlayingArt(now: LibraryNow, visible: Boolean, most: Dp, onNow: () -> Unit) {
    val look = LocalLook.current
    AnimatedVisibility(visible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(Modifier.clickable(onClickLabel = "Show the song", onClick = onNow), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.fillMaxWidth().height(24.dp).background(look.split).underlined(look.groove).drawBehind { drawLine(look.groove, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }, Alignment.Center
            ) { Text("Now Playing", color = MetalInk, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
            NowArt(now, Modifier.padding(vertical = if (most < 200.dp) 10.dp else 0.dp).heightIn(max = most).aspectRatio(1f).artSpot(InnerScreen.ITUNES.name))
        }
    }
}

/** The heart of the song that is on, where Spotify can be asked. */
@Composable
internal fun LikeKey(now: LibraryNow, actions: LibraryActions, feel: Feel) {
    if (now.canLike) MetalButton(if (now.liked == true) "Remove from Liked Songs" else "Add to Liked Songs", Glyph.HEART, ink = if (now.liked == true) Color(0xFFE0303F) else null) { feel.key(); actions.like() }
}
