package com.aura.foldmusic.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
enum class GlowColorMode(val title: String) {
    ALBUM_ART("Album Art"),
    RANDOM("Random"),
    CUSTOM("Chosen Colors")
}

/** The names in quotes are what older versions saved, so whoever had one of those gets the closest new one. */
@Serializable
enum class GlowMotionStyle(val shaderIndex: Int, val title: String, val note: String) {
    @SerialName("ORBITING_AURORA") ORBITING_AURORA(0, "Orbiting Aurora", "Bright waves circling the screen"),
    @SerialName("PRISM_PULSE") BEAT_PULSE(2, "Beat Pulse", "The whole edge jumps with every beat"),
    @SerialName("AURORA_CURTAINS") AURORA(10, "Aurora", "Curtains of light drifting along the edge"),
    @SerialName("HEARTBEAT") HEARTBEAT(11, "Heartbeat", "Swells with the beat and sends a wave inwards"),
    @SerialName("VELVET_HALO") HALO(3, "Halo", "One calm, even glow that breathes"),
    @SerialName("LIQUID_PLASMA") LIQUID(7, "Liquid", "Thick light that flows like honey"),
    @SerialName("NEON_DASH_WAVE") RIBBONS(5, "Ribbons", "Thin threads weaving through each other"),
    @SerialName("CHASING_COMETS") COMETS(1, "Comets", "Three lights chasing each other around"),
    @SerialName("BREATHING_CORNERS") RIPPLE(6, "Ripple", "Each beat runs from the bottom up both sides"),
    @SerialName("DUAL_HORIZON") SOUND_WAVE(8, "Sound wave", "The music as one smooth line"),
    @SerialName("EDGE_EQUALIZER_BARS") EQUALIZER(4, "Equalizer", "Round bars that rise with the music"),
    @SerialName("STARLIGHT_TWINKLE") SPARKLE(9, "Sparkle", "Small glints over a quiet glow")
}

@Serializable
enum class GlowEdgeMask(val maskIndex: Int, val title: String) {
    ALL_FOUR(0, "All 4 Edges"),
    TOP_BOTTOM(1, "Top & Bottom"),
    LEFT_RIGHT(2, "Left & Right"),
    BOTTOM_ONLY(3, "Bottom Bar")
}

@Serializable
enum class StageBackgroundMode(val title: String) {
    ALBUM_ART_MOTION("Album Art"),
    CURATED_WALLPAPER("Gallery Wallpaper"),
    MOTION_WALLPAPER("Motion GPU"),
    CUSTOM_IMAGE("Custom Photo")
}

@Serializable
enum class MotionWallpaperPreset(val presetIndex: Int, val title: String) {
    MIDNIGHT_AURORA(0, "Midnight Aurora"),
    OCEAN_BIOLUME(1, "Ocean Biolume"),
    LIQUID_SILK(2, "Liquid Silk"),
    SOLAR_EMBER(3, "Solar Ember"),
    VELVET_PRISM(4, "Velvet Prism"),
    MONOCHROME_SILK(5, "Noir Silver"),
    SAKURA_BLOOM(6, "Sakura Bloom"),
    ARCTIC_STARLIGHT(7, "Arctic Frost"),
    LAVA_GLASS(8, "Lava Glass"),
    DEEP_RIPPLES(9, "Ripples"),
    PAPER_LIGHT(10, "Paper Light"),
    CITY_BOKEH(11, "City Bokeh"),
    GALAXY(12, "Galaxy"),
    NEON_GRID(13, "Neon Grid"),
    INK_DROP(14, "Ink Drop"),
    SOAP_BUBBLES(15, "Soap Bubbles"),
    LIGHT_TUNNEL(16, "Light Tunnel"),
    CONTOUR_MAP(17, "Contour Map"),
    FIREFLIES(18, "Firefly Field"),
    SOUND_RIDGES(19, "Sound Ridges"),
    KALEIDOSCOPE(20, "Kaleidoscope"),
    SNOWY_PINES(21, "Snowy Pines"),
    AGATE(22, "Agate"),
    DOT_WAVE(23, "Dot Wave");

