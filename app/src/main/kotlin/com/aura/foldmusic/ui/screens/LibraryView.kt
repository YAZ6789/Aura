package com.aura.foldmusic.ui.screens

import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.models.formatPlaybackTime
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraHaptics
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.services.SpotifyLibraryState
import com.aura.foldmusic.ui.components.AuraAsyncImage
import com.aura.foldmusic.ui.components.songTouch
import com.aura.foldmusic.ui.screens.decks.DeckTexture
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// ---- What the window shows ---------------------------------------------------------------------------------------------

/** The parts of the player the library needs. Kept apart from AuraUiState, which changes many times a second. */
@Immutable
internal data class LibraryNow(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val duration: Double = 0.0,
    val isPlaying: Boolean = false,
    val volume: Float = 0.8f,
    val artwork: ImageBitmap? = null,
    val queueTitle: String = "Up Next"
)

/** Everything a tap in the library can do. */
internal interface LibraryActions {
    fun play(collection: String, track: String? = null, shuffle: Boolean = false) {}
    fun playQueued(id: String) {}
    fun queue(track: LibraryTrack) {}
    fun load(collection: String) {}
    fun refresh() {}
    fun clearError() {}
    fun openInSpotify(uri: String) {}
    fun connect() {}
    fun togglePlay() {}
    fun next() {}
    fun previous() {}
    fun scrubStart() {}
    fun scrub(ratio: Float) {}
    fun scrubEnd(ratio: Float) {}
    fun volume(level: Float) {}
    fun close() {}
}

private const val QUEUE = "queue"
private const val ALL = "all"
private const val ALBUMS = "albums"
private const val ARTISTS = "artists"
private const val LIKED = SpotifyLibrary.LIKED

internal enum class LibraryLayout { LIST, GRID, FLOW }

internal enum class SongSort { ORDER, NAME, TIME, ARTIST, ALBUM, ADDED }

/** One line of the song table. [from] is the collection it plays in. */
@Immutable
internal data class SongLine(val key: String, val number: Int, val track: LibraryTrack, val from: String)

@Immutable
internal class LibraryPage(
    val key: String,
    val title: String,
    val subtitle: String = "",
    val songs: List<SongLine>? = null,
    val collections: List<LibraryCollection>? = null,
    val loading: Boolean = false,
    val note: String? = null
) {
    /** What Play starts, when the page as a whole can be played. */
    val playable: String? get() = key.takeIf { it == LIKED || it.startsWith("spotify:") }
}

private val articles = Regex("^(the|a|an) ")

/** "The Beatles" belongs under B. */
internal fun sortName(s: String) = s.trim().lowercase(Locale.ROOT).trimStart('"', '\'', '(', '[', '.', '“', '‘').replace(articles, "")

internal fun sortLines(lines: List<SongLine>, by: SongSort, descending: Boolean): List<SongLine> {
    val sorted = when (by) {
        SongSort.ORDER -> lines
        SongSort.NAME -> lines.map { sortName(it.track.title) to it }.sortedBy { it.first }.map { it.second }
        SongSort.TIME -> lines.sortedBy { it.track.duration }
        SongSort.ARTIST -> lines.map { Triple(sortName(it.track.artist), sortName(it.track.album), it) }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
        SongSort.ALBUM -> lines.map { sortName(it.track.album) to it }.sortedBy { it.first }.map { it.second }
        SongSort.ADDED -> lines.sortedBy { it.track.addedAt }
    }
    return if (descending) sorted.asReversed() else sorted
}

/** "123 songs, 7.4 hours", the way the classic status bar counted. */
internal fun libraryTotals(lines: List<SongLine>): String {
    val seconds = lines.sumOf { it.track.duration }
    val length = when {
        seconds < 3600 -> "${(seconds / 60).roundToInt()} minutes"
        seconds < 86400 -> "%.1f hours".format(Locale.US, seconds / 3600)
        else -> "%.1f days".format(Locale.US, seconds / 86400)
    }
    return (if (lines.size == 1) "1 song" else "%,d songs".format(Locale.US, lines.size)) + ", " + length
}

private fun lines(tracks: List<LibraryTrack>, from: String): List<SongLine> {
    val seen = HashMap<String, Int>()
    return tracks.mapIndexed { i, t ->
        val n = seen.merge(t.uri, 1, Int::plus)
        SongLine("${t.uri}#$n", i + 1, t, from) // the same song can be in a playlist twice
    }
}

private fun allLines(library: SpotifyLibraryState): List<SongLine> {
    val seen = HashSet<String>()
    val order = listOf(LIKED) + (library.tracks.keys - LIKED)
    val all = ArrayList<SongLine>()
    order.forEach { from -> library.tracks[from]?.forEach { if (seen.add(it.uri)) all += SongLine(it.uri, all.size + 1, it, from) } }
    return all
}

private fun queueLines(queue: List<Track>) =
    lines(queue.map { LibraryTrack(it.id, it.id, it.title, it.artist, it.album, it.duration, it.remoteArtworkUrl) }, QUEUE)

internal fun libraryPage(key: String, library: SpotifyLibraryState, queue: List<Track>, queueTitle: String): LibraryPage {
    val note = library.notes[key]
    val loading = key in library.loading
    fun shelf(title: String, list: List<LibraryCollection>) =
        LibraryPage(key, title, collections = list, loading = loading || (library.isLoading && list.isEmpty()), note = note)
    return when {
        key == QUEUE -> LibraryPage(key, queueTitle, songs = queueLines(queue))
        key == ALL -> LibraryPage(key, "All Songs", "Every song you've opened", songs = allLines(library), loading = LIKED in library.loading)
        key == ALBUMS -> shelf("Albums", library.albums.sortedBy { sortName(it.title) })
        key == ARTISTS -> shelf("Artists", library.artists.sortedBy { sortName(it.title) })
        key == LIKED -> LibraryPage(key, "Liked Songs", songs = library.tracks[key]?.let { lines(it, key) }, loading = loading, note = note)
        key.startsWith("spotify:artist:") -> LibraryPage(
            key, library.artists.firstOrNull { it.uri == key }?.title ?: "Artist", "Albums and singles",
            collections = library.artistAlbums[key].orEmpty(), loading = loading, note = note
        )
        else -> {
            val c = library.find(key)
            LibraryPage(key, c?.title ?: "Playlist", c?.subtitle.orEmpty(), songs = library.tracks[key]?.let { lines(it, key) }, loading = loading, note = note)
        }
    }
}

/** True when [line] is the song the player is on. Players report the artists in different ways, so one shared name is enough. */
internal fun isPlayingLine(line: SongLine, now: LibraryNow): Boolean {
    if (now.title.isBlank() || !line.track.title.trim().equals(now.title.trim(), true)) return false
    val a = line.track.artist.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    val b = now.artist.lowercase()
    return a.isEmpty() || b.isBlank() || a.any { b.contains(it) }
}

// ---- Colours -----------------------------------------------------------------------------------------------------------

