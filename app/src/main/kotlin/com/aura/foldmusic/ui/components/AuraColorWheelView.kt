package com.aura.foldmusic.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.foldmusic.models.RGBColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class ColorWheelHarmony(val title: String, val offsets: FloatArray) {
    QUAD("Quad", floatArrayOf(0f, 90f, 180f, 270f)),
    ANALOGOUS("Analogous", floatArrayOf(0f, 28.8f, 57.6f, 86.4f)),
    COMPLEMENTARY("Split", floatArrayOf(0f, 28.8f, 180f, 208.8f)),
    FREE("Free Pick", floatArrayOf(0f, 90f, 180f, 270f))
}

/**
 * Interactive 360° Touch Color Wheel for Aura's Screen-Edge Lights:
 * - Drag any of the 4 glowing color orbs directly on the wheel
 * - Switch between Quad, Analogous, Split, and Free Pick harmonies
 * - Spin all 4 edge colors smoothly around the spectrum with the 360° hue rotation slider!
 */
@Composable
fun AuraColorWheelView(
    colors: List<RGBColor>,
    onColorsChanged: (List<RGBColor>) -> Unit,
    wheelSize: Dp = 196.dp,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember { mutableIntStateOf(0) }
    var harmony by remember { mutableStateOf(ColorWheelHarmony.QUAD) }
    var spinSliderVal by remember { mutableFloatStateOf(0f) }

    fun safeColors(): List<RGBColor> = List(4) { idx ->
        colors.getOrElse(idx) { RGBColor.defaultPalette[idx] }
    }

    fun handleOffset(rgb: RGBColor, radiusPx: Float, center: Offset): Offset {
        val hsv = rgb.toHsv()
        val angleRad = hsv[0] * (PI / 180.0)
        val r = hsv[1] * (radiusPx - 14f)
        return Offset(
            x = center.x + (cos(angleRad) * r).toFloat(),
            y = center.y + (sin(angleRad) * r).toFloat()
        )
    }

    fun updateAtPoint(index: Int, pt: Offset, sizePx: Float) {
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val dx = pt.x - cx
        val dy = pt.y - cy
        val maxR = (sizePx / 2f - 10f).coerceAtLeast(1f)
        val sat = min(1f, max(0.08f, hypot(dx, dy) / maxR))
        var angle = atan2(dy.toDouble(), dx.toDouble())
        if (angle < 0) angle += 2.0 * PI
        val hueDeg = (angle * 180.0 / PI).toFloat()

        val copy = safeColors().toMutableList()
        copy[index] = RGBColor.fromHsv(hueDeg, sat, 1f)
        if (harmony != ColorWheelHarmony.FREE) {
            val offs = harmony.offsets
            for (i in 0 until 4) {
                if (i == index) continue
                val delta = offs[i] - offs[index]
                val h = ((hueDeg + delta) % 360f + 360f) % 360f
                copy[i] = RGBColor.fromHsv(h, max(0.55f, sat), 1f)
            }
        }
        onColorsChanged(copy)
    }

    fun applyHarmony(mode: ColorWheelHarmony) {
        harmony = mode
        if (mode == ColorWheelHarmony.FREE) return
        val baseHsv = safeColors()[0].toHsv()
        val next = mode.offsets.map { off ->
            RGBColor.fromHsv((baseHsv[0] + off) % 360f, max(0.75f, baseHsv[1]), 1f)
        }
        onColorsChanged(next)
    }

    fun rotateAllBy(deltaDeg: Float) {
        val next = safeColors().map { c ->
            val hsv = c.toHsv()
            RGBColor.fromHsv(hsv[0] + deltaDeg, max(0.45f, hsv[1]), max(0.85f, hsv[2]))
        }
        onColorsChanged(next)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        // Harmony Mode Selector
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            ColorWheelHarmony.entries.forEach { mode ->
                val sel = harmony == mode
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) Color.White else Color.White.copy(alpha = 0.09f))
                        .clickable { applyHarmony(mode) }
                        .padding(vertical = 6.dp)
                ) {
                    Text(
                        text = mode.title,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (sel) Color.Black else Color.White.copy(alpha = 0.82f),
                        maxLines = 1
                    )
                }
            }
        }

        // Interactive 360° HSV Color Wheel Canvas
        val curColors = safeColors()
        Canvas(
            modifier = Modifier
                .size(wheelSize)
                .clip(RoundedCornerShape(50))
                .border(1.2.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                .pointerInput(harmony, colors) {
                    detectTapGestures { pt ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val r = size.width / 2f
                        val nearest = (0 until 4).minByOrNull { i ->
                            val o = handleOffset(safeColors()[i], r, center)
                            hypot(o.x - pt.x, o.y - pt.y)
                        } ?: 0
                        selectedIndex = nearest
                        updateAtPoint(nearest, pt, size.width.toFloat())
                    }
                }
                .pointerInput(harmony, colors) {
                    detectDragGestures(
                        onDragStart = { pt ->
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val r = size.width / 2f
                            selectedIndex = (0 until 4).minByOrNull { i ->
                                val o = handleOffset(safeColors()[i], r, center)
                                hypot(o.x - pt.x, o.y - pt.y)
                            } ?: 0
                            updateAtPoint(selectedIndex, pt, size.width.toFloat())
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            updateAtPoint(selectedIndex, change.position, size.width.toFloat())
                        }
                    )
                }
        ) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            // Sweep hue ring
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        Color.Red, Color.Yellow, Color.Green,
                        Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                    ),
                    center = center
                ),
                radius = radius,
                center = center
            )

            // White center saturation falloff
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color.Transparent),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )

            // Connecting harmony dashed polygon
            val pts = (0 until 4).map { handleOffset(curColors[it], radius, center) }
            val poly = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until 4) lineTo(pts[i].x, pts[i].y)
                close()
            }
            drawPath(
                path = poly,
                color = Color.White.copy(alpha = 0.42f),
                style = Stroke(width = 2.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            )

            // 4 Color Orbs
            pts.forEachIndexed { idx, pt ->
                val isSel = idx == selectedIndex
                val orbR = if (isSel) 24f else 18f
                drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = orbR + 4f, center = pt)
                drawCircle(color = curColors[idx].composeColor, radius = orbR, center = pt)
                drawCircle(
                    color = Color.White,
                    radius = orbR,
                    center = pt,
                    style = Stroke(width = if (isSel) 5f else 3f)
                )
            }
        }

        // Smooth 360° Spectrum Spin Slider (Android touch equivalent to Mac scroll-wheel spin!)
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Spin All 4 Edge Colors (360°)",
                fontSize = 10.5.sp,
                color = Color.White.copy(alpha = 0.58f)
            )
            Slider(
                value = spinSliderVal,
                onValueChange = { newVal ->
                    val delta = (newVal - spinSliderVal) * 360f
                    spinSliderVal = newVal
                    rotateAllBy(delta)
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = curColors[0].composeColor,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                )
            )
        }
    }
}
