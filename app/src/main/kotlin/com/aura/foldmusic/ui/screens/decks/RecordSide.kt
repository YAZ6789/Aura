package com.aura.foldmusic.ui.screens.decks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LyricsService
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.ui.components.PictureTile
import com.aura.foldmusic.ui.components.SongCover
import com.aura.foldmusic.ui.components.SongRow
import com.aura.foldmusic.ui.components.queueing
import com.aura.foldmusic.ui.screens.CollectionTile
import com.aura.foldmusic.ui.screens.SyncedLyricsView
import com.aura.foldmusic.ui.screens.isOn
import com.aura.foldmusic.ui.screens.rememberPerson
import com.aura.foldmusic.ui.screens.softEnd
import com.aura.foldmusic.ui.screens.uniqueKeys
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private enum class Side { LYRICS, SONGS, ALBUMS }

/**
 * Beside the record on the open phone: the lyrics, the playlist it is from and more albums, one flick apart. A song
 * without lyrics shows its playlist instead, and the next one with lyrics brings them back, unless you turned to another
 * page yourself.
 */
@Composable
internal fun RecordSide(state: AuraUiState, controller: AuraController, design: TurntableDesign, modifier: Modifier, onAlbum: (LibraryCollection, LayoutCoordinates?) -> Unit) {
    val calm by controller.calmState.collectAsState() // only the lyrics follow the time
    val library by controller.spotify.state.collectAsState()
    val scope = rememberCoroutineScope()
    val sung = state.glowSettings.showLyrics
    val sides = remember(sung) { if (sung) Side.entries else Side.entries - Side.LYRICS }
    val silent = !state.isFetchingLyrics && state.currentLyrics.isEmpty()
    val pager = rememberPagerState(if (sung && silent) 1 else 0) { sides.size }

    // The page you turned to yourself stays
    var stays by rememberSaveable { mutableStateOf(false) }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    val byHand = remember { booleanArrayOf(false) }
    LaunchedEffect(dragged) { if (dragged) byHand[0] = true }
    LaunchedEffect(pager, sides) {
        snapshotFlow { pager.settledPage }.drop(1).collect { page ->
            if (!byHand[0]) return@collect
            byHand[0] = false
            stays = sides.getOrNull(page) != Side.LYRICS
            controller.haptics.faderDetent(controller.uiState.value.glowSettings.hapticControls)
        }
    }
    LaunchedEffect(state.currentTrack?.id, state.isFetchingLyrics, silent, sung) {
        if (sung && !stays && !state.isFetchingLyrics) pager.animateScrollToPage(if (silent) 1 else 0)
    }

    // The playlist or album that Aura started, as long as the song is from it; else what the music app says comes next
    val from = calm.startedFrom
    val list = remember(from, library.tracks, calm.currentTrack) { library.tracks[from]?.takeIf { songs -> songs.any { isOn(it, calm) } } }
    LaunchedEffect(from, library.isLoggedIn) { library.find(from)?.let(controller.spotify::visit) }

    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(48.dp), Arrangement.Center, Alignment.CenterVertically) {
            sides.forEachIndexed { i, side ->
                val name = when (side) {
                    Side.LYRICS -> "Lyrics"
                    Side.SONGS -> if (list != null) (if (from.startsWith("spotify:album:")) "This album" else "Playlist") else if (calm.upcomingTitle == "Up Next") "Up next" else "Recent"
                    Side.ALBUMS -> "Albums"
                }
                CrateTab(design, name, pager.currentPage == i, 12.dp) {
                    controller.haptics.faderDetent(state.glowSettings.hapticControls)
                    stays = side != Side.LYRICS
                    scope.launch { pager.animateScrollToPage(i) }
                }
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), pageSpacing = 24.dp, key = { sides[it] }) { page ->
            when (sides[page]) {
                Side.LYRICS -> SyncedLyricsView(state, controller, compactMode = true, Modifier, design.ink)
                Side.SONGS -> Songs(calm, library, controller, design, from.takeIf { list != null })
                Side.ALBUMS -> Albums(calm, library, controller, design, onAlbum)
            }
        }
    }
}

