package com.aura.foldmusic.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first

/** False where something is drawn but can't be seen: a player turned away, or under another page. Nothing moves there. */
internal val LocalSeen = compositionLocalOf { true }

/**
 * While the players are lifted or slide past each other, everything that moves by itself holds still: then the screen has
 * nothing to do but to move finished pictures.
 */
internal object Standstill {
    var on by mutableStateOf(false)

    suspend fun wait() { if (on) snapshotFlow { on }.first { !it } }
}

/**
 * Runs [step] with the seconds since the last one, about [fps] times a second, for as long as it answers true. The screen
 * can refresh 120 times a second; for things that move by themselves, half of that looks the same and costs half as much.
 */
internal suspend fun paced(fps: Int = 60, step: (Float) -> Boolean) {
    val gap = 1_000_000_000L / fps - 1_500_000L
    var last = 0L
    var go = true
    while (go) {
        if (Standstill.on) { Standstill.wait(); last = 0L }
        withFrameNanos { now ->
            if (last == 0L) { last = now; go = step(0f) }
            else if (now - last >= gap) { go = step(((now - last) / 1e9f).coerceAtMost(0.05f)); last = now }
        }
    }
}
