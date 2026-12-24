package com.aura.foldmusic.services

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * Hears the music the phone plays, through Android's Visualizer: everything together (session 0), or only Aura's own
 * player. Android reports by itself twenty times a second at most, too slow to catch a drum, so it is asked for the
 * latest piece instead, on a thread of its own. Needs the permission to record audio; nothing is kept.
 */
class SystemAudioBeatEngine(
    private val context: Context,
    private val sound: Sound,
    /** Called on the listening thread after each piece that holds music. */
    private val onHeard: (Beat) -> Unit
) {
    private val ear = Ear(sound)
    private val piece = ByteArray(Ear.SIZE)
    private var visualizer: Visualizer? = null
    private var handler: Handler? = null
    private var attachedSessionId = -1
    private var restUntilMs = 0L
    val isRunning: Boolean get() = visualizer != null

    /** Milliseconds between two pieces. */
    @Volatile var pace = 16L
    @Volatile private var heardAt = -SILENCE

    /** Aura hears the music. A quiet moment in a song doesn't change that. */
    fun hearsNow() = SystemClock.elapsedRealtime() - heardAt < SILENCE

    fun setSensitivity(value: Float) { ear.clock.sensitivity = value.coerceIn(0f, 1f) }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun startIfNeeded(sessionId: Int = 0) {
        if (!hasPermission()) return
        if (isRunning && attachedSessionId == sessionId) return
        // Asked ten times a second; a phone that said no gets a rest
        if (SystemClock.elapsedRealtime() < restUntilMs) return
        stop()

        var made: Visualizer? = null
        runCatching {
            val v = Visualizer(sessionId).also { made = it }
            v.captureSize = Ear.SIZE
            v.enabled = true
            v
        }.onSuccess { v ->
            visualizer = v
            attachedSessionId = sessionId
            val thread = HandlerThread("aura-ear", Process.THREAD_PRIORITY_DISPLAY).apply { start() }
            handler = Handler(thread.looper).also { listen(v, it) }
        }.onFailure {
            runCatching { made?.release() }
            restUntilMs = SystemClock.elapsedRealtime() + 5_000L
        }
    }

    private fun listen(v: Visualizer, on: Handler) {
        val rate = v.samplingRate / 1000f
        on.post(object : Runnable {
            override fun run() {
                val now = SystemClock.elapsedRealtime()
                // A player that is gone, or a phone that takes the sound away, ends it quietly; the clock asks again later
                if (runCatching { v.getWaveForm(piece) }.getOrDefault(Visualizer.ERROR) != Visualizer.SUCCESS) { on.postDelayed(this, 500L); return }
                ear.hear(piece, rate, now)
                if (ear.hears) { heardAt = now; onHeard(sound.beat) }
                on.postDelayed(this, (pace - (SystemClock.elapsedRealtime() - now)).coerceAtLeast(1L))
            }
        })
    }

    fun stop() {
        val v = visualizer ?: return
        visualizer = null
        attachedSessionId = -1
        heardAt = -SILENCE
        handler?.run {
            removeCallbacksAndMessages(null)
            // After the piece it may be busy with, on the same thread
            post { ear.forget(); runCatching { v.enabled = false }; runCatching { v.release() } }
            looper.quitSafely()
        }
        handler = null
    }

    private companion object { const val SILENCE = 6_000L }
}
