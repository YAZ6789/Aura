package com.aura.foldmusic.ui.screens.library

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.services.HeardSong
import com.aura.foldmusic.ui.components.artSpot
import com.aura.foldmusic.ui.screens.settings.glyph

// The song that is on, as a page of the window: its cover, a like, and its words

/**
 * The cover large, and beside it what comes next or, if you want them, the [words]. Under each other where the page is
 * narrow. [onArtist] and [onAlbum] go to where the song comes from, as the little arrows in the lists always did.
 */
@Composable
internal fun NowPage(
    now: LibraryNow, heard: HeardSong?, next: List<SongLine>, lyrics: Boolean, unfolded: Boolean, actions: LibraryActions, feel: Feel,
    words: @Composable (Modifier) -> Unit, onArtist: () -> Unit, onAlbum: () -> Unit, modifier: Modifier
) {
    val look = LocalLook.current
    val beside = @Composable { m: Modifier -> Crossfade(lyrics, m, tween(260), label = "beside") { if (it) words(Modifier.fillMaxSize().padding(start = 20.dp, end = 16.dp)) else NextUp(next, unfolded, feel, actions, Modifier.fillMaxSize()) } }
    BoxWithConstraints(modifier.background(Brush.verticalGradient(listOf(look.paper, look.paperLow)))) {
        val across = maxWidth
        val tall = maxHeight - 56.dp
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(56.dp).background(look.bar).underlined().padding(start = 12.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Now Playing", Modifier.weight(1f), Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                // Without the toolbar of the inner screen, it stands here
                if (!unfolded) LikeKey(now, actions, feel)
                GelSegments(listOf(now.queueTitle, "Lyrics"), if (lyrics) 1 else 0, if (now.queueTitle.length > 9) 124.dp else 84.dp, { feel.key(); actions.lyrics(it == 1) }) { i, ink ->
                    Text(if (i == 0) now.queueTitle else "Lyrics", color = ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            if (across > 560.dp) Row(Modifier.weight(1f).fillMaxWidth()) {
                val side = across * 0.48f
                Column(Modifier.width(side).fillMaxHeight().padding(horizontal = 24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    val size = minOf(side - 56.dp, ((tall - 206.dp) / 1.13f).coerceAtLeast(120.dp))
                    Cover(now, size, unfolded)
                    Reflection(now, size)
                    About(now, heard, onArtist, onAlbum, center = true)
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(look.line))
                beside(Modifier.weight(1f).fillMaxHeight())
            } else {
                Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
                    Cover(now, minOf(across * 0.42f, tall * 0.36f), unfolded)
                    Box(Modifier.weight(1f)) { About(now, heard, onArtist, onAlbum, center = false) }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(look.line))
                beside(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

/** What comes after this song, or what was on before it. */
@Composable
private fun NextUp(next: List<SongLine>, unfolded: Boolean, feel: Feel, actions: LibraryActions, modifier: Modifier) {
    if (next.isEmpty()) return Box(modifier.ruled(58.dp), Alignment.Center) {
        Text("Nothing in line yet", Modifier.background(LocalLook.current.paper).padding(horizontal = 14.dp, vertical = 8.dp), InkSoft, fontSize = 15.sp)
    }
    val list = rememberLazyListState()
    Box(modifier.ruled(58.dp)) {
        LazyColumn(Modifier.fillMaxSize().padding(end = 26.dp), list) {
            itemsIndexed(next, key = { _, l -> l.key }) { i, line -> SongRow(line, i, false, false, false, Columns(artist = false), null, false, { feel.tap(); actions.playQueued(it.track.id) }, {}, Modifier.animateItem()) }
        }
        ScrollBar(list, next.size, { "${it + 1}" }, feel, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun Cover(now: LibraryNow, size: Dp, unfolded: Boolean) =
    NowArt(now, Modifier.size(size).then(if (unfolded) Modifier.artSpot(InnerScreen.ITUNES.name) else Modifier).shadow(10.dp).border(1.dp, Color.Black.copy(alpha = 0.35f)))

/** The cover once more, upside down in the polished floor under it. */
@Composable
private fun Reflection(now: LibraryNow, size: Dp) {
    val floor = LocalLook.current.run { androidx.compose.ui.graphics.lerp(paper, paperLow, 0.6f) }
    Box(Modifier.padding(top = 2.dp).size(size, size * 0.13f).clipToBounds().drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(listOf(floor.copy(alpha = 0.62f), floor)))
    }) { NowArt(now, Modifier.wrapContentHeight(Alignment.Top, unbounded = true).size(size).graphicsLayer { scaleY = -1f }) }
}

@Composable
private fun About(now: LibraryNow, heard: HeardSong?, onArtist: () -> Unit, onAlbum: () -> Unit, center: Boolean) =
    Column(horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            now.title.ifBlank { "Nothing playing" }, color = Ink, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = if (center) TextAlign.Center else TextAlign.Left
        )
        if (now.artist.isNotBlank()) Source(now.artist, "Go to the artist", onArtist)
        if (now.album.isNotBlank()) Source(now.album, "Go to the album", onAlbum)
        if (heard != null && heard.plays > 0) Text("Played ${if (heard.plays == 1) "once" else "${heard.plays} times"}", color = InkSoft, fontSize = 13.sp)
    }

/** A name with the arrow that leads there. */
@Composable
private fun Source(name: String, label: String, onClick: () -> Unit) = Row(
    Modifier.heightIn(min = 48.dp).clickable(remember { MutableInteractionSource() }, null, onClickLabel = label, role = Role.Button, onClick = onClick),
    Arrangement.spacedBy(7.dp), Alignment.CenterVertically
) {
    Text(name, Modifier.weight(1f, fill = false), InkSoft, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    val accent = LocalLook.current.accent
    Canvas(Modifier.size(15.dp)) {
        drawCircle(accent)
        translate(Offset(size.width * 0.28f, size.height * 0.26f)) { glyph(Glyph.FORWARD, Color.White, size * 0.48f) }
    }
}
