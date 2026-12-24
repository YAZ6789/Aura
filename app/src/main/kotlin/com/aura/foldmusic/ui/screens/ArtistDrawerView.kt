package com.aura.foldmusic.ui.screens

import androidx.compose.runtime.key
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.LyricsService
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.CoverTile
import com.aura.foldmusic.ui.components.SongCover
import com.aura.foldmusic.ui.components.SongRow
import com.aura.foldmusic.ui.components.queueing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Release(val title: String, val note: String, val url: String?, val open: () -> Unit)

/** Songs by [name] in your own library, once each, with the list they are in. */
internal fun songsBy(name: String, tracks: Map<String, List<LibraryTrack>>): List<Pair<String, LibraryTrack>> {
    val seen = HashSet<String>()
    return tracks.entries.flatMap { (from, list) -> list.filter { it.mainArtist.equals(name, true) }.map { from to it } }.filter { seen.add(LyricsService.normalizeTitle(it.second.title).lowercase()) }
}

/** Who is singing: their picture, their songs in your library, what they are known for, and their records. Everything here plays. */
@Composable
fun ArtistDrawerView(state: AuraUiState, controller: AuraController, modifier: Modifier = Modifier) {
    val name = state.currentTrack?.artist?.let(LyricsService::normalizeArtist)?.takeIf { it.isNotBlank() }
    if (name == null) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("Play a song to meet its artist", color = Color.White.copy(alpha = 0.80f), fontSize = 18.sp)
        }
        return
    }
    key(name) { ArtistPage(name, state, controller, modifier) } // each artist starts clean: nothing of the last one stays
}

