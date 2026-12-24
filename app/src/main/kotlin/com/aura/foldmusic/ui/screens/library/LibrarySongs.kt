package com.aura.foldmusic.ui.screens.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.LibraryLayout
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.HeardSong
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.ui.components.songTouch
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

// Songs as a table

@Composable
internal fun SongArea(
    lines: List<SongLine>, all: List<SongLine>, layout: LibraryLayout, browse: Boolean, artist: String?, album: String?, onArtist: (String?) -> Unit, onAlbum: (String?) -> Unit,
    sort: SongSort, descending: Boolean, onSort: (SongSort) -> Unit, selected: String?, playing: String?, isPlaying: Boolean, list: LazyListState, heard: Map<String, HeardSong>, gather: Boolean,
    unfolded: Boolean, feel: Feel, onPlay: (SongLine) -> Unit, onQueue: (LibraryTrack) -> Unit, onOpenAlbum: (String) -> Unit, modifier: Modifier
) {
    val pictures = layout == LibraryLayout.GRID || layout == LibraryLayout.FLOW
    val covers = remember(lines, pictures) {
        if (!pictures) emptyList()
        else lines.distinctBy { it.track.album }.map { Cover(it.track.album, it.track.album.ifBlank { it.track.title }, it.track.mainArtist, it.track.artworkUrl) }
    }
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(browse, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    BrowsePane(all, artist, album, { feel.tap(); onArtist(it) }, { feel.tap(); onAlbum(it) }, Modifier.height((room * 0.38f).coerceIn(150.dp, 260.dp)))
                    Box(Modifier.fillMaxWidth().height(5.dp).background(LocalLook.current.split))
                }
            }
            if (layout == LibraryLayout.GRID) {
                CoverGrid(covers, { i -> covers.getOrNull(i)?.let { onOpenAlbum(it.key) } }, unfolded, feel, Modifier.weight(1f))
                return@Column
            }
            AnimatedVisibility(layout == LibraryLayout.FLOW && covers.isNotEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                val start = remember(covers) { lines.firstOrNull { it.key == playing }?.let { l -> covers.indexOfFirst { it.key == l.track.album } }?.coerceAtLeast(0) ?: 0 }
                CoverFlow(covers, start, feel, Modifier.fillMaxWidth().height((room * 0.5f).coerceIn(190.dp, 340.dp)), onSettle = { i ->
                    val album = covers.getOrNull(i)?.key
                    val row = lines.indexOfFirst { it.track.album == album }
                    if (row >= 0) scope.launch { list.animateScrollToItem(row) }
                }) { i -> covers.getOrNull(i)?.let { c -> lines.firstOrNull { it.track.album == c.key } }?.let(onPlay) }
            }
            SongTable(lines, layout == LibraryLayout.ARTWORK, gather, heard, sort, descending, onSort, selected, playing, isPlaying, list, unfolded, feel, onPlay, onQueue, Modifier.weight(1f))
        }
    }
}

/** Which columns there is room for. [art] is how wide the covers beside the songs are, with some paper around them, if there are any. */
internal class Columns(val artist: Boolean, val album: Boolean = false, val plays: Boolean = false, val last: Boolean = false, val art: Dp? = null)