    /** Things floating in the picture, that can be fewer or gone. */
    val hasPieces: Boolean
        get() = this in setOf(MIDNIGHT_AURORA, OCEAN_BIOLUME, SOLAR_EMBER, SAKURA_BLOOM, CITY_BOKEH, GALAXY, SOAP_BUBBLES, FIREFLIES, SNOWY_PINES)

    val previewColors: List<RGBColor>
        get() = when (this) {
            MIDNIGHT_AURORA -> listOf(RGBColor.fromHex(0x0EA5E9), RGBColor.fromHex(0x10B981), RGBColor.fromHex(0x6366F1), RGBColor.fromHex(0x0B1026))
            OCEAN_BIOLUME -> listOf(RGBColor.fromHex(0x0284C7), RGBColor.fromHex(0x38BDF8), RGBColor.fromHex(0x1D4ED8), RGBColor.fromHex(0x051129))
            LIQUID_SILK -> listOf(RGBColor.fromHex(0xEC4899), RGBColor.fromHex(0x8B5CF6), RGBColor.fromHex(0x38BDF8), RGBColor.fromHex(0x1E1038))
            SOLAR_EMBER -> listOf(RGBColor.fromHex(0xF97316), RGBColor.fromHex(0xEF4444), RGBColor.fromHex(0xFACC15), RGBColor.fromHex(0x260F0D))
            VELVET_PRISM -> listOf(RGBColor.fromHex(0xA855F7), RGBColor.fromHex(0x22D3EE), RGBColor.fromHex(0xF43F5E), RGBColor.fromHex(0x130D24))
            MONOCHROME_SILK -> listOf(RGBColor.fromHex(0xE5E7EB), RGBColor.fromHex(0x9CA3AF), RGBColor.fromHex(0x4B5563), RGBColor.fromHex(0x111827))
            SAKURA_BLOOM -> listOf(RGBColor.fromHex(0xFBCFE8), RGBColor.fromHex(0xF472B6), RGBColor.fromHex(0xC084FC), RGBColor.fromHex(0x3B0764))
            ARCTIC_STARLIGHT -> listOf(RGBColor.fromHex(0xF0F9FF), RGBColor.fromHex(0x7DD3FC), RGBColor.fromHex(0xA5B4FC), RGBColor.fromHex(0x0F172A))
            LAVA_GLASS -> listOf(RGBColor.fromHex(0xFF5A36), RGBColor.fromHex(0xFFB23E), RGBColor.fromHex(0xC21E56), RGBColor.fromHex(0x1A0708))
            DEEP_RIPPLES -> listOf(RGBColor.fromHex(0x1FB6A6), RGBColor.fromHex(0x7FE3C4), RGBColor.fromHex(0x0F6E8C), RGBColor.fromHex(0x03161C))
            PAPER_LIGHT -> listOf(RGBColor.fromHex(0xF2C9A1), RGBColor.fromHex(0xE88F6B), RGBColor.fromHex(0x8FB3B0), RGBColor.fromHex(0x2A2320))
            CITY_BOKEH -> listOf(RGBColor.fromHex(0xFFC45C), RGBColor.fromHex(0xFF6F59), RGBColor.fromHex(0x5CC8FF), RGBColor.fromHex(0x0B0E1A))
            GALAXY -> listOf(RGBColor.fromHex(0xA78BFA), RGBColor.fromHex(0xFFB86B), RGBColor.fromHex(0x3B82F6), RGBColor.fromHex(0x0A0820))
            NEON_GRID -> listOf(RGBColor.fromHex(0xFF3D9A), RGBColor.fromHex(0x2DE2FF), RGBColor.fromHex(0x7A3CFF), RGBColor.fromHex(0x0D0524))
            INK_DROP -> listOf(RGBColor.fromHex(0x3A6BFF), RGBColor.fromHex(0xFF7AB8), RGBColor.fromHex(0x14C8C0), RGBColor.fromHex(0x070B1F))
            SOAP_BUBBLES -> listOf(RGBColor.fromHex(0x7CE7FF), RGBColor.fromHex(0xFF9BD6), RGBColor.fromHex(0xFFE08A), RGBColor.fromHex(0x14203F))
            LIGHT_TUNNEL -> listOf(RGBColor.fromHex(0xFF7A3D), RGBColor.fromHex(0xFFD166), RGBColor.fromHex(0xE0347A), RGBColor.fromHex(0x14060F))
            CONTOUR_MAP -> listOf(RGBColor.fromHex(0x4ADE80), RGBColor.fromHex(0xFDE68A), RGBColor.fromHex(0x0EA5A4), RGBColor.fromHex(0x04161A))
            FIREFLIES -> listOf(RGBColor.fromHex(0xFFE066), RGBColor.fromHex(0xFF9F5A), RGBColor.fromHex(0x2F6F8F), RGBColor.fromHex(0x07131F))
            SOUND_RIDGES -> listOf(RGBColor.fromHex(0xFFFFFF), RGBColor.fromHex(0x7DD3FC), RGBColor.fromHex(0xF472B6), RGBColor.fromHex(0x08080C))
            KALEIDOSCOPE -> listOf(RGBColor.fromHex(0xFF5C8A), RGBColor.fromHex(0xFFC24B), RGBColor.fromHex(0x3FA7FF), RGBColor.fromHex(0x160A2B))
            SNOWY_PINES -> listOf(RGBColor.fromHex(0xDCEBFF), RGBColor.fromHex(0x9DB8E8), RGBColor.fromHex(0x5B7DB8), RGBColor.fromHex(0x0F1B38))
            AGATE -> listOf(RGBColor.fromHex(0x1F9E8F), RGBColor.fromHex(0xF3D9A4), RGBColor.fromHex(0x14606E), RGBColor.fromHex(0x08222B))
            DOT_WAVE -> listOf(RGBColor.fromHex(0xFF6B4A), RGBColor.fromHex(0xFFD23F), RGBColor.fromHex(0x5B5BFF), RGBColor.fromHex(0x0C0A1E))
        }
}

