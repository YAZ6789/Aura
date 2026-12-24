package com.aura.foldmusic.ui.screens.settings

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.CuratedWallpaper
import com.aura.foldmusic.models.MotionWallpaperPreset
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.models.StageClockStyle
import com.aura.foldmusic.models.WallpaperCatalog
import com.aura.foldmusic.models.WallpaperPieces
import com.aura.foldmusic.models.WallpaperCategory
import com.aura.foldmusic.rendering.AgslMotionBackdrop
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.selectCuratedWallpaper
import com.aura.foldmusic.services.toggleFavoriteWallpaper
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraAsyncImage
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons

private const val FAVORITES = "Favorites"
private const val MOVING = "Moving"

/** A wallpaper you can pick and like, whichever kind it is. */
private sealed interface Paperlike {
    val id: String
    val title: String

    class Moving(val preset: MotionWallpaperPreset) : Paperlike {
        override val id get() = preset.name
        override val title get() = preset.title
    }

    class Photo(val photo: CuratedWallpaper) : Paperlike {
        override val id get() = photo.id
        override val title get() = photo.title
    }
}

private val everyWallpaper: List<Paperlike> by lazy { MotionWallpaperPreset.entries.map { Paperlike.Moving(it) } + WallpaperCatalog.all.map { Paperlike.Photo(it) } }

@Composable
internal fun WallpapersPage(state: AuraUiState, controller: AuraController, onPickCustomWallpaper: () -> Unit) {
    val gs = state.glowSettings
    val kit = LocalKit.current
    val selected: Paperlike? = when (gs.backgroundMode) {
        StageBackgroundMode.MOTION_WALLPAPER -> everyWallpaper.first { it.id == gs.motionWallpaper.name }
        StageBackgroundMode.CURATED_WALLPAPER -> everyWallpaper.firstOrNull { it.id == gs.selectedCuratedWallpaperId }
        else -> null
    }

    // The one you're using, large and moving
    Box(Modifier.findable("wallpaper").padding(horizontal = Edge).padding(top = 8.dp).fillMaxWidth().aspectRatio(1.55f).clip(RoundedCornerShape(24.dp)).background(Paper.Raised)) {
        Crossfade(Triple(gs.backgroundMode, selected?.id, gs.customWallpaperUri), animationSpec = tween(350), label = "wallpaper") { (mode, id, uri) ->
            when (mode) {
                StageBackgroundMode.ALBUM_ART_MOTION -> ColorField(state.albumPalette, state.isPlaying, Modifier.fillMaxSize())
                StageBackgroundMode.CUSTOM_IMAGE -> AuraAsyncImage(uri, null, modifier = Modifier.fillMaxSize())
                else -> when (val w = everyWallpaper.firstOrNull { it.id == id }) {
                    is Paperlike.Moving -> AgslMotionBackdrop(
                        if (gs.wallpaperTintWithGlowColors) state.activeGlowColors else w.preset.previewColors,
                        w.preset.presetIndex, modifier = Modifier.fillMaxSize(), pieces = gs.wallpaperPieces.amount, strength = gs.wallpaperStrength.toFloat()
                    )
                    is Paperlike.Photo -> AuraAsyncImage(w.photo.thumbnailUrl, null, modifier = Modifier.fillMaxSize())
                    null -> Unit
                }
            }
        }
        if (gs.backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION) Box(Modifier.align(Alignment.Center)) { ArtThumb(state.currentArtwork, 116.dp, 16.dp) }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(90.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)))))
        Text(gs.wallpaperName(), color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.BottomStart).padding(18.dp))
        if (selected != null) HeartButton(selected.id in gs.favoriteWallpapers, selected.title, Modifier.align(Alignment.BottomEnd).padding(6.dp)) { controller.toggleFavoriteWallpaper(selected.id) }
    }

    Row(Modifier.padding(horizontal = Edge).padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SourceTile("Album cover", gs.backgroundMode == StageBackgroundMode.ALBUM_ART_MOTION, Modifier.weight(1f), { ArtThumb(state.currentArtwork, 44.dp, 10.dp) }) {
            controller.updateGlowSettings { it.copy(backgroundMode = StageBackgroundMode.ALBUM_ART_MOTION) }
        }
        SourceTile("Your photo", gs.backgroundMode == StageBackgroundMode.CUSTOM_IMAGE, Modifier.weight(1f), {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(Paper.Base), contentAlignment = Alignment.Center) {
                if (gs.customWallpaperUri != null) AuraAsyncImage(gs.customWallpaperUri, null, modifier = Modifier.fillMaxSize())
                else AuraIcon(AuraIcons.Photo, null, tint = Paper.Ink, accent = kit.accent)
            }
        }) {
            // First tap uses the photo you already chose; tapping it again picks another
            if (gs.customWallpaperUri != null && gs.backgroundMode != StageBackgroundMode.CUSTOM_IMAGE) controller.updateGlowSettings { it.copy(backgroundMode = StageBackgroundMode.CUSTOM_IMAGE) }
            else onPickCustomWallpaper()
        }
    }

    if (selected is Paperlike.Moving) Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SliderRow("wallStrength", "Strength", gs.wallpaperStrength.toFloat(), 0.25f..1f, Usual.wallpaper) { v -> controller.updateGlowSettings { it.copy(wallpaperStrength = v.toDouble()) } }
        if (selected.preset.hasPieces) Column(Modifier.findable("pieces"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Label("Floating pieces", Modifier.padding(horizontal = Edge))
            Segments(WallpaperPieces.entries.map { it to it.title }, gs.wallpaperPieces) { v -> controller.updateGlowSettings { it.copy(wallpaperPieces = v) } }
        }
    }

    // Favorites come first once there are some
    val liked = everyWallpaper.filter { it.id in gs.favoriteWallpapers }
    var shelf by remember {
        mutableStateOf(
            when {
                liked.isNotEmpty() -> FAVORITES
                selected is Paperlike.Photo -> selected.photo.category.title
                else -> MOVING
            }
        )
    }
    LaunchedEffect(liked.isEmpty()) { if (liked.isEmpty() && shelf == FAVORITES) shelf = MOVING }
    val shelves = (if (liked.isNotEmpty()) listOf(FAVORITES) else emptyList()) + MOVING + WallpaperCategory.entries.filter { it != WallpaperCategory.ALL }.map { it.title }

    Row(Modifier.padding(top = 26.dp, bottom = 14.dp).horizontalScroll(rememberScrollState()).padding(horizontal = Edge), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        shelves.forEach { name ->
            val sel = name == shelf
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(if (sel) Paper.Ink else Paper.Raised)
                    .selectable(sel, role = Role.Tab) { kit.mark(); shelf = name }.padding(horizontal = 16.dp)
            ) { Text(if (name == WallpaperCategory.LIGHT.title) "Light" else name, color = if (sel) Paper.Base else Paper.Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
        }
    }

    val shown = when (shelf) {
        FAVORITES -> liked
        MOVING -> everyWallpaper.filter { it is Paperlike.Moving }
        else -> everyWallpaper.filter { it is Paperlike.Photo && it.photo.category.title == shelf }
    }
    var all by remember(shelf) { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = Edge), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        shown.take(if (all) shown.size else 6).chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { w ->
                    WallpaperTile(w, w.id == selected?.id, w.id in gs.favoriteWallpapers, Modifier.weight(1f), { controller.toggleFavoriteWallpaper(w.id) }) {
                        kit.mark()
                        when (w) {
                            is Paperlike.Moving -> controller.updateGlowSettings { it.copy(motionWallpaper = w.preset, backgroundMode = StageBackgroundMode.MOTION_WALLPAPER) }
                            is Paperlike.Photo -> controller.selectCuratedWallpaper(w.photo)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (!all && shown.size > 6) PillButton("Show all ${shown.size}", Modifier.fillMaxWidth(), strong = false) { all = true }
    }

    Group("On top of it") {
        SwitchRow("tint", "Tint with the song's colors", on = gs.wallpaperTintWithGlowColors) { v -> controller.updateGlowSettings { it.copy(wallpaperTintWithGlowColors = v) } }
        Column(Modifier.findable("clock").padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Label("Clock", Modifier.padding(horizontal = Edge))
            Segments(listOf(StageClockStyle.PILL to "Small", StageClockStyle.EDITORIAL to "Large", StageClockStyle.HIDDEN to "Hidden"), gs.stageClockStyle) { c -> controller.updateGlowSettings { it.copy(stageClockStyle = c) } }
        }
    }
}

@Composable
private fun SourceTile(title: String, selected: Boolean, modifier: Modifier, picture: @Composable () -> Unit, onClick: () -> Unit) {
    val kit = LocalKit.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.pickable(selected, 18.dp) { kit.mark(); onClick() }.height(64.dp).padding(horizontal = 10.dp)
    ) {
        picture()
        Text(title, color = Paper.Ink, fontSize = 16.sp, maxLines = 1)
    }
}

@Composable
private fun WallpaperTile(w: Paperlike, selected: Boolean, liked: Boolean, modifier: Modifier, onHeart: () -> Unit, onPick: () -> Unit) {
    val kit = LocalKit.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1.3f).clip(RoundedCornerShape(18.dp)).background(Paper.Raised)
                .selectable(selected, role = Role.RadioButton, onClick = onPick)
                .semantics { contentDescription = w.title }
        ) {
            when (w) {
                is Paperlike.Moving -> MovingDrawing(w.preset)
                is Paperlike.Photo -> AuraAsyncImage(w.photo.thumbnailUrl, null, modifier = Modifier.fillMaxSize())
            }
            if (selected) Box(Modifier.fillMaxSize().border(3.dp, kit.accent, RoundedCornerShape(18.dp)))
            HeartButton(liked, w.title, Modifier.align(Alignment.BottomEnd), onHeart)
        }
        Text(w.title, color = if (selected) Paper.Ink else Paper.Soft, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
    }
}

