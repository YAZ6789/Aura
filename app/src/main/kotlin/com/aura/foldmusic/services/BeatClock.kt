package com.aura.foldmusic.services

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/** A beat: when it was, how strong (0 to 1), and when the next one is due; 0 when nobody can tell. In elapsed milliseconds. */
class Beat(val at: Long, val strength: Float, val next: Long = 0L, val period: Float = 0f) {
    companion object { val NONE = Beat(-10_000L, 0f) }
}

/**
 * Finds the beat in a song and counts along with it, so the light can be there at the very moment of the next one instead
 * of a little after it. It remembers the last eight seconds of hits, looks which spacing repeats itself, and keeps
 * its count in step with what it hears. Without a steady beat it only follows the hits that really come.
 */
class BeatClock {
    var beat: Beat = Beat.NONE
        private set
    /** Milliseconds between two beats, while they are steady. */
    var period = 0f
        private set
    var isSteady = false
        private set

    private val hits = FloatArray(SLOTS)
    private val force = FloatArray(SLOTS)
    private val window = FloatArray(WINDOW)
    private val alike = FloatArray(FAR + 2)
    private var slot = -1L
    private var heard = 0
    private var untilLook = 0
    private var peak = 0f
    private var strongest = 0f
    private var usual = 0f
    private var last = 0f
    private var trust = 0
    private var offBeat = 0
    private var next = 0.0
    private var felt = 0.6f
    private var toFeel = 0L
    private var rival = 0f
    private var rivalFor = 0

    fun forget() {
        hits.fill(0f)
        force.fill(0f)
        strongest = 0f
        slot = -1L; heard = 0; untilLook = 0; peak = 0f; usual = 0f; last = 0f
        trust = 0; offBeat = 0; next = 0.0; felt = 0.6f; toFeel = 0L; rival = 0f; rivalFor = 0
        period = 0f
        isSteady = false
        beat = Beat.NONE
    }

    /** Takes in how clearly something began at [at], in elapsed milliseconds, and how [loud] it was. To be called many times a second. */
    fun hear(hit: Float, loud: Float, at: Long) {
        val now = (at / STEP).toLong()
        if (slot < 0 || now < slot || now - slot > SLOTS / 4) { forget(); slot = now - 1 }
        if (now == slot) { hits[at(slot)] = max(hits[at(slot)], hit); force[at(slot)] = max(force[at(slot)], loud) }
        while (slot < now) {
            slot++; heard++; untilLook--
            hits[at(slot)] = hit; force[at(slot)] = loud
            peak = max(hit, peak * 0.9988f); strongest = max(loud, strongest * 0.9992f)
        }
        usual += (hit - usual) * 0.02f

        // Never while a beat is falling: the light may be on its way already
        if (untilLook <= 0 && heard > 170 && !(isSteady && (next - at < 60 || at - beat.at < 60))) { untilLook = 24; look(at) }
        if (isSteady) count(at) else follow(hit, loud, at)
        last = hit
    }

    private fun at(slot: Long) = (slot % SLOTS).toInt()

    /** The hits as they come, never two in quick succession. The longer none was clear enough, the smaller one may be. */
    private fun follow(hit: Float, loud: Float, at: Long) {
        val eager = 0.62f + 0.38f * ((at - beat.at - 900L) / 2_400f).coerceIn(0f, 1f)
        val enough = max(usual * (3.4f - 1.6f * eager), peak * (0.62f - 0.34f * eager))
        if (hit > enough && hit >= last && hit > 0.02f && at - beat.at > 240L) beat = Beat(at, (0.35f + 0.65f * loud / max(strongest, 1e-4f)).coerceAtMost(1f))
    }

    private fun count(at: Long) {
        // How hard the last beat really was; one that stays out a few times makes the light rest
        if (toFeel in 1..(at - 80L)) {
            var top = 0f
            for (s in ((toFeel - 60L) / STEP).toLong()..((toFeel + 70L) / STEP).toLong()) if (s <= slot && slot - s < SLOTS) top = max(top, force[at(s)])
            felt += (min(1f, 1.3f * top / max(strongest, 1e-4f)) - felt) * 0.45f
            toFeel = 0L
        }
        while (at >= next) {
            val strength = if (felt < 0.04f) 0f else 0.25f + 0.75f * felt
            val on = next.toLong()
            next += period
            beat = Beat(on, strength, next.toLong(), period)
            toFeel = on
        }
    }

