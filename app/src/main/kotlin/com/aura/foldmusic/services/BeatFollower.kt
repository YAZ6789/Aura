package com.aura.foldmusic.services

import com.aura.foldmusic.models.BeatReactivityMode
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Turns what Aura hears into the two things the edge lights move with, for the part of the music that was chosen. */
class BeatFollower {
    /** Short hits, 0 to 1. */
    var pulse = 0f
        private set
    /** The slow rise and fall underneath, 0 to 1. */
    var swell = 0f
        private set

    private var usualMid = 0.15f
    private var usualTreble = 0.12f

    fun hear(snap: BeatSnapshot, mode: BeatReactivityMode, sensitivity: Float) {
        // How far a part of the sound rises above what it usually is
        val midRise = max(0f, snap.midEnergy - usualMid * 1.06f)
        val trebleRise = max(0f, snap.trebleEnergy - usualTreble * 1.08f)
        usualMid += (snap.midEnergy - usualMid) * 0.08f
        usualTreble += (snap.trebleEnergy - usualTreble) * 0.08f
        val gain = 0.45f + sensitivity * 0.80f
        pulse = when (mode) {
            BeatReactivityMode.DRUM_KICKS -> snap.drumKick * 1.15f + snap.snareHit * 0.35f
            BeatReactivityMode.SMOOTH_BASS -> snap.bassEnergy * 0.85f + snap.drumKick * 0.35f
            BeatReactivityMode.CLAPS -> snap.snareHit * 1.5f * gain
            BeatReactivityMode.VOICE -> (midRise * 4.2f + snap.midEnergy * 0.25f) * gain
            BeatReactivityMode.HI_HATS -> (trebleRise * 5.5f + snap.trebleEnergy * 0.15f) * gain
            BeatReactivityMode.FULL_SPECTRUM -> snap.drumKick * 0.75f + snap.snareHit * 0.55f + snap.overallEnergy * 0.5f
        }.let { min(1f, it) }
        swell = when (mode) {
            BeatReactivityMode.DRUM_KICKS, BeatReactivityMode.SMOOTH_BASS -> snap.bassEnergy
            BeatReactivityMode.CLAPS -> snap.midEnergy * 0.6f + snap.trebleEnergy * 0.4f
            BeatReactivityMode.VOICE -> snap.midEnergy * 1.25f
            BeatReactivityMode.HI_HATS -> snap.trebleEnergy * 1.4f
            BeatReactivityMode.FULL_SPECTRUM -> snap.overallEnergy
        }.let { min(1f, it) }
    }

    /** Without permission to listen, Aura keeps a steady time by itself; [beats] counts on evenly. */
    fun guess(beats: Float, mode: BeatReactivityMode) {
        fun hit(at: Float) = exp(-(at - floor(at)) * 7.5f)
        val kick = hit(beats)
        val slow = 0.5f + 0.5f * sin(beats * 0.8f)
        pulse = when (mode) {
            BeatReactivityMode.CLAPS -> hit(beats / 2f + 0.5f)
            BeatReactivityMode.VOICE -> 0.15f + 0.45f * slow
            BeatReactivityMode.HI_HATS -> hit(beats * 2f) * 0.7f
            else -> kick
        }
        swell = when (mode) {
            BeatReactivityMode.VOICE -> 0.2f + 0.6f * slow
            BeatReactivityMode.CLAPS, BeatReactivityMode.HI_HATS -> 0.3f + 0.25f * slow
            else -> min(1f, 0.25f + kick * 0.72f)
        }
    }
}
