package com.aura.foldmusic.rendering

import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * Where the edge lights are in their movement: how bright, how far around, which wave is where. It belongs to the light
 * and not to the view that draws it, so when Aura is left and the layer over other apps takes over, or the other way
 * round, the light simply goes on.
 */
class LightMotion(private val state: EdgeLightStateBox) {
    var flow = 0f
        private set
    private var tempo = 1f

    val colors = Array(4) { FloatArray(3) }
    var beat = 0f
        private set
    var swell = 0f
        private set
    var kick = 0f
        private set
    var bass = 0.08f
        private set
    var mid = 0f
        private set
    var treble = 0f
        private set
    var voice = 0f
        private set
    var tune = 0.5f
        private set
    // Following the words: what is left between two of them, the drums underneath, and how many there were
    private var glow = 0f
    private var word = 0f
    private var drum = 0f
    private var turn = 0
    private var turnedAt = 0L
    val bands = FloatArray(24) { 0.05f }

    // The last three beats, each travelling its own way: how far (0 to 1) and how strong
    val rings = FloatArray(3) { 1f }
    val ringPower = FloatArray(3)
    private var nextRing = 0
    private var ringFor = 0L
    private var sinceRing = 10f
    var intensity = 0f
        private set

    /** How far up the light reaches: 0 is only the bottom, 1 all the way to the top middle. */
    var fill = 1f
        private set
    /** How strong it is where it is, on its way in or out. */
    var level = 1f
        private set
    private var movedAt = 0L
    private var steppedAt = 0L

    private val isHidden get() = state.place == EdgeLightStateBox.HIDDEN
    private val isDark get() = isHidden && level <= 0f
    val needsFrames get() = !isDark && (state.isLit || intensity >= FAINT)
    /** On its way to another place, which has to look smooth whatever else goes on. */
    val isMoving get() = when (state.place) {
        EdgeLightStateBox.HIDDEN -> level > 0f
        EdgeLightStateBox.BOTTOM -> level < 1f || fill > 0f
        else -> level < 1f || fill < 1f
    }
    val isAtBottom get() = state.place == EdgeLightStateBox.BOTTOM && fill <= 0f

    /** A view starts to draw. Unless another one did so just now, the light comes up anew where it belongs. */
    fun begin() {
        if (steppedAt != 0L && SystemClock.elapsedRealtime() - steppedAt < 1_500L) return
        fill = if (state.place == EdgeLightStateBox.FULL) 1f else 0f
        level = if (isHidden) 0f else 1f
        intensity = 0f
        for (i in 0 until 4) state.targetColors[i].copyInto(colors[i], 0, 0, 3)
        rest()
    }

    /** Nothing is drawn for a while: the time until it goes on doesn't count. */
    fun rest() { movedAt = 0L; steppedAt = 0L }

    /** Another pattern fades in. */
    fun newPattern() { intensity *= 0.15f }

    /** Towards the place it is wanted at. */
    fun move() {
        val now = SystemClock.elapsedRealtime()
        val dt = if (movedAt == 0L) 0f else (now - movedAt).coerceAtMost(60L) / 1000f
        movedAt = now
        fun toward(v: Float, to: Float, seconds: Float) = if (v < to) minOf(to, v + dt / seconds) else maxOf(to, v - dt / seconds)
        when (state.place) {
            EdgeLightStateBox.HIDDEN -> { level = toward(level, 0f, 0.35f); if (level <= 0f) fill = 0f }
            EdgeLightStateBox.BOTTOM -> { level = toward(level, 1f, 0.6f); fill = toward(fill, 0f, 2.6f) }
            else -> { level = toward(level, 1f, 0.5f); fill = toward(fill, 1f, 1.5f) }
        }
        if (!state.isLit && intensity < FAINT) intensity = 0f
    }

    /** Everything on by the time since the last frame. */
    fun step() {
        val now = SystemClock.elapsedRealtime()
        val dt = if (steppedAt == 0L) 0f else (now - steppedAt).coerceIn(0L, 100L) / 1000f
        steppedAt = now
        listen(dt)
    }

