package com.aura.foldmusic.ui.components

import androidx.compose.runtime.LaunchedEffect
import com.aura.foldmusic.services.LiveBeat
import android.graphics.Bitmap
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.runtime.mutableFloatStateOf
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
import kotlin.math.exp
import kotlin.math.sin

private const val TURN = (2.0 * Math.PI).toFloat()

/**
 * Motion-graphics album artwork with gentle Ken Burns drift & beat-reactive breathing.
 */
@Composable
fun MotionArtworkView(
    bitmap: Bitmap?,
    imageUrl: String? = null,
    fallbackColors: List<RGBColor>,
    isPlaying: Boolean,
    enableMotion: Boolean = true,
    cornerRadius: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    // Whole numbers of turns per loop, so the drift never jumps when it starts over
    val phase = remember { mutableFloatStateOf(0f) }
    val moving = remember { mutableFloatStateOf(0f) }
    val bass = remember { mutableFloatStateOf(0f) }
    // Comes to rest with the music; standing still costs nothing
    LaunchedEffect(isPlaying, enableMotion) {
        val on = enableMotion && isPlaying
        if (!on && moving.floatValue == 0f) return@LaunchedEffect
        paced { dt ->
            phase.floatValue = (phase.floatValue + dt * TURN / 48f) % TURN
            moving.floatValue = (moving.floatValue + if (on) dt / 1.4f else -dt / 1.4f).coerceIn(0f, 1f)
            bass.floatValue += ((if (on) LiveBeat.bass else 0f) - bass.floatValue) * (1f - exp(-dt / 0.10f))
            on || moving.floatValue > 0f
        }
    }
    val drift = Modifier.fillMaxSize().graphicsLayer {
        val m = moving.floatValue.let { it * it * (3f - 2f * it) }
        val s = 1.045f + m * (0.022f * sin(phase.floatValue * 3f) + bass.floatValue * 0.022f)
        scaleX = s
        scaleY = s
        translationX = m * sin(phase.floatValue * 2f) * size.width * 0.010f
        translationY = m * cos(phase.floatValue) * size.height * 0.010f
    }

    val shape = RoundedCornerShape(cornerRadius)
    val firstColor = fallbackColors.firstOrNull()?.composeColor ?: Color(0xFF4F46E5)
    val lastColor = fallbackColors.lastOrNull()?.composeColor ?: Color(0xFF22D3EE)

    AnimatedContent(
        targetState = bitmap?.takeIf { !it.isRecycled } ?: imageUrl?.takeIf { it.isNotBlank() },
        transitionSpec = {
            (fadeIn(tween(620)) + scaleIn(tween(900, easing = FastOutSlowInEasing), initialScale = 1.07f)) togetherWith fadeOut(tween(620))
        },
        contentAlignment = Alignment.Center,
        label = "artwork",
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0A0D18))
    ) { shown ->
        when {
            shown is Bitmap && !shown.isRecycled -> Image(
                bitmap = remember(shown) { shown.asImageBitmap() },
                contentDescription = "Album cover",
                contentScale = ContentScale.Crop,
                modifier = drift
            )
            shown is String -> AuraAsyncImage(
                model = shown,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = drift
            )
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
