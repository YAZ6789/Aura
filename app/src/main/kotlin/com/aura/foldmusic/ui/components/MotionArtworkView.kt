package com.aura.foldmusic.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aura.foldmusic.models.RGBColor
import kotlin.math.cos
import kotlin.math.sin

/**
 * Motion-graphics album artwork with gentle Ken Burns drift & beat-reactive breathing.
 */
@Composable
fun MotionArtworkView(
    bitmap: Bitmap?,
    imageUrl: String? = null,
    fallbackColors: List<RGBColor>,
    isPlaying: Boolean,
    bassEnergy: Float = 0f,
    enableMotion: Boolean = true,
    cornerRadius: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ken_burns")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ken_burns_phase"
    )

    val active = enableMotion && isPlaying
    val breathe = if (active) (1.035f + 0.025f * sin(phase) + bassEnergy * 0.028f) else 1.01f
    val driftX = if (active) sin(phase * 0.7f) * 8f else 0f
    val driftY = if (active) cos(phase * 0.5f) * 6f else 0f

    val shape = RoundedCornerShape(cornerRadius)
    val firstColor = fallbackColors.firstOrNull()?.composeColor ?: Color(0xFF4F46E5)
    val lastColor = fallbackColors.lastOrNull()?.composeColor ?: Color(0xFF22D3EE)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0A0D18))
    ) {
        when {
            bitmap != null && !bitmap.isRecycled -> {
                val imgBmp = remember(bitmap) { bitmap.asImageBitmap() }
                Image(
                    bitmap = imgBmp,
                    contentDescription = "Album Artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = breathe
                            scaleY = breathe
                            translationX = driftX
                            translationY = driftY
                        }
                )
            }
            !imageUrl.isNullOrBlank() -> {
                AuraAsyncImage(
                    model = imageUrl,
                    contentDescription = "Wallpaper or Artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = breathe
                            scaleY = breathe
                            translationX = driftX
                            translationY = driftY
                        }
                )
            }
            else -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF0D1224),
                                    firstColor.copy(alpha = 0.42f),
                                    Color(0xFF0A0D1A)
                                )
                            )
                        )
                        .background(
                            Brush.radialGradient(
                                listOf(lastColor.copy(alpha = 0.30f), Color.Transparent)
                            )
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.38f),
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
        }
    }
}
