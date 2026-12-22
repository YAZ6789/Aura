package com.aura.foldmusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Exact Android Compose port of Aura's geometric 4-point radiant aperture monogram
 * nested inside four architectural corner crescents.
 */
@Composable
fun AuraLogoBadge(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(size * 0.28f)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFFF5574D),
                        Color(0xFF7340F5),
                        Color(0xFF4061FA)
                    )
                )
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.24f), shape)
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f)) {
            val side = this.size.minDimension
            val ox = (this.size.width - side) / 2f
            val oy = (this.size.height - side) / 2f
            val u = side / 100f

            fun px(x: Float) = ox + x * u
            fun py(y: Float) = oy + y * u

            val path = Path().apply {
                // Center 4-point star
                moveTo(px(50f), py(14f))
                quadraticTo(px(56f), py(44f), px(86f), py(50f))
                quadraticTo(px(56f), py(56f), px(50f), py(86f))
                quadraticTo(px(44f), py(56f), px(14f), py(50f))
                quadraticTo(px(44f), py(44f), px(50f), py(14f))
                close()

                // Top-Left crescent
                moveTo(px(10f), py(42f))
                cubicTo(px(10f), py(18f), px(18f), py(10f), px(42f), py(10f))
                quadraticTo(px(26f), py(26f), px(10f), py(42f))
                close()

                // Top-Right crescent
                moveTo(px(58f), py(10f))
                cubicTo(px(82f), py(10f), px(90f), py(18f), px(90f), py(42f))
                quadraticTo(px(74f), py(26f), px(58f), py(10f))
                close()

                // Bottom-Right crescent
                moveTo(px(90f), py(58f))
                cubicTo(px(90f), py(82f), px(82f), py(90f), px(58f), py(90f))
                quadraticTo(px(74f), py(74f), px(90f), py(58f))
                close()

                // Bottom-Left crescent
                moveTo(px(42f), py(90f))
                cubicTo(px(18f), py(90f), px(10f), py(82f), px(10f), py(58f))
                quadraticTo(px(26f), py(74f), px(42f), py(90f))
                close()
            }
            drawPath(path = path, color = Color.White)
        }
    }
}
