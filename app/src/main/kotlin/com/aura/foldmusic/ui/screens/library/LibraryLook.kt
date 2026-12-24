package com.aura.foldmusic.ui.screens.library

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.R

// The two looks of the window: the brushed metal it is known for, and the same window in graphite for the night

private fun colors(vararg c: Long): List<Color> = c.map { Color(it) }

/** From light to shadow over a rounded surface, with the hard edge across the middle that makes it look polished. */
private fun polished(top: Long, above: Long, below: Long, bottom: Long) = Brush.verticalGradient(0f to Color(top), 0.5f to Color(above), 0.52f to Color(below), 1f to Color(bottom))

@Immutable
internal class LibraryLook(
    val dark: Boolean,
    val ink: Color, val inkSoft: Color, val paper: Color, val paperLow: Color, val stripe: Color, val source: Color, val heading: Color, val line: Color, val groove: Color, val accent: Color,
    /** The body: its metal, what is written on it, and how strongly light catches on its edges. */
    val metal: Brush, val metalInk: Color, val etched: Shadow, val gleam: Float,
    val lcd: Brush, val lcdInk: Color, val lcdSoft: Color, val lcdRim: Color,
    val key: Brush, val keyDown: Brush, val keyRim: Color, val keyOn: Brush,
    /** A round button from the outside in: its well, the ring in it, and the dome. */
    val well: Brush, val ring: Brush, val dome: List<Color>, val domeGloss: Float, val domeInk: Color,
    val header: Brush, val headerSorted: Brush, val headerInk: Color, val bar: Brush, val foot: Brush, val split: Brush,
    val field: Color, val fieldRim: Color, val track: Brush,
    val note: Brush, val noteInk: Color, val noteRim: Color, val card: Brush
)

internal val ClassicLook = LibraryLook(
    dark = false,
    ink = Color(0xFF1B1D20), inkSoft = Color(0xFF5F666E), paper = Color.White, paperLow = Color(0xFFF1F4F8), stripe = Color(0xFFEDF3FE), source = Color(0xFFE2E9F3), heading = Color(0xFF55657C),
    line = Color(0xFFB4B9C0), groove = Color(0xFF8D949D), accent = Color(0xFF2C73D0),
    metal = Brush.verticalGradient(0f to Color(0xFFD6D8DA), 0.16f to Color(0xFFBCBFC2), 0.8f to Color(0xFFB3B6BA), 1f to Color(0xFF9EA2A6)),
    metalInk = Color(0xFF2E3033), etched = Shadow(Color.White.copy(alpha = 0.75f), Offset(0f, 2f), 0f), gleam = 1f,
    lcd = Brush.verticalGradient(0f to Color(0xFFE4E8CB), 0.5f to Color(0xFFEDF0DA), 0.51f to Color(0xFFDDE2C2), 1f to Color(0xFFE9ECD3)),
    lcdInk = Color(0xFF2A2F1F), lcdSoft = Color(0xFF5C6349), lcdRim = Color(0xFF6E7360),
    key = polished(0xFFFEFEFE, 0xFFE6E8EA, 0xFFD5D8DB, 0xFFEDEEEF), keyDown = Brush.verticalGradient(colors(0xFF8E949B, 0xFFB4B9BF)), keyRim = Color(0xFF777C82), keyOn = Brush.verticalGradient(colors(0xFF6E757D, 0xFF969DA5)),
    well = Brush.verticalGradient(colors(0xFF6F7378, 0xFFF4F5F6)), ring = Brush.verticalGradient(colors(0xFF43474C, 0xFF8B8F94)), dome = colors(0xFFFFFFFF, 0xFFE3E5E7, 0xFFC6C9CC, 0xFFF3F4F5), domeGloss = 0.95f, domeInk = Color(0xFF33373C),
    header = polished(0xFFFDFDFD, 0xFFEEF0F2, 0xFFDFE2E6, 0xFFEBEDF0), headerSorted = polished(0xFFD9E8FA, 0xFFA9CBF2, 0xFF8DB9EB, 0xFFBBDBFA), headerInk = Color(0xFF33507A),
    bar = Brush.verticalGradient(colors(0xFFFAFBFC, 0xFFDFE3E8)), foot = Brush.verticalGradient(colors(0xFFD9DCDF, 0xFFB4B8BD)), split = Brush.verticalGradient(colors(0xFFE4E6E9, 0xFFA9AEB4)),
    field = Color.White, fieldRim = Color(0xFF7E8389), track = Brush.horizontalGradient(colors(0xFFD5D9DE, 0xFFF7F8F9, 0xFFEDEFF1)),
    note = Brush.verticalGradient(colors(0xFFFFF7D6, 0xFFFBEBB0)), noteInk = Color(0xFF4A3B08), noteRim = Color(0xFFCDB569), card = Brush.verticalGradient(colors(0xFFF3F7FD, 0xFFDCE7F6))
)

