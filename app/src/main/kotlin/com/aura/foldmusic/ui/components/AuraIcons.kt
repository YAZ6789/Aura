package com.aura.foldmusic.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One Aura icon: line work on a 24-unit grid plus, for most, one small filled detail.
 * Use [AuraIcon] to draw it in two colors, or [vector] anywhere an ordinary single-color icon is expected.
 */
class AuraGlyph(private val name: String, private val lines: String, private val fill: String = "") {
    val vector: ImageVector by lazy { build(Color.White, Color.White) }

    internal fun build(line: Color, accent: Color): ImageVector =
        ImageVector.Builder("Aura.$name", 24.dp, 24.dp, 24f, 24f).apply {
            if (fill.isNotEmpty()) addPath(addPathNodes(fill), fill = SolidColor(accent))
            if (lines.isNotEmpty()) addPath(
                addPathNodes(lines),
                stroke = SolidColor(line),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            )
        }.build()
}

/** Draws an Aura icon. The small filled detail takes [accent]; everything else takes [tint]. */
@Composable
fun AuraIcon(
    glyph: AuraGlyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    accent: Color = tint,
    size: Dp = 24.dp
) {
    Image(remember(glyph, tint, accent) { glyph.build(tint, accent) }, contentDescription, modifier.size(size))
}

object AuraIcons {
    private fun dot(x: Double, y: Double, r: Double) =
        "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0Z"

    private fun box(x: Double, y: Double, w: Double, h: Double, r: Double) =
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${-(w - 2 * r)}a$r $r 0 0 1 ${-r} ${-r}v${-(h - 2 * r)}a$r $r 0 0 1 $r ${-r}Z"

    // ---- What Aura does
    val Music = AuraGlyph("Music", "M9 17.2V6.6a1 1 0 0 1 .8-1L18 4a1 1 0 0 1 1.2 1v9.6" + dot(6.4, 17.2, 2.6), dot(16.6, 14.8, 2.6))
    val CoverScreen = AuraGlyph("CoverScreen", box(5.0, 2.5, 14.0, 19.0, 3.0) + box(8.0, 5.5, 8.0, 5.0, 1.0) + dot(12.0, 15.9, 3.0), dot(12.0, 15.9, 1.1))
    val Palette = AuraGlyph(
        "Palette",
        "M12 3a9 9 0 1 0 0 18c1.5 0 2.1-1 2.1-2 0-1.2-1-1.7-1-2.8 0-1 .8-1.7 1.9-1.7h2.3A3.7 3.7 0 0 0 21 10.8C20.9 6.4 17 3 12 3Z",
        dot(7.7, 12.2, 1.35) + dot(10.4, 7.9, 1.35) + dot(15.3, 8.2, 1.35)
    )
    val Wallpaper = AuraGlyph(
        "Wallpaper",
        box(3.0, 4.5, 18.0, 15.0, 3.0) + "M3.6 16.7L8 12.3a1.5 1.5 0 0 1 2.1 0l6.9 6.9M14 16.2l1.7-1.7a1.5 1.5 0 0 1 2.1 0l2.7 2.7",
        dot(15.8, 9.0, 1.7)
    )
    val EdgeLights = AuraGlyph(
        "EdgeLights",
        "M3 8.5V6a3 3 0 0 1 3-3h2.5M15.5 3H18a3 3 0 0 1 3 3v2.5M21 15.5V18a3 3 0 0 1-3 3h-2.5M8.5 21H6a3 3 0 0 1-3-3v-2.5" + box(7.0, 7.0, 10.0, 10.0, 2.5),
        dot(12.0, 12.0, 1.7)
    )
    val Lyrics = AuraGlyph("Lyrics", "M4 6h11M4 18h8", box(3.2, 10.2, 17.6, 3.6, 1.8))
    val Touch = AuraGlyph("Touch", box(7.5, 3.5, 9.0, 17.0, 2.5) + "M4.2 8.8v6.4M19.8 8.8v6.4", dot(12.0, 16.4, 1.4))
    val Fold = AuraGlyph(
        "Fold",
        "M12 5.4v15M12 5.4L5.9 3.7A1.5 1.5 0 0 0 4 5.15v11.7a1.5 1.5 0 0 0 1.1 1.45L12 20.4M12 5.4l6.1-1.7A1.5 1.5 0 0 1 20 5.15v11.7a1.5 1.5 0 0 1-1.1 1.45L12 20.4",
        dot(16.0, 11.3, 1.35)
    )
    val Tent = AuraGlyph("Tent", "M12 4.6L3.4 19.4h17.200L12 4.6ZM10.500 7.200L9 4.600M13.500 7.200L15 4.600", "M12 11.800l-3.300 6.200h6.600Z")
    val Widgets = AuraGlyph("Widgets", box(3.0, 3.0, 8.0, 8.0, 2.4) + box(13.0, 3.0, 8.0, 8.0, 2.4) + box(3.0, 13.0, 8.0, 8.0, 2.4), box(13.6, 13.6, 6.8, 6.8, 2.2))
    val Battery = AuraGlyph("Battery", box(2.5, 7.0, 16.5, 10.0, 3.0) + "M21.6 10.6v2.8", box(5.4, 9.9, 7.0, 4.2, 1.2))
    val Shield = AuraGlyph("Shield", "M12 3l7.500 2.700v5.800c0 4.500-3.100 7.700-7.500 9.500-4.400-1.800-7.500-5-7.500-9.500V5.700ZM12 12.500v3.200", dot(12.0, 10.6, 1.9))
    val About = AuraGlyph("About", dot(12.0, 12.0, 9.0) + "M12 11.300v5.200", dot(12.0, 7.9, 1.25))
    val Connect = AuraGlyph(
        "Connect",
        "M10.2 13.8a4 4 0 0 0 5.65 0l3-3a4 4 0 0 0-5.65-5.65l-.9.9M13.8 10.2a4 4 0 0 0-5.65 0l-3 3a4 4 0 0 0 5.65 5.65l.9-.9"
    )
    /** The light and the background of a player. */
    val Lamp = AuraGlyph("Lamp", "M12 3.2a6.100 6.100 0 0 0-3.700 10.950c.6.500.900 1.100.900 1.800v1.050h5.600v-1.050c0-.700.300-1.300.900-1.800A6.100 6.100 0 0 0 12 3.200ZM10 20.300h4", dot(12.0, 9.3, 2.0))
    val Playlist = AuraGlyph("Playlist", "M4 6h16M4 11h9M4 16h6M18 17.3V10.5l2.5 1", dot(15.9, 17.4, 2.2))

