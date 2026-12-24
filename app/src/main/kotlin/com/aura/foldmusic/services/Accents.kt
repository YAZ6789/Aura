package com.aura.foldmusic.services

import com.aura.foldmusic.models.LyricLine
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * A word or a note that stands out: when it was, in elapsed milliseconds, how strong (0 to 1), and whether it [flashes]
 * or only lets the light swell. [then] is the one after it, where that is known ahead.
 */
class Accent(val at: Long, val strength: Float, val flashes: Boolean = true, val then: Accent? = null) {
    companion object { val NONE = Accent(-10_000L, 0f, false) }
}

/** When the words of a song are sung, for lyrics that really say so. */
class SungWords private constructor(val starts: DoubleArray, private val strength: FloatArray, private val flashes: BooleanArray) {
    val size get() = starts.size

    /** The first word that starts after [time]. */
    fun after(time: Double): Int { var a = 0; var b = size; while (a < b) { val m = (a + b) ushr 1; if (starts[m] <= time) a = m + 1 else b = m }; return a }

    fun accent(i: Int, at: Long, then: Accent? = null) = Accent(at, strength[i], flashes[i], then)

    companion object {
        /** Null when nobody wrote down when the words are sung. Times that [LyricLine] made up itself are left out. */
        fun of(lines: List<LyricLine>): SungWords? {
            val times = ArrayList<Double>()
            val weight = ArrayList<Float>()
            for (line in lines) {
                val guessed = LyricLine.generateWords(line.text, line.timestamp, line.endTime)
                if (guessed.size == line.words.size && guessed.indices.all { abs(guessed[it].startTime - line.words[it].startTime) < 0.002 }) continue
                line.words.forEachIndexed { i, w ->
                    // The two halves of a word that was cut in two are one
                    if (times.isEmpty() || w.startTime > times.last() + 0.06) {
                        times += w.startTime
                        // Without the sound, the first word of a line and the long ones stand out
                        weight += 0.50f + 0.35f * ((w.endTime - w.startTime) / 0.6).coerceIn(0.0, 1.0).toFloat() + if (i == 0) 0.15f else 0f
                    }
                }
            }
            if (times.size < 4) return null
            val starts = times.toDoubleArray()
            val flashes = BooleanArray(starts.size)
            for (i in starts.indices.sortedByDescending { weight[it] }) {
                var a = i - 1
                while (a >= 0 && starts[i] - starts[a] < REST && !flashes[a]) a--
                var b = i + 1
                while (b < starts.size && starts[b] - starts[i] < REST && !flashes[b]) b++
                flashes[i] = (a < 0 || starts[i] - starts[a] >= REST) && (b >= starts.size || starts[b] - starts[i] >= REST)
            }
            return SungWords(starts, weight.toFloatArray(), flashes)
        }

        private const val REST = Accents.REST / 1000.0
    }
}

/**
 * Hears where a voice, a melody, a guitar, a piano or a clap starts and stands out from the last few seconds. The drums
 * and long notes don't count. Where the lyrics tell when words are sung, it expects them there, so soft ones are caught
 * too; it finds out by itself how early or late those lyrics run, and stops listening to them when they don't fit.
 * It belongs to [Ear] and its thread; only [song], [where] and [byWords] are for others.
 */
class Accents(private val sound: Sound) {
    /** The song that is on, its words where their times are known, and how far the user moved its lyrics, in seconds. */
    class Song(val id: String, val words: SungWords?, val shift: Double)
    fun interface Where { /** Where the song is at a moment, in seconds. */ fun at(ms: Long): Double }

    @Volatile var song: Song? = null
    @Volatile var where: Where? = null
    /** Whether somebody wants to know. */
    @Volatile var isWanted = false

    private class Look { val loud = FloatArray(LAST + 3); var at = 0L }
    private val looks = Array(8) { Look() }
    private var count = 0
    private val stays = FloatArray(LAST + 1)
    private val rise = FloatArray(LAST + 1)
    private val rises = IntArray(18)

    private var usual = 0f
    private var top = 0f
    private var peak = 0f
    private var isArmed = true
    private var hit = Accent.NONE
    /** How loud the last hit was, at its best, and the loudest of late. */
    private var loudest = 0f
    private var power = 0f
    private var flashedAt = 0L
    /** When the last hits were, and how strong. */
    private val times = LongArray(24)
    private val strengths = FloatArray(24)
    private var hits = 0

    private var heardSong: Song? = null
    private var heardAt = 0L
    private var place = 0.0
    private var next = 0
    private var best = 0f
    /** How often a word was this far ahead of its sound. */
    private val offs = FloatArray(OFFS)
    private var proofs = 0f
    @Volatile private var lag = 0f
    /** What is known about the times of the lyrics: 1 they fit, -1 they don't, 0 not yet. */
    @Volatile private var fits = 0

    /** Nothing from before may count any more. */
    fun forget() {
        rest()
        unlearn()
        heardSong = null
        heardAt = 0L
    }

    /** Other lyrics, or the same moved by hand. */
    private fun unlearn() { offs.fill(0f); proofs = 0f; lag = 0f; fits = 0 }

