package com.aura.foldmusic.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.MusicPlace
import com.aura.foldmusic.services.MusicShelf
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.GlassCircleButton
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.PictureTile
import com.aura.foldmusic.ui.components.SongRow
import com.aura.foldmusic.ui.components.queueing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Quiet = Color.White.copy(alpha = 0.66f)

/** Your music in the mini and the big player: playlists, artists and albums, or the search, and whatever was opened from there. */
@Composable
internal fun MusicBrowser(state: AuraUiState, controller: AuraController, search: Boolean) {
    val library by controller.spotify.state.collectAsState()
    val pages = state.musicPages[if (search) StageRightPanel.SEARCH else StageRightPanel.MUSIC].orEmpty()
    fun click() = controller.haptics.mechanicalClick(state.glowSettings.hapticControls)
    val back = { click(); controller.browseBack() }
    val open = { page: MusicPlace -> click(); controller.browse(page) }
    BackHandler(pages.isNotEmpty() && LocalSeen.current, back)

    val kept = rememberSaveableStateHolder() // Back finds each page where it was left
    AnimatedContent(
        pages, contentKey = { it.size to it.lastOrNull() }, label = "music",
        transitionSpec = {
            val way = if (targetState.size >= initialState.size) 1 else -1
            (fadeIn(tween(240, delayMillis = 50)) + slideInHorizontally(spring(0.9f, 380f)) { it / 7 * way }) togetherWith (fadeOut(tween(150)) + slideOutHorizontally(tween(220)) { -it / 10 * way })
        }
    ) { shown ->
        kept.SaveableStateProvider("${shown.size} ${shown.lastOrNull()}") {
            when (val page = shown.lastOrNull()) {
                null -> if (search) SearchPage(state, library, controller, open) else ShelvesPage(state, library, controller, open)
                is MusicPlace.Songs -> SongsPage(page.of, state, library, controller, back)
                is MusicPlace.Album -> {
                    var album by remember { mutableStateOf<LibraryCollection?>(null) }
                    var looked by remember { mutableStateOf(false) }
                    LaunchedEffect(page) { album = controller.spotify.findAlbum(page.title, page.artist); looked = true }
                    album?.let { SongsPage(it, state, library, controller, back) } ?: Column {
                        BackKey(back)
                        Words(if (!looked) "Looking for ${page.title}" else if (library.isLoggedIn) "${page.title} wasn't found on Spotify." else "Connect Spotify in Settings to see albums.")
                    }
                }
                is MusicPlace.Artist -> key(page.name) { ArtistPage(page.name, state, controller, back, open) }
            }
        }
    }
}

@Composable
private fun Words(text: String) = Text(text, Modifier.padding(horizontal = 8.dp, vertical = 20.dp), color = Color.White.copy(alpha = 0.76f), fontSize = 16.sp, lineHeight = 22.sp)

@Composable
internal fun BackKey(onBack: () -> Unit, modifier: Modifier = Modifier) = Box(
    modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack), contentAlignment = Alignment.Center
) { AuraIcon(AuraIcons.Back, "Back", size = 24.dp) }

@Composable
private fun Connect(what: String, controller: AuraController) = Column(Modifier.padding(horizontal = 8.dp, vertical = 14.dp), Arrangement.spacedBy(16.dp)) {
    Text(what, color = Color.White.copy(alpha = 0.80f), fontSize = 16.sp, lineHeight = 22.sp)
    Text(
        "Connect Spotify", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(CircleShape).background(Color.White).clickable { controller.triggerControlHaptic(); controller.openSettings(SettingsCategory.MUSIC) }.padding(horizontal = 22.dp, vertical = 14.dp)
    )
}

// ---- Playlists, artists and albums -----------------------------------------------------------------------------------

private val Liked = LibraryCollection(SpotifyLibrary.LIKED, SpotifyLibrary.LIKED, "Liked Songs")