/** The lamp behind the display is on now, so its letters shine instead of its glass. */
internal val DarkLook = LibraryLook(
    dark = true,
    ink = Color(0xFFF0F1F3), inkSoft = Color(0xFFA9AFB7), paper = Color(0xFF1B1C1F), paperLow = Color(0xFF141517), stripe = Color(0xFF232529), source = Color(0xFF25282D), heading = Color(0xFF94A0B1),
    line = Color(0xFF3C4046), groove = Color(0xFF0C0D0F), accent = Color(0xFF6FB0FA),
    metal = Brush.verticalGradient(0f to Color(0xFF55585D), 0.16f to Color(0xFF43464A), 0.8f to Color(0xFF37393D), 1f to Color(0xFF292B2E)),
    metalInk = Color(0xFFE6E8EB), etched = Shadow(Color.Black.copy(alpha = 0.80f), Offset(0f, -2f), 0f), gleam = 0.20f,
    lcd = Brush.verticalGradient(0f to Color(0xFF161C0E), 0.5f to Color(0xFF1F2814), 0.51f to Color(0xFF18200F), 1f to Color(0xFF232D17)),
    lcdInk = Color(0xFFDDF3A8), lcdSoft = Color(0xFFA5BA78), lcdRim = Color(0xFF0B0E07),
    key = polished(0xFF7A7E84, 0xFF5B5F64, 0xFF4B4E53, 0xFF5E6267), keyDown = Brush.verticalGradient(colors(0xFF26282B, 0xFF3A3D41)), keyRim = Color(0xFF131416), keyOn = Brush.verticalGradient(colors(0xFF1F2124, 0xFF34373B)),
    well = Brush.verticalGradient(colors(0xFF141517, 0xFF6A6E74)), ring = Brush.verticalGradient(colors(0xFF08090A, 0xFF34373B)), dome = colors(0xFF8A8E95, 0xFF5F6368, 0xFF484B50, 0xFF6B6F75), domeGloss = 0.42f, domeInk = Color(0xFFF3F4F6),
    header = polished(0xFF54575C, 0xFF44474B, 0xFF393C40, 0xFF44474C), headerSorted = polished(0xFF5F83B2, 0xFF446793, 0xFF365884, 0xFF4B72A3), headerInk = Color(0xFFDCEBFF),
    bar = Brush.verticalGradient(colors(0xFF45484D, 0xFF303337)), foot = Brush.verticalGradient(colors(0xFF484B50, 0xFF2D2F33)), split = Brush.verticalGradient(colors(0xFF54575C, 0xFF25272A)),
    field = Color(0xFF1A1B1E), fieldRim = Color(0xFF0D0E10), track = Brush.horizontalGradient(colors(0xFF141517, 0xFF26282B, 0xFF1F2124)),
    note = Brush.verticalGradient(colors(0xFF4E431C, 0xFF3D3413)), noteInk = Color(0xFFFBEBB0), noteRim = Color(0xFF241E08), card = Brush.verticalGradient(colors(0xFF33383F, 0xFF25282D))
)

internal val LocalLook = staticCompositionLocalOf { ClassicLook }

internal val Ink: Color @Composable @ReadOnlyComposable get() = LocalLook.current.ink
internal val InkSoft: Color @Composable @ReadOnlyComposable get() = LocalLook.current.inkSoft
internal val MetalInk: Color @Composable @ReadOnlyComposable get() = LocalLook.current.metalInk
internal val LcdInk: Color @Composable @ReadOnlyComposable get() = LocalLook.current.lcdInk
internal val LcdSoft: Color @Composable @ReadOnlyComposable get() = LocalLook.current.lcdSoft
internal val Etched: Shadow @Composable @ReadOnlyComposable get() = LocalLook.current.etched

/** What is chosen is the same blue in both. */
internal val BlueSelection = Brush.verticalGradient(colors(0xFF4F95E4, 0xFF2C73D0, 0xFF1C58B4))

/** A line along the bottom of a bar. */
@Composable
internal fun Modifier.underlined(color: Color = LocalLook.current.line) = drawBehind { drawLine(color, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
