package com.aura.foldmusic.ui.screens.decks

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraMediaListenerService
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.HeardMonth
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LyricsService
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.partOf
import com.aura.foldmusic.ui.components.rememberPosition
import com.aura.foldmusic.ui.screens.asTrack
import com.aura.foldmusic.versionOf
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class IpodScreen {
    MENU, MUSIC, PLAYLISTS, ALBUMS, ARTISTS, SONGS, COVER_FLOW, NOW_PLAYING, LYRICS, UP_NEXT,
    EXTRAS, CLOCK, GAMES, BRICK, BLOCKS, SNAKE, TOWER, QUIZ, ALBUM_QUIZ, LISTENING, TOP_SONGS, TAPES, SETTINGS, MODELS, FINISHES, ABOUT
}

private enum class Key { PREVIOUS, MENU, PLAY, NEXT, CENTER }

/** One screen in the stack of menus; remembers which row was chosen when you come back to it. */
internal class IpodPage(val screen: IpodScreen, val title: String = "", val collection: LibraryCollection? = null) {
    var index by mutableIntStateOf(0)
}

/** Kept outside the composition so folding and unfolding returns you to the same iPod screen. */
internal object IpodMemory {
    val stack = mutableStateListOf(IpodPage(IpodScreen.MENU, "iPod"), IpodPage(IpodScreen.NOW_PLAYING, "Now Playing"))

    fun show(vararg pages: IpodPage) {
        stack.clear()
        stack += IpodPage(IpodScreen.MENU, "iPod")
        stack += pages
    }
}

/** [song] is there when the line is a song that can be queued. */
private class MenuItem(val row: LcdRow, val song: (() -> Track)? = null, val run: () -> Unit)

/**
 * The closed Fold 8 becomes the front of an iPod: body to every edge, screen on top, working wheel below.
 * MENU goes back a level (hold it for the top), the centre selects, the wheel scrolls or changes the volume.
 * Hold the centre for Aura's settings, hold play to put it to sleep, hold a skip button to run through the song.
 */