/** The colors of a moving wallpaper, standing still. */
@Composable
internal fun MovingDrawing(preset: MotionWallpaperPreset, modifier: Modifier = Modifier) {
    val c = preset.previewColors.map { it.composeColor }
    Box(modifier.fillMaxSize().background(Brush.linearGradient(listOf(c[3], c[2], c[0], c[1]))).background(Brush.verticalGradient(listOf(Color.Transparent, c[3].copy(alpha = 0.7f)))))
}

/** Pops when you like something. */
@Composable
private fun HeartButton(liked: Boolean, title: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val kit = LocalKit.current
    val pop = remember { Animatable(1f) }
    var pressed by remember { mutableStateOf(0) }
    LaunchedEffect(pressed) {
        if (pressed > 0) { pop.snapTo(0.6f); pop.animateTo(1f, spring(0.38f, 420f)) }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button) { pressed++; kit.toggle(!liked); onClick() }
            .semantics { contentDescription = if (liked) "Remove $title from favorites" else "Add $title to favorites" }
    ) {
        AuraIcon(AuraIcons.HeartFilled, null, Modifier.scale(pop.value * 1.06f), Color.Black.copy(alpha = 0.28f), size = 25.dp)
        AuraIcon(if (liked) AuraIcons.HeartFilled else AuraIcons.Heart, null, Modifier.scale(pop.value), if (liked) Color(0xFFFF6B6B) else Color.White, size = 23.dp)
    }
}
