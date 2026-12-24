package com.aura.foldmusic.services

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.aura.foldmusic.ui.components.readPicture
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioManager
import android.media.session.MediaSession
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import android.widget.Toast
import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.ColorMix
import com.aura.foldmusic.models.CuratedWallpaper
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowColorPreset
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.OpenTo
import com.aura.foldmusic.models.PaletteExtractor
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.overlay.AuraOverlayService
import com.aura.foldmusic.overlay.OverlayHost
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.rendering.EdgeLightStateBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.min
import kotlin.math.sin

/** An album or playlist taken off the shelf, waiting for the phone to be closed or Play to be pressed. */
data class ShelfPick(val uri: String, val title: String, val subtitle: String, val artworkUrl: String?)

data class AuraUiState(
    val tracks: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val externalQueue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val currentTime: Double = 0.0,
    val duration: Double = 1.0,
    val volume: Float = 0.8f,
    val isShuffleEnabled: Boolean = false,
    val isRepeatEnabled: Boolean = false,
    val activeSource: MusicSourceKind = MusicSourceKind.AUTO,
    val activeAppDisplayName: String = "Waiting for Music",
    val currentArtwork: Bitmap? = null,
    val currentLyrics: List<LyricLine> = emptyList(),
    val currentArtistProfile: ArtistProfile? = null,
    /** Whether the song is one of your Liked Songs; null when that isn't known (yet). */
    val isLiked: Boolean? = null,
    val albumPalette: List<RGBColor> = RGBColor.defaultPalette,
    /** False when only the words are known; then no line is highlighted. */
    val areLyricsTimed: Boolean = true,
    val isFetchingLyrics: Boolean = false,
    val lyricOffset: Double = 0.0,
    val batteryStatus: BatteryStatus = BatteryStatus.pluggedIn,
    val isAppMinimized: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showLibrary: Boolean = false,
    /** The covers the open phone starts with. */
    val showShelf: Boolean = false,
    /** The month you listened to, as a record sleeve. */
    val showStats: Boolean = false,
    /** The mixtape being made or changed. */
    val tapeOnDesk: Mixtape? = null,
    /** The dim clock on the half-folded phone. */
    val nightClock: Boolean = false,
    val picked: ShelfPick? = null,
    val selectedSettingsCategory: SettingsCategory? = null,
    val stageRightPanel: StageRightPanel = StageRightPanel.LYRICS,
    val glowSettings: GlowSettings = GlowSettings(),
    val canDrawOverlays: Boolean = false,
    val isNotificationAccessEnabled: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val overlayServiceRunning: Boolean = false,
    val vaultStats: VaultStats = VaultStats(),
    val isScreenOff: Boolean = false,
    val isCurrentlyUnfolded: Boolean = false
) {
    val currentTrack: Track?
        get() = tracks.getOrNull(currentIndex)

    val hasActiveTrack: Boolean
        get() = currentTrack != null

    val upcomingTracks: List<Track>
        get() {
            if (hasLiveQueue) return externalQueue
            if (tracks.size <= 1 || currentIndex !in tracks.indices) return emptyList()
            return tracks.subList(currentIndex + 1, tracks.size) + tracks.subList(0, currentIndex)
        }

    /** True when the player shares its real queue; otherwise the list is what you played recently. */
    val hasLiveQueue: Boolean
        get() = activeSource != MusicSourceKind.LOCAL_FILES && externalQueue.isNotEmpty()

    /** Shuffle and repeat only work on your own files; other apps keep theirs to themselves. */
    val canShuffle: Boolean
        get() = activeSource == MusicSourceKind.LOCAL_FILES

    val upcomingTitle: String
        get() = if (activeSource == MusicSourceKind.LOCAL_FILES || hasLiveQueue) "Up Next" else "Recently Played"

    val isSpotifyConnected: Boolean
        get() = isNotificationAccessEnabled && activeSource == MusicSourceKind.SPOTIFY && hasActiveTrack

    val activeGlowColors: List<RGBColor>
        get() = when (glowSettings.colorMode) {
            GlowColorMode.ALBUM_ART -> albumPalette
            GlowColorMode.RANDOM -> glowSettings.randomColors
            GlowColorMode.CUSTOM -> glowSettings.customColors
        }

    /** The lights are off only for as long as the battery is under your level and nothing is charging it. */
    val lightsRestingForBattery: Boolean
        get() = glowSettings.lowBatteryAlertEnabled && glowSettings.autoSleepOnLowBattery && batteryStatus.isOnBattery && batteryStatus.percentage <= glowSettings.lowBatteryThreshold

    val effectiveLyricTime: Double
        get() = max(0.0, currentTime + lyricOffset + glowSettings.lyricDelay)

    val activeLyricIndex: Int?
        get() {
            if (currentLyrics.isEmpty() || !areLyricsTimed) return null
            val t = effectiveLyricTime
            for (idx in currentLyrics.indices.reversed()) {
                if (t >= currentLyrics[idx].timestamp - 0.10) return idx
            }
            return 0
        }
}

/**
 * Application-scoped controller mirroring Mac Aura's PlayerViewModel 1-to-1.
 * Shared across MainActivity, AuraMediaListenerService, and AuraOverlayService.
 */
