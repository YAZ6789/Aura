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

/**
 * Hardware posture classifier specifically designed for Samsung Galaxy Z Fold 8:
 * - COVER_FOLDED: Narrow outer cover screen (< 600dp wide)
 * - UNFOLDED_MAIN: Wide ~8.0–8.2" inner OLED display (>= 600dp wide, flat)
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
    val screenWidthDp = config.screenWidthDp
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

    val ff = foldingFeature
    val posture = when {
        ff != null &&
            ff.state == FoldingFeature.State.HALF_OPENED &&
            ff.orientation == FoldingFeature.Orientation.HORIZONTAL -> FoldPosture.FLEX_TABLETOP
        screenWidthDp >= 580 -> FoldPosture.UNFOLDED_MAIN
        else -> FoldPosture.COVER_FOLDED
    }

    return FoldDisplayInfo(
        posture = posture,
        hingeBoundsTopPx = ff?.bounds?.top ?: 0,
        hingeBoundsBottomPx = ff?.bounds?.bottom ?: 0,
        isSeparating = ff?.isSeparating == true
    )
}
