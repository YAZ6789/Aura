package com.aura.foldmusic.services

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.exp

/**
 * What the music sounds like right now. The edge lights read [sound] itself on every frame. The rest is the same for
 * what is drawn on the screens, such as the needles of the tape player: it changes some fifteen times a second and lives
 * apart from [AuraUiState], so only the few things that dance with the beat follow it.
 */
object LiveBeat {
    val sound = Sound()
    private val quiet = List(Sound.BANDS) { 0.05f }

    var bands by mutableStateOf(quiet)
        private set
    var energy by mutableFloatStateOf(0f)
        private set
    var bass by mutableFloatStateOf(0f)
        private set
    var pulse by mutableFloatStateOf(0f)
        private set
    var voice by mutableFloatStateOf(0f)
        private set
    var accent by mutableFloatStateOf(0f)
        private set
    var tempo by mutableFloatStateOf(120f)
        private set
    /** True while the phone really hears the music, rather than Aura keeping time by itself. */
    var isHeard by mutableStateOf(false)
        private set

    /** Passes on what is heard at [now], in elapsed milliseconds. */
    fun show(now: Long, heard: Boolean) {
        val beat = sound.beat
        bands = sound.bands.toList()
        energy = sound.energy
        bass = sound.bass
        voice = sound.voice
        pulse = beat.strength * exp(-(now - sound.lastBeat(now)) / 110f)
        accent = sound.lastAccent(now).let { it.strength * exp(-(now - it.at) / 180f) }
        if (heard) tempo = sound.tempo
        isHeard = heard
    }

    /** Lets everything sink back to rest. False once there is nothing left to do. */
    fun fade(): Boolean {
        if (energy <= 0.01f && bass <= 0.01f && pulse <= 0.01f && voice <= 0.01f && accent <= 0.01f) return false
        fun down(v: Float) = if (v < 0.02f) 0f else v * 0.72f
        bands = bands.map { maxOf(0.05f, it * 0.72f) }
        energy = down(energy); bass = down(bass); pulse = down(pulse); voice = down(voice); accent = down(accent)
        return true
    }
}
