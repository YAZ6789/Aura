package com.aura.foldmusic.ui.screens.decks

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.sin

/** True on the one-colour iPods, whose text is made of visible square pixels. */
internal val LocalLcdPixels = staticCompositionLocalOf { false }

/**
 * Text for the old one-colour screens. The phone's own font is drawn very small without smoothing and
 * then enlarged with hard edges, so it reads like a 2001 display and still covers every alphabet.
 */
internal object PixelType {
    /** One LCD pixel, in iPod screen units (the screen is 320 units wide). */
    const val PIXEL = 1.5f

    private data class Key(val text: String, val size: Int, val width: Int, val lines: Int, val align: TextAlign)

    private val cache = LruCache<Key, ImageBitmap>(160)

    private fun paint(size: Int) = TextPaint().apply {
        isAntiAlias = false
        isSubpixelText = false
        isLinearText = false
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textSize = size.toFloat()
        color = -1
    }

    fun width(text: String, size: Int): Int = ceil(Layout.getDesiredWidth(text, paint(size))).toInt() + 1

    fun render(text: String, size: Int, width: Int, lines: Int, align: TextAlign): ImageBitmap {
        val key = Key(text, size, width, lines, align)
        cache.get(key)?.let { return it }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint(size), width)
            .setMaxLines(lines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .setAlignment(if (align == TextAlign.Center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .build()
        val bitmap = Bitmap.createBitmap(width, layout.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        layout.draw(android.graphics.Canvas(bitmap))
        return bitmap.asImageBitmap().also { cache.put(key, it) }
    }

    /** A cover in the four shades a one-colour iPod can show, mixed as a dot pattern. */
    fun cover(source: Bitmap, size: Int, paper: Int, ink: Int): ImageBitmap {
        val soft = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source
        val side = minOf(soft.width, soft.height)
        val square = Bitmap.createBitmap(soft, (soft.width - side) / 2, (soft.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(square, size, size, true)
        val px = IntArray(size * size)
        small.getPixels(px, 0, size, 0, 0, size, size)
        val light = FloatArray(px.size) { i ->
            (((px[i] shr 16) and 255) * 0.30f + ((px[i] shr 8) and 255) * 0.59f + (px[i] and 255) * 0.11f) / 255f
        }
        val lo = light.min()
        val span = (light.max() - lo).coerceAtLeast(0.15f)
        val bayer = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
        for (i in px.indices) {
            val threshold = (bayer[(i / size % 4) * 4 + i % size % 4] + 0.5f) / 16f
            val level = ((light[i] - lo) / span * 3f + threshold).toInt().coerceIn(0, 3) / 3f
            fun mix(shift: Int): Int {
                val a = (ink shr shift) and 255
                return (a + (((paper shr shift) and 255) - a) * level).toInt()
            }
            px[i] = (255 shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
        }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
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
internal fun rememberTilt(): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(context) {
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
