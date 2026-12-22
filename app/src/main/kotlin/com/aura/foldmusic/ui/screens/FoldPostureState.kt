package com.aura.foldmusic.ui.screens

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator

/**
 * Hardware posture classifier specifically designed for Samsung Galaxy Z Fold 8:
 * - COVER_FOLDED: 5.5" outer screen, 1248 x 1972 (10:16) — also used for narrow split-screen windows
 * - UNFOLDED_MAIN: 7.6" inner screen, 2448 x 1848 (4:3, landscape-first)
 * - FLEX_TABLETOP: Half-opened horizontal hinge posture (laptop/music-deck mode!)
 */
enum class FoldPosture {
    COVER_FOLDED,
    UNFOLDED_MAIN,
    FLEX_TABLETOP
}

data class FoldDisplayInfo(
    val posture: FoldPosture,
    val hingeBoundsTopPx: Int = 0,
    val hingeBoundsBottomPx: Int = 0,
    val isSeparating: Boolean = false
)

@Composable
fun rememberFoldDisplayInfo(activity: Activity): FoldDisplayInfo {
    val config = LocalConfiguration.current
    val windowWidthDp = config.screenWidthDp
    var foldingFeature by remember { mutableStateOf<FoldingFeature?>(null) }

    LaunchedEffect(activity) {
        WindowInfoTracker.getOrCreate(activity)
            .windowLayoutInfo(activity)
            .collect { layoutInfo ->
                foldingFeature = layoutInfo.displayFeatures
                    .filterIsInstance<FoldingFeature>()
                    .firstOrNull()
            }
    }

    // Tell the two panels apart by shape, not by dp width: dp changes with the "Screen zoom" setting,
    // while the shapes never do (inner 1.32, Ultra inner 1.11, cover 1.58, Ultra cover 2.33).
    val onInnerPanel = remember(config) {
        val b = WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(activity).bounds
        val long = maxOf(b.width(), b.height()).toFloat()
        val short = minOf(b.width(), b.height()).coerceAtLeast(1)
        long / short < 1.45f
    }

    val ff = foldingFeature
    val posture = when {
        onInnerPanel &&
            ff != null &&
            ff.state == FoldingFeature.State.HALF_OPENED &&
            ff.orientation == FoldingFeature.Orientation.HORIZONTAL -> FoldPosture.FLEX_TABLETOP
        onInnerPanel && windowWidthDp >= 500 -> FoldPosture.UNFOLDED_MAIN
        else -> FoldPosture.COVER_FOLDED
    }

    return FoldDisplayInfo(
        posture = posture,
        hingeBoundsTopPx = ff?.bounds?.top ?: 0,
        hingeBoundsBottomPx = ff?.bounds?.bottom ?: 0,
        isSeparating = ff?.isSeparating == true
    )
}
