package com.aura.foldmusic.models

import android.graphics.Bitmap
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Color math in OKLCH: lightness, chroma (how colorful) and hue, spaced the way eyes see them.
 * Mixing and adjusting here keeps yellows yellow and never drifts through grey the way RGB does.
 */
object ColorLab {
    class Lch(val l: Double, val c: Double, val h: Double)

    fun toLab(color: RGBColor): DoubleArray {
        fun lin(v: Double) = if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        val r = lin(color.r.coerceIn(0.0, 1.0)); val g = lin(color.g.coerceIn(0.0, 1.0)); val b = lin(color.b.coerceIn(0.0, 1.0))
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return doubleArrayOf(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        )
    }

    private fun linear(l: Double, a: Double, b: Double): DoubleArray {
        val x = (l + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val y = (l - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val z = (l - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        return doubleArrayOf(
            4.0767416621 * x - 3.3077115913 * y + 0.2309699292 * z,
            -1.2684380046 * x + 2.6097574011 * y - 0.3413193965 * z,
            -0.0041960863 * x - 0.7034186147 * y + 1.7076147010 * z
        )
    }

    fun toLch(color: RGBColor): Lch = toLab(color).let { (l, a, b) ->
        Lch(l, hypot(a, b), ((atan2(b, a) * 180 / PI) + 360) % 360)
    }

    /** Chroma is lowered until the color fits on screen, so hue and lightness are always kept. */
    fun fromLch(l: Double, c: Double, h: Double): RGBColor {
        val light = l.coerceIn(0.0, 1.0)
        val rad = h * PI / 180
        fun at(chroma: Double) = linear(light, cos(rad) * chroma, sin(rad) * chroma)
        fun fits(rgb: DoubleArray) = rgb.all { it > -0.0005 && it < 1.0005 }
        var chroma = c.coerceAtLeast(0.0)
        if (!fits(at(chroma))) {
            var lo = 0.0
            var hi = chroma
            repeat(14) { val mid = (lo + hi) / 2; if (fits(at(mid))) lo = mid else hi = mid }
            chroma = lo
        }
        fun gam(v: Double) = v.coerceIn(0.0, 1.0).let { if (it <= 0.0031308) it * 12.92 else 1.055 * it.pow(1 / 2.4) - 0.055 }
        return at(chroma).let { RGBColor(gam(it[0]), gam(it[1]), gam(it[2])) }
    }

    fun distance(a: RGBColor, b: RGBColor): Double {
        val x = toLab(a); val y = toLab(b)
        return hypot(hypot(x[0] - y[0], x[1] - y[1]), x[2] - y[2])
    }

    /** The same color, light enough to read as text, icons or a progress bar on a dark surface. */
    fun onDark(color: RGBColor): RGBColor = toLch(color).let { fromLch(it.l.coerceIn(0.74, 0.90), it.c, it.h) }

    /** The same color, dark enough to read on a light surface. */
    fun onLight(color: RGBColor): RGBColor = toLch(color).let { fromLch(it.l.coerceIn(0.30, 0.52), it.c, it.h) }

    /** A very dark tint of the color, for backgrounds behind white text. */
    fun backdrop(color: RGBColor): RGBColor = toLch(color).let { fromLch(0.21, it.c.coerceAtMost(0.05), it.h) }

    /** Black or white, whichever is easier to read on top of [color]. */
    fun inkOn(color: RGBColor): RGBColor = if (toLab(color)[0] > 0.68) RGBColor.fromHex(0x14151A) else RGBColor.fromHex(0xFFFFFF)

    /** Four colors that sit well together, built around one hue: lead, neighbour, contrast, deep. */
    fun harmony(hue: Float): List<RGBColor> {
        val h = hue.toDouble()
        return listOf(
            fromLch(0.74, 0.17, h),
            fromLch(0.66, 0.19, h + 38),
            fromLch(0.82, 0.13, h + 172),
            fromLch(0.45, 0.15, h - 34)
        )
    }
}

/**
 * Picks four colors from an album cover: lead, second, highlight, deep.
 *
 * Pixels are grouped by how similar they look (k-means in OKLab). Groups then score on how much of the
 * cover they fill, how colorful they are and how near the middle they sit, so a small bright title or a
 * singer's red jacket can win over a large dull background. Black and white covers stay black and white.
 */
object PaletteExtractor {
    private const val SIDE = 48
    private const val GROUPS = 10

    private class Group(val color: RGBColor, val lch: ColorLab.Lch, val share: Double) {
        val score = share.pow(0.55) * (0.10 + lch.c.coerceAtMost(0.24) * 5.2) *
            (0.35 + exp(-((lch.l - 0.66) / 0.26).pow(2)) * 0.65)
    }

    fun extract(
        bitmap: Bitmap?,
        mood: AlbumColorMood = AlbumColorMood.TRUE,
        fallback: List<RGBColor> = RGBColor.defaultPalette
    ): List<RGBColor> {
        if (bitmap == null || bitmap.isRecycled) return fallback
        val groups = runCatching { group(bitmap) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return fallback

        // A small bright accent makes a cover colourful; so does a larger area of a quiet colour, like dark green
        fun share(chroma: Double) = groups.filter { it.lch.c > chroma }.sumOf { it.share }
        val mono = share(0.045) < 0.035 && share(0.026) < 0.18
        val picked = if (mono) monochrome(groups) else colors(groups)
        return picked.map { tune(it, mood, mono) }
    }

    private fun group(bitmap: Bitmap): List<Group> {
        val soft = if (bitmap.config == Bitmap.Config.HARDWARE) bitmap.copy(Bitmap.Config.ARGB_8888, false) else bitmap
        // Halve in steps first so fine detail averages out instead of flickering
        var small = soft
        while (small.width > SIDE * 4) small = Bitmap.createScaledBitmap(small, small.width / 2, (small.height / 2).coerceAtLeast(1), true)
        small = Bitmap.createScaledBitmap(small, SIDE, SIDE, true)
        val px = IntArray(SIDE * SIDE)
        small.getPixels(px, 0, SIDE, 0, 0, SIDE, SIDE)

        val labs = ArrayList<DoubleArray>(px.size)
        val weights = ArrayList<Double>(px.size)
        px.forEachIndexed { i, p ->
            if ((p ushr 24) < 128) return@forEachIndexed
            labs += ColorLab.toLab(RGBColor(((p shr 16) and 255) / 255.0, ((p shr 8) and 255) / 255.0, (p and 255) / 255.0))
            val dx = (i % SIDE) / (SIDE - 1.0) - 0.5
            val dy = (i / SIDE) / (SIDE - 1.0) - 0.5
            weights += 1.25 - hypot(dx, dy) * 0.9
        }
        if (labs.isEmpty()) return emptyList()

        fun d(a: DoubleArray, b: DoubleArray): Double {
            // Lightness counts for less, so light and shade of one color stay together
            val l = (a[0] - b[0]) * 0.55; val x = a[1] - b[1]; val y = a[2] - b[2]
            return l * l + x * x + y * y
        }
        // Start from the pixels that differ most from each other, so small accents get their own group
        val centers = ArrayList<DoubleArray>()
        centers += labs[labs.size / 2]
        val nearest = DoubleArray(labs.size) { d(labs[it], centers[0]) }
        while (centers.size < GROUPS) {
            val far = nearest.indices.maxBy { nearest[it] }
            if (nearest[far] < 0.0012) break
            centers += labs[far]
            for (i in nearest.indices) nearest[i] = minOf(nearest[i], d(labs[i], labs[far]))
        }
        val owner = IntArray(labs.size)
        val total = DoubleArray(centers.size)
        repeat(9) {
            val sum = Array(centers.size) { DoubleArray(3) }
            total.fill(0.0)
            for (i in labs.indices) {
                val k = centers.indices.minBy { c -> d(labs[i], centers[c]) }
                owner[i] = k
                total[k] += weights[i]
                for (j in 0..2) sum[k][j] += labs[i][j] * weights[i]
            }
            for (k in centers.indices) if (total[k] > 0) centers[k] = DoubleArray(3) { j -> sum[k][j] / total[k] }
        }
        val all = weights.sum()
        return centers.indices.filter { total[it] > 0 }.map { k ->
            val (l, a, b) = centers[k]
            val color = ColorLab.fromLch(l, hypot(a, b), ((atan2(b, a) * 180 / PI) + 360) % 360)
            Group(color, ColorLab.toLch(color), total[k] / all)
        }
    }

    private fun colors(groups: List<Group>): List<RGBColor> {
        val ranked = groups.filter { it.share > 0.006 }.sortedByDescending { it.score }
        val chosen = ArrayList<Group>()
        for (gap in listOf(0.15, 0.10)) for (g in ranked) {
            if (chosen.size < 4 && g !in chosen && g.lch.l > 0.16 && chosen.none { ColorLab.distance(it.color, g.color) < gap }) chosen += g
        }
        if (chosen.isEmpty()) chosen += ranked.first()
        val lead = chosen.first()
        val out = chosen.map { it.color }.toMutableList()
        // A cover with only one or two colors gets lighter and deeper versions of itself, not new hues
        val fill = listOf(
            ColorLab.fromLch(lead.lch.l + 0.16, lead.lch.c * 0.75, lead.lch.h + 14),
            ColorLab.fromLch(lead.lch.l - 0.20, lead.lch.c * 0.95, lead.lch.h - 16),
            ColorLab.fromLch(lead.lch.l - 0.05, lead.lch.c * 0.6, lead.lch.h + 28)
        )
        fill.forEach { if (out.size < 4) out += it }
        // Lead first; then second, highlight (lightest) and deep (darkest)
        val rest = out.drop(1).sortedByDescending { ColorLab.toLab(it)[0] }
        return listOf(out[0], rest[1], rest[0], rest[2])
    }

    private fun monochrome(groups: List<Group>): List<RGBColor> {
        val byShare = groups.sortedByDescending { it.share }
        val tint = byShare.first().lch
        return listOf(0.84, 0.66, 0.95, 0.42).map { ColorLab.fromLch(it, tint.c.coerceAtMost(0.02), tint.h) }
    }

    private fun tune(color: RGBColor, mood: AlbumColorMood, mono: Boolean): RGBColor {
        val (l, c, h) = ColorLab.toLch(color).let { Triple(it.l, it.c, it.h) }
        val grey = mono || c < 0.02
        return when (mood) {
            AlbumColorMood.TRUE -> ColorLab.fromLch(l.coerceIn(0.40, 0.94), if (!grey && c < 0.06) c * 1.6 else c * 1.06, h)
            AlbumColorMood.VIVID -> ColorLab.fromLch(l.coerceIn(0.58, 0.90), if (grey) c else (c * 1.45).coerceAtLeast(0.13), h)
            AlbumColorMood.SOFT -> ColorLab.fromLch(0.80 + (l - 0.6) * 0.22, if (grey) c else (c * 0.62).coerceIn(0.05, 0.10), h)
            AlbumColorMood.DEEP -> ColorLab.fromLch(0.46 + (l - 0.6) * 0.40, if (grey) c else c * 1.05, h)
        }
    }
}