/** How much floats around in the moving wallpapers that have petals, snow, embers and such. */
@Serializable
enum class WallpaperPieces(val title: String, val amount: Float) {
    NONE("None", 0f),
    FEW("A few", 0.4f),
    MANY("Many", 1f)
}

@Serializable
enum class StageClockStyle(val title: String) {
    PILL("Glass Pill"),
    EDITORIAL("Editorial"),
    HIDDEN("Hidden")
}

/** What the lights listen to. Each choice moves in its own way. Those there were before 4.0 are now part of Beat. */
@Serializable
enum class BeatReactivityMode(val title: String, val note: String) {
    @SerialName("DRUM_KICKS") BEAT("Beat", "Listens to the drums. The whole edge flashes on every beat."),
    @SerialName("SMOOTH_BASS") BASS("Bass", "Listens to the deep notes. The light swells slowly up from the bottom."),
    @SerialName("VOICE") VOICE("Voice", "Listens to the singing and the tune. The light climbs with high notes and sinks with low ones."),
    @SerialName("ACCENTS") ACCENTS("Accents", "Listens for words and notes that stand out. Each one lights the edge and moves the color on."),
    @SerialName("NOTHING") NOTHING("Nothing", "Keeps its own calm pace, whatever is playing.")
}

/** Where the edge lights go while another app is in front. */
@Serializable
enum class OverApps(val title: String) { OFF("Off"), BOTTOM("Bottom edge"), ALL("All around") }

/** On which screens Aura keeps the phone from going dark while music plays. */
@Serializable
enum class AlwaysOn(val title: String) { OFF("Off"), INNER("Inner screen"), BOTH("Both screens") }

enum class StageRightPanel(val label: String) {
    LYRICS("Lyrics"),
    QUEUE("Up Next"),
    MUSIC("Music"),
    SEARCH("Search")
}

