package com.aura.foldmusic.ui.screens.settings

import com.aura.foldmusic.models.AlbumColorMood
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowColorPreset
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.HapticStrength
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.WallpaperCatalog
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraGlyph
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import kotlin.math.abs
import kotlin.math.roundToInt

internal val SettingsCategory.glyph: AuraGlyph
    get() = when (this) {
        SettingsCategory.MUSIC -> AuraIcons.Music
        SettingsCategory.COVER_DECKS -> AuraIcons.CoverScreen
        SettingsCategory.COLORS -> AuraIcons.Palette
        SettingsCategory.WALLPAPERS -> AuraIcons.Wallpaper
        SettingsCategory.EDGE_LIGHTING -> AuraIcons.EdgeLights
        SettingsCategory.LYRICS_VAULT -> AuraIcons.Lyrics
        SettingsCategory.HAPTICS -> AuraIcons.Touch
        SettingsCategory.FOLD_POWER -> AuraIcons.Fold
    }

/** What each category is set to right now, in a few words. */
internal fun SettingsCategory.status(state: AuraUiState, libraryConnected: Boolean): String {
    val gs = state.glowSettings
    return when (this) {
        SettingsCategory.MUSIC -> when {
            !state.isNotificationAccessEnabled -> "Not connected yet"
            libraryConnected -> "Connected, with your playlists"
            else -> "Connected"
        }
        SettingsCategory.COVER_DECKS -> when (gs.coverDeckStyle) {
            CoverDeckStyle.IPOD -> IpodSkin.byId(gs.ipodSkinId).let { "${it.era.title}, ${it.title.lowercase()}" }
            CoverDeckStyle.VINYL -> "Record player, ${TurntableDesign.byId(gs.turntableDesignId).title.lowercase()}"
            CoverDeckStyle.CASSETTE -> "Tape, ${CassetteDesign.byId(gs.cassetteDesignId).title.lowercase()}"
        }
        SettingsCategory.COLORS -> when (gs.colorMode) {
            GlowColorMode.ALBUM_ART -> if (gs.albumColorMood == AlbumColorMood.TRUE) "From the album cover" else "From the album cover, ${gs.albumColorMood.title.lowercase()}"
            GlowColorMode.RANDOM -> "Surprise colors"
            GlowColorMode.CUSTOM -> gs.chosenColorsName() ?: "Your own colors"
        }
        SettingsCategory.WALLPAPERS -> gs.wallpaperName()
        SettingsCategory.EDGE_LIGHTING -> if (!gs.isEnabled) "Off" else "On, ${gs.motionStyle.title}"
        SettingsCategory.LYRICS_VAULT -> when {
            !gs.showLyrics -> "Hidden on the big screen"
            abs(gs.lyricDelay) >= 0.05 -> "On, ${delayWords(gs.lyricDelay)}"
            else -> "On"
        }
        SettingsCategory.HAPTICS -> if (!gs.hapticControls) "Vibration off" else when (gs.hapticStrength) {
            HapticStrength.LIGHT -> "Light vibration"
            HapticStrength.MEDIUM -> "Medium vibration"
            HapticStrength.STRONG -> "Strong vibration"
        }
        SettingsCategory.FOLD_POWER -> state.batteryStatus.let { "Battery ${it.percentage}%" + if (it.isOnBattery) "" else ", plugged in" }
    }
}

internal fun GlowSettings.chosenColorsName(): String? =
    savedMixes.firstOrNull { it.colors == customColors }?.name
        ?: GlowColorPreset.allPresets.firstOrNull { it.colors == customColors }?.name

internal fun GlowSettings.wallpaperName(): String = when (backgroundMode) {
    StageBackgroundMode.ALBUM_ART_MOTION -> "Album cover"
    StageBackgroundMode.CURATED_WALLPAPER -> WallpaperCatalog.all.firstOrNull { it.id == selectedCuratedWallpaperId }?.title ?: "A photo"
    StageBackgroundMode.MOTION_WALLPAPER -> motionWallpaper.title
    StageBackgroundMode.CUSTOM_IMAGE -> "Your own photo"
}

internal fun delayWords(seconds: Double): String {
    val tenths = (seconds * 10).roundToInt()
    if (tenths == 0) return "in time"
    return "%.1f s %s".format(abs(tenths) / 10.0, if (tenths > 0) "later" else "earlier")
}