private val Ink = Color(0xFF1B1D20)
private val InkSoft = Color(0xFF5F666E)
private val Stripe = Color(0xFFEDF3FE)
private val SourceBlue = Color(0xFFE2E9F3)
private val Line = Color(0xFFB4B9C0)
private val MetalInk = Color(0xFF2E3033)
private val LcdInk = Color(0xFF2A2F1F)
private val LcdSoft = Color(0xFF5C6349)
private val BlueSelection = Brush.verticalGradient(listOf(Color(0xFF4F95E4), Color(0xFF2C73D0), Color(0xFF1C58B4)))
private val Etched = Shadow(Color.White.copy(alpha = 0.75f), Offset(0f, 2f), 0f)

private class Feel(private val haptics: AuraHaptics?, private val on: Boolean) {
    fun tap() { haptics?.tap(on) }
    fun key() { haptics?.mechanicalClick(on) }
    fun skip() { haptics?.skip(on) }
    fun detent() { haptics?.faderDetent(on) }
    fun tick(speed: Float = 0f) { haptics?.clickWheelTick(on, speed) }
    fun bump() { haptics?.menuBoundaryBump(on) }
}

// ---- Entry point ------------------------------------------------------------------------------------------------------

/** The Spotify library in the style of an early desktop jukebox. */
@Composable
fun LibraryView(state: AuraUiState, controller: AuraController, isUnfolded: Boolean, onClose: () -> Unit) {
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
    val close = rememberUpdatedState(onClose)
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
            override fun close() = close.value()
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

    /** Where we are: a source, and after it the album or artist opened from there. Empty means the source list (cover screen). */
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
    BackHandler(onBack = back)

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

// ---- Metal parts ------------------------------------------------------------------------------------------------------

private fun Modifier.brushedMetal() = drawBehind {
    drawRect(Brush.verticalGradient(0f to Color(0xFFD6D8DA), 0.16f to Color(0xFFBCBFC2), 0.8f to Color(0xFFB3B6BA), 1f to Color(0xFF9EA2A6)))
    drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent)))
    drawRect(DeckTexture.brushed, alpha = 0.8f)
    drawLine(Color.White.copy(alpha = 0.8f), Offset.Zero, Offset(size.width, 0f), 1.5.dp.toPx())
}

@Composable
private fun MetalTitle(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier, MetalInk, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
    style = TextStyle(shadow = Etched)
)

@Composable
private fun Modifier.press(label: String, role: Role = Role.Button, source: MutableInteractionSource, enabled: Boolean = true, onClick: () -> Unit) =
    clickable(source, null, enabled, label, role, onClick).semantics { contentDescription = label }

/** Round polished button, as on the original window. */
@Composable
private fun ChromeButton(label: String, glyph: Glyph, size: Dp, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed) 1f else 0f, spring(stiffness = 1400f), label = "press")
    Box(Modifier.size(maxOf(size, 48.dp)).press(label, source = source, onClick = onClick), Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2
            // Well in the metal, bright rim, then the domed face
            drawCircle(Brush.verticalGradient(listOf(Color(0xFF6F7378), Color(0xFFF4F5F6))), r)
            drawCircle(Brush.verticalGradient(listOf(Color(0xFF43474C), Color(0xFF8B8F94))), r - 1.5.dp.toPx())
            val face = r - 2.6.dp.toPx()
            val dark = depth * 0.16f
            fun c(v: Long) = androidx.compose.ui.graphics.lerp(Color(v), Color.Black, dark)
            drawCircle(Brush.verticalGradient(0f to c(0xFFFFFFFF), 0.48f to c(0xFFE3E5E7), 0.52f to c(0xFFC6C9CC), 1f to c(0xFFF3F4F5)), face)
            drawOval(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.95f * (1 - depth * 0.6f)), Color.White.copy(alpha = 0.1f)), r - face, r),
                Offset(r - face * 0.72f, r - face * 0.94f), Size(face * 1.44f, face * 0.9f)
            )
        }
        GlyphIcon(glyph, Color(0xFF33373C), Modifier.size(size * 0.42f).offset(x = if (glyph == Glyph.PLAY) size * 0.03f else 0.dp))
    }
}

/** Small square-ish button sitting flush in the metal. */
@Composable
private fun MetalButton(label: String, glyph: Glyph, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(modifier.size(48.dp).press(label, source = source, onClick = onClick), Alignment.Center) {
        Box(Modifier.size(34.dp, 30.dp).gel(pressed), Alignment.Center) { GlyphIcon(glyph, MetalInk, Modifier.size(14.dp)) }
    }
}

private fun Modifier.gel(down: Boolean, radius: Dp = 7.dp) = drawBehind {
    val r = CornerRadius(radius.toPx())
    drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(0f, 1.2.dp.toPx()), size, r)
    drawRoundRect(
        if (down) Brush.verticalGradient(listOf(Color(0xFF8E949B), Color(0xFFB4B9BF)))
        else Brush.verticalGradient(0f to Color(0xFFFEFEFE), 0.5f to Color(0xFFE6E8EA), 0.52f to Color(0xFFD5D8DB), 1f to Color(0xFFEDEEEF)),
        cornerRadius = r
    )
    drawRoundRect(Color(0xFF777C82), cornerRadius = r, style = Stroke(1.dp.toPx()))
}

@Composable
private fun GelButton(label: String, glyph: Glyph?, modifier: Modifier = Modifier, blue: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val ink = if (blue) Color.White else Ink
    Box(modifier.height(48.dp).press(label, source = source, onClick = onClick), Alignment.Center) {
        Row(
            Modifier
                .height(34.dp)
                .then(if (blue) Modifier.aqua(pressed) else Modifier.gel(pressed, 17.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            glyph?.let { GlyphIcon(it, ink, Modifier.size(13.dp)) }
            Text(
                label, color = ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                style = if (blue) TextStyle(shadow = Shadow(Color(0x80123E7C), Offset(0f, 2f), 2f)) else TextStyle.Default
            )
        }
    }
}

private fun Modifier.aqua(down: Boolean) = drawBehind {
    val r = CornerRadius(size.height / 2)
    drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(0f, 1.2.dp.toPx()), size, r)
    drawRoundRect(
        Brush.verticalGradient(
            if (down) listOf(Color(0xFF1B4E9C), Color(0xFF2F70C4), Color(0xFF4E92DA))
            else listOf(Color(0xFF3F86DC), Color(0xFF2468C6), Color(0xFF3F8EE4), Color(0xFF6DB4F4))
        ), cornerRadius = r
    )
    drawRoundRect(Color(0xFF1B457F), cornerRadius = r, style = Stroke(1.dp.toPx()))
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f)), 1.dp.toPx(), size.height * 0.45f),
        Offset(size.height * 0.28f, 1.6.dp.toPx()), Size(size.width - size.height * 0.56f, size.height * 0.4f), CornerRadius(size.height * 0.2f)
    )
}

@Composable
private fun Transport(now: LibraryNow, actions: LibraryActions, feel: Feel, small: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ChromeButton("Previous song", Glyph.PREVIOUS, if (small) 38.dp else 42.dp) { feel.skip(); actions.previous() }
        ChromeButton(if (now.isPlaying) "Pause" else "Play", if (now.isPlaying) Glyph.PAUSE else Glyph.PLAY, if (small) 48.dp else 54.dp) { feel.key(); actions.togglePlay() }
        ChromeButton("Next song", Glyph.NEXT, if (small) 38.dp else 42.dp) { feel.skip(); actions.next() }
    }
}

