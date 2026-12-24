package com.aura.foldmusic.ui.components

import kotlin.math.sqrt
import kotlin.math.min
import kotlin.math.max
import java.nio.ByteBuffer
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** The longest side a picture is read at: enough for the inner screen, whichever way it is cropped. */
internal const val PICTURE_SIDE = 3200

/**
 * Reads a picture the right way up and no bigger than it needs to be. A camera photo read whole is too big to draw at
 * all, and closed Aura every time it was tried. Null when it can't be read.
 */
internal fun readPicture(source: ImageDecoder.Source, side: Int = PICTURE_SIDE): Bitmap? = runCatching {
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // the colors are read from it, and it is compressed to be saved
        val w = info.size.width
        val h = info.size.height
        val shrink = min(1f, min(side / max(w, h).toFloat(), sqrt(side * side * 0.9f / (w.toFloat() * h))))
        if (shrink < 1f) decoder.setTargetSize((w * shrink).toInt().coerceAtLeast(1), (h * shrink).toInt().coerceAtLeast(1))
    }
}.getOrNull()

/** Writes beside the file first and swaps it in, so a phone that stops halfway never leaves half a file. */
internal fun File.replaceWith(write: (File) -> Unit) {
    val next = File("$path.part")
    write(next)
    if (!next.renameTo(this)) { delete(); next.renameTo(this) }
}

/**
 * Zero-dependency, memory + persistent disk-cached image loader for Aura's
 * 56 HD Wallpapers, custom photo URIs, and remote album/artist artwork.
 * Automatically persists downloaded images into Aura's Offline Vault so wallpapers & covers work offline!
 */
object AuraImageCache {
    // A shelf of covers has to fit, or they are read from storage again while you scroll
    private val memCache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 5).coerceIn(28L * 1024, 96L * 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private const val KEPT_ON_PHONE = 200L * 1024 * 1024

    private fun folder(context: Context) = File(context.filesDir, "aura_offline_vault/images")

    /** Forgets the pictures that have been there longest once there are too many of them. */
    fun trim(context: Context, limit: Long = KEPT_ON_PHONE) {
        val files = folder(context).listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        files.forEach { f -> total += f.length(); if (total > limit) f.delete() }
    }

    private fun hashUrl(url: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    /** The picture if it is at hand right now. */
    fun peek(model: String?): Bitmap? = if (model.isNullOrBlank()) null else memCache.get(model)?.takeIf { !it.isRecycled }

    private fun keep(model: String, bitmap: Bitmap) {
        bitmap.prepareToDraw() // on its way to the graphics chip before anyone has to draw it
        memCache.put(model, bitmap)
    }

    suspend fun load(context: Context, model: String): Bitmap? {
        peek(model)?.let { return it }

        return withContext(Dispatchers.IO) {
            if (model.startsWith("content://")) {
                val bmp = readPicture(ImageDecoder.createSource(context.contentResolver, Uri.parse(model)))
                if (bmp != null) keep(model, bmp)
                return@withContext bmp
            }

            val cacheDir = folder(context).apply { mkdirs() }
            val diskFile = File(cacheDir, "${hashUrl(model)}.jpg")

            // 1. Offline disk cache hit
            if (diskFile.exists()) {
                val cached = readPicture(ImageDecoder.createSource(diskFile))
                if (cached != null) {
                    keep(model, cached)
                    return@withContext cached
                }
            }

            // 2. Network download + persist to Offline Vault
            val downloaded = runCatching {
                val conn = (URL(model).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 8000
                    setRequestProperty("User-Agent", "AuraFoldPlayer/2.0")
                }
                try {
                    if (conn.responseCode == 200) {
                        val bytes = conn.inputStream.readBytes()
                        runCatching { diskFile.replaceWith { it.writeBytes(bytes) } }
                        readPicture(ImageDecoder.createSource(ByteBuffer.wrap(bytes)))
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()

            if (downloaded != null) keep(model, downloaded)
            downloaded
        }
    }
}

@Composable
fun AuraAsyncImage(
    model: String?,
    contentDescription: String?,
    contentScale: ContentScale = ContentScale.Crop,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var bitmap by remember(model) { mutableStateOf(AuraImageCache.peek(model)) }

    LaunchedEffect(model) {
        if (bitmap == null && !model.isNullOrBlank()) bitmap = AuraImageCache.load(context, model)
    }

    val bmp = bitmap
    if (bmp != null && !bmp.isRecycled) {
        Image(
            bitmap = remember(bmp) { bmp.asImageBitmap() },
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier)
    }
}