@Composable
private fun ShelvesPage(state: AuraUiState, library: SpotifyLibraryState, controller: AuraController, onOpen: (MusicPlace) -> Unit) = Column(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(start = 2.dp)) {
        MusicShelf.entries.forEach { s ->
            val ink by animateColorAsState(Color.White.copy(alpha = if (s == state.musicShelf) 1f else 0.50f), tween(220), label = "shelf")
            Text(
                s.title, color = ink, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.selectable(s == state.musicShelf, remember { MutableInteractionSource() }, null, role = Role.Tab) { controller.triggerControlHaptic(); controller.showMusic(s) }.padding(start = 4.dp, end = 18.dp, top = 10.dp, bottom = 12.dp)
            )
        }
    }
    if (!library.isLoggedIn) { Connect("Your playlists, artists and albums from Spotify can live here.", controller); return@Column }
    Crossfade(state.musicShelf, Modifier.weight(1f), tween(240), label = "shelves") { shelf ->
        val all = remember(shelf, library.playlists, library.artists, library.albums, library.tracks[SpotifyLibrary.LIKED]) {
            when (shelf) {
                MusicShelf.PLAYLISTS -> listOf(Liked.copy(trackCount = library.tracks[SpotifyLibrary.LIKED]?.size ?: 0)) + library.playlists
                MusicShelf.ARTISTS -> library.artists.sortedBy { it.title.lowercase() }
                MusicShelf.ALBUMS -> library.albums
            }
        }
        if (all.isEmpty()) { Words(if (library.isLoading) "Loading" else library.error ?: "Nothing here yet. What you save or follow in Spotify comes by itself."); return@Crossfade }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val across = (maxWidth / 128.dp).toInt().coerceIn(2, 6)
            val size = (maxWidth - 14.dp * (across - 1)) / across
            LazyVerticalGrid(
                GridCells.Fixed(across), Modifier.fillMaxSize().softEnd(), contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(all, key = { it.uri }, contentType = { "tile" }) { c ->
                    CollectionTile(c, size, round = shelf == MusicShelf.ARTISTS) { onOpen(if (shelf == MusicShelf.ARTISTS) MusicPlace.Artist(c.title) else MusicPlace.Songs(c)) }
                }
            }
        }
    }
}

/** A picture with its name under it: a playlist, an album or an artist. */
@Composable
internal fun CollectionTile(c: LibraryCollection, size: Dp, round: Boolean = false, onClick: () -> Unit) = CollectionTile(c.title, c.subtitle, c.artworkUrl, size, round, c.uri == SpotifyLibrary.LIKED, onClick)

@Composable
internal fun CollectionTile(title: String, note: String, url: String?, size: Dp, round: Boolean = false, liked: Boolean = false, onClick: () -> Unit) = Column(
    Modifier.width(size).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick), horizontalAlignment = if (round) Alignment.CenterHorizontally else Alignment.Start
) {
    if (liked) HeartTile(size) else PictureTile(url, title, size, corner = if (round) size / 2 else 10.dp)
    Text(title, Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (!round) Text(note, Modifier.padding(start = 2.dp, bottom = 4.dp), color = Quiet, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** Liked Songs have no picture of their own. */
@Composable
private fun HeartTile(size: Dp) = Box(
    Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF6B8B), Color(0xFFC9266B), Color(0xFF5B2BA8)))), contentAlignment = Alignment.Center
) { AuraIcon(AuraIcons.HeartFilled, null, size = size * 0.40f) }

// ---- One playlist or album -------------------------------------------------------------------------------------------