@Composable
private fun ArtistPage(name: String, state: AuraUiState, controller: AuraController, modifier: Modifier) {
    val context = LocalContext.current
    val library by controller.spotify.state.collectAsState()
    val profile = state.currentArtistProfile
    val person by produceState<LibraryCollection?>(library.artists.firstOrNull { it.title.equals(name, true) }, name) {
        value = controller.spotify.findArtist(name)?.also { controller.spotify.loadArtistAlbums(it.uri) }
    }
    val yours by produceState(emptyList<Pair<String, LibraryTrack>>(), name, library.tracks) {
        value = withContext(Dispatchers.Default) { songsBy(name, library.tracks) }.take(5)
    }
    // A picture of the artist when there is one, otherwise the cover that is on
    var face by remember(name) { mutableStateOf(AuraImageCache.peek(sharper(person?.artworkUrl) ?: person?.artworkUrl)) }
    LaunchedEffect(person) {
        val url = person?.artworkUrl ?: return@LaunchedEffect
        (AuraImageCache.load(context, sharper(url) ?: url) ?: AuraImageCache.load(context, url))?.let { face = it }
    }
    val known = profile?.topSongs.orEmpty().filter { s -> yours.none { LyricsService.normalizeTitle(it.second.title).equals(LyricsService.normalizeTitle(s.title), true) } }.take(5)
    val real = person?.let { library.artistAlbums[it.uri] }.orEmpty()
    val releases = if (real.isNotEmpty()) real.map { a -> Release(a.title, if (a.trackCount == 1) "Single" else "${a.trackCount} songs", a.artworkUrl) { controller.play(a) } }
    else profile?.albums.orEmpty().map { a -> Release(a.title.removeSuffix(" - Single"), listOf(a.subtitle, a.releaseDate).filter { it.isNotBlank() }.joinToString(", "), a.artworkUrl) { controller.playByName(a.title, name) } }
    fun click() = controller.haptics.mechanicalClick(state.glowSettings.hapticControls)

    LazyColumn(modifier.fillMaxSize().softEnd(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item("hero") {
            Box(Modifier.fillMaxWidth().heightIn(max = 290.dp).fillParentMaxHeight(0.52f)) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0.46f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                    }
                ) {
                    Crossfade(face ?: state.currentArtwork, animationSpec = tween(500), label = "face") { bmp ->
                        if (bmp != null && !bmp.isRecycled) Image(
                            remember(bmp) { bmp.asImageBitmap() }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = BiasAlignment(0f, -0.45f) // faces are above the middle
                        ) else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(state.albumPalette.take(2).map { it.composeColor }.let { if (it.size < 2) listOf(Color.Gray, Color.DarkGray) else it })))
                    }
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.40f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.60f))))
                }
                Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 8.dp, end = 6.dp), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        val shown = person?.title ?: profile?.name ?: name
                        val size = when { shown.length <= 12 -> 42; shown.length <= 20 -> 34; else -> 27 }
                        Text(
                            shown, color = Color.White, fontSize = size.sp, lineHeight = (size * 1.08f).sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.6).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            style = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.45f), blurRadius = 24f))
                        )
                        profile?.genre?.takeIf { it.isNotBlank() }?.let { Text(it, Modifier.padding(top = 2.dp), color = Color.White.copy(alpha = 0.80f), fontSize = 16.sp) }
                    }
                    Box(
                        Modifier.padding(bottom = 4.dp).clip(CircleShape).background(Color.White).clickable(onClickLabel = "Play $name") {
                            click()
                            person?.let { controller.play(it) } ?: controller.playByName("", name)
                        }.padding(17.dp)
                    ) { AuraIcon(AuraIcons.Play, "Play $name", tint = Color.Black, size = 24.dp) }
                }
            }
        }
        if (yours.isNotEmpty()) {
            item("yours") { Heading("In your library") }
            items(yours, key = { "y" + it.second.uri }) { (from, t) ->
                val song = remember(t.uri) { t.asTrack() }
                SongRow(
                    t.title, t.album, { click(); controller.playFromLibrary(from, t.uri) }, playing = t.title.equals(state.currentTrack?.title, true),
                    onHold = controller.queueing(song), cover = { SongCover(controller, song, 54.dp) }
                )
            }
        }
        if (known.isNotEmpty()) {
            item("known") { Heading("Popular") }
            items(known, key = { "k" + it.id }) { s ->
                val song = remember(s.id) { Track(id = s.id, title = s.title, artist = name, album = s.album, duration = 0.0, remoteArtworkUrl = s.artworkUrl) }
                SongRow(
                    s.title, listOf(s.album.removeSuffix(" - Single").takeIf { !it.equals(s.title, true) }.orEmpty(), s.year).filter { it.isNotBlank() }.joinToString(", "),
                    { click(); controller.playByName(s.title, name) }, playing = s.title.equals(state.currentTrack?.title, true),
                    onHold = controller.queueing(song), cover = { SongCover(controller, song, 54.dp) }
                )
            }
        }
        if (releases.isNotEmpty()) {
            item("albums") { Heading("Albums and singles") }
            item("covers") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
                    items(releases) { r ->
                        Column(Modifier.width(136.dp).clip(RoundedCornerShape(14.dp)).clickable { click(); r.open() }) {
                            var art by remember(r.url) { mutableStateOf(AuraImageCache.peek(r.url)) }
                            LaunchedEffect(r.url) { if (art == null && r.url != null) art = AuraImageCache.load(context, r.url) }
                            CoverTile(art, r.title, 136.dp, corner = 12.dp)
                            Text(r.title, Modifier.padding(top = 8.dp, start = 2.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(r.note, Modifier.padding(start = 2.dp, bottom = 4.dp), color = Color.White.copy(alpha = 0.66f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        if (yours.isEmpty() && known.isEmpty() && releases.isEmpty()) item("quiet") {
            Text(if (state.isFetchingLyrics) "Looking up their music" else "Nothing more about this artist was found.", Modifier.padding(horizontal = 8.dp, vertical = 24.dp), color = Color.White.copy(alpha = 0.72f), fontSize = 16.sp)
        }
    }
}

@Composable
private fun Heading(text: String) = Text(text, Modifier.padding(start = 6.dp, top = 24.dp, bottom = 6.dp), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
