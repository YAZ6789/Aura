package com.aura.foldmusic.services

import android.os.SystemClock

/**
 * Where the song is: a known position, when Aura learned it, and how fast it is moving. The time shown is always worked
 * out from these, so it can't drift.
 */
internal class SongClock {
    private class Spot(val at: Double, val setMs: Long, val speed: Float)
    @Volatile private var spot = Spot(0.0, 0L, 1f)

    fun set(position: Double, speed: Float = 1f) { spot = Spot(position, SystemClock.elapsedRealtime(), speed) }

    fun now(): Double = at(SystemClock.elapsedRealtime())

    /** Where the song is at [ms], in elapsed milliseconds. May be asked from any thread. */
    fun at(ms: Long): Double = spot.run { at + (ms - setMs) / 1000.0 * speed }
}
