package com.aura.foldmusic.services

import com.aura.foldmusic.models.BeatReactivityMode
import com.aura.foldmusic.models.ColorLab
import com.aura.foldmusic.models.GlowEdgeMask
import com.aura.foldmusic.models.GlowMotionStyle
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.InnerScreen
import com.aura.foldmusic.models.RGBColor

/** The own light of [screen], fitting the time it comes from, made of what is chosen for the big player. */
internal fun GlowSettings.eraLight(screen: InnerScreen) = when (screen) {
    // The lamp of a music room: one calm glow that breathes with the bass
    InnerScreen.RECORD -> copy(motionStyle = GlowMotionStyle.HALO, edgeMask = GlowEdgeMask.ALL_FOUR, intensity = 1.15, thickness = 0.55, feel = 0.8, speed = 0.4, beatReactivityMode = BeatReactivityMode.BASS)
    // Aqua: slow, watery, and never louder than the window
    InnerScreen.ITUNES -> copy(motionStyle = GlowMotionStyle.LIQUID, edgeMask = GlowEdgeMask.ALL_FOUR, intensity = if (libraryDark) 0.70 else 0.85, thickness = 0.28, feel = 0.7, speed = 0.45, beatReactivityMode = BeatReactivityMode.BEAT)
    // The level lamps of a stereo
    InnerScreen.TAPE -> copy(motionStyle = GlowMotionStyle.EQUALIZER, edgeMask = GlowEdgeMask.ALL_FOUR, intensity = 1.2, thickness = 0.40, feel = 0.0, speed = 0.65, beatReactivityMode = BeatReactivityMode.BEAT)
    else -> this
}

/** The [colors] of the music as that light shows them. */
internal fun GlowSettings.eraColors(screen: InnerScreen, colors: List<RGBColor>): List<RGBColor> = when (screen) {
    // Lamplight, with one wave in the color of the song
    InnerScreen.RECORD -> LAMP + ColorLab.toLch(colors.firstOrNull() ?: LAMP[0]).let { ColorLab.fromLch(0.70, it.c.coerceIn(0.08, 0.16), it.h) }
    InnerScreen.ITUNES -> colors.map { c -> ColorLab.toLch(c).let { if (libraryDark) ColorLab.fromLch(0.46, it.c.coerceIn(0.08, 0.20), it.h) else ColorLab.fromLch(0.80, it.c.coerceIn(0.06, 0.12), it.h) } }
    InnerScreen.TAPE -> LEVELS
    else -> colors
}

private val LAMP = listOf(RGBColor.fromHex(0xFFB054), RGBColor.fromHex(0xFF8A3C), RGBColor.fromHex(0xFFCF7A))
private val LEVELS = listOf(RGBColor.fromHex(0x3DF07A), RGBColor.fromHex(0xB6F03D), RGBColor.fromHex(0xFFC531), RGBColor.fromHex(0xFF4A2E))
