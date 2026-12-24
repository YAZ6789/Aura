package com.aura.foldmusic.ui.screens.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.foldmusic.models.LibraryLayout
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraHaptics
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.LyricsService
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.Spill
import com.aura.foldmusic.ui.components.rememberPosition
import com.aura.foldmusic.ui.screens.SyncedLyricsView
import com.aura.foldmusic.ui.screens.canLike
import com.aura.foldmusic.ui.screens.decks.DeckTexture
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The Spotify library in the style of an early desktop jukebox. */
@Composable
fun LibraryView(state: AuraUiState, controller: AuraController, isUnfolded: Boolean) {
    val library by controller.spotify.state.collectAsStateWithLifecycle()
    val track = state.currentTrack
    val seen = LocalSeen.current
    val artwork = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val now = LibraryNow(
        track?.title.orEmpty(), track?.artist.orEmpty(), track?.album.orEmpty(), if (track == null) 0.0 else state.duration,
        state.isPlaying, state.volume, artwork, if (state.hasLiveQueue || track == null) "Up Next" else state.upcomingTitle,
        state.isLiked, canLike(state, controller), state.isShuffleEnabled, state.isRepeatEnabled, state.canShuffle || canLike(state, controller)
    )
    val queue = remember(state.tracks, state.currentIndex, state.externalQueue, state.activeSource) {
        (listOfNotNull(state.currentTrack) + state.upcomingTracks).distinctBy { it.id }
    }
    val live = controller.uiState.collectAsStateWithLifecycle()
    val position = rememberPosition(controller, state.currentTime)
    var show by rememberSaveable { mutableStateOf(false) }
    var ipod by rememberSaveable { mutableStateOf(false) }
    val month by controller.stats.month.collectAsStateWithLifecycle()
    val smart by produceState(SmartLists(), library.tracks, month) { value = controller.stats.everything().let { all -> withContext(Dispatchers.Default) { SmartLists.of(library, all) } } }
    val actions = remember(controller) {
        object : LibraryActions {
            override fun play(collection: String, track: String?, shuffle: Boolean) = controller.playFromLibrary(collection, track, shuffle)
            override fun playQueued(id: String) = controller.selectTrack(id)
            override fun play(found: LibraryTrack) = controller.play(found)
            override fun play(songs: List<LibraryTrack>, from: LibraryTrack?, shuffle: Boolean) = controller.play(songs, from, shuffle)
            override fun like() = controller.toggleLike()
            override fun shuffle() = controller.toggleShuffle()
            override fun repeat() = controller.toggleRepeat()
            override fun layout(layout: LibraryLayout) = controller.updateGlowSettings { it.copy(libraryLayout = layout) }
            override fun art(on: Boolean) = controller.updateGlowSettings { it.copy(libraryArt = on) }
            override fun lyrics(on: Boolean) = controller.updateGlowSettings { it.copy(libraryLyrics = on) }
            override fun visualizer() { show = true }
            override fun ipod() { ipod = !ipod }
            override suspend fun artist(name: String) = controller.spotify.findArtist(LyricsService.normalizeArtist(name))?.also(controller.spotify::visit)?.uri
            override suspend fun album(title: String, artist: String) = controller.spotify.findAlbum(title, artist)?.also(controller.spotify::visit)?.uri
            override suspend fun search(words: String) = controller.spotify.search(words)
            override fun dark(on: Boolean) = controller.updateGlowSettings { it.copy(libraryDark = on) }
            override fun settings() = controller.openSettings(SettingsCategory.INNER_ITUNES.takeIf { isUnfolded })
            override fun queue(track: LibraryTrack) = controller.addToQueue(track.asTrack())
            override fun load(collection: String) = controller.spotify.loadTracks(collection)
            override fun refresh() = controller.spotify.refresh()
            override fun clearError() = controller.spotify.clearError()
            override fun openInSpotify(uri: String) { controller.spotify.openInSpotify(uri) }
            override fun connect() = controller.openSettings(SettingsCategory.MUSIC)
            override fun togglePlay() = controller.togglePlayPause()
            override fun next() = controller.nextTrack()
            override fun previous() = controller.previousTrack()
            override fun scrubStart() = controller.beginScrubbing()
            override fun scrub(ratio: Float) = controller.scrubPreview(ratio)
            override fun scrubEnd(ratio: Float) = controller.endScrubbing(ratio)
            override fun volume(level: Float) = controller.updateVolume(level)
            override fun close() = controller.closeLibrary()
        }
    }
    LaunchedEffect(library.isLoggedIn) { if (library.isLoggedIn) controller.spotify.refreshIfOld() }
    val gs = state.glowSettings
    Spill(gs.libraryDark, { if (it) Color(0xFF141517) else Color.White }) { dark ->
        CompositionLocalProvider(LocalLook provides if (dark) DarkLook else ClassicLook) {
            LibraryContent(
                library, queue, now, { position.doubleValue }, actions, isUnfolded, controller.haptics, gs.hapticControls, smart = smart,
                chosen = if (isUnfolded) gs.libraryLayout else null, art = gs.libraryArt, lyrics = gs.libraryLyrics, ipodIsUp = ipod
            ) { m ->
                // Out of sight, the words wait where they are
                SyncedLyricsView(if (seen) live.value else state, controller, compactMode = true, m, Ink)
            }
        }
        if (isUnfolded) DockedIpod(ipod, controller) { ipod = false }
        if (isUnfolded) Visualizer(show, state) { show = false }
    }
}