@Serializable
enum class CoverDeckStyle(val title: String) {
    VINYL("Record player"),
    IPOD("iPod"),
    CASSETTE("Tape player"),
    /** The player of the inner screen, made small. */
    MINI("Mini player")
}

/** The pages of Settings. Those [within] another one are opened from there and don't stand on the first page. */
enum class SettingsCategory(val title: String, val within: SettingsCategory? = null) {
    INNER_SCREEN("Inner screen"),
    OUTER_SCREEN("Outer screen"),
    TENT("Tent mode"),
    MUSIC("Spotify and music"),
    EDGE_LIGHTING("Edge lighting"),
    LYRICS("Lyrics"),
    SOUND("Sounds and vibration"),
    BATTERY("Battery"),
    PERMISSIONS("Permissions"),
    ABOUT("About Aura"),
    INNER_RECORD("Record player", INNER_SCREEN),
    INNER_ITUNES("iTunes", INNER_SCREEN),
    INNER_TAPE("Boombox", INNER_SCREEN),
    INNER_PLAYER("Big player", INNER_SCREEN),
    OUTER_RECORD("Record player", OUTER_SCREEN),
    OUTER_IPOD("iPod", OUTER_SCREEN),
    OUTER_TAPE("Tape player", OUTER_SCREEN),
    OUTER_MINI("Mini player", OUTER_SCREEN),
    WIDGETS("Widgets", OUTER_SCREEN),
    WALLPAPERS("Wallpaper", INNER_PLAYER),
    COLORS("Colors", EDGE_LIGHTING);

    /** What a screen of the phone shows; the others are about all of Aura. */
    val isScreen get() = this == INNER_SCREEN || this == OUTER_SCREEN || this == TENT
    val depth: Int get() = 1 + (within?.depth ?: 0)
    /** The one on the first page that leads here. */
    val top: SettingsCategory get() = within?.top ?: this
}

/** Every player has a page of its own in Settings, and holding the player opens it. */
val InnerScreen.page: SettingsCategory
    get() = when (this) {
        InnerScreen.RECORD -> SettingsCategory.INNER_RECORD
        InnerScreen.ITUNES -> SettingsCategory.INNER_ITUNES
        InnerScreen.TAPE -> SettingsCategory.INNER_TAPE
        InnerScreen.PLAYER -> SettingsCategory.INNER_PLAYER
    }

val CoverDeckStyle.page: SettingsCategory
    get() = when (this) {
        CoverDeckStyle.VINYL -> SettingsCategory.OUTER_RECORD
        CoverDeckStyle.IPOD -> SettingsCategory.OUTER_IPOD
        CoverDeckStyle.CASSETTE -> SettingsCategory.OUTER_TAPE
        CoverDeckStyle.MINI -> SettingsCategory.OUTER_MINI
    }