/** One thing you can search for. [key] is the row it lands on; [words] are other ways people might ask for it. */
internal class Findable(val key: String, val title: String, val category: SettingsCategory, val words: String = "")

internal object SettingsIndex {
    private val entries = buildList {
        fun add(c: SettingsCategory, vararg items: Triple<String, String, String>) = items.forEach { (k, t, w) -> add(Findable(k, t, c, w)) }
        add(
            SettingsCategory.MUSIC,
            Triple("spotify", "Connect your music", "spotify apple music link login permission notification access"),
            Triple("playlists", "Your playlists", "spotify library premium account liked songs albums client id itunes heart like queue remote fingerprint package"),
            Triple("listening", "Your listening", "stats statistics top songs artists month hours history"),
            Triple("files", "Songs on this phone", "import local audio files mp3 folder"),
            Triple("apps", "Open a music app", "spotify apple youtube samsung launch"),
            Triple("permissions", "What Aura can use", "permission allow access microphone notification overlay")
        )
        add(
            SettingsCategory.COVER_DECKS,
            Triple("deck", "What's on the cover screen", "ipod record player vinyl turntable cassette tape deck outside front"),
            Triple("ipodModel", "iPod model", "classic mini nano video generation"),
            Triple("ipodFinish", "iPod color", "finish silver black dark black graphite midnight green burgundy rose gold yellow teal"),
            Triple("ipodDark", "iPod black screen", "dark night white text background color"),
            Triple("ipodScreen", "iPod screen colors", "black and white color mono one-color original mini third generation"),
            Triple("backlight", "iPod screen light", "backlight timeout dim always on seconds"),
            Triple("turntable", "Record player design", "vinyl walnut turntable"),
            Triple("record", "Record", "vinyl black splatter picture disc album color"),
            Triple("recordButtons", "Record player buttons", "vinyl controls keys hi-fi switch volume knob lever glass"),
            Triple("tape", "Tape player design", "cassette deck theme"),
            Triple("widgets", "Widgets", "home screen widget nano tape recorder record add color")
        )
        add(
            SettingsCategory.COLORS,
            Triple("source", "Where colors come from", "album art cover random custom"),
            Triple("mood", "Album color feel", "true vivid soft deep pastel dark bright vibrant saturation"),
            Triple("mixes", "Make your own mix", "custom colors wheel picker create palette saved"),
            Triple("presets", "Ready-made colors", "preset aurora sunset ocean gold"),
            Triple("everySong", "New colors with every song", "random shuffle track"),
            Triple("drift", "Slowly drift between colors", "morph cycle animate random")
        )
        add(
            SettingsCategory.WALLPAPERS,
            Triple("wallpaper", "Wallpaper", "background motion moving photo picture gallery image favorite heart liked"),
            Triple("clock", "Clock", "time style hidden big screen"),
            Triple("tint", "Tint with the song's colors", "wallpaper glow color"),
            Triple("wallStrength", "Wallpaper strength", "calm soft strong contrast dim quiet"),
            Triple("pieces", "Floating pieces", "petals snow bubbles embers stars particles moving calm")
        )
        add(
            SettingsCategory.EDGE_LIGHTING,
            Triple("lights", "Edge lights", "glow turn on off border rgb led"),
            Triple("lightStyle", "Light style", "orbiting aurora halo liquid ribbons comets ripple beat pulse heartbeat sound wave equalizer sparkle pattern animation"),
            Triple("sides", "Which sides light up", "edges top bottom left right"),
            Triple("brightness", "Brightness", "intensity glow dim"),
            Triple("size", "Size", "thickness width"),
            Triple("feel", "Feel", "snappy smooth fast slow softness soft crisp blur sharp"),
            Triple("speed", "Speed", "fast slow motion"),
            Triple("beat", "Move with the beat", "music react bass drum kick audio"),
            Triple("beatPart", "What the lights follow", "beat drums bass voice vocals singing melody tune music"),
            Triple("sensitivity", "Beat sensitivity", "drum kick bass"),
            Triple("everyApp", "Show over other apps", "overlay everywhere system bottom edge only outside"),
            Triple("whilePlaying", "Only while music plays", "pause glow"),
            Triple("reverse", "Turn the other way", "reverse direction clockwise"),
            Triple("corners", "Corner roundness", "curve radius"),
            Triple("screenOff", "Rest when the screen is off", "lock pause lights")
        )
        add(
            SettingsCategory.LYRICS_VAULT,
            Triple("showLyrics", "Lyrics on the big screen", "show hide words karaoke"),
            Triple("timing", "Lyrics timing", "sync delay offset bluetooth late early"),
            Triple("floating", "Lyrics over other apps", "floating bar overlay karaoke"),
            Triple("lrc", "Add a lyrics file", "lrc import"),
            Triple("saved", "Saved lyrics and covers", "clear delete offline cache storage")
        )
        add(
            SettingsCategory.HAPTICS,
            Triple("vibration", "Vibration", "haptics feedback buzz touch"),
            Triple("strength", "Vibration strength", "haptic strong light medium"),
            Triple("click", "iPod wheel click", "sound noise tick"),
            Triple("pulse", "Feel the beat", "haptic kick drum pulse vibrate"),
            Triple("swipe", "Swipe the cover to change songs", "skip next previous gesture"),
            Triple("shake", "Shake for new colors", "gesture shuffle")
        )
        add(
            SettingsCategory.FOLD_POWER,
            Triple("openTo", "When I open the phone", "unfold first covers carousel vinyl player song lyrics start ipod"),
            Triple("startWith", "When I start Aura", "big screen first covers carousel vinyl player song lyrics launch home"),
            Triple("flex", "Half-folded mode", "flex tabletop hinge laptop book"),
            Triple("flexPlayer", "On the lower half", "half folded laptop table record player tape plain"),
            Triple("nightClock", "Night clock", "nightstand bedside lamp moon sleep dim light alarm"),
            Triple("nightLight", "Night light", "cover screen closed lamp dim bright bedside sleep torch"),
            Triple("stayOpen", "Stay open when I close the phone", "fold close cover continue swipe lock"),
            Triple("opening", "Opening animation", "intro logo start splash launch"),
            Triple("awake", "Keep the screen on", "sleep timeout awake"),
            Triple("eco", "Save power on battery", "eco battery saver"),
            Triple("lowBattery", "Low battery alert", "notification warning percent threshold"),
            Triple("alertAt", "Tell me at", "low battery percent threshold level"),
            Triple("sleepLights", "Turn lights off when low", "battery auto sleep"),
            Triple("report", "Copy the report", "crash closed error problem trouble bug"),
            Triple("shift", "Protect the screen", "burn in clock drift oled amoled")
        )
    }