    val Person = AuraGlyph("Person", dot(12.0, 8.0, 4.1) + "M4.4 20.3c.5-4.2 3.6-6.6 7.6-6.6s7.100 2.400 7.6 6.6")
    /** Lyrics a little sooner or later. */
    val Shift = AuraGlyph("Shift", "M8 7.5L3.5 12 8 16.500M16 7.5l4.500 4.500-4.500 4.500", box(11.0, 6.5, 2.0, 11.0, 1.0))
    val Moon = AuraGlyph("Moon", "M19.800 14.200A8.300 8.300 0 1 1 9.800 4.200a6.600 6.600 0 0 0 10 10Z", dot(17.6, 6.4, 1.3))

    // ---- Things
    val Folder = AuraGlyph(
        "Folder",
        "M3 7.5A2.5 2.5 0 0 1 5.5 5h3a2 2 0 0 1 1.5.7l1.3 1.5h7.2A2.5 2.5 0 0 1 21 9.7V17a2.5 2.5 0 0 1-2.5 2.5h-13A2.5 2.5 0 0 1 3 17Z",
        box(6.4, 13.8, 5.4, 2.2, 1.1)
    )
    val Tape = AuraGlyph("Tape", box(2.5, 5.0, 19.0, 14.0, 3.0) + dot(8.0, 11.0, 2.0) + dot(16.0, 11.0, 2.0) + "M7.3 18.8l1.4-2.9h6.6l1.4 2.9", box(10.9, 10.1, 2.2, 1.8, 0.6))
    val RecordPlayer = AuraGlyph("RecordPlayer", box(3.0, 4.0, 18.0, 16.0, 3.0) + dot(10.2, 12.0, 4.6) + "M17.8 7.5v5.3l-2.3 3.4", dot(10.2, 12.0, 1.5))
    val Record = AuraGlyph("Record", dot(12.0, 12.0, 9.0) + "M12 6.7a5.3 5.3 0 0 1 5.3 5.3M12 17.3A5.3 5.3 0 0 1 6.7 12", dot(12.0, 12.0, 2.2))
    val Clock = AuraGlyph("Clock", dot(12.0, 12.0, 9.0) + "M12 7v5l3.3 2", dot(8.6, 15.2, 1.25))
    val Sound = AuraGlyph(
        "Sound",
        "M16.7 9.2a4 4 0 0 1 0 5.6M19.2 6.7a7.5 7.5 0 0 1 0 10.6M4 10v4a1 1 0 0 0 1 1h2.6l4 3.5a.9.9 0 0 0 1.5-.7V6.2a.9.9 0 0 0-1.5-.7L7.6 9H5a1 1 0 0 0-1 1Z"
    )
    val Microphone = AuraGlyph("Microphone", box(9.0, 3.0, 6.0, 11.0, 3.0) + "M5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v3", dot(12.0, 7.0, 1.2))
    val Phone = AuraGlyph("Phone", box(6.5, 2.5, 11.0, 19.0, 3.0), box(10.2, 17.2, 3.6, 1.7, 0.85))
    val Sliders = AuraGlyph("Sliders", "M4 7.5h7.6M17 7.5h3M4 16.5h3M12.4 16.5H20" + dot(14.3, 7.5, 2.4), dot(9.7, 16.5, 2.9))
    val Surprise = AuraGlyph(
        "Surprise",
        "M10.5 4.5c.7 4.3 2.2 5.8 6.5 6.5-4.3.7-5.8 2.2-6.5 6.5-.7-4.3-2.2-5.8-6.5-6.5 4.3-.7 5.8-2.2 6.5-6.5Z",
        dot(18.6, 5.2, 1.5) + dot(18.0, 18.6, 1.9)
    )
    val Photo = AuraGlyph("Photo", "M4.5 8H7l1.2-2a2 2 0 0 1 1.7-1h4.2a2 2 0 0 1 1.7 1L17 8h2.5A1.5 1.5 0 0 1 21 9.5v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-8A1.5 1.5 0 0 1 4.5 8Z" + dot(12.0, 13.3, 3.2), dot(12.0, 13.3, 1.2))

