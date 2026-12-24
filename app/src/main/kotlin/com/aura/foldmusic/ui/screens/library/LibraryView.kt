package com.aura.foldmusic.ui.screens.library

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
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
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraHaptics
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.ui.screens.decks.DeckTexture
import java.util.Locale

/** The Spotify library in the style of an early desktop jukebox. */
@Composable
fun LibraryView(state: AuraUiState, controller: AuraController, isUnfolded: Boolean) {
    val library by controller.spotify.state.collectAsStateWithLifecycle()
    val track = state.currentTrack
    val artwork = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val now = LibraryNow(
        track?.title.orEmpty(), track?.artist.orEmpty(), track?.album.orEmpty(), if (track == null) 0.0 else state.duration,
        state.isPlaying, state.volume, artwork, if (state.hasLiveQueue || track == null) "Up Next" else state.upcomingTitle
    )
    val queue = remember(state.tracks, state.currentIndex, state.externalQueue, state.activeSource) {
        (listOfNotNull(state.currentTrack) + state.upcomingTracks).distinctBy { it.id }
    }
    val live = controller.uiState.collectAsStateWithLifecycle()
    val actions = remember(controller) {
        object : LibraryActions {
            override fun play(collection: String, track: String?, shuffle: Boolean) = controller.playFromLibrary(collection, track, shuffle)
            override fun playQueued(id: String) = controller.selectTrack(id)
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
    LibraryContent(library, queue, now, { live.value.currentTime }, actions, isUnfolded, controller.haptics, state.glowSettings.hapticControls)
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
    startLayout: LibraryLayout = LibraryLayout.LIST,
    startBrowse: Boolean = false,
    startSearch: String = ""
) {
    val feel = remember(haptics, hapticsOn) { Feel(haptics, hapticsOn) }
    val focus = LocalFocusManager.current

    /** Where we are: a source, and after it the album or artist opened from there. Empty means the source list (outer screen). */
    var savedPath by rememberSaveable { mutableStateOf(startPath.joinToString("\n")) }
    var layoutName by rememberSaveable { mutableStateOf(startLayout.name) }
    var browse by rememberSaveable { mutableStateOf(startBrowse) }
    var query by rememberSaveable { mutableStateOf(startSearch) }
    var forward by remember { mutableStateOf(true) }

    val home = if (library.isLoggedIn) LIKED else QUEUE
    val path = savedPath.split("\n").filter { it.isNotEmpty() }.let { if (it.isEmpty() && isUnfolded) listOf(home) else it }
    val key = path.lastOrNull()
    val layout = LibraryLayout.valueOf(layoutName)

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
            null, QUEUE, ALBUMS, ARTISTS -> Unit
            ALL -> actions.load(LIKED)
            else -> actions.load(key)
        }
    }

    val pane: @Composable (String, Modifier) -> Unit = { k, m ->
        LibraryPane(
            k, library, queue, now, actions, feel, isUnfolded, layout, { feel.tap(); layoutName = it.name }, browse, { feel.tap(); browse = !browse },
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
                Column(Modifier.fillMaxSize()) {
                    Toolbar(now, time, actions, feel, wide, query) { query = it }
                    Row(Modifier.weight(1f).padding(start = 8.dp, end = 8.dp, bottom = 8.dp).border(1.dp, Color(0xFF7C8086))) {
                        Column(Modifier.width(if (wide) 224.dp else 208.dp).fillMaxHeight().background(SourceBlue)) {
                            SourceList(library, now.queueTitle, path.firstOrNull(), actions, feel, Modifier.weight(1f)) { go(listOf(it), true) }
                            NowPlayingArt(now)
                        }
                        Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF8D949D)))
                        Sliding(key ?: home, forward, Modifier.weight(1f).fillMaxHeight()) { pane(it, Modifier.fillMaxSize()) }
                    }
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
                Modifier.weight(1f).fillMaxWidth().border(1.dp, Color(0xFF7C8086))
            ) { k ->
                if (k.isEmpty()) SourceList(library, now.queueTitle, null, actions, feel, Modifier.fillMaxSize().background(SourceBlue)) { go(listOf(it), true) }
                else pane(k, Modifier.fillMaxSize())
            }
            CompactPlayer(now, time, actions, feel)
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
    library: SpotifyLibraryState, queueTitle: String, selected: String?, actions: LibraryActions, feel: Feel, modifier: Modifier, onPick: (String) -> Unit
) {
    val list = rememberLazyListState()
    val row = @Composable { key: String, label: String, icon: SourceIcon, detail: Int ->
        SourceRow(label, icon, detail, key == selected) { feel.tap(); onPick(key) }
    }
    Box(modifier) {
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(bottom = 12.dp)) {
            item(key = "h1") { SourceHeading("LIBRARY") }
            item(key = QUEUE) { row(QUEUE, queueTitle, SourceIcon.QUEUE, 0) }
            if (library.isLoggedIn) {
                item(key = LIKED) { row(LIKED, "Liked Songs", SourceIcon.HEART, library.tracks[LIKED]?.size ?: 0) }
                item(key = ALBUMS) { row(ALBUMS, "Albums", SourceIcon.DISC, library.albums.size) }
                item(key = ARTISTS) { row(ARTISTS, "Artists", SourceIcon.PERSON, library.artists.size) }
                item(key = ALL) { row(ALL, "All Songs", SourceIcon.NOTE, 0) }
                item(key = "h2") { SourceHeading("PLAYLISTS") }
                if (library.playlists.isEmpty()) item(key = "none") {
                    Text(
                        if (library.isLoading) "Loading…" else library.error?.let { "Couldn't load playlists" } ?: "No playlists yet",
                        Modifier.padding(horizontal = 16.dp, vertical = 10.dp), InkSoft, fontSize = 14.sp
                    )
                }
                itemsIndexed(library.playlists, key = { _, p -> p.uri }) { _, p -> row(p.uri, p.title, SourceIcon.PLAYLIST, p.trackCount) }
            } else if (selected == null) item(key = "connect") {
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
    text, Modifier.padding(start = 14.dp, top = 14.dp, bottom = 5.dp), Color(0xFF55657C), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.4.sp, style = TextStyle(shadow = Etched)
)

@Composable
private fun SourceRow(label: String, icon: SourceIcon, count: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(46.dp)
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
        if (count > 0) Text("%,d".format(Locale.US, count), color = if (selected) Color.White else Color(0xFF5C6A80), fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LibraryPane(
    key: String, library: SpotifyLibraryState, queue: List<Track>, now: LibraryNow, actions: LibraryActions, feel: Feel, unfolded: Boolean,
    layout: LibraryLayout, onLayout: (LibraryLayout) -> Unit, browse: Boolean, onBrowse: () -> Unit, query: String,
    canGoBack: Boolean, onBack: () -> Unit, onOpen: (String) -> Unit, modifier: Modifier
) {
    val page = remember(key, library, queue, now.queueTitle) { libraryPage(key, library, queue, now.queueTitle) }
    val searching = query.isNotBlank()
    var sortName by rememberSaveable(key) { mutableStateOf((if (key == ALL) SongSort.ARTIST else SongSort.ORDER).name) }
    var descending by rememberSaveable(key) { mutableStateOf(false) }
    var artist by rememberSaveable(key) { mutableStateOf<String?>(null) }
    var album by rememberSaveable(key) { mutableStateOf<String?>(null) }
    /** Album opened from the picture grid. */
    var opened by rememberSaveable(key) { mutableStateOf(false) }
    val sort = SongSort.valueOf(sortName)

    val base = remember(page, searching, query, if (searching) library.tracks else null) {
        if (!searching) page.songs.orEmpty() else {
            val words = query.trim().lowercase().split(Regex("\\s+"))
            val seen = HashSet<String>()
            // Songs from the page you're on come first
            (page.songs.orEmpty() + allLines(library) + queueLines(queue)).filter { l ->
                val text = "${l.track.title} ${l.track.artist} ${l.track.album}".lowercase()
                words.all { it in text } && seen.add(l.track.title.lowercase() + "\n" + l.track.artist.lowercase())
            }.mapIndexed { i, l -> l.copy(key = "s$i ${l.key}", number = i + 1) }
        }
    }
    val hasSongs = searching || page.collections == null
    val filtering = (browse || opened) && !searching
    val filtered = remember(base, artist, album, filtering) {
        if (!filtering) base else base.filter { l -> (artist == null || l.track.mainArtist == artist) && (album == null || l.track.album == album) }
    }
    val lines = remember(filtered, sort, descending) { sortLines(filtered, sort, descending) }
    val shown = if (opened) LibraryLayout.LIST else layout

    if (opened) BackHandler { feel.tap(); opened = false; album = null }

    // The tapped song lights up at once, before the player reports the change
    var tapped by remember(key) { mutableStateOf<String?>(null) }
    LaunchedEffect(now.title, now.artist) { tapped = null }
    val playing = remember(lines, now.title, now.artist) { lines.firstOrNull { isPlayingLine(it, now) }?.key }
    val list = rememberSaveable(key, searching, sort, descending, opened, saver = LazyListState.Saver) { LazyListState() }
    val play: (SongLine) -> Unit = {
        feel.tap()
        tapped = it.key
        if (it.from == QUEUE) actions.playQueued(it.track.id) else actions.play(it.from, it.track.uri)
    }

    val totals = when {
        hasSongs -> if (lines.isEmpty()) "" else libraryTotals(lines)
        else -> page.collections.size.let { n ->
            val what = if (key == ARTISTS) "artist" else "album"
            if (n == 0) "" else "%,d %s".format(Locale.US, n, if (n == 1) what else what + "s")
        }
    }

    Column(modifier.background(Color.White)) {
        if (library.isLoggedIn || searching || queue.isNotEmpty()) PaneHeader(
            // The outer screen already has the page's name in its metal bar
            title = when { searching -> "Results for “${query.trim()}”"; opened -> album.orEmpty().ifBlank { "Unknown album" }; unfolded -> page.title; else -> totals.substringBefore(',') },
            subtitle = when { searching -> ""; opened -> filtered.firstOrNull()?.track?.mainArtist.orEmpty(); else -> page.subtitle },
            unfolded = unfolded,
            back = when { opened -> ({ feel.tap(); opened = false; album = null }); canGoBack -> onBack; else -> null },
            onPlay = page.playable?.takeIf { !searching && (page.songs == null || lines.isNotEmpty()) }?.let { uri -> { feel.key(); actions.play(uri, if (opened) lines.first().track.uri else null) } },
            onShuffle = page.playable?.takeIf { !searching && !opened && lines.isNotEmpty() }?.let { uri -> { feel.key(); actions.play(uri, shuffle = true) } },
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
            hasSongs && lines.isEmpty() && !filtering -> EmptyPane(page, searching, query, actions, feel, Modifier.weight(1f))
            hasSongs -> SongArea(lines, base, shown, browse && !searching && !opened, artist, album, { artist = it; album = null }, { album = it }, sort, descending, {
                feel.tap()
                if (sort == it) { if (descending && it != SongSort.ORDER) { sortName = SongSort.ORDER.name; descending = false } else descending = !descending }
                else { sortName = it.name; descending = it == SongSort.ADDED }
            }, tapped ?: playing, playing, now.isPlaying, list, unfolded, feel, play, actions::queue, { album = it; artist = null; opened = true }, Modifier.weight(1f))
            page.collections.isEmpty() -> EmptyPane(page, false, "", actions, feel, Modifier.weight(1f))
            else -> CollectionArea(page.collections, layout, key == ARTISTS, unfolded, feel, onOpen, Modifier.weight(1f))
        }
        val busy = page.loading || (library.isLoading && key != QUEUE)
        StatusBar(
            totals, busy, unfolded, key.takeIf { it.startsWith("spotify:") }?.let { uri -> { feel.tap(); actions.openInSpotify(uri) } }
        )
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
            Modifier.fillMaxWidth().height(56.dp).background(Brush.verticalGradient(listOf(Color(0xFFFAFBFC), Color(0xFFDFE3E8))))
                .drawBehind { drawLine(Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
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
private fun LayoutSwitch(layout: LibraryLayout, onLayout: (LibraryLayout) -> Unit) {
    Box(Modifier.height(48.dp), Alignment.Center) {
        Box(Modifier.size(132.dp, 30.dp).gel(false))
        Row {
            LibraryLayout.entries.forEach { l ->
                val on = l == layout
                val source = remember { MutableInteractionSource() }
                val (label, glyph) = when (l) {
                    LibraryLayout.LIST -> "Song list" to Glyph.LIST
                    LibraryLayout.GRID -> "Album grid" to Glyph.GRID
                    LibraryLayout.FLOW -> "Cover flow" to Glyph.FLOW
                }
                Box(
                    Modifier.size(44.dp, 48.dp).press(label, Role.Tab, source) { onLayout(l) }.semantics { selected = on }.drawBehind {
                        val h = 30.dp.toPx()
                        val top = (size.height - h) / 2
                        if (on) {
                            val r = CornerRadius(7.dp.toPx())
                            val p = Path().apply {
                                addRoundRect(androidx.compose.ui.geometry.RoundRect(
                                    Rect(Offset(0f, top), Size(size.width, h)),
                                    topLeft = if (l == LibraryLayout.LIST) r else CornerRadius.Zero, bottomLeft = if (l == LibraryLayout.LIST) r else CornerRadius.Zero,
                                    topRight = if (l == LibraryLayout.FLOW) r else CornerRadius.Zero, bottomRight = if (l == LibraryLayout.FLOW) r else CornerRadius.Zero
                                ))
                            }
                            drawPath(p, Brush.verticalGradient(listOf(Color(0xFF6E757D), Color(0xFF969DA5)), top, top + h))
                        }
                        if (l != LibraryLayout.FLOW) drawLine(Color(0xFF8A9097), Offset(size.width, top + 1), Offset(size.width, top + h - 1), 1.dp.toPx())
                    }, Alignment.Center
                ) { GlyphIcon(glyph, if (on) Color.White else MetalInk, Modifier.size(17.dp)) }
            }
        }
    }
}

@Composable
private fun Notice(message: String?, onRetry: (() -> Unit)?, onDismiss: (() -> Unit)?) {
    AnimatedVisibility(message != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val shown = remember { mutableStateOf(message.orEmpty()) }
        if (message != null) shown.value = message
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFFFFF7D6), Color(0xFFFBEBB0))))
                .drawBehind { drawLine(Color(0xFFCDB569), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                .heightIn(min = 52.dp).padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(shown.value, Modifier.weight(1f).padding(vertical = 9.dp), Color(0xFF4A3B08), fontSize = 14.sp, lineHeight = 19.sp)
            onRetry?.let { GelButton("Try again", null, Modifier.padding(start = 8.dp), onClick = it) }
            onDismiss?.let {
                Box(Modifier.size(48.dp).clickable(onClickLabel = "Dismiss", onClick = it).semantics { contentDescription = "Dismiss message" }, Alignment.Center) {
                    GlyphIcon(Glyph.CLOSE, Color(0xFF6D5A1C), Modifier.size(11.dp))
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
        modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xFFF3F7FD), Color(0xFFDCE7F6))))
            .drawBehind { drawLine(Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }.padding(16.dp),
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
private fun EmptyPane(page: LibraryPage, searching: Boolean, query: String, actions: LibraryActions, feel: Feel, modifier: Modifier) {
    val (title, text) = when {
        searching -> "No songs match “${query.trim()}”" to "Search looks through the songs you've opened so far. Open a playlist to add its songs."
        page.note != null -> "Song list not available" to page.note
        page.loading || (page.songs == null && page.collections == null) -> "Loading ${page.title}…" to ""
        page.key == QUEUE -> "Nothing in line yet" to "Play something in Spotify and the songs show up here."
        page.key == ALL -> "No songs yet" to "Open a playlist or an album and its songs are gathered here."
        page.key == LIKED -> "No Liked Songs yet" to "Tap the heart on a song in Spotify and it shows up here."
        page.key == ALBUMS -> "No saved albums yet" to "Albums you save in Spotify show up here."
        page.key == ARTISTS -> "No artists yet" to "Artists you follow in Spotify show up here."
        else -> "Nothing in here yet" to "Songs you add in Spotify show up here."
    }
    val waiting = title.startsWith("Loading")
    Column(modifier.fillMaxWidth().ruled().padding(28.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Column(
            Modifier.shadow(3.dp, RoundedCornerShape(12.dp)).background(Color.White, RoundedCornerShape(12.dp)).border(1.dp, Line, RoundedCornerShape(12.dp))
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

@Composable
private fun StatusBar(text: String, busy: Boolean, unfolded: Boolean, onSpotify: (() -> Unit)?) {
    Box(
        Modifier.fillMaxWidth().height(if (unfolded) 44.dp else 40.dp).background(Brush.verticalGradient(listOf(Color(0xFFD9DCDF), Color(0xFFB4B8BD))))
            .drawBehind { drawRect(DeckTexture.brushed, alpha = 0.6f); drawLine(Color(0xFF8D949D), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
    ) {
        if (busy) BarberPole(Modifier.align(Alignment.CenterStart).padding(start = 12.dp).size(64.dp, 10.dp))
        Text(text, Modifier.align(Alignment.Center), MetalInk, fontSize = 13.sp, maxLines = 1, style = TextStyle(shadow = Etched, fontFeatureSettings = "tnum"))
        if (onSpotify != null) Box(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().clickable(onClickLabel = "Open in Spotify", onClick = onSpotify).padding(horizontal = 12.dp), Alignment.Center
        ) { Text(if (unfolded) "Open in Spotify" else "Spotify ›", color = MetalInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = TextStyle(shadow = Etched)) }
    }
}
