package com.aura.foldmusic.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowMetricsCalculator
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * How the Galaxy Z Fold 8 is being held:
 * - COVER_FOLDED: 5.5" outer screen, 1248 x 1972 (10:16), also used for narrow split-screen windows
 * - UNFOLDED_MAIN: 7.6" inner screen, 2448 x 1848 (4:3, wide first, so the crease runs top to bottom)
 * - FLEX_BOOK: half open with the crease upright, like a book
 * - FLEX_TABLETOP: half open with the crease lying flat, like a laptop
 */
enum class FoldPosture { COVER_FOLDED, UNFOLDED_MAIN, FLEX_BOOK, FLEX_TABLETOP }

/** The crease is measured along the direction it divides: top to bottom for a laptop, left to right for a book. */
data class FoldDisplayInfo(
    val posture: FoldPosture,
    val hingeStartPx: Int = 0,
    val hingeEndPx: Int = 0,
    /** Degrees the app has to turn itself because the system did not turn the screen. */
    val turn: Int = 0
) {
    val isFlex get() = posture == FoldPosture.FLEX_BOOK || posture == FoldPosture.FLEX_TABLETOP
}

/** What the phone tells Aura about its hinge, shown in settings so it's clear why half-folded mode does or doesn't react. */
object HingeReadout {
    var angle by mutableStateOf<Float?>(null)
    var hasSensor by mutableStateOf(true)
}

/** The crease in window pixels: upright means it runs top to bottom. */
internal data class Crease(val upright: Boolean, val start: Int, val end: Int)

/** The decisions, kept apart from Android so they can be tested. */
internal object FoldLogic {
    /**
     * Samsung only reports "half open" between about 75 and 115 degrees, so the hinge angle decides as well.
     * Once half open it takes a clearer movement to leave than it took to enter.
     */
    fun isHalfOpen(reported: Boolean, angle: Float?, wasHalfOpen: Boolean): Boolean =
        reported || (angle != null && angle > 25f && angle < (if (wasHalfOpen) 166f else 158f))

    /**
     * The Fold 8 has no Flex mode of Samsung's own, so the system may not describe the crease at all. The inner
     * screen is wider than tall with the crease down the middle, which is enough to work it out.
     */
    fun creaseOf(width: Int, height: Int): Crease = if (width >= height) Crease(true, width / 2, width / 2) else Crease(false, height / 2, height / 2)

    /** Gravity along the crease is close to zero when the crease lies flat, whichever half the sensor sits in. */
    fun isCreaseLevel(alongCrease: Float, was: Boolean): Boolean = abs(alongCrease) < (if (was) 4.6f else 2.6f)

    /** Sensor axes follow the phone; this turns them to follow the screen (x to the right, y up). */
    fun toScreen(x: Float, y: Float, rotation: Int): Pair<Float, Float> = when (rotation) {
        Surface.ROTATION_90 -> -y to x
        Surface.ROTATION_180 -> -x to -y
        Surface.ROTATION_270 -> y to -x
        else -> x to y
    }

    /**
     * Which way to turn a wide picture so its top lands on the half that stands up. If the sensor's half is the
     * one lying flat it feels nothing sideways, and then the other half must be the one standing.
     * [sensorSide] is 1 when the sensor sits in the right half, -1 for the left.
     */
    fun turnFor(sideways: Float, sensorSide: Int, flipped: Boolean): Int {
        val up = if (abs(sideways) > 3f) (if (sideways > 0) 1 else -1) else -sensorSide
        return up * (if (flipped) -90 else 90)
    }
}

