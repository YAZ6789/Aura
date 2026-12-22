package com.aura.foldmusic.ui.components

import com.aura.foldmusic.services.LiveBeat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.RGBColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Color-matched real-time animated audio waveform / equalizer bars driven by live FFT spectrum.
 */
@Composable
fun AudioSpectrumView(
    colors: List<RGBColor>,
    isPlaying: Boolean,
    barCount: Int = 6,
    barWidth: Dp = 3.dp,
    spacing: Dp = 2.5.dp,
    maxHeight: Dp = 18.dp,
    modifier: Modifier = Modifier
) {
    val bands = LiveBeat.bands
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(maxHeight)
    ) {
        for (idx in 0 until barCount) {
            val sampleIdx = min(
                (bands.size - 1).coerceAtLeast(0),
                idx * max(1, bands.size / max(1, barCount))
            )
            val raw = bands.getOrElse(sampleIdx) { 0.1f }
            val centerWeight = 1.0 - abs(idx - (barCount - 1) / 2.0) / max(1, barCount).toDouble()
            val level = if (isPlaying) {
                min(1.0, max(0.14, raw * (0.78 + 0.52 * centerWeight)))
            } else 0.16

            val targetHeight = max(3.5f, maxHeight.value * level.toFloat()).dp
            val animatedHeight by animateDpAsState(
                targetValue = targetHeight,
                animationSpec = spring(stiffness = 340f, dampingRatio = Spring.DampingRatioNoBouncy),
                label = "spec_bar_$idx"
            )
            val barColor = colors.getOrNull(idx % max(1, colors.size))?.composeColor ?: Color.White

            Box(
                modifier = Modifier
                    .width(barWidth)
                    .height(animatedHeight)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.92f), barColor)
                        )
                    )
            )
        }
    }
}