@Composable
fun ClassicIpodDeck(state: AuraUiState, controller: AuraController) {
    val context = LocalContext.current
    val settings = state.glowSettings
    val haptics = settings.hapticControls
    val savedSkin = IpodSkin.byId(settings.ipodSkinId)
    val library by controller.spotify.state.collectAsState()
    val scope = rememberCoroutineScope()

    val stack = IpodMemory.stack
    val page = stack.last()
    val game = IpodGames.of(page.screen)
    val playing = game?.stage == Stage.PLAYING
    var browseTick by remember { mutableIntStateOf(0) }
    var browsing by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubActive by remember { mutableStateOf(false) }
    var scrubRatio by remember { mutableFloatStateOf(0f) }
    var volume by remember { mutableFloatStateOf(state.volume) }
    var volumeTick by remember { mutableIntStateOf(0) }
    var volumeShown by remember { mutableStateOf(false) }
    var triedConnect by remember { mutableStateOf(false) }
    var letterTick by remember { mutableIntStateOf(0) }
    var letterShown by remember { mutableStateOf(false) }
    var touchTick by remember { mutableIntStateOf(0) }
    var lit by remember { mutableStateOf(true) }
    var asleep by remember { mutableStateOf(false) }

    val clicker = remember(settings.wheelClickSound) { if (settings.wheelClickSound) IpodClicker() else null }
    DisposableEffect(clicker) { onDispose { clicker?.release() } }

    val position = rememberPosition(controller, state.currentTime)
    fun liveRatio() = position.doubleValue.partOf(state.duration)
    val upcoming = state.upcomingTracks

    LaunchedEffect(state.volume, volumeShown) { if (!volumeShown) volume = state.volume }
    LaunchedEffect(volumeTick) { if (volumeTick > 0) { volumeShown = true; delay(1800); volumeShown = false } }
    LaunchedEffect(browseTick) { if (browseTick > 0) { browsing = true; delay(4500); browsing = false } }
    LaunchedEffect(letterTick) { if (letterTick > 0) { letterShown = true; delay(550); letterShown = false } }
    LaunchedEffect(page) { controller.moveOn() }
    LaunchedEffect(state.activeLyricIndex, browsing, page) {
        if (page.screen == IpodScreen.LYRICS && !browsing) state.activeLyricIndex?.let { page.index = it }
    }
    var wind by remember { mutableStateOf<Job?>(null) }
    /** Drops a skip button being held or a wheel half way through the song, without jumping anywhere. */
    fun letGo() {
        wind?.cancel(); wind = null
        if (scrubActive) { scrubActive = false; controller.cancelScrubbing() }
    }
    LaunchedEffect(state.currentTrack?.id) { browsing = false; scrubbing = false; letGo() }
    DisposableEffect(Unit) { onDispose { letGo() } }
    LaunchedEffect(touchTick, playing, settings.ipodBacklightSeconds) {
        lit = true
        if (!playing && settings.ipodBacklightSeconds > 0) { delay(settings.ipodBacklightSeconds * 1000L); lit = false }
    }
    // Left alone in a menu, an iPod drifts back to the song that is playing
    LaunchedEffect(touchTick, page, state.isPlaying) {
        if (state.isPlaying && page.screen !in STAY) {
            delay(40_000)
            IpodMemory.show(IpodPage(IpodScreen.NOW_PLAYING, "Now Playing"))
        }
    }
    LaunchedEffect(page) {
        page.collection?.let { controller.spotify.loadTracks(it.uri) }
        if (page.screen == IpodScreen.MUSIC && library.isLoggedIn) controller.spotify.refreshIfOld()
    }

    val tapes by controller.mixtapes.all.collectAsState()
    val months by controller.stats.ids.collectAsState()
    val thisMonth by controller.stats.month.collectAsState()
    val monthId = months.getOrNull(stack.lastOrNull { it.screen == IpodScreen.LISTENING }?.index ?: 0)
    val month by produceState(thisMonth, monthId, thisMonth) { value = if (monthId == null || monthId == thisMonth.id) thisMonth else controller.stats.load(monthId) }

    // Lists of iPods preview live on the body as you scroll, and are kept when you press the centre
    // Models differ in where the wheel sits, so another one only appears once the finger is off it
    var turning by remember { mutableStateOf(false) }
    var tried by remember { mutableIntStateOf(0) }
    if (page.screen == IpodScreen.MODELS && !turning) SideEffect { tried = page.index }
    val skin = when (page.screen) {
        IpodScreen.MODELS -> IpodEra.entries[(if (turning) tried else page.index).coerceIn(IpodEra.entries.indices)].let { e -> if (e == savedSkin.era) savedSkin else e.skins.first() }
        IpodScreen.FINISHES -> savedSkin.era.skins[page.index.coerceIn(savedSkin.era.skins.indices)]
        else -> savedSkin
    }
    val theme = remember(skin.era, settings.ipodOneColor, settings.ipodDarkScreen) { LcdTheme.of(skin.era, settings.ipodOneColor, settings.ipodDarkScreen) }

    fun open(screen: IpodScreen, title: String, of: LibraryCollection? = null, index: Int = 0) {
        stack += IpodPage(screen, title, of).also { it.index = index }
    }
    fun save(s: IpodSkin) = controller.updateGlowSettings { it.copy(ipodSkinId = s.id) }
    fun nowPlaying() { scrubbing = false; IpodMemory.show(IpodPage(IpodScreen.NOW_PLAYING, "Now Playing")) }
    fun connect() { triedConnect = true; controller.connectSpotify() }

    val waiting = page.collection?.let { it.uri in library.loading || (library.notes[it.uri] == null && library.error == null && library.tracks[it.uri] == null && library.artistAlbums[it.uri] == null) } == true
    val covers = remember(library.albums, upcoming, state.currentTrack?.id, state.currentArtwork) {
        if (library.albums.isNotEmpty()) library.albums.map { a -> FlowItem(a.title, a.subtitle, a.artworkUrl, null) { open(IpodScreen.SONGS, a.title, a) } }
        else listOfNotNull(state.currentTrack).map { FlowItem(it.title, it.artist, null, state.currentArtwork) { nowPlaying() } } +
            upcoming.map { t -> FlowItem(t.title, t.artist, null, controller.details.peekCover(t), { controller.details.findCover(t) }) { controller.selectTrack(t.id); nowPlaying() } }
    }

    // The quizzes: songs from every list you have, or else what was played lately
    if (page.screen == IpodScreen.QUIZ) {
        LaunchedEffect(library.isLoggedIn) { if (library.isLoggedIn) controller.spotify.loadEverySong() }
        LaunchedEffect(library.tracks, library.isLoading, library.loading.isEmpty(), upcoming, state.currentTrack?.id) {
            val quiz = IpodGames.quiz
            val songs = withContext(Dispatchers.Default) { quizSongs(library.tracks) }
            quiz.items = songs.ifEmpty {
                (listOfNotNull(state.currentTrack) + upcoming).distinctBy { it.title.lowercase() }
                    .map { t -> QuizItem(LyricsService.normalizeTitle(t.title), LyricsService.normalizeArtist(t.artist), t.album.ifBlank { t.title }) { controller.details.findCover(t) } }
            }
            quiz.loading = library.isLoading || library.loading.isNotEmpty()
        }
    }
    if (page.screen == IpodScreen.ALBUM_QUIZ) LaunchedEffect(covers) {
        IpodGames.albums.items = covers.distinctBy { it.title.lowercase() }.filter { it.art != null || it.artUrl != null || it.find != null }.map { f ->
            QuizItem(f.title, f.subtitle, f.artUrl ?: f.title) { context -> f.art ?: f.artUrl?.let { AuraImageCache.load(context, it) } ?: f.find?.invoke() }
        }
    }

    /** The rows of a menu page; null for screens that are not a list. */
    fun items(p: IpodPage): List<MenuItem>? {
        fun go(label: String, screen: IpodScreen, detail: String? = null, index: Int = 0) = MenuItem(LcdRow(label, detail)) { open(screen, label, index = index) }
        fun collections(list: List<LibraryCollection>, detail: Boolean) =
            list.map { c -> MenuItem(LcdRow(c.title, c.subtitle.takeIf { detail && it.isNotBlank() })) { open(IpodScreen.SONGS, c.title, c) } }
        return when (p.screen) {
            IpodScreen.MENU -> buildList {
                if (!state.isNotificationAccessEnabled) add(MenuItem(LcdRow("Connect Spotify")) { connect() })
                add(go("Music", IpodScreen.MUSIC))
                if (theme.color) add(go("Cover Flow", IpodScreen.COVER_FLOW))
                add(go("Lyrics", IpodScreen.LYRICS, index = state.activeLyricIndex ?: 0))
                add(go("Extras", IpodScreen.EXTRAS))
                add(go("Settings", IpodScreen.SETTINGS))
                if (library.isLoggedIn) add(MenuItem(LcdRow("Shuffle Songs", arrow = false)) { controller.playFromLibrary(SpotifyLibrary.LIKED, shuffle = true); nowPlaying() })
                add(MenuItem(LcdRow("Now Playing")) { open(IpodScreen.NOW_PLAYING, "Now Playing") })
            }
            IpodScreen.MUSIC -> buildList {
                if (library.isLoggedIn) {
                    add(go("Playlists", IpodScreen.PLAYLISTS))
                    add(go("Artists", IpodScreen.ARTISTS))
                    add(go("Albums", IpodScreen.ALBUMS))
                    add(MenuItem(LcdRow("Liked Songs")) {
                        open(IpodScreen.SONGS, "Liked Songs", LibraryCollection(SpotifyLibrary.LIKED, SpotifyLibrary.LIKED, "Liked Songs"))
                    })
                    if (tapes.any { it.songs.isNotEmpty() }) add(go("Mixtapes", IpodScreen.TAPES))
                } else add(MenuItem(LcdRow("Add My Playlists")) { controller.openSettings(SettingsCategory.MUSIC) })
                add(go(state.upcomingTitle, IpodScreen.UP_NEXT))
                add(MenuItem(LcdRow("Library Window")) { controller.openLibrary() })
                add(MenuItem(LcdRow("Open Spotify")) { controller.apps.open(AuraMediaListenerService.SPOTIFY_PACKAGE) })
            }
            IpodScreen.PLAYLISTS -> collections(library.playlists, false)
            IpodScreen.ALBUMS -> collections(library.albums, true)
            IpodScreen.ARTISTS -> collections(library.artists, false)
            IpodScreen.SONGS -> if (p.collection.isArtist) collections(library.artistAlbums[p.collection?.uri].orEmpty(), true) else library.tracks[p.collection?.uri].orEmpty().map { t ->
                MenuItem(LcdRow(t.title, t.artist, arrow = false), t::asTrack) { controller.playFromLibrary(p.collection!!.uri, t.uri); nowPlaying() }
            }
            IpodScreen.UP_NEXT -> upcoming.map { t -> MenuItem(LcdRow(t.title, t.artist, arrow = false)) { controller.selectTrack(t.id); nowPlaying() } }
            IpodScreen.EXTRAS -> listOf(go("Clock", IpodScreen.CLOCK), go("Games", IpodScreen.GAMES), MenuItem(LcdRow("Listening")) { open(IpodScreen.LISTENING, "Listening") }, MenuItem(LcdRow("Night Light")) { controller.setNightClock(true) })
            IpodScreen.TOP_SONGS -> month.topSongs(25).map { h ->
                MenuItem(LcdRow(h.title, HeardMonth.words(h.seconds), arrow = false), h::asTrack) { controller.playByName(h.title, h.artist); nowPlaying() }
            }
            IpodScreen.TAPES -> tapes.filter { it.songs.isNotEmpty() }.map { t -> MenuItem(LcdRow(t.name, HeardMonth.words(t.seconds), arrow = false)) { controller.playTape(t) } }
            IpodScreen.GAMES -> GAMES.map { screen ->
                val it = IpodGames.of(screen)!!
                go(it.title, screen, IpodGames.best(context, it).takeIf { best -> best > 0 }?.toString())
            }
            IpodScreen.SETTINGS -> buildList {
                add(go("Change iPod", IpodScreen.MODELS, savedSkin.era.year, savedSkin.era.ordinal))
                if (savedSkin.era.skins.size > 1) add(go("Change Color", IpodScreen.FINISHES, savedSkin.title, savedSkin.era.skins.indexOf(savedSkin)))
                add(MenuItem(LcdRow("Background", if (settings.ipodDarkScreen) "Black" else "White", arrow = false)) {
                    controller.updateGlowSettings { it.copy(ipodDarkScreen = !it.ipodDarkScreen) }
                })
                if (!savedSkin.era.colorScreen) add(MenuItem(LcdRow("Screen", if (settings.ipodOneColor) "Black & White" else "Color", arrow = false)) {
                    controller.updateGlowSettings { it.copy(ipodOneColor = !it.ipodOneColor) }
                })
                add(MenuItem(LcdRow("Clicker", if (settings.wheelClickSound) "On" else "Off", arrow = false)) {
                    controller.updateGlowSettings { it.copy(wheelClickSound = !it.wheelClickSound) }
                })
                add(MenuItem(LcdRow("Backlight", if (settings.ipodBacklightSeconds == 0) "Always On" else "${settings.ipodBacklightSeconds} Seconds", arrow = false)) {
                    val choices = listOf(0, 10, 30, 60)
                    controller.updateGlowSettings { it.copy(ipodBacklightSeconds = choices[(choices.indexOf(it.ipodBacklightSeconds) + 1) % choices.size]) }
                })
                add(MenuItem(LcdRow("Aura Settings")) { controller.openSettings() })
                add(go("About", IpodScreen.ABOUT))
            }
            IpodScreen.MODELS -> IpodEra.entries.map { era ->
                MenuItem(LcdRow(era.title, era.year, listOf(era.skins.first().body, era.skins.first().wheel), checked = era == savedSkin.era)) {
                    val pick = if (era == savedSkin.era) savedSkin else era.skins.first()
                    save(pick)
                    if (era.skins.size > 1) open(IpodScreen.FINISHES, era.title, index = era.skins.indexOf(pick)) else nowPlaying()
                }
            }
            IpodScreen.FINISHES -> savedSkin.era.skins.map { finish ->
                MenuItem(LcdRow(finish.title, null, listOf(finish.body, finish.wheel), checked = finish == savedSkin, arrow = false)) { save(finish); nowPlaying() }
            }
            IpodScreen.ABOUT -> listOf(
                LcdRow("Aura", versionOf(context), arrow = false),
                LcdRow("Playlists", "${library.playlists.size}", arrow = false),
                LcdRow("Albums", "${library.albums.size}", arrow = false),
                LcdRow("Saved Lyrics", "${state.vaultStats.cachedLyricsCount}", arrow = false),
                LcdRow("Battery", "${state.batteryStatus.percentage}%", arrow = false),
                LcdRow("Model", savedSkin.era.title, arrow = false)
            ).map { MenuItem(it) {} }
            else -> null
        }
    }
    @Composable
    fun rowsOf(p: IpodPage): List<MenuItem>? = remember(
        p, library, tapes, month, upcoming, state.upcomingTitle, settings, theme.color,
        state.isNotificationAccessEnabled, state.activeLyricIndex, state.vaultStats, state.batteryStatus.percentage
    ) { items(p) }
    val rows = rowsOf(page)

    fun moved(current: Int, step: Int, last: Int): Int {
        val next = (current + step).coerceIn(0, last.coerceAtLeast(0))
        if (next == current) controller.haptics.menuBoundaryBump(haptics)
        return next
    }

    fun turn(step: Int, speed: Float) {
        when (page.screen) {
            IpodScreen.LYRICS -> if (state.currentLyrics.isNotEmpty()) {
                browseTick++
                page.index = moved(page.index, step, state.currentLyrics.lastIndex)
            }
            IpodScreen.NOW_PLAYING -> if (scrubbing) {
                if (!scrubActive) { scrubActive = true; scrubRatio = liveRatio(); controller.beginScrubbing() }
                scrubRatio = (scrubRatio + step * (0.006f + speed * 0.02f)).coerceIn(0f, 1f)
                controller.scrubPreview(scrubRatio)
            } else {
                volume = (volume + step * 0.03f).coerceIn(0f, 1f)
                volumeTick++
                controller.updateVolume(volume)
            }
            IpodScreen.COVER_FLOW -> page.index = moved(page.index, step, covers.lastIndex)
            IpodScreen.LISTENING -> page.index = moved(page.index, step, months.lastIndex)
            IpodScreen.CLOCK, in GAMES -> Unit
            else -> rows?.let {
                // Spin faster in a long list and it leaps, showing the letter it has reached
                val leap = if (it.size > 25 && speed > 0.35f) 1 + (speed * it.size / 14f).toInt().coerceAtMost(18) else 1
                if (leap > 1 && page.screen in ALPHABETICAL) letterTick++
                page.index = moved(page.index, step * leap, it.lastIndex)
            }
        }
    }

    fun turnEnded() {
        if (scrubActive) { scrubActive = false; controller.endScrubbing(scrubRatio) }
    }

    fun select(index: Int) {
        when (page.screen) {
            IpodScreen.LYRICS -> if (browsing) {
                state.currentLyrics.getOrNull(index)?.let { controller.seekToLyric(it) }
                browsing = false
            } else nowPlaying()
            // Like the real thing, the centre button steps through: playing, scrubbing, lyrics
            IpodScreen.NOW_PLAYING -> when {
                !state.hasActiveTrack -> connect()
                !scrubbing -> { volumeShown = false; scrubbing = true }
                else -> { scrubbing = false; open(IpodScreen.LYRICS, "Lyrics", index = state.activeLyricIndex ?: 0) }
            }
            IpodScreen.COVER_FLOW -> if (index == page.index) covers.getOrNull(index)?.open?.invoke() else page.index = index
            in GAMES -> game?.press()
            IpodScreen.CLOCK -> Unit
            IpodScreen.LISTENING -> if (month.topSongs(1).isNotEmpty()) open(IpodScreen.TOP_SONGS, "Top Songs")
            IpodScreen.SONGS -> if (rows.isNullOrEmpty()) { page.collection?.let { controller.playFromLibrary(it.uri) }; nowPlaying() }
            else rows.getOrNull(index)?.let { page.index = index; it.run() }
            else -> rows?.getOrNull(index)?.let { page.index = index; it.run() }
        }
    }

    fun press(key: Key) {
        // In a game, play and the skip buttons belong to it, so the music isn't disturbed by accident
        if (playing) when (key) {
            Key.PREVIOUS -> { game.skip(-1); return }
            Key.NEXT -> { game.skip(1); return }
            Key.PLAY -> if (game.drop()) return
            else -> Unit
        }
        when (key) {
            Key.PREVIOUS -> controller.previousTrack()
            Key.NEXT -> controller.nextTrack()
            Key.PLAY -> if (state.hasActiveTrack) controller.togglePlayPause() else connect()
            Key.MENU -> {
                val wasScrubbing = scrubbing
                scrubbing = false
                if (stack.size > 1) stack.removeAt(stack.lastIndex) else if (!wasScrubbing) controller.haptics.menuBoundaryBump(haptics)
            }
            Key.CENTER -> select(page.index)
        }
    }

    /** Holding a button; true when that does something of its own. */
    fun hold(key: Key): Boolean {
        when (key) {
            Key.CENTER -> controller.holdForSettings(SettingsCategory.OUTER_IPOD)
            Key.MENU -> { controller.haptics.settingsLongPress(haptics); scrubbing = false; while (stack.size > 1) stack.removeAt(stack.lastIndex) }
            Key.PLAY -> { controller.haptics.settingsLongPress(haptics); if (state.isPlaying) controller.togglePlayPause(); asleep = true }
            Key.NEXT, Key.PREVIOUS -> {
                if (!state.hasActiveTrack) return false
                controller.beginScrubbing()
                scrubRatio = liveRatio()
                scrubActive = true
                wind = scope.launch {
                    var step = 0
                    while (true) {
                        val seconds = 0.8f + (step++ / 12) * 0.8f
                        scrubRatio = (scrubRatio + (if (key == Key.NEXT) 1 else -1) * seconds / max(1.0, state.duration).toFloat()).coerceIn(0f, 1f)
                        controller.scrubPreview(scrubRatio)
                        controller.haptics.vinylScratchTick(haptics)
                        delay(130)
                    }
                }
            }
        }
        return true
    }

    val art = remember(state.currentArtwork) { state.currentArtwork?.takeIf { !it.isRecycled }?.asImageBitmap() }
    val palette = state.albumPalette.map { it.composeColor }

    val lcd: @Composable (Modifier) -> Unit = { modifier ->
        IpodLcd(skin, theme, modifier, lit, asleep) {
          CompositionLocalProvider(LocalSeen provides (LocalSeen.current && ((lit && !asleep) || game != null))) {
            Column(Modifier.fillMaxSize()) {
                LcdHeader(theme, if (page.screen == IpodScreen.LYRICS) state.currentTrack?.title ?: "Lyrics" else page.title, state)
                AnimatedContent(
                    targetState = page to stack.size,
                    transitionSpec = {
                        val back = targetState.second < initialState.second
                        slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (back) -it else it } togetherWith
                            slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (back) it else -it }
                    },
                    contentKey = { it.first },
                    label = "ipod_screen",
                    modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()
                ) { (shown, _) ->
                    val tap: (Int) -> Unit = { i -> controller.haptics.mechanicalClick(haptics); if (shown === page) select(i) }
                    when (shown.screen) {
                        IpodScreen.NOW_PLAYING -> if (state.hasActiveTrack) {
                            LcdNowPlaying(
                                theme, state, art, palette, scrubbing || scrubActive, { if (scrubActive) scrubRatio else liveRatio() }, volume.takeIf { volumeShown && !scrubbing },
                                onLike = if (library.isLoggedIn && controller.canLike(state)) controller::toggleLike else null
                            )
                        } else {
                            val access = state.isNotificationAccessEnabled
                            LcdMessage(
                                theme,
                                if (access) "Ready to play" else "Connect Spotify",
                                when {
                                    access -> "Press the center button to start Spotify, or play a song in any music app."
                                    triedConnect -> "Switch greyed out? Hold the center button, then All settings, Spotify and music."
                                    else -> "Turn on Aura's switch on the next screen. You don't need to log in again."
                                },
                                if (access) "Play Spotify" else "Press the center button"
                            )
                        }
                        IpodScreen.LYRICS -> LcdLyrics(theme, state, shown.index, browsing) { i ->
                            controller.haptics.mechanicalClick(haptics)
                            state.currentLyrics.getOrNull(i)?.let { controller.seekToLyric(it) }
                            browsing = false
                        }
                        IpodScreen.COVER_FLOW -> if (covers.isEmpty()) LcdMessage(theme, "No covers yet", "Covers show up here as you play music.", "Press MENU to go back")
                        else LcdCoverFlow(theme, covers, shown.index.coerceIn(covers.indices), palette, tap)
                        IpodScreen.CLOCK -> LcdClock(theme)
                        IpodScreen.LISTENING -> LcdListening(theme, month, months.size > 1) { tap(shown.index) }
                        in GAMES -> IpodGames.of(shown.screen)?.let { g ->
                            val firm = g is BrickGame
                            LcdGame(theme, g, palette) { feel ->
                                when (feel) {
                                    Feel.MOVE -> controller.haptics.gameMove(haptics, firm)
                                    Feel.EDGE -> controller.haptics.gameEdge(haptics)
                                    Feel.BOUNCE -> { controller.haptics.gameBounce(haptics, firm); clicker?.tick() }
                                    Feel.TICK -> { controller.haptics.gameTick(haptics, firm); clicker?.tick() }
                                    Feel.HIT -> { controller.haptics.gameHit(haptics, firm); clicker?.press() }
                                    Feel.GOOD -> { controller.haptics.gameGood(haptics); clicker?.press() }
                                    Feel.BAD -> controller.haptics.gameBad(haptics)
                                }
                            }
                        }
                        else -> {
                            val list = (if (shown === page) rows else rowsOf(shown)).orEmpty()
                            val lines = remember(list) { list.map { it.row } }
                            when {
                                list.isNotEmpty() && shown.screen == IpodScreen.MENU ->
                                    LcdMenu(theme, lines, shown.index.coerceIn(list.indices), art, palette, skin.era >= IpodEra.CLASSIC, tap)
                                list.isNotEmpty() -> LcdList(
                                    theme, lines, shown.index.coerceIn(list.indices), tap, Modifier.background(theme.background),
                                    rowHeight = if (list.first().row.swatch != null) 32.dp else 27.dp,
                                    onAdd = if (library.isLoggedIn && list.first().song != null) { i -> list.getOrNull(i)?.song?.let { controller.addToQueue(it()) } } else null
                                )
                                shown.screen == IpodScreen.UP_NEXT -> LcdMessage(theme, "Nothing here yet", "Songs show up here as you play them.", "Press MENU to go back")
                                library.isLoading || (shown.screen == IpodScreen.SONGS && waiting) ->
                                    LcdMessage(theme, "Loading…", "Getting this from Spotify.", "Press MENU to go back")
                                shown.screen == IpodScreen.SONGS -> LcdMessage(theme, shown.title, library.error ?: library.notes[shown.collection?.uri] ?: "This list can't be shown here, but it still plays.", "Press the center to play")
                                else -> LcdMessage(theme, "Nothing here yet", library.error ?: "What you save in Spotify shows up here.", "Press MENU to go back")
                            }
                            if (letterShown && shown === page) list.getOrNull(shown.index)?.row?.label?.firstOrNull()?.let { LcdLetter(it) }
                        }
                    }
                }
            }
          }
        }
    }

    val lastLit = remember { longArrayOf(0L) }
    fun stayLit() {
        val now = SystemClock.uptimeMillis()
        if (now - lastLit[0] > 1000L) { lastLit[0] = now; touchTick++ }
    }

    val wheel: @Composable (Dp) -> Unit = { d ->
        IpodWheel(
            skin = skin,
            diameter = d,
            game = game,
            onPress = { controller.haptics.mechanicalClick(haptics); clicker?.press() },
            onRelease = { controller.haptics.buttonReleaseTick(haptics) },
            onTurn = { step, speed -> turning = true; stayLit(); controller.haptics.clickWheelTick(haptics, speed); clicker?.tick(); turn(step, speed) },
            onTurnEnd = { turning = false; turnEnded() },
            onKey = { press(it) },
            onHold = { hold(it) },
            onHoldEnd = { wind?.cancel(); wind = null; turnEnded() }
        )
    }

    val seen = LocalSeen.current
    val tilt = rememberTilt(seen && lit && !asleep)
    val body = remember(skin) { Modifier.ipodBody(skin) }
    val shine = remember(skin, tilt) { Modifier.ipodShine(skin, tilt) }
    // Any touch lights the screen; while asleep the first touch only wakes it
    val wake = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            touchTick++
            if (asleep) {
                down.consume()
                do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
                asleep = false
                controller.haptics.mechanicalClick(haptics)
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().then(wake).then(body).then(shine)) {
        val density = LocalDensity.current
        val cutout = with(density) { WindowInsets.displayCutout.getTop(density).toDp() }
        val w = maxWidth
        val h = maxHeight
        val top = max(h.value * 0.055f, if (cutout > 0.dp) cutout.value + 8f else 0f).dp
        val bottom = (h * 0.075f).coerceAtLeast(54.dp) // clear of the strip where a swipe up begins

        if (w > h * 1.05f) {
            // Phone held sideways: screen beside the wheel
            val lcdW = min(w * 0.52f, (h - top - bottom) / skin.era.screenRatio)
            Row(
                Modifier.fillMaxSize().padding(top = top, bottom = bottom),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                lcd(Modifier.width(lcdW).height(lcdW * skin.era.screenRatio))
                wheel(min(w * 0.36f, h - top - bottom))
            }
        } else {
            val hasRow = skin.era.controls == IpodControls.BUTTON_ROW
            val gap = w * 0.055f
            val lcdH = w * skin.era.screenWidth * skin.era.screenRatio
            val need = lcdH + w * skin.era.wheelWidth + gap + if (hasRow) w * 0.125f + gap * 0.7f else 0.dp
            val fit = ((h - top - bottom) / need).coerceAtMost(1f)
            Column(Modifier.fillMaxSize().padding(top = top, bottom = bottom), horizontalAlignment = Alignment.CenterHorizontally) {
                lcd(Modifier.width(w * skin.era.screenWidth * fit).height(lcdH * fit))
                Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    if (hasRow) IpodButtonRow(skin, w * 0.125f * fit, lit && !asleep, { controller.haptics.mechanicalClick(haptics); clicker?.press() }) { press(it) }
                    wheel(w * skin.era.wheelWidth * fit)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Body
// ---------------------------------------------------------------------------------------------------------------------

private fun Modifier.ipodBody(skin: IpodSkin): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val base = skin.body
    val edge = w * 0.035f
    val fill: Brush = when (skin.era.material) {
        IpodMaterial.ACRYLIC -> Brush.verticalGradient(listOf(base.lighter(if (skin.isDark) 0.07f else 0.35f), base, base.darker(if (skin.isDark) 0.28f else 0.045f)))
        IpodMaterial.ANODIZED_FLAT -> Brush.verticalGradient(listOf(base.lighter(0.16f), base, base.darker(0.14f)))
        IpodMaterial.ANODIZED_TUBE -> Brush.horizontalGradient(*tubeLight(base, if (skin.era == IpodEra.NANO) 1f else 0f))
    }
    val rim = if (skin.isDark) 0.55f else 0.20f
    val left = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = rim), Color.White.copy(alpha = 0.16f), Color.Transparent), 0f, edge)
    val right = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Black.copy(alpha = rim)), w - edge, w)
    val topEdge = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (skin.isDark) 0.28f else 0.75f), Color.Transparent), 0f, edge)
    val bottomEdge = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = rim)), h - edge, h)
    // Clear plastic and rounded metal have no hard rim: one soft turn at the edge, the same on all four sides
    val soft = w * 0.022f
    val shade = Brush.linearGradient(listOf(Color.White.copy(alpha = if (skin.isDark) 0.10f else 0.30f), Color.Black.copy(alpha = if (skin.isDark) 0.30f else 0.11f)), Offset.Zero, Offset(w, h))
    onDrawBehind {
        drawRect(fill)
        if (skin.era.material == IpodMaterial.ANODIZED_TUBE) drawRect(DeckTexture.blasted, alpha = 0.26f)
        if (skin.era.material != IpodMaterial.ANODIZED_FLAT) {
            for (i in 1..14) {
                val t = soft * i * i / 196
                drawRect(shade, Offset(t / 2, t / 2), Size(w - t, h - t), alpha = 0.18f, style = Stroke(t))
            }
            return@onDrawBehind
        }
        drawRect(DeckTexture.blasted, alpha = 0.55f)
        drawRect(left, size = Size(edge, h))
        drawRect(right, Offset(w - edge, 0f), Size(edge, h))
        drawRect(topEdge, size = Size(w, edge))
        drawRect(bottomEdge, Offset(0f, h - edge), Size(w, edge))
    }
}

