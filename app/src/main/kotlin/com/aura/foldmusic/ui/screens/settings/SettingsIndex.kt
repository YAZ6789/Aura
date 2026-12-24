package com.aura.foldmusic.ui.screens.settings

import com.aura.foldmusic.models.AlwaysOn
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowColorPreset
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.HapticStrength
import com.aura.foldmusic.models.LaptopPlayer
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
        SettingsCategory.INNER_SCREEN -> AuraIcons.Fold
        SettingsCategory.OUTER_SCREEN -> AuraIcons.CoverScreen
        SettingsCategory.TENT -> AuraIcons.Tent
        SettingsCategory.EDGE_LIGHTING -> AuraIcons.EdgeLights
        SettingsCategory.SOUND -> AuraIcons.Touch
        SettingsCategory.BATTERY -> AuraIcons.Battery
        SettingsCategory.PERMISSIONS -> AuraIcons.Shield
        SettingsCategory.ABOUT -> AuraIcons.About
        SettingsCategory.WALLPAPERS -> AuraIcons.Wallpaper
        SettingsCategory.LYRICS -> AuraIcons.Lyrics
        SettingsCategory.COLORS -> AuraIcons.Palette
        SettingsCategory.WIDGETS -> AuraIcons.Widgets
        SettingsCategory.INNER_RECORD, SettingsCategory.OUTER_RECORD -> AuraIcons.RecordPlayer
        SettingsCategory.INNER_TAPE -> AuraIcons.Tape
        SettingsCategory.OUTER_TAPE -> AuraIcons.Tape
        SettingsCategory.INNER_ITUNES -> AuraIcons.Music
        SettingsCategory.OUTER_IPOD -> AuraIcons.CoverScreen
        SettingsCategory.INNER_PLAYER -> AuraIcons.Fold
        SettingsCategory.OUTER_MINI -> AuraIcons.Phone
    }

/** Where a page lies, in words: two players can have the same name. */
internal val SettingsCategory.path: String get() = if (within == null) title else "${within.title}, ${title.replaceFirstChar { if (title.startsWith("i")) it else it.lowercaseChar() }}"

/** What each page is set to right now, in a few words. */
internal fun SettingsCategory.status(state: AuraUiState, libraryConnected: Boolean = false, version: String = ""): String {
    val gs = state.glowSettings
    return when (this) {
        SettingsCategory.MUSIC -> when {
            !state.isNotificationAccessEnabled -> "Not connected yet"
            libraryConnected -> "Connected, with your playlists"
            else -> "Connected"
        }
        SettingsCategory.INNER_SCREEN -> state.innerPlayer.title
        SettingsCategory.OUTER_SCREEN -> state.deck.title
        SettingsCategory.TENT -> if (!gs.flexModeEnabled) "Off" else if (gs.laptopPlayer == LaptopPlayer.PLAIN) "On" else "On, ${gs.laptopPlayer.title.lowercase()}"
        SettingsCategory.EDGE_LIGHTING -> if (!gs.isEnabled) "Off" else "On, ${gs.motionStyle.title}"
        SettingsCategory.LYRICS -> gs.lyricsWords()
        SettingsCategory.SOUND -> if (!gs.hapticControls) "Vibration off" else when (gs.hapticStrength) {
            HapticStrength.LIGHT -> "Light vibration"
            HapticStrength.MEDIUM -> "Medium vibration"
            HapticStrength.STRONG -> "Strong vibration"
        }
        SettingsCategory.BATTERY -> state.batteryStatus.let { "${it.percentage}%" + if (it.isOnBattery) "" else ", plugged in" } + if (gs.alwaysOn == AlwaysOn.OFF) "" else ", always on"
        SettingsCategory.PERMISSIONS -> listOf(state.isNotificationAccessEnabled, state.hasAudioPermission, state.canDrawOverlays, state.canNotify).count { !it }.let { if (it == 0) "All allowed" else "$it not allowed" }
        SettingsCategory.ABOUT -> "Version $version"
        SettingsCategory.INNER_RECORD, SettingsCategory.OUTER_RECORD -> TurntableDesign.byId(gs.turntableDesignId).title
        SettingsCategory.INNER_TAPE, SettingsCategory.OUTER_TAPE -> CassetteDesign.byId(gs.cassetteDesignId).title
        SettingsCategory.INNER_ITUNES -> if (gs.libraryDark) "Dark" else "Classic"
        SettingsCategory.OUTER_IPOD -> IpodSkin.byId(gs.ipodSkinId).let { "${it.era.title}, ${it.title.lowercase()}" }
        SettingsCategory.OUTER_MINI -> when (gs.miniBackground) {
            null -> "Like the big player"
            StageBackgroundMode.MOTION_WALLPAPER -> gs.miniWallpaper.title
            else -> "Album cover"
        }
        SettingsCategory.INNER_PLAYER, SettingsCategory.WALLPAPERS -> gs.wallpaperName()
        SettingsCategory.WIDGETS -> "Small players for your home screen"
        SettingsCategory.COLORS -> gs.colorsWords()
    }
}