@Composable
internal fun LibraryContent(
    library: SpotifyLibraryState,
    queue: List<Track>,
    now: LibraryNow,
    time: () -> Double,
    actions: LibraryActions,
    isUnfolded: Boolean,
    haptics: AuraHaptics? = null,
    hapticsOn: Boolean = false,
    startPath: List<String> = emptyList(),
    startBrowse: Boolean = false,
    startSearch: String = "",
    smart: SmartLists = SmartLists(),
    /** How songs are shown, where that is kept; null leaves it to the window itself. */
    chosen: LibraryLayout? = null,
    art: Boolean = true,
    lyrics: Boolean = false,
    ipodIsUp: Boolean = false,
    words: @Composable (Modifier) -> Unit = {}
) {
    val feel = remember(haptics, hapticsOn) { Feel(haptics, hapticsOn) }
    val focus = LocalFocusManager.current
    val look = LocalLook.current

    /** Where we are: a source, and after it the album or artist opened from there. Empty means the source list (outer screen). */
    var savedPath by rememberSaveable { mutableStateOf(startPath.joinToString("\n")) }
    var ownLayout by rememberSaveable { mutableStateOf(LibraryLayout.LIST) }
    var browse by rememberSaveable { mutableStateOf(startBrowse) }
    var query by rememberSaveable { mutableStateOf(startSearch) }
    var forward by remember { mutableStateOf(true) }

    val home = if (library.isLoggedIn) LIKED else QUEUE
    val path = savedPath.split("\n").filter { it.isNotEmpty() }.let { if (it.isEmpty() && isUnfolded) listOf(home) else it }
    val key = path.lastOrNull()
    val layout = chosen ?: ownLayout
    var foot by remember { mutableStateOf(Foot()) }

    fun go(next: List<String>, isForward: Boolean) {
        focus.clearFocus()
        forward = isForward
        savedPath = next.joinToString("\n")
        query = ""
    }

    val back: () -> Unit = {
        feel.tap()
        when {
            query.isNotEmpty() -> { query = ""; focus.clearFocus() }
            path.size > 1 || (path.isNotEmpty() && !isUnfolded) -> go(path.dropLast(1), false)
            else -> actions.close()
        }
    }
    // The window over the outer screen closes in the end; on the inner screen there is nothing behind it
    BackHandler(LocalSeen.current && (!isUnfolded || query.isNotEmpty() || path.size > 1), back)

    LaunchedEffect(key, library.isLoggedIn, library.isLoading) {
        if (library.isLoggedIn) when (key) {
            null, NOW, QUEUE, ALBUMS, ARTISTS -> Unit
            ALL, TOP, RECENT, ADDED -> actions.load(LIKED)
            else -> actions.load(key)
        }
    }

    LaunchedEffect(query, library.isLoggedIn) {
        val asked = query
        if (asked.isNotBlank()) { delay(350); actions.search(asked) } // once the typing pauses
    }
    val scope = rememberCoroutineScope()
    fun follow(find: suspend () -> String?) { feel.tap(); scope.launch { find()?.let { go(path.ifEmpty { listOf(NOW) } + it, true) } ?: feel.bump() } }
    val showNow = { feel.tap(); go(listOf(NOW), false) }

    val comes = remember(queue) { queueLines(queue.drop(1)) }
    val heardNow = remember(smart, now.title, now.artist) { if (now.title.isBlank()) null else smart.named(now.title, now.artist) }
    if (key == NOW && query.isBlank()) SideEffect { foot = Foot(if (comes.isEmpty()) "" else libraryTotals(comes)) }

    val pane: @Composable (String, Modifier) -> Unit = { k, m ->
        if (k == NOW && query.isBlank()) NowPage(now, heardNow, comes, lyrics, isUnfolded, actions, feel, words, { follow { actions.artist(now.artist) } }, { follow { actions.album(now.album, now.artist) } }, m)
        else LibraryPane(
            k, library, queue, now, actions, feel, isUnfolded, layout, { feel.tap(); if (chosen == null) ownLayout = it else actions.layout(it) }, smart, { if (k == key || query.isNotBlank()) foot = it }, browse, { feel.tap(); browse = !browse },
            query, canGoBack = isUnfolded && path.size > 1, onBack = back, onOpen = { feel.tap(); go(path.ifEmpty { listOf(ALL) } + it, true) }, modifier = m
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .brushedMetal()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
    ) {
        if (isUnfolded) {
            BoxWithConstraints(Modifier.weight(1f)) {
                val wide = maxWidth > 800.dp
                val most = if (wide) maxHeight * 0.24f else 208.dp
                Column(Modifier.fillMaxSize()) {
                    Toolbar(now, time, actions, feel, wide, query, showNow) { query = it }
                    Row(Modifier.weight(1f).padding(horizontal = 8.dp).border(1.dp, look.groove)) {
                        Column(Modifier.width(if (wide) 224.dp else 208.dp).fillMaxHeight().background(look.source)) {
                            SourceList(library, now, smart.top.isNotEmpty(), path.firstOrNull().takeIf { query.isBlank() }, false, actions, feel, Modifier.weight(1f)) { go(listOf(it), true) }
                            NowPlayingArt(now, art && now.title.isNotBlank() && key != NOW, most, showNow)
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(look.groove))
                        Sliding(key ?: home, forward, Modifier.weight(1f).fillMaxHeight()) { pane(it, Modifier.fillMaxSize()) }
                    }
                    WindowFoot(foot, now, art, ipodIsUp, actions, feel)
                }
            }
        } else {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (key != null) MetalButton("Back", Glyph.BACK, onClick = back) else Spacer(Modifier.width(48.dp))
                MetalTitle(if (key == null) "Library" else remember(key, library, now.queueTitle) { libraryPage(key, library, emptyList(), now.queueTitle).title }, Modifier.weight(1f))
                MetalButton("Close library", Glyph.CLOSE) { feel.tap(); actions.close() }
            }
            SearchField(query, Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 8.dp)) { query = it }
            Sliding(
                if (key == null && query.isNotBlank()) ALL else key ?: "", forward,
                Modifier.weight(1f).fillMaxWidth().border(1.dp, look.groove)
            ) { k ->
                if (k.isEmpty()) SourceList(library, now, smart.top.isNotEmpty(), null, true, actions, feel, Modifier.fillMaxSize().background(look.source)) { go(listOf(it), true) }
                else pane(k, Modifier.fillMaxSize())
            }
            CompactPlayer(now, time, actions, feel, showNow)
        }
    }
}

