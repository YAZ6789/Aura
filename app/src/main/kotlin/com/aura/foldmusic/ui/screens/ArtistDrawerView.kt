package com.aura.foldmusic.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AudioSpectrumView
import com.aura.foldmusic.ui.components.AuraAsyncImage
import com.aura.foldmusic.ui.components.GlassCircleButton

@Composable
fun ArtistDrawerView(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val profile = state.currentArtistProfile
    val track = state.currentTrack
    val artistName = profile?.stylizedName ?: track?.artist ?: "Artist"
    val accent = state.activeGlowColors.firstOrNull()?.composeColor ?: Color(0xFF38BDF8)
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .background(Color(0xFF121216).copy(alpha = 0.92f))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), shape)
            .verticalScroll(rememberScrollState())
    ) {
        // Hero Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            val bmp = state.currentArtwork
            when {
                bmp != null && !bmp.isRecycled -> {
                    Image(
                        bitmap = remember(bmp) { bmp.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !profile?.heroArtworkUrl.isNullOrBlank() -> {
                    AuraAsyncImage(
                        model = profile?.heroArtworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Brush.linearGradient(state.activeGlowColors.map { it.composeColor }))
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.35f),
                            0.35f to Color.Transparent,
                            0.94f to Color(0xFF121216).copy(alpha = 0.96f),
                            1f to Color(0xFF121216)
                        )
                    )
            )

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .align(Alignment.TopCenter)
            ) {
                GlassCircleButton(
                    icon = Icons.Rounded.FolderOpen,
                    contentDescription = "Open Local Audio",
                    size = 32.dp,
                    iconSize = 15.dp,
                    onClick = onImportLocalAudio
                )
                if (onClose != null) {
                    GlassCircleButton(
                        icon = Icons.Rounded.ChevronLeft,
                        contentDescription = "Close Artist Drawer",
                        size = 32.dp,
                        iconSize = 16.dp,
                        onClick = onClose
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp, start = 16.dp, end = 16.dp)
            ) {
                Text(
                    text = artistName,
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Light,
                    fontFamily = FontFamily.Serif,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                profile?.metadataLine?.takeIf { it.isNotBlank() }?.let { meta ->
                    Text(
                        text = meta,
                        color = Color.White.copy(alpha = 0.64f),
                        fontSize = 11.5.sp
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    GlassCircleButton(
                        icon = Icons.Rounded.Palette,
                        size = 34.dp,
                        iconSize = 15.dp,
                        onClick = { controller.openSettings(SettingsCategory.EDGE_LIGHTING) }
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable { controller.togglePlayPause() }
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    GlassCircleButton(
                        icon = Icons.Rounded.AutoAwesome,
                        size = 34.dp,
                        iconSize = 15.dp,
                        onClick = { controller.shuffleRandomGlowColors() }
                    )
                }
            }
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            // Latest Release Card
            profile?.latestRelease?.let { latest ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                        .clickable { if (!state.isPlaying) controller.togglePlayPause() }
                        .padding(10.dp)
                ) {
                    AuraAsyncImage(
                        model = latest.artworkUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(latest.releaseDate, color = Color.White.copy(alpha = 0.50f), fontSize = 10.5.sp)
                        Text(latest.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(latest.subtitle, color = Color.White.copy(alpha = 0.56f), fontSize = 11.sp)
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.20f))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = accent, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Top Songs
            if (!profile?.topSongs.isNullOrEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Top Songs", color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    profile!!.topSongs.forEach { song ->
                        val isCurrent = song.title.equals(state.currentTrack?.title, ignoreCase = true)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isCurrent) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            AuraAsyncImage(
                                model = song.artworkUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White.copy(alpha = 0.10f))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = if (isCurrent) accent else Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.album} · ${song.year}",
                                    color = Color.White.copy(alpha = 0.54f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isCurrent) {
                                AudioSpectrumView(
                                    bands = state.spectrumBands,
                                    colors = state.activeGlowColors,
                                    isPlaying = state.isPlaying,
                                    barCount = 4,
                                    barWidth = 2.5.dp,
                                    spacing = 2.dp,
                                    maxHeight = 13.dp
                                )
                            }
                        }
                    }
                }
            }

            // Albums Strip
            if (!profile?.albums.isNullOrEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Albums", color = Color.White.copy(alpha = 0.92f), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        profile!!.albums.forEach { album ->
                            Column(modifier = Modifier.width(86.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AuraAsyncImage(
                                    model = album.artworkUrl,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(86.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.10f))
                                )
                                Text(
                                    text = album.title,
                                    color = Color.White.copy(alpha = 0.90f),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(album.releaseDate, color = Color.White.copy(alpha = 0.50f), fontSize = 10.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
