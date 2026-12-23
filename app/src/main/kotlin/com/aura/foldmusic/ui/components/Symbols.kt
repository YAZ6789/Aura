package com.aura.foldmusic.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.unit.dp

/**
 * The few Material icons (Apache 2.0, from Google) that Aura uses, with their shapes as they are there. Carrying just
 * these, instead of the whole set of thousands, keeps the download small.
 */
internal object Symbols {
    val Add by lazy {
        symbol("Add",
            listOf(
                PathNode.MoveTo(18.0f, 13.0f),
                PathNode.RelativeHorizontalTo(-5.0f),
                PathNode.RelativeVerticalTo(5.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, -0.45f, -1.0f, -1.0f),
                PathNode.RelativeVerticalTo(-5.0f),
                PathNode.HorizontalTo(6.0f),
                PathNode.RelativeCurveTo(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(0.45f, -1.0f, 1.0f, -1.0f),
                PathNode.RelativeHorizontalTo(5.0f),
                PathNode.VerticalTo(6.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(1.0f, 0.45f, 1.0f, 1.0f),
                PathNode.RelativeVerticalTo(5.0f),
                PathNode.RelativeHorizontalTo(5.0f),
                PathNode.RelativeCurveTo(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f),
                PathNode.RelativeReflectiveCurveTo(-0.45f, 1.0f, -1.0f, 1.0f),
                PathNode.Close
            )
        )
    }
    val ArrowUpward by lazy {
        symbol("ArrowUpward",
            listOf(
                PathNode.MoveTo(13.0f, 19.0f),
                PathNode.VerticalTo(7.83f),
                PathNode.RelativeLineTo(4.88f, 4.88f),
                PathNode.RelativeCurveTo(0.39f, 0.39f, 1.03f, 0.39f, 1.42f, 0.0f),
                PathNode.RelativeCurveTo(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f),
                PathNode.RelativeLineTo(-6.59f, -6.59f),
                PathNode.RelativeCurveTo(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f),
                PathNode.RelativeLineTo(-6.6f, 6.58f),
                PathNode.RelativeCurveTo(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f),
                PathNode.RelativeCurveTo(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f),
                PathNode.LineTo(11.0f, 7.83f),
                PathNode.VerticalTo(19.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.RelativeReflectiveCurveTo(1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.Close
            )
        )
    }
    val Close by lazy {
        symbol("Close",
            listOf(
                PathNode.MoveTo(18.3f, 5.71f),
                PathNode.RelativeCurveTo(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f),
                PathNode.LineTo(12.0f, 10.59f),
                PathNode.LineTo(7.11f, 5.7f),
                PathNode.RelativeCurveTo(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f),
                PathNode.RelativeCurveTo(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f),
                PathNode.LineTo(10.59f, 12.0f),
                PathNode.LineTo(5.7f, 16.89f),
                PathNode.RelativeCurveTo(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f),
                PathNode.RelativeCurveTo(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f),
                PathNode.LineTo(12.0f, 13.41f),
                PathNode.RelativeLineTo(4.89f, 4.89f),
                PathNode.RelativeCurveTo(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f),
                PathNode.RelativeCurveTo(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f),
                PathNode.LineTo(13.41f, 12.0f),
                PathNode.RelativeLineTo(4.89f, -4.89f),
                PathNode.RelativeCurveTo(0.38f, -0.38f, 0.38f, -1.02f, 0.0f, -1.4f),
                PathNode.Close
            )
        )
    }
    val GraphicEq by lazy {
        symbol("GraphicEq",
            listOf(
                PathNode.MoveTo(8.0f, 18.0f),
                PathNode.RelativeCurveTo(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.LineTo(9.0f, 7.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.RelativeVerticalTo(10.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.Close,
                PathNode.MoveTo(12.0f, 22.0f),
                PathNode.RelativeCurveTo(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.LineTo(13.0f, 3.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.RelativeVerticalTo(18.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.Close,
                PathNode.MoveTo(4.0f, 14.0f),
                PathNode.RelativeCurveTo(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.RelativeVerticalTo(-2.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.RelativeVerticalTo(2.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.Close,
                PathNode.MoveTo(16.0f, 18.0f),
                PathNode.RelativeCurveTo(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.LineTo(17.0f, 7.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.RelativeVerticalTo(10.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.Close,
                PathNode.MoveTo(19.0f, 11.0f),
                PathNode.RelativeVerticalTo(2.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.RelativeReflectiveCurveTo(1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.RelativeVerticalTo(-2.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.Close
            )
        )
    }
    val Pause by lazy {
        symbol("Pause",
            listOf(
                PathNode.MoveTo(8.0f, 19.0f),
                PathNode.RelativeCurveTo(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f),
                PathNode.LineTo(10.0f, 7.0f),
                PathNode.RelativeCurveTo(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f),
                PathNode.RelativeReflectiveCurveTo(-2.0f, 0.9f, -2.0f, 2.0f),
                PathNode.RelativeVerticalTo(10.0f),
                PathNode.RelativeCurveTo(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f),
                PathNode.Close,
                PathNode.MoveTo(14.0f, 7.0f),
                PathNode.RelativeVerticalTo(10.0f),
                PathNode.RelativeCurveTo(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f),
                PathNode.RelativeReflectiveCurveTo(2.0f, -0.9f, 2.0f, -2.0f),
                PathNode.LineTo(18.0f, 7.0f),
                PathNode.RelativeCurveTo(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f),
                PathNode.RelativeReflectiveCurveTo(-2.0f, 0.9f, -2.0f, 2.0f),
                PathNode.Close
            )
        )
    }
    val PlayArrow by lazy {
        symbol("PlayArrow",
            listOf(
                PathNode.MoveTo(8.0f, 6.82f),
                PathNode.RelativeVerticalTo(10.36f),
                PathNode.RelativeCurveTo(0.0f, 0.79f, 0.87f, 1.27f, 1.54f, 0.84f),
                PathNode.RelativeLineTo(8.14f, -5.18f),
                PathNode.RelativeCurveTo(0.62f, -0.39f, 0.62f, -1.29f, 0.0f, -1.69f),
                PathNode.LineTo(9.54f, 5.98f),
                PathNode.CurveTo(8.87f, 5.55f, 8.0f, 6.03f, 8.0f, 6.82f),
                PathNode.Close
            )
        )
    }
    val Repeat by lazy {
        symbol("Repeat",
            listOf(
                PathNode.MoveTo(7.0f, 7.0f),
                PathNode.RelativeHorizontalTo(10.0f),
                PathNode.RelativeVerticalTo(1.79f),
                PathNode.RelativeCurveTo(0.0f, 0.45f, 0.54f, 0.67f, 0.85f, 0.35f),
                PathNode.RelativeLineTo(2.79f, -2.79f),
                PathNode.RelativeCurveTo(0.2f, -0.2f, 0.2f, -0.51f, 0.0f, -0.71f),
                PathNode.RelativeLineTo(-2.79f, -2.79f),
                PathNode.RelativeCurveTo(-0.31f, -0.31f, -0.85f, -0.09f, -0.85f, 0.36f),
                PathNode.LineTo(17.0f, 5.0f),
                PathNode.LineTo(6.0f, 5.0f),
                PathNode.RelativeCurveTo(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.RelativeVerticalTo(4.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.RelativeReflectiveCurveTo(1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.LineTo(7.0f, 7.0f),
                PathNode.Close,
                PathNode.MoveTo(17.0f, 17.0f),
                PathNode.LineTo(7.0f, 17.0f),
                PathNode.RelativeVerticalTo(-1.79f),
                PathNode.RelativeCurveTo(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f),
                PathNode.RelativeLineTo(-2.79f, 2.79f),
                PathNode.RelativeCurveTo(-0.2f, 0.2f, -0.2f, 0.51f, 0.0f, 0.71f),
                PathNode.RelativeLineTo(2.79f, 2.79f),
                PathNode.RelativeCurveTo(0.31f, 0.31f, 0.85f, 0.09f, 0.85f, -0.36f),
                PathNode.LineTo(7.0f, 19.0f),
                PathNode.RelativeHorizontalTo(11.0f),
                PathNode.RelativeCurveTo(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.RelativeVerticalTo(-4.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.RelativeVerticalTo(3.0f),
                PathNode.Close
            )
        )
    }
    val ScreenRotation by lazy {
        symbol("ScreenRotation",
            listOf(
                PathNode.MoveTo(10.23f, 1.75f),
                PathNode.RelativeCurveTo(-0.59f, -0.59f, -1.54f, -0.59f, -2.12f, 0.0f),
                PathNode.LineTo(1.75f, 8.11f),
                PathNode.RelativeCurveTo(-0.59f, 0.59f, -0.59f, 1.54f, 0.0f, 2.12f),
                PathNode.RelativeLineTo(12.02f, 12.02f),
                PathNode.RelativeCurveTo(0.59f, 0.59f, 1.54f, 0.59f, 2.12f, 0.0f),
                PathNode.RelativeLineTo(6.36f, -6.36f),
                PathNode.RelativeCurveTo(0.59f, -0.59f, 0.59f, -1.54f, 0.0f, -2.12f),
                PathNode.LineTo(10.23f, 1.75f),
                PathNode.Close,
                PathNode.MoveTo(14.12f, 20.48f),
                PathNode.LineTo(3.52f, 9.88f),
                PathNode.RelativeCurveTo(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f),
                PathNode.RelativeLineTo(4.95f, -4.95f),
                PathNode.RelativeCurveTo(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f),
                PathNode.RelativeLineTo(10.61f, 10.61f),
                PathNode.RelativeCurveTo(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f),
                PathNode.RelativeLineTo(-4.95f, 4.95f),
                PathNode.RelativeCurveTo(-0.39f, 0.38f, -1.03f, 0.38f, -1.42f, -0.01f),
                PathNode.Close,
                PathNode.MoveTo(17.61f, 1.4f),
                PathNode.CurveTo(16.04f, 0.57f, 14.06f, -0.03f, 11.81f, 0.02f),
                PathNode.RelativeCurveTo(-0.18f, 0.0f, -0.26f, 0.22f, -0.14f, 0.35f),
                PathNode.RelativeLineTo(3.48f, 3.48f),
                PathNode.RelativeLineTo(1.33f, -1.33f),
                PathNode.RelativeCurveTo(3.09f, 1.46f, 5.34f, 4.37f, 5.89f, 7.86f),
                PathNode.RelativeCurveTo(0.06f, 0.41f, 0.44f, 0.69f, 0.86f, 0.62f),
                PathNode.RelativeCurveTo(0.41f, -0.06f, 0.69f, -0.45f, 0.62f, -0.86f),
                PathNode.RelativeCurveTo(-0.6f, -3.8f, -2.96f, -7.0f, -6.24f, -8.74f),
                PathNode.Close,
                PathNode.MoveTo(8.85f, 20.16f),
                PathNode.RelativeLineTo(-1.33f, 1.33f),
                PathNode.RelativeCurveTo(-3.09f, -1.46f, -5.34f, -4.37f, -5.89f, -7.86f),
                PathNode.RelativeCurveTo(-0.06f, -0.41f, -0.44f, -0.69f, -0.86f, -0.62f),
                PathNode.RelativeCurveTo(-0.41f, 0.06f, -0.69f, 0.45f, -0.62f, 0.86f),
                PathNode.RelativeCurveTo(0.6f, 3.81f, 2.96f, 7.01f, 6.24f, 8.75f),
                PathNode.RelativeCurveTo(1.57f, 0.83f, 3.55f, 1.43f, 5.8f, 1.38f),
                PathNode.RelativeCurveTo(0.18f, 0.0f, 0.26f, -0.22f, 0.14f, -0.35f),
                PathNode.RelativeLineTo(-3.48f, -3.49f),
                PathNode.Close
            )
        )
    }
    val Settings by lazy {
        symbol("Settings",
            listOf(
                PathNode.MoveTo(19.5f, 12.0f),
                PathNode.RelativeCurveTo(0.0f, -0.23f, -0.01f, -0.45f, -0.03f, -0.68f),
                PathNode.RelativeLineTo(1.86f, -1.41f),
                PathNode.RelativeCurveTo(0.4f, -0.3f, 0.51f, -0.86f, 0.26f, -1.3f),
                PathNode.RelativeLineTo(-1.87f, -3.23f),
                PathNode.RelativeCurveTo(-0.25f, -0.44f, -0.79f, -0.62f, -1.25f, -0.42f),
                PathNode.RelativeLineTo(-2.15f, 0.91f),
                PathNode.RelativeCurveTo(-0.37f, -0.26f, -0.76f, -0.49f, -1.17f, -0.68f),
                PathNode.RelativeLineTo(-0.29f, -2.31f),
                PathNode.CurveTo(14.8f, 2.38f, 14.37f, 2.0f, 13.87f, 2.0f),
                PathNode.RelativeHorizontalTo(-3.73f),
                PathNode.CurveTo(9.63f, 2.0f, 9.2f, 2.38f, 9.14f, 2.88f),
                PathNode.LineTo(8.85f, 5.19f),
                PathNode.RelativeCurveTo(-0.41f, 0.19f, -0.8f, 0.42f, -1.17f, 0.68f),
                PathNode.LineTo(5.53f, 4.96f),
                PathNode.RelativeCurveTo(-0.46f, -0.2f, -1.0f, -0.02f, -1.25f, 0.42f),
                PathNode.LineTo(2.41f, 8.62f),
                PathNode.RelativeCurveTo(-0.25f, 0.44f, -0.14f, 0.99f, 0.26f, 1.3f),
                PathNode.RelativeLineTo(1.86f, 1.41f),
                PathNode.CurveTo(4.51f, 11.55f, 4.5f, 11.77f, 4.5f, 12.0f),
                PathNode.RelativeReflectiveCurveTo(0.01f, 0.45f, 0.03f, 0.68f),
                PathNode.RelativeLineTo(-1.86f, 1.41f),
                PathNode.RelativeCurveTo(-0.4f, 0.3f, -0.51f, 0.86f, -0.26f, 1.3f),
                PathNode.RelativeLineTo(1.87f, 3.23f),
                PathNode.RelativeCurveTo(0.25f, 0.44f, 0.79f, 0.62f, 1.25f, 0.42f),
                PathNode.RelativeLineTo(2.15f, -0.91f),
                PathNode.RelativeCurveTo(0.37f, 0.26f, 0.76f, 0.49f, 1.17f, 0.68f),
                PathNode.RelativeLineTo(0.29f, 2.31f),
                PathNode.CurveTo(9.2f, 21.62f, 9.63f, 22.0f, 10.13f, 22.0f),
                PathNode.RelativeHorizontalTo(3.73f),
                PathNode.RelativeCurveTo(0.5f, 0.0f, 0.93f, -0.38f, 0.99f, -0.88f),
                PathNode.RelativeLineTo(0.29f, -2.31f),
                PathNode.RelativeCurveTo(0.41f, -0.19f, 0.8f, -0.42f, 1.17f, -0.68f),
                PathNode.RelativeLineTo(2.15f, 0.91f),
                PathNode.RelativeCurveTo(0.46f, 0.2f, 1.0f, 0.02f, 1.25f, -0.42f),
                PathNode.RelativeLineTo(1.87f, -3.23f),
                PathNode.RelativeCurveTo(0.25f, -0.44f, 0.14f, -0.99f, -0.26f, -1.3f),
                PathNode.RelativeLineTo(-1.86f, -1.41f),
                PathNode.CurveTo(19.49f, 12.45f, 19.5f, 12.23f, 19.5f, 12.0f),
                PathNode.Close,
                PathNode.MoveTo(12.04f, 15.5f),
                PathNode.RelativeCurveTo(-1.93f, 0.0f, -3.5f, -1.57f, -3.5f, -3.5f),
                PathNode.RelativeReflectiveCurveTo(1.57f, -3.5f, 3.5f, -3.5f),
                PathNode.RelativeReflectiveCurveTo(3.5f, 1.57f, 3.5f, 3.5f),
                PathNode.ReflectiveCurveTo(13.97f, 15.5f, 12.04f, 15.5f),
                PathNode.Close
            )
        )
    }
    val Shuffle by lazy {
        symbol("Shuffle",
            listOf(
                PathNode.MoveTo(10.59f, 9.17f),
                PathNode.LineTo(6.12f, 4.7f),
                PathNode.RelativeCurveTo(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f),
                PathNode.RelativeCurveTo(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f),
                PathNode.RelativeLineTo(4.46f, 4.46f),
                PathNode.RelativeLineTo(1.42f, -1.4f),
                PathNode.Close,
                PathNode.MoveTo(15.35f, 4.85f),
                PathNode.RelativeLineTo(1.19f, 1.19f),
                PathNode.LineTo(4.7f, 17.88f),
                PathNode.RelativeCurveTo(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f),
                PathNode.RelativeCurveTo(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f),
                PathNode.LineTo(17.96f, 7.46f),
                PathNode.RelativeLineTo(1.19f, 1.19f),
                PathNode.RelativeCurveTo(0.31f, 0.31f, 0.85f, 0.09f, 0.85f, -0.36f),
                PathNode.LineTo(20.0f, 4.5f),
                PathNode.RelativeCurveTo(0.0f, -0.28f, -0.22f, -0.5f, -0.5f, -0.5f),
                PathNode.RelativeHorizontalTo(-3.79f),
                PathNode.RelativeCurveTo(-0.45f, 0.0f, -0.67f, 0.54f, -0.36f, 0.85f),
                PathNode.Close,
                PathNode.MoveTo(14.83f, 13.41f),
                PathNode.RelativeLineTo(-1.41f, 1.41f),
                PathNode.RelativeLineTo(3.13f, 3.13f),
                PathNode.RelativeLineTo(-1.2f, 1.2f),
                PathNode.RelativeCurveTo(-0.31f, 0.31f, -0.09f, 0.85f, 0.36f, 0.85f),
                PathNode.RelativeHorizontalTo(3.79f),
                PathNode.RelativeCurveTo(0.28f, 0.0f, 0.5f, -0.22f, 0.5f, -0.5f),
                PathNode.RelativeVerticalTo(-3.79f),
                PathNode.RelativeCurveTo(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f),
                PathNode.RelativeLineTo(-1.19f, 1.19f),
                PathNode.RelativeLineTo(-3.13f, -3.14f),
                PathNode.Close
            )
        )
    }
    val SkipNext by lazy {
        symbol("SkipNext",
            listOf(
                PathNode.MoveTo(7.58f, 16.89f),
                PathNode.RelativeLineTo(5.77f, -4.07f),
                PathNode.RelativeCurveTo(0.56f, -0.4f, 0.56f, -1.24f, 0.0f, -1.63f),
                PathNode.LineTo(7.58f, 7.11f),
                PathNode.CurveTo(6.91f, 6.65f, 6.0f, 7.12f, 6.0f, 7.93f),
                PathNode.RelativeVerticalTo(8.14f),
                PathNode.RelativeCurveTo(0.0f, 0.81f, 0.91f, 1.28f, 1.58f, 0.82f),
                PathNode.Close,
                PathNode.MoveTo(16.0f, 7.0f),
                PathNode.RelativeVerticalTo(10.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.RelativeReflectiveCurveTo(1.0f, -0.45f, 1.0f, -1.0f),
                PathNode.VerticalTo(7.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.Close
            )
        )
    }
    val SkipPrevious by lazy {
        symbol("SkipPrevious",
            listOf(
                PathNode.MoveTo(7.0f, 6.0f),
                PathNode.RelativeCurveTo(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f),
                PathNode.RelativeVerticalTo(10.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f),
                PathNode.RelativeReflectiveCurveTo(-1.0f, -0.45f, -1.0f, -1.0f),
                PathNode.LineTo(6.0f, 7.0f),
                PathNode.RelativeCurveTo(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f),
                PathNode.Close,
                PathNode.MoveTo(10.66f, 12.82f),
                PathNode.RelativeLineTo(5.77f, 4.07f),
                PathNode.RelativeCurveTo(0.66f, 0.47f, 1.58f, -0.01f, 1.58f, -0.82f),
                PathNode.LineTo(18.01f, 7.93f),
                PathNode.RelativeCurveTo(0.0f, -0.81f, -0.91f, -1.28f, -1.58f, -0.82f),
                PathNode.RelativeLineTo(-5.77f, 4.07f),
                PathNode.RelativeCurveTo(-0.57f, 0.4f, -0.57f, 1.24f, 0.0f, 1.64f),
                PathNode.Close
            )
        )
    }
    val VolumeDown by lazy {
        symbol("VolumeDown",
            listOf(
                PathNode.MoveTo(18.5f, 12.0f),
                PathNode.RelativeCurveTo(0.0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f),
                PathNode.RelativeVerticalTo(8.05f),
                PathNode.RelativeCurveTo(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f),
                PathNode.Close,
                PathNode.MoveTo(5.0f, 10.0f),
                PathNode.RelativeVerticalTo(4.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.RelativeHorizontalTo(3.0f),
                PathNode.RelativeLineTo(3.29f, 3.29f),
                PathNode.RelativeCurveTo(0.63f, 0.63f, 1.71f, 0.18f, 1.71f, -0.71f),
                PathNode.VerticalTo(6.41f),
                PathNode.RelativeCurveTo(0.0f, -0.89f, -1.08f, -1.34f, -1.71f, -0.71f),
                PathNode.LineTo(9.0f, 9.0f),
                PathNode.HorizontalTo(6.0f),
                PathNode.RelativeCurveTo(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.Close
            ),
            mirrored = true
        )
    }
    val VolumeUp by lazy {
        symbol("VolumeUp",
            listOf(
                PathNode.MoveTo(3.0f, 10.0f),
                PathNode.RelativeVerticalTo(4.0f),
                PathNode.RelativeCurveTo(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f),
                PathNode.RelativeHorizontalTo(3.0f),
                PathNode.RelativeLineTo(3.29f, 3.29f),
                PathNode.RelativeCurveTo(0.63f, 0.63f, 1.71f, 0.18f, 1.71f, -0.71f),
                PathNode.LineTo(12.0f, 6.41f),
                PathNode.RelativeCurveTo(0.0f, -0.89f, -1.08f, -1.34f, -1.71f, -0.71f),
                PathNode.LineTo(7.0f, 9.0f),
                PathNode.LineTo(4.0f, 9.0f),
                PathNode.RelativeCurveTo(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f),
                PathNode.Close,
                PathNode.MoveTo(16.5f, 12.0f),
                PathNode.RelativeCurveTo(0.0f, -1.77f, -1.02f, -3.29f, -2.5f, -4.03f),
                PathNode.RelativeVerticalTo(8.05f),
                PathNode.RelativeCurveTo(1.48f, -0.73f, 2.5f, -2.25f, 2.5f, -4.02f),
                PathNode.Close,
                PathNode.MoveTo(14.0f, 4.45f),
                PathNode.RelativeVerticalTo(0.2f),
                PathNode.RelativeCurveTo(0.0f, 0.38f, 0.25f, 0.71f, 0.6f, 0.85f),
                PathNode.CurveTo(17.18f, 6.53f, 19.0f, 9.06f, 19.0f, 12.0f),
                PathNode.RelativeReflectiveCurveTo(-1.82f, 5.47f, -4.4f, 6.5f),
                PathNode.RelativeCurveTo(-0.36f, 0.14f, -0.6f, 0.47f, -0.6f, 0.85f),
                PathNode.RelativeVerticalTo(0.2f),
                PathNode.RelativeCurveTo(0.0f, 0.63f, 0.63f, 1.07f, 1.21f, 0.85f),
                PathNode.CurveTo(18.6f, 19.11f, 21.0f, 15.84f, 21.0f, 12.0f),
                PathNode.RelativeReflectiveCurveTo(-2.4f, -7.11f, -5.79f, -8.4f),
                PathNode.RelativeCurveTo(-0.58f, -0.23f, -1.21f, 0.22f, -1.21f, 0.85f),
                PathNode.Close
            ),
            mirrored = true
        )
    }

    private fun symbol(name: String, vararg paths: List<PathNode>, mirrored: Boolean = false): ImageVector {
        val built = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirrored)
        paths.forEach { built.addPath(it, PathFillType.NonZero, fill = SolidColor(Color.Black)) }
        return built.build()
    }
}