@Composable
private fun Toolbar(now: LibraryNow, time: () -> Double, actions: LibraryActions, feel: Feel, wide: Boolean, query: String, onQuery: (String) -> Unit) {
    val close = @Composable { MetalButton("Close library", Glyph.CLOSE) { feel.tap(); actions.close() } }
    if (wide) Row(Modifier.fillMaxWidth().height(94.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Transport(now, actions, feel)
        Spacer(Modifier.width(10.dp))
        VolumeSlider(now.volume, actions, feel, Modifier.width(112.dp))
        Spacer(Modifier.width(16.dp))
        LcdDisplay(now, time, actions, feel, Modifier.weight(1f).height(74.dp))
        Spacer(Modifier.width(16.dp))
        SearchField(query, Modifier.width(176.dp), onQuery)
        close()
    } else Column(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Transport(now, actions, feel)
            Spacer(Modifier.width(12.dp))
            LcdDisplay(now, time, actions, feel, Modifier.weight(1f).height(74.dp))
            close()
        }
        Row(Modifier.padding(end = 6.dp, top = 2.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            VolumeSlider(now.volume, actions, feel, Modifier.width(186.dp).padding(start = 6.dp))
            Spacer(Modifier.weight(1f))
            SearchField(query, Modifier.width(280.dp), onQuery)
        }
    }
}

/** Follows a finger along a horizontal strip and reports how far along it is. */
private fun Modifier.slide(insetDp: Dp = 0.dp, onStart: () -> Unit, onMove: (Float) -> Unit, onEnd: () -> Unit) = pointerInput(Unit) {
    val inset = insetDp.toPx()
    fun ratio(x: Float) = ((x - inset) / (size.width - inset * 2).coerceAtLeast(1f)).coerceIn(0f, 1f)
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        onStart()
        onMove(ratio(down.position.x))
        try {
            horizontalDrag(down.id) { it.consume(); onMove(ratio(it.position.x)) }
        } finally {
            onEnd()
        }
    }
}

@Composable
private fun VolumeSlider(level: Float, actions: LibraryActions, feel: Feel, modifier: Modifier) {
    var held by remember { mutableStateOf<Float?>(null) }
    val step = remember { intArrayOf(-1) }
    val shown = held ?: level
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
            drawRoundRect(Color.White.copy(alpha = 0.6f), Offset(inset - 2, y - h / 2 + 1.2.dp.toPx()), Size(size.width - inset * 2 + 4, h), r)
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF5E6368), Color(0xFF9BA0A5)), y - h / 2, y + h / 2), Offset(inset - 2, y - h / 2), Size(size.width - inset * 2 + 4, h), r)
            knob(Offset(inset + (size.width - inset * 2) * shown, y), 8.dp.toPx())
        }
        GlyphIcon(Glyph.SPEAKER, MetalInk, Modifier.size(16.dp))
    }
}

private fun DrawScope.knob(at: Offset, r: Float) {
    drawCircle(Color.Black.copy(alpha = 0.22f), r + 1, at + Offset(0f, r * 0.2f))
    drawCircle(Color(0xFF63686E), r, at)
    drawCircle(Brush.verticalGradient(listOf(Color.White, Color(0xFFC4C8CC), Color(0xFFF2F3F4)), at.y - r, at.y + r), r - 1.dp.toPx(), at)
}

@Composable
private fun SearchField(query: String, modifier: Modifier, onQuery: (String) -> Unit) {
    val focus = LocalFocusManager.current
    BasicTextField(
        query, onQuery, modifier.height(44.dp),
        singleLine = true,
        textStyle = TextStyle(color = Ink, fontSize = 15.sp),
        cursorBrush = SolidColor(Color(0xFF2C73D0)),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { field ->
            Row(
                Modifier.padding(vertical = 5.dp).drawBehind {
                    val r = CornerRadius(size.height / 2)
                    drawRoundRect(Color.White.copy(alpha = 0.6f), Offset(0f, 1.2.dp.toPx()), size, r)
                    drawRoundRect(Color.White, cornerRadius = r)
                    drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent), 0f, 7.dp.toPx()), cornerRadius = r)
                    drawRoundRect(Color(0xFF7E8389), cornerRadius = r, style = Stroke(1.dp.toPx()))
                }.padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlyphIcon(Glyph.SEARCH, InkSoft, Modifier.size(14.dp))
                Box(Modifier.weight(1f).padding(horizontal = 8.dp), Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Search songs", color = Color(0xFF747A82), fontSize = 15.sp, maxLines = 1)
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

// ---- LCD --------------------------------------------------------------------------------------------------------------

private fun Modifier.lcd(radius: Dp = 10.dp) = drawBehind {
    val r = CornerRadius(radius.toPx())
    drawRoundRect(Color.White.copy(alpha = 0.7f), Offset(0f, 1.5.dp.toPx()), size, r)
    drawRoundRect(Brush.verticalGradient(0f to Color(0xFFE4E8CB), 0.5f to Color(0xFFEDF0DA), 0.51f to Color(0xFFDDE2C2), 1f to Color(0xFFE9ECD3)), cornerRadius = r)
    drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent), 0f, 8.dp.toPx()), cornerRadius = r)
    drawRoundRect(Color(0xFF6E7360), cornerRadius = r, style = Stroke(1.2.dp.toPx()))
}

@Composable
private fun LcdLine(text: String, size: Int, color: Color = LcdInk, weight: FontWeight = FontWeight.Medium, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Center) =
    Text(text, modifier, color, fontSize = size.sp, fontWeight = weight, textAlign = align, maxLines = 1, overflow = TextOverflow.Ellipsis, style = TextStyle(fontFeatureSettings = "tnum"))

@Composable
private fun LcdDisplay(now: LibraryNow, time: () -> Double, actions: LibraryActions, feel: Feel, modifier: Modifier) {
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
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
            drawRect(LcdInk, Offset(inset - 1, y - h / 2), Size(w + 2, h), style = Stroke(1.dp.toPx()))
            drawRect(LcdInk.copy(alpha = 0.32f), Offset(inset, y - h / 2 + 1), Size(x - inset, h - 2))
            val d = 5.dp.toPx()
            drawPath(Path().apply { moveTo(x, y - d); lineTo(x + d, y); lineTo(x, y + d); lineTo(x - d, y); close() }, LcdInk)
        }
        LcdLine("-" + formatPlaybackTime((total - second).coerceAtLeast(0.0)), 11, modifier = Modifier.width(42.dp), align = TextAlign.Right)
    }
}