/** The songs of [from] with the one that is on in sight, or what comes next in the music app. */
@Composable
private fun Songs(state: AuraUiState, library: SpotifyLibraryState, controller: AuraController, design: TurntableDesign, from: String?) {
    fun click() = controller.haptics.mechanicalClick(state.glowSettings.hapticControls)
    val songs = from?.let { library.tracks[it] }
    if (songs != null) {
        val keys = remember(songs) { uniqueKeys(songs) { it.uri } }
        val list = rememberLazyListState(remember { (songs.indexOfFirst { isOn(it, state) } - 1).coerceAtLeast(0) })
        LazyColumn(Modifier.fillMaxSize().softEnd(), list, PaddingValues(bottom = 28.dp)) {
            item("name") { Name(library.find(from)?.title ?: "Liked Songs", design) }
            itemsIndexed(songs, key = { i, _ -> keys[i] }, contentType = { _, _ -> "song" }) { _, t ->
                SongRow(
                    t.title, t.artist, { click(); controller.playFromLibrary(from, t.uri) }, playing = isOn(t, state), onHold = controller.queueing(remember(t.uri) { t.asTrack() }), ink = design.ink,
                    cover = { PictureTile(t.artworkUrl, t.title, 44.dp) }
                )
            }
        }
        return
    }
    val next = state.upcomingTracks
    if (next.isEmpty()) return Quiet("Songs show up here as you play them.", design)
    val keys = remember(next) { uniqueKeys(next) { it.id } }
    LazyColumn(Modifier.fillMaxSize().softEnd(), contentPadding = PaddingValues(bottom = 28.dp)) {
        itemsIndexed(next, key = { i, _ -> keys[i] }, contentType = { _, _ -> "song" }) { _, t ->
            SongRow(t.title, t.artist, { click(); controller.selectTrack(t.id) }, ink = design.ink, cover = { SongCover(controller, t, 44.dp) })
        }
    }
}

/** More records by whoever is singing, and your own. A tap puts one on. */
@Composable
private fun Albums(state: AuraUiState, library: SpotifyLibraryState, controller: AuraController, design: TurntableDesign, onAlbum: (LibraryCollection, LayoutCoordinates?) -> Unit) {
    if (!library.isLoggedIn) return Quiet("Connect Spotify to see albums here", design) { controller.openSettings(SettingsCategory.MUSIC) }
    LaunchedEffect(Unit) { controller.spotify.refreshIfOld() }
    val track = state.currentTrack
    val name = remember(track?.artist) { LyricsService.normalizeArtist(track?.artist.orEmpty()) }
    val person = rememberPerson(name, library, controller)
    val theirs = remember(person, library.artistAlbums, track?.album) { person?.let { library.artistAlbums[it.uri] }.orEmpty().filterNot { it.title.equals(track?.album, true) } }
    val yours = remember(library.albums, theirs) { val seen = theirs.mapTo(HashSet()) { it.uri }; library.albums.filterNot { it.uri in seen } }
    if (theirs.isEmpty() && yours.isEmpty()) return Quiet(if (library.isLoading || person == null) "Looking for albums" else "No albums here yet", design)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val across = (maxWidth / 100.dp).toInt().coerceIn(2, 5)
        val gap = 12.dp
        val side = (maxWidth - gap * (across - 1)) / across
        LazyVerticalGrid(
            GridCells.Fixed(across), Modifier.fillMaxSize().softEnd(), contentPadding = PaddingValues(bottom = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(gap), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            records("More by $name", theirs, side, design, onAlbum)
            records("Your albums", yours, side, design, onAlbum)
        }
    }
}

private fun LazyGridScope.records(title: String, all: List<LibraryCollection>, side: Dp, design: TurntableDesign, onAlbum: (LibraryCollection, LayoutCoordinates?) -> Unit) {
    if (all.isEmpty()) return
    item(title, span = { GridItemSpan(maxLineSpan) }) { Name(title, design) }
    items(all, key = { it.uri }, contentType = { "record" }) { c ->
        val at = remember { arrayOfNulls<LayoutCoordinates>(1) }
        Box(Modifier.onGloballyPositioned { at[0] = it }) { CollectionTile(c.title, c.subtitle, c.artworkUrl, side, ink = design.ink) { onAlbum(c, at[0]) } }
    }
}

@Composable
private fun Name(text: String, design: TurntableDesign) =
    Text(text, Modifier.padding(start = 6.dp, top = 4.dp, bottom = 4.dp), color = design.inkSoft, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)

@Composable
private fun Quiet(text: String, design: TurntableDesign, onClick: (() -> Unit)? = null) = Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
    Text(text, Modifier.clickable(enabled = onClick != null) { onClick?.invoke() }.padding(14.dp), color = design.ink.copy(alpha = 0.80f), fontSize = 16.sp, textAlign = TextAlign.Center)
}