@Composable
private fun Sliding(target: String, forward: Boolean, modifier: Modifier, content: @Composable (String) -> Unit) {
    val kept = rememberSaveableStateHolder() // Back finds each page where it was left
    AnimatedContent(
        target, modifier.clipToBounds(), label = "pane",
        transitionSpec = {
            val way = if (forward) 1 else -1
            val move = spring<IntOffset>(dampingRatio = 0.92f, stiffness = 420f)
            (slideInHorizontally(move) { it * way } + fadeIn(tween(160))) togetherWith (slideOutHorizontally(move) { -it * way / 3 } + fadeOut(tween(220)))
        }
    ) { page -> kept.SaveableStateProvider(page) { content(page) } }
}

@Composable
private fun SourceList(
    library: SpotifyLibraryState, now: LibraryNow, hasHeard: Boolean, selected: String?, offersSpotify: Boolean, actions: LibraryActions, feel: Feel, modifier: Modifier, onPick: (String) -> Unit
) {
    val list = rememberLazyListState()
    val row = @Composable { key: String, label: String, icon: SourceIcon, detail: Int ->
        SourceRow(label, icon, detail, key == selected) { feel.tap(); onPick(key) }
    }
    Box(modifier) {
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = 12.dp)) {
            item(key = "h1") { SourceHeading("LIBRARY") }
            if (now.title.isNotBlank()) item(key = NOW) { row(NOW, "Now Playing", SourceIcon.NOW, 0) }
            // Without a real queue it holds what was on lately, and there is a better list of that
            if (now.queueTitle == "Up Next" || !hasHeard) item(key = QUEUE) { row(QUEUE, now.queueTitle, SourceIcon.QUEUE, 0) }
            if (library.isLoggedIn) {
                item(key = LIKED) { row(LIKED, "Liked Songs", SourceIcon.HEART, library.tracks[LIKED]?.size ?: 0) }
                item(key = ALBUMS) { row(ALBUMS, "Albums", SourceIcon.DISC, library.albums.size) }
                item(key = ARTISTS) { row(ARTISTS, "Artists", SourceIcon.PERSON, library.artists.size) }
                item(key = ALL) { row(ALL, "All Songs", SourceIcon.NOTE, 0) }
                item(key = "h2") { SourceHeading("PLAYLISTS") }
                if (hasHeard) {
                    item(key = RECENT) { row(RECENT, "Recently Played", SourceIcon.SMART, 0) }
                    item(key = TOP) { row(TOP, "Top 25 Most Played", SourceIcon.SMART, 0) }
                }
                item(key = ADDED) { row(ADDED, "Recently Added", SourceIcon.SMART, 0) }
                if (library.playlists.isEmpty()) item(key = "none") {
                    Text(
                        if (library.isLoading) "Loading…" else library.error?.let { "Couldn't load playlists" } ?: "No playlists yet",
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp), InkSoft, fontSize = 14.sp
                    )
                }
                itemsIndexed(library.playlists, key = { _, p -> p.uri }) { _, p -> row(p.uri, p.title, SourceIcon.PLAYLIST, p.trackCount) }
            } else if (offersSpotify) item(key = "connect") {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 18.dp)) {
                    Text("Your Spotify playlists, albums and Liked Songs can live here too.", color = InkSoft, fontSize = 14.sp, lineHeight = 19.sp)
                    GelButton("Connect Spotify", null, Modifier.padding(top = 4.dp), blue = true) { feel.tap(); actions.connect() }
                }
            }
        }
    }
}