/** Now playing along the bottom of the cover screen. */
@Composable
private fun CompactPlayer(now: LibraryNow, time: () -> Double, actions: LibraryActions, feel: Feel) {
    Row(Modifier.fillMaxWidth().height(80.dp).padding(start = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).height(60.dp).lcd(8.dp).padding(start = 6.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (now.title.isNotBlank()) {
                NowArt(now, Modifier.size(46.dp).border(1.dp, LcdInk.copy(alpha = 0.5f)))
                Spacer(Modifier.width(9.dp))
            }
            Column(Modifier.weight(1f)) {
                LcdLine(now.title.ifBlank { "Tap a song to start" }, 14, weight = FontWeight.SemiBold, modifier = Modifier.fillMaxWidth(), align = if (now.title.isBlank()) TextAlign.Center else TextAlign.Left)
                if (now.title.isNotBlank()) {
                    LcdLine(now.artist, 12, LcdSoft, modifier = Modifier.fillMaxWidth(), align = TextAlign.Left)
                    Canvas(Modifier.fillMaxWidth().padding(top = 4.dp).height(5.dp)) {
                        drawRect(LcdInk, style = Stroke(1.dp.toPx()))
                        drawRect(LcdInk.copy(alpha = 0.55f), size = Size(size.width * (time() / now.duration.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f), size.height))
                    }
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        Transport(now, actions, feel, small = true)
    }
}

@Composable
private fun NowArt(now: LibraryNow, modifier: Modifier) {
    Crossfade(now.artwork, modifier, tween(350), label = "art") { art ->
        if (art != null) Image(art, "Album cover", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else BlankCover(now.title, Modifier.fillMaxSize())
    }
}

@Composable
private fun NowPlayingArt(now: LibraryNow) {
    AnimatedVisibility(now.title.isNotBlank(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column {
            Box(
                Modifier.fillMaxWidth().height(24.dp).background(Brush.verticalGradient(listOf(Color(0xFFF2F3F5), Color(0xFFC9CDD3)))).drawBehind {
                    drawLine(Color(0xFF8D949D), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx())
                    drawLine(Color(0xFF8D949D), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                }, Alignment.Center
            ) { Text("Now Playing", color = MetalInk, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
            NowArt(now, Modifier.fillMaxWidth().aspectRatio(1f))
        }
    }
}

// ---- Source list ------------------------------------------------------------------------------------------------------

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

// ---- Content pane -----------------------------------------------------------------------------------------------------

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
            // The cover screen already has the page's name in its metal bar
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
            // The cover screen already has the title in its metal bar, except inside an album opened from the grid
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

private fun Modifier.ruled(rowDp: Dp = 48.dp) = drawBehind {
    val h = rowDp.toPx()
    var y = h
    while (y < size.height) { drawRect(Stripe, Offset(0f, y), Size(size.width, minOf(h, size.height - y))); y += h * 2 }
}

/** The striped "working on it" bar. */
@Composable
private fun BarberPole(modifier: Modifier) {
    val move by rememberInfiniteTransition(label = "pole").animateFloat(0f, 1f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "pole")
    Canvas(modifier.clip(RoundedCornerShape(50)).semantics { contentDescription = "Loading" }) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFFBBD9F8), Color(0xFFE8F4FF), Color(0xFFA5CDF5))))
        val w = size.height * 1.7f
        var x = -w * 2 + move * w
        while (x < size.width + w) {
            drawPath(Path().apply { moveTo(x, size.height); lineTo(x + w / 2, size.height); lineTo(x + w / 2 + size.height, 0f); lineTo(x + size.height, 0f); close() },
                Brush.verticalGradient(listOf(Color(0xFF3F86DC), Color(0xFF66AAF0), Color(0xFF2468C6))))
            x += w
        }
        drawRoundRect(Color(0xFF6C7C90), cornerRadius = CornerRadius(size.height / 2), style = Stroke(1.dp.toPx()))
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

// ---- Songs ------------------------------------------------------------------------------------------------------------

@Immutable
private data class Cover(val key: String, val title: String, val subtitle: String, val artworkUrl: String?)

@Composable
private fun SongArea(
    lines: List<SongLine>, all: List<SongLine>, layout: LibraryLayout, browse: Boolean, artist: String?, album: String?, onArtist: (String?) -> Unit, onAlbum: (String?) -> Unit,
    sort: SongSort, descending: Boolean, onSort: (SongSort) -> Unit, selected: String?, playing: String?, isPlaying: Boolean, list: LazyListState,
    unfolded: Boolean, feel: Feel, onPlay: (SongLine) -> Unit, onQueue: (LibraryTrack) -> Unit, onOpenAlbum: (String) -> Unit, modifier: Modifier
) {
    val covers = remember(lines, layout == LibraryLayout.LIST) {
        if (layout == LibraryLayout.LIST) emptyList()
        else lines.distinctBy { it.track.album }.map { Cover(it.track.album, it.track.album.ifBlank { it.track.title }, it.track.mainArtist, it.track.artworkUrl) }
    }
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(browse, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column {
                    BrowsePane(all, artist, album, { feel.tap(); onArtist(it) }, { feel.tap(); onAlbum(it) }, Modifier.height((room * 0.38f).coerceIn(150.dp, 260.dp)))
                    Box(Modifier.fillMaxWidth().height(5.dp).background(Brush.verticalGradient(listOf(Color(0xFFE4E6E9), Color(0xFFA9AEB4)))))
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
            SongTable(lines, sort, descending, onSort, selected, playing, isPlaying, list, unfolded, feel, onPlay, onQueue, Modifier.weight(1f))
        }
    }
}

private class Columns(val artist: Boolean, val album: Boolean)

@Composable
private fun SongTable(
    lines: List<SongLine>, sort: SongSort, descending: Boolean, onSort: (SongSort) -> Unit, selected: String?, playing: String?, isPlaying: Boolean,
    list: LazyListState, unfolded: Boolean, feel: Feel, onPlay: (SongLine) -> Unit, onQueue: (LibraryTrack) -> Unit, modifier: Modifier
) {
    // Start at the playing song, then follow it, unless you've scrolled somewhere else yourself
    val previous = remember(list) { intArrayOf(-2) }
    LaunchedEffect(list, playing, lines) {
        val at = lines.indexOfFirst { it.key == playing }
        val visible = list.layoutInfo.visibleItemsInfo.map { it.index }
        val was = previous[0]
        previous[0] = at
        if (at < 0 || at in visible.drop(1).dropLast(2)) return@LaunchedEffect
        if (was == -2) list.scrollToItem(if (at < 5) 0 else at - 2)
        else if (was != at && was in visible && !list.isScrollInProgress) list.animateScrollToItem((at - 2).coerceAtLeast(0))
    }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = Columns(artist = unfolded, album = unfolded && maxWidth > 560.dp)
        val dated = remember(lines) { lines.any { it.track.addedAt.isNotEmpty() } }
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().height(if (unfolded) 34.dp else 38.dp).background(HeaderBrush).drawBehind { drawLine(Color(0xFF8D949D), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }.padding(end = 26.dp)) {
                HeaderCell("#", SongSort.ORDER, sort, descending, onSort, Modifier.width(44.dp), center = true)
                HeaderCell("Name", SongSort.NAME, sort, descending, onSort, Modifier.weight(if (unfolded) 1.5f else 1f))
                if (columns.artist || !unfolded) HeaderCell("Artist", SongSort.ARTIST, sort, descending, onSort, Modifier.weight(1f))
                if (columns.album) HeaderCell("Album", SongSort.ALBUM, sort, descending, onSort, Modifier.weight(1.1f))
                if (!unfolded && dated) HeaderCell("Added", SongSort.ADDED, sort, descending, onSort, Modifier.width(76.dp))
                HeaderCell("Time", SongSort.TIME, sort, descending, onSort, Modifier.width(62.dp), last = true)
            }
            Box(Modifier.weight(1f).ruled(if (unfolded) 48.dp else 58.dp)) {
                LazyColumn(Modifier.fillMaxSize().padding(end = 26.dp), list) {
                    itemsIndexed(lines, key = { _, l -> l.key }) { i, line ->
                        SongRow(line, i, line.key == selected, line.key == playing, isPlaying, columns, unfolded, onPlay, onQueue, Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
                    }
                }
                val letters = remember(lines, sort) {
                    { i: Int ->
                        lines.getOrNull(i)?.let { l ->
                            when (sort) {
                                SongSort.NAME -> letter(l.track.title)
                                SongSort.ARTIST -> letter(l.track.artist)
                                SongSort.ALBUM -> letter(l.track.album)
                                SongSort.ADDED -> l.track.addedAt.take(4)
                                SongSort.TIME -> formatPlaybackTime(l.track.duration)
                                SongSort.ORDER -> "${(i / 10) * 10 + 1}"
                            }
                        }.orEmpty()
                    }
                }
                ScrollBar(list, lines.size, letters, feel, Modifier.align(Alignment.CenterEnd))
            }
        }
    }
}

private fun letter(s: String): String = sortName(s).firstOrNull()?.let { if (it.isLetter()) it.uppercase() else "#" } ?: "#"

private val HeaderBrush = Brush.verticalGradient(0f to Color(0xFFFDFDFD), 0.5f to Color(0xFFEEF0F2), 0.51f to Color(0xFFDFE2E6), 1f to Color(0xFFEBEDF0))
private val HeaderSorted = Brush.verticalGradient(0f to Color(0xFFD9E8FA), 0.5f to Color(0xFFA9CBF2), 0.51f to Color(0xFF8DB9EB), 1f to Color(0xFFBBDBFA))

@Composable
private fun HeaderCell(label: String, column: SongSort, sort: SongSort, descending: Boolean, onSort: (SongSort) -> Unit, modifier: Modifier, center: Boolean = false, last: Boolean = false) {
    val on = column == sort
    Row(
        modifier.fillMaxHeight().then(if (on) Modifier.background(HeaderSorted) else Modifier)
            .drawBehind { if (!last) drawLine(Color(0xFFABB1B8), Offset(size.width, 3.dp.toPx()), Offset(size.width, size.height - 3.dp.toPx()), 1.dp.toPx()) }
            .clickable(onClickLabel = "Sort by $label") { onSort(column) }.semantics { selected = on }.padding(horizontal = if (center) 0.dp else 8.dp),
        if (center) Arrangement.Center else Arrangement.Start, Alignment.CenterVertically
    ) {
        Text(label, if (center) Modifier else Modifier.weight(1f), Ink, fontSize = 13.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (on && !center) Canvas(Modifier.size(8.dp, 6.dp)) {
            drawPath(Path().apply {
                if (descending) { moveTo(0f, 0f); lineTo(size.width, 0f); lineTo(size.width / 2, size.height) }
                else { moveTo(0f, size.height); lineTo(size.width, size.height); lineTo(size.width / 2, 0f) }
                close()
            }, Color(0xFF33507A))
        }
    }
}

@Composable
private fun SongRow(line: SongLine, index: Int, selected: Boolean, isCurrent: Boolean, isPlaying: Boolean, columns: Columns, unfolded: Boolean, onPlay: (SongLine) -> Unit, onQueue: (LibraryTrack) -> Unit, modifier: Modifier) {
    val t = line.track
    val ink = if (selected) Color.White else Ink
    val soft = if (selected) Color.White.copy(alpha = 0.92f) else InkSoft
    val glow by animateFloatAsState(if (selected) 1f else 0f, tween(180), label = "selection")
    Row(
        modifier.fillMaxWidth().height(if (unfolded) 48.dp else 58.dp).background(if (index % 2 == 0) Color.White else Stripe)
            .drawBehind { if (glow > 0f) drawRect(BlueSelection, alpha = glow) }
            .songTouch(if (line.from == QUEUE) null else ({ onQueue(t) })) { onPlay(line) }.semantics { this.selected = selected; role = Role.Button },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(44.dp), Alignment.Center) {
            if (isCurrent) GlyphIcon(if (isPlaying) Glyph.SPEAKER else Glyph.QUIET, if (selected) Color.White else Color(0xFF2C73D0), Modifier.size(17.dp).semantics { contentDescription = "Now playing" })
            else Text("${line.number}", color = soft, fontSize = if (line.number > 999) 11.sp else 12.sp, style = TextStyle(fontFeatureSettings = "tnum"))
        }
        Row(Modifier.weight(if (unfolded) 1.5f else 1f), verticalAlignment = Alignment.CenterVertically) {
            CoverArt(t.artworkUrl, t.album.ifBlank { t.title }, Modifier.size(if (unfolded) 36.dp else 44.dp))
            Column(Modifier.weight(1f).padding(start = 9.dp, end = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cell(t.title, ink, 15, Modifier.weight(1f, fill = false), if (selected) FontWeight.SemiBold else FontWeight.Normal)
                    if (t.explicit) Text(
                        "E", Modifier.padding(start = 6.dp).background(if (selected) Color.White.copy(alpha = 0.9f) else Color(0xFF8B929A), RoundedCornerShape(2.dp)).padding(horizontal = 4.dp),
                        if (selected) Color(0xFF2C73D0) else Color.White, fontSize = 9.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
                if (!unfolded) Cell(listOf(t.artist, t.album).filter { it.isNotBlank() }.joinToString(" · "), soft, 13)
            }
        }
        if (columns.artist) Cell(t.artist, ink, 14, Modifier.weight(1f).padding(horizontal = 8.dp))
        if (columns.album) Cell(t.album, ink, 14, Modifier.weight(1.1f).padding(horizontal = 8.dp))
        Text(if (t.duration > 0) formatPlaybackTime(t.duration) else "", Modifier.width(62.dp).padding(end = 10.dp), ink, fontSize = 13.sp, textAlign = TextAlign.Right, maxLines = 1, style = TextStyle(fontFeatureSettings = "tnum"))
    }
}

/** Table text always starts at the left edge of its column, Hebrew titles included. */
@Composable
private fun Cell(text: String, color: Color, size: Int, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Normal) =
    Text(text, modifier, color, fontSize = size.sp, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)

/** Blue scroll bar. Dragging it shows where you are and ticks at every new letter. */
@Composable
private fun ScrollBar(list: LazyListState, count: Int, label: (Int) -> String, feel: Feel, modifier: Modifier) {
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
    BoxWithConstraints(
        modifier.fillMaxHeight().width(26.dp).background(Brush.horizontalGradient(listOf(Color(0xFFD5D9DE), Color(0xFFF7F8F9), Color(0xFFEDEFF1))))
            .drawBehind { drawLine(Color(0xFFB4B9C0), Offset.Zero, Offset(0f, size.height), 1.dp.toPx()) }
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

// ---- Browse columns ---------------------------------------------------------------------------------------------------

@Composable
private fun BrowsePane(lines: List<SongLine>, artist: String?, album: String?, onArtist: (String?) -> Unit, onAlbum: (String?) -> Unit, modifier: Modifier) {
    val artists = remember(lines) { lines.map { it.track.mainArtist }.filter { it.isNotBlank() }.distinct().sortedBy(::sortName) }
    val albums = remember(lines, artist) { lines.filter { artist == null || it.track.mainArtist == artist }.map { it.track.album }.filter { it.isNotBlank() }.distinct().sortedBy(::sortName) }
    Row(modifier.fillMaxWidth()) {
        BrowseColumn("Artist", "artist", artists, artist, onArtist)
        Box(Modifier.width(1.dp).fillMaxHeight().background(Color(0xFF8D949D)))
        BrowseColumn("Album", "album", albums, album, onAlbum)
    }
}

@Composable
private fun RowScope.BrowseColumn(title: String, noun: String, names: List<String>, picked: String?, onPick: (String?) -> Unit) {
    Column(Modifier.weight(1f).fillMaxHeight()) {
        Box(Modifier.fillMaxWidth().height(26.dp).background(HeaderBrush).drawBehind { drawLine(Color(0xFF8D949D), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }, Alignment.Center) {
            Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            item(key = "\u0000all") { BrowseRow("All (${names.size} ${if (names.size == 1) noun else noun + "s"})", picked == null) { onPick(null) } }
            itemsIndexed(names, key = { _, n -> n }) { _, n -> BrowseRow(n, n == picked) { onPick(n) } }
        }
    }
}

@Composable
private fun BrowseRow(name: String, on: Boolean, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().height(44.dp).then(if (on) Modifier.background(BlueSelection) else Modifier).clickable(onClick = onClick).semantics { selected = on }.padding(horizontal = 12.dp),
    Alignment.CenterStart
) { Cell(name, if (on) Color.White else Ink, 14, weight = if (on) FontWeight.SemiBold else FontWeight.Normal) }

// ---- Albums and artists -----------------------------------------------------------------------------------------------

@Composable
private fun CollectionArea(items: List<LibraryCollection>, layout: LibraryLayout, artists: Boolean, unfolded: Boolean, feel: Feel, onOpen: (String) -> Unit, modifier: Modifier) {
    val covers = remember(items) { items.map { Cover(it.uri, it.title, it.subtitle, it.artworkUrl) } }
    if (layout == LibraryLayout.GRID) return CoverGrid(covers, { i -> covers.getOrNull(i)?.let { onOpen(it.key) } }, unfolded, feel, modifier)
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(layout == LibraryLayout.FLOW, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                CoverFlow(covers, 0, feel, Modifier.fillMaxWidth().height((room * 0.55f).coerceIn(190.dp, 360.dp)), onSettle = { scope.launch { list.animateScrollToItem(it) } }) { i -> covers.getOrNull(i)?.let { onOpen(it.key) } }
            }
            Box(Modifier.weight(1f).ruled(60.dp)) {
                LazyColumn(Modifier.fillMaxSize().padding(end = 26.dp), list) {
                    itemsIndexed(items, key = { _, c -> c.uri }) { i, c ->
                        Row(
                            Modifier.fillMaxWidth().height(60.dp).background(if (i % 2 == 0) Color.White else Stripe).clickable(role = Role.Button) { onOpen(c.uri) }.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CoverArt(c.artworkUrl, c.title, Modifier.size(46.dp).then(if (artists) Modifier.clip(CircleShape) else Modifier))
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                Cell(c.title, Ink, 16)
                                if (c.subtitle.isNotBlank()) Cell(c.subtitle, InkSoft, 13)
                            }
                            if (c.trackCount > 0) Text("${c.trackCount} ${if (c.trackCount == 1) "song" else "songs"}", Modifier.padding(end = 12.dp), InkSoft, fontSize = 13.sp)
                            GlyphIcon(Glyph.FORWARD, Color(0xFF8A9199), Modifier.size(12.dp))
                        }
                    }
                }
                ScrollBar(list, items.size, { i -> items.getOrNull(i)?.let { letter(it.title) }.orEmpty() }, feel, Modifier.align(Alignment.CenterEnd))
            }
        }
    }
}

@Composable
private fun CoverGrid(covers: List<Cover>, onOpen: (Int) -> Unit, unfolded: Boolean, feel: Feel, modifier: Modifier) {
    LazyVerticalGrid(
        GridCells.Adaptive(if (unfolded) 138.dp else 128.dp), modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.White, Color(0xFFF1F4F8)))),
        contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        itemsIndexed(covers, key = { _, c -> c.key }) { i, c ->
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
            Column(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clickable(source, null, role = Role.Button) { feel.tap(); onOpen(i) }) {
                CoverArt(c.artworkUrl, c.title, Modifier.fillMaxWidth().aspectRatio(1f).shadow(5.dp))
                Text(c.title, Modifier.padding(top = 8.dp).fillMaxWidth(), Ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)
                Text(c.subtitle, Modifier.fillMaxWidth(), InkSoft, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Left)
            }
        }
    }
}

// ---- Cover flow -------------------------------------------------------------------------------------------------------

@Composable
private fun CoverFlow(covers: List<Cover>, start: Int, feel: Feel, modifier: Modifier, onSettle: (Int) -> Unit, onOpen: (Int) -> Unit) {
    if (covers.isEmpty()) return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val position = remember(covers) { Animatable(start.coerceIn(covers.indices).toFloat()) }
    val centre by remember(covers) { derivedStateOf { position.value.roundToInt().coerceIn(covers.indices) } }
    val settle by rememberUpdatedState(onSettle)
    val last = covers.lastIndex.toFloat()
    val onShow by rememberUpdatedState(covers)

    fun glide(to: Int, velocity: Float = 0f) = scope.launch {
        position.animateTo(to.coerceIn(covers.indices).toFloat(), spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessLow), velocity)
        if (onShow === covers) settle(position.value.roundToInt()) // the row may have changed on the way
    }
    LaunchedEffect(covers) { snapshotFlow { centre }.distinctUntilChanged().drop(1).collect { feel.detent() } }

    BoxWithConstraints(
        modifier.background(Brush.verticalGradient(0f to Color(0xFF05060A), 0.62f to Color(0xFF12141B), 1f to Color(0xFF000000))).clipToBounds()
    ) {
        val s = minOf(maxHeight * 0.62f, maxWidth * 0.5f)
        val px = with(density) { s.toPx() }
        val top = maxHeight * 0.07f
        val step = px * 0.62f
        val drag = rememberDraggableState { d ->
            scope.launch {
                val at = position.value
                // Past either end it gets harder to pull
                val give = if ((at <= 0f && d > 0) || (at >= last && d < 0)) 0.3f else 1f
                position.snapTo((at - d / step * give).coerceIn(-0.4f, last + 0.4f))
            }
        }
        Box(
            Modifier.fillMaxSize().draggable(drag, Orientation.Horizontal, onDragStarted = { position.stop() }, onDragStopped = { v ->
                val speed = -v / step
                val target = (position.value + speed * 0.28f).roundToInt()
                if (target < 0 || target > last) feel.bump()
                glide(target, speed)
            })
        ) {
            for (i in (centre - 7).coerceAtLeast(0)..(centre + 7).coerceAtMost(covers.lastIndex)) key(covers[i].key) {
                Column(
                    Modifier.align(Alignment.TopCenter).offset(y = top).zIndex(100f - abs(i - centre)).graphicsLayer {
                        val d = i - position.value
                        val t = d.coerceIn(-1f, 1f)
                        translationX = t * px * 0.78f + (d - t) * px * 0.29f
                        rotationY = -t * 58f
                        cameraDistance = 14f
                        val z = 1f - 0.16f * abs(t)
                        scaleX = z
                        scaleY = z
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.36f)
                        alpha = (7.4f - abs(d)).coerceIn(0f, 1f)
                    }.clickable(remember { MutableInteractionSource() }, null, onClickLabel = if (i == centre) "Open" else "Show") {
                        if (i == centre) onOpen(i) else glide(i)
                    }.semantics { contentDescription = "${covers[i].title}, ${covers[i].subtitle}" }
                ) {
                    CoverArt(covers[i].artworkUrl, covers[i].title, Modifier.size(s))
                    Box(Modifier.size(s, s * 0.42f).clipToBounds().drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(listOf(Color(0x8C0A0C12), Color(0xFF0C0E14))))
                    }) { CoverArt(covers[i].artworkUrl, covers[i].title, Modifier.wrapContentHeight(Alignment.Top, unbounded = true).size(s).graphicsLayer { scaleY = -1f }) }
                }
            }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000), Color.Black))).padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val c = covers[centre]
            Text(c.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(c.subtitle, color = Color(0xFFB9C0CA), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (covers.size > 1) FlowSlider({ (position.value / last).coerceIn(0f, 1f) }, covers.size, Modifier.widthIn(max = 420.dp).fillMaxWidth(), { r -> scope.launch { position.snapTo(r * last) } }) { glide(position.value.roundToInt()) }
        }
    }
}