    /** Starts to listen anew, in the same song. */
    private fun rest() {
        count = 0; usual = 0f; top = 0f; peak = 0f; isArmed = true; hit = Accent.NONE; power = 0f; loudest = 0f; flashedAt = 0L; hits = 0; best = 0f; next = 0
        sound.accent = Accent.NONE
    }

    /** Takes in one piece of music: how strong each of its tones is, [bin] hertz apart. */
    fun hear(tones: FloatArray, bin: Float, at: Long) {
        follow(at)
        val first = max(3, (LOW / bin).toInt())
        val last = min(LAST, (HIGH / bin).toInt())
        val dt = if (count == 0) 0.016f else ((at - look(0).at) / 1000f).coerceIn(0.001f, 0.2f)

        count++
        val now = look(0)
        now.at = at
        for (k in first - 2..last + 2) now.loud[k] = ln(1f + FINE * tones[k])
        val back = before(at) ?: return

        // What is there for longer than a drum's click, and wasn't there a moment ago; a voice that trembles is no new one
        val one = look(1).loud
        val two = if (at - look(2).at <= STAYS) look(2).loud else one
        val was = back.loud
        rises.fill(0)
        var heard = 0
        var tallest = 0f
        for (k in first..last) {
            val there = min(now.loud[k], min(one[k], two[k]))
            tallest = max(tallest, there)
            stays[k] = there
            var ago = max(was[k], max(was[k - 1], was[k + 1]))
            if (k > WIDE) ago = max(ago, max(was[k - 2], was[k + 2]))
            rise[k] = there - ago
            if (max(there, ago) > HEARD) { rises[(rise[k] / STEP + 1f).toInt().coerceIn(0, rises.size - 1)]++; heard++ }
        }
        // Android turns the sound up or down as a whole to fill its eight bits, so after a kick everything seems to get
        // louder at once. What all the tones do together doesn't count.
        var all = 0
        var n = 0
        while (n < rises.size - 1) { all += rises[n]; if (all >= heard * 0.35f) break; n++ }
        val together = (n - 0.5f).coerceAtLeast(0f) * STEP + 0.40f
        var sum = 0f
        var weights = 0f
        var added = 0f
        for (k in first..last) {
            val hz = k * bin
            val w = if (hz < 500f) 0.35f + 0.65f * (hz - LOW) / (500f - LOW) else if (hz < 3_000f) 1f else 1f - 0.7f * (hz - 3_000f) / (HIGH - 3_000f)
            weights += w
            if (rise[k] <= together) continue
            added += tones[k]
            sum += w * (rise[k] - together) * (stays[k] - tallest + DEEP).coerceIn(0f, 1f)
        }
        val start = sum / weights
        loudest *= exp(-dt / 9f)
        judge(start, added, at)
        usual += (start - usual) * (1f - exp(-dt / 2.5f))
        top = max(start, top * exp(-dt / 6f))
    }

    private fun look(ago: Int) = looks[(count - 1 - ago + looks.size * 4) % looks.size]
    /** The piece from about 70 milliseconds ago. */
    private fun before(at: Long): Look? {
        for (i in 2 until min(count, looks.size)) { val l = look(i); if (at - l.at >= AGO) return if (at - l.at < 200L) l else null }
        return null
    }

    private fun judge(start: Float, added: Float, at: Long) {
        val words = song?.words?.takeIf { fits >= 0 }
        val due = if (words == null) -1 else expected(words)
        val clear = max(FAINT, max(usual * 3f, top * 0.25f))
        val enough = if (due < 0) clear else clear * if (fits > 0) 0.40f else 0.70f

        // A word grows for a moment after it began, and so does its light
        if (at - hit.at < GROWS && added > power) {
            val s = strength(added)
            strengths[(hits - 1) % strengths.size] = s
            show(Accent(hit.at, s, hit.flashes || mayFlash(s, at)))
        }
        if (!isArmed) { peak = max(peak, start); if (start < peak * 0.5f || start < FAINT * 0.5f) isArmed = true }
        else if (start > enough) {
            isArmed = false
            peak = start
            if (start > clear) learn()
            sing(strength(added), at)
            if (due >= 0) { next = due + 1; best = 0f }
        } else if (due >= 0 && fits > 0) {
            // It should be here by now: a word so soft that hardly anything can be heard of it
            best = max(best, start)
            if (place - words!!.starts[due] - lag > LATE) {
                if (best > FAINT * 0.25f && at - hit.at > 120L) { power = added; sing(0.35f, at) }
                next = due + 1
                best = 0f
            }
        }
    }

    /** How bright: how loud what is new is, next to the loudest of the last seconds. */
    private fun strength(added: Float): Float {
        power = added
        loudest = max(loudest, added)
        return 0.35f + 0.65f * (1f + ln((added + 1e-4f) / (loudest + 1e-4f)) / 1.1f).coerceIn(0f, 1f)
    }

    private fun sing(strength: Float, at: Long) {
        times[hits % times.size] = at
        strengths[hits % times.size] = strength
        hits++
        show(Accent(at, strength, mayFlash(strength, at)))
    }