/** Reflections that move as the phone tilts: a wide soft one on glossy models, a narrower sheen on metal ones. */
private fun Modifier.ipodShine(skin: IpodSkin, tilt: State<Offset>): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val strength = if (skin.isDark) 0.12f else 0.34f
    onDrawBehind {
        val lean = tilt.value.x * w * 0.45f - tilt.value.y * w * 0.10f
        if (skin.era.material == IpodMaterial.ACRYLIC) {
            // A window far away: bright towards the top left, gone long before the other side, no edge anywhere
            val from = Offset(-w * 0.1f + lean * 0.6f, 0f)
            drawRect(Brush.linearGradient(
                0f to Color.White.copy(alpha = strength), 0.35f to Color.White.copy(alpha = strength * 0.42f), 0.75f to Color.White.copy(alpha = strength * 0.06f), 1f to Color.Transparent,
                start = from, end = from + Offset(w * 0.95f, h * 0.50f)
            ))
        } else if (skin.era.material == IpodMaterial.ANODIZED_FLAT) {
            val x = w * 0.5f + lean * 1.4f
            drawRect(Brush.linearGradient(
                0f to Color.Transparent, 0.5f to Color.White.copy(alpha = if (skin.isDark) 0.09f else 0.26f), 1f to Color.Transparent,
                start = Offset(x - w * 0.55f, 0f), end = Offset(x + w * 0.55f, h * 0.35f)
            ))
        } else {
            val x = w * 0.5f + lean * 0.9f
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.025f), Color.White.copy(alpha = 0.075f), Color.White.copy(alpha = 0.025f), Color.Transparent), x - w * 0.34f, x + w * 0.34f))
        }
    }
}