@Composable
private fun FlowSlider(at: () -> Float, count: Int, modifier: Modifier, onMove: (Float) -> Unit, onEnd: () -> Unit) {
    val move by rememberUpdatedState(onMove)
    val end by rememberUpdatedState(onEnd)
    Canvas(modifier.height(30.dp).semantics { contentDescription = "Cover flow position" }.slide(24.dp, {}, { move(it) }, { end() })) {
        val h = 12.dp.toPx()
        val y = (size.height - h) / 2
        val r = CornerRadius(h / 2)
        drawRoundRect(Color(0xFF1B1E25), Offset(0f, y), Size(size.width, h), r)
        drawRoundRect(Color(0xFF4A505A), Offset(0f, y), Size(size.width, h), r, style = Stroke(1.dp.toPx()))
        val w = (size.width / count).coerceIn(48.dp.toPx(), size.width * 0.5f)
        val x = (size.width - w) * at()
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF9AA1AC), Color(0xFF5B626D)), y, y + h), Offset(x, y), Size(w, h), r)
    }
}

// ---- Covers -----------------------------------------------------------------------------------------------------------

@Composable
private fun CoverArt(url: String?, title: String, modifier: Modifier) {
    Box(modifier) {
        BlankCover(title, Modifier.fillMaxSize())
        if (!url.isNullOrBlank()) AuraAsyncImage(url, null, modifier = Modifier.fillMaxSize())
    }
}