internal fun GlowSettings.lyricsWords(): String = when {
    !showLyrics -> "Hidden"
    abs(lyricDelay) >= 0.05 -> "On, ${delayWords(lyricDelay)}"
    else -> "On"
}

internal fun GlowSettings.colorsWords(): String = when (colorMode) {
    GlowColorMode.ALBUM_ART -> "From the album cover"
    GlowColorMode.RANDOM -> "Surprise colors"
    GlowColorMode.CUSTOM -> chosenColorsName() ?: "Your own colors"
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
            Triple("spotify", "Connect your music", "spotify apple music link login notification access"),
            Triple("playlists", "Your playlists", "spotify library premium account liked songs albums client id itunes heart like queue remote fingerprint package setup set up developer redirect copy"),
            Triple("listening", "Your listening", "stats statistics top songs artists month hours history"),
            Triple("files", "Songs on this phone", "import local audio files mp3 folder"),
            Triple("apps", "Open a music app", "spotify apple youtube samsung launch")
        )
        add(
            SettingsCategory.INNER_SCREEN,
            Triple("inside", "Players on the inner screen", "record player itunes boombox big player design switch change"),
            Triple("innerDefault", "When I open the phone", "default inner screen unfold first record player itunes boombox tape big player start same as outside match")
        )
        add(
            SettingsCategory.INNER_RECORD,
            Triple("covers", "Your covers", "albums playlists mixtapes sleeve shelf carousel leaf pick close to play"),
            Triple("lightRECORD", "Light on the record player", "edge inner screen warm lamp glow turntable vinyl")
        )
        add(
            SettingsCategory.INNER_ITUNES,
            Triple("libraryDark", "Dark iTunes", "itunes library window night mode black graphite silver classic look theme"),
            Triple("libraryLyrics", "Lyrics in iTunes", "words now playing up next hide"),
            Triple("lightITUNES", "Light on iTunes", "edge inner screen soft pale dark glow library")
        )
        add(SettingsCategory.INNER_TAPE, Triple("lightTAPE", "Light on the boombox", "edge inner screen level bars glow tape cassette"))
        add(
            SettingsCategory.INNER_PLAYER,
            Triple("swipe", "Swipe the cover to change songs", "skip next previous gesture"),
            Triple("shift", "Protect the screen", "burn in clock drift oled amoled")
        )
        add(
            SettingsCategory.WALLPAPERS,
            Triple("wallpaper", "Wallpaper", "background motion moving photo picture gallery image favorite heart liked"),
            Triple("clock", "Clock", "time style hidden inner screen"),
            Triple("tint", "Tint with the song's colors", "wallpaper glow color"),
            Triple("wallStrength", "Wallpaper strength", "calm soft strong contrast dim quiet"),
            Triple("pieces", "Floating pieces", "petals snow bubbles embers stars particles moving calm")
        )
        add(
            SettingsCategory.LYRICS,
            Triple("showLyrics", "Lyrics on the inner screen", "show hide words karaoke"),
            Triple("timing", "Lyrics timing", "sync delay offset bluetooth late early"),
            Triple("floating", "Lyrics over other apps", "floating bar overlay karaoke"),
            Triple("lrc", "Add a lyrics file", "lrc import"),
            Triple("saved", "Saved lyrics and covers", "clear delete offline cache storage")
        )
        add(
            SettingsCategory.OUTER_SCREEN,
            Triple("deck", "Players on the outer screen", "ipod record vinyl turntable cassette tape mini deck outside front cover switch change"),
            Triple("outerDefault", "When I close the phone", "default outer screen player fold same as inside"),
            Triple("stayOpen", "Stay open when I close the phone", "fold close cover continue swipe lock"),
            Triple("nightLight", "Night light", "outer screen closed lamp dim bright bedside sleep torch")
        )
        add(
            SettingsCategory.OUTER_IPOD,
            Triple("ipodModel", "iPod model", "classic mini nano video generation"),
            Triple("ipodFinish", "iPod color", "finish silver black dark black graphite midnight green burgundy rose gold yellow teal"),
            Triple("ipodDark", "iPod black screen", "dark night white text background color"),
            Triple("ipodScreen", "iPod screen colors", "black and white color mono one-color original mini third generation"),
            Triple("backlight", "iPod screen light", "backlight timeout dim always on seconds")
        )
        add(
            SettingsCategory.OUTER_RECORD,
            Triple("turntable", "Record player design", "vinyl walnut turntable"),
            Triple("record", "Record", "vinyl black splatter picture disc album color"),
            Triple("recordButtons", "Record player buttons", "vinyl controls keys hi-fi amplifier volume knob shuffle repeat dj deck fader round start stop")
        )
        add(SettingsCategory.OUTER_TAPE, Triple("tape", "Tape player design", "cassette deck theme boombox"))
        add(
            SettingsCategory.OUTER_MINI,
            Triple("miniBackground", "Mini player background", "outer screen wallpaper moving album cover"),
            Triple("miniMoves", "Moving background on the mini player", "outer screen still stop motion wallpaper"),
            Triple("miniLights", "Edge lights on the outer screen", "mini player glow lighting style brightness closed")
        )
        add(SettingsCategory.WIDGETS, Triple("widgets", "Widgets", "home screen widget nano tape recorder record add color"))
        add(
            SettingsCategory.TENT,
            Triple("flex", "Tent mode", "half folded half open flex tabletop hinge laptop book stand"),
            Triple("flexPlayer", "On the lower half", "tent half folded laptop table record player tape plain"),
            Triple("nightClock", "Night clock", "tent nightstand bedside lamp moon sleep dim light alarm")
        )
        add(
            SettingsCategory.EDGE_LIGHTING,
            Triple("lights", "Edge lights", "glow turn on off border rgb led"),
            Triple("lightStyle", "Light style", "orbiting aurora halo liquid ribbons comets ripple beat pulse heartbeat sound wave equalizer sparkle pattern animation"),
            Triple("follows", "What the lights follow", "move with the beat drums kick bass voice vocals singing melody tune music react audio accents words notes lyrics guitar piano clap nothing"),
            Triple("feel", "Feel", "snappy smooth fast slow softness soft crisp blur sharp"),
            Triple("brightness", "Brightness", "intensity glow dim"),
            Triple("size", "Size", "thickness width"),
            Triple("everyApp", "Lights over other apps", "show overlay everywhere system bottom edge only outside"),
            Triple("whilePlaying", "Only while music plays", "pause glow rest screen off"),
            Triple("sides", "Which sides light up", "edges top bottom left right"),
            Triple("speed", "Speed", "fast slow motion"),
            Triple("reverse", "Turn the other way", "reverse direction clockwise")
        )
        add(
            SettingsCategory.COLORS,
            Triple("source", "Where colors come from", "album art cover random custom"),
            Triple("mood", "Album color feel", "true vivid soft deep pastel dark bright vibrant saturation"),
            Triple("mixes", "Make your own mix", "custom colors wheel picker create palette saved"),
            Triple("presets", "Ready-made colors", "preset aurora sunset ocean gold"),
            Triple("everySong", "New colors with every song", "random shuffle track"),
            Triple("drift", "Slowly drift between colors", "morph cycle animate random"),
            Triple("shake", "Shake for new colors", "gesture shuffle")
        )
        add(
            SettingsCategory.SOUND,
            Triple("vibration", "Vibration", "haptics feedback buzz touch"),
            Triple("strength", "Vibration strength", "haptic strong light medium"),
            Triple("click", "iPod wheel click", "sound noise tick"),
            Triple("pulse", "Feel the beat", "haptic kick drum pulse vibrate")
        )
        add(
            SettingsCategory.BATTERY,
            Triple("awake", "Always on", "keep the screen on sleep timeout awake dark lock charging"),
            Triple("eco", "Save power on battery", "eco battery saver"),
            Triple("lowBattery", "Low battery alert", "notification warning percent threshold"),
            Triple("alertAt", "Tell me at", "low battery percent threshold level"),
            Triple("sleepLights", "Turn lights off when low", "battery auto sleep")
        )
        add(SettingsCategory.PERMISSIONS, Triple("permissions", "Permissions", "what aura can use allow access microphone notifications overlay display over other apps"))
        add(
            SettingsCategory.ABOUT,
            Triple("version", "Version", "about number update"),
            Triple("gestures", "Getting around", "help gestures hold swipe tips how"),
            Triple("opening", "Opening animation", "intro logo start splash launch"),
            Triple("backup", "Back up", "backup save export settings mixtapes file"),
            Triple("restore", "Restore a backup", "import bring back settings new phone"),
            Triple("report", "Copy the report", "crash closed error problem trouble bug")
        )
    }

    /** The row to light up for [key]. Some rows are only there when the one above them is on; then it is that one. */
    fun landing(key: String, gs: GlowSettings): String = when (key) {
        "alertAt", "sleepLights" -> if (gs.lowBatteryAlertEnabled) key else "lowBattery"
        "flexPlayer", "nightClock" -> if (gs.flexModeEnabled) key else "flex"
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
            .ifEmpty { entries.filter { e -> asked.all { has("${e.title} ${e.words} ${e.category.path}", it) } } }
            .sortedByDescending { e -> asked.count { has(e.title, it) } }
    }
}