    /** The row to light up for [key]. Some rows are only there when the one above them is on; then it is that one. */
    fun landing(key: String, gs: GlowSettings): String = when (key) {
        "alertAt", "sleepLights" -> if (gs.lowBatteryAlertEnabled) key else "lowBattery"
        "flexPlayer", "nightClock" -> if (gs.flexModeEnabled) key else "flex"
        "beatPart", "sensitivity" -> if (gs.audioReactive) key else "beat"
        "ipodScreen" -> if (IpodSkin.byId(gs.ipodSkinId).era.colorScreen) "ipodDark" else key
        "wallStrength", "pieces" -> {
            val moving = gs.backgroundMode == StageBackgroundMode.MOTION_WALLPAPER
            if (moving && (key == "wallStrength" || gs.motionWallpaper.hasPieces)) key else "wallpaper"
        }
        else -> key
    }

    /** Every word typed must start a word somewhere in the setting. Title matches come first. */
    fun search(text: String): List<Findable> {
        val asked = text.lowercase().split(' ', '-', ',').filter { it.isNotBlank() }
        if (asked.isEmpty()) return emptyList()
        fun has(where: String, word: String) = where.lowercase().split(' ', '-').any { it.startsWith(word) }
        // A whole category only counts when no single setting fits, or "battery" would list everything beside it
        return entries.filter { e -> asked.all { has("${e.title} ${e.words}", it) } }
            .ifEmpty { entries.filter { e -> asked.all { has("${e.title} ${e.words} ${e.category.title}", it) } } }
            .sortedByDescending { e -> asked.count { has(e.title, it) } }
    }
}