/** A plain sleeve in a colour of its own, for covers that are missing or still loading. */
@Composable
private fun BlankCover(title: String, modifier: Modifier) {
    val hue = remember(title) { ((title.hashCode() % 360) + 360) % 360f }
    Canvas(modifier) {
        drawRect(Brush.linearGradient(listOf(Color.hsv(hue, 0.30f, 0.80f), Color.hsv((hue + 28) % 360f, 0.46f, 0.50f)), Offset.Zero, Offset(size.width, size.height)))
        val g = size.minDimension * 0.42f
        translate(Offset((size.width - g) / 2, (size.height - g) / 2)) { glyph(Glyph.NOTE, Color.White.copy(alpha = 0.72f), Size(g, g)) }
    }
}

private inline fun DrawScope.translate(by: Offset, block: DrawScope.() -> Unit) {
    drawContext.transform.translate(by.x, by.y)
    block()
    drawContext.transform.translate(-by.x, -by.y)
}

// ---- Icons ------------------------------------------------------------------------------------------------------------

private enum class SourceIcon { QUEUE, HEART, DISC, PERSON, NOTE, PLAYLIST }

private fun heart(w: Float, h: Float) = Path().apply {
    moveTo(w * 0.5f, h * 0.93f)
    cubicTo(w * 0.12f, h * 0.64f, 0f, h * 0.46f, 0f, h * 0.29f)
    cubicTo(0f, h * 0.02f, w * 0.38f, -h * 0.04f, w * 0.5f, h * 0.24f)
    cubicTo(w * 0.62f, -h * 0.04f, w, h * 0.02f, w, h * 0.29f)
    cubicTo(w, h * 0.46f, w * 0.88f, h * 0.64f, w * 0.5f, h * 0.93f)
    close()
}

