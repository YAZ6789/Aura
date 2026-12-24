package com.aura.foldmusic.services

import com.aura.foldmusic.models.ColorMix
import com.aura.foldmusic.models.CuratedWallpaper
import com.aura.foldmusic.models.GlowColorMode
import com.aura.foldmusic.models.GlowColorPreset
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.StageBackgroundMode
import kotlinx.coroutines.flow.map

fun AuraController.shuffleRandomGlowColors() {
    updateGlowSettings {
        it.copy(
            colorMode = GlowColorMode.RANDOM,
            randomColors = GlowSettings.generateHarmoniousRandomPalette()
        )
    }
}

fun AuraController.applyGlowPreset(preset: GlowColorPreset) {
    updateGlowSettings {
        it.copy(colorMode = GlowColorMode.CUSTOM, customColors = preset.colors)
    }
}

/** Saves four colors as a named mix (replacing one with the same id) and starts using it. */
fun AuraController.saveMix(mix: ColorMix) = updateGlowSettings {
    it.copy(
        savedMixes = if (it.savedMixes.any { m -> m.id == mix.id }) it.savedMixes.map { m -> if (m.id == mix.id) mix else m } else it.savedMixes + mix,
        colorMode = GlowColorMode.CUSTOM,
        customColors = mix.colors
    )
}

fun AuraController.deleteMix(id: String) = updateGlowSettings { it.copy(savedMixes = it.savedMixes.filterNot { m -> m.id == id }) }

fun AuraController.toggleFavoriteWallpaper(id: String) = updateGlowSettings {
    it.copy(favoriteWallpapers = if (id in it.favoriteWallpapers) it.favoriteWallpapers - id else it.favoriteWallpapers + id)
}

fun AuraController.selectCuratedWallpaper(wallpaper: CuratedWallpaper) {
    updateGlowSettings {
        it.copy(
            selectedCuratedWallpaperId = wallpaper.id,
            backgroundMode = StageBackgroundMode.CURATED_WALLPAPER
        )
    }
}