@Composable
private fun SongTable(
    lines: List<SongLine>, art: Boolean, gather: Boolean, heard: Map<String, HeardSong>, sort: SongSort, descending: Boolean, onSort: (SongSort) -> Unit, selected: String?, playing: String?, isPlaying: Boolean,
    list: LazyListState, unfolded: Boolean, feel: Feel, onPlay: (SongLine) -> Unit, onQueue: (LibraryTrack) -> Unit, modifier: Modifier
) {
    val rows = remember(lines, art, gather) { if (art) artRows(lines, gather) else null }
    val count = rows?.size ?: lines.size
    // Start at the playing song, then follow it, unless you've scrolled somewhere else yourself
    val previous = remember(list) { intArrayOf(-2) }
    LaunchedEffect(list, playing, lines, art) {
        val at = rows?.indexOfFirst { it.key == playing } ?: lines.indexOfFirst { it.key == playing }
        val visible = list.layoutInfo.visibleItemsInfo.map { it.index }
        val was = previous[0]
        previous[0] = at
        if (at < 0 || at in visible.drop(1).dropLast(2)) return@LaunchedEffect
        if (was == -2) list.scrollToItem(if (at < 5) 0 else at - 2)
        else if (was != at && was in visible && !list.isScrollInProgress) list.animateScrollToItem((at - 2).coerceAtLeast(0))
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val roomy = unfolded && maxWidth > 560.dp
        val columns = Columns(artist = if (art) roomy else unfolded, album = roomy && !art, plays = unfolded, last = roomy, art = if (!art) null else if (roomy) 132.dp else 104.dp)
        val dated = remember(lines) { lines.any { it.track.addedAt.isNotEmpty() } }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(if (unfolded) 34.dp else 38.dp).background(LocalLook.current.header).underlined(LocalLook.current.groove).padding(end = 26.dp)) {
                columns.art?.let { Box(Modifier.width(it).fillMaxHeight().padding(start = 12.dp), Alignment.CenterStart) { Text("Album", color = Ink, fontSize = 13.sp) } }
                HeaderCell("#", SongSort.ORDER, sort, descending, onSort, Modifier.width(44.dp), center = true)
                HeaderCell("Name", SongSort.NAME, sort, descending, onSort, Modifier.weight(if (unfolded) 1.5f else 1f))
                if (columns.artist || !unfolded) HeaderCell("Artist", SongSort.ARTIST, sort, descending, onSort, Modifier.weight(1f))
                if (columns.album) HeaderCell("Album", SongSort.ALBUM, sort, descending, onSort, Modifier.weight(1.1f))
                if (!unfolded && dated) HeaderCell("Added", SongSort.ADDED, sort, descending, onSort, Modifier.width(76.dp))
                HeaderCell("Time", SongSort.TIME, sort, descending, onSort, Modifier.width(62.dp), last = !unfolded)
                if (columns.plays) HeaderCell("Plays", SongSort.PLAYS, sort, descending, onSort, Modifier.width(54.dp), last = !columns.last)
                if (columns.last) HeaderCell("Last Played", SongSort.LAST, sort, descending, onSort, Modifier.width(92.dp), last = true)
            }
            Box(Modifier.weight(1f).ruled(if (unfolded) 48.dp else 58.dp)) {
                LazyColumn(Modifier.fillMaxSize().padding(end = 26.dp), list) {
                    if (rows == null) itemsIndexed(lines, key = { _, l -> l.key }) { i, line ->
                        SongRow(line, i, line.key == selected, line.key == playing, isPlaying, columns, heard[line.track.uri], unfolded, onPlay, onQueue, Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
                    } else itemsIndexed(rows, key = { _, r -> r.key }) { i, row ->
                        Row(Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)) {
                            ArtPart(row, columns.art ?: 0.dp, unfolded) { onPlay(row.first) }
                            if (row.line == null) Box(Modifier.weight(1f).height(if (unfolded) 48.dp else 58.dp).background(LocalLook.current.run { if (i % 2 == 0) paper else stripe }))
                            else SongRow(row.line, i, row.key == selected, row.key == playing, isPlaying, columns, heard[row.line.track.uri], unfolded, onPlay, onQueue, Modifier.weight(1f), if (!roomy) row.line.track.artist else if (row.part == 0) row.line.track.album else "")
                        }
                    }
                }
                val letters = remember(lines, rows, sort, heard) {
                    { i: Int ->
                        (if (rows == null) lines.getOrNull(i) else rows.getOrNull(i)?.let { it.line ?: it.first })?.let { l ->
                            when (sort) {
                                SongSort.NAME -> letter(l.track.title)
                                SongSort.ARTIST -> letter(l.track.artist)
                                SongSort.ALBUM -> letter(l.track.album)
                                SongSort.ADDED -> l.track.addedAt.take(4)
                                SongSort.TIME -> formatPlaybackTime(l.track.duration)
                                SongSort.PLAYS -> "${heard[l.track.uri]?.plays ?: 0}"
                                SongSort.LAST -> lastWords(heard[l.track.uri]?.last ?: 0L)
                                SongSort.ORDER -> "${(l.number - 1) / 10 * 10 + 1}"
                            }
                        }.orEmpty()
                    }
                }
                ScrollBar(list, count, letters, feel, Modifier.align(Alignment.CenterEnd))
            }
        }
    }
}