@Composable
private fun SourceHeading(text: String) = Text(
    text, Modifier.padding(start = 14.dp, top = 14.dp, bottom = 5.dp), LocalLook.current.heading, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, style = TextStyle(shadow = Etched)
)

@Composable
private fun SourceRow(label: String, icon: SourceIcon, count: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(48.dp)
            .then(if (selected) Modifier.background(BlueSelection) else Modifier)
            .clickable(onClick = onClick).semantics { this.selected = selected }
            .padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(20.dp)) { sourceIcon(icon) }
        Text(
            label, Modifier.weight(1f).padding(horizontal = 10.dp), if (selected) Color.White else Ink, fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left
        )
        if (count > 0) Text("%,d".format(Locale.US, count), color = if (selected) Color.White else LocalLook.current.heading, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LibraryPane(
    key: String, library: SpotifyLibraryState, queue: List<Track>, now: LibraryNow, actions: LibraryActions, feel: Feel, unfolded: Boolean,
    layout: LibraryLayout, onLayout: (LibraryLayout) -> Unit, smart: SmartLists, onFoot: (Foot) -> Unit, browse: Boolean, onBrowse: () -> Unit, query: String,
    canGoBack: Boolean, onBack: () -> Unit, onOpen: (String) -> Unit, modifier: Modifier
) {
    // What was heard changes all the time, and only the lists made of it care
    val lists = if (key.startsWith("smart:")) smart else null
    val page = remember(key, library, queue, now.queueTitle, lists) { libraryPage(key, library, queue, now.queueTitle, lists ?: SmartLists()) }
    val searching = query.isNotBlank()
    var sortName by rememberSaveable(key) { mutableStateOf((if (key == ALL) SongSort.ARTIST else SongSort.ORDER).name) }
    var descending by rememberSaveable(key) { mutableStateOf(false) }
    var artist by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var album by rememberSaveable(key) { mutableStateOf<String?>(null) }
    /** Album opened from the picture grid. */
    var opened by rememberSaveable(key) { mutableStateOf(false) }
    val sort = SongSort.valueOf(sortName)

    val asked = query.trim()
    val found = library.found?.takeIf { searching && it.words == asked }
    val base = remember(page, searching, query, found, if (searching) library.tracks else null) {
        if (!searching) page.songs.orEmpty() else {
            val words = asked.lowercase().split(Regex("\\s+"))
            val seen = HashSet<String>()
            fun new(l: SongLine) = seen.add(l.track.title.lowercase() + "\n" + l.track.artist.lowercase())
            // Songs from the page you're on come first, and after your own those that Spotify finds
            ((page.songs.orEmpty() + allLines(library) + queueLines(queue)).filter { l ->
                val text = "${l.track.title} ${l.track.artist} ${l.track.album}".lowercase()
                words.all { it in text } && new(l)
            } + lines(found?.songs.orEmpty(), FOUND).filter(::new)).mapIndexed { i, l -> l.copy(key = "s$i ${l.key}", number = i + 1) }
        }
    }
    val hasSongs = searching || page.collections == null
    val filtering = (browse || opened) && !searching
    val filtered = remember(base, artist, album, filtering) {
        if (!filtering) base else base.filter { l -> (artist == null || l.track.mainArtist == artist) && (album == null || l.track.album == album) }
    }
    val lines = remember(filtered, sort, descending, smart.heard.takeIf { sort == SongSort.PLAYS || sort == SongSort.LAST }) { sortLines(filtered, sort, descending, smart.heard) }
    val shown = if (opened) LibraryLayout.ARTWORK else layout

    if (opened) BackHandler { feel.tap(); opened = false; album = null }

    // The tapped song lights up at once, before the player reports the change
    var tapped by remember(key) { mutableStateOf<String?>(null) }
    LaunchedEffect(now.title, now.artist) { tapped = null }
    val playing = remember(lines, now.title, now.artist) { lines.firstOrNull { isPlayingLine(it, now) }?.key }
    val list = rememberSaveable(key, searching, sort, descending, opened, saver = LazyListState.Saver) { LazyListState() }
    val play: (SongLine) -> Unit = {
        feel.tap()
        tapped = it.key
        when (it.from) { QUEUE -> actions.playQueued(it.track.id); FOUND -> actions.play(it.track); TOP, RECENT, ADDED -> actions.play(lines.map(SongLine::track), it.track, false); else -> actions.play(it.from, it.track.uri) }
    }

    val totals = when {
        hasSongs -> if (lines.isEmpty()) "" else libraryTotals(lines)
        else -> page.collections.size.let { n ->
            val what = if (key == ARTISTS) "artist" else "album"
            if (n == 0) "" else "%,d %s".format(Locale.US, n, if (n == 1) what else what + "s")
        }
    }

    /** The songs of a list that Aura keeps, which are handed to Spotify one by one. */
    val all = if (key.startsWith("smart:") && !searching && lines.isNotEmpty()) lines.map { it.track } else null
    val asking = searching && library.isLoggedIn && asked.length > 1 && found == null
    Column(modifier.background(LocalLook.current.paper)) {
        if (library.isLoggedIn || searching || queue.isNotEmpty()) PaneHeader(
            // The outer screen already has the page's name in its metal bar
            title = when { searching -> "Results for “${query.trim()}”"; opened -> album.orEmpty().ifBlank { "Unknown album" }; unfolded -> page.title; else -> totals.substringBefore(',') },
            subtitle = when { searching -> ""; opened -> filtered.firstOrNull()?.track?.mainArtist.orEmpty(); else -> page.subtitle },
            unfolded = unfolded,
            back = when { opened -> ({ feel.tap(); opened = false; album = null }); canGoBack -> onBack; else -> null },
            onPlay = if (all != null) ({ feel.key(); actions.play(all, null, false) }) else page.playable?.takeIf { !searching && (page.songs == null || lines.isNotEmpty()) }?.let { uri -> { feel.key(); actions.play(uri, if (opened) lines.first().track.uri else null) } },
            onShuffle = if (all != null) ({ feel.key(); actions.play(all, null, true) }) else page.playable?.takeIf { !searching && !opened && lines.isNotEmpty() }?.let { uri -> { feel.key(); actions.play(uri, shuffle = true) } },
            layout = layout, onLayout = { opened = false; album = null; onLayout(it) },
            browse = browse, onBrowse = if (hasSongs && !searching) ({ artist = null; album = null; opened = false; onBrowse() }) else null
        )
        val message = if (key == QUEUE) null else library.error ?: page.note?.takeIf { hasSongs && lines.isNotEmpty() }
        Notice(message, if (library.error != null) actions::refresh else null, if (library.error != null) actions::clearError else null)

        if (!library.isLoggedIn && !searching) {
            ConnectPanel(library.error, queue.isEmpty(), actions, feel, if (queue.isEmpty()) Modifier.weight(1f) else Modifier)
            if (queue.isEmpty()) return@Column
        }
        when {
            hasSongs && lines.isEmpty() && !filtering -> EmptyPane(page, searching, asking, asked, actions, feel, Modifier.weight(1f))
            hasSongs -> SongArea(lines, base, shown, browse && !searching && !opened, artist, album, { artist = it; album = null }, { album = it }, sort, descending, {
                feel.tap()
                if (sort == it) { if (descending && it != SongSort.ORDER) { sortName = SongSort.ORDER.name; descending = false } else descending = !descending }
                else { sortName = it.name; descending = it == SongSort.ADDED || it == SongSort.PLAYS || it == SongSort.LAST }
            }, tapped ?: playing, playing, now.isPlaying, list, smart.heard, key in GATHERED && sort in listOf(SongSort.ORDER, SongSort.ARTIST, SongSort.ALBUM) && !searching, unfolded, feel, play, actions::queue, { album = it; artist = null; opened = true }, Modifier.weight(1f))
            page.collections.isEmpty() -> EmptyPane(page, false, false, "", actions, feel, Modifier.weight(1f))
            else -> CollectionArea(page.collections, layout, key == ARTISTS, unfolded, feel, onOpen, Modifier.weight(1f))
        }
        val busy = asking || page.loading || (library.isLoading && key != QUEUE)
        val spotify = key.takeIf { it.startsWith("spotify:") }
        if (unfolded) SideEffect { onFoot(Foot(totals, busy, spotify)) }
        else StatusBar(totals, busy, spotify?.let { uri -> { feel.tap(); actions.openInSpotify(uri) } })
    }
}

@Composable
private fun PaneHeader(
    title: String, subtitle: String, unfolded: Boolean, back: (() -> Unit)?, onPlay: (() -> Unit)?, onShuffle: (() -> Unit)?,
    layout: LibraryLayout, onLayout: (LibraryLayout) -> Unit, browse: Boolean, onBrowse: (() -> Unit)?
) {
    BoxWithConstraints {
        val roomy = maxWidth > 560.dp
        Row(
            Modifier.fillMaxWidth().height(56.dp).background(LocalLook.current.bar).underlined()
                .padding(start = if (back != null) 2.dp else 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (back != null) MetalButton("Back", Glyph.BACK, onClick = back)
            // The outer screen already has the title in its metal bar, except inside an album opened from the grid
            if (unfolded || back != null || onPlay == null) Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)
                if (subtitle.isNotBlank()) Text(subtitle, color = InkSoft, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)
            }
            onPlay?.let { GelButton("Play", Glyph.PLAY, blue = true, onClick = it) }
            onShuffle?.let { if (roomy) { Spacer(Modifier.width(6.dp)); GelButton("Shuffle", Glyph.SHUFFLE, onClick = it) } else MetalButton("Shuffle", Glyph.SHUFFLE, onClick = it) }
            if (!unfolded && back == null && onPlay != null) Spacer(Modifier.weight(1f)) else Spacer(Modifier.width(8.dp))
            LayoutSwitch(layout, onLayout)
            if (onBrowse != null) {
                val source = remember { MutableInteractionSource() }
                Box(Modifier.size(48.dp).press(if (browse) "Hide artist and album columns" else "Browse by artist and album", source = source, onClick = onBrowse), Alignment.Center) {
                    Box(Modifier.size(38.dp, 30.dp).gel(browse), Alignment.Center) { GlyphIcon(Glyph.BROWSE, if (browse) Color.White else MetalInk, Modifier.size(17.dp)) }
                }
            }
        }
    }
}

