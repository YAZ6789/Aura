package com.aura.foldmusic.ui.screens.decks

import androidx.compose.ui.graphics.Color
import kotlin.math.sqrt

enum class MeterStyle { NEEDLES, LIGHTS }

/** Tape players the closed Fold can turn into. */
enum class CassetteDesign(
    val id: String,
    val title: String,
    val body: Color,
    val lower: Color,
    val accent: Color,
    val ink: Color,
    val key: Color,
    val keyInk: Color,
    val shell: Color,
    val meter: MeterStyle,
    val glass: Color,
    val glassInk: Color
) {
    CHROME(
        "chrome", "Chrome recorder", Color(0xFFC3C7CC), Color(0xFFB2B6BC), Color(0xFFD9301F), Color(0xFF23262B),
        Color(0xFFD8DBDF), Color(0xFF24272C), Color(0xFF26282C), MeterStyle.NEEDLES, Color(0xFF14161A), Color(0xFFF6F1E6)
    ),
    BLUE(
        "blue", "Blue metal", Color(0xFF2F5C93), Color(0xFFBFC4CA), Color(0xFFF07A22), Color(0xFFF2F5F9),
        Color(0xFFCDD1D6), Color(0xFF22303F), Color(0xFFE9E6DE), MeterStyle.LIGHTS, Color(0xFFC2CDBF), Color(0xFF182420)
    ),
    SPORT(
        "sport", "Yellow sport", Color(0xFFF6C51B), Color(0xFFF0BA10), Color(0xFFDB3B26), Color(0xFF26282B),
        Color(0xFF55595F), Color(0xFFFFF6D8), Color(0xFF6E747B), MeterStyle.LIGHTS, Color(0xFFC6CEC3), Color(0xFF1A2320)
    ),
    CLEAR(
        "clear", "Smoky clear", Color(0xFF4A4F58), Color(0xFF3B3F47), Color(0xFF57C2B2), Color(0xFFF1F3F6),
        Color(0xFF6A707A), Color(0xFFF4F6F8), Color(0xFF9DA5AF), MeterStyle.LIGHTS, Color(0xFF0F1114), Color(0xFFEAF3F1)
    ),
    SEVENTIES(
        "seventies", "Seventies brown", Color(0xFFEADFC6), Color(0xFF6A3F25), Color(0xFFE0702A), Color(0xFF3A2417),
        Color(0xFFF1E7D0), Color(0xFF4A2D1C), Color(0xFF2A221D), MeterStyle.NEEDLES, Color(0xFF24160E), Color(0xFFFFC979)
    );

    /** Body and accent, for pickers. */
    val swatches: List<Color> get() = listOf(body, accent)
    val lightInk: Boolean get() = this == BLUE || this == CLEAR

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id } ?: CHROME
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
