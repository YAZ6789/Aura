package com.aura.foldmusic.services

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** What the music does right now. Written by whoever listens, read by the lights on every frame. All from 0 to 1. */
class Sound {
    @Volatile var beat = Beat.NONE
    /** The last word or note that stood out. Only kept while somebody follows it: see [Accents.isWanted]. */
    @Volatile var accent = Accent.NONE
    @Volatile var energy = 0f
    @Volatile var bass = 0f
    @Volatile var mid = 0f
    @Volatile var treble = 0f
    /** How strongly a voice or melody sounds, without the drums. */
    @Volatile var voice = 0f
    /** Where that voice is between its lowest and its highest notes. */
    @Volatile var tune = 0.5f
    @Volatile var tempo = 120f
    @Volatile var bands = FloatArray(BANDS) { 0.05f }

    /** The next beat is counted on, so it is there in time even if the news about it comes late. */
    fun lastBeat(now: Long): Long = beat.let { if (it.next in 1..now) it.next else it.at }

    fun lastAccent(now: Long): Accent = accent.let { a -> a.then?.takeIf { it.at <= now } ?: a }

    /** A silent moment in a song. */
    fun hush() {
        if (energy == 0f) return
        beat = Beat(beat.at, beat.strength)
        energy = 0f; bass = 0f; mid = 0f; treble = 0f; voice = 0f
        bands = FloatArray(BANDS) { 0.05f }
    }

    /** When Aura can't hear the music, it keeps a steady time by itself, and takes the words from the lyrics if they have times. */
    fun guess(now: Long, words: Accent?) {
        val on = now - now % GUESS
        val since = (now - on) / GUESS.toFloat()
        val t = now / 1000.0
        val kick = exp(-since * 7.5f)
        fun wave(speed: Double, from: Double = 0.0) = (0.5 + 0.5 * sin(t * speed + from)).toFloat()
        beat = Beat(on, 0.85f, on + GUESS, GUESS.toFloat())
        accent = words ?: Accent(on, 0.85f, then = Accent(on + GUESS, 0.85f))
        energy = min(1f, 0.28f + kick * 0.55f)
        bass = 0.15f + 0.75f * wave(1.6)
        mid = 0.35f + kick * 0.35f
        treble = 0.28f + wave(7.5) * 0.35f
        voice = 0.35f + 0.55f * wave(1.1, 1.0)
        tune = 0.15f + 0.70f * (0.6f * wave(0.9) + 0.4f * wave(2.3, 2.0))
        tempo = 60_000f / GUESS
        bands = FloatArray(BANDS) { i -> min(1f, 0.14f + wave(3.2 + i * 0.28, i * 0.65) * 0.52f + if (i < 5) kick * 0.65f else 0f) }
    }

    companion object {
        const val BANDS = 24
        private const val GUESS = 500L
    }
}

/**
 * Takes short pieces of the music, some sixty times a second, and works out what the lights need to know. It keeps to its
 * own thread and uses the same memory over and over.
 */
class Ear(private val sound: Sound) {
    val clock = BeatClock()
    val accents = Accents(sound)
    /** Whether the last piece held any sound at all. */
    var hears = false
        private set

    private val re = FloatArray(SIZE)
    private val im = FloatArray(SIZE)
    private val hann = FloatArray(SIZE) { (0.5 - 0.5 * cos(2 * PI * it / SIZE)).toFloat() }
    private val turnRe = FloatArray(SIZE / 2) { cos(-2 * PI * it / SIZE).toFloat() }
    private val turnIm = FloatArray(SIZE / 2) { sin(-2 * PI * it / SIZE).toFloat() }
    private val mags = FloatArray(HALF)
    private val was = FloatArray(HALF)
    /** The spectrum of this piece and the two before it, as loud as it sounds to an ear. */
    private var loud = FloatArray(HALF)
    private var before = FloatArray(HALF)
    private var earlier = FloatArray(HALF)
    /** What lasts longer than a drum hit. */
    private val held = FloatArray(HALF)
    private val from = IntArray(Sound.BANDS) { (HALF - 1.0).pow(it / 24.0).toInt().coerceIn(1, HALF - 1) }
    private val to = IntArray(Sound.BANDS) { (HALF - 1.0).pow((it + 1) / 24.0).toInt().coerceIn(from[it], HALF - 1) }
    // Taken in turns, so the drawing thread never reads the one being written
    private val spare = Array(3) { FloatArray(Sound.BANDS) }
    private var turn = 0
    private var lastAt = 0L

