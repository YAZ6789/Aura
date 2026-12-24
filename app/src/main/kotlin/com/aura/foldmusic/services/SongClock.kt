package com.aura.foldmusic.services

import android.os.SystemClock

/**
 * Where the song is: a known position, when Aura learned it, and how fast it is moving. The time shown is always worked
 * out from these, so it can't drift.
 */
internal class SongClock {
    private var at = 0.0
    private var setMs = 0L
    private var speed = 1f

    fun set(position: Double, speed: Float = 1f) {
        at = position
        setMs = SystemClock.elapsedRealtime()
        this.speed = speed
    }

    fun now(): Double = at + (SystemClock.elapsedRealtime() - setMs) / 1000.0 * speed
}