@Composable
private fun LayoutSwitch(layout: LibraryLayout, onLayout: (LibraryLayout) -> Unit) =
    GelSegments(listOf("Song list", "Songs with covers", "Album grid", "Cover flow"), layout.ordinal, 42.dp, { onLayout(LibraryLayout.entries[it]) }) { i, ink ->
        GlyphIcon(listOf(Glyph.LIST, Glyph.BESIDE, Glyph.GRID, Glyph.FLOW)[i], ink, Modifier.size(17.dp))
    }

@Composable
private fun Notice(message: String?, onRetry: (() -> Unit)?, onDismiss: (() -> Unit)?) {
    AnimatedVisibility(message != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val shown = remember { mutableStateOf(message.orEmpty()) }
        if (message != null) shown.value = message
        val look = LocalLook.current
        Row(
            Modifier.fillMaxWidth().background(look.note).underlined(look.noteRim)
                .heightIn(min = 52.dp).padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(shown.value, Modifier.weight(1f).padding(vertical = 9.dp), look.noteInk, fontSize = 14.sp, lineHeight = 19.sp)
            onRetry?.let { GelButton("Try again", null, Modifier.padding(start = 8.dp), onClick = it) }
            onDismiss?.let {
                Box(Modifier.size(48.dp).clickable(onClickLabel = "Dismiss", onClick = it).semantics { contentDescription = "Dismiss message" }, Alignment.Center) {
                    GlyphIcon(Glyph.CLOSE, look.noteInk.copy(alpha = 0.8f), Modifier.size(11.dp))
                }
            }
        }
    }
}

