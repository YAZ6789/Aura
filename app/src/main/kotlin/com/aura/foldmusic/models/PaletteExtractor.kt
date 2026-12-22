package com.aura.foldmusic.models

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min

/**
 * Faithfully extracts 4 true-to-artwork colors from an album cover.
 * Preserves monochrome / grayscale / black-white-silver covers without injecting artificial rainbow saturation.
 */
object PaletteExtractor {

    private data class PixelSample(
        val r: Double,
        val g: Double,
        val b: Double,
        val hue: Double,
        val sat: Double,
        val bri: Double
    )

    private class Bucket {
        var r: Double = 0.0
        var g: Double = 0.0
        var b: Double = 0.0
        var weight: Double = 0.0
    }

    fun extractVibrantPalette(
        bitmap: Bitmap?,
        vibrancyBoost: Double = 0.0,
        fallback: List<RGBColor> = RGBColor.defaultPalette
    ): List<RGBColor> {
        if (bitmap == null || bitmap.isRecycled) return fallback

        val sampleSize = 40
        val scaled = try {
            Bitmap.createScaledBitmap(bitmap, sampleSize, sampleSize, true)
        } catch (_: Exception) {
            return fallback
        }

        val pixels = IntArray(sampleSize * sampleSize)
        scaled.getPixels(pixels, 0, sampleSize, 0, 0, sampleSize, sampleSize)
        if (scaled !== bitmap) scaled.recycle()

        val samples = ArrayList<PixelSample>(pixels.size)
        var totalSat = 0.0
        var chromaticPixels = 0

        for (px in pixels) {
            val a = Color.alpha(px) / 255.0
            if (a < 0.5) continue

            val r = Color.red(px) / 255.0
            val g = Color.green(px) / 255.0
            val b = Color.blue(px) / 255.0

            val maxC = max(r, max(g, b))
            val minC = min(r, min(g, b))
            val delta = maxC - minC
            val bri = maxC
            val sat = if (maxC > 0.001) delta / maxC else 0.0

            var hue = 0.0
            if (delta > 0.0001) {
                hue = when (maxC) {
                    r -> ((g - b) / delta) % 6.0
                    g -> ((b - r) / delta) + 2.0
                    else -> ((r - g) / delta) + 4.0
                }
                hue /= 6.0
                if (hue < 0) hue += 1.0
            }

            totalSat += sat
            if (sat > 0.22 && bri > 0.14) chromaticPixels++
            samples.add(PixelSample(r, g, b, hue, sat, bri))
        }

        if (samples.isEmpty()) return fallback

        val avgSat = totalSat / samples.size
        val chromaticRatio = chromaticPixels.toDouble() / samples.size

        // CASE 1: Monochrome / Grayscale / Black-White-Silver Album Cover
        if (avgSat < 0.16 && chromaticRatio < 0.18) {
            val sortedByBri = samples.sortedBy { it.bri }
            val count = sortedByBri.size
            val percentiles = doubleArrayOf(0.88, 0.66, 0.42, 0.22)
            return percentiles.map { p ->
                val s = sortedByBri[(count * p).toInt().coerceIn(0, count - 1)]
                val minFloor = if (p < 0.3) 0.22 else 0.34
                val scale = if (s.bri < minFloor) minFloor / max(s.bri, 0.05) else 1.0
                RGBColor(
                    r = min(0.95, s.r * scale),
                    g = min(0.95, s.g * scale),
                    b = min(0.95, s.b * scale)
                )
            }
        }

        // CASE 2: Chromatic Album Cover — cluster into 18 hue slices + 2 neutral luminance slices
        val hueSliceCount = 18
        val buckets = Array(hueSliceCount + 2) { Bucket() }

        for (s in samples) {
            if (s.bri < 0.08) continue
            if (s.sat < 0.14) {
                val bIdx = if (s.bri > 0.55) hueSliceCount else hueSliceCount + 1
                val w = 0.55
                buckets[bIdx].r += s.r * w
                buckets[bIdx].g += s.g * w
                buckets[bIdx].b += s.b * w
                buckets[bIdx].weight += w
            } else {
                val hIdx = min(hueSliceCount - 1, (s.hue * hueSliceCount).toInt().coerceAtLeast(0))
                val w = (0.45 + s.sat * 1.4) * (0.4 + min(s.bri, 0.92))
                buckets[hIdx].r += s.r * w
                buckets[hIdx].g += s.g * w
                buckets[hIdx].b += s.b * w
                buckets[hIdx].weight += w
            }
        }

        val ranked = buckets.filter { it.weight > 1.5 }.sortedByDescending { it.weight }
        val chosen = mutableListOf<RGBColor>()

        for (bucket in ranked) {
            val avg = RGBColor(
                r = bucket.r / bucket.weight,
                g = bucket.g / bucket.weight,
                b = bucket.b / bucket.weight
            )
            val refined = refineTrueTone(avg, vibrancyBoost)
            val isTooClose = chosen.any { existing ->
                val dr = existing.r - refined.r
                val dg = existing.g - refined.g
                val db = existing.b - refined.b
                (dr * dr + dg * dg + db * db) < 0.032
            }
            if (!isTooClose) {
                chosen.add(refined)
                if (chosen.size == 4) break
            }
        }

        if (chosen.isEmpty()) return fallback

        val baseCount = chosen.size
        var step = 0
        while (chosen.size < 4) {
            val base = chosen[step % baseCount]
            val hsv = base.toHsv()
            val briMult = if (chosen.size % 2 == 0) 1.18f else 0.72f
            val satMult = if (chosen.size % 2 == 0) 0.85f else 1.05f
            chosen.add(
                RGBColor.fromHsv(
                    hueDegrees = hsv[0],
                    saturation = min(1.0f, hsv[1] * satMult),
                    value = min(0.95f, max(0.28f, hsv[2] * briMult))
                )
            )
            step++
        }

        return chosen
    }

    private fun refineTrueTone(color: RGBColor, vibrancyBoost: Double): RGBColor {
        val hsv = color.toHsv()
        val satFactor = (1.0 + vibrancyBoost * 0.45).toFloat()
        val finalSat = if (hsv[1] < 0.12f) hsv[1] else min(1.0f, hsv[1] * satFactor)
        val finalBri = min(0.96f, max(0.32f, hsv[2] * 1.10f))
        return RGBColor.fromHsv(hsv[0], finalSat, finalBri)
    }
}
