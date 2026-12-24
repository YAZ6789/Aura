package com.aura.foldmusic.ui.screens.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.GlowMotionStyle
import com.aura.foldmusic.models.MotionWallpaperPreset
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState

/** The background and the edge lights of the mini player: in Settings, and on the player itself behind its lamp button. */
@Composable
internal fun MiniLooks(state: AuraUiState, controller: AuraController) {
    val gs = state.glowSettings
    Group("Background") {
        Column(Modifier.findable("miniBackground"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Segments(listOf(null to "Inner screen", StageBackgroundMode.ALBUM_ART_MOTION to "Album cover", StageBackgroundMode.MOTION_WALLPAPER to "Moving"), gs.miniBackground) { m ->
                controller.updateGlowSettings { it.copy(miniBackground = m) }
            }
            if (gs.miniBackground == null) Note("The same as on the inner screen: ${gs.wallpaperName()}", Modifier.padding(horizontal = Edge), maxLines = 2)
            if (gs.miniBackground == StageBackgroundMode.MOTION_WALLPAPER) MovingRow(gs.miniWallpaper) { w -> controller.updateGlowSettings { it.copy(miniWallpaper = w) } }
        }
        SwitchRow("miniMoves", "Moving background", "Off, it stands still, and so does the cover", gs.miniMoves) { v -> controller.updateGlowSettings { it.copy(miniMoves = v) } }
    }
    Group("Edge lighting") {
        SwitchRow("miniLights", "Edge lights on the outer screen", "Around the mini player only", gs.miniLights) { v -> controller.updateGlowSettings { it.copy(miniLights = v) } }
        if (gs.miniLights) Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Chips(GlowMotionStyle.entries.map { it to it.title }, gs.miniLightStyle ?: gs.motionStyle) { s -> controller.updateGlowSettings { it.copy(miniLightStyle = s) } }
            SliderRow("miniBrightness", "Brightness", gs.miniLightStrength.toFloat(), 0.15f..1.25f, Usual.brightness) { v -> controller.updateGlowSettings { it.copy(miniLightStrength = v.toDouble()) } }
        }
    }
}

/** The moving wallpapers in one row, the chosen one in view. */
@Composable
private fun MovingRow(selected: MotionWallpaperPreset, onPick: (MotionWallpaperPreset) -> Unit) {
    val kit = LocalKit.current
    LazyRow(
        state = rememberLazyListState((selected.ordinal - 1).coerceAtLeast(0)),
        contentPadding = PaddingValues(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(MotionWallpaperPreset.entries, key = { it.name }) { w ->
            val chosen = w == selected
            Column(
                Modifier.width(104.dp).selectable(chosen, role = Role.RadioButton) { kit.mark(); onPick(w) },
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val shape = RoundedCornerShape(14.dp)
                Box(Modifier.height(68.dp).clip(shape).then(if (chosen) Modifier.border(3.dp, kit.accent, shape) else Modifier)) { MovingDrawing(w) }
                Text(w.title, color = if (chosen) Paper.Ink else Paper.Soft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