@Composable
private fun ConnectPanel(error: String?, tall: Boolean, actions: LibraryActions, feel: Feel, modifier: Modifier) {
    val button = @Composable { GelButton("Connect Spotify", null, blue = true) { feel.tap(); actions.connect() } }
    val art = @Composable { m: Modifier ->
        Canvas(m) {
            // Three sleeves fanned out behind a playlist sheet
            val s = size.minDimension * 0.86f
            drawContext.transform.translate(size.width * 0.08f, size.height * 0.02f)
            listOf(Triple(-14f, 0xFF8C6BD8, 0.02f), Triple(0f, 0xFFE0714F, 0.18f), Triple(14f, 0xFF3F93D8, 0.34f)).forEach { (turn, c, x) ->
                drawContext.canvas.save()
                drawContext.transform.rotate(turn, Offset(s * (x + 0.31f), s))
                val at = Offset(s * x, s * 0.2f)
                val box = Size(s * 0.62f, s * 0.62f)
                drawRoundRect(Color.Black.copy(alpha = 0.18f), at + Offset(0f, s * 0.02f), box, CornerRadius(s * 0.03f))
                drawRoundRect(Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(Color(c), Color.White, 0.25f), Color(c)), at, at + Offset(box.width, box.height)), at, box, CornerRadius(s * 0.03f))
                drawCircle(Color.White.copy(alpha = 0.85f), box.width * 0.24f, at + Offset(box.width / 2, box.height / 2), style = Stroke(s * 0.025f))
                drawCircle(Color.White.copy(alpha = 0.85f), box.width * 0.06f, at + Offset(box.width / 2, box.height / 2))
                drawContext.canvas.restore()
            }
        }
    }
    val text = error ?: "See your playlists, albums and Liked Songs here, and tap any song to play it. You only set it up once."
    if (tall) Column(modifier.fillMaxWidth().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        art(Modifier.size(132.dp))
        Text("Bring in your playlists", Modifier.padding(top = 18.dp), Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(text, Modifier.padding(top = 8.dp, bottom = 12.dp).widthIn(max = 380.dp), InkSoft, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
        button()
    } else Row(
        modifier.fillMaxWidth().background(LocalLook.current.card).underlined().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        art(Modifier.size(88.dp))
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text("Bring in your playlists", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(text, Modifier.padding(top = 3.dp, bottom = 2.dp), InkSoft, fontSize = 14.sp, lineHeight = 19.sp)
            button()
        }
    }
}

@Composable
private fun EmptyPane(page: LibraryPage, searching: Boolean, asking: Boolean, query: String, actions: LibraryActions, feel: Feel, modifier: Modifier) {
    val (title, text) = when {
        asking -> "Searching Spotify…" to ""
        searching -> "No songs match “$query”" to "Neither in your library nor on Spotify. Try fewer words."
        page.note != null -> "Song list not available" to page.note
        page.loading || (page.songs == null && page.collections == null) -> "Loading ${page.title}…" to ""
        page.key == QUEUE -> "Nothing in line yet" to "Play something in Spotify and the songs show up here."
        page.key == ALL -> "No songs yet" to "Open a playlist or an album and its songs are gathered here."
        page.key == LIKED -> "No Liked Songs yet" to "Tap the heart on a song in Spotify and it shows up here."
        page.key == ALBUMS -> "No saved albums yet" to "Albums you save in Spotify show up here."
        page.key == ARTISTS -> "No artists yet" to "Artists you follow in Spotify show up here."
        else -> "Nothing in here yet" to "Songs you add in Spotify show up here."
    }
    val waiting = text.isEmpty()
    Column(modifier.fillMaxWidth().ruled().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Column(
            Modifier.shadow(3.dp, RoundedCornerShape(12.dp)).background(LocalLook.current.paper, RoundedCornerShape(12.dp)).border(1.dp, LocalLook.current.line, RoundedCornerShape(12.dp))
                .widthIn(min = 240.dp, max = 400.dp).padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (waiting) BarberPole(Modifier.padding(top = 14.dp).size(190.dp, 13.dp))
            else Text(text, Modifier.padding(top = 6.dp), InkSoft, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
            if (page.note != null && !searching) Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
                page.playable?.let { uri -> GelButton("Play", Glyph.PLAY, blue = true) { feel.key(); actions.play(uri) } }
                GelButton("Try again", null) { feel.tap(); actions.load(page.key) }
            }
        }
    }
}

/** What the bottom bar says about the page above it. [spotify] is its address there. */
@Immutable
private data class Foot(val text: String = "", val busy: Boolean = false, val spotify: String? = null)

/** Pages whose songs may be put together by album; in a playlist or a queue their order means something. */
private val GATHERED = setOf(LIKED, ALL, ADDED)

@Composable
private fun FootText(text: String, modifier: Modifier) =
    Text(text, modifier, MetalInk, fontSize = 13.sp, maxLines = 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, style = TextStyle(shadow = Etched, fontFeatureSettings = "tnum"))

/** The bar along the bottom of the window: how the songs follow each other, what there is of them, and things to look at. */
@Composable
private fun WindowFoot(foot: Foot, now: LibraryNow, art: Boolean, ipodIsUp: Boolean, actions: LibraryActions, feel: Feel) =
    Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        MetalButton(if (now.shuffles) "Shuffle is on" else "Shuffle is off", Glyph.SHUFFLE, on = now.shuffles, enabled = now.canMix) { feel.key(); actions.shuffle() }
        MetalButton(if (now.repeats) "Repeat is on" else "Repeat is off", Glyph.REPEAT, on = now.repeats, enabled = now.canMix) { feel.key(); actions.repeat() }
        MetalButton(if (art) "Hide the cover" else "Show the cover", Glyph.ART, on = art) { feel.key(); actions.art(!art) }
        Box(Modifier.weight(1f), Alignment.Center) {
            if (foot.busy) BarberPole(Modifier.size(120.dp, 11.dp)) else FootText(foot.text, Modifier.padding(horizontal = 8.dp))
        }
        foot.spotify?.let { uri -> GelButton("Open in Spotify", null, Modifier.padding(end = 4.dp)) { feel.tap(); actions.openInSpotify(uri) } }
        MetalButton(if (ipodIsUp) "Put the iPod away" else "Bring up the iPod", Glyph.POD, on = ipodIsUp) { feel.key(); actions.ipod() }
        MetalButton("Visualizer", Glyph.BURST) { feel.key(); actions.visualizer() }
    }

/** The foot of a page in the window over the outer screen. */
@Composable
private fun StatusBar(text: String, busy: Boolean, onSpotify: (() -> Unit)?) {
    val look = LocalLook.current
    Box(
        Modifier.fillMaxWidth().height(40.dp).background(look.foot)
            .drawBehind { drawRect(DeckTexture.brushed, alpha = if (look.dark) 0.4f else 0.6f); drawLine(look.groove, Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
    ) {
        if (busy) BarberPole(Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(64.dp, 10.dp))
        FootText(text, Modifier.align(Alignment.Center))
        if (onSpotify != null) Box(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().clickable(onClickLabel = "Open in Spotify", onClick = onSpotify).padding(horizontal = 12.dp), Alignment.Center
        ) { Text("Spotify \u203A", color = MetalInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(shadow = Etched)) }
    }
}
