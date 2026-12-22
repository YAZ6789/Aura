package com.aura.foldmusic.services

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.AudioOutputDevice
import com.aura.foldmusic.models.ColorMix
import com.aura.foldmusic.models.CuratedWallpaper
import com.aura.foldmusic.models.BeatReactivityMode
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowColorPreset
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.IslandAccessory
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.NotchIslandStage
import com.aura.foldmusic.models.PaletteExtractor
import com.aura.foldmusic.models.PlayerDisplayMode
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.models.WallpaperCatalog
import com.aura.foldmusic.overlay.AuraOverlayService
import com.aura.foldmusic.rendering.EdgeLightStateBox
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URL
import java.util.UUID
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.min
import kotlin.math.sin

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
    val albumPalette: List<RGBColor> = RGBColor.defaultPalette,
    /** False when only the words are known; then no line is highlighted. */
    val areLyricsTimed: Boolean = true,
    val isFetchingLyrics: Boolean = false,
    val lyricOffset: Double = 0.0,
    val spectrumBands: List<Float> = List(24) { 0.05f },
    val audioEnergy: Float = 0f,
    val bassEnergy: Float = 0f,
    val beatPulse: Float = 0f,
    val snareHit: Float = 0f,
    val estimatedBPM: Float = 120f,
    val isLiveBeatTapActive: Boolean = false,
    val batteryStatus: BatteryStatus = BatteryStatus.pluggedIn,
    val notchStage: NotchIslandStage = NotchIslandStage.PEEKING,
    val islandAccessory: IslandAccessory = IslandAccessory.NONE,
    val islandSwipeDirection: Int = 0,
    val trackTransitionToken: String = UUID.randomUUID().toString(),
    val isAppMinimized: Boolean = false,
    val floatingMode: PlayerDisplayMode = PlayerDisplayMode.EXPANDED,
    val showSettingsSheet: Boolean = false,
    val showLibrary: Boolean = false,
    val selectedSettingsCategory: SettingsCategory? = null,
    val showFullScreenStage: Boolean = true,
    val stageRightPanel: StageRightPanel = StageRightPanel.LYRICS,
    val outputDevices: List<AudioOutputDevice> = emptyList(),
    val glowSettings: GlowSettings = GlowSettings(),
    val canDrawOverlays: Boolean = false,
    val isNotificationAccessEnabled: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val overlayServiceRunning: Boolean = false,
    val isLyricsOfflineCached: Boolean = false,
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

    val activeOutputDeviceName: String
        get() = outputDevices.firstOrNull { it.isDefault }?.name ?: "Galaxy Z Fold Speakers"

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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("aura_fold_prefs_v1", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _uiState = MutableStateFlow(AuraUiState(glowSettings = loadSavedSettings()))
    val uiState: StateFlow<AuraUiState> = _uiState.asStateFlow()

    val edgeLightState = EdgeLightStateBox()
    val offlineVault = OfflineAuraVault(context)
    val spotify = SpotifyLibrary(context)
    val haptics = AuraHaptics(context).apply { strength = _uiState.value.glowSettings.hapticStrength.scale }

    private val artworkCache = LinkedHashMap<String, Bitmap>()
    private var lastHapticKickMs = 0L
    private var lastExternalTrackKey = ""
    private var isScrubbing = false

    // Where the song is: a known position, when we learned it, and how fast it is moving. The time shown is
    // always worked out from these, so it can't drift the way adding 0.1 s per tick did.
    private var clockAt = 0.0
    private var clockSetMs = 0L
    private var clockSpeed = 1f
    private var ignorePlayerUntilMs = 0L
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

    private val localPlayer = LocalAudioPlayer(context) {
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
            batteryMonitor.checkLowBatteryAlert(gs.lowBatteryAlertEnabled, gs.lowBatteryThreshold) {
                if (gs.autoSleepOnLowBattery) {
                    updateGlowSettings { it.copy(isEnabled = false) }
                }
            }
        }
    }

    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    _uiState.update { it.copy(isScreenOff = true) }
                    syncEdgeLightState()
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    _uiState.update { it.copy(isScreenOff = false) }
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
                vaultStats = offlineVault.getStats()
            )
        }
        refreshPermissions()
        refreshOutputDevices()
        syncEdgeLightState()
        startLoops()
    }

    private fun startLoops() {
        // 10Hz playback clock + rhythmic tempo pulse fallback when live Visualizer isn't active
        scope.launch {
            while (isActive) {
                delay(100)
                val s = _uiState.value
                if (s.activeSource == MusicSourceKind.LOCAL_FILES) {
                    if (!isScrubbing && s.isPlaying) {
                        val pos = localPlayer.currentTimeSeconds()
                        _uiState.update { it.copy(currentTime = pos) }
                        if (!beatEngine.isRunning) {
                            beatEngine.startIfNeeded(localPlayer.audioSessionId)
                        }
                        runFallbackPulseIfNeeded()
                    } else if (!s.isPlaying) {
                        decaySpectrum()
                    }
                } else if (s.isPlaying && s.hasActiveTrack) {
                    if (!isScrubbing) {
                        _uiState.update { it.copy(currentTime = clockNow().coerceIn(0.0, it.duration)) }
                    }
                    if (!beatEngine.isRunning) {
                        beatEngine.startIfNeeded(0)
                    }
                    runFallbackPulseIfNeeded()
                } else {
                    if (beatEngine.isRunning) beatEngine.stop()
                    decaySpectrum()
                }
            }
        }

        // Auto-cycle harmonious random colors every 10s when playing
        scope.launch {
            while (isActive) {
                delay(10_000)
                val s = _uiState.value
                if (s.glowSettings.colorMode == GlowColorMode.RANDOM &&
                    s.glowSettings.autoCycleRandomColors &&
                    s.glowSettings.isEnabled &&
                    s.isPlaying
                ) {
                    updateGlowSettings { it.copy(randomColors = GlowSettings.generateHarmoniousRandomPalette()) }
                }
            }
        }

        // 2.5s sync for system volume, active media sessions, and output devices
        scope.launch {
            while (isActive) {
                delay(2500)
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
            if (now - lastLiveTapMs > 1500L && _uiState.value.isLiveBeatTapActive) {
                _uiState.update { it.copy(isLiveBeatTapActive = false) }
            }
            return
        }

        lastLiveTapMs = now
        val s = _uiState.value
        val effectivePulse = when (s.glowSettings.beatReactivityMode) {
            BeatReactivityMode.DRUM_KICKS -> min(1f, snap.drumKick * 1.15f + snap.snareHit * 0.35f)
            BeatReactivityMode.SMOOTH_BASS -> min(1f, snap.bassEnergy * 0.85f + snap.drumKick * 0.35f)
            BeatReactivityMode.FULL_SPECTRUM -> min(1f, snap.drumKick * 0.75f + snap.snareHit * 0.55f + snap.overallEnergy * 0.5f)
        }

        edgeLightState.spectrumBands = snap.bands
        edgeLightState.audioEnergy = snap.overallEnergy
        edgeLightState.bassEnergy = snap.bassEnergy
        edgeLightState.midEnergy = snap.midEnergy
        edgeLightState.trebleEnergy = max(snap.trebleEnergy, snap.snareHit)
        edgeLightState.beatPulse = effectivePulse
        edgeLightState.beatPhase = snap.beatPhase

        val eco = s.glowSettings.ecoModeOnBattery && s.batteryStatus.isOnBattery
        val minInterval = if (eco) 83L else 55L
        if (now - lastUiSpectrumMs >= minInterval) {
            lastUiSpectrumMs = now
            if (s.glowSettings.hapticBeatFeedback && snap.drumKick > 0.62f && (now - lastHapticKickMs) > 260L) {
                lastHapticKickMs = now
                haptics.beatKickTick(true)
            }
            _uiState.update {
                it.copy(
                    isLiveBeatTapActive = true,
                    spectrumBands = snap.bands.toList(),
                    audioEnergy = snap.overallEnergy,
                    bassEnergy = snap.bassEnergy,
                    snareHit = snap.snareHit,
                    beatPulse = effectivePulse,
                    estimatedBPM = snap.estimatedBPM
                )
            }
        }
    }

    private fun runFallbackPulseIfNeeded() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLiveTapMs < 450L) return

        val bpm = 120f
        fallbackBeatPhase += 0.1f * (bpm / 60f)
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
        edgeLightState.bassEnergy = bass
        edgeLightState.midEnergy = 0.35f + kickEnv * 0.35f
        edgeLightState.trebleEnergy = 0.28f + (sin(t * 7.5) * 0.5 + 0.5).toFloat() * 0.35f
        edgeLightState.audioEnergy = energy
        edgeLightState.beatPulse = kickEnv
        edgeLightState.beatPhase = fallbackBeatPhase

        _uiState.update {
            it.copy(
                spectrumBands = bands.toList(),
                bassEnergy = bass,
                audioEnergy = energy,
                beatPulse = kickEnv,
                snareHit = (sin(t * 7.5) * 0.5 + 0.5).toFloat() * 0.4f
            )
        }
    }

    private fun decaySpectrum() {
        val s = _uiState.value
        if (s.audioEnergy > 0.01f || s.bassEnergy > 0.01f || s.beatPulse > 0.01f) {
            val newBands = s.spectrumBands.map { max(0.05f, it * 0.72f) }
            val newEnergy = if (s.audioEnergy < 0.02f) 0f else s.audioEnergy * 0.72f
            val newBass = if (s.bassEnergy < 0.02f) 0f else s.bassEnergy * 0.72f
            val newPulse = if (s.beatPulse < 0.02f) 0f else s.beatPulse * 0.70f
            val newSnare = if (s.snareHit < 0.02f) 0f else s.snareHit * 0.70f

            edgeLightState.audioEnergy = newEnergy
            edgeLightState.bassEnergy = newBass
            edgeLightState.beatPulse = newPulse
            edgeLightState.spectrumBands = newBands.toFloatArray()

            _uiState.update {
                it.copy(
                    spectrumBands = newBands,
                    audioEnergy = newEnergy,
                    bassEnergy = newBass,
                    beatPulse = newPulse,
                    snareHit = newSnare
                )
            }
        }
    }

    // MARK: - Live External System Media Sync

    fun applyExternalNowPlaying(info: ExternalNowPlaying) {
        scope.launch {
            if (_uiState.value.activeSource == MusicSourceKind.LOCAL_FILES && info.isPlaying) {
                localPlayer.stop()
            }
            val key = "${info.source.name}|${info.title}|${info.artist}|${info.album}"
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
                    fallbackColors = GlowSettings.generateHarmoniousRandomPalette()
                )
                val updatedTracks = buildList {
                    add(newTrack)
                    addAll(_uiState.value.tracks.filterNot {
                        it.title == newTrack.title && it.artist == newTrack.artist && it.source == newTrack.source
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
                        trackTransitionToken = UUID.randomUUID().toString(),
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
                if (_uiState.value.currentArtwork == null && info.artworkBitmap != null) {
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
                        activeAppDisplayName = if (!it.hasActiveTrack) "Waiting for Music" else it.activeAppDisplayName
                    )
                }
                syncEdgeLightState()
            }
        }
    }

    private fun setResolvedArtwork(bitmap: Bitmap, track: Track) {
        val key = "track:${track.id}"
        artworkCache[key] = bitmap
        if (artworkCache.size > 20) {
            artworkCache.entries.firstOrNull()?.let { artworkCache.remove(it.key) }
        }
        val palette = PaletteExtractor.extract(bitmap, _uiState.value.glowSettings.albumColorMood, track.fallbackColors)
        _uiState.update {
            it.copy(currentArtwork = bitmap, albumPalette = palette)
        }
        scope.launch {
            offlineVault.saveArtwork(track.title, track.artist, bitmap)
            _uiState.update { it.copy(vaultStats = offlineVault.getStats()) }
        }
        syncEdgeLightState()
    }

    private fun triggerSubtleBeatHaptic() = haptics.beatKickTick()

    private fun loadRemoteArtwork(urlStr: String, track: Track) {
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    if (urlStr.startsWith("content://")) {
                        context.contentResolver.openInputStream(Uri.parse(urlStr))?.use {
                            BitmapFactory.decodeStream(it)
                        }
                    } else {
                        URL(urlStr).openStream().use { BitmapFactory.decodeStream(it) }
                    }
                }.getOrNull()
            }
            if (bmp != null && _uiState.value.currentTrack?.id == track.id) {
                setResolvedArtwork(bmp, track)
            }
        }
    }

    private fun fetchOnlineMetadata(track: Track) {
        _uiState.update { it.copy(isFetchingLyrics = true, isLyricsOfflineCached = false) }
        scope.launch {
            // 1. Instant Offline Vault lookup first (works 100% in Airplane Mode / zero latency!)
            val offlineArt = if (_uiState.value.currentArtwork == null) {
                offlineVault.loadArtwork(track.title, track.artist)
            } else null
            if (offlineArt != null && _uiState.value.currentTrack?.id == track.id) {
                setResolvedArtwork(offlineArt, track)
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
                    currentArtistProfile = cachedProfile ?: it.currentArtistProfile,
                    isLyricsOfflineCached = saved != null
                )
            }

            // 2. Look online when nothing good is saved. Keep what we have unless the new find is better.
            if (saved == null || !saved.keep) {
                val found = LyricsService.fetchLyrics(track.title, track.artist, track.album, track.duration)
                val better = found != null && !found.isEmpty && (saved == null || found.timed || !saved.lyrics.timed)
                if (better) offlineVault.saveLyrics(track.title, track.artist, found)
                if (stillPlaying()) _uiState.update {
                    if (better) it.copy(isFetchingLyrics = false, currentLyrics = found.lines, areLyricsTimed = found.timed, isLyricsOfflineCached = true)
                    else it.copy(isFetchingLyrics = false)
                }
            }
            val profile = cachedProfile ?: LyricsService.fetchArtistProfile(track.artist)?.also { fetched ->
                offlineVault.saveArtistProfile(track.artist, fetched)
            }

            if (!stillPlaying()) return@launch
            _uiState.update { it.copy(currentArtistProfile = profile, vaultStats = offlineVault.getStats()) }
            if (_uiState.value.currentArtwork == null && profile?.heroArtworkUrl != null) {
                loadRemoteArtwork(profile.heroArtworkUrl, track)
            }
        }
    }

    fun importLocalLrcFile(uri: Uri) {
        val track = _uiState.value.currentTrack ?: return
        scope.launch {
            val parsed = offlineVault.importLocalLrcUri(uri, track.title, track.artist, track.duration)
            if (!parsed.isEmpty && _uiState.value.currentTrack?.id == track.id) {
                _uiState.update {
                    it.copy(
                        currentLyrics = parsed.lines,
                        areLyricsTimed = true,
                        isLyricsOfflineCached = true,
                        vaultStats = offlineVault.getStats()
                    )
                }
            }
        }
    }

    fun clearOfflineVault() {
        offlineVault.clearAll()
        _uiState.update { it.copy(vaultStats = offlineVault.getStats(), isLyricsOfflineCached = false) }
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

    fun nextTrack(fromIslandSwipe: Boolean = false) {
        if (fromIslandSwipe) triggerIslandSwipeAnimation(1)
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

    fun previousTrack(fromIslandSwipe: Boolean = false) {
        if (fromIslandSwipe) triggerIslandSwipeAnimation(-1)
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
    fun resetLyricSync() = adjustLyricOffset(-_uiState.value.lyricOffset)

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
                    localPlayer.extractMetadata(uri)
                }
            }
            imported.forEach { item ->
                if (item.artwork != null && item.track.artworkCacheKey != null) {
                    artworkCache[item.track.artworkCacheKey] = item.artwork
                }
            }
            val startIdx = _uiState.value.tracks.size
            _uiState.update {
                it.copy(
                    tracks = it.tracks + imported.map { x -> x.track },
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
            val t = _uiState.value.tracks[idx]
            AuraMediaListenerService.instance?.playFromSearch("${t.title} ${t.artist}")
        }
    }

    private fun selectLocalTrack(index: Int) {
        val track = _uiState.value.tracks.getOrNull(index) ?: return
        val dur = track.localUri?.let { localPlayer.loadAndPlay(it, autoplay = true) } ?: track.duration
        val cachedArt = track.artworkCacheKey?.let { artworkCache[it] }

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
                currentArtistProfile = null,
                trackTransitionToken = UUID.randomUUID().toString()
            )
        }
        if (cachedArt != null) {
            setResolvedArtwork(cachedArt, track)
        } else {
            _uiState.update { it.copy(currentArtwork = null, albumPalette = track.fallbackColors) }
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

    fun bitmapForKey(key: String?): Bitmap? = key?.let { artworkCache[it] }

    // MARK: - Audio Output Devices

    fun refreshOutputDevices() {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter {
                it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            .distinctBy { it.productName.toString() + it.type }

        val hasBluetooth = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }

        val mapped = devices.map { d ->
            val label = when (d.type) {
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Galaxy Z Fold Speakers"
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C / Wired Audio"
                else -> d.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio"
            }
            val isActive = if (hasBluetooth) {
                d.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || d.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            } else {
                d.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            }
            AudioOutputDevice(id = d.id, name = label, type = d.type, isDefault = isActive)
        }.ifEmpty {
            listOf(AudioOutputDevice(0, "Galaxy Z Fold Speakers", AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, true))
        }

        _uiState.update { it.copy(outputDevices = mapped) }
    }

    // MARK: - UI Navigation, Studio, Settings, Wallpapers & Dynamic Island

    fun setFloatingMode(mode: PlayerDisplayMode) {
        _uiState.update { it.copy(floatingMode = mode) }
    }

    fun openFullScreenStage(panel: StageRightPanel? = null) {
        _uiState.update {
            it.copy(
                isAppMinimized = false,
                showFullScreenStage = true,
                stageRightPanel = panel ?: it.stageRightPanel,
                notchStage = NotchIslandStage.HIDDEN,
                islandAccessory = IslandAccessory.NONE
            )
        }
        syncEdgeLightState()
    }

    fun closeFullScreenStage() {
        _uiState.update { it.copy(showFullScreenStage = false) }
        syncEdgeLightState()
    }

    fun setStageRightPanel(panel: StageRightPanel) {
        _uiState.update { it.copy(stageRightPanel = panel) }
    }

    fun openSettings(category: SettingsCategory? = null) {
        _uiState.update { it.copy(selectedSettingsCategory = category, showSettingsSheet = true) }
    }

    /** The iTunes-style Spotify library. */
    fun openLibrary() = _uiState.update { it.copy(showLibrary = true, showSettingsSheet = false) }
    fun closeLibrary() = _uiState.update { it.copy(showLibrary = false) }

    fun closeSettings() = _uiState.update { it.copy(showSettingsSheet = false, selectedSettingsCategory = null) }

    fun selectSettingsCategory(category: SettingsCategory?) = _uiState.update { it.copy(selectedSettingsCategory = category) }

    fun setNotchStage(stage: NotchIslandStage) {
        _uiState.update {
            it.copy(
                notchStage = stage,
                islandAccessory = if (stage != NotchIslandStage.EXPANDED) IslandAccessory.NONE else it.islandAccessory
            )
        }
    }

    fun toggleIslandAccessory(accessory: IslandAccessory) {
        if (accessory == IslandAccessory.AUDIO_OUTPUTS) refreshOutputDevices()
        _uiState.update {
            val next = if (it.notchStage != NotchIslandStage.EXPANDED) {
                accessory
            } else if (it.islandAccessory == accessory) {
                IslandAccessory.NONE
            } else {
                accessory
            }
            it.copy(notchStage = NotchIslandStage.EXPANDED, islandAccessory = next)
        }
    }

    fun triggerIslandSwipeAnimation(direction: Int) {
        _uiState.update { it.copy(islandSwipeDirection = direction) }
        scope.launch {
            delay(420)
            _uiState.update { it.copy(islandSwipeDirection = 0) }
        }
    }

    fun minimizeWholeApp() {
        _uiState.update { it.copy(isAppMinimized = true, showFullScreenStage = false) }
        syncEdgeLightState()
    }

    fun restoreFromMinimized() {
        _uiState.update { it.copy(isAppMinimized = false) }
        syncEdgeLightState()
    }

    // MARK: - GlowSettings, Colors & Wallpapers

    fun updateGlowSettings(transform: (GlowSettings) -> GlowSettings) {
        val old = _uiState.value.glowSettings
        val updated = transform(old)
        saveSettings(updated)

        var newPalette = _uiState.value.albumPalette
        if (old.albumColorMood != updated.albumColorMood) {
            _uiState.value.currentArtwork?.let { art ->
                newPalette = PaletteExtractor.extract(art, updated.albumColorMood, _uiState.value.currentTrack?.fallbackColors ?: RGBColor.defaultPalette)
            }
        }
        haptics.strength = updated.hapticStrength.scale
        _uiState.update { it.copy(glowSettings = updated, albumPalette = newPalette) }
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

    fun nextCuratedWallpaper() {
        val list = WallpaperCatalog.all
        val idx = list.indexOfFirst { it.id == _uiState.value.glowSettings.selectedCuratedWallpaperId }.coerceAtLeast(0)
        selectCuratedWallpaper(list[(idx + 1) % list.size])
    }

    fun previousCuratedWallpaper() {
        val list = WallpaperCatalog.all
        val idx = list.indexOfFirst { it.id == _uiState.value.glowSettings.selectedCuratedWallpaperId }.coerceAtLeast(0)
        selectCuratedWallpaper(list[(idx - 1 + list.size) % list.size])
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
        if (canOverlay && _uiState.value.glowSettings.showAcrossAllApps) {
            ensureOverlayServiceRunning()
        }
    }

    fun setOverlayServiceRunning(running: Boolean) {
        _uiState.update { it.copy(overlayServiceRunning = running) }
    }

    fun ensureOverlayServiceRunning() {
        if (!Settings.canDrawOverlays(context)) return
        val gs = _uiState.value.glowSettings
        val wantsAnyOverlay = (gs.isEnabled && gs.showAcrossAllApps) || gs.showFloatingLyricsBar
        val intent = Intent(context, AuraOverlayService::class.java)
        if (wantsAnyOverlay && !_uiState.value.isAppMinimized) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.stopService(intent)
        }
    }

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

    /** One button that does whatever is still missing: install, allow access, or start Spotify. */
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
            // Ask Spotify to resume in the background so you stay in Aura; open the app only if it doesn't answer.
            val button = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg)
            context.packageManager.queryBroadcastReceivers(button, 0).firstOrNull()?.activityInfo?.let { info ->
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
                if (listener?.hasSessionFor(pkg) == true) {
                    listener.refreshSessions()
                    return@launch
                }
            }
            launchMusicApp(pkg)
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
        edgeLightState.isEnabled = gs.isEnabled && s.isCurrentlyUnfolded && !s.isAppMinimized && !pausedForLock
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

        AuraOverlayService.instance?.syncOverlays()
        if (Settings.canDrawOverlays(context)) {
            ensureOverlayServiceRunning()
        }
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
        return runCatching { json.decodeFromString<GlowSettings>(raw) }.getOrDefault(GlowSettings())
    }
}