private fun DrawScope.sourceIcon(icon: SourceIcon) {
    val w = size.width
    val h = size.height
    fun shade(light: Long, dark: Long) = Brush.verticalGradient(listOf(Color(light), Color(dark)))
    val rim = Stroke(1.dp.toPx())
    when (icon) {
        SourceIcon.HEART -> { drawPath(heart(w, h), shade(0xFFFF8A8F, 0xFFD02238)); drawPath(heart(w, h), Color(0xFF9E1226), style = rim) }
        SourceIcon.DISC -> {
            drawCircle(shade(0xFFF7F9FB, 0xFF9FABB9)); drawCircle(Color(0xFF5E6B7A), style = rim)
            drawArc(Color(0x665AA9F0), -60f, 50f, true); drawArc(Color(0x66F0A35A), 120f, 50f, true)
            drawCircle(Color(0xFF5E6B7A), w * 0.17f, style = rim); drawCircle(Color.White, w * 0.12f)
        }
        SourceIcon.PERSON -> {
            val body = Path().apply { moveTo(w * 0.08f, h); cubicTo(w * 0.08f, h * 0.5f, w * 0.92f, h * 0.5f, w * 0.92f, h); close() }
            drawPath(body, shade(0xFF8ACB8E, 0xFF2F8444)); drawPath(body, Color(0xFF1E5E30), style = rim)
            drawCircle(shade(0xFFFFE0BC, 0xFFE0A468), w * 0.24f, Offset(w / 2, h * 0.32f)); drawCircle(Color(0xFF9C6530), w * 0.24f, Offset(w / 2, h * 0.32f), style = rim)
        }
        SourceIcon.NOTE -> { drawRoundRect(shade(0xFFB79BEE, 0xFF6A41B8), cornerRadius = CornerRadius(w * 0.22f)); drawRoundRect(Color(0xFF472785), cornerRadius = CornerRadius(w * 0.22f), style = rim); translate(Offset(w * 0.2f, h * 0.2f)) { glyph(Glyph.NOTE, Color.White, Size(w * 0.6f, h * 0.6f)) } }
        SourceIcon.PLAYLIST -> {
            val at = Offset(w * 0.1f, 0f)
            val s = Size(w * 0.8f, h)
            drawRoundRect(shade(0xFFFFFFFF, 0xFFD3E2F5), at, s, CornerRadius(w * 0.08f)); drawRoundRect(Color(0xFF5A7CA8), at, s, CornerRadius(w * 0.08f), style = rim)
            for (i in 0..3) { val y = h * (0.21f + i * 0.2f); drawLine(Color(0xFF3F78C4), Offset(w * 0.26f, y), Offset(w * (if (i == 3) 0.56f else 0.75f), y), 1.6.dp.toPx(), StrokeCap.Round) }
        }
        SourceIcon.QUEUE -> {
            drawRoundRect(shade(0xFF8FC1F7, 0xFF2A69C4), cornerRadius = CornerRadius(w * 0.22f)); drawRoundRect(Color(0xFF1B4688), cornerRadius = CornerRadius(w * 0.22f), style = rim)
            drawPath(Path().apply { moveTo(w * 0.36f, h * 0.25f); lineTo(w * 0.76f, h * 0.5f); lineTo(w * 0.36f, h * 0.75f); close() }, Color.White)
        }
    }
}