/** The screen window plus the canvas inside it, as many units wide as the model's own screen had pixels. */
@Composable
private fun IpodLcd(skin: IpodSkin, theme: LcdTheme, modifier: Modifier, lit: Boolean, asleep: Boolean, content: @Composable () -> Unit) {
    val color = theme.color
    val dim by animateFloatAsState(if (asleep) 1f else if (lit) 0f else 0.62f, tween(if (lit && !asleep) 180 else 700), label = "backlight")
    BoxWithConstraints(modifier) {
        val frame = maxWidth * if (color) 0.022f else 0.030f
        val radius = maxWidth * if (color) 0.018f else 0.030f
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val r = CornerRadius(radius.toPx())
                    val lip = 1.4.dp.toPx()
                    // Cut-out edge: dark above, light below
                    drawRoundRect(Color.Black.copy(alpha = 0.42f), Offset(0f, -lip), size, r)
                    drawRoundRect(Color.White.copy(alpha = if (skin.isDark) 0.20f else 0.85f), Offset(0f, lip), size, r)
                    drawRoundRect(
                        if (color) Brush.verticalGradient(listOf(Color(0xFF050506), Color(0xFF17181B)))
                        else Brush.verticalGradient(listOf(Color(0xFF6F7675), Color(0xFFA5ACAA))),
                        cornerRadius = r
                    )
                }
                .padding(frame)
        ) {
            BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(radius * 0.35f))) {
                val pixel = constraints.maxWidth / skin.era.canvas
                CompositionLocalProvider(LocalFinger provides (48 * LocalDensity.current.density / pixel).dp, LocalDensity provides Density(pixel, 1f)) {
                    Box(Modifier.fillMaxSize()) { content() }
                }
                // Without its light a one-colour screen is still readable; a colour one goes nearly black
                Box(Modifier.fillMaxSize().drawBehind {
                    if (dim > 0f) {
                        if (color) drawRect(Color(0xFF060708), alpha = dim * if (asleep) 1f else 1.25f)
                        else { drawRect(Color(0xFF38433D), alpha = dim * 0.45f); if (asleep) drawRect(theme.paper.darker(0.28f), alpha = dim) }
                    }
                })
                Box(Modifier.fillMaxSize().drawWithCache {
                    val shade = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.26f), Color.Transparent), 0f, size.height * 0.035f)
                    val glass = Path().apply { moveTo(size.width * 0.5f, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height * 0.75f); close() }
                    onDrawBehind {
                        drawRect(shade, size = Size(size.width, size.height * 0.035f))
                        if (color) drawPath(glass, Color.White.copy(alpha = 0.045f))
                    }
                })
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------------------------
// Controls
// ---------------------------------------------------------------------------------------------------------------------