data class GlowColorPreset(
    val id: String,
    val name: String,
    val colors: List<RGBColor>
) {
    companion object {
        val allPresets: List<GlowColorPreset> = listOf(
            GlowColorPreset("mono_silver", "Monochrome Silver", listOf(
                RGBColor.fromHex(0xF3F4F6), RGBColor.fromHex(0x9CA3AF), RGBColor.fromHex(0xD1D5DB), RGBColor.fromHex(0x4B5563)
            )),
            GlowColorPreset("obsidian_pearl", "Obsidian Pearl", listOf(
                RGBColor.fromHex(0xE2E8F0), RGBColor.fromHex(0x64748B), RGBColor.fromHex(0x94A3B8), RGBColor.fromHex(0x334155)
            )),
            GlowColorPreset("aurora", "Cyber Aurora", listOf(
                RGBColor.fromHex(0x00F5D4), RGBColor.fromHex(0x00BBF9), RGBColor.fromHex(0x9B5DE5), RGBColor.fromHex(0xF15BB5)
            )),
            GlowColorPreset("sunset", "Sunset Ember", listOf(
                RGBColor.fromHex(0xFF6B35), RGBColor.fromHex(0xF72585), RGBColor.fromHex(0xFFB703), RGBColor.fromHex(0x7209B7)
            )),
            GlowColorPreset("ocean", "Ocean Biolume", listOf(
                RGBColor.fromHex(0x00D4FF), RGBColor.fromHex(0x2563EB), RGBColor.fromHex(0x67E8F9), RGBColor.fromHex(0x312E81)
            )),
            GlowColorPreset("sakura", "Sakura Mist", listOf(
                RGBColor.fromHex(0xFF8FAB), RGBColor.fromHex(0xC77DFF), RGBColor.fromHex(0xFFD6A5), RGBColor.fromHex(0xFF5D8F)
            )),
            GlowColorPreset("emerald", "Northern Emerald", listOf(
                RGBColor.fromHex(0x10B981), RGBColor.fromHex(0x06B6D4), RGBColor.fromHex(0x34D399), RGBColor.fromHex(0x6366F1)
            )),
            GlowColorPreset("ultraviolet", "Ultraviolet", listOf(
                RGBColor.fromHex(0xA855F7), RGBColor.fromHex(0xEC4899), RGBColor.fromHex(0x3B82F6), RGBColor.fromHex(0x22D3EE)
            )),
            GlowColorPreset("tungsten", "Warm Tungsten", listOf(
                RGBColor.fromHex(0xFEF3C7), RGBColor.fromHex(0xF59E0B), RGBColor.fromHex(0xFDE68A), RGBColor.fromHex(0xD97706)
            )),
            GlowColorPreset("rose_quartz", "Rose Quartz", listOf(
                RGBColor.fromHex(0xFCE7F3), RGBColor.fromHex(0xF472B6), RGBColor.fromHex(0xE879F9), RGBColor.fromHex(0xFB7185)
            )),
            GlowColorPreset("gold", "Liquid Gold", listOf(
                RGBColor.fromHex(0xFDE047), RGBColor.fromHex(0xFB923C), RGBColor.fromHex(0xF43F5E), RGBColor.fromHex(0xF59E0B)
            )),
            GlowColorPreset("ice", "Arctic Prism", listOf(
                RGBColor.fromHex(0xE0F2FE), RGBColor.fromHex(0x38BDF8), RGBColor.fromHex(0x818CF8), RGBColor.fromHex(0x2DD4BF)
            ))
        )
    }
}

/** How album covers are turned into colors. */
@Serializable
enum class AlbumColorMood(val title: String, val detail: String) {
    TRUE("True", "The colors you see on the cover"),
    VIVID("Vivid", "Brighter and richer"),
    SOFT("Soft", "Gentle pastels"),
    DEEP("Deep", "Dark and moody")
}

@Serializable
enum class HapticStrength(val title: String, val scale: Float) {
    LIGHT("Light", 0.55f),
    MEDIUM("Medium", 0.80f),
    STRONG("Strong", 1.0f)
}

@Serializable
enum class OpeningAnimation(val title: String) {
    EVERY_TIME("Every time"),
    FRESH_START("Fresh start only"),
    OFF("Off")
}

@Serializable
enum class ShelfTab(val title: String) { ALBUMS("Albums"), PLAYLISTS("Playlists"), TAPES("Mixtapes") }

/** The screens of the open phone: one that goes with each player of the outer screen. */
@Serializable
enum class InnerScreen(val title: String, val deck: CoverDeckStyle) {
    RECORD("Record player", CoverDeckStyle.VINYL),
    ITUNES("iTunes", CoverDeckStyle.IPOD),
    TAPE("Boombox", CoverDeckStyle.CASSETTE),
    PLAYER("Big player", CoverDeckStyle.MINI);

    /** The big player has the light chosen in Settings. These are devices of their time: their light goes with them, or stays off. */
    val hasOwnLight get() = this == RECORD || this == ITUNES || this == TAPE

