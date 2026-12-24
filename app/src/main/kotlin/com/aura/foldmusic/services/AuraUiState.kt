package com.aura.foldmusic.services

import android.graphics.Bitmap
import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.models.Track
import kotlin.math.max

/** An album or playlist taken off the shelf, waiting for the phone to be closed or Play to be pressed. */
data class ShelfPick(val uri: String, val title: String, val subtitle: String, val artworkUrl: String?)

/** All that the screens show. */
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
    val canNotify: Boolean = false,
    /** The layer over other apps is up, so Aura doesn't draw a second light under it. */
    val lightsOverApps: Boolean = false,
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