@Composable
fun rememberFoldDisplayInfo(activity: Activity, flexEnabled: Boolean, flipped: Boolean, onHinge: (Float) -> Unit = {}): FoldDisplayInfo {
    val config = LocalConfiguration.current
    var fold by remember { mutableStateOf<FoldingFeature?>(null) }
    var angle by remember { mutableStateOf<Float?>(null) }
    var halfOpen by remember { mutableStateOf(false) }
    val hinge by rememberUpdatedState(onHinge)

    LaunchedEffect(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
            fold = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
        }
    }

    val sensors = remember { activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    LifecycleStartEffect(sensors) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) { angle = event.values[0]; HingeReadout.angle = event.values[0]; hinge(event.values[0]) }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)
        HingeReadout.hasSensor = sensor != null
        if (sensor != null) sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onStopOrDispose { sensors.unregisterListener(listener) }
    }

    // Tell the two panels apart by shape, not by dp width: dp changes with the "Screen zoom" setting,
    // while the shapes never do (inner 1.32, Ultra inner 1.11, cover 1.58, Ultra cover 2.33).
    val screen = remember(config) { WindowMetricsCalculator.getOrCreate().computeMaximumWindowMetrics(activity).bounds }
    val onInnerPanel = maxOf(screen.width(), screen.height()).toFloat() / minOf(screen.width(), screen.height()).coerceAtLeast(1) < 1.45f
    val window = remember(config) { WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(activity).bounds }

    val crease = fold?.let {
        val upright = it.orientation == FoldingFeature.Orientation.VERTICAL
        if (upright) Crease(true, it.bounds.left, it.bounds.right) else Crease(false, it.bounds.top, it.bounds.bottom)
    } ?: FoldLogic.creaseOf(window.width(), window.height()).takeIf { window == screen }
    val between = flexEnabled && onInnerPanel && config.screenWidthDp >= 500 && crease != null &&
        FoldLogic.isHalfOpen(fold?.state == FoldingFeature.State.HALF_OPENED, angle, halfOpen)
    // Opening and closing the phone passes through every angle; only one that is held counts
    var arrivedAt by remember { mutableLongStateOf(-10_000L) }
    LaunchedEffect(onInnerPanel) { if (onInnerPanel) arrivedAt = SystemClock.elapsedRealtime() }
    LaunchedEffect(between, angle?.let { (it / 6f).toInt() }) {
        // Just opened: a slow hand mustn't set off laptop mode on the way, which would turn the screen twice
        if (between && !halfOpen) delay(if (SystemClock.elapsedRealtime() - arrivedAt < 2_000L) 900 else 380)
        halfOpen = between
    }
    val flex = between && halfOpen
    LaunchedEffect(flex) {
        // Half open, the screen may turn even if rotation is locked: standing like a laptop only works that way
        activity.requestedOrientation = if (flex) ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    val turn = rememberLaptopTurn(activity, sensors, flex && crease.upright, flipped)

    return when {
        flex && !crease.upright -> FoldDisplayInfo(FoldPosture.FLEX_TABLETOP, crease.start, crease.end)
        flex && turn == 90 -> FoldDisplayInfo(FoldPosture.FLEX_TABLETOP, window.width() - crease.end, window.width() - crease.start, turn)
        flex && turn == -90 -> FoldDisplayInfo(FoldPosture.FLEX_TABLETOP, crease.start, crease.end, turn)
        flex -> FoldDisplayInfo(FoldPosture.FLEX_BOOK, crease.start, crease.end)
        onInnerPanel && config.screenWidthDp >= 500 -> FoldDisplayInfo(FoldPosture.UNFOLDED_MAIN)
        else -> FoldDisplayInfo(FoldPosture.COVER_FOLDED)
    }
}

/** Notices the phone standing like a laptop while the screen still thinks it is upright. 0 when it isn't. */
@Composable
private fun rememberLaptopTurn(activity: Activity, sensors: SensorManager, watching: Boolean, flipped: Boolean): Int {
    var level by remember { mutableStateOf(false) }
    var sideways by remember { mutableFloatStateOf(0f) }
    var sensorSide by remember { mutableStateOf(1) }

    LifecycleStartEffect(watching) {
        level = false
        val listener = object : SensorEventListener {
            var x = 0f
            var y = 9.8f
            var changedAt = 0L
            override fun onSensorChanged(event: SensorEvent) {
                @Suppress("DEPRECATION") val rotation = activity.windowManager.defaultDisplay.rotation
                val (sx, sy) = FoldLogic.toScreen(event.values[0], event.values[1], rotation)
                x += (sx - x) * 0.2f
                y += (sy - y) * 0.2f
                val now = SystemClock.elapsedRealtime()
                val next = FoldLogic.isCreaseLevel(y, level)
                if (next == level) changedAt = now
                // Wait a moment: the system may be about to turn the screen by itself
                else if (now - changedAt > 850L) {
                    if (next) {
                        sideways = x
                        if (abs(x) > 3f) sensorSide = if (x > 0) 1 else -1
                    }
                    level = next
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        val sensor = sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (watching && sensor != null) sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onStopOrDispose { sensors.unregisterListener(listener) }
    }
    return if (watching && level) FoldLogic.turnFor(sideways, sensorSide, flipped) else 0
}

/** Lays the content out for a screen turned by [degrees] and draws it turned; touches follow along. */
fun Modifier.turned(degrees: Int): Modifier = if (degrees == 0) this else layout { measurable, c ->
    val p = measurable.measure(Constraints.fixed(c.maxHeight, c.maxWidth))
    layout(c.maxWidth, c.maxHeight) {
        p.placeWithLayer((c.maxWidth - p.width) / 2, (c.maxHeight - p.height) / 2) { rotationZ = degrees.toFloat() }
    }
}

/** From the top down to the crease, or half the screen when the crease isn't known. */
fun Modifier.upperHalf(creasePx: Int): Modifier = layout { measurable, c ->
    val known = creasePx > c.maxHeight * 0.25f && creasePx < c.maxHeight * 0.75f
    val p = measurable.measure(Constraints.fixed(c.maxWidth, if (known) creasePx else c.maxHeight / 2))
    layout(p.width, p.height) { p.place(0, 0) }
}
