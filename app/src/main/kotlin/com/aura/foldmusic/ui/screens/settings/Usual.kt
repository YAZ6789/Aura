package com.aura.foldmusic.ui.screens.settings

import com.aura.foldmusic.models.GlowSettings

/** The spots where the sliders catch besides their ends: what Aura starts with, and the middle where that says something. */
internal object Usual {
    private val fresh = GlowSettings()
    val brightness = listOf(fresh.intensity.toFloat())
    val size = listOf(fresh.thickness.toFloat())
    val speed = listOf(fresh.speed.toFloat())
    val feel = listOf(0.5f)
    val sensitivity = listOf(fresh.kickSensitivity.toFloat())
    val corners = listOf(fresh.unfoldedCornerRadius.toFloat())
    val wallpaper = listOf(fresh.wallpaperStrength.toFloat())
    val battery = listOf(fresh.lowBatteryThreshold.toFloat())
    val lyricsInTime = listOf(0f)
    val lightness = listOf(0.60f)
}