    private val lowHits = Level(6f, 0f)
    private val midHits = Level(6f, 0f)
    private val highHits = Level(6f, 0f)
    private val bassLevel = Level(9f, 4f)
    private val midLevel = Level(9f, 4f)
    private val highLevel = Level(9f, 4f)
    private val voiceLevel = Level(9f, 5f)
    private val height = Level(14f, 14f)
    private var gain = 1f
    private var voice = 0f
    private var tune = 0.5f

    fun forget() {
        clock.forget()
        accents.forget()
        lastAt = 0L
        listOf(was, before, earlier, loud, held).forEach { it.fill(0f) }
        listOf(lowHits, midHits, highHits, bassLevel, midLevel, highLevel, voiceLevel, height).forEach { it.forget() }
    }

    /** [wave] is what Android's Visualizer gives: [SIZE] samples around 128. [rate] is in samples a second. */
    fun hear(wave: ByteArray, rate: Float, at: Long) {
        var strongest = 0
        for (i in 0 until SIZE) {
            val x = (wave[i].toInt() and 0xFF) - 128
            strongest = max(strongest, if (x < 0) -x else x)
            re[i] = x / 128f * hann[i]
            im[i] = 0f
        }
        hears = strongest > 2
        if (!hears) {
            sound.hush()
            if (accents.isWanted) { mags.fill(0f); accents.hear(mags, rate / SIZE, at) }
            return
        }
        val dt = if (lastAt == 0L) 0.016f else ((at - lastAt) / 1000f).coerceIn(0.001f, 0.2f)
        lastAt = at
        transform()

        val old = earlier
        earlier = before; before = loud; loud = old
        for (k in 1 until HALF) {
            mags[k] = sqrt(re[k] * re[k] + im[k] * im[k]) * 4f / SIZE
            loud[k] = ln(1f + 60f * mags[k])
            // Rises slowly and sinks at once: a voice stays, a drum is gone before it counts
            held[k] = if (loud[k] < held[k]) loud[k] else held[k] + (loud[k] - held[k]) * (1f - exp(-dt / 0.07f))
        }
        val bin = rate / SIZE
        fun place(hz: Float) = (hz / bin).toInt().coerceIn(1, HALF - 1)
        if (accents.isWanted) {
            if (sound.accent.then != null) sound.accent = Accent.NONE // Aura kept time itself until now
            accents.hear(mags, bin, at)
        }
        val low = place(150f)
        val middle = place(2_000f)
        val high = place(9_000f)

        // Drums are what is suddenly there
        fun rise(a: Int, b: Int): Float { var s = 0f; for (k in a..b) s += max(0f, loud[k] - max(before[k], earlier[k])); return s / (b - a + 1) }
        val hit = lowHits.share(rise(1, low), dt) + 0.55f * midHits.share(rise(low + 1, middle), dt) + 0.22f * highHits.share(rise(middle + 1, high), dt)
        var force = 0f
        for (k in 1..middle) force += max(0f, mags[k] - was[k])
        mags.copyInto(was)
        clock.hear(hit / 1.77f, force, at)

        fun mean(of: FloatArray, a: Int, b: Int): Float { var s = 0f; for (k in a..b) s += of[k]; return s / (b - a + 1) }
        val bass = bassLevel.of(mean(loud, 1, place(180f)), dt)
        val mid = midLevel.of(mean(loud, place(250f), middle), dt)
        val treble = highLevel.of(mean(loud, middle + 1, high), dt)

        // The melody: which of the notes that last stands out
        val first = place(190f)
        val lastNote = place(1_900f)
        var weight = 0f
        var where = 0f
        for (k in first..lastNote) { val w = held[k] * held[k] * held[k]; weight += w; where += w * ln(k * bin / 190f) }
        val sings = voiceLevel.of(mean(held, first, lastNote), dt)
        voice += (sings - voice) * (1f - exp(-dt / 0.05f))
        if (weight > 1e-4f) tune += (height.of(where / weight, dt) - tune) * (1f - exp(-dt / 0.09f)) * (0.3f + 0.7f * sings)

        val bands = spare[turn]
        turn = (turn + 1) % spare.size
        var top = 0f
        for (b in 0 until Sound.BANDS) { var s = 0f; for (k in from[b]..to[b]) s += mags[k]; bands[b] = s / (to[b] - from[b] + 1); top = max(top, bands[b]) }
        // Quiet recordings get as lively a picture as loud ones
        gain += (min(60f, 0.55f / max(top, 0.004f)) - gain) * (1f - exp(-dt / (if (top * gain > 0.55f) 0.25f else 4f)))
        for (b in 0 until Sound.BANDS) bands[b] = (ln(1f + bands[b] * gain * 14f * (1f + b * 0.12f)) / LOG).coerceIn(0.04f, 1f)

        sound.bands = bands
        sound.bass = bass
        sound.mid = mid
        sound.treble = treble
        sound.energy = bass * 0.45f + mid * 0.35f + treble * 0.20f
        sound.voice = voice
        sound.tune = tune
        sound.beat = clock.beat
        if (clock.isSteady) sound.tempo = 60_000f / clock.period
    }

