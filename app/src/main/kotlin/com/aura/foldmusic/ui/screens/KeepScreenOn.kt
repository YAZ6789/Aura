package com.aura.foldmusic.ui.screens

import android.provider.Settings
import android.view.Window
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay

/** How long the screen stays on once the music is paused and nobody touches it. */
private const val AFTER_PAUSE = 60_000L

/**
 * Keeps the screen on while music plays, and lets it go dark about a minute after it is paused. An app can't switch the
 * screen off: it hands it back to the phone early enough for the phone's own timeout to end at that minute. Where that
 * timeout is longer, everything turns black in the meantime. [touched] changes with every touch and starts the minute
 * again. [patient] waits for the night clock, which comes later than that.
 */
@Composable
internal fun KeepScreenOn(window: Window, on: Boolean, playing: Boolean, patient: Boolean, wait: Long = AFTER_PAUSE, touched: () -> Int) {
    var dark by remember { mutableStateOf(false) }
    val touch = touched()
    LaunchedEffect(on, playing, patient, touch) {
        dark = false
        if (!on) { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); return@LaunchedEffect }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (playing || patient) return@LaunchedEffect
        val phones = Settings.System.getInt(window.context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, 30_000).toLong().coerceIn(0L, wait)
        delay(wait - phones)
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) // from here the phone counts by itself
        delay(phones)
        dark = true
    }
    if (!dark) return
    DisposableEffect(Unit) {
        fun glass(v: Float) { window.attributes = window.attributes.apply { screenBrightness = v } }
        glass(0f)
        onDispose { glass(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) }
    }
    // The touch that wakes it does nothing else
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } })
}