private enum class Glyph { PLAY, PAUSE, NEXT, PREVIOUS, NOTE, SPEAKER, QUIET, LIST, GRID, FLOW, BROWSE, SEARCH, CLOSE, BACK, FORWARD, SHUFFLE }

@Composable
private fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier) = Canvas(modifier) { glyph(glyph, color, size) }

private fun DrawScope.glyph(glyph: Glyph, color: Color, box: Size) {
    val w = box.width
    val h = box.height
    val line = Stroke(w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun tri(x: Float, y: Float, tw: Float, th: Float, right: Boolean = true) = drawPath(Path().apply {
        if (right) { moveTo(x, y); lineTo(x + tw, y + th / 2); lineTo(x, y + th) } else { moveTo(x + tw, y); lineTo(x, y + th / 2); lineTo(x + tw, y + th) }
        close()
    }, color)
    fun rect(x: Float, y: Float, rw: Float, rh: Float) = drawRect(color, Offset(x * w, y * h), Size(rw * w, rh * h))
    when (glyph) {
        Glyph.PLAY -> tri(w * 0.12f, 0f, w * 0.84f, h)
        Glyph.PAUSE -> { rect(0.14f, 0.04f, 0.26f, 0.92f); rect(0.60f, 0.04f, 0.26f, 0.92f) }
        Glyph.NEXT -> { tri(0f, h * 0.14f, w * 0.44f, h * 0.72f); tri(w * 0.42f, h * 0.14f, w * 0.44f, h * 0.72f); rect(0.86f, 0.14f, 0.13f, 0.72f) }
        Glyph.PREVIOUS -> { rect(0.01f, 0.14f, 0.13f, 0.72f); tri(w * 0.14f, h * 0.14f, w * 0.44f, h * 0.72f, false); tri(w * 0.56f, h * 0.14f, w * 0.44f, h * 0.72f, false) }
        Glyph.NOTE -> {
            drawOval(color, Offset(w * 0.06f, h * 0.68f), Size(w * 0.34f, h * 0.27f)); drawOval(color, Offset(w * 0.58f, h * 0.58f), Size(w * 0.34f, h * 0.27f))
            rect(0.31f, 0.16f, 0.09f, 0.66f); rect(0.83f, 0.06f, 0.09f, 0.66f)
            drawPath(Path().apply { moveTo(w * 0.31f, h * 0.16f); lineTo(w * 0.92f, h * 0.04f); lineTo(w * 0.92f, h * 0.24f); lineTo(w * 0.31f, h * 0.36f); close() }, color)
        }
        Glyph.SPEAKER, Glyph.QUIET -> {
            drawPath(Path().apply { moveTo(0f, h * 0.34f); lineTo(w * 0.2f, h * 0.34f); lineTo(w * 0.46f, h * 0.1f); lineTo(w * 0.46f, h * 0.9f); lineTo(w * 0.2f, h * 0.66f); lineTo(0f, h * 0.66f); close() }, color)
            val s = Stroke(w * 0.1f, cap = StrokeCap.Round)
            if (glyph == Glyph.SPEAKER) {
                drawArc(color, -42f, 84f, false, Offset(w * 0.34f, h * 0.29f), Size(w * 0.38f, h * 0.42f), style = s)
                drawArc(color, -46f, 92f, false, Offset(w * 0.26f, h * 0.1f), Size(w * 0.7f, h * 0.8f), style = s)
            }
        }
        Glyph.LIST -> for (i in 0..3) rect(0f, 0.08f + i * 0.25f, 1f, 0.11f)
        Glyph.GRID -> for (x in 0..1) for (y in 0..1) rect(x * 0.56f, y * 0.56f, 0.44f, 0.44f)
        Glyph.FLOW -> {
            rect(0.29f, 0.14f, 0.42f, 0.72f)
            for (left in listOf(true, false)) drawPath(Path().apply {
                fun x(v: Float) = if (left) v * w else (1 - v) * w
                moveTo(x(0f), h * 0.12f); lineTo(x(0.2f), h * 0.24f); lineTo(x(0.2f), h * 0.76f); lineTo(x(0f), h * 0.88f); close()
            }, color)
        }
        Glyph.BROWSE -> {
            drawRect(color, Offset(w * 0.05f, h * 0.1f), Size(w * 0.9f, h * 0.8f), style = Stroke(w * 0.1f))
            rect(0.05f, 0.5f, 0.9f, 0.1f); rect(0.45f, 0.1f, 0.1f, 0.45f)
        }
        Glyph.SEARCH -> { drawCircle(color, w * 0.34f, Offset(w * 0.42f, h * 0.42f), style = line); drawLine(color, Offset(w * 0.68f, h * 0.68f), Offset(w * 0.95f, h * 0.95f), w * 0.15f, StrokeCap.Round) }
        Glyph.CLOSE -> { val s = w * 0.17f; drawLine(color, Offset(w * 0.08f, h * 0.08f), Offset(w * 0.92f, h * 0.92f), s, StrokeCap.Round); drawLine(color, Offset(w * 0.92f, h * 0.08f), Offset(w * 0.08f, h * 0.92f), s, StrokeCap.Round) }
        Glyph.BACK -> tri(w * 0.08f, h * 0.04f, w * 0.72f, h * 0.92f, false)
        Glyph.FORWARD -> drawPath(Path().apply { moveTo(w * 0.3f, h * 0.08f); lineTo(w * 0.72f, h * 0.5f); lineTo(w * 0.3f, h * 0.92f) }, color, style = Stroke(w * 0.17f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        Glyph.SHUFFLE -> {
            for (up in listOf(true, false)) {
                fun y(v: Float) = (if (up) v else 1 - v) * h
                drawPath(Path().apply { moveTo(0f, y(0.78f)); lineTo(w * 0.2f, y(0.78f)); cubicTo(w * 0.5f, y(0.78f), w * 0.44f, y(0.22f), w * 0.72f, y(0.22f)) }, color, style = Stroke(w * 0.12f))
                drawPath(Path().apply { moveTo(w * 0.7f, y(0f)); lineTo(w, y(0.22f)); lineTo(w * 0.7f, y(0.44f)); close() }, color)
            }
        }
    }
}