    /** The usual fast Fourier transform, in place. */
    private fun transform() {
        var j = 0
        for (i in 1 until SIZE) {
            var bit = SIZE shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { val t = re[i]; re[i] = re[j]; re[j] = t }
        }
        var len = 2
        while (len <= SIZE) {
            val half = len / 2
            val step = SIZE / len
            var i = 0
            while (i < SIZE) {
                for (k in 0 until half) {
                    val a = i + k
                    val b = a + half
                    val wr = turnRe[k * step]
                    val wi = turnIm[k * step]
                    val x = re[b] * wr - im[b] * wi
                    val y = re[b] * wi + im[b] * wr
                    re[b] = re[a] - x; im[b] = im[a] - y
                    re[a] += x; im[a] += y
                }
                i += len
            }
            len *= 2
        }
    }

    /** Remembers for some seconds how loud and how quiet something gets, and tells where in between it is. */
    private class Level(private val sinks: Float, private val climbs: Float) {
        private var top = 0f
        private var bottom = Float.MAX_VALUE

        fun forget() { top = 0f; bottom = Float.MAX_VALUE }

        /** Between its quietest and its loudest. */
        fun of(v: Float, dt: Float): Float {
            if (bottom == Float.MAX_VALUE) { top = v; bottom = v }
            top = if (v > top) v else top + (v - top) * (1f - exp(-dt / sinks))
            bottom = if (v < bottom) v else bottom + (v - bottom) * (1f - exp(-dt / climbs))
            return if (top - bottom < 0.02f) 0.3f else ((v - bottom) / (top - bottom)).coerceIn(0f, 1f)
        }

        /** Compared with its strongest alone. */
        fun share(v: Float, dt: Float): Float {
            top = max(v, top * exp(-dt / sinks))
            return if (top < 0.02f) 0f else v / top
        }
    }

    companion object {
        /** Samples in one piece. */
        const val SIZE = 1024
        private const val HALF = SIZE / 2
        private val LOG = ln(15f)
    }
}