@Composable
private fun IpodButtonRow(skin: IpodSkin, diameter: Dp, glow: Boolean, onPress: () -> Unit, onKey: (Key) -> Unit) {
    val keys = listOf(Key.PREVIOUS, Key.MENU, Key.PLAY, Key.NEXT)
    val measurer = rememberTextMeasurer()
    val latest by rememberUpdatedState(onKey)
    val pressing by rememberUpdatedState(onPress)
    val light by animateFloatAsState(if (glow) 1f else 0f, tween(500), label = "key_glow")
    Row(horizontalArrangement = Arrangement.spacedBy(diameter * 0.32f)) {
        keys.forEach { key ->
            var down by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .size(diameter)
                    .semantics { contentDescription = key.name.lowercase() }
                    .pointerInput(key) {
                        detectTapGestures(onPress = { down = true; pressing(); tryAwaitRelease(); down = false }, onTap = { latest(key) })
                    }
                    .drawBehind {
                        val r = size.minDimension / 2
                        drawCircle(Color.Black.copy(alpha = 0.20f), r, center.copy(y = center.y - r * 0.03f))
                        drawCircle(Color.White.copy(alpha = if (skin.isDark) 0.14f else 1f), r, center.copy(y = center.y + r * 0.04f))
                        drawCircle(Brush.verticalGradient(listOf(skin.wheel.darker(0.05f), skin.wheel.lighter(if (skin.isDark) 0.08f else 0.35f))), r * 0.97f)
                        drawCircle(
                            Brush.radialGradient(listOf(skin.legend.copy(alpha = (if (down) 0.55f else 0.24f) * light), Color.Transparent), center, r * 0.95f), r * 0.95f
                        )
                        drawKey(key, center, r * 0.62f, lerp(if (skin.isDark) Color(0xFF6C7178) else Color(0xFFB4B7BA), skin.legend, light), measurer)
                    }
            )
        }
    }
}