    /** Three a second at most. Where there are more words than that, only the strongest; the others are a gentle swell. */
    private fun mayFlash(strength: Float, at: Long): Boolean {
        if (at - flashedAt < REST) return false
        var lately = 0
        var stronger = 0
        for (i in 0 until min(hits, times.size)) if (at - times[i] < 2_500L) { lately++; if (strengths[i] > strength) stronger++ }
        if (lately > 7 && stronger > lately * 0.4f) return false
        flashedAt = at
        return true
    }

    private fun show(a: Accent) { hit = a; sound.accent = a }

    /** The word that starts about now and wasn't heard yet, or -1. */
    private fun expected(words: SungWords): Int {
        val t = place - lag
        while (next < words.size && words.starts[next] < t - LATE - 0.06) { next++; best = 0f }
        return if (next < words.size && words.starts[next] < t + EARLY) next else -1
    }

    /** Knows where in the song it is. A new song, or a jump in this one, starts from nothing. */
    private fun follow(at: Long) {
        val s = song
        val t = (where?.at(at) ?: 0.0) + (s?.shift ?: 0.0)
        if (s?.id != heardSong?.id || at < heardAt) forget()
        else {
            if (s !== heardSong) unlearn()
            if (at - heardAt > 1_000L || abs(t - place - (at - heardAt) / 1000.0) > 0.35) rest()
        }
        if (count == 0 || s !== heardSong) next = s?.words?.after(t - 0.1) ?: 0
        heardSong = s
        heardAt = at
        place = t
    }

    /** Something began clearly: which words are near, and is it always the same distance? */
    private fun learn() {
        val words = song?.words ?: return
        var i = words.after(place - FAR)
        if (i >= words.size || words.starts[i] > place + FAR) return
        for (k in offs.indices) offs[k] *= 0.96f
        proofs = proofs * 0.96f + 1f
        while (i < words.size && words.starts[i] <= place + FAR) { offs[((place - words.starts[i] + FAR) / (2 * FAR) * (OFFS - 1)).toInt().coerceIn(0, OFFS - 1)]++; i++ }
        if (proofs < 6f) return

        var all = 0f
        var most = 0f
        var at = OFFS / 2
        for (k in offs.indices) all += offs[k]
        for (k in NEAR until OFFS - NEAR) {
            var s = 0f
            for (j in k - NEAR..k + NEAR) s += offs[j]
            // Words in an even row fit at more than one place; the nearest is the right one
            val score = s * (1f - 0.12f * abs(seconds(k)).toFloat())
            if (score > most) { most = score; at = k }
        }
        var sum = 0f
        var middle = 0f
        for (j in at - NEAR..at + NEAR) { sum += offs[j]; middle += offs[j] * j }
        val chance = all * (2 * NEAR + 1) / OFFS
        val sure = (sum - chance) / sqrt(chance + 0.5f)
        val share = sum / proofs
        if (share > 0.52f && sure > 2.3f) {
            val to = seconds(middle / sum)
            lag = if (fits > 0 && abs(to - lag) < 0.2f) lag + (to - lag) * 0.3f else to
            fits = 1
        } else if (proofs > 13f && (share < 0.42f || sure < 1.2f)) { fits = -1; lag = 0f }
    }

    private fun seconds(k: Float) = (k / (OFFS - 1) * 2 * FAR - FAR).toFloat()
    private fun seconds(k: Int) = seconds(k.toFloat())

    /** For when the music can't be heard: the word that is being sung at [now], and the next one. Null without word times. */
    fun byWords(now: Long): Accent? {
        val s = song ?: return null
        val words = s.words?.takeIf { fits >= 0 } ?: return null
        val t = (where?.at(now) ?: return null) + s.shift - lag
        val i = words.after(t)
        fun at(k: Int) = now + ((words.starts[k] - t) * 1000).toLong()
        val then = if (i < words.size) words.accent(i, at(i)) else null
        return if (i > 0) words.accent(i - 1, at(i - 1), then) else Accent(Accent.NONE.at, 0f, false, then)
    }

    companion object {
        /** Milliseconds between two flashes: three a second at most. */
        const val REST = 334L
        private const val LOW = 240f
        private const val HIGH = 5_000f
        private const val LAST = 130
        /** Above this tone, a trembling voice moves over more than one step. */
        private const val WIDE = 28
        private const val STAYS = 40L
        private const val AGO = 62L
        private const val GROWS = 120L
        private const val FAINT = 0.045f
        private const val STEP = 0.1f
        /** How soft a tone may be and still be told from nothing. */
        private const val FINE = 300f
        /** So soft that nothing can be said about it. */
        private const val HEARD = 0.8f
        /** How far below the strongest tone another one still counts, as FINE sees it. */
        private const val DEEP = 3f
        /** How long before and after its time a word is still waited for, in seconds. */
        private const val EARLY = 0.09
        private const val LATE = 0.10
        /** How far lyrics may run early or late, in seconds, and how finely that is measured. */
        private const val FAR = 1.4
        private const val OFFS = 141
        private const val NEAR = 3
    }
}
