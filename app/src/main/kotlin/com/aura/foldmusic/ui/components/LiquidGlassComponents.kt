package com.aura.foldmusic.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun GlassCircleButton(
    icon: ImageVector,
    contentDescription: String? = null,
    size: Dp = 32.dp,
    iconSize: Dp = 15.dp,
    isActive: Boolean = false,
    tint: Color = Color.White,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (isActive) Color.White else Color.White.copy(alpha = 0.13f))
            .border(
                width = 0.75.dp,
                color = Color.White.copy(alpha = if (isActive) 0.85f else 0.18f),
                shape = CircleShape
            )
            .clickable(onClick = onClick)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) Color.Black else tint.copy(alpha = 0.90f),
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Interactive pill scrubber bar that expands smoothly when dragged and supports tap + drag seeking.
 */
@Composable
fun LiquidScrubber(
    progress: () -> Float,
    accentColor: Color = Color.White,
    barHeight: Dp = 5.dp,
    onScrubBegan: () -> Unit = {},
    onScrubChanged: (Float) -> Unit,
    onScrubEnded: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** The bar left the screen while a finger was still dragging it. */
    onScrubCancelled: () -> Unit = {}
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragRatio by remember { mutableFloatStateOf(0f) }
    val cancelled by rememberUpdatedState(onScrubCancelled)
    DisposableEffect(Unit) { onDispose { if (isDragging) cancelled() } }

    val latest by rememberUpdatedState(progress)
    val animatedHeight by animateDpAsState(
        targetValue = if (isDragging) barHeight + 3.dp else barHeight,
        animationSpec = spring(stiffness = 380f),
        label = "scrubber_h"
    )

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1).toFloat() }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val r = (offset.x / widthPx).coerceIn(0f, 1f)
                    onScrubBegan()
                    onScrubChanged(r)
                    onScrubEnded(r)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        onScrubBegan()
                        val r = (offset.x / widthPx).coerceIn(0f, 1f)
                        dragRatio = r
                        onScrubChanged(r)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val r = (change.position.x / widthPx).coerceIn(0f, 1f)
                        dragRatio = r
                        onScrubChanged(r)
                    },
                    onDragEnd = {
                        isDragging = false
                        onScrubEnded(dragRatio)
                    },
                    onDragCancel = {
                        isDragging = false
                        onScrubEnded(dragRatio)
                    }
                )
            }
    ) {
        // The track and the light that fills it, which only have to be drawn again as the song goes on
        Box(Modifier.fillMaxWidth().height(animatedHeight).drawBehind {
            val round = CornerRadius(size.height / 2)
            drawRoundRect(Color.White.copy(alpha = 0.20f), cornerRadius = round)
            val filled = size.width * (if (isDragging) dragRatio else latest()).coerceIn(0.02f, 1f)
            drawRoundRect(Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.88f), Color.White), 0f, filled), size = Size(filled, size.height), cornerRadius = round)
        })
    }
}