    companion object {
        fun of(deck: CoverDeckStyle) = entries.first { it.deck == deck }
    }
}

/** How iTunes shows songs: as a list, with the cover of each album beside its songs, as covers in rows, or as covers to leaf through. */
@Serializable
enum class LibraryLayout { LIST, ARTWORK, GRID, FLOW }

/** What lies on the lower half when the phone stands like a laptop. */
@Serializable
enum class LaptopPlayer(val title: String) {
    RECORD("Record player"),
    TAPE("Tape"),
    PLAIN("Plain controls");

    val next get() = entries[(ordinal + 1) % entries.size]
}

/** A set of four colors the user made and saved. */
@Serializable
data class ColorMix(val id: String, val name: String, val colors: List<RGBColor>)

@Serializable
data class GlowSettings(
    // Screen-Edge Lights (10 AGSL GPU styles + deep customization)
    val isEnabled: Boolean = true,
    val colorMode: GlowColorMode = GlowColorMode.ALBUM_ART,
    val motionStyle: GlowMotionStyle = GlowMotionStyle.ORBITING_AURORA,
    val edgeMask: GlowEdgeMask = GlowEdgeMask.ALL_FOUR,
    val customColors: List<RGBColor> = GlowColorPreset.allPresets[2].colors,
    val randomColors: List<RGBColor> = GlowColorPreset.allPresets[7].colors,
    val autoShuffleRandomOnTrackChange: Boolean = true,
    val autoCycleRandomColors: Boolean = true,
    val intensity: Double = 0.85,
    val thickness: Double = 0.36,
    val feel: Double = 0.0, // 0 is Snappy, 1 is Smooth: how fast the lights rise and fade, and how soft they are
    val speed: Double = 0.65,
    val reverseDirection: Boolean = false,
    val beatReactivityMode: BeatReactivityMode = BeatReactivityMode.BEAT,
    val onlyGlowWhilePlaying: Boolean = false, // Defaults to visible so user sees edge glow immediately on Z Fold 8
    val overOtherApps: OverApps = OverApps.OFF, // So edge lights never appear over movies or other apps unless opted in!
    val ownLights: Set<InnerScreen> = emptySet(), // The inner screens whose own edge light is on: see EraLight
    val shelfShowsPlaylists: Boolean = false,  // How this was saved before there were mixtapes
    val shelfTab: ShelfTab? = null,            // What stands on the shelf of covers
    val innerDefault: InnerScreen? = null,     // What the open phone starts with; null goes with the player outside
    /** The iTunes window in graphite instead of silver. */
    val libraryDark: Boolean = false,
    val libraryLayout: LibraryLayout = LibraryLayout.ARTWORK,
    val libraryArt: Boolean = true,            // The cover of the song that is on, under the list of sources
    val libraryLyrics: Boolean = false,        // On Now Playing, in place of what comes next

    // Experience: Stage, Wallpapers & Lyrics
    val showLyrics: Boolean = true,
    val lyricDelay: Double = 0.0, // seconds added for every song, e.g. to make up for Bluetooth lag
    val backgroundMode: StageBackgroundMode = StageBackgroundMode.ALBUM_ART_MOTION,
    val selectedCuratedWallpaperId: String = "dark_obsidian",
    val motionWallpaper: MotionWallpaperPreset = MotionWallpaperPreset.MIDNIGHT_AURORA,
    val customWallpaperUri: String? = null,
    val wallpaperTintWithGlowColors: Boolean = true,
    val wallpaperStrength: Double = 0.8, // of the moving wallpapers
    val wallpaperPieces: WallpaperPieces = WallpaperPieces.FEW,
    val stageClockStyle: StageClockStyle = StageClockStyle.PILL,

    // Battery & Efficiency
    val ecoModeOnBattery: Boolean = true,
    val lowBatteryAlertEnabled: Boolean = true,
    val lowBatteryThreshold: Int = 20,
    val autoSleepOnLowBattery: Boolean = false,

    // Outer Screen Players & Haptics (edge lighting only on the mini player, and only when chosen)
    val coverDeckStyle: CoverDeckStyle = CoverDeckStyle.VINYL,
    val outerDefault: CoverDeckStyle? = null,  // What the closed phone starts with; null is the last one, or the one that goes with the inner screen
    val miniPanel: Boolean = false,            // The mini player shows its lyrics, queue or artist instead of the large cover
    val miniLights: Boolean = false,
    val miniBackground: StageBackgroundMode? = null, // Null follows the inner screen
    val miniWallpaper: MotionWallpaperPreset = MotionWallpaperPreset.MIDNIGHT_AURORA,
    val miniMoves: Boolean = true,             // Its background and cover move with the music
    val miniLightStyle: GlowMotionStyle? = null, // Null is the one of the inner screen
    val miniLightStrength: Double = 0.85,
    val hintShown: Boolean = false,            // How to open Settings and change players, told once
    val innerHintShown: Boolean = false,
    val ipodSkinId: String = "classic_silver",
    val ipodDarkScreen: Boolean = false,       // White on black
    val ipodOneColor: Boolean = false,         // The oldest iPods with the black-and-white screen they really had
    val turntableDesignId: String = "midnight",
    val recordStyleId: String = "black",
    val recordControlsId: String = "keys",
    // The widgets keep their own look; empty follows the outer screen
    val widgetNanoId: String = "",
    val widgetTapeId: String = "",
    val widgetTurntableId: String = "",
    val hapticControls: Boolean = true,
    val hapticStrength: HapticStrength = HapticStrength.STRONG,
    val cassetteDesignId: String = "chrome",
    val wheelClickSound: Boolean = true, // the little click a real iPod makes as the wheel turns
    val ipodBacklightSeconds: Int = 0,   // 0 = always on

    // The mixtape in the player, and which player was on before it
    val tapeId: String = "",
    val deckBeforeTape: CoverDeckStyle? = null,

    // Colors, wallpapers and opening
    val albumColorMood: AlbumColorMood = AlbumColorMood.TRUE,
    val savedMixes: List<ColorMix> = emptyList(),
    val favoriteWallpapers: List<String> = emptyList(), // CuratedWallpaper ids and MotionWallpaperPreset names
    val openingAnimation: OpeningAnimation = OpeningAnimation.EVERY_TIME,
    val hapticBeatFeedback: Boolean = false,

    // Over other apps: the lyrics bar
    val showFloatingLyricsBar: Boolean = false,
    val lyricsBarY: Int? = null,

    // Samsung Galaxy Z Fold 8 & Android-Native Ergonomics
    val flexModeEnabled: Boolean = true,
    val nightClockAlone: Boolean = true,     // Comes by itself at night when nobody touches the phone in tent mode
    val nightLight: Float = 0.35f,           // The soft light under the night clock
    val laptopPlayer: LaptopPlayer = LaptopPlayer.RECORD,
    val flexFlipped: Boolean = false,
    val stayOpenWhenClosed: Boolean = true,
    val alwaysOn: AlwaysOn = AlwaysOn.INNER,
    val oledBurnInShift: Boolean = true,
    val swipeArtToSkip: Boolean = true,
    val shakeToShuffleColors: Boolean = false
) {
    val shelf: ShelfTab get() = shelfTab ?: if (shelfShowsPlaylists) ShelfTab.PLAYLISTS else ShelfTab.ALBUMS

    /** With the background and the edge lights of the mini player in place of those of the inner screen. */
    fun onMini() = copy(
        isEnabled = miniLights,
        motionStyle = miniLightStyle ?: motionStyle,
        intensity = miniLightStrength,
        backgroundMode = miniBackground ?: backgroundMode,
        motionWallpaper = if (miniBackground == StageBackgroundMode.MOTION_WALLPAPER) miniWallpaper else motionWallpaper
    )

    companion object {
        fun generateHarmoniousRandomPalette(): List<RGBColor> = ColorLab.harmony(Random.nextFloat() * 360f)
    }
}
