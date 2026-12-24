package com.aura.foldmusic.services

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.session.MediaSession
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import android.widget.Toast
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.models.BeatReactivityMode
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.PaletteExtractor
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.overlay.AuraOverlayService
import com.aura.foldmusic.overlay.OverlayHost
import com.aura.foldmusic.rendering.EdgeLightStateBox
import com.aura.foldmusic.ui.components.AuraImageCache
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Everything Aura can do, and the one place that changes [AuraUiState]. One for the whole app, shared by the screens, the
 * listener for other players and the layer over other apps.
 */
class AuraController(private val context: Context) {
    private companion object {
        const val PICK_ID = "pick:"
        const val NOT_FOUND = "Spotify doesn't know this song."
        const val SINGLE = "aura:song"
        const val MONTH = "aura:month"
        const val SMART = "aura:smart"
        /** The longest the shown time stands still while music plays. */
        const val STEP_MS = 1000L
        const val AWAY_MS = 4000L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + TroubleLog.catcher)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val saved = SavedSettings(context)
    private val _uiState = MutableStateFlow(AuraUiState(glowSettings = saved.load()))
    val uiState: StateFlow<AuraUiState> = _uiState.asStateFlow()
    /** The same, without the clock: for screens that don't show the time and shouldn't be redrawn for it. */
    val calmState: StateFlow<AuraUiState> = _uiState.map { it.copy(currentTime = 0.0) }.stateIn(scope, SharingStarted.Eagerly, _uiState.value)

    val edgeLightState = EdgeLightStateBox(LiveBeat.sound)
    private val _lights = MutableStateFlow(LightPlan())
    /** What the edge lights do right now, and why. */
    val lights: StateFlow<LightPlan> = _lights.asStateFlow()
    private val overlays = OverlayHost(context, this)
    val offlineVault = OfflineAuraVault(context)
    val spotify = SpotifyLibrary(context)
    val covers = CoverFinder(context, spotify, offlineVault)
    /** The cover, colors, lyrics and artist of the song that is on. */
    val details = SongDetails(context, scope, _uiState, offlineVault, covers)
    /** The music apps on this phone. */
    val apps = OtherApps(context)
    val stats = ListeningStats(File(context.filesDir, "listening"))
    val mixtapes = Mixtapes(File(context.filesDir, "mixtapes.json"))
    private val backup = Backup(context, saved, mixtapes, stats, offlineVault, spotify)
    val haptics = AuraHaptics(context).apply { strength = _uiState.value.glowSettings.hapticStrength.scale }

    /** Counts what was asked to be played, so an answer that comes back late gives way to a later choice. */
    private var asked = 0
    private var lastExternalTrackKey = ""
    var isScrubbing = false
        private set
    private val clock = SongClock()

    private var ignorePlayerUntilMs = 0L
    /** The song that was on when something else was picked, and how long its reports are ignored. */
    private var waitingPast: String? = null
    private var waitingUntilMs = 0L
    /** Something was picked and Spotify hasn't started it yet. Until then there is only the old song to pause or skip, and nobody means that one. */
    private var isStarting = false
    private var waitingFrom = 0.0
    private var lyricsLookedUpWithLength = false

    private var shownAt = 0L
    private var feltBeat = 0L

    /** Aura is on the screen. */
    private val front = MutableStateFlow(false)

    /** What the lock screen and headset buttons do with a song of your own. */
    internal val ownSession = OwnSession(context, object : MediaSession.Callback() {
        override fun onPlay() = hold(false)
        override fun onPause() = hold(true)
        override fun onSkipToNext() = nextTrack()
        override fun onSkipToPrevious() = previousTrack()
        override fun onSeekTo(pos: Long) = seekTo(pos / 1000.0)
    })

    private fun hold(held: Boolean) {
        val s = _uiState.value
        if (s.activeSource == MusicSourceKind.LOCAL_FILES && s.isPlaying == held) togglePlayPause()
    }

