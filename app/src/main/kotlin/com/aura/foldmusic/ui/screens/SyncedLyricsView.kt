package com.aura.foldmusic.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Live synced lyrics with word-by-word illumination, soft-blurred inactive lines,
 * tap any lyric line to seek directly to that moment, and bottom Sync Offset + Speed Matcher bar.
 */
@Composable
fun SyncedLyricsView(
    state: AuraUiState,
    controller: AuraController,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val lines = state.currentLyrics
    val effectiveTime = state.effectiveLyricTime
    val activeIdx = state.activeLyricIndex
    val listState = rememberLazyListState()

    LaunchedEffect(activeIdx) {
        if (activeIdx != null && activeIdx in lines.indices) {
            listState.animateScrollToItem(
                index = activeIdx,
                scrollOffset = if (compactMode) -40 else -160
            )
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        when {
            state.isFetchingLyrics && lines.isEmpty() -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        Text("Pulling synced lyrics…", color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp)
                    }
                }
            }

            lines.isEmpty() -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.FormatQuote,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.38f),
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No lyrics found for this track",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Play any song in Spotify, Apple Music, YouTube Music, or Local Files to sync live lyrics automatically.",
                            color = Color.White.copy(alpha = 0.48f),
                            fontSize = 12.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            else -> {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(
                        top = if (compactMode) 16.dp else 44.dp,
                        bottom = if (compactMode) 60.dp else 140.dp,
                        start = if (compactMode) 12.dp else 22.dp,
                        end = if (compactMode) 12.dp else 22.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (compactMode) 14.dp else 22.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    itemsIndexed(lines, key = { _, line -> line.id }) { idx, line ->
                        val isActive = idx == activeIdx
                        val isPast = activeIdx != null && idx < activeIdx
                        val distance = activeIdx?.let { abs(idx - it) } ?: 3

                        LyricRowItem(
                            line = line,
                            currentTime = effectiveTime,
                            isActive = isActive,
                            isPast = isPast,
                            distanceFromActive = distance,
                            compactMode = compactMode,
                            onTap = {
                                val target = (line.timestamp - state.lyricOffset) / max(0.5, state.lyricSpeed)
                                controller.seekTo(target)
                            }
                        )
                    }
                }

                if (!compactMode) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        LyricSyncFooterBar(state = state, controller = controller)
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricRowItem(
    line: LyricLine,
    currentTime: Double,
    isActive: Boolean,
    isPast: Boolean,
    distanceFromActive: Int,
    compactMode: Boolean,
    onTap: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.02f else 0.985f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 320f),
        label = "lyric_scale"
    )
    val blurDp = if (isActive) 0.dp else min(2.2f, distanceFromActive * 0.6f).dp

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onTap)
            .padding(horizontal = 12.dp, vertical = if (compactMode) 5.dp else 8.dp)
    ) {
        if (isActive) {
            val annotated = buildAnnotatedString {
                if (line.words.isEmpty()) {
                    withStyle(SpanStyle(color = Color.White)) { append(line.text) }
                } else {
                    line.words.forEachIndexed { idx, w ->
                        if (idx > 0) append(" ")
                        val prog = when {
                            currentTime >= w.endTime -> 1.0
                            currentTime <= w.startTime -> 0.0
                            else -> (currentTime - w.startTime) / max(0.05, w.endTime - w.startTime)
                        }
                        val alpha = (0.42 + 0.58 * prog).toFloat()
                        withStyle(SpanStyle(color = Color.White.copy(alpha = alpha))) {
                            append(w.text)
                        }
                    }
                }
            }
            Text(
                text = annotated,
                fontSize = if (compactMode) 20.sp else 28.sp,
                lineHeight = if (compactMode) 26.sp else 36.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            val opacity = if (isPast) 0.30f else max(0.24f, 0.56f - distanceFromActive * 0.08f)
            Text(
                text = line.text,
                color = Color.White.copy(alpha = opacity),
                fontSize = if (compactMode) 17.sp else 24.sp,
                lineHeight = if (compactMode) 23.sp else 31.sp,
                fontWeight = FontWeight.Bold,
                modifier = if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier
            )
        }
    }
}

@Composable
private fun LyricSyncFooterBar(
    state: AuraUiState,
    controller: AuraController
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text("Sync", color = Color.White.copy(alpha = 0.55f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        SyncChip("-0.5s") { controller.adjustLyricOffset(-0.5) }
        Text(
            text = "%+.1fs".format(state.lyricOffset),
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        SyncChip("+0.5s") { controller.adjustLyricOffset(0.5) }

        Box(modifier = Modifier.width(1.dp).height(14.dp).background(Color.White.copy(alpha = 0.16f)))

        Text("Speed", color = Color.White.copy(alpha = 0.55f), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable { controller.adjustLyricSpeed(-0.05) }
        ) {
            Icon(Icons.Rounded.Remove, null, tint = Color.White, modifier = Modifier.size(13.dp))
        }
        Text(
            text = "%.2fx".format(state.lyricSpeed),
            color = Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable { controller.adjustLyricSpeed(0.05) }
        ) {
            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(13.dp))
        }

        if (abs(state.lyricOffset) > 0.05 || abs(state.lyricSpeed - 1.0) > 0.01) {
            SyncChip("Reset") { controller.resetLyricSync() }
        }
    }
}

@Composable
private fun SyncChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.13f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.5.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace
        )
    }
}
