package com.aura.foldmusic.services

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * What the music sounds like right now. It changes about twenty times a second, so it lives apart from
 * [AuraUiState]: only the few things that dance with the beat follow it, and the rest of the screen stays still.
 */
object LiveBeat {
    private val quiet = List(24) { 0.05f }

    var bands by mutableStateOf(quiet)
        private set
    var energy by mutableFloatStateOf(0f)
        private set
    var bass by mutableFloatStateOf(0f)
        private set
    var pulse by mutableFloatStateOf(0f)
        private set
    var snare by mutableFloatStateOf(0f)
        private set
    var tempo by mutableFloatStateOf(120f)
        private set
    /** For the edge lights only, so nothing on screen has to follow them. */
    @Volatile var swell = 0f
    @Volatile var mid = 0f
    @Volatile var treble = 0f
    /** True while the phone really hears the music, rather than Aura keeping time by itself. */
    var isHeard by mutableStateOf(false)
        private set

    fun set(bands: List<Float>, energy: Float, bass: Float, pulse: Float, snare: Float) {
        this.bands = bands
        this.energy = energy
        this.bass = bass
        this.pulse = pulse
        this.snare = snare
    }

    fun heard(tempo: Float) {
        this.tempo = tempo
        isHeard = true
    }

    fun lost() { isHeard = false }

    /** Lets everything sink back to rest. False once there is nothing left to do. */
    fun fade(): Boolean {
        if (energy <= 0.01f && bass <= 0.01f && pulse <= 0.01f) return false
        fun down(v: Float) = if (v < 0.02f) 0f else v * 0.72f
        swell = down(swell); mid = down(mid); treble = down(treble)
        set(bands.map { maxOf(0.05f, it * 0.72f) }, down(energy), down(bass), down(pulse), down(snare))
        return true
    }
}
