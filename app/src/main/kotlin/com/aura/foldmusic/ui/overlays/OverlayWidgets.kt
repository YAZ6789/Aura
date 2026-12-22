package com.aura.foldmusic.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState

/**
 * Optional System-Wide Floating Native Synced Lyrics Bar (Karaoke overlay above Spotify, Apple Music, etc.)
 * Drag vertically to position anywhere; tap × to hide.
 * (Dynamic Island & desktop floating pills removed — designed purely for Galaxy Z Fold 8!)
 */
@Composable
fun FloatingLyricsBarOverlayContent(
    state: AuraUiState,
    controller: AuraController,
    onDragDeltaY: (Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val activeIdx = state.activeLyricIndex
    val line = activeIdx?.let { state.currentLyrics.getOrNull(it) }
    val nextLine = activeIdx?.let { state.currentLyrics.getOrNull(it + 1) }
    val accent = state.activeGlowColors.firstOrNull()?.composeColor ?: Color(0xFF38BDF8)

    val textDisplay = line?.text ?: state.currentTrack?.let { "${it.title} — ${it.artist}" } ?: "Aura Live Lyrics Ready"

    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(Color.Black.copy(alpha = 0.86f))
            .border(1.dp, accent.copy(alpha = 0.50f), RoundedCornerShape(22.dp))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = onDragEnd,
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDeltaY(dragAmount.y)
                    }
                )
            }
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(268.dp)) {
                Text(textDisplay, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (nextLine != null) {
                    Text(nextLine.text, color = Color.White.copy(alpha = 0.50f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .clickable { controller.updateGlowSettings { it.copy(showFloatingLyricsBar = false) } }
            ) {
                Icon(Icons.Rounded.Close, "Close Lyrics Bar", tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
    }
}