    // ---- Actions
    private const val HEART = "M12 20C7 16.5 3.5 13.3 3.5 9.3A4.6 4.6 0 0 1 8.1 4.7c1.6 0 3 .8 3.9 2.1.9-1.3 2.3-2.1 3.9-2.1a4.6 4.6 0 0 1 4.6 4.6c0 4-3.5 7.2-8.5 10.7Z"
    private const val PLAY = "M8 6.2v11.6a.7.7 0 0 0 1.07.6l9-5.8a.7.7 0 0 0 0-1.2l-9-5.8A.7.7 0 0 0 8 6.2Z"

    val Heart = AuraGlyph("Heart", HEART)
    val HeartFilled = AuraGlyph("HeartFilled", HEART, HEART)
    val Plus = AuraGlyph("Plus", "M12 5v14M5 12h14")
    val Minus = AuraGlyph("Minus", "M5 12h14")
    val Trash = AuraGlyph(
        "Trash",
        "M4.5 7h15M9.5 7V5.5A1.5 1.5 0 0 1 11 4h2a1.5 1.5 0 0 1 1.5 1.5V7M6.5 7l.8 11.2a2 2 0 0 0 2 1.8h5.4a2 2 0 0 0 2-1.8L17.5 7M10.4 11v5M13.6 11v5"
    )
    val Pencil = AuraGlyph("Pencil", "M4.5 19.5l.9-4L15.8 5.1a1.7 1.7 0 0 1 2.4 0l.7.7a1.7 1.7 0 0 1 0 2.4L8.5 18.6ZM13.8 7.1l3.1 3.1")
    val Copy = AuraGlyph("Copy", box(8.5, 8.5, 12.0, 12.0, 2.5) + "M5.5 15.5A2 2 0 0 1 3.5 13.5V6A2.5 2.5 0 0 1 6 3.5h7.5a2 2 0 0 1 2 2")
    val Paste = AuraGlyph("Paste", "M9 5H7.5A2.5 2.5 0 0 0 5 7.5V18a2.5 2.5 0 0 0 2.5 2.5h9A2.5 2.5 0 0 0 19 18V7.5A2.5 2.5 0 0 0 16.5 5H15M9 12h6M9 16h4", box(9.0, 3.0, 6.0, 4.0, 1.5))
    val OpenOutside = AuraGlyph("OpenOutside", "M13.5 4.5h6v6M19 5l-8 8M10 5.5H7A2.5 2.5 0 0 0 4.5 8v9A2.5 2.5 0 0 0 7 19.5h9a2.5 2.5 0 0 0 2.5-2.5v-3")
    val Check = AuraGlyph("Check", "M5 12.7l4.5 4.4L19 7.3")
    val Chevron = AuraGlyph("Chevron", "M9.5 5.5L16 12l-6.5 6.5")
    val Back = AuraGlyph("Back", "M20 12H4.5M11 5.5L4.5 12l6.5 6.5")
    val Close = AuraGlyph("Close", "M6 6l12 12M18 6L6 18")
    val Search = AuraGlyph("Search", dot(10.5, 10.5, 6.5) + "M15.3 15.3l5.2 5.2")
    val Shuffle = AuraGlyph(
        "Shuffle",
        "M3.5 7.5h2.7a4 4 0 0 1 3.3 1.8l3.7 5.4a4 4 0 0 0 3.3 1.8h4M3.5 16.5h2.7a4 4 0 0 0 3.3-1.8M13.2 9.3a4 4 0 0 1 3.3-1.8h4M17.9 4.9l2.6 2.6-2.6 2.6M17.9 13.9l2.6 2.6-2.6 2.6"
    )
    val Play = AuraGlyph("Play", PLAY, PLAY)
    val Pause = AuraGlyph("Pause", "", box(6.2, 5.0, 4.0, 14.0, 1.3) + box(13.8, 5.0, 4.0, 14.0, 1.3))
    val Next = AuraGlyph("Next", "M18.5 6v12", "M6 7v10a1 1 0 0 0 1.55.83l7.5-5a1 1 0 0 0 0-1.66l-7.5-5A1 1 0 0 0 6 7Z")
    val Previous = AuraGlyph("Previous", "M5.5 6v12", "M18 7v10a1 1 0 0 1-1.55.83l-7.5-5a1 1 0 0 1 0-1.66l7.5-5A1 1 0 0 1 18 7Z")
}
