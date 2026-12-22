package com.aura.foldmusic.services

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

data class BeatSnapshot(
    val bands: FloatArray,
    val overallEnergy: Float,
    val bassEnergy: Float,
    val midEnergy: Float,
    val trebleEnergy: Float,
    val drumKick: Float,
    val snareHit: Float,
    val beatPhase: Float,
    val estimatedBPM: Float,
    val hasAudioSignal: Boolean
)

/**
 * Real-time 24-band FFT & Drum Kick / Snare onset engine powered by Android's Visualizer API.
 * Captures system audio output mix (session 0) or local MediaPlayer session when RECORD_AUDIO is granted.
 */
class SystemAudioBeatEngine(
    private val context: Context,
    private val onBeatUpdate: (BeatSnapshot) -> Unit
) {
    private var visualizer: Visualizer? = null
    private var attachedSessionId: Int = -1
    private var restUntilMs = 0L
    var isRunning: Boolean = false
        private set

    @Volatile var kickSensitivity: Float = 0.68f
    @Volatile var ecoMode: Boolean = false

    private var avgBass = 0.12f
    private var avgSnare = 0.10f
    private var beatPhase = 0f
    private var estimatedBpm = 120f
    private var lastKickMs = 0L
    private var lastFrameMs = SystemClock.elapsedRealtime()
    private val kickIntervals = ArrayDeque<Long>(8)

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun startIfNeeded(sessionId: Int = 0) {
        if (!hasPermission()) return
        if (isRunning && attachedSessionId == sessionId) return
        // Asked ten times a second; a phone that said no gets a rest
        if (SystemClock.elapsedRealtime() < restUntilMs) return
        stop()

        try {
            val vis = Visualizer(sessionId)
            visualizer = vis // known at once, so it is let go again if anything below fails
            val range = Visualizer.getCaptureSizeRange()
            val captureSize = min(1024, range[1]).coerceAtLeast(range[0])
            vis.captureSize = captureSize
            val maxRate = Visualizer.getMaxCaptureRate()
            val targetRate = if (ecoMode) min(maxRate, 15_000) else min(maxRate, 20_000)

            vis.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                        if (fft != null && fft.size >= 32) {
                            processFft(fft)
                        }
                    }
                },
                targetRate,
                false,
                true
            )
            vis.enabled = true
            attachedSessionId = sessionId
            isRunning = true
        } catch (_: Throwable) {
            stop()
            restUntilMs = SystemClock.elapsedRealtime() + 5_000L
        }
    }

    fun updateDSPSettings(sensitivity: Double, eco: Boolean) {
        kickSensitivity = sensitivity.toFloat().coerceIn(0f, 1f)
        ecoMode = eco
    }

    private fun processFft(fft: ByteArray) {
        val n = fft.size / 2
        if (n < 16) return

        val mags = FloatArray(n)
        mags[0] = kotlin.math.abs(fft[0].toInt()).toFloat() / 128f
        var maxMag = 0f
        for (k in 1 until n) {
            val re = fft[2 * k].toFloat()
            val im = fft[2 * k + 1].toFloat()
            val mag = hypot(re, im) / 128f
            mags[k] = mag
            if (mag > maxMag) maxMag = mag
        }

        val hasSignal = maxMag > 0.015f
        val bands = FloatArray(24)
        for (b in 0 until 24) {
            val lo = ((n - 1).toDouble().pow(b / 24.0)).toInt().coerceIn(1, n - 1)
            val hi = ((n - 1).toDouble().pow((b + 1) / 24.0)).toInt().coerceIn(lo, n - 1)
            var sum = 0f
            for (k in lo..hi) sum += mags[k]
            val avg = sum / max(1, hi - lo + 1)
            val scaled = (ln(1.0 + avg * 14.0) / ln(15.0)).toFloat()
            bands[b] = scaled.coerceIn(0.04f, 1.0f)
        }

        val bass = (bands[0] + bands[1] + bands[2] + bands[3] + bands[4]) / 5f
        val mid = (bands[5] + bands[6] + bands[7] + bands[8] + bands[9] + bands[10] + bands[11] + bands[12]) / 8f
        val treble = (bands[14] + bands[16] + bands[18] + bands[20] + bands[22] + bands[23]) / 6f
        val overall = bass * 0.45f + mid * 0.35f + treble * 0.20f

        avgBass = avgBass * 0.90f + bass * 0.10f
        avgSnare = avgSnare * 0.88f + (mid * 0.5f + treble * 0.5f) * 0.12f

        val thresholdMult = 1.48f - kickSensitivity * 0.44f
        val bassDelta = max(0f, bass - avgBass * thresholdMult)
        val drumKick = (bassDelta * (3.2f + kickSensitivity * 2.4f)).coerceIn(0f, 1f)

        val snareLevel = mid * 0.5f + treble * 0.5f
        val snareHit = (max(0f, snareLevel - avgSnare * 1.25f) * 3.8f).coerceIn(0f, 1f)

        val nowMs = SystemClock.elapsedRealtime()
        val dt = ((nowMs - lastFrameMs).coerceIn(1L, 250L)) / 1000f
        lastFrameMs = nowMs

        if (drumKick > 0.48f && (nowMs - lastKickMs) > 260L) {
            val interval = nowMs - lastKickMs
            lastKickMs = nowMs
            if (interval in 300L..1000L) {
                if (kickIntervals.size >= 8) kickIntervals.removeFirst()
                kickIntervals.addLast(interval)
                val meanMs = kickIntervals.average()
                estimatedBpm = (60_000.0 / meanMs).toFloat().coerceIn(72f, 178f)
            }
        }

        beatPhase += dt * (estimatedBpm / 60f)

        onBeatUpdate(
            BeatSnapshot(
                bands = bands,
                overallEnergy = overall.coerceIn(0f, 1f),
                bassEnergy = bass.coerceIn(0f, 1f),
                midEnergy = mid.coerceIn(0f, 1f),
                trebleEnergy = treble.coerceIn(0f, 1f),
                drumKick = drumKick,
                snareHit = snareHit,
                beatPhase = beatPhase,
                estimatedBPM = estimatedBpm,
                hasAudioSignal = hasSignal
            )
        )
    }

    fun stop() {
        isRunning = false
        attachedSessionId = -1
        runCatching { visualizer?.enabled = false }
        runCatching { visualizer?.release() }
        visualizer = null
    }
}
