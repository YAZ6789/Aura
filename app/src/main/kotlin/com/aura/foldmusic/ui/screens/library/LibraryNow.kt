package com.aura.foldmusic.ui.screens.library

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.aura.foldmusic.R
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.ui.components.artSpot
import com.aura.foldmusic.ui.screens.settings.glyph

// The song that is on, as a page of the window: its cover, a like, and its words

/**
 * The cover large with the words beside it, or above them where the page is narrow. [words] shows the lyrics; [onArtist] and
 * [onAlbum] go to where the song comes from, as the little arrows in the lists always did.
 */
@Composable
internal fun NowPage(now: LibraryNow, unfolded: Boolean, actions: LibraryActions, feel: Feel, words: @Composable (Modifier) -> Unit, onArtist: () -> Unit, onAlbum: () -> Unit, modifier: Modifier) {
    val look = LocalLook.current
    BoxWithConstraints(modifier.background(Brush.verticalGradient(listOf(look.paper, look.paperLow)))) {
        val wide = maxWidth > 560.dp
        val across = maxWidth
        val tall = maxHeight
        if (wide) Row(Modifier.fillMaxSize()) {
            val side = across * 0.48f
            Column(Modifier.width(side).fillMaxHeight()) {
                Heading("Now Playing")
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    val size = minOf(side - 56.dp, (tall - 250.dp).coerceAtLeast(120.dp))
                    Cover(now, size, unfolded)
                    Reflection(now, size)
                    About(now, actions, feel, onArtist, onAlbum, center = true)
                }
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(look.line))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Heading("Lyrics")
                words(Modifier.weight(1f).padding(start = 22.dp, end = 18.dp))
            }
        } else Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(18.dp), Alignment.CenterVertically) {
                Cover(now, minOf(across * 0.42f, tall * 0.36f), unfolded)
                Box(Modifier.weight(1f)) { About(now, actions, feel, onArtist, onAlbum, center = false) }
            }
            Heading("Lyrics", above = true)
            words(Modifier.weight(1f).padding(start = 18.dp, end = 16.dp))
        }
    }
}

@Composable
private fun Heading(text: String, above: Boolean = false) = Box(
    Modifier.fillMaxWidth().height(34.dp).background(LocalLook.current.header).underlined(LocalLook.current.groove)
        .then(if (above) LocalLook.current.groove.let { c -> Modifier.drawBehind { drawLine(c, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) } } else Modifier).padding(horizontal = 12.dp),
    Alignment.CenterStart
) { Text(text, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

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
private fun About(now: LibraryNow, actions: LibraryActions, feel: Feel, onArtist: () -> Unit, onAlbum: () -> Unit, center: Boolean) =
    Column(horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
        Text(
            now.title.ifBlank { "Nothing playing" }, color = Ink, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = if (center) TextAlign.Center else TextAlign.Left
        )
        if (now.artist.isNotBlank()) Source(now.artist, "Go to the artist", onArtist)
        if (now.album.isNotBlank()) Source(now.album, "Go to the album", onAlbum)
        if (now.canLike) GelButton(
            if (now.liked == true) "Liked" else "Like", Glyph.HEART, Modifier.semantics { contentDescription = if (now.liked == true) "Remove from Liked Songs" else "Add to Liked Songs" },
            glyphInk = if (now.liked == true) Color(0xFFE0303F) else null
        ) { feel.key(); actions.like() }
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
