package com.aura.foldmusic.models

import android.net.Uri
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

@Serializable
enum class MusicSourceKind(val title: String) {
    AUTO("Auto (Fold)"),
    SPOTIFY("Spotify"),
    APPLE_MUSIC("Apple Music"),
    YOUTUBE_MUSIC("YouTube Music"),
    SAMSUNG_MUSIC("Samsung Music"),
    SYSTEM_MEDIA("Other Audio"),
    LOCAL_FILES("Local Files");

    val badgeColor: Color
        get() = when (this) {
            AUTO -> Color(0xFF73ADFF)
            SPOTIFY -> Color(0xFF1FD661)
            APPLE_MUSIC -> Color(0xFFFA3D5C)
            YOUTUBE_MUSIC -> Color(0xFFFF2424)
            SAMSUNG_MUSIC -> Color(0xFF5288FF)
            SYSTEM_MEDIA -> Color(0xFFA685FF)
            LOCAL_FILES -> Color(0xFFF5AD47)
        }
}

data class LyricWord(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startTime: Double,
    val endTime: Double
)

data class LyricLine(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Double,
    val endTime: Double,
    val text: String,
    val words: List<LyricWord> = generateWords(text, timestamp, endTime)
) {
    companion object {
        fun generateWords(text: String, start: Double, end: Double): List<LyricWord> {
            val tokens = text.split(" ").filter { it.isNotEmpty() }
            if (tokens.isEmpty()) return emptyList()
            // A long pause after a line is silence, not slow singing, so don't stretch the words over it
            val sungIn = 0.9 + text.length * 0.16
            val totalDuration = min(max(0.4, end - start), sungIn)
            val totalChars = max(1, tokens.sumOf { it.length })
            var cursor = start
            return tokens.map { token ->
                val weight = max(1, token.length).toDouble() / totalChars.toDouble()
                val wordDur = totalDuration * weight
                val word = LyricWord(text = token, startTime = cursor, endTime = cursor + wordDur)
                cursor += wordDur
                word
            }
        }
    }
}

/** Lyrics for one song. [timed] is false when we only know the words, not when they are sung. */
data class SongLyrics(val lines: List<LyricLine>, val timed: Boolean, val wordTimed: Boolean = false) {
    val isEmpty: Boolean get() = lines.isEmpty()

    companion object {
        val none = SongLyrics(emptyList(), timed = false)
    }
}

data class ArtistRelease(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val releaseDate: String,
    val subtitle: String,
    val artworkUrl: String? = null
)

data class ArtistSongItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val album: String,
    val year: String,
    val artworkUrl: String? = null,
    val trackId: String? = null
)

data class ArtistProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val stylizedName: String = name,
    val genre: String,
    val origin: String = "",
    val activeYear: String = "",
    val heroArtworkUrl: String? = null,
    val latestRelease: ArtistRelease? = null,
    val topSongs: List<ArtistSongItem> = emptyList(),
    val albums: List<ArtistRelease> = emptyList()
) {
    val metadataLine: String
        get() = listOf(genre, origin, activeYear).filter { it.isNotBlank() }.joinToString(" · ")
}

data class Track(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val artist: String,
    val album: String,
    val year: String = "",
    val duration: Double,
    val source: MusicSourceKind = MusicSourceKind.SPOTIFY,
    val localUri: Uri? = null,
    val remoteArtworkUrl: String? = null,
    val artworkCacheKey: String? = null,
    val fallbackColors: List<RGBColor> = RGBColor.defaultPalette,
    val lyrics: List<LyricLine> = emptyList(),
    val artistProfile: ArtistProfile? = null,
    val isFavorite: Boolean = false
)

@Serializable
data class RGBColor(
    val r: Double,
    val g: Double,
    val b: Double
) {
    val composeColor: Color
        get() = Color(
            red = r.coerceIn(0.0, 1.0).toFloat(),
            green = g.coerceIn(0.0, 1.0).toFloat(),
            blue = b.coerceIn(0.0, 1.0).toFloat(),
            alpha = 1f
        )

    val floatArray: FloatArray
        get() = floatArrayOf(
            r.coerceIn(0.0, 1.0).toFloat(),
            g.coerceIn(0.0, 1.0).toFloat(),
            b.coerceIn(0.0, 1.0).toFloat()
        )

    fun toHsv(): FloatArray {
        val out = FloatArray(3)
        android.graphics.Color.RGBToHSV(
            (r.coerceIn(0.0, 1.0) * 255).toInt(),
            (g.coerceIn(0.0, 1.0) * 255).toInt(),
            (b.coerceIn(0.0, 1.0) * 255).toInt(),
            out
        )
        return out
    }

    fun mixed(with: RGBColor, t: Double): RGBColor {
        val clamped = min(max(t, 0.0), 1.0)
        return RGBColor(
            r = r + (with.r - r) * clamped,
            g = g + (with.g - g) * clamped,
            b = b + (with.b - b) * clamped
        )
    }

    companion object {
        fun fromHex(hex: Long): RGBColor = RGBColor(
            r = ((hex shr 16) and 0xFF) / 255.0,
            g = ((hex shr 8) and 0xFF) / 255.0,
            b = (hex and 0xFF) / 255.0
        )

        fun fromHsv(hueDegrees: Float, saturation: Float, value: Float): RGBColor {
            val h = ((hueDegrees % 360f) + 360f) % 360f
            val argb = android.graphics.Color.HSVToColor(
                floatArrayOf(h, saturation.coerceIn(0f, 1f), value.coerceIn(0f, 1f))
            )
            return RGBColor(
                r = android.graphics.Color.red(argb) / 255.0,
                g = android.graphics.Color.green(argb) / 255.0,
                b = android.graphics.Color.blue(argb) / 255.0
            )
        }

        val defaultPalette: List<RGBColor> = listOf(
            fromHex(0x38BDF8),
            fromHex(0x818CF8),
            fromHex(0xC084FC),
            fromHex(0xF472B6)
        )
    }
}

data class AudioOutputDevice(
    val id: Int,
    val name: String,
    val type: Int,
    val isDefault: Boolean
)

fun formatPlaybackTime(seconds: Double): String {
    val clamped = max(0, seconds.toInt())
    val mins = clamped / 60
    val secs = clamped % 60
    return "%d:%02d".format(mins, secs)
}