    /** Which spacing repeats itself, and where in it the beat falls. */
    private fun look(at: Long) {
        val n = min(heard, WINDOW)
        var mean = 0f
        for (i in 0 until n) { window[i] = hits[at(slot - n + 1 + i)]; mean += window[i] }
        mean /= n
        for (i in 0 until n) window[i] -= mean
        fun likeness(lag: Int): Float { var sum = 0f; for (i in 0 until n - lag) sum += window[i] * window[i + lag]; return sum / (n - lag) }
        val all = likeness(0)
        if (all < 1e-7f) { lose(); return }
        val far = min(FAR, n * 2 / 3)
        for (lag in NEAR - 1..far + 1) alike[lag] = likeness(lag) / all

        fun near(lag: Float): Float { val i = floor(lag).toInt(); if (i > far) return 0f; val f = lag - i; return alike[i] * (1 - f) + alike[i + 1] * f }
        var best = 0
        var bestScore = 0f
        for (lag in NEAR..SLOW) {
            val octaves = ln(lag * STEP / 480f) / LN2
            var score = (alike[lag] + 0.5f * near(lag * 2f) + 0.25f * near(lag * 4f)) * exp(-0.5f * octaves * octaves / 0.42f)
            if (period > 0f && abs(lag * STEP / period - 1f) < 0.05f) score *= 1.18f // stay with it unless another is clearly better
            if (score > bestScore) { bestScore = score; best = lag }
        }
        if (best == 0) { lose(); return }
        // Four beats further on, the same spacing can be read four times as finely
        val times = if (best * 4 + 3 < far) 4 else if (best * 2 + 3 < far) 2 else 1
        val found = summit(best * times, 1 + times / 2) / times * STEP

        if (period > 0f && abs(found / period - 1f) > 0.06f) {
            if (abs(found - rival) < rival * 0.04f) rivalFor++ else { rival = found; rivalFor = 1 }
            if (rivalFor < 4) { if (rivalFor > 1) trust(-1); return } // a break or a fill isn't a new tempo yet
            next = 0.0
            period = found
        } else period = if (period == 0f) found else period + (found - period) * 0.12f // the count itself follows a drummer more closely
        rivalFor = 0

        // Where the beat falls: the place that was hit hardest again and again
        val p = period / STEP
        val steps = p.toInt()
        var top = 0f
        var where = 0f
        var sum = 0f
        fun comb(shift: Float): Float {
            var s = 0f
            var weight = 1f
            for (k in 0 until 8) {
                val i = n - 1 - shift - k * p
                if (i < 1) break
                val a = i.toInt()
                val f = i - a
                s += weight * (window[a] * (1 - f) + (if (a + 1 < n) window[a + 1] else 0f) * f + 0.5f * window[a - 1])
                weight *= 0.78f
            }
            return s
        }
        for (i in 0 until steps) { val c = comb(i.toFloat()); sum += max(0f, c); if (c > top) { top = c; where = i.toFloat() } }
        val a = comb(where - 0.5f)
        val b = comb(where + 0.5f)
        if (max(a, b) > top) where += if (a > b) -0.5f else 0.5f
        val clear = top / max(sum / steps, 1e-6f)

        trust(if (alike[best] > 0.20f && clear > 2.2f) 1 else if (alike[best] < 0.12f || clear < 1.8f) -1 else 0)

        val on = slot * STEP - where * STEP.toDouble() - LATE
        if (next == 0.0) next = on
        var error = (on - next) % period
        if (error > period / 2) error -= period
        if (error < -period / 2) error += period
        if (abs(error) < period * 0.18f) { next += error * 0.5; period += error.toFloat() * 0.10f; offBeat = 0 } else if (++offBeat >= 4) { next += error; offBeat = 0 }
        while (next <= at) next += period
        // Not the same beat twice
        if (next - beat.at < period * 0.6f) next += period
        if (isSteady) beat = Beat(beat.at, beat.strength, next.toLong(), period)
    }

    /** The exact top of the likeness around [lag], between two steps. */
    private fun summit(lag: Int, reach: Int): Float {
        var i = lag
        for (k in lag - reach..lag + reach) if (alike[k] > alike[i]) i = k
        val bend = alike[i - 1] - 2 * alike[i] + alike[i + 1]
        return i + if (bend < 0f) (0.5f * (alike[i - 1] - alike[i + 1]) / bend).coerceIn(-0.5f, 0.5f) else 0f
    }

    private fun trust(change: Int) {
        trust = (trust + change).coerceIn(0, 5)
        if (!isSteady && trust >= 3) { isSteady = true; felt = 0.7f }
        if (isSteady && trust == 0) isSteady = false
    }

    private fun lose() { trust(-1); if (!isSteady) { period = 0f; next = 0.0 } }

    companion object {
        /** Milliseconds one remembered hit stands for. */
        const val STEP = 16f
        private const val SLOTS = 512
        private const val WINDOW = 440
        /** Beats from 0.29 to 1.06 seconds apart, and how far their repeats are followed. */
        private const val NEAR = 18
        private const val SLOW = 66
        private const val FAR = 270
        /** A hit is heard only once some of it has sounded. */
        private const val LATE = 10.0
        private const val LN2 = 0.6931472f
    }
}