    /**
     * Eases everything towards what is heard now: quick to rise, slow to sink. How quick is up to Feel, from the pace of
     * the first Aura (Snappy) to a gentle one (Smooth). Only the pace changes; the light is worked out anew for every
     * frame either way.
     */
    private fun listen(dt: Float) {
        val feel = state.feel.coerceIn(0f, 1f)
        fun between(snappy: Float, smooth: Float) = snappy + (smooth - snappy) * feel
        fun ease(v: Float, to: Float, up: Float, down: Float = up) = v + (to - v) * (1f - exp(-dt / (if (to > v) up else down)))

        intensity = ease(intensity, if (state.isLit) state.intensity else 0f, 0.16f)

        val sound = state.sound
        val hears = state.follows != EdgeLightStateBox.NOTHING && state.isPlaying
        val follows = state.follows
        val now = SystemClock.elapsedRealtime()
        val byWords = follows == EdgeLightStateBox.ACCENTS
        val accent = sound.lastAccent(now)
        val last = if (byWords) accent.at else sound.lastBeat(now)
        val fresh = hears && now - last < (if (byWords) WORD else HOLD) && if (byWords) accent.flashes else follows == EdgeLightStateBox.BEAT
        val pulse = if (!fresh) 0f else if (byWords) accent.strength else sound.beat.strength
        if (byWords) {
            // Up at once and softly down again. While words follow each other some light stays, so it flows from one to the next
            val since = now - accent.at
            word = ease(word, pulse, between(0.018f, 0.045f), between(0.13f, 0.30f))
            glow = ease(glow, if (hears && since < 700L) (if (accent.flashes) 0.55f else 0.75f) * accent.strength else 0f, between(0.09f, 0.16f), between(0.55f, 0.90f))
            drum = ease(drum, if (hears && now - sound.lastBeat(now) < HOLD) sound.beat.strength else 0f, between(0.010f, 0.022f), between(0.075f, 0.17f))
            kick = 1f - (1f - word) * (1f - 0.42f * glow) * (1f - 0.16f * drum)
            beat = kick
            if (fresh && abs(accent.at - turnedAt) > 200L) { turnedAt = accent.at; turn++ }
        } else {
            beat = ease(beat, pulse, between(0.010f, 0.022f), between(0.075f, 0.17f))
            kick = ease(kick, pulse, between(0.007f, 0.012f), between(0.050f, 0.075f))
            word = 0f; glow = 0f; drum = 0f; turn = 0
        }
        // Each word moves the colors on by one, and the one that leads tints all the others
        for (i in 0 until 4) for (c in 0 until 3) {
            fun color(of: Int) = state.targetColors.getOrNull(of % 4)?.getOrNull(c) ?: 0.7f
            colors[i][c] = if (byWords) ease(colors[i][c], color(i + turn) * 0.45f + color(turn) * 0.55f, between(0.11f, 0.24f)) else ease(colors[i][c], color(i), 0.28f)
        }
        when (follows) {
            EdgeLightStateBox.BEAT, EdgeLightStateBox.NOTHING -> {
                bass = ease(bass, if (hears) sound.bass else 0.08f, 0.012f, 0.060f)
                swell = ease(swell, if (hears) sound.bass else 0.10f, between(0.018f, 0.070f), between(0.070f, 0.30f))
            }
            EdgeLightStateBox.ACCENTS -> {
                bass = ease(bass, 0.12f + 0.35f * glow + if (hears) 0.12f * sound.bass else 0f, 0.05f, 0.12f)
                swell = ease(swell, 0.10f + 0.50f * glow, 0.05f, 0.20f)
            }
            // Deep and slow, like breathing
            EdgeLightStateBox.BASS -> {
                swell = ease(swell, if (hears) sound.bass else 0.10f, between(0.10f, 0.28f), between(0.30f, 0.90f))
                bass = swell
            }
            else -> {
                bass = ease(bass, 0.12f, 0.2f)
                swell = ease(swell, if (hears) 0.15f + 0.45f * sound.voice else 0.10f, between(0.05f, 0.12f), between(0.15f, 0.45f))
            }
        }
        voice = ease(voice, if (hears) sound.voice else 0f, between(0.045f, 0.12f), between(0.14f, 0.45f))
        tune = ease(tune, sound.tune, between(0.10f, 0.30f))
        mid = ease(mid, if (hears) sound.mid else 0.10f, between(0.047f, 0.080f), between(0.047f, 0.25f))
        treble = ease(treble, if (hears) sound.treble else 0.15f, between(0.040f, 0.050f), between(0.040f, 0.22f))
        tempo = ease(tempo, if (hears) (0.72f + 0.28f * sound.tempo / 120f) * (0.85f + 0.45f * sound.energy) else 0.6f, 0.8f)
        flow = (flow + dt * (state.speed / 0.65f) * tempo * if (state.direction < 0f) -1f else 1f) % 8192f

        val live = sound.bands
        for (i in 0 until 24) {
            // High notes are always weaker, so they get a little help; at rest a slow swell keeps the waves alive
            val to = if (hears) (live[i] * (0.86f + i * 0.030f)).coerceAtMost(1f) else 0.10f + 0.06f * sin(flow * 0.7f + i * 0.55f)
            bands[i] = ease(bands[i], to, between(0.023f, 0.055f), between(0.075f, 0.24f))
        }

        // Each beat sends a ring on its way; without one to follow, a quiet one now and then
        sinceRing += dt
        val strong = fresh && last != ringFor && pulse > 0.15f && sinceRing > 0.24f
        if (strong || (!hears && sinceRing > 3.4f) || (hears && sinceRing > 2.6f)) {
            if (strong) ringFor = last
            sinceRing = 0f
            rings[nextRing] = 0f
            ringPower[nextRing] = if (strong) 0.55f + 0.45f * pulse else 0.38f
            nextRing = (nextRing + 1) % 3
        }
        val run = 0.62f + 0.38f * (state.speed / 0.65f)
        for (i in 0 until 3) rings[i] = (rings[i] + dt * run / 1.25f).coerceAtMost(1f)
    }

    private companion object {
        /** Weaker than this nobody sees it. */
        const val FAINT = 0.004f
        /** How long a beat pushes, in milliseconds, before the light may fade again. */
        const val HOLD = 55L
        /** A word pushes a little longer, and may still grow meanwhile. */
        const val WORD = 110L
    }
}