@Composable
private fun IpodWheel(
    skin: IpodSkin,
    diameter: Dp,
    game: IpodGame?,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    onTurn: (Int, Float) -> Unit,
    onTurnEnd: () -> Unit,
    onKey: (Key) -> Unit,
    onHold: (Key) -> Boolean,
    onHoldEnd: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer()
    var pressed by remember { mutableStateOf<Key?>(null) }
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    val turn by rememberUpdatedState(onTurn)
    val turnEnd by rememberUpdatedState(onTurnEnd)
    val key by rememberUpdatedState(onKey)
    val hold by rememberUpdatedState(onHold)
    val holdEnd by rememberUpdatedState(onHoldEnd)
    val played by rememberUpdatedState(game)
    val controls = skin.era.controls
    val hasLegends by rememberUpdatedState(controls != IpodControls.BUTTON_ROW)

    // The wheel is one plate on a hinge: pressing an edge rocks it that way
    val rock = spring<Float>(dampingRatio = 0.62f, stiffness = 1500f)
    val rocks = controls == IpodControls.CLICK_WHEEL
    val rockX by animateFloatAsState(if (!rocks) 0f else when (pressed) { Key.MENU -> 3.4f; Key.PLAY -> -3.4f; else -> 0f }, rock, label = "rock_x")
    val rockY by animateFloatAsState(if (!rocks) 0f else when (pressed) { Key.NEXT -> 3.4f; Key.PREVIOUS -> -3.4f; else -> 0f }, rock, label = "rock_y")
    val sink by animateFloatAsState(if (pressed == Key.CENTER) 1f else 0f, rock, label = "center_sink")

    Box(
        Modifier
            .size(diameter)
            .semantics { contentDescription = "Click wheel" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val first = awaitFirstDown(requireUnconsumed = false)
                    if (first.isConsumed) return@awaitEachGesture // it only woke the iPod
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val outer = size.width / 2f
                    val inner = outer * CENTER_RADIUS
                    val from = first.position - c
                    val dist = hypot(from.x, from.y)
                    if (dist > outer) return@awaitEachGesture
                    first.consume()

                    val inCenter = dist <= inner
                    played?.takeIf { it.stage == Stage.PLAYING }?.let { g ->
                        // In a game the finger steers from the first touch, and resting it never presses a button
                        val button = if (inCenter) Key.CENTER else keyAt(from).takeIf { hasLegends && !g.ownsRing }
                        if (inCenter) { pressed = Key.CENTER; press(); g.press() } else g.steer(from / outer, Offset.Zero, 0f)
                        var at = from
                        var slid = false
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                            val p = change.position - c
                            if (!change.pressed) {
                                pressed = null
                                if (inCenter) release()
                                else if (!slid && button != null && change.uptimeMillis - first.uptimeMillis < 260) { press(); key(button) }
                                break
                            }
                            change.consume()
                            if ((p - from).getDistance() > viewConfiguration.touchSlop) slid = true
                            if (p == at || inCenter && !slid) continue
                            var d = degrees(p) - degrees(at)
                            if (d > 180f) d -= 360f
                            if (d < -180f) d += 360f
                            // Close to the middle a tiny move is a huge angle, so only the ring counts as turning
                            g.steer(p / outer, (p - at) / outer, if (hypot(p.x, p.y) > inner * 0.45f) d else 0f)
                            at = p
                        }
                        pressed = null
                        return@awaitEachGesture
                    }
                    var candidate: Key? = when {
                        inCenter -> Key.CENTER
                        hasLegends -> keyAt(from)
                        else -> null
                    }
                    var clicked = false
                    fun click() { if (!clicked) { clicked = true; pressed = candidate; press() } }
                    var held = false
                    val job = candidate?.let { k ->
                        // Resting a finger to spin must not click, so the ring waits a moment to be sure
                        if (inCenter) click()
                        scope.launch {
                            if (!inCenter) { delay(75); click() }
                            delay(420)
                            held = true
                            if (!hold(k)) held = false
                            if (k == Key.CENTER) pressed = null
                        }
                    }

                    var angle = degrees(from)
                    var carry = 0f
                    var spinning = false
                    var speed = 0f
                    var last = first.uptimeMillis
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == first.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        if (held) continue
                        val p = change.position - c
                        val r = hypot(p.x, p.y)
                        if (inCenter) {
                            if (r > inner * 1.5f) { job?.cancel(); candidate = null; pressed = null }
                            continue
                        }
                        val now = degrees(p)
                        if (!spinning) {
                            // A turn starts once the finger has clearly moved around the wheel
                            if ((change.position - first.position).getDistance() > viewConfiguration.touchSlop) {
                                job?.cancel()
                                spinning = true; candidate = null; pressed = null; angle = now
                            }
                        } else if (r > inner * 0.45f) {
                            var d = now - angle
                            if (d > 180f) d -= 360f
                            if (d < -180f) d += 360f
                            angle = now
                            val ms = (change.uptimeMillis - last).coerceAtLeast(1)
                            // 0 is a careful turn, 1 is about two turns a second
                            speed += ((abs(d) / ms * 1000f / 720f).coerceAtMost(1f) - speed) * (ms / 90f).coerceAtMost(1f)
                            if (abs(d) < 90f) carry += d
                            while (abs(carry) >= DEGREES_PER_STEP) {
                                val step = if (carry > 0) 1 else -1
                                carry -= step * DEGREES_PER_STEP
                                turn(step, speed)
                            }
                        }
                        last = change.uptimeMillis
                    }
                    job?.cancel()
                    if (spinning) turnEnd() else {
                        if (candidate != null) { click(); release() }
                        if (held) holdEnd() else candidate?.let { key(it) }
                    }
                    if (clicked && !held && !spinning) scope.launch { delay(45); pressed = null } else pressed = null
                }
            }
            .drawBehind {
                // Seam between wheel and body stays put while the wheel rocks
                val r = size.minDimension / 2
                drawCircle(Color.Black.copy(alpha = if (skin.isDark) 0.65f else 0.26f), r, center - Offset(0f, r * 0.006f))
                drawCircle(Color.White.copy(alpha = if (skin.isDark) 0.12f else 0.75f), r * 0.995f, center + Offset(0f, r * 0.010f))
                drawCircle(Color.Black.copy(alpha = 0.10f), r * 0.985f)
            }
            .graphicsLayer { rotationX = rockX; rotationY = rockY; cameraDistance = 14f * density }
            .drawWithCache {
                val r = size.minDimension / 2
                val c = Offset(r, r)
                val dark = skin.wheel.red * 0.3f + skin.wheel.green * 0.59f + skin.wheel.blue * 0.11f < 0.4f
                val ring = Brush.verticalGradient(listOf(skin.wheel.darker(0.05f), skin.wheel.lighter(if (dark) 0.07f else 0.4f)))
                val metalCenter = skin.era.material != IpodMaterial.ACRYLIC
                val dish = Brush.verticalGradient(
                    if (metalCenter) listOf(skin.center.darker(0.20f), skin.center, skin.center.lighter(0.26f))
                    else listOf(skin.center.darker(0.04f), skin.center.lighter(if (skin.isDark) 0.10f else 0.5f))
                )
                onDrawBehind {
                    drawCircle(ring, r * 0.985f, c)

                    if (controls == IpodControls.RING_BUTTONS) {
                        // Four curved buttons around a separate turning wheel
                        drawCircle(Color.Black.copy(alpha = 0.24f), r * 0.775f, c)
                        drawCircle(Brush.verticalGradient(listOf(if (dark) skin.wheel.lighter(0.12f) else Color.White, skin.wheel.darker(0.05f))), r * 0.762f, c)
                        for (a in listOf(45, 135, 225, 315)) {
                            val u = Offset(cos(a * PI / 180).toFloat(), sin(a * PI / 180).toFloat())
                            drawLine(Color.Black.copy(alpha = 0.26f), c + u * (r * 0.775f), c + u * (r * 0.985f), r * 0.012f)
                        }
                    }

                    pressed?.takeIf { it != Key.CENTER }?.let { k ->
                        val inset = if (controls == IpodControls.RING_BUTTONS) 0.775f else CENTER_RADIUS
                        val mid = r * (0.985f + inset) / 2
                        val start = when (k) { Key.NEXT -> -45f; Key.PLAY -> 45f; Key.PREVIOUS -> 135f; else -> 225f }
                        drawArc(
                            Color.Black.copy(alpha = if (dark) 0.30f else 0.07f), start, 90f, false,
                            c - Offset(mid, mid), Size(mid * 2, mid * 2), style = Stroke(r * (0.985f - inset))
                        )
                    }

                    if (controls != IpodControls.BUTTON_ROW) {
                        val at = r * if (controls == IpodControls.RING_BUTTONS) 0.88f else 0.79f
                        val s = r * if (controls == IpodControls.RING_BUTTONS) 0.115f else 0.17f
                        drawKey(Key.MENU, c - Offset(0f, at), s, skin.legend, measurer)
                        drawKey(Key.PLAY, c + Offset(0f, at), s, skin.legend, measurer)
                        drawKey(Key.PREVIOUS, c - Offset(at, 0f), s, skin.legend, measurer)
                        drawKey(Key.NEXT, c + Offset(at, 0f), s, skin.legend, measurer)
                    }

                    val cr = r * CENTER_RADIUS
                    drawCircle(Color.Black.copy(alpha = if (skin.isDark) 0.6f else 0.28f), cr * 1.02f, c - Offset(0f, cr * 0.015f))
                    drawCircle(Color.White.copy(alpha = if (skin.isDark) 0.18f else 0.7f), cr * 1.01f, c + Offset(0f, cr * 0.025f))
                    drawCircle(dish, cr * (1f - sink * 0.018f), c)
                    if (metalCenter) drawCircle(DeckTexture.blasted, cr, c, alpha = 0.5f)
                    if (sink > 0f) {
                        drawCircle(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.22f * sink), Color.Black.copy(alpha = 0.05f * sink)), c.y - cr, c.y + cr), cr, c)
                    }
                }
            }
    )
}

