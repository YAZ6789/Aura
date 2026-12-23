package com.aura.foldmusic.ui.screens.decks

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** A cover as a one-colour iPod shows it: every shade between the screen's ink and its paper, without hard dots. */
internal fun lcdTint(ink: Color, paper: Color): ColorFilter {
    val contrast = 1.18f
    fun row(from: Float, to: Float): List<Float> {
        val span = (to - from) * contrast
        return listOf(span * 0.30f, span * 0.59f, span * 0.11f, 0f, (from + (to - from) * (1 - contrast) / 2) * 255f)
    }
    return ColorFilter.colorMatrix(ColorMatrix((row(ink.red, paper.red) + row(ink.green, paper.green) + row(ink.blue, paper.blue) + listOf(0f, 0f, 0f, 1f, 0f)).toFloatArray()))
}

/**
 * The tiny "tk" from inside the case as the wheel turns: a 3 ms burst made here, not a recording. It uses the
 * phone's touch-sound channel, so it is silent when the phone is.
 */
internal class IpodClicker {
    private val rate = 44100
    private val tracks: List<AudioTrack> = runCatching { listOf(make(3400.0, 0.20f), make(3400.0, 0.20f), make(2300.0, 0.34f)) }.getOrDefault(emptyList())
    private var turn = 0

    private fun make(pitch: Double, level: Float): AudioTrack {
        val n = rate * 6 / 1000
        val pcm = ShortArray(n) { i ->
            val t = i / rate.toDouble()
            val wave = sin(2 * PI * pitch * t) * 0.7 + sin(2 * PI * pitch * 2.7 * t) * 0.3
            (wave * exp(-t * 1100) * level * Short.MAX_VALUE).toInt().toShort()
        }
        return AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(n * 2)
            .build().apply { write(pcm, 0, n) }
    }

    private fun play(track: AudioTrack?) {
        runCatching { track?.apply { stop(); reloadStaticData(); play() } }
    }

    fun tick() { turn = 1 - turn; play(tracks.getOrNull(turn)) }
    fun press() = play(tracks.getOrNull(2))
    fun release() = tracks.forEach { runCatching { it.release() } }
}

/** How the phone is held, about -1..1 on each axis, so highlights slide over the case like real reflections. */
@Composable
internal fun rememberTilt(on: Boolean = true): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(context, on) {
        if (!on) return@DisposableEffect onDispose { }
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private var smooth = Offset.Unspecified
            override fun onSensorChanged(event: SensorEvent) {
                val now = Offset((event.values[0] / 9.81f).coerceIn(-1f, 1f), (event.values[1] / 9.81f).coerceIn(-1f, 1f))
                smooth = if (smooth == Offset.Unspecified) now else smooth + (now - smooth) * 0.25f
                val seen = tilt.value
                if (abs(smooth.x - seen.x) + abs(smooth.y - seen.y) > 0.008f) tilt.value = smooth
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager?.unregisterListener(listener) }
    }
    return tilt
}