    private val localPlayer = LocalAudioPlayer(context, onHeld = ::hold) {
        scope.launch {
            val s = _uiState.value
            if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
                if (s.isRepeatEnabled) {
                    seekTo(0.0)
                    localPlayerPlay()
                } else {
                    nextTrack()
                }
            }
        }
    }

    private val beatEngine = SystemAudioBeatEngine(context, LiveBeat.sound, ::onHeard)

    private val batteryMonitor: BatteryMonitor = BatteryMonitor(context) { status ->
        scope.launch {
            _uiState.update { it.copy(batteryStatus = status) }
            val gs = _uiState.value.glowSettings
            batteryMonitor.checkLowBatteryAlert(gs.lowBatteryAlertEnabled, gs.lowBatteryThreshold)
        }
    }

    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                // The news can arrive late, when the other screen of the phone is already lit: what counts is now
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    _uiState.update { it.copy(isScreenOff = intent.action == Intent.ACTION_SCREEN_OFF && !isScreenOn()) }
                }
            }
        }
    }

    init {
        val screenFilter = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        context.registerReceiver(screenReceiver, screenFilter)
        _uiState.update {
            it.copy(
                volume = readSystemVolume(),
                batteryStatus = batteryMonitor.status,
                isCurrentlyUnfolded = overlays.isOpen()
            )
        }
        refreshPermissions()
        // Whatever changes, the lights are decided anew from all that is known. Nobody has to remember to do it.
        scope.launch { calmState.collect { arrangeLights() } }
        beatEngine.accents.where = Accents.Where(clock::at)
        // The words of the song, where somebody wrote down when they are sung
        scope.launch {
            class Sung(val id: String, val lines: List<LyricLine>, val shift: Double)
            calmState.map { s ->
                Sung(s.currentTrack?.id.orEmpty(), if (s.areLyricsTimed && s.areWordsTimed && wantsAccents(s)) s.currentLyrics else emptyList(), s.lyricOffset + s.glowSettings.lyricDelay)
            }.distinctUntilChanged { a, b -> a.id == b.id && a.lines === b.lines && a.shift == b.shift }.collectLatest {
                beatEngine.accents.song = Accents.Song(it.id, null, it.shift) // the old words go at once
                if (it.lines.isNotEmpty()) beatEngine.accents.song = Accents.Song(it.id, withContext(Dispatchers.Default) { SungWords.of(it.lines) }, it.shift)
            }
        }
        startLoops()
    }

    /** Somebody can see the time or the lyrics move. */
    private fun isWatched(s: AuraUiState) = !s.isScreenOff && !s.nightClock && (front.value || (s.glowSettings.showFloatingLyricsBar && s.canDrawOverlays && !s.isAppMinimized))

    /** Listening to the sound costs the most of all that goes on in the background, so only while something moves with it. */
    private fun wantsBeat(s: AuraUiState): Boolean {
        val gs = s.glowSettings
        if (gs.hapticBeatFeedback) return true
        if (s.isScreenOff) return false
        return if (front.value) (s.isCurrentlyUnfolded && !s.nightClock) || s.showSettingsSheet || gs.coverDeckStyle == CoverDeckStyle.CASSETTE || (gs.coverDeckStyle == CoverDeckStyle.MINI && (gs.miniLights || (gs.miniMoves && !gs.miniPanel))) // its cover moves with the bass
        else lights.value.overApps && gs.beatReactivityMode != BeatReactivityMode.NOTHING
    }

    /** The lights follow the words, or their dot in Settings does. */
    private fun wantsAccents(s: AuraUiState) = s.glowSettings.beatReactivityMode == BeatReactivityMode.ACCENTS || s.showSettingsSheet

    /**
     * Milliseconds until something on screen has to change: the next second, or the next line; on the tape player, whose
     * display lights up each word, also the next word. What creeps along in between looks after itself: `rememberPosition`.
     */
    private fun untilNext(s: AuraUiState): Long {
        val here = clock.now()
        val second = (1000 - (here * 1000).toLong().mod(1000L) + 6).coerceIn(16L, STEP_MS)
        if (!s.areLyricsTimed || s.currentLyrics.isEmpty()) return second
        val shift = s.lyricOffset + s.glowSettings.lyricDelay
        val t = here + shift
        val next = s.currentLyrics.indexOfFirst { it.timestamp - 0.10 > t }
        val line = s.currentLyrics.getOrNull(if (next < 0) s.currentLyrics.lastIndex else next - 1)
        val word = line?.takeIf { halfFolded || s.deck == CoverDeckStyle.CASSETTE }?.words?.firstOrNull { it.startTime - 0.05 > t }?.let { it.startTime - 0.05 } ?: Double.MAX_VALUE
        val at = min(word, if (next < 0) Double.MAX_VALUE else s.currentLyrics[next].timestamp - 0.10)
        return if (at == Double.MAX_VALUE) second else (((at - t) * 1000).toLong() + 6).coerceIn(16L, second)
    }

    private fun startLoops() {
        // Moves the clock on, counts what is heard, and keeps time for the lights when Aura can't hear the music.
        // Sleeps altogether while nothing plays, and takes it slowly while nobody is watching.
        scope.launch {
            var last = SystemClock.elapsedRealtime()
            var fading = false
            while (isActive) {
                val before = _uiState.value
                val pausing = !before.isPlaying || !before.hasActiveTrack
                val standInBeat = wantsBeat(before) && !before.isScreenOff && (!beatEngine.isRunning || !beatEngine.hearsNow())
                val due = untilNext(before)
                val watched = isWatched(before)
                val wait = when {
                    pausing -> 100L
                    standInBeat || fading -> min(due, 100L)
                    wantsBeat(before) -> if (watched) min(due, 200L) else STEP_MS // so that it is noticed soon when the music can't be heard anymore
                    watched -> due
                    else -> AWAY_MS
                }
                // Sooner when something changes: paused, moved to another spot, looked at again, or lights that want to hear the music
                withTimeoutOrNull(wait) {
                    _uiState.first { it.isPlaying != before.isPlaying || it.currentTime != before.currentTime || isWatched(it) != watched || wantsBeat(it) != wantsBeat(before) }
                }
                val s = _uiState.value
                val now = SystemClock.elapsedRealtime()
                val gone = (now - last) / 1000.0
                last = now
                // Whatever has changed since, until now it was this song. A long gap means the phone slept, and nothing is known about that time
                if (!pausing && !isScrubbing) before.currentTrack?.let { stats.hear(it, gone.coerceAtMost(5.0), before.currentTime) }
                if (!s.isPlaying || s.currentTrack == null) {
                    stats.save()
                    if (beatEngine.isRunning) beatEngine.stop()
                    if (LiveBeat.fade()) continue
                    uiState.first { it.isPlaying && it.hasActiveTrack }
                    last = SystemClock.elapsedRealtime()
                    continue
                }
                val own = s.activeSource == MusicSourceKind.LOCAL_FILES
                if (!isScrubbing && wait >= due) { // the screens are only told when there is something new to show
                    if (own) clock.set(localPlayer.currentTimeSeconds())
                    moveOn()
                }
                if (wantsBeat(s)) {
                    beatEngine.startIfNeeded(if (own) localPlayer.audioSessionId else 0) // nothing to do while it listens to the right one
                    if (!beatEngine.hearsNow()) keepTime(now)
                    fading = false
                } else {
                    if (beatEngine.isRunning) beatEngine.stop()
                    fading = LiveBeat.fade()
                }
            }
        }

        // Auto-cycle harmonious random colors every 10s when playing
        scope.launch {
            fun cycles(s: AuraUiState, inFront: Boolean, plan: LightPlan) = s.glowSettings.colorMode == GlowColorMode.RANDOM && s.glowSettings.autoCycleRandomColors &&
                s.glowSettings.isEnabled && !s.lightsRestingForBattery && s.isPlaying && !s.isScreenOff && (inFront || plan.overApps)
            while (isActive) {
                combine(uiState, front, lights, ::cycles).first { it }
                delay(10_000)
                if (cycles(_uiState.value, front.value, lights.value)) updateGlowSettings { it.copy(randomColors = GlowSettings.generateHarmoniousRandomPalette()) }
            }
        }

        scope.launch {
            _uiState.map { s -> s.currentTrack?.takeIf { s.activeSource == MusicSourceKind.LOCAL_FILES }?.let { OwnSong(it, s.currentArtwork, s.isPlaying, s.duration) } }
                .distinctUntilChanged().collect { ownSession.show(it, localPlayer.currentTimeSeconds()) }
        }

        // Whether the song that is on is liked, asked only while Aura is looked at
        scope.launch {
            combine(_uiState, front, spotify.state) { s, inFront, library -> s.currentTrack?.takeIf { inFront && library.isLoggedIn && canLike(s) } }
                .distinctUntilChanged().collectLatest { t ->
                    val liked = t?.let { addressOf(it) }?.let { spotify.isLiked(it) }
                    _uiState.update { if (t == null || it.currentTrack?.id == t.id) it.copy(isLiked = liked) else it }
                }
        }

        // The volume and the player are looked at now and then while Aura is open; otherwise the player reports by itself
        scope.launch {
            while (isActive) {
                if (front.value) delay(2500) else withTimeoutOrNull(20_000) { front.first { it } } ?: combine(uiState, front) { s, f -> s.isPlaying || f }.first { it }
                if (!isScrubbing) {
                    val sysVol = readSystemVolume()
                    if (kotlin.math.abs(_uiState.value.volume - sysVol) > 0.02f) {
                        _uiState.update { it.copy(volume = sysVol) }
                    }
                }
                if (_uiState.value.activeSource != MusicSourceKind.LOCAL_FILES) {
                    AuraMediaListenerService.instance?.refreshSessions()
                }
                // Asked of the phone itself, in case some news about the screen never came. In front, Aura knows better.
                if (!front.value) _uiState.update { it.copy(isScreenOff = !isScreenOn(), isCurrentlyUnfolded = overlays.isOpen()) }
                arrangeLights()
            }
        }
    }

    /** Some sixty times a second, on the thread that listens. The lights take what they need by themselves. */
    private fun onHeard(beat: Beat) {
        val now = SystemClock.elapsedRealtime()
        if (beat.at != feltBeat) {
            if (beat.strength > 0.55f && beat.at - feltBeat > 260L && _uiState.value.glowSettings.hapticBeatFeedback) haptics.beatKickTick(true)
            feltBeat = beat.at
        }
        val rest = if (beatEngine.pace > 20L) 83L else 55L
        if (now - shownAt < rest) return
        shownAt = now
        scope.launch { LiveBeat.show(now, heard = true) }
    }

    /** Without the permission to listen, or when the phone keeps the sound to itself, Aura keeps time on its own. */
    private fun keepTime(now: Long) {
        LiveBeat.sound.guess(now, beatEngine.accents.byWords(now))
        LiveBeat.show(now, heard = false)
    }

    // MARK: - Live External System Media Sync

    fun applyExternalNowPlaying(info: ExternalNowPlaying) {
        scope.launch {
            if (_uiState.value.activeSource == MusicSourceKind.LOCAL_FILES) {
                if (!info.isPlaying) return@launch // another player that is only resting doesn't take over
                localPlayer.stop()
            }
            val key = "${info.source.name}|${info.title}|${info.artist}|${info.album}"
            // The old song keeps reporting for a moment after another album was picked
            if (key == waitingPast) {
                val restarted = info.isPlaying && info.elapsed < 3.0 && waitingFrom > 5.0 && info.source == MusicSourceKind.SPOTIFY
                if (SystemClock.elapsedRealtime() < waitingUntilMs && !restarted) return@launch
            }
            waitingPast = null
            isStarting = false
            val isNewTrack = key != lastExternalTrackKey

            if (isNewTrack) {
                lastExternalTrackKey = key
                clock.set(info.elapsed, if (info.isPlaying) info.speed else 0f)
                lyricsLookedUpWithLength = info.duration > 5
                val newTrack = Track(
                    title = info.title,
                    artist = info.artist,
                    album = info.album,
                    duration = max(1.0, info.duration),
                    source = info.source,
                    remoteArtworkUrl = info.artworkUri,
                    fallbackColors = GlowSettings.generateHarmoniousRandomPalette(),
                    uri = info.uri
                )
                val updatedTracks = buildList {
                    add(newTrack)
                    addAll(_uiState.value.tracks.filterNot {
                        it.id.startsWith(PICK_ID) || it.title == newTrack.title && it.artist == newTrack.artist && it.source == newTrack.source
                    })
                }.take(25)

                val gs = _uiState.value.glowSettings
                val nextSettings = if (gs.colorMode == GlowColorMode.RANDOM && gs.autoShuffleRandomOnTrackChange) {
                    gs.copy(randomColors = GlowSettings.generateHarmoniousRandomPalette())
                } else gs

                _uiState.update {
                    it.copy(
                        tracks = updatedTracks,
                        currentIndex = 0,
                        activeSource = info.source,
                        activeAppDisplayName = info.appDisplayName,
                        isPlaying = info.isPlaying,
                        duration = max(1.0, info.duration),
                        currentTime = info.elapsed,
                        currentLyrics = emptyList(),
                        lyricOffset = 0.0,
                        currentArtistProfile = null,
                        isLiked = null,
                        glowSettings = nextSettings
                    )
                }

                if (info.artworkBitmap != null) {
                    details.show(info.artworkBitmap, newTrack)
                } else if (!info.artworkUri.isNullOrBlank()) {
                    _uiState.update { it.copy(currentArtwork = null) }
                    details.load(info.artworkUri, newTrack)
                } else {
                    _uiState.update { it.copy(currentArtwork = null) }
                }

                details.find(newTrack)
                mixtape?.let { if (!it.has(newTrack.title, newTrack.artist)) eject() }
            } else {
                // Right after a seek the player still reports the old spot for a moment
                val trust = SystemClock.elapsedRealtime() > ignorePlayerUntilMs || kotlin.math.abs(info.elapsed - clock.now()) < 1.0
                if (trust) clock.set(info.elapsed, if (info.isPlaying) info.speed else 0f)
                _uiState.update {
                    it.copy(
                        activeSource = info.source,
                        activeAppDisplayName = info.appDisplayName,
                        isPlaying = info.isPlaying,
                        duration = max(1.0, info.duration),
                        currentTime = if (isScrubbing) it.currentTime else clock.now().coerceIn(0.0, max(1.0, info.duration))
                    )
                }
                // Some players send the title first and the length a moment later; matching needs the length
                if (!lyricsLookedUpWithLength && info.duration > 5) {
                    lyricsLookedUpWithLength = true
                    _uiState.value.currentTrack?.let { details.find(it.copy(duration = info.duration)) }
                }
                if (details.wantsCover && info.artworkBitmap != null) {
                    _uiState.value.currentTrack?.let { details.show(info.artworkBitmap, it) }
                }
            }
        }
    }

    fun onExternalMediaCleared() {
        scope.launch {
            if (_uiState.value.activeSource != MusicSourceKind.LOCAL_FILES) {
                _uiState.update {
                    it.copy(
                        isPlaying = false,
                        isFetchingLyrics = false,
                        externalQueue = emptyList(),
                        activeAppDisplayName = if (!it.hasActiveTrack) "Waiting for Music" else it.activeAppDisplayName
                    )
                }
            }
        }
    }

    // MARK: - Playback Controls

    fun togglePlayPause() {
        val s = _uiState.value
        if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
            if (s.isPlaying) {
                localPlayer.pause()
                moveOn()
                _uiState.update { it.copy(isPlaying = false) }
            } else {
                localPlayerPlay()
            }
            return
        }
        if (isStarting) return say("Spotify is still starting it.")

        val listener = AuraMediaListenerService.instance
        if (listener != null) {
            listener.togglePlayPause()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        moveOn()
        clock.set(_uiState.value.currentTime, if (s.isPlaying) 0f else 1f)
        _uiState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    private fun localPlayerPlay() {
        localPlayer.play()
        _uiState.update { it.copy(isPlaying = true) }
        beatEngine.startIfNeeded(localPlayer.audioSessionId)
    }

    fun nextTrack() {
        val s = _uiState.value
        if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
            if (s.tracks.size > 1) {
                val others = s.tracks.indices - s.currentIndex
                selectLocalTrack(if (s.isShuffleEnabled) others.random() else (s.currentIndex + 1) % s.tracks.size)
            }
            return
        }
        if (isStarting) return
        val listener = AuraMediaListenerService.instance
        if (listener != null) listener.skipNext() else dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
    }

    fun previousTrack() {
        val s = _uiState.value
        if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
            if (s.tracks.size > 1) {
                val prevIdx = (s.currentIndex - 1 + s.tracks.size) % s.tracks.size
                selectLocalTrack(prevIdx)
            }
            return
        }
        if (isStarting) return
        val listener = AuraMediaListenerService.instance
        if (listener != null) listener.skipPrevious() else dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    private fun dispatchMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    fun beginScrubbing() {
        moveOn()
        isScrubbing = true
    }

    /** Tells the screens the exact spot, which they otherwise only know to the second. For whatever has just come into sight. */
    fun moveOn() = _uiState.update { if (it.isPlaying && it.hasActiveTrack && !isScrubbing) it.copy(currentTime = exactly(it)) else it }

    private fun exactly(s: AuraUiState) = if (s.activeSource == MusicSourceKind.LOCAL_FILES) localPlayer.currentTimeSeconds() else clock.now().coerceIn(0.0, s.duration)

    fun scrubPreview(ratio: Float) {
        val dur = _uiState.value.duration
        _uiState.update { it.copy(currentTime = (ratio.coerceIn(0f, 1f) * dur)) }
    }

    /** Whatever was being dragged is gone, or the song changed under it: let the clock run again, without moving. */
    fun cancelScrubbing() {
        isScrubbing = false
        moveOn()
    }

    fun endScrubbing(ratio: Float) {
        isScrubbing = false
        seekTo(ratio.coerceIn(0f, 1f) * _uiState.value.duration)
    }

    fun seekTo(seconds: Double) {
        val s = _uiState.value
        if (!s.hasActiveTrack) return
        val clamped = seconds.coerceIn(0.0, s.duration)
        clock.set(clamped, if (s.isPlaying) 1f else 0f)
        ignorePlayerUntilMs = SystemClock.elapsedRealtime() + 1200
        _uiState.update { it.copy(currentTime = clamped) }
        if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
            localPlayer.seekTo(clamped)
            ownSession.moved(clamped)
            if (!s.isPlaying) {
                localPlayerPlay()
            }
        } else {
            AuraMediaListenerService.instance?.seekTo(clamped)
        }
    }

    /** Jumps to where a line is sung, allowing for any timing nudge. */
    fun seekToLyric(line: LyricLine) {
        val s = _uiState.value
        if (s.areLyricsTimed) seekTo(line.timestamp - s.lyricOffset - s.glowSettings.lyricDelay)
    }

    fun updateVolume(newVol: Float) {
        val clamped = newVol.coerceIn(0f, 1f)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (clamped * maxVol).toInt(), 0)
        _uiState.update { it.copy(volume = clamped) }
    }

    private fun readSystemVolume(): Float {
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return (cur.toFloat() / max.toFloat()).coerceIn(0f, 1f)
    }

    fun toggleShuffle() = mix({ s, on -> s.copy(isShuffleEnabled = on) }, !_uiState.value.isShuffleEnabled) { spotify.shuffle(it) }
    fun toggleRepeat() = mix({ s, on -> s.copy(isRepeatEnabled = on) }, !_uiState.value.isRepeatEnabled) { spotify.repeat(it) }

    /** Spotify takes these orders but doesn't say how they stand, so what Aura asked for last is what is shown. */
    private fun mix(show: (AuraUiState, Boolean) -> AuraUiState, on: Boolean, ask: suspend (Boolean) -> String?) {
        _uiState.update { show(it, on) }
        if (_uiState.value.activeSource == MusicSourceKind.SPOTIFY) scope.launch { ask(on)?.let { why -> _uiState.update { show(it, !on) }; say(why) } }
    }

    // MARK: - Local Audio Import & Queue

    fun importLocalAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    runCatching {
                        context.contentResolver.takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    val item = localPlayer.extractMetadata(uri)
                    if (item.artwork != null) item.track.artworkCacheKey?.let { details.remember(it, item.artwork) }
                    item.track
                }
            }
            val startIdx = _uiState.value.tracks.size
            _uiState.update {
                it.copy(
                    tracks = it.tracks + imported,
                    activeSource = MusicSourceKind.LOCAL_FILES,
                    activeAppDisplayName = "Local Files"
                )
            }
            selectLocalTrack(startIdx)
        }
    }

    fun setExternalQueue(queue: List<Track>) {
        val old = _uiState.value.externalQueue
        if (old.size == queue.size && old.indices.all { old[it].id == queue[it].id && old[it].title == queue[it].title }) return
        _uiState.update { it.copy(externalQueue = queue) }
    }

    fun selectTrack(trackId: String) {
        if (trackId.startsWith(AuraMediaListenerService.QUEUE_ID_PREFIX)) {
            trackId.removePrefix(AuraMediaListenerService.QUEUE_ID_PREFIX).toLongOrNull()?.let {
                AuraMediaListenerService.instance?.playQueueItem(it)
            }
            return
        }
        val idx = _uiState.value.tracks.indexOfFirst { it.id == trackId }
        if (idx >= 0 && _uiState.value.tracks[idx].source == MusicSourceKind.LOCAL_FILES) {
            selectLocalTrack(idx)
        } else if (idx >= 0) {
            _uiState.value.tracks[idx].let { playByName(it.title, it.artist) }
        }
    }

    /** The list and address of a song, when it is in your library. */
    private fun inLibrary(title: String, artist: String): Pair<String, String>? = spotify.state.value.tracks.entries.firstNotNullOfOrNull { (from, songs) ->
        songs.firstOrNull { it.title.equals(title, true) && it.mainArtist.isNotBlank() && artist.contains(it.mainArtist, true) }?.let { from to it.uri }
    }

    // MARK: - Liking and queueing

    private val likes = Mutex()

    /** Only Spotify's songs can be liked, and only once Spotify really plays them. */
    fun canLike(s: AuraUiState): Boolean = s.activeSource == MusicSourceKind.SPOTIFY && s.currentTrack?.id?.startsWith(PICK_ID) == false

    /** Spotify's address of a song: told by the player, or found by its name. */
    private suspend fun addressOf(t: Track): String? = t.uri.ifEmpty { null } ?: inLibrary(t.title, t.artist)?.second ?: spotify.findSong(t.title, t.artist)?.uri

    /** Adds the song that is on to your Liked Songs, or takes it out again. */
    fun toggleLike() {
        val s = _uiState.value
        val song = s.currentTrack?.takeIf { canLike(s) } ?: return
        val on = s.isLiked != true
        haptics.toggle(on, s.glowSettings.hapticControls)
        fun show(liked: Boolean?) = _uiState.update { if (it.currentTrack?.id == song.id) it.copy(isLiked = liked) else it }
        show(on)
        scope.launch {
            val uri = addressOf(song)
            val no = if (uri == null) NOT_FOUND else likes.withLock { spotify.like(uri, on) }
            if (no != null) { show(s.isLiked); say(no) }
        }
    }

    /** Lets a song play after the one that is on. */
    fun addToQueue(song: Track) {
        haptics.success(_uiState.value.glowSettings.hapticControls)
        scope.launch {
            val uri = addressOf(song)
            say((if (uri == null) NOT_FOUND else spotify.addToQueue(uri)) ?: "Added to queue: ${song.title}")
        }
    }

    private fun say(words: String) = Toast.makeText(context, words, Toast.LENGTH_LONG).show()

    /** Plays a song known only by name: from your library, else from Spotify's catalogue, else by asking the player to search. */
    fun playByName(title: String, artist: String) {
        val known = inLibrary(title, artist)
        if (known != null) return playFromLibrary(known.first, known.second)
        val mine = ++asked
        scope.launch {
            val song = if (title.isBlank()) null else spotify.findSong(title, artist)
            if (mine != asked) return@launch // something else was picked meanwhile
            if (song == null) AuraMediaListenerService.instance?.playFromSearch("$title $artist".trim()) else play(song)
        }
    }

    /** Plays a song that needn't be in your library. */
    fun play(song: LibraryTrack) {
        spotify.lists[SINGLE] = listOf(song)
        start(standIn(song), SINGLE, song.uri)
    }

    /** The best songs of a month as one list, as far as they can be found; else the first of them. */
    fun playMonth(month: HeardMonth) {
        val best = month.topSongs(50)
        val request = ++asked
        scope.launch {
            val mine = withContext(Dispatchers.Default) {
                val all = spotify.state.value.tracks.values.flatten().groupBy { it.title.lowercase() }
                best.mapNotNull { h -> all[h.title.lowercase()]?.firstOrNull { it.mainArtist.isNotBlank() && h.artist.contains(it.mainArtist, true) && it.uri.startsWith("spotify:track:") } }.distinctBy { it.uri }
            }
            if (request != asked) return@launch
            val first = mine.firstOrNull() ?: return@launch best.firstOrNull()?.let { playByName(it.title, it.artist) } ?: Unit
            spotify.lists[MONTH] = mine
            start(standIn(first), MONTH)
        }
    }

    /** Plays [songs] as one list, from [from] on, as far as Spotify's address of them is known. */
    fun play(songs: List<LibraryTrack>, from: LibraryTrack? = null, shuffle: Boolean = false) {
        val known = songs.filter { it.uri.startsWith("spotify:track:") }.let { if (shuffle) it.shuffled() else it }
        val first = from ?: known.firstOrNull() ?: songs.firstOrNull() ?: return
        if (first !in known) return playByName(first.title, first.artist)
        spotify.lists[SMART] = known
        start(standIn(first), SMART, first.uri)
    }

    /** Plays an album or artist that needn't be in your library. */
    fun play(c: LibraryCollection) = start(standIn(c.uri, c.title, c.subtitle, c.artworkUrl), c.uri)

    private fun selectLocalTrack(index: Int) {
        val track = _uiState.value.tracks.getOrNull(index) ?: return
        val dur = track.localUri?.let { localPlayer.loadAndPlay(it) } ?: track.duration
        val cachedArt = track.artworkCacheKey?.let { details.remembered(it) }
        lastExternalTrackKey = "" // whatever another app plays next is news again

        _uiState.update {
            it.copy(
                currentIndex = index,
                activeSource = MusicSourceKind.LOCAL_FILES,
                activeAppDisplayName = "Local Files",
                currentTime = 0.0,
                duration = max(1.0, dur),
                isPlaying = true,
                currentLyrics = emptyList(),
                lyricOffset = 0.0,
                currentArtistProfile = null
            )
        }
        if (cachedArt != null) {
            details.show(cachedArt, track)
        } else {
            _uiState.update { it.copy(currentArtwork = null, albumPalette = track.fallbackColors) }
            // Let go to make room: read from the file again
            val from = track.localUri
            if (from != null && track.artworkCacheKey != null) scope.launch {
                val art = withContext(Dispatchers.IO) { localPlayer.extractMetadata(from).artwork } ?: return@launch
                details.remember(track.artworkCacheKey, art)
                if (_uiState.value.currentTrack?.id == track.id) details.show(art, track)
            }
        }
        beatEngine.startIfNeeded(localPlayer.audioSessionId)
        details.find(track)
    }

    fun moveUpcomingTrackUp(trackId: String) {
        val s = _uiState.value
        val current = s.currentTrack ?: return
        val upcoming = s.upcomingTracks.toMutableList()
        val idx = upcoming.indexOfFirst { it.id == trackId }
        if (idx <= 0) return
        val item = upcoming.removeAt(idx)
        upcoming.add(idx - 1, item)
        _uiState.update { it.copy(tracks = listOf(current) + upcoming, currentIndex = 0) }
    }

    // MARK: - UI Navigation, Studio, Settings, Wallpapers

    fun setStageRightPanel(panel: StageRightPanel) {
        _uiState.update { it.copy(stageRightPanel = panel) }
        if (panel == StageRightPanel.MUSIC) spotify.refreshIfOld()
    }

    fun showMusic(shelf: MusicShelf) = _uiState.update { it.copy(musicShelf = shelf) }
    fun search(words: String) = _uiState.update { it.copy(searchWords = words) }

    /** Opens [page] in the music browser, or in the search if that is where it was found. */
    fun browse(page: MusicPlace) = _uiState.update {
        val panel = if (it.stageRightPanel == StageRightPanel.SEARCH) StageRightPanel.SEARCH else StageRightPanel.MUSIC
        val open = it.musicPages[panel].orEmpty()
        it.copy(stageRightPanel = panel, musicPages = it.musicPages + (panel to if (open.lastOrNull() == page) open else open + page))
    }

    /** One page back in the music browser, or all the way to where it [starts][toStart]. */
    fun browseBack(toStart: Boolean = false) = _uiState.update {
        it.copy(musicPages = it.musicPages + (it.stageRightPanel to if (toStart) emptyList() else it.musicPages[it.stageRightPanel].orEmpty().dropLast(1)))
    }

    fun openSettings(category: SettingsCategory? = null) {
        _uiState.update { it.copy(selectedSettingsCategory = category, showSettingsSheet = true) }
    }

    /** A finger rested on a player: its [page] of Settings, and from now on nobody has to be told how to get there. */
    fun holdForSettings(page: SettingsCategory) {
        haptics.settingsLongPress(_uiState.value.glowSettings.hapticControls)
        updateGlowSettings { it.copy(hintShown = true) }
        openSettings(page)
    }

    /** The iTunes-style Spotify library: a window over the outer screen, and one of the screens of the open phone. */
    fun openLibrary() {
        val open = _uiState.value.isCurrentlyUnfolded
        _uiState.update { it.copy(showLibrary = !open, showSettingsSheet = false) }
        if (open) show(InnerScreen.ITUNES)
    }
    fun closeLibrary() = _uiState.update { it.copy(showLibrary = false) }

    // MARK: - The screens of the open phone

    /** Aura is started, on either screen: with the player chosen for the outer one, if there is one. */
    fun begin() {
        _uiState.update { it.copy(innerIsOn = false) }
        _uiState.value.glowSettings.outerDefault?.let(::outside)
    }

    /** The inner screen comes on, with the screen chosen for it or the one that goes with the player outside. */
    fun arrive() {
        updateFoldUnfoldedState(true)
        val gs = _uiState.value.glowSettings
        _uiState.update { it.copy(inner = gs.innerDefault ?: InnerScreen.of(gs.coverDeckStyle), showShelf = false, innerIsOn = true, showLibrary = false, picked = null) }
        spotify.refreshIfOld() // so the covers are there when they are asked for
        lightUp()
    }

    /** The phone closes: what was picked off the shelf plays, on the player that has its place outside. */
    fun leaveInner() {
        playPicked(closing = true)
        if (_uiState.value.innerIsOn) _uiState.value.glowSettings.outerDefault?.let(::outside)
        _uiState.update { it.copy(innerIsOn = false, showShelf = false, picked = null, showStats = false, tapeOnDesk = null) }
    }

    /** Shows another screen of the open phone. Unless one of the two has a default, the player that goes with it waits outside. */
    fun show(screen: InnerScreen) {
        _uiState.update { it.copy(inner = screen, showShelf = false, picked = null) }
        val gs = _uiState.value.glowSettings
        if (gs.innerDefault == null && gs.outerDefault == null) outside(screen.deck)
        lightUp()
    }

    /** The player the outer screen has when the phone is closed. A mixtape stays in its player. */
    private fun outside(deck: CoverDeckStyle) {
        val gs = _uiState.value.glowSettings
        if (gs.coverDeckStyle != deck && gs.tapeId.isEmpty()) updateGlowSettings { it.copy(coverDeckStyle = deck) }
    }

    // MARK: - The covers behind the record player: pick one, then close the phone or press play

    fun openShelf() {
        if (_uiState.value.inner != InnerScreen.RECORD) show(InnerScreen.RECORD)
        _uiState.update { it.copy(showShelf = true) }
        spotify.refreshIfOld()
    }

    fun closeShelf() {
        _uiState.update { it.copy(showShelf = false, picked = null) }
        lightUp()
    }

    fun pick(choice: ShelfPick?) {
        if (_uiState.value.picked == choice) return
        _uiState.update { it.copy(picked = choice) }
        if (choice != null) spotify.wake() // so Spotify is ready by the time the phone is closed
    }

    /** Starts what was picked. Does nothing without a pick, so it is safe to call each time the phone closes. */
    fun playPicked(closing: Boolean) {
        val choice = _uiState.value.picked ?: return
        mixtapes.all.value.firstOrNull { it.uri == choice.uri }?.let {
            if (closing) haptics.heavyDeckKey(_uiState.value.glowSettings.hapticControls)
            playTape(it)
            return
        }
        val s = _uiState.value
        if (closing) when (s.glowSettings.coverDeckStyle) {
            CoverDeckStyle.VINYL -> haptics.needleDrop(s.glowSettings.hapticControls)
            CoverDeckStyle.CASSETTE -> haptics.heavyDeckKey(s.glowSettings.hapticControls)
            CoverDeckStyle.IPOD, CoverDeckStyle.MINI -> haptics.mechanicalClick(s.glowSettings.hapticControls)
        }
        start(standIn(choice.uri, choice.title, choice.subtitle, choice.artworkUrl), choice.uri)
    }

    // MARK: - Mixtapes

    /** The mixtape in the player. */
    val mixtape: Mixtape? get() = mixtapes.of(_uiState.value.glowSettings.tapeId.ifEmpty { null })

    fun editTape(tape: Mixtape?) = _uiState.update { it.copy(tapeOnDesk = tape) }

    fun saveTape(tape: Mixtape) {
        mixtapes.put(tape)
        spotify.lists[tape.uri] = tape.songs
        _uiState.update { it.copy(tapeOnDesk = if (it.tapeOnDesk?.id == tape.id) tape else it.tapeOnDesk) }
    }

    fun deleteTape(id: String) {
        if (_uiState.value.glowSettings.tapeId == id) eject()
        mixtapes.delete(id)
        _uiState.update { it.copy(tapeOnDesk = null) }
    }

    /** Puts a mixtape in the player: the outer screen becomes the tape deck for as long as it plays. */
    fun playTape(tape: Mixtape, from: LibraryTrack? = null) {
        val first = from ?: tape.songs.firstOrNull() ?: return
        spotify.lists[tape.uri] = tape.songs
        start(standIn(first), tape.uri, from?.uri)
        updateGlowSettings {
            it.copy(tapeId = tape.id, deckBeforeTape = if (it.coverDeckStyle == CoverDeckStyle.CASSETTE) it.deckBeforeTape else it.coverDeckStyle, coverDeckStyle = CoverDeckStyle.CASSETTE)
        }
        if (_uiState.value.isCurrentlyUnfolded && _uiState.value.glowSettings.innerDefault == null) show(InnerScreen.TAPE)
    }

    /** Takes the mixtape out. The player from before returns, unless another one was chosen meanwhile. */
    private fun eject() = updateGlowSettings {
        it.copy(tapeId = "", deckBeforeTape = null, coverDeckStyle = if (it.coverDeckStyle == CoverDeckStyle.CASSETTE) it.deckBeforeTape ?: it.coverDeckStyle else it.coverDeckStyle)
    }

    fun showStats(show: Boolean) = _uiState.update { it.copy(showStats = show) }

    fun setNightClock(on: Boolean) {
        if (_uiState.value.nightClock == on) return
        _uiState.update { it.copy(nightClock = on) }
    }

    /** Plays something from the user's Spotify library, over whatever is on. */
    fun playFromLibrary(collection: String, track: String? = null, shuffle: Boolean = false) {
        val library = spotify.state.value
        val song = track?.let { t -> library.tracks[collection]?.firstOrNull { it.uri == t } }
        val from = library.find(collection)
        start(if (song != null) standIn(song) else standIn(track ?: collection, from?.title ?: "Liked Songs", from?.subtitle.orEmpty(), from?.artworkUrl), collection, track, shuffle)
    }

    /** What is shown for a song, or for an album or playlist, until Spotify really plays it. */
    private fun standIn(song: LibraryTrack) = standIn(song.uri, song.title, song.artist, song.artworkUrl, song.album, song.duration)
    private fun standIn(uri: String, title: String, artist: String, artworkUrl: String?, album: String = "", duration: Double = 0.0) = Track(
        id = PICK_ID + uri, title = title, artist = artist, album = album, duration = duration,
        source = MusicSourceKind.SPOTIFY, remoteArtworkUrl = artworkUrl, fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
    )

    /** Shows [stand] at once, resting; it starts moving when Spotify really plays. */
    private fun start(stand: Track, collection: String, track: String? = null, shuffle: Boolean = false) {
        asked++
        details.startOver()
        if (_uiState.value.activeSource == MusicSourceKind.LOCAL_FILES) localPlayer.stop()
        if (_uiState.value.glowSettings.tapeId.isNotEmpty()) eject()
        waitingPast = lastExternalTrackKey.takeIf { it.isNotEmpty() } ?: waitingPast
        waitingFrom = clock.now()
        waitingUntilMs = SystemClock.elapsedRealtime() + 40_000L // Spotify's answer normally ends the wait long before this
        isStarting = true
        lastExternalTrackKey = ""
        clock.set(0.0, 0f)
        _uiState.update {
            it.copy(
                picked = null, showShelf = false, activeSource = MusicSourceKind.SPOTIFY, activeAppDisplayName = "Spotify",
                tracks = listOf(stand) + it.tracks.filterNot { t -> t.id.startsWith(PICK_ID) }, currentIndex = 0, isPlaying = false,
                currentTime = 0.0, duration = stand.duration, currentLyrics = emptyList(), currentArtistProfile = null, currentArtwork = AuraImageCache.peek(stand.remoteArtworkUrl),
                isFetchingLyrics = true, startedFrom = collection, externalQueue = emptyList(), isShuffleEnabled = shuffle || it.isShuffleEnabled
            )
        }
        scope.launch {
            val art = stand.remoteArtworkUrl?.let { AuraImageCache.load(context, it) } ?: return@launch
            if (_uiState.value.currentTrack?.id != stand.id) return@launch
            _uiState.update { it.copy(currentArtwork = art) }
            details.takeColors(art, stand.fallbackColors)
        }
        spotify.play(collection, track, shuffle) { started ->
            // Either way the wait is over: the new song shows, or the old one comes back with a word about why
            waitingPast = null
            isStarting = false
            if (!started) _uiState.update { it.copy(isFetchingLyrics = false) }
            if (!started) say(spotify.state.value.error ?: "Spotify didn't start the music. Open Spotify once, then pick it again.")
            AuraMediaListenerService.instance?.refreshSessions()
        }
    }

    // MARK: - The edge lights

    private var halfFolded = false
    private var choosing = false
    /** Something came over Aura while it is in front, or another app is about to take its place. */
    private var focused = true
    private var leaving = false

    /** Aura's player is being looked at, so nothing that was heard earlier may keep the lights out. */
    private fun lightUp() {
        if (front.value) _uiState.update { it.copy(isScreenOff = false, isAppMinimized = false) }
        edgeLightState.wake()
    }

    fun setInFront(front: Boolean) {
        this.front.value = front
        leaving = false
        spotify.stayConnected(front)
        if (front) {
            AuraOverlayService.forgive()
            // Aura is being looked at, so the screen is on, whatever was heard about it last
            _uiState.update { it.copy(isScreenOff = false, volume = readSystemVolume(), currentTime = if (it.isPlaying) exactly(it) else it.currentTime) }
        } else _uiState.update { it.copy(isCurrentlyUnfolded = overlays.isOpen()) }
        arrangeLights()
    }

    /** The notifications or a swipe home came over Aura, or went away again. */
    fun setFocused(focused: Boolean) {
        this.focused = focused
        arrangeLights()
    }

    /** Another app takes the place of Aura, which the phone says long before Aura is really put away: while it still shrinks. */
    fun setLeaving(leaving: Boolean) {
        if (!front.value || this.leaving == leaving) return
        this.leaving = leaving
        arrangeLights()
    }

    /** The players of the inner screen lie side by side, or one of them fills it again. */
    fun setChoosing(on: Boolean) {
        if (choosing == on) return
        choosing = on
        arrangeLights()
    }

    fun setHalfFolded(half: Boolean) {
        halfFolded = half
        arrangeLights()
    }

    /**
     * The only place that turns the lights on or off, puts them somewhere or gives them their looks. It works everything
     * out again from scratch, so doing it too often does no harm.
     */
    private fun arrangeLights() {
        val s = _uiState.updateAndGet { it.copy(canDrawOverlays = Settings.canDrawOverlays(context)) }
        val gs = s.glowSettings
        val plan = LightPlan.of(s, front.value && !leaving, halfFolded, watched = focused, choosing = choosing)
        _lights.value = plan
        val saving = gs.ecoModeOnBattery && s.batteryStatus.isOnBattery
        beatEngine.pace = if (saving || plan.dark != null) 33L else 16L
        beatEngine.accents.isWanted = wantsAccents(s)
        // Where its own light is off, the normal one waits, so it is there at once when the players are lifted
        val own = plan.own?.takeIf { plan.dark == null }
        val colors = own?.let { gs.eraColors(it, s.activeGlowColors) } ?: s.activeGlowColors
        edgeLightState.run {
            targetColors = Array(4) { idx -> colors.getOrElse(idx) { RGBColor.defaultPalette[idx] }.floatArray }
            dress(if (plan.onMini) gs.onMini() else own?.let { gs.eraLight(it) } ?: gs)
            ecoModeActive = saving
            isPlaying = s.isPlaying
            calm = !focused || !front.value
            place = plan.place
            isLit = plan.isLit
        }
        // The layers first: with one of them on screen, Android also lets the service start from the background
        overlays.sync()
        AuraOverlayService.follow(context, wantsOverlayService())
    }

    private fun isScreenOn() = context.getSystemService(android.os.PowerManager::class.java).isInteractive

    fun closeSettings() = _uiState.update { it.copy(showSettingsSheet = false, selectedSettingsCategory = null) }

    fun selectSettingsCategory(category: SettingsCategory?) = _uiState.update { it.copy(selectedSettingsCategory = category) }

    fun minimizeWholeApp() {
        _uiState.update { it.copy(isAppMinimized = true) }
    }

    fun restoreFromMinimized() {
        if (!_uiState.value.isAppMinimized) return
        _uiState.update { it.copy(isAppMinimized = false) }
    }

    // MARK: - GlowSettings, Colors & Wallpapers

    fun updateGlowSettings(transform: (GlowSettings) -> GlowSettings) {
        val old = _uiState.value.glowSettings
        val updated = transform(old)
        if (updated == old) return
        saved.save(updated)

        var newPalette = _uiState.value.albumPalette
        if (old.albumColorMood != updated.albumColorMood) {
            _uiState.value.currentArtwork?.let { art ->
                newPalette = PaletteExtractor.extract(art, updated.albumColorMood, _uiState.value.currentTrack?.fallbackColors ?: RGBColor.defaultPalette)
            }
        }
        haptics.strength = updated.hapticStrength.scale
        _uiState.update { it.copy(glowSettings = updated, albumPalette = newPalette) }
    }

    fun setCustomWallpaperUri(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        updateGlowSettings {
            it.copy(customWallpaperUri = uri.toString(), backgroundMode = StageBackgroundMode.CUSTOM_IMAGE)
        }
    }

    fun saveBackup(to: Uri) { scope.launch { say(backup.save(to, _uiState.value.glowSettings)) } }

    fun restoreBackup(from: Uri) { scope.launch { say(backup.restore(from) { kept -> updateGlowSettings { kept } }) } }

    fun testBatteryNotification() {
        val s = _uiState.value
        batteryMonitor.sendLowBatteryNotification(s.batteryStatus.percentage, s.glowSettings.lowBatteryThreshold)
    }

    // MARK: - Permissions & System Overlay Service Sync

    fun refreshPermissions() {
        val notifEnabled = apps.mayListen()
        val hasAudio = beatEngine.hasPermission()
        _uiState.update {
            it.copy(
                isNotificationAccessEnabled = notifEnabled,
                hasAudioPermission = hasAudio,
                canNotify = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            )
        }
        if (notifEnabled && AuraMediaListenerService.instance == null) {
            runCatching {
                NotificationListenerService.requestRebind(ComponentName(context, AuraMediaListenerService::class.java))
            }
        }
        if (notifEnabled && resumeSpotifyWhenAllowed) {
            resumeSpotifyWhenAllowed = false
            startSpotifyPlayback()
        }
        arrangeLights()
    }

    fun setLightsOverApps(up: Boolean) = _uiState.update { it.copy(lightsOverApps = up) }

    internal fun wantsOverlayService(): Boolean {
        val s = _uiState.value
        return s.canDrawOverlays && (lights.value.ready || (s.glowSettings.showFloatingLyricsBar && !s.isAppMinimized))
    }

    /** From the phone itself. While Aura is on the screen, Aura knows better which one it is on. */
    fun screenChanged(open: Boolean) { if (!front.value) updateFoldUnfoldedState(open) }

    fun updateFoldUnfoldedState(unfolded: Boolean) {
        if (_uiState.value.isCurrentlyUnfolded == unfolded) return
        _uiState.update { it.copy(isCurrentlyUnfolded = unfolded) }
    }

    fun triggerControlHaptic() {
        haptics.mechanicalClick(_uiState.value.glowSettings.hapticControls)
    }

    // MARK: - Spotify (uses the Spotify app you're already signed in to; no login or API key)

    private var resumeSpotifyWhenAllowed = false

    /** One button that does whatever is still missing: install, allow access, or play. */
    fun connectSpotify() {
        val pkg = AuraMediaListenerService.SPOTIFY_PACKAGE
        when {
            !apps.isInstalled(pkg) -> apps.install(pkg)
            !apps.mayListen() -> {
                resumeSpotifyWhenAllowed = true
                apps.openMusicAccess()
            }
            else -> startSpotifyPlayback()
        }
    }

    private fun startSpotifyPlayback() {
        val pkg = AuraMediaListenerService.SPOTIFY_PACKAGE
        scope.launch {
            // Spotify is asked to go on in the background, so you stay in Aura
            if (!spotify.resume()) apps.pressPlay(pkg)
            repeat(8) {
                delay(400)
                val listener = AuraMediaListenerService.instance
                if (listener?.hasSession(pkg) == true) {
                    listener.refreshSessions()
                    return@launch
                }
            }
            say("Spotify isn't answering. Open it once and play a song there.")
        }
    }

}