class AuraController(private val context: Context) {
    private companion object {
        const val PICK_ID = "pick:"
        const val NOT_FOUND = "Spotify doesn't know this song."
        const val SINGLE = "aura:song"
        const val MONTH = "aura:month"
        /** The longest the shown time stands still while music plays. */
        const val STEP_MS = 200L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + TroubleLog.catcher)
    private val prefs = context.getSharedPreferences("aura_fold_prefs_v1", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _uiState = MutableStateFlow(AuraUiState(glowSettings = loadSavedSettings()))
    val uiState: StateFlow<AuraUiState> = _uiState.asStateFlow()
    /** The same, without the clock: for screens that don't show the time and shouldn't be redrawn for it. */
    val calmState: StateFlow<AuraUiState> = _uiState.map { it.copy(currentTime = 0.0) }.stateIn(scope, SharingStarted.Eagerly, _uiState.value)

    val edgeLightState = EdgeLightStateBox()
    private val follower = BeatFollower()
    private val overlays = OverlayHost(context, this)
    val offlineVault = OfflineAuraVault(context)
    val spotify = SpotifyLibrary(context)
    val covers = CoverFinder(context, spotify, offlineVault)
    val stats = ListeningStats(File(context.filesDir, "listening"))
    val mixtapes = Mixtapes(File(context.filesDir, "mixtapes.json"))
    val haptics = AuraHaptics(context).apply { strength = _uiState.value.glowSettings.hapticStrength.scale }

    private val artworkCache = object : android.util.LruCache<String, Bitmap>(48 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    /** The picture on show is only a stand-in (a saved one, or the artist's), so the player's own may still replace it. */
    private var standInArt = false
    private var lookUp: Job? = null
    /** Counts what was asked to be played, so an answer that comes back late gives way to a later choice. */
    private var asked = 0
    private var lastHapticKickMs = 0L
    private var lastExternalTrackKey = ""
    private var isScrubbing = false

    // Where the song is: a known position, when we learned it, and how fast it is moving. The time shown is
    // always worked out from these, so it can't drift the way adding 0.1 s per tick did.
    private var clockAt = 0.0
    private var clockSetMs = 0L
    private var clockSpeed = 1f
    private var ignorePlayerUntilMs = 0L
    /** The song that was on when something else was picked, and how long its reports are ignored. */
    private var waitingPast: String? = null
    private var waitingUntilMs = 0L
    private var waitingFrom = 0.0
    private var lyricsLookedUpWithLength = false
    private val lyricOffsets = context.getSharedPreferences("aura_lyric_offsets", Context.MODE_PRIVATE)

    private fun setClock(position: Double, speed: Float = 1f) {
        clockAt = position
        clockSetMs = SystemClock.elapsedRealtime()
        clockSpeed = speed
    }

    private fun clockNow(): Double = clockAt + (SystemClock.elapsedRealtime() - clockSetMs) / 1000.0 * clockSpeed
    private var lastLiveTapMs = 0L
    private var lastUiSpectrumMs = 0L
    private var fallbackBeatPhase = 0f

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

    private val beatEngine = SystemAudioBeatEngine(context) { snap ->
        scope.launch { handleBeatSnapshot(snap) }
    }

    private val batteryMonitor: BatteryMonitor = BatteryMonitor(context) { status ->
        scope.launch {
            _uiState.update { it.copy(batteryStatus = status) }
            syncEdgeLightState()
            val gs = _uiState.value.glowSettings
            batteryMonitor.checkLowBatteryAlert(gs.lowBatteryAlertEnabled, gs.lowBatteryThreshold)
        }
    }

    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                // The news can arrive late, when the other screen of the phone is already lit: what counts is now
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    val lit = intent.action != Intent.ACTION_SCREEN_OFF || context.getSystemService(android.os.PowerManager::class.java).isInteractive
                    _uiState.update { it.copy(isScreenOff = !lit) }
                    syncEdgeLightState()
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
        syncEdgeLightState()
        startLoops()
        countVault()
        tidyPictures()
    }

    /** Counting means listing folders, which is not for the thread that draws. */
    private fun tidyPictures() {
        scope.launch(Dispatchers.IO) { AuraImageCache.trim(context) }
    }

    private fun countVault() {
        scope.launch {
            val stats = withContext(Dispatchers.IO) { offlineVault.getStats() }
            _uiState.update { it.copy(vaultStats = stats) }
        }
    }

    /** Somebody can see the time or the lyrics move. */
    private fun isWatched(s: AuraUiState) = !s.isScreenOff && !s.nightClock && (front.value || (s.glowSettings.showFloatingLyricsBar && s.canDrawOverlays && !s.isAppMinimized))

    /** Listening to the sound costs the most of all that goes on in the background, so only while something moves with it. */
    private fun wantsBeat(s: AuraUiState): Boolean {
        val gs = s.glowSettings
        if (gs.hapticBeatFeedback) return true
        if (s.isScreenOff) return false
        val lights = edgeLightState.shouldGlow() && edgeLightState.place != EdgeLightStateBox.HIDDEN && gs.audioReactive
        return if (front.value) (s.isCurrentlyUnfolded && !s.nightClock) || s.showSettingsSheet || gs.coverDeckStyle == CoverDeckStyle.CASSETTE
        else lights && gs.showAcrossAllApps && s.canDrawOverlays
    }

    /** Milliseconds until something on screen has to change: the next line or word, or the clock moving on a little. */
    private fun untilNext(s: AuraUiState): Long {
        if (!s.areLyricsTimed || s.currentLyrics.isEmpty()) return STEP_MS
        val shift = s.lyricOffset + s.glowSettings.lyricDelay
        val t = clockNow() + shift
        val next = s.currentLyrics.indexOfFirst { it.timestamp - 0.10 > t }
        val line = s.currentLyrics.getOrNull(if (next < 0) s.currentLyrics.lastIndex else next - 1)
        val word = line?.words?.firstOrNull { it.startTime - 0.05 > t }?.let { it.startTime - 0.05 } ?: Double.MAX_VALUE
        val at = min(word, if (next < 0) Double.MAX_VALUE else s.currentLyrics[next].timestamp - 0.10)
        return if (at == Double.MAX_VALUE) STEP_MS else (((at - t) * 1000).toLong() + 6).coerceIn(16L, STEP_MS)
    }

    private fun startLoops() {
        // Moves the clock on, counts what is heard, and keeps time for the lights when Aura can't hear the music.
        // Sleeps altogether while nothing plays, and takes it slowly while nobody is watching.
        scope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                val before = _uiState.value
                val pausing = !before.isPlaying || !before.hasActiveTrack
                val standInBeat = wantsBeat(before) && !before.isScreenOff && (!beatEngine.isRunning || SystemClock.elapsedRealtime() - lastLiveTapMs > 450L)
                delay(
                    when {
                        pausing || standInBeat -> 100L
                        !isWatched(before) -> 1000L
                        else -> untilNext(before)
                    }
                )
                val s = _uiState.value
                val now = SystemClock.elapsedRealtime()
                val gone = (now - last) / 1000.0
                last = now
                val track = s.currentTrack
                if (!s.isPlaying || track == null) {
                    stats.save()
                    if (beatEngine.isRunning) beatEngine.stop()
                    if (decaySpectrum()) continue
                    uiState.first { it.isPlaying && it.hasActiveTrack }
                    last = SystemClock.elapsedRealtime()
                    continue
                }
                // A long gap means the phone slept, and nothing is known about that time
                if (!isScrubbing) stats.hear(track, gone.coerceAtMost(5.0), s.currentTime)
                val own = s.activeSource == MusicSourceKind.LOCAL_FILES
                if (!isScrubbing) {
                    val at = if (own) localPlayer.currentTimeSeconds() else clockNow()
                    _uiState.update { it.copy(currentTime = if (own) at else at.coerceIn(0.0, it.duration)) }
                }
                if (wantsBeat(s)) {
                    beatEngine.startIfNeeded(if (own) localPlayer.audioSessionId else 0) // nothing to do while it listens to the right one
                    runFallbackPulseIfNeeded(gone.coerceAtMost(0.5).toFloat())
                } else {
                    if (beatEngine.isRunning) beatEngine.stop()
                    decaySpectrum()
                }
            }
        }

