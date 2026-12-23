package com.aura.foldmusic.services

import java.nio.ByteBuffer
import com.aura.foldmusic.ui.components.readPicture
import com.aura.foldmusic.TroubleLog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.PaletteExtractor
import com.aura.foldmusic.models.Track

data class ImportedLocalTrack(
    val track: Track,
    val artwork: Bitmap?
)

class LocalAudioPlayer(
    private val context: Context,
    private val onTrackFinished: () -> Unit
) {
    private var mediaPlayer: MediaPlayer? = null

    val audioSessionId: Int
        get() = mediaPlayer?.audioSessionId ?: 0

    fun loadAndPlay(uri: Uri, autoplay: Boolean = true): Double? {
        stop()
        var made: MediaPlayer? = null
        return runCatching {
            val mp = MediaPlayer().apply {
                made = this
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context, uri)
                prepare()
                setOnCompletionListener { onTrackFinished() }
                setOnErrorListener { _, what, extra -> TroubleLog.note(IllegalStateException("Player error $what/$extra")); true }
                if (autoplay) start()
            }
            mediaPlayer = mp
            (mp.duration / 1000.0).coerceAtLeast(1.0)
        }.onFailure { runCatching { made?.release() } }.getOrNull()
    }

    fun play() {
        runCatching { mediaPlayer?.takeIf { !it.isPlaying }?.start() }
    }

    fun pause() {
        runCatching { mediaPlayer?.takeIf { it.isPlaying }?.pause() }
    }

    fun seekTo(seconds: Double) {
        runCatching { mediaPlayer?.seekTo((seconds * 1000.0).toInt().coerceAtLeast(0)) }
    }

    fun currentTimeSeconds(): Double {
        return runCatching { (mediaPlayer?.currentPosition ?: 0) / 1000.0 }.getOrDefault(0.0)
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun extractMetadata(uri: Uri): ImportedLocalTrack {
        val retriever = MediaMetadataRetriever()
        var title = queryFileName(uri) ?: "Local Track"
        var artist = "Local Artist"
        var album = "Local Library"
        var durationSec = 180.0
        var artwork: Bitmap? = null

        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }?.let { title = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }?.let { artist = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() }?.let { album = it }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.let { durationSec = (it / 1000.0).coerceAtLeast(1.0) }
            retriever.embeddedPicture?.let { bytes ->
                artwork = readPicture(ImageDecoder.createSource(ByteBuffer.wrap(bytes)), 900)
            }
        } catch (_: Exception) {
        } finally {
            runCatching { retriever.release() }
        }

        val palette = artwork?.let { PaletteExtractor.extract(it) }
            ?: GlowSettings.generateHarmoniousRandomPalette()

        val cacheKey = "local:$uri"
        val track = Track(
            title = title,
            artist = artist,
            album = album,
            year = "Local",
            duration = durationSec,
            source = MusicSourceKind.LOCAL_FILES,
            localUri = uri,
            artworkCacheKey = if (artwork != null) cacheKey else null,
            fallbackColors = palette
        )
        return ImportedLocalTrack(track, artwork)
    }

    private fun queryFileName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0)?.substringBeforeLast(".") else null
            }
        }.getOrNull()
    }
}