@Composable
private fun HeaderCell(label: String, column: SongSort, sort: SongSort, descending: Boolean, onSort: (SongSort) -> Unit, modifier: Modifier, center: Boolean = false, last: Boolean = false) {
    val on = column == sort
    val look = LocalLook.current
    Row(
        modifier.fillMaxHeight().then(if (on) Modifier.background(look.headerSorted) else Modifier)
            .drawBehind { if (!last) drawLine(look.line, Offset(size.width, 3.dp.toPx()), Offset(size.width, size.height - 3.dp.toPx()), 1.dp.toPx()) }
            .clickable(onClickLabel = "Sort by $label") { onSort(column) }.semantics { selected = on }.padding(horizontal = if (center) 0.dp else 8.dp),
        if (center) Arrangement.Center else Arrangement.Start, Alignment.CenterVertically
    ) {
        Text(label, if (center) Modifier else Modifier.weight(1f), Ink, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (on && !center) Canvas(Modifier.size(8.dp, 6.dp)) {
            drawPath(Path().apply {
                if (descending) { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height) }
                else { moveTo(0f, size.height); lineTo(size.width, size.height); lineTo(size.width / 2, 0f) }
                close()
            }, look.headerInk)
        }
    }
}

@Composable
internal fun SongRow(line: SongLine, index: Int, selected: Boolean, isCurrent: Boolean, isPlaying: Boolean, columns: Columns, heard: HeardSong?, unfolded: Boolean, onPlay: (SongLine) -> Unit, onQueue: (LibraryTrack) -> Unit, modifier: Modifier,
    under: String = if (unfolded) "" else listOf(line.track.artist, line.track.album).filter { it.isNotBlank() }.joinToString(" · ")
) {
    val t = line.track
    val ink = if (selected) Color.White else Ink
    val soft = if (selected) Color.White.copy(alpha = 0.92f) else InkSoft
    val glow by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "selection")
    Row(
        modifier.fillMaxWidth().height(if (unfolded) 48.dp else 58.dp).background(LocalLook.current.run { if (index % 2 == 0) paper else stripe })
            .drawBehind { if (glow > 0f) drawRect(BlueSelection, alpha = glow) }
            .songTouch(if (line.from == QUEUE) null else ({ onQueue(t) })) { onPlay(line) }.semantics { this.selected = selected; role = Role.Button },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(44.dp), Alignment.Center) {
            if (isCurrent) GlyphIcon(if (isPlaying) Glyph.SPEAKER else Glyph.QUIET, if (selected) Color.White else LocalLook.current.accent, Modifier.size(17.dp).semantics { contentDescription = "Now playing" })
            else Text("${line.number}", color = soft, fontSize = if (line.number > 999) 11.sp else 12.sp, style = TextStyle(fontFeatureSettings = "tnum"))
        }
        Row(Modifier.weight(if (unfolded) 1.5f else 1f), verticalAlignment = Alignment.CenterVertically) {
            if (columns.art == null) CoverArt(t.artworkUrl, t.album.ifBlank { t.title }, Modifier.size(if (unfolded) 36.dp else 44.dp))
            Column(Modifier.weight(1f).padding(start = if (columns.art != null) 4.dp else 9.dp, end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cell(t.title, ink, 15, Modifier.weight(1f, fill = false), if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    if (t.explicit) Text(
                        "E", Modifier.padding(start = 6.dp).background(if (selected) Color.White.copy(alpha = 0.9f) else Color(0xFF8B929A), RoundedCornerShape(2.dp)).padding(horizontal = 4.dp),
                        if (selected) Color(0xFF2C73D0) else Color.White, fontSize = 9.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
                if (under.isNotBlank()) Cell(under, soft, if (unfolded) 12 else 13)
            }
        }
        if (columns.artist) Cell(t.artist, ink, 14, Modifier.weight(1f).padding(horizontal = 8.dp))
        if (columns.album) Cell(t.album, ink, 14, Modifier.weight(1.1f).padding(horizontal = 8.dp))
        Text(if (t.duration > 0) formatPlaybackTime(t.duration) else "", Modifier.width(62.dp).padding(end = 10.dp), ink, fontSize = 13.sp, textAlign = TextAlign.Right, maxLines = 1, style = TextStyle(fontFeatureSettings = "tnum"))
        if (columns.plays) Text(heard?.plays?.takeIf { it > 0 }?.toString().orEmpty(), Modifier.width(54.dp).padding(end = 12.dp), soft, fontSize = 13.sp, textAlign = TextAlign.Right, maxLines = 1, style = TextStyle(fontFeatureSettings = "tnum"))
        if (columns.last) Cell(remember(heard?.last) { lastWords(heard?.last ?: 0L) }, soft, 13, Modifier.width(92.dp).padding(horizontal = 8.dp))
    }
}

/** The part of a cover that lies in this row. In parts, the cover stays while its first songs have gone by, and every row is as tall as any other. */
@Composable
private fun ArtPart(row: ArtRow, wide: Dp, unfolded: Boolean, onClick: () -> Unit) {
    val look = LocalLook.current
    val h = if (unfolded) 48.dp else 58.dp
    val size = h * row.parts - 14.dp
    Box(
        Modifier.size(wide, h).background(look.paper).clipToBounds().clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Play from here", onClick = onClick)
            .drawBehind {
                if (row.part == 0) drawLine(look.line, Offset.Zero, Offset(this.size.width, 0f), 1.dp.toPx())
                drawLine(look.line, Offset(this.size.width, 0f), Offset(this.size.width, this.size.height), 1.dp.toPx())
            }
    ) {
        if (row.part < row.parts) CoverArt(
            row.first.track.artworkUrl, row.first.track.album.ifBlank { row.first.track.title },
            Modifier.align(Alignment.TopCenter).wrapContentHeight(Alignment.Top, unbounded = true).offset(y = 7.dp - h * row.part).requiredSize(minOf(size, wide - 14.dp)).border(1.dp, Color.Black.copy(alpha = 0.30f))
        )
    }
}

/** Table text always starts at the left edge of its column, Hebrew titles included. */
@Composable
internal fun Cell(text: String, color: Color, size: Int, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal) =
    Text(text, modifier, color, fontSize = size.sp, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)

/** Blue scroll bar. Dragging it shows where you are and ticks at every new letter. */
@Composable
internal fun ScrollBar(list: LazyListState, count: Int, label: (Int) -> String, feel: Feel, modifier: Modifier) {
    val currentLabel by rememberUpdatedState(label)
    val currentCount by rememberUpdatedState(count)
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf<Float?>(null) }
    var bubble by remember { mutableStateOf("") }
    val density = LocalDensity.current.density
    val fits by remember(list) { derivedStateOf { !list.canScrollForward && !list.canScrollBackward } }
    // Thumb size and place, worked out from the rows on screen
    val span by remember(list) {
        derivedStateOf {
            val info = list.layoutInfo
            val rows = info.visibleItemsInfo
            if (rows.isEmpty() || info.totalItemsCount == 0) 0f to 1f else {
                val h = rows.first().size.coerceAtLeast(1)
                val total = info.totalItemsCount * h.toFloat()
                val shown = (info.viewportEndOffset - info.viewportStartOffset) / total
                val top = (list.firstVisibleItemIndex * h + list.firstVisibleItemScrollOffset) / total
                (if (shown >= 1f) 0f else (top / (1f - shown)).coerceIn(0f, 1f)) to shown.coerceIn((44f * density / (info.viewportEndOffset - info.viewportStartOffset).coerceAtLeast(1)).coerceAtMost(0.5f), 1f)
            }
        }
    }
    val look = LocalLook.current
    BoxWithConstraints(
        modifier.fillMaxHeight().width(26.dp).background(look.track)
            .drawBehind { drawLine(look.line, Offset.Zero, Offset(0f, size.height), 1.dp.toPx()) }
            .semantics { contentDescription = "Scroll bar" }
            .pointerInput(list) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    if (fits) return@awaitEachGesture
                    down.consume()
                    fun move(y: Float) {
                        val thumb = size.height * span.second
                        val r = ((y - thumb / 2) / (size.height - thumb).coerceAtLeast(1f)).coerceIn(0f, 1f)
                        if (r != held && (r == 0f || r == 1f) && held != null) feel.bump()
                        held = r
                        val rows = list.layoutInfo.visibleItemsInfo.size.coerceAtLeast(1)
                        val last = (currentCount - rows + 1).coerceAtLeast(0)
                        val at = (r * last).roundToInt()
                        currentLabel(at).let { if (it != bubble) { if (bubble.isNotEmpty()) feel.tick(1f); bubble = it } }
                        scope.launch { list.scrollToItem(at) }
                    }
                    move(down.position.y)
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        change.consume()
                        if (!change.pressed) break
                        move(change.position.y)
                    }
                    held = null
                    bubble = ""
                }
            }
    ) {
        if (fits) return@BoxWithConstraints
        Canvas(Modifier.fillMaxSize()) {
            val h = size.height * span.second
            val y = (size.height - h) * (held ?: span.first)
            val pad = 5.dp.toPx()
            val at = Offset(pad, y + 3.dp.toPx())
            val box = Size(size.width - pad * 2 + 1.dp.toPx(), h - 6.dp.toPx())
            val r = CornerRadius(box.width / 2)
            drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFF2E74CF), Color(0xFF77B7F5), Color(0xFF3F88DE), Color(0xFF2C6CC4)), at.x, at.x + box.width), at, box, r)
            drawRoundRect(Color.White.copy(alpha = 0.55f), at + Offset(box.width * 0.18f, box.width * 0.3f), Size(box.width * 0.24f, box.height - box.width * 0.6f), CornerRadius(box.width * 0.12f))
            drawRoundRect(Color(0xFF1D4F96), at, box, r, style = Stroke(1.dp.toPx()))
        }
        val shown = held
        if (shown != null && bubble.isNotEmpty()) {
            val y = (maxHeight - 60.dp) * shown
            Box(
                Modifier.offset(x = (-86).dp, y = y).wrapContentSize(Alignment.TopStart, unbounded = true).size(76.dp, 60.dp).shadow(6.dp, RoundedCornerShape(12.dp)).background(Color(0xE6222A35), RoundedCornerShape(12.dp)),
                Alignment.Center
            ) { Text(bubble, color = Color.White, fontSize = if (bubble.length > 2) 19.sp else 30.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun BrowsePane(lines: List<SongLine>, artist: String?, album: String?, onArtist: (String?) -> Unit, onAlbum: (String?) -> Unit, modifier: Modifier) {
    val artists = remember(lines) { lines.map { it.track.mainArtist }.filter { it.isNotBlank() }.distinct().sortedBy(::sortName) }
    val albums = remember(lines, artist) { lines.filter { artist == null || it.track.mainArtist == artist }.map { it.track.album }.filter { it.isNotBlank() }.distinct().sortedBy(::sortName) }
    Row(modifier.fillMaxWidth()) {
        BrowseColumn("Artist", "artist", artists, artist, onArtist)
        Box(Modifier.width(1.dp).fillMaxHeight().background(LocalLook.current.groove))
        BrowseColumn("Album", "album", albums, album, onAlbum)
    }
}

@Composable
private fun RowScope.BrowseColumn(title: String, noun: String, names: List<String>, picked: String?, onPick: (String?) -> Unit) {
    Column(Modifier.weight(1f).fillMaxHeight()) {
        Box(Modifier.fillMaxWidth().height(26.dp).background(LocalLook.current.header).underlined(LocalLook.current.groove), Alignment.Center) {
            Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().background(LocalLook.current.paper)) {
            item(key = "\u0000all") { BrowseRow("All (${names.size} ${if (names.size == 1) noun else noun + "s"})", picked == null) { onPick(null) } }
            itemsIndexed(names, key = { _, n -> n }) { _, n -> BrowseRow(n, n == picked) { onPick(n) } }
        }
    }
}

@Composable
private fun BrowseRow(name: String, on: Boolean, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().height(48.dp).then(if (on) Modifier.background(BlueSelection) else Modifier).clickable(onClick = onClick).semantics { selected = on }.padding(horizontal = 12.dp),
    Alignment.CenterStart
) { Cell(name, if (on) Color.White else Ink, 14, weight = if (on) FontWeight.SemiBold else FontWeight.Normal) }