        // Auto-cycle harmonious random colors every 10s when playing
        scope.launch {
            fun cycles(s: AuraUiState, inFront: Boolean) = s.glowSettings.colorMode == GlowColorMode.RANDOM && s.glowSettings.autoCycleRandomColors && s.glowSettings.isEnabled && !s.lightsRestingForBattery && s.isPlaying && !s.isScreenOff &&
                (inFront || (s.glowSettings.showAcrossAllApps && s.canDrawOverlays && s.isCurrentlyUnfolded && !s.isAppMinimized))
            while (isActive) {
                combine(uiState, front, ::cycles).first { it }
                delay(10_000)
                if (cycles(_uiState.value, front.value)) updateGlowSettings { it.copy(randomColors = GlowSettings.generateHarmoniousRandomPalette()) }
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
            }
        }
    }

    private fun handleBeatSnapshot(snap: BeatSnapshot) {
        val now = SystemClock.elapsedRealtime()
        if (!snap.hasAudioSignal) {
            if (now - lastLiveTapMs > 1500L) LiveBeat.lost()
            return
        }

        lastLiveTapMs = now
        val s = _uiState.value
        follower.hear(snap, s.glowSettings.beatReactivityMode, s.glowSettings.kickSensitivity.toFloat())

        edgeLightState.spectrumBands = snap.bands
        edgeLightState.audioEnergy = snap.overallEnergy
        edgeLightState.midEnergy = snap.midEnergy
        edgeLightState.trebleEnergy = max(snap.trebleEnergy, snap.snareHit)
        edgeLightState.beatPulse = follower.pulse
        edgeLightState.swell = follower.swell
        edgeLightState.tempo = snap.estimatedBPM

        val eco = s.glowSettings.ecoModeOnBattery && s.batteryStatus.isOnBattery
        val minInterval = if (eco) 83L else 55L
        if (now - lastUiSpectrumMs >= minInterval) {
            lastUiSpectrumMs = now
            if (s.glowSettings.hapticBeatFeedback && snap.drumKick > 0.62f && (now - lastHapticKickMs) > 260L) {
                lastHapticKickMs = now
                haptics.beatKickTick(true)
            }
            LiveBeat.set(snap.bands.toList(), snap.overallEnergy, snap.bassEnergy, follower.pulse, snap.snareHit)
            shareWithPreview()
            LiveBeat.heard(snap.estimatedBPM)
        }
    }

    private fun runFallbackPulseIfNeeded(seconds: Float) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLiveTapMs < 450L) return

        val bpm = 120f
        fallbackBeatPhase += seconds * (bpm / 60f)
        val frac = fallbackBeatPhase - floor(fallbackBeatPhase)
        val kickEnv = exp((-frac * 7.5f).toDouble()).toFloat()
        val t = now / 1000.0
        val bands = FloatArray(24) { i ->
            val lowBoost = if (i < 5) kickEnv * 0.65f else 0f
            val wave = (sin(t * (3.2 + i * 0.28) + i * 0.65) * 0.5 + 0.5).toFloat()
            min(1f, 0.14f + wave * 0.52f + lowBoost)
        }
        val bass = min(1f, 0.25f + kickEnv * 0.72f)
        val energy = min(1f, 0.28f + kickEnv * 0.55f)

        edgeLightState.spectrumBands = bands
        follower.guess(fallbackBeatPhase, _uiState.value.glowSettings.beatReactivityMode)
        edgeLightState.midEnergy = 0.35f + kickEnv * 0.35f
        edgeLightState.trebleEnergy = 0.28f + (sin(t * 7.5) * 0.5 + 0.5).toFloat() * 0.35f
        edgeLightState.audioEnergy = energy
        edgeLightState.beatPulse = follower.pulse
        edgeLightState.swell = follower.swell
        edgeLightState.tempo = bpm

        LiveBeat.set(bands.toList(), energy, bass, follower.pulse, (sin(t * 7.5) * 0.5 + 0.5).toFloat() * 0.4f)
        shareWithPreview()
    }

    private fun shareWithPreview() {
        LiveBeat.swell = edgeLightState.swell
        LiveBeat.mid = edgeLightState.midEnergy
        LiveBeat.treble = edgeLightState.trebleEnergy
    }

    /** False once everything has come to rest. */
    private fun decaySpectrum(): Boolean {
        if (!LiveBeat.fade()) return false
        edgeLightState.audioEnergy = LiveBeat.energy
        edgeLightState.swell = LiveBeat.swell
        edgeLightState.midEnergy = LiveBeat.mid
        edgeLightState.trebleEnergy = LiveBeat.treble
        edgeLightState.beatPulse = LiveBeat.pulse
        edgeLightState.spectrumBands = LiveBeat.bands.toFloatArray()
        return true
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
            val isNewTrack = key != lastExternalTrackKey

            if (isNewTrack) {
                lastExternalTrackKey = key
                setClock(info.elapsed, if (info.isPlaying) info.speed else 0f)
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
                    setResolvedArtwork(info.artworkBitmap, newTrack)
                } else if (!info.artworkUri.isNullOrBlank()) {
                    _uiState.update { it.copy(currentArtwork = null) }
                    loadRemoteArtwork(info.artworkUri, newTrack)
                } else {
                    _uiState.update { it.copy(currentArtwork = null) }
                }

                fetchOnlineMetadata(newTrack)
                mixtape?.let { if (!it.has(newTrack.title, newTrack.artist)) eject() }
            } else {
                // Right after a seek the player still reports the old spot for a moment
                val trust = SystemClock.elapsedRealtime() > ignorePlayerUntilMs || kotlin.math.abs(info.elapsed - clockNow()) < 1.0
                if (trust) setClock(info.elapsed, if (info.isPlaying) info.speed else 0f)
                _uiState.update {
                    it.copy(
                        activeSource = info.source,
                        activeAppDisplayName = info.appDisplayName,
                        isPlaying = info.isPlaying,
                        duration = max(1.0, info.duration),
                        currentTime = if (isScrubbing) it.currentTime else clockNow().coerceIn(0.0, max(1.0, info.duration))
                    )
                }
                // Some players send the title first and the length a moment later; matching needs the length
                if (!lyricsLookedUpWithLength && info.duration > 5) {
                    lyricsLookedUpWithLength = true
                    _uiState.value.currentTrack?.let { fetchOnlineMetadata(it.copy(duration = info.duration)) }
                }
                if ((_uiState.value.currentArtwork == null || standInArt) && info.artworkBitmap != null) {
                    _uiState.value.currentTrack?.let { setResolvedArtwork(info.artworkBitmap, it) }
                }
            }
            syncEdgeLightState()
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
                syncEdgeLightState()
            }
        }
    }

    /** Shows [bitmap] at once; its colors follow as soon as they are worked out. */
    private fun setResolvedArtwork(bitmap: Bitmap, track: Track, standIn: Boolean = false) {
        artworkCache.put("track:${track.id}", bitmap)
        standInArt = standIn
        _uiState.update { it.copy(currentArtwork = bitmap) }
        takeColors(bitmap, track.fallbackColors)
        if (!standIn) scope.launch {
            offlineVault.saveArtwork(track.title, track.artist, bitmap)
            countVault()
        }
        syncEdgeLightState()
    }

    private fun takeColors(art: Bitmap, fallback: List<RGBColor>) {
        val mood = _uiState.value.glowSettings.albumColorMood
        scope.launch {
            val palette = withContext(Dispatchers.Default) { PaletteExtractor.extract(art, mood, fallback) }
            if (_uiState.value.currentArtwork !== art) return@launch
            _uiState.update { it.copy(albumPalette = palette) }
            syncEdgeLightState()
        }
    }

    private fun loadRemoteArtwork(url: String, track: Track, standIn: Boolean = false) {
        scope.launch {
            // A player's content:// address can be used again for the next song, so it is never remembered by address
            val bmp = if (url.startsWith("content://")) withContext(Dispatchers.IO) { readPicture(ImageDecoder.createSource(context.contentResolver, Uri.parse(url))) }
            else AuraImageCache.load(context, url) // gives up in time, and keeps it for offline
            if (bmp == null || _uiState.value.currentTrack?.id != track.id) return@launch
            if (standIn && _uiState.value.currentArtwork != null) return@launch
            setResolvedArtwork(bmp, track, standIn)
        }
    }

    /** One odd answer from the internet costs that answer, nothing more. */
    private suspend fun <T> safely(work: suspend () -> T?): T? = try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) { TroubleLog.note(e); null }

    private fun fetchOnlineMetadata(track: Track) {
        _uiState.update { it.copy(isFetchingLyrics = true) }
        lookUp?.cancel()
        lookUp = scope.launch {
            // 1. Instant Offline Vault lookup first (works 100% in Airplane Mode / zero latency!)
            val offlineArt = if (_uiState.value.currentArtwork == null) {
                offlineVault.loadArtwork(track.title, track.artist)
            } else null
            if (offlineArt != null && _uiState.value.currentTrack?.id == track.id && _uiState.value.currentArtwork == null) {
                setResolvedArtwork(offlineArt, track, standIn = true)
            }

            val saved = offlineVault.loadLyrics(track.title, track.artist, track.duration)
            val cachedProfile = offlineVault.loadArtistProfile(track.artist)
            val stillPlaying = { _uiState.value.currentTrack?.id == track.id }
            if (stillPlaying()) _uiState.update {
                it.copy(
                    isFetchingLyrics = saved == null,
                    currentLyrics = saved?.lyrics?.lines ?: it.currentLyrics,
                    areLyricsTimed = saved?.lyrics?.timed ?: it.areLyricsTimed,
                    lyricOffset = lyricOffsets.getFloat(offsetKey(track), 0f).toDouble(),
                    currentArtistProfile = cachedProfile ?: it.currentArtistProfile
                )
            }

            // 2. Look online when nothing good is saved. Keep what we have unless the new find is better.
            if (saved == null || !saved.keep) {
                val found = safely { LyricsService.fetchLyrics(track.title, track.artist, track.album, track.duration) }
                val better = found != null && !found.isEmpty && (saved == null || found.timed || !saved.lyrics.timed)
                if (better) offlineVault.saveLyrics(track.title, track.artist, found)
                if (stillPlaying()) _uiState.update {
                    if (better) it.copy(isFetchingLyrics = false, currentLyrics = found.lines, areLyricsTimed = found.timed)
                    else it.copy(isFetchingLyrics = false)
                }
            }
            val profile = cachedProfile ?: safely { LyricsService.fetchArtistProfile(track.artist) }?.also { fetched ->
                offlineVault.saveArtistProfile(track.artist, fetched)
            }

            if (!stillPlaying()) return@launch
            _uiState.update { it.copy(currentArtistProfile = profile) }
            countVault()
            if (_uiState.value.currentArtwork == null && profile?.heroArtworkUrl != null) {
                loadRemoteArtwork(profile.heroArtworkUrl, track, standIn = true)
            }
        }
    }

    fun importLocalLrcFile(uri: Uri) {
        val track = _uiState.value.currentTrack ?: return
        scope.launch {
            val parsed = offlineVault.importLocalLrcUri(uri, track.title, track.artist, track.duration)
            if (!parsed.isEmpty && _uiState.value.currentTrack?.id == track.id) {
                lookUp?.cancel() // your own file is not to be written over by one still on its way
                _uiState.update {
                    it.copy(
                        currentLyrics = parsed.lines,
                        areLyricsTimed = true,
                        isFetchingLyrics = false
                    )
                }
                countVault()
            }
        }
    }

    fun clearOfflineVault() {
        offlineVault.clearAll()
        countVault()
    }

    // MARK: - Playback Controls

    fun togglePlayPause() {
        val s = _uiState.value
        if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
            if (s.isPlaying) {
                localPlayer.pause()
                _uiState.update { it.copy(isPlaying = false) }
            } else {
                localPlayerPlay()
            }
            syncEdgeLightState()
            return
        }

        val listener = AuraMediaListenerService.instance
        if (listener != null) {
            listener.togglePlayPause()
        } else {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
        setClock(s.currentTime, if (s.isPlaying) 0f else 1f)
        _uiState.update { it.copy(isPlaying = !it.isPlaying) }
        syncEdgeLightState()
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
        val listener = AuraMediaListenerService.instance
        if (listener != null) listener.skipPrevious() else dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
    }

    private fun dispatchMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    fun beginScrubbing() {
        isScrubbing = true
    }

    fun scrubPreview(ratio: Float) {
        val dur = _uiState.value.duration
        _uiState.update { it.copy(currentTime = (ratio.coerceIn(0f, 1f) * dur)) }
    }

    /** Whatever was being dragged is gone, or the song changed under it: let the clock run again, without moving. */
    fun cancelScrubbing() {
        isScrubbing = false
    }

    fun endScrubbing(ratio: Float) {
        isScrubbing = false
        seekTo(ratio.coerceIn(0f, 1f) * _uiState.value.duration)
    }

    fun seekTo(seconds: Double) {
        val s = _uiState.value
        if (!s.hasActiveTrack) return
        val clamped = seconds.coerceIn(0.0, s.duration)
        setClock(clamped, if (s.isPlaying) 1f else 0f)
        ignorePlayerUntilMs = SystemClock.elapsedRealtime() + 1200
        _uiState.update { it.copy(currentTime = clamped) }
        if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
            localPlayer.seekTo(clamped)
            ownSession.moved(clamped)
            if (!s.isPlaying) {
                localPlayerPlay()
                syncEdgeLightState()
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

    fun toggleShuffle() = _uiState.update { it.copy(isShuffleEnabled = !it.isShuffleEnabled) }
    fun toggleRepeat() = _uiState.update { it.copy(isRepeatEnabled = !it.isRepeatEnabled) }

    private fun offsetKey(t: Track) = "${LyricsService.normalizeArtist(t.artist)}|${LyricsService.normalizeTitle(t.title)}".lowercase()

    /** Moves this song's lyrics earlier (+) or later (-). Remembered for the song. */
    fun adjustLyricOffset(delta: Double) {
        val track = _uiState.value.currentTrack ?: return
        val value = ((_uiState.value.lyricOffset + delta) * 10).roundToInt() / 10.0
        lyricOffsets.edit().apply { if (value == 0.0) remove(offsetKey(track)) else putFloat(offsetKey(track), value.toFloat()) }.apply()
        _uiState.update { it.copy(lyricOffset = value) }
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
                    if (item.artwork != null) item.track.artworkCacheKey?.let { artworkCache.put(it, item.artwork) }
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
            if (song == null) { AuraMediaListenerService.instance?.playFromSearch("$title $artist".trim()); return@launch }
            spotify.lists[SINGLE] = listOf(song)
            start(
                Track(
                    id = PICK_ID + song.uri, title = song.title, artist = song.artist, album = song.album, duration = song.duration,
                    source = MusicSourceKind.SPOTIFY, remoteArtworkUrl = song.artworkUrl, fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
                ), SINGLE, song.uri
            )
        }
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
            start(
                Track(
                    id = PICK_ID + first.uri, title = first.title, artist = first.artist, album = first.album, duration = first.duration,
                    source = MusicSourceKind.SPOTIFY, remoteArtworkUrl = first.artworkUrl, fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
                ), MONTH
            )
        }
    }

    /** Plays an album or artist that needn't be in your library. */
    fun play(c: LibraryCollection) = start(
        Track(
            id = PICK_ID + c.uri, title = c.title, artist = c.subtitle, album = "", duration = 0.0,
            source = MusicSourceKind.SPOTIFY, remoteArtworkUrl = c.artworkUrl, fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
        ), c.uri
    )

    private fun selectLocalTrack(index: Int) {
        val track = _uiState.value.tracks.getOrNull(index) ?: return
        val dur = track.localUri?.let { localPlayer.loadAndPlay(it) } ?: track.duration
        val cachedArt = track.artworkCacheKey?.let { artworkCache.get(it) }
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
            setResolvedArtwork(cachedArt, track)
        } else {
            _uiState.update { it.copy(currentArtwork = null, albumPalette = track.fallbackColors) }
            // Let go to make room: read from the file again
            val from = track.localUri
            if (from != null && track.artworkCacheKey != null) scope.launch {
                val art = withContext(Dispatchers.IO) { localPlayer.extractMetadata(from).artwork } ?: return@launch
                artworkCache.put(track.artworkCacheKey, art)
                if (_uiState.value.currentTrack?.id == track.id) setResolvedArtwork(art, track)
            }
        }
        beatEngine.startIfNeeded(localPlayer.audioSessionId)
        fetchOnlineMetadata(track)
        syncEdgeLightState()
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

    /** A song's cover if it is at hand right now. */
    fun peekCover(t: Track): Bitmap? = (t.artworkCacheKey?.let { artworkCache.get(it) } ?: artworkCache.get("track:${t.id}"))?.takeIf { !it.isRecycled }
        ?: covers.peek(t.title, t.artist) ?: AuraImageCache.peek(t.remoteArtworkUrl)

    /** A song's cover, wherever it can be found. */
    suspend fun findCover(t: Track): Bitmap? = peekCover(t)
        ?: if (t.source == MusicSourceKind.LOCAL_FILES) offlineVault.loadArtwork(t.title, t.artist) // your own files are nobody else's business
        else covers.find(t.title, t.artist, t.remoteArtworkUrl, queued = t.id.startsWith(AuraMediaListenerService.QUEUE_ID_PREFIX))

    // MARK: - Audio Output Devices

    // MARK: - UI Navigation, Studio, Settings, Wallpapers

    fun setStageRightPanel(panel: StageRightPanel) {
        _uiState.update { it.copy(stageRightPanel = panel) }
    }

    fun openSettings(category: SettingsCategory? = null) {
        _uiState.update { it.copy(selectedSettingsCategory = category, showSettingsSheet = true) }
    }

    /** The iTunes-style Spotify library. */
    fun openLibrary() = _uiState.update { it.copy(showLibrary = true, showSettingsSheet = false) }
    fun closeLibrary() = _uiState.update { it.copy(showLibrary = false) }

    // MARK: - The shelf: pick a cover, then close the phone or press play

    /** The big screen comes on, with the covers or straight at the song. */
    fun arrive(at: OpenTo) {
        updateFoldUnfoldedState(true)
        if (at == OpenTo.COVERS) openShelf() else {
            _uiState.update { it.copy(showLibrary = false) }
            spotify.refreshIfOld() // so the covers are there when they are asked for
            closeShelf()
        }
    }

    fun openShelf() {
        _uiState.update { it.copy(showShelf = true, showLibrary = false, picked = null) }
        spotify.refreshIfOld()
        placeLights()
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
            CoverDeckStyle.IPOD -> haptics.mechanicalClick(s.glowSettings.hapticControls)
        }
        start(
            Track(
                id = PICK_ID + choice.uri, title = choice.title, artist = choice.subtitle, album = "", duration = 0.0,
                source = MusicSourceKind.SPOTIFY, remoteArtworkUrl = choice.artworkUrl, fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
            ), choice.uri
        )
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

    /** Puts a mixtape in the player: the cover screen becomes the tape deck for as long as it plays. */
    fun playTape(tape: Mixtape, from: LibraryTrack? = null) {
        val first = from ?: tape.songs.firstOrNull() ?: return
        spotify.lists[tape.uri] = tape.songs
        start(
            Track(
                id = PICK_ID + first.uri, title = first.title, artist = first.artist, album = first.album, duration = first.duration,
                source = MusicSourceKind.SPOTIFY, remoteArtworkUrl = first.artworkUrl, fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
            ), tape.uri, from?.uri
        )
        updateGlowSettings {
            it.copy(tapeId = tape.id, deckBeforeTape = if (it.coverDeckStyle == CoverDeckStyle.CASSETTE) it.deckBeforeTape else it.coverDeckStyle, coverDeckStyle = CoverDeckStyle.CASSETTE)
        }
    }

    /** Takes the mixtape out. The player from before returns, unless another one was chosen meanwhile. */
    private fun eject() = updateGlowSettings {
        it.copy(tapeId = "", deckBeforeTape = null, coverDeckStyle = if (it.coverDeckStyle == CoverDeckStyle.CASSETTE) it.deckBeforeTape ?: it.coverDeckStyle else it.coverDeckStyle)
    }

    fun showStats(show: Boolean) = _uiState.update { it.copy(showStats = show) }

    fun setNightClock(on: Boolean) {
        if (_uiState.value.nightClock == on) return
        _uiState.update { it.copy(nightClock = on) }
        placeLights()
    }

    /** Plays something from the user's Spotify library, over whatever is on. */
    fun playFromLibrary(collection: String, track: String? = null, shuffle: Boolean = false) {
        val library = spotify.state.value
        val song = track?.let { t -> library.tracks[collection]?.firstOrNull { it.uri == t } }
        val from = library.find(collection)
        start(
            Track(
                id = PICK_ID + (track ?: collection), title = song?.title ?: from?.title ?: "Liked Songs", artist = song?.artist ?: from?.subtitle.orEmpty(),
                album = song?.album.orEmpty(), duration = song?.duration ?: 0.0, source = MusicSourceKind.SPOTIFY,
                remoteArtworkUrl = song?.artworkUrl ?: from?.artworkUrl, fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
            ), collection, track, shuffle
        )
    }

    /** Shows [stand] at once, resting; it starts moving when Spotify really plays. */
    private fun start(stand: Track, collection: String, track: String? = null, shuffle: Boolean = false) {
        asked++
        standInArt = false
        if (_uiState.value.activeSource == MusicSourceKind.LOCAL_FILES) localPlayer.stop()
        if (_uiState.value.glowSettings.tapeId.isNotEmpty()) eject()
        waitingPast = lastExternalTrackKey.takeIf { it.isNotEmpty() } ?: waitingPast
        waitingFrom = clockNow()
        waitingUntilMs = SystemClock.elapsedRealtime() + 40_000L // Spotify's answer normally ends the wait long before this
        lastExternalTrackKey = ""
        setClock(0.0, 0f)
        _uiState.update {
            it.copy(
                picked = null, showShelf = false, activeSource = MusicSourceKind.SPOTIFY, activeAppDisplayName = "Spotify",
                tracks = listOf(stand) + it.tracks.filterNot { t -> t.id.startsWith(PICK_ID) }, currentIndex = 0, isPlaying = false,
                currentTime = 0.0, duration = stand.duration, currentLyrics = emptyList(), currentArtistProfile = null, currentArtwork = AuraImageCache.peek(stand.remoteArtworkUrl),
                isFetchingLyrics = true, externalQueue = emptyList()
            )
        }
        scope.launch {
            val art = stand.remoteArtworkUrl?.let { AuraImageCache.load(context, it) } ?: return@launch
            if (_uiState.value.currentTrack?.id != stand.id) return@launch
            _uiState.update { it.copy(currentArtwork = art) }
            takeColors(art, stand.fallbackColors)
        }
        spotify.play(collection, track, shuffle) { started ->
            // Either way the wait is over: the new song shows, or the old one comes back with a word about why
            waitingPast = null
            if (!started) _uiState.update { it.copy(isFetchingLyrics = false) }
            if (!started) say(spotify.state.value.error ?: "Spotify didn't start the music. Open Spotify once, then pick it again.")
            AuraMediaListenerService.instance?.refreshSessions()
        }
        placeLights()
        syncEdgeLightState()
    }

    // MARK: - Where the edge lights are

    private var halfFolded = false
    private var laptop = false
    private var leftLitAt = -10_000L

    /** Aura is on the screen. */
    val isInFront get() = front.value
    /** Aura was left a moment ago, with the lights all around. */
    val justLeftLit get() = SystemClock.elapsedRealtime() - leftLitAt < 1_000L

    /** Aura's player is being looked at, so nothing that was heard earlier may keep the lights out. */
    private fun lightUp() {
        if (front.value) _uiState.update { it.copy(isScreenOff = false, isAppMinimized = false) }
        placeLights()
        syncEdgeLightState()
        edgeLightState.wake()
    }

    init { placeLights() } // woken in the background, the lights start where they belong there

    fun setInFront(front: Boolean) {
        if (!front && this.front.value && edgeLightState.shouldGlow() && edgeLightState.place == EdgeLightStateBox.FULL) leftLitAt = SystemClock.elapsedRealtime()
        this.front.value = front
        spotify.stayConnected(front)
        edgeLightState.calm = !front
        edgeLightState.isLaptop = laptop && front // over other apps it is a screen like any other
        if (front) {
            AuraOverlayService.forgive()
            // Aura is being looked at, so the screen is on, whatever was heard about it last
            _uiState.update { it.copy(isScreenOff = false, volume = readSystemVolume(), currentTime = if (it.isPlaying && it.activeSource != MusicSourceKind.LOCAL_FILES) clockNow().coerceIn(0.0, it.duration) else it.currentTime) }
        } else _uiState.update { it.copy(isCurrentlyUnfolded = overlays.isOpen()) }
        placeLights()
        syncEdgeLightState()
    }

    /** The notifications were pulled over Aura, or put away again. */
    fun setFocused(focused: Boolean) { edgeLightState.calm = !focused || !front.value }

    fun setHalfFolded(half: Boolean, laptop: Boolean) {
        halfFolded = half
        if (!laptop) setNightClock(false)
        this.laptop = laptop
        edgeLightState.isLaptop = laptop && front.value
        placeLights()
    }

    /** Dark over the shelf, all around the player, and only along the bottom once you leave Aura. */
    private fun placeLights() {
        val s = _uiState.value
        val next = when {
            front.value -> if ((s.showShelf && !halfFolded) || s.nightClock) EdgeLightStateBox.HIDDEN else EdgeLightStateBox.FULL
            !s.glowSettings.showAcrossAllApps -> edgeLightState.place
            s.glowSettings.outsideBottomOnly -> EdgeLightStateBox.BOTTOM
            else -> EdgeLightStateBox.FULL
        }
        if (edgeLightState.place == next) return
        edgeLightState.place = next
        syncOverlays()
    }

    fun closeSettings() = _uiState.update { it.copy(showSettingsSheet = false, selectedSettingsCategory = null) }

    fun selectSettingsCategory(category: SettingsCategory?) = _uiState.update { it.copy(selectedSettingsCategory = category) }

    fun minimizeWholeApp() {
        _uiState.update { it.copy(isAppMinimized = true) }
        syncEdgeLightState()
    }

    fun restoreFromMinimized() {
        if (!_uiState.value.isAppMinimized) return
        _uiState.update { it.copy(isAppMinimized = false) }
        syncEdgeLightState()
    }

    // MARK: - GlowSettings, Colors & Wallpapers

    fun updateGlowSettings(transform: (GlowSettings) -> GlowSettings) {
        val old = _uiState.value.glowSettings
        val updated = transform(old)
        if (updated == old) return
        saveSettings(updated)

        var newPalette = _uiState.value.albumPalette
        if (old.albumColorMood != updated.albumColorMood) {
            _uiState.value.currentArtwork?.let { art ->
                newPalette = PaletteExtractor.extract(art, updated.albumColorMood, _uiState.value.currentTrack?.fallbackColors ?: RGBColor.defaultPalette)
            }
        }
        haptics.strength = updated.hapticStrength.scale
        _uiState.update { it.copy(glowSettings = updated, albumPalette = newPalette) }
        if (old.outsideBottomOnly != updated.outsideBottomOnly || old.showAcrossAllApps != updated.showAcrossAllApps) placeLights()
        syncEdgeLightState()
    }

    fun shuffleRandomGlowColors() {
        updateGlowSettings {
            it.copy(
                colorMode = GlowColorMode.RANDOM,
                randomColors = GlowSettings.generateHarmoniousRandomPalette()
            )
        }
    }

    fun applyGlowPreset(preset: GlowColorPreset) {
        updateGlowSettings {
            it.copy(colorMode = GlowColorMode.CUSTOM, customColors = preset.colors)
        }
    }

    /** Saves four colors as a named mix (replacing one with the same id) and starts using it. */
    fun saveMix(mix: ColorMix) = updateGlowSettings {
        it.copy(
            savedMixes = if (it.savedMixes.any { m -> m.id == mix.id }) it.savedMixes.map { m -> if (m.id == mix.id) mix else m } else it.savedMixes + mix,
            colorMode = GlowColorMode.CUSTOM,
            customColors = mix.colors
        )
    }

    fun deleteMix(id: String) = updateGlowSettings { it.copy(savedMixes = it.savedMixes.filterNot { m -> m.id == id }) }

    fun toggleFavoriteWallpaper(id: String) = updateGlowSettings {
        it.copy(favoriteWallpapers = if (id in it.favoriteWallpapers) it.favoriteWallpapers - id else it.favoriteWallpapers + id)
    }

    fun selectCuratedWallpaper(wallpaper: CuratedWallpaper) {
        updateGlowSettings {
            it.copy(
                selectedCuratedWallpaperId = wallpaper.id,
                backgroundMode = StageBackgroundMode.CURATED_WALLPAPER
            )
        }
    }

    fun setCustomWallpaperUri(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        updateGlowSettings {
            it.copy(customWallpaperUri = uri.toString(), backgroundMode = StageBackgroundMode.CUSTOM_IMAGE)
        }
    }

    fun testBatteryNotification() {
        val s = _uiState.value
        batteryMonitor.sendLowBatteryNotification(s.batteryStatus.percentage, s.glowSettings.lowBatteryThreshold)
    }

    // MARK: - Permissions & System Overlay Service Sync

    fun refreshPermissions() {
        val canOverlay = Settings.canDrawOverlays(context)
        val notifEnabled = isNotificationListenerEnabled()
        val hasAudio = beatEngine.hasPermission()
        _uiState.update {
            it.copy(
                canDrawOverlays = canOverlay,
                isNotificationAccessEnabled = notifEnabled,
                hasAudioPermission = hasAudio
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
        syncOverlays()
    }

    fun setOverlayServiceRunning(running: Boolean) {
        _uiState.update { it.copy(overlayServiceRunning = running) }
    }

    internal fun wantsOverlayService(): Boolean {
        val s = _uiState.value
        val gs = s.glowSettings
        return Settings.canDrawOverlays(context) && !s.isAppMinimized && ((gs.isEnabled && !s.lightsRestingForBattery && gs.showAcrossAllApps) || gs.showFloatingLyricsBar)
    }

    /** The layers first: with one of them on screen, Android also lets the service start from the background. */
    private fun syncOverlays() {
        overlays.sync()
        AuraOverlayService.follow(context, wantsOverlayService())
    }

    /** From the phone itself. While Aura is on the screen, Aura knows better which one it is on. */
    fun screenChanged(open: Boolean) { if (!front.value) updateFoldUnfoldedState(open) }

    fun updateFoldUnfoldedState(unfolded: Boolean) {
        if (_uiState.value.isCurrentlyUnfolded == unfolded) return
        _uiState.update { it.copy(isCurrentlyUnfolded = unfolded) }
        syncEdgeLightState()
    }

    fun triggerControlHaptic() {
        haptics.mechanicalClick(_uiState.value.glowSettings.hapticControls)
    }

    // MARK: - Spotify (uses the Spotify app you're already signed in to; no login or API key)

    fun isAppInstalled(packageName: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess

    private var resumeSpotifyWhenAllowed = false

    /** One button that does whatever is still missing: install, allow access, or play. */
    fun connectSpotify() {
        val pkg = AuraMediaListenerService.SPOTIFY_PACKAGE
        when {
            !isAppInstalled(pkg) -> openFirst(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")),
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
            )
            !isNotificationListenerEnabled() -> {
                resumeSpotifyWhenAllowed = true
                openMusicAccessSettings()
            }
            else -> startSpotifyPlayback()
        }
    }

    /** Opens Aura's own switch directly instead of the long list of every app. */
    fun openMusicAccessSettings() = openFirst(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(context, AuraMediaListenerService::class.java).flattenToString()
        ),
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    )

    fun openAppInfo() = openFirst(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    )

    private fun openFirst(vararg intents: Intent) {
        for (i in intents) {
            if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }

    private fun startSpotifyPlayback() {
        val pkg = AuraMediaListenerService.SPOTIFY_PACKAGE
        scope.launch {
            // Spotify is asked to go on in the background, so you stay in Aura
            val button = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg)
            if (!spotify.resume()) context.packageManager.queryBroadcastReceivers(button, 0).firstOrNull()?.activityInfo?.let { info ->
                for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                    runCatching {
                        context.sendBroadcast(
                            Intent(Intent.ACTION_MEDIA_BUTTON)
                                .setComponent(ComponentName(info.packageName, info.name))
                                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY))
                        )
                    }
                }
            }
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

    fun launchMusicApp(packageName: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        }
    }

    fun syncEdgeLightState() {
        val s = _uiState.value
        val gs = s.glowSettings
        val eco = gs.ecoModeOnBattery && s.batteryStatus.isOnBattery
        beatEngine.updateDSPSettings(gs.kickSensitivity, eco)

        val pausedForLock = gs.pauseLightsWhenScreenOff && s.isScreenOff
        // NEVER show edge lighting on the closed cover screen! Only when unfolded!
        edgeLightState.isEnabled = gs.isEnabled && !s.lightsRestingForBattery && s.isCurrentlyUnfolded && !s.isAppMinimized && !pausedForLock
        edgeLightState.onlyGlowWhilePlaying = gs.onlyGlowWhilePlaying
        edgeLightState.ecoModeActive = eco
        val colors = s.activeGlowColors
        edgeLightState.targetColors = Array(4) { idx ->
            colors.getOrElse(idx) { RGBColor.defaultPalette[idx] }.floatArray
        }
        edgeLightState.intensity = gs.intensity.toFloat()
        edgeLightState.thickness = gs.thickness.toFloat()
        edgeLightState.softness = gs.softness.toFloat()
        edgeLightState.speed = gs.speed.toFloat()
        edgeLightState.direction = if (gs.reverseDirection) -1f else 1f
        edgeLightState.style = gs.motionStyle.shaderIndex
        edgeLightState.edgeMask = gs.edgeMask.maskIndex
        edgeLightState.cornerRadiusDp = gs.unfoldedCornerRadius.toFloat()
        edgeLightState.audioReactive = gs.audioReactive
        edgeLightState.isPlaying = s.isPlaying

        syncOverlays()
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val comp = ComponentName(context, AuraMediaListenerService::class.java).flattenToString()
        return flat.contains(comp) || flat.contains(context.packageName)
    }

    private fun saveSettings(settings: GlowSettings) {
        runCatching {
            prefs.edit().putString("glow_settings_v3", json.encodeToString(settings)).apply()
        }
    }

    private fun loadSavedSettings(): GlowSettings {
        val raw = prefs.getString("glow_settings_v3", null) ?: return GlowSettings()
        return runCatching { json.decodeFromString<GlowSettings>(raw) }.getOrElse { e ->
            TroubleLog.note(e)
            prefs.edit().putString("glow_settings_unreadable", raw).apply() // kept: the next change writes over the other
            GlowSettings()
        }
    }
}