private const val CENTER_RADIUS = 0.37f
private const val DEGREES_PER_STEP = 15f

private val GAMES = listOf(IpodScreen.BRICK, IpodScreen.BLOCKS, IpodScreen.SNAKE, IpodScreen.TOWER, IpodScreen.QUIZ, IpodScreen.ALBUM_QUIZ)

/** Screens you may be looking at rather than passing through, so they don't return to the song by themselves. */
private val STAY = setOf(IpodScreen.NOW_PLAYING, IpodScreen.LYRICS, IpodScreen.CLOCK, IpodScreen.LISTENING) + GAMES
private val LibraryCollection?.isArtist get() = this?.uri?.startsWith("spotify:artist:") == true

private val ALPHABETICAL = setOf(IpodScreen.ARTISTS, IpodScreen.ALBUMS)

private fun degrees(p: Offset) = (atan2(p.y, p.x) * 180f / PI).toFloat()

private fun keyAt(p: Offset): Key {
    val a = degrees(p)
    return when {
        a >= -45f && a < 45f -> Key.NEXT
        a >= 45f && a < 135f -> Key.PLAY
        a >= -135f && a < -45f -> Key.MENU
        else -> Key.PREVIOUS
    }
}

/** The printed legends, drawn rather than taken from an icon font so they match the originals. */
private fun DrawScope.drawKey(key: Key, at: Offset, s: Float, color: Color, measurer: TextMeasurer) {
    fun triangle(x: Float, dir: Float) = drawPath(Path().apply {
        moveTo(x, at.y - s * 0.42f); lineTo(x + dir * s * 0.62f, at.y); lineTo(x, at.y + s * 0.42f); close()
    }, color)

    fun bar(x: Float, w: Float) = drawRect(color, Offset(x, at.y - s * 0.42f), Size(w, s * 0.84f))
    when (key) {
        Key.NEXT -> { triangle(at.x - s * 0.70f, 1f); triangle(at.x - s * 0.08f, 1f); bar(at.x + s * 0.56f, s * 0.13f) }
        Key.PREVIOUS -> { triangle(at.x + s * 0.70f, -1f); triangle(at.x + s * 0.08f, -1f); bar(at.x - s * 0.69f, s * 0.13f) }
        Key.PLAY -> { triangle(at.x - s * 0.72f, 1f); bar(at.x + s * 0.12f, s * 0.19f); bar(at.x + s * 0.45f, s * 0.19f) }
        Key.MENU -> {
            val t = measurer.measure("MENU", TextStyle(color = color, fontSize = (s * 0.95f).toSp(), fontWeight = FontWeight.Bold))
            drawText(t, topLeft = at - Offset(t.size.width / 2f, t.size.height / 2f))
        }
        Key.CENTER -> Unit
    }
}
