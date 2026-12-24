package com.aura.foldmusic.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.services.AuraController
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.components.AuraIcon
import com.aura.foldmusic.ui.components.AuraIcons
import com.aura.foldmusic.ui.components.LocalSeen
import com.aura.foldmusic.ui.components.LyricSweep
import com.aura.foldmusic.ui.components.rememberSmoothTime
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * Lyrics on the inner screen, in white or in the [ink] of what they are printed on. The line being sung stays a third of
 * the way down and its words light up in time; scroll away to read ahead and it comes back by itself. Songs without
 * timing read as plain text.
 */
@Composable
fun SyncedLyricsView(
    state: AuraUiState,
    controller: AuraController,
    compactMode: Boolean = false,
    modifier: Modifier = Modifier,
    ink: Color = Color.White,
    font: FontFamily = FontFamily.Default
) {
    val lines = state.currentLyrics
    if (lines.isEmpty()) {
        Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        !state.hasActiveTrack -> "Lyrics show up here"
                        state.isFetchingLyrics -> "Looking for lyrics…"
                        else -> "No lyrics for this song"
                    },
                    color = ink.copy(alpha = 0.85f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                )
                if (!state.isFetchingLyrics) Text(
                    if (state.hasActiveTrack) "Instrumental, or nobody has added them yet. You can import an .lrc file in Settings, under Lyrics."
                    else "Play something in Spotify or any music app.",
                    color = ink.copy(alpha = 0.60f), fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val active = state.activeLyricIndex
    val list = rememberLazyListState((active ?: 0).coerceIn(lines.indices))
    val time = rememberSmoothTime(state.effectiveLyricTime, state.isPlaying && state.areLyricsTimed && LocalSeen.current)
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var reading by remember { mutableStateOf(false) }
    val size = if (compactMode) 20 else 29

    LaunchedEffect(dragged, state.areLyricsTimed) {
        if (!state.areLyricsTimed) return@LaunchedEffect
        if (dragged) reading = true else if (reading) { delay(3500); reading = false }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val lead = maxHeight * if (compactMode) 0.28f else 0.32f
        LaunchedEffect(active, reading, lines) {
            if (active == null || reading || active !in lines.indices) return@LaunchedEffect
            val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == active }
            // Glide when the line is on screen; jump there after a seek
            if (item != null) list.animateScrollBy(item.offset.toFloat(), spring(dampingRatio = 1f, stiffness = 60f))
            else list.scrollToItem(active)
        }
        LazyColumn(
            state = list,
            contentPadding = PaddingValues(top = lead, bottom = maxHeight * 0.55f),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(0f to Color.Transparent, 0.10f to Color.Black, (if (compactMode) 0.80f else 0.70f) to Color.Black, (if (compactMode) 1f else 0.89f) to Color.Transparent),
                        blendMode = BlendMode.DstIn
                    )
                }
        ) {
            itemsIndexed(lines, key = { _, line -> line.id }) { i, line ->
                val on = i == active
                val away = active?.let { abs(i - it) } ?: 0
                val scale by animateFloatAsState(if (on) 1f else 0.90f, spring(0.82f, 170f), label = "line_scale")
                val alpha by animateFloatAsState(
                    when {
                        !state.areLyricsTimed || on -> 1f
                        reading -> 0.75f
                        active != null && i < active -> 0.38f
                        else -> (0.66f - away * 0.07f).coerceAtLeast(0.34f)
                    },
                    spring(stiffness = Spring.StiffnessLow), label = "line_alpha"
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clickable(remember { MutableInteractionSource() }, null, enabled = state.areLyricsTimed) {
                            controller.haptics.tap(state.glowSettings.hapticControls)
                            controller.seekToLyric(line)
                            reading = false
                        }
                        .padding(horizontal = if (compactMode) 8.dp else 16.dp, vertical = if (compactMode) 6.dp else 11.dp)
                        .graphicsLayer {
                            val s = if (state.areLyricsTimed) scale else 0.80f
                            scaleX = s; scaleY = s; this.alpha = alpha
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                ) {
                    val style = TextStyle(fontSize = size.sp, lineHeight = (size * 1.26f).sp, fontWeight = FontWeight.Bold, fontFamily = font)
                    if (on) LyricSweep(line, time, ink, ink.copy(alpha = 0.42f), style)
                    else Text(line.text, color = ink, style = style, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** A small mark beside the panel buttons. Tapped, it opens to nudge this song's lyrics, and folds away again by itself. */
@Composable
internal fun LyricTiming(state: AuraUiState, controller: AuraController, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val haptics = state.glowSettings.hapticControls
    LaunchedEffect(open, state.lyricOffset) { if (open) { delay(4500); open = false } }
    LaunchedEffect(state.currentTrack?.id) { open = false }
    AnimatedContent(
        open,
        transitionSpec = { fadeIn(spring(stiffness = 500f)) togetherWith fadeOut(spring(stiffness = 900f)) },
        contentAlignment = Alignment.CenterEnd, label = "timing", modifier = modifier
    ) { shown ->
        if (!shown) Box(Modifier.size(48.dp).clip(CircleShape).clickable { controller.haptics.tap(haptics); open = true }, contentAlignment = Alignment.Center) {
            AuraIcon(AuraIcons.Shift, "Lyrics timing", tint = Color.White.copy(alpha = 0.58f), size = 20.dp)
        } else Row(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.42f)), verticalAlignment = Alignment.CenterVertically) {
            PillText("Later") { controller.haptics.faderDetent(haptics); controller.details.adjustOffset(-0.2) }
            Text(if (kotlin.math.abs(state.lyricOffset) < 0.05) "0 s" else "%+.1f s".format(state.lyricOffset), Modifier.widthIn(min = 48.dp), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            PillText("Sooner") { controller.haptics.faderDetent(haptics); controller.details.adjustOffset(0.2) }
        }
    }
}

@Composable
private fun PillText(text: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clickable(onClick = onClick).padding(horizontal = 13.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Color.White.copy(alpha = 0.90f), fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