@Composable
private fun SongsPage(of: LibraryCollection, state: AuraUiState, library: SpotifyLibraryState, controller: AuraController, onBack: () -> Unit) {
    LaunchedEffect(of.uri, library.isLoggedIn) { controller.spotify.visit(of) }
    val songs = library.tracks[of.uri]
    val album = of.uri.startsWith("spotify:album:")
    fun play(track: String?, shuffle: Boolean = false) {
        controller.haptics.mechanicalClick(state.glowSettings.hapticControls)
        controller.playFromLibrary(of.uri, track, shuffle)
    }
    // The same song can be in a playlist twice, and a list can't have the same key twice
    val keys = remember(songs) { val seen = HashMap<String, Int>(); songs.orEmpty().map { "${it.uri}#${seen.merge(it.uri, 1, Int::plus)}" } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BackKey(onBack)
            if (of.uri == SpotifyLibrary.LIKED) HeartTile(68.dp) else PictureTile(of.artworkUrl, of.title, 68.dp, corner = 10.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(of.title, color = Color.White, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val count = songs?.size ?: of.trackCount
                Text(listOf(of.subtitle, if (count == 1) "1 song" else if (count > 0) "$count songs" else "").filter { it.isNotBlank() }.joinToString(", "), color = Quiet, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            GlassCircleButton(AuraIcons.Shuffle.vector, "Shuffle ${of.title}", 48.dp, 20.dp, onClick = { play(null, shuffle = true) })
            Spacer(Modifier.width(8.dp))
            GlassCircleButton(AuraIcons.Play.vector, "Play ${of.title}", 48.dp, 22.dp, isActive = true, onClick = { play(null) })
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().softEnd(), contentPadding = PaddingValues(bottom = 40.dp)) {
            library.notes[of.uri]?.let { item("note") { Words(it) } }
            if (songs.isNullOrEmpty() && library.notes[of.uri] == null) item("wait") { Words(if (songs == null || of.uri in library.loading) "Loading" else "No songs in here yet") }
            itemsIndexed(songs.orEmpty(), key = { i, _ -> keys[i] }, contentType = { _, _ -> "song" }) { i, t ->
                val song = remember(t.uri) { t.asTrack() }
                SongRow(
                    t.title, t.artist, { play(t.uri) }, playing = isOn(t, state), onHold = controller.queueing(song),
                    cover = {
                        if (album) Text("${i + 1}", Modifier.width(34.dp), color = Quiet, fontSize = 15.sp, textAlign = TextAlign.Center) // its cover is above, the same for all
                        else PictureTile(t.artworkUrl, t.title, 50.dp)
                    }
                )
            }
        }
    }
}

private fun isOn(t: LibraryTrack, state: AuraUiState) = state.currentTrack?.let { it.title.equals(t.title, true) && it.artist.contains(t.mainArtist, true) } == true

// ---- Search ----------------------------------------------------------------------------------------------------------

@Composable
private fun SearchPage(state: AuraUiState, library: SpotifyLibraryState, controller: AuraController, onOpen: (MusicPlace) -> Unit) {
    var words by rememberSaveable { mutableStateOf(state.searchWords) }
    val focus = LocalFocusManager.current
    val field = remember { FocusRequester() }
    val seen = LocalSeen.current
    LaunchedEffect(seen) { if (seen && words.isEmpty() && library.isLoggedIn) field.requestFocus() }
    LaunchedEffect(words, library.isLoggedIn) {
        val asked = words
        controller.search(asked)
        delay(350) // until the typing pauses
        controller.spotify.search(asked)
    }
    val yours by produceState(emptyList<Pair<String, LibraryTrack>>(), words, library.tracks) { value = withContext(Dispatchers.Default) { searchLibrary(words, library.tracks) } }
    fun click() { focus.clearFocus(); controller.haptics.mechanicalClick(state.glowSettings.hapticControls) }

    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            words, { words = it }, Modifier.fillMaxWidth().height(48.dp).focusRequester(field).semantics { contentDescription = "Search Spotify" }, singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 17.sp), cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            decorationBox = { text ->
                Row(Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.15f)).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    AuraIcon(AuraIcons.Search, null, tint = Color.White.copy(alpha = 0.80f), size = 20.dp)
                    Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        if (words.isEmpty()) Text("Songs, artists, albums, playlists", color = Quiet, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        text()
                    }
                    if (words.isNotEmpty()) Box(Modifier.size(48.dp).clip(CircleShape).clickable { words = ""; field.requestFocus() }, contentAlignment = Alignment.Center) { AuraIcon(AuraIcons.Close, "Clear", size = 18.dp) }
                }
            }
        )
        if (!library.isLoggedIn) { Connect("To search all of Spotify, connect it once.", controller); return@Column }
        val asked = words.trim()
        val found = library.found?.takeIf { it.words == asked }
        val songs = remember(yours, found) { yours.map { it.second } + found?.songs.orEmpty().filter { s -> yours.none { it.second.uri == s.uri } } }
        var all by remember(asked) { mutableStateOf(false) }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().softEnd(), contentPadding = PaddingValues(bottom = 40.dp)) {
            if (found?.failed == true) item("failed") { Words("Spotify can't be reached. These are the songs you have already.") }
            else if (found?.isEmpty == true && songs.isEmpty()) item("none") { Words("Nothing found for “$asked”") }
            items(if (all) songs else songs.take(4), key = { it.uri }, contentType = { "song" }) { t ->
                val song = remember(t.uri) { t.asTrack() }
                SongRow(
                    t.title, t.artist, { click(); yours.firstOrNull { it.second.uri == t.uri }?.let { controller.playFromLibrary(it.first, t.uri) } ?: controller.play(t) }, Modifier.animateItem(),
                    playing = isOn(t, state), onHold = controller.queueing(song), cover = { PictureTile(t.artworkUrl, t.title, 50.dp) }
                )
            }
            if (!all && songs.size > 4) item("more") {
                Text("More songs", Modifier.clip(CircleShape).clickable { all = true }.padding(horizontal = 14.dp, vertical = 14.dp), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
            if (found != null) {
                tiles("Artists", found.artists, round = true) { click(); onOpen(MusicPlace.Artist(it.title)) }
                tiles("Albums", found.albums) { click(); onOpen(MusicPlace.Songs(it)) }
                tiles("Playlists", found.playlists) { click(); onOpen(MusicPlace.Songs(it)) }
            }
        }
    }
}

private fun LazyListScope.tiles(title: String, all: List<LibraryCollection>, round: Boolean = false, onOpen: (LibraryCollection) -> Unit) {
    if (all.isEmpty()) return
    item(title) {
        Heading(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(horizontal = 6.dp)) {
            items(all, key = { it.uri }) { c -> CollectionTile(c, 112.dp, round) { onOpen(c) } }
        }
    }
}

/** Songs you have with all of [words] in them, those whose name starts that way first; each with the list it is in. */
internal fun searchLibrary(words: String, tracks: Map<String, List<LibraryTrack>>): List<Pair<String, LibraryTrack>> {
    val asked = words.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    if (asked.isEmpty()) return emptyList()
    val seen = HashSet<String>()
    return tracks.entries.flatMap { (from, songs) ->
        songs.filter { t -> val text = "${t.title} ${t.artist} ${t.album}".lowercase(); asked.all { it in text } && seen.add(t.uri) }.map { from to it }
    }.sortedByDescending { it.second.title.lowercase().startsWith(asked[0]) }.take(20)
}
