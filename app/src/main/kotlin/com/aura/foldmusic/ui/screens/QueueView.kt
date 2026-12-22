package com.aura.foldmusic.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.GlassCircleButton

@Composable
fun QueueView(
    state: AuraUiState,
    controller: AuraController,
    onImportLocalAudio: () -> Unit,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compactMode) 8.dp else 14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Playing Next",
                    color = Color.White,
                    fontSize = if (compactMode) 14.sp else 20.sp,
                    fontWeight = FontWeight.Bold
                )
                if (!compactMode) {
                    Text(
                        text = "Continue Playing · ${state.activeAppDisplayName}",
                        color = Color.White.copy(alpha = 0.56f),
                        fontSize = 12.5.sp
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassCircleButton(
                    icon = Icons.Rounded.Shuffle,
                    size = if (compactMode) 28.dp else 34.dp,
                    iconSize = 14.dp,
                    isActive = state.isShuffleEnabled,
                    onClick = { controller.toggleShuffle() }
                )
                GlassCircleButton(
                    icon = Icons.Rounded.Repeat,
                    size = if (compactMode) 28.dp else 34.dp,
                    iconSize = 14.dp,
                    isActive = state.isRepeatEnabled,
                    onClick = { controller.toggleRepeat() }
                )
                if (!compactMode) {
                    GlassCircleButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add Local Audio",
                        size = 34.dp,
                        iconSize = 16.dp,
                        onClick = onImportLocalAudio
                    )
                }
            }
        }

        if (state.upcomingTracks.isEmpty()) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth().padding(20.dp)) {
                Text(
                    text = "Tap + to add local MP3/FLAC/M4A files, or play Spotify / Apple Music / YouTube Music to build your live queue.",
                    color = Color.White.copy(alpha = 0.50f),
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) {
                itemsIndexed(state.upcomingTracks, key = { _, t -> t.id }) { idx, track ->
                    val artBmp = controller.bitmapForKey(track.artworkCacheKey)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .clickable { controller.selectTrack(track.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (compactMode) 36.dp else 46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(track.fallbackColors.map { it.composeColor })
                                )
                        ) {
                            if (artBmp != null && !artBmp.isRecycled) {
                                Image(
                                    bitmap = remember(artBmp) { artBmp.asImageBitmap() },
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = Color.White,
                                fontSize = if (compactMode) 12.5.sp else 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                color = Color.White.copy(alpha = 0.60f),
                                fontSize = if (compactMode) 11.sp else 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (idx > 0) {
                            GlassCircleButton(
                                icon = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move Up",
                                size = 28.dp,
                                iconSize = 14.dp,
                                onClick = { controller.moveUpcomingTrackUp(track.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}
