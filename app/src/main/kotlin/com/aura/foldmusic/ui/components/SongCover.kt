package com.aura.foldmusic.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController

/** The cover of [track], from wherever it can be found; until then a quiet tile with a note. */
@Composable
fun SongCover(controller: AuraController, track: Track, size: Dp, modifier: Modifier = Modifier, corner: Dp = 8.dp) {
    var art by remember(track.title, track.artist) { mutableStateOf(controller.details.peekCover(track)) }
    LaunchedEffect(track.title, track.artist) { if (art == null) art = controller.details.findCover(track) }
    CoverTile(art, track.title, size, modifier, corner)
}

/** The picture at [url], for things that aren't songs or that tell where theirs is. */
@Composable
fun PictureTile(url: String?, title: String, size: Dp, modifier: Modifier = Modifier, corner: Dp = 8.dp) {
    val context = LocalContext.current
    var art by remember(url) { mutableStateOf(AuraImageCache.peek(url)) }
    LaunchedEffect(url) { if (art == null && url != null) art = AuraImageCache.load(context, url) }
    CoverTile(art, title, size, modifier, corner)
}

@Composable
fun CoverTile(art: Bitmap?, title: String, size: Dp, modifier: Modifier = Modifier, corner: Dp = 8.dp) {
    val hue = Math.floorMod(title.hashCode(), 360).toFloat()
    Box(
        modifier.size(size).clip(RoundedCornerShape(corner)).background(Brush.linearGradient(listOf(Color.hsv(hue, 0.28f, 0.44f), Color.hsv((hue + 24) % 360f, 0.40f, 0.26f)))),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(art?.takeIf { !it.isRecycled }, animationSpec = tween(260), label = "cover") { bmp ->
            if (bmp != null) Image(remember(bmp) { bmp.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { AuraIcon(AuraIcons.Music, null, tint = Color.White.copy(alpha = 0.55f), size = size * 0.42f) }
        }
    }
}

/** What holding [song] in a list does: it goes into Spotify's queue. Null while you aren't logged in. */
fun AuraController.queueing(song: Track): (() -> Unit)? = if (spotify.state.value.isLoggedIn) ({ addToQueue(song) }) else null

/** A song's line: a tap plays it, holding it adds it to the queue. */
fun Modifier.songTouch(onHold: (() -> Unit)?, onClick: () -> Unit): Modifier =
    combinedClickable(onClickLabel = "Play", onLongClickLabel = "Add to queue", onLongClick = onHold, hapticFeedbackEnabled = false, onClick = onClick)

/** One song in a list on the inner screen: its cover, its name and who it is by. No boxes, the covers carry it. */
@Composable
fun SongRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    playing: Boolean = false,
    onHold: (() -> Unit)? = null,
    ink: Color = Color.White,
    cover: @Composable () -> Unit,
    end: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).songTouch(onHold, onClick).padding(horizontal = 6.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        cover()
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, fontSize = 16.sp, fontWeight = if (playing) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) Text(subtitle, color = ink.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        end()
    }
}
