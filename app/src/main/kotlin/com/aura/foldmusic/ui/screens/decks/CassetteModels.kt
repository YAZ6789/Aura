package com.aura.foldmusic.ui.screens.decks

import androidx.compose.ui.graphics.Color
import kotlin.math.sqrt

/** What the front of a tape player is made of. Its meters, its display and its keys go together. */
enum class TapeFront { NEEDLES, LAMPS, POINTERS, GLASS, GLOW, HOLES }

/** Tape players the closed Fold can turn into. [plate] is what stands on them, left and right. */
enum class CassetteDesign(
    val id: String,
    val title: String,
    val front: TapeFront,
    val body: Color,
    val lower: Color,
    val accent: Color,
    val ink: Color,
    val key: Color,
    val keyInk: Color,
    val shell: Color,
    val glass: Color,
    val glassInk: Color,
    val plate: Pair<String, String>
) {
    CHROME(
        "chrome", "Chrome recorder", TapeFront.NEEDLES, Color(0xFFC3C7CC), Color(0xFFB2B6BC), Color(0xFFD9301F), Color(0xFF23262B),
        Color(0xFFD8DBDF), Color(0xFF24272C), Color(0xFF26282C), Color(0xFF14161A), Color(0xFFF6F1E6), "AURA" to "STEREO CASSETTE RECORDER"
    ),
    SPORT(
        "sport", "Yellow sport", TapeFront.LAMPS, Color(0xFFF6C51B), Color(0xFFF0BA10), Color(0xFFDB3B26), Color(0xFF26282B),
        Color(0xFF55595F), Color(0xFFFFF6D8), Color(0xFF6E747B), Color(0xFFC6CEC3), Color(0xFF1A2320), "AURA SPORTS" to "AUTO STOP"
    ),
    RED(
        "red", "Candy red", TapeFront.POINTERS, Color(0xFFC81E2B), Color(0xFFB31723), Color(0xFFFF5A3C), Color(0xFFFFE3DC),
        Color(0xFFD9DCE0), Color(0xFF26282C), Color(0xFF8E1620), Color(0xFF07100F), Color(0xFF8DF3E0), "AURA" to "METAL BODY STEREO"
    ),
    CLEAR(
        "clear", "Clear window", TapeFront.GLASS, Color(0xFFE3E8EC), Color(0xFFCBD3DA), Color(0xFF4C8BD9), Color(0xFF2A2F35),
        Color(0xFFF7F9FB), Color(0xFF24292F), Color(0xFFE9EFF4), Color(0xFF14171B), Color(0xFFFFFFFF), "AURA" to "CLEAR SERIES"
    ),
    HIFI(
        "hifi", "Black hi-fi", TapeFront.GLOW, Color(0xFF26272A), Color(0xFF1D1E21), Color(0xFFE3A548), Color(0xFFCDB07A),
        Color(0xFF2C2E32), Color(0xFFE9E6DF), Color(0xFF1C1D20), Color(0xFF0B0907), Color(0xFFFFB545), "AURA" to "THREE HEADS  \u00B7  METAL TAPE"
    ),
    WHITE(
        "white", "White minimal", TapeFront.HOLES, Color(0xFFF1EFE9), Color(0xFFEAE8E1), Color(0xFFF26A21), Color(0xFF6B6963),
        Color(0xFFDFDDD6), Color(0xFF2B2C2E), Color(0xFFEFEDE7), Color(0xFFDAD9D2), Color(0xFF26272A), "aura" to "tape recorder"
    );

    /** Body and accent, for pickers. */
    val swatches: List<Color> get() = listOf(body, accent)
    /** Whether light plastic or metal shows a bright edge under what is let into it. */
    val edge: Float get() = if (front == TapeFront.GLOW) 0.14f else 0.5f

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id } ?: when (id) {
            // Players of before 4.0; mixtapes in their cassettes get the one that comes closest
            "seventies" -> HIFI
            "blue" -> WHITE
            else -> CHROME
        }
    }
}

/**
 * Real cassette proportions, in units of the cassette's width (100.4 x 63.8 mm, reels 42.5 mm apart).
 * The amount of tape never changes, so as one pack shrinks the other grows by the same area.
 */
internal object TapeGeometry {
    const val HEIGHT = 0.635f
    const val REEL_Y = 0.330f
    const val LEFT_X = 0.2885f
    const val RIGHT_X = 0.7115f
    const val CORE = 0.082f
    const val HOLE = 0.054f
    const val EMPTY = 0.096f
    const val FULL = 0.232f

    fun supply(progress: Float): Float = sqrt(FULL * FULL - progress.coerceIn(0f, 1f) * (FULL * FULL - EMPTY * EMPTY))
    fun takeUp(progress: Float): Float = supply(1f - progress.coerceIn(0f, 1f))

    /** What a tape counter shows: turns of the take-up reel, 0 to 480 over the song. */
    fun counter(progress: Float): Float = (takeUp(progress) - EMPTY) / (FULL - EMPTY) * 480f
}
