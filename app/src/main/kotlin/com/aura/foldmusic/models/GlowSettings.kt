package com.aura.foldmusic.models

import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
enum class GlowColorMode(val title: String) {
    ALBUM_ART("Album Art"),
    RANDOM("Random"),
    CUSTOM("Chosen Colors")
}

@Serializable
enum class GlowMotionStyle(val shaderIndex: Int, val title: String) {
    ORBITING_AURORA(0, "Orbiting Aurora"),
    CHASING_COMETS(1, "Chasing Comets"),
    PRISM_PULSE(2, "Beat Pulse"),
    VELVET_HALO(3, "Velvet Halo"),
    EDGE_EQUALIZER_BARS(4, "Edge Spectrum"),
    NEON_DASH_WAVE(5, "Neon Dashes"),
    BREATHING_CORNERS(6, "Corner Spotlights"),
    LIQUID_PLASMA(7, "Liquid Plasma"),
    DUAL_HORIZON(8, "Dual Horizon"),
    STARLIGHT_TWINKLE(9, "Starlight Mist")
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
    ARCTIC_STARLIGHT(7, "Arctic Frost");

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
        }
}

@Serializable
enum class StageClockStyle(val title: String) {
    PILL("Glass Pill"),
    EDITORIAL("Editorial"),
    HIDDEN("Hidden")
}

@Serializable
enum class ArtworkCardStyle(val title: String) {
    FULL_BLEED("Full-Bleed Art"),
    SPINNING_VINYL("Spinning Vinyl")
}

@Serializable
enum class BeatReactivityMode(val title: String) {
    DRUM_KICKS("Drums & Bass Kicks"),
    SMOOTH_BASS("Smooth Bass Flow"),
    FULL_SPECTRUM("Full Frequency")
}

enum class PlayerDisplayMode {
    COMPACT,
    EXPANDED,
    FULL_SCREEN
}

enum class NotchIslandStage {
    HIDDEN,
    PEEKING,
    EXPANDED
}

enum class IslandAccessory {
    NONE,
    QUEUE,
    AUDIO_OUTPUTS,
    LIGHTS
}

enum class StageRightPanel(val label: String) {
    LYRICS("Lyrics"),
    QUEUE("Up Next"),
    ARTIST("Artist")
}

enum class StudioTab(val title: String) {
    COLORS("Colors & Lights"),
    WALLPAPERS("Wallpapers"),
    LYRICS("Lyrics & Stage")
}

@Serializable
enum class CoverDeckStyle(val title: String) {
    VINYL("Record Player"),
    IPOD("Classic iPod"),
    CASSETTE("Cassette Tape")
}

enum class SettingsCategory(val title: String, val subtitle: String) {
    EDGE_LIGHTING("Edge Lighting", "10 GPU effects, colors, wheel & beat sync"),
    WALLPAPERS("Wallpapers & Stage", "Album art, 8 motion GPU & 56 HD wallpapers"),
    COVER_DECKS("Cover Screen Decks", "Record player, Classic iPod, Cassette & haptics"),
    LYRICS_VAULT("Lyrics & Offline Vault", "Cached art & lyrics, import .LRC, local files"),
    FOLD_POWER("Fold, Sync & Power", "Music sync, Flex mode, battery guard & apps")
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
    val softness: Double = 0.55,
    val speed: Double = 0.65,
    val cornerRadius: Double = 28.0, // Calibrated for Galaxy Z Fold 8 rounded display corners
    val reverseDirection: Boolean = false,
    val albumColorVibrancy: Double = 0.0,
    val audioReactive: Boolean = true,
    val beatReactivityMode: BeatReactivityMode = BeatReactivityMode.DRUM_KICKS,
    val kickSensitivity: Double = 0.68,
    val onlyGlowWhilePlaying: Boolean = false, // Defaults to visible so user sees edge glow immediately on Z Fold 8
    val showAcrossAllApps: Boolean = false,    // Off by default so edge lights never appear over movies or other apps unless opted in!

    // Experience: Stage, Wallpapers & Lyrics
    val showLyrics: Boolean = true,
    val backgroundMode: StageBackgroundMode = StageBackgroundMode.ALBUM_ART_MOTION,
    val selectedCuratedWallpaperId: String = "dark_obsidian",
    val motionWallpaper: MotionWallpaperPreset = MotionWallpaperPreset.MIDNIGHT_AURORA,
    val customWallpaperUri: String? = null,
    val wallpaperTintWithGlowColors: Boolean = true,
    val artworkCardStyle: ArtworkCardStyle = ArtworkCardStyle.FULL_BLEED,
    val stageClockStyle: StageClockStyle = StageClockStyle.PILL,

    // Battery & Efficiency
    val ecoModeOnBattery: Boolean = true,
    val lowBatteryAlertEnabled: Boolean = true,
    val lowBatteryThreshold: Int = 20,
    val autoSleepOnLowBattery: Boolean = false,

    // Cover Screen Hardware Deck & Haptics (Zero edge lighting on cover screen!)
    val coverDeckStyle: CoverDeckStyle = CoverDeckStyle.VINYL,
    val cassetteThemeIndex: Int = 0, // 0=Crystal Cyan, 1=Walkman Cobalt, 2=TE Tangerine, 3=Sakura Neon, 4=Album Sync
    val hapticControls: Boolean = true,
    val hapticBeatFeedback: Boolean = false,

    // System Overlays (Unfolded Edge Lights + optional Floating Synced Lyrics Bar — no Dynamic Island!)
    val showFloatingLyricsBar: Boolean = false,
    val lyricsBarY: Int? = null,

    // Samsung Galaxy Z Fold 8 & Android-Native Ergonomics
    val flexModeEnabled: Boolean = true,
    val unfoldedCornerRadius: Double = 0.0, // 0dp = 100% flush all the way into all 4 physical Z Fold 8 inner corners!
    val keepScreenOnInStage: Boolean = true,
    val oledBurnInShift: Boolean = true,
    val swipeArtToSkip: Boolean = true,
    val shakeToShuffleColors: Boolean = false,
    val pauseLightsWhenScreenOff: Boolean = true
) {
    companion object {
        fun generateHarmoniousRandomPalette(): List<RGBColor> {
            val baseHue = Random.nextFloat() * 360f
            val offsets = floatArrayOf(0f, 50.4f, 151.2f, 244.8f)
            return offsets.mapIndexed { idx, offset ->
                val hue = (baseHue + offset) % 360f
                val sat = 0.72f + Random.nextFloat() * 0.24f
                val bri = if (idx == 2) 0.85f + Random.nextFloat() * 0.15f else 0.75f + Random.nextFloat() * 0.23f
                RGBColor.fromHsv(hue, sat, bri)
            }
        }
    }
}
