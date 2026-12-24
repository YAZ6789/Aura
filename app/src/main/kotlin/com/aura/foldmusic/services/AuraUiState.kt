package com.aura.foldmusic.services

import android.graphics.Bitmap
import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageRightPanel
import com.aura.foldmusic.models.Track
import kotlin.math.max

/** An album or playlist taken off the shelf, waiting for the phone to be closed or Play to be pressed. */
data class ShelfPick(val uri: String, val title: String, val subtitle: String, val artworkUrl: String?)

/** The lists the music browser of the mini and the big player starts with. */
enum class MusicShelf(val title: String) { PLAYLISTS("Playlists"), ARTISTS("Artists"), ALBUMS("Albums") }

/** What was opened in the music browser. */
sealed interface MusicPlace {
    /** Liked Songs, a playlist or an album. */
    data class Songs(val of: LibraryCollection) : MusicPlace
    /** An album known only by name, as players tell it. */
    data class Album(val title: String, val artist: String) : MusicPlace
    data class Artist(val name: String) : MusicPlace
}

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
    /** Whether the lyrics say when each word is sung. If not, Aura made up the times of the words. */
    val areWordsTimed: Boolean = false,
    val isFetchingLyrics: Boolean = false,
    /** The playlist or album that Aura put on last. What is playing may be from somewhere else by now. */
    val startedFrom: String = "",
    val lyricOffset: Double = 0.0,
    val batteryStatus: BatteryStatus = BatteryStatus.pluggedIn,
    val isAppMinimized: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showLibrary: Boolean = false,
    /** What the open phone shows. */
    val inner: InnerScreen = InnerScreen.PLAYER,
    /** The record is in its sleeve, and all the covers are out: only on the inner record player. */
    val showShelf: Boolean = false,
    /** False until it is known what the open phone starts with. */
    val innerIsOn: Boolean = false,
    /** The month you listened to, as a record sleeve. */
    val showStats: Boolean = false,
    /** The mixtape being made or changed. */
    val tapeOnDesk: Mixtape? = null,
    /** The dim clock on the half-folded phone. */
    val nightClock: Boolean = false,
    val picked: ShelfPick? = null,
    val selectedSettingsCategory: SettingsCategory? = null,
    val stageRightPanel: StageRightPanel = StageRightPanel.LYRICS,
    val musicShelf: MusicShelf = MusicShelf.PLAYLISTS,
    /** What was opened one after the other, for the music and for the search. */
    val musicPages: Map<StageRightPanel, List<MusicPlace>> = emptyMap(),
    val searchWords: String = "",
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

    /** The player outside. While the phone is open, that is already the one chosen to be there when it closes. */
    val deck: CoverDeckStyle
        get() = glowSettings.run { outerDefault?.takeIf { innerIsOn && tapeId.isEmpty() } ?: coverDeckStyle }

    /** The player inside. While the phone is closed, that is the one that comes on when it opens. */
    val innerPlayer: InnerScreen
        get() = if (innerIsOn) inner else glowSettings.innerDefault ?: InnerScreen.of(glowSettings.coverDeckStyle)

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
