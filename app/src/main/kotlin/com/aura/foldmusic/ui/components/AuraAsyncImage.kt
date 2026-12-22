package com.aura.foldmusic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Zero-dependency, memory + persistent disk-cached image loader for Aura's
 * 56 HD Wallpapers, custom photo URIs, and remote album/artist artwork.
 * Automatically persists downloaded images into Aura's Offline Vault so wallpapers & covers work offline!
 */
object AuraImageCache {
    private val memCache = object : LruCache<String, Bitmap>(28 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun hashUrl(url: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    suspend fun load(context: Context, model: String): Bitmap? {
        memCache.get(model)?.takeIf { !it.isRecycled }?.let { return it }

        return withContext(Dispatchers.IO) {
            if (model.startsWith("content://")) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(Uri.parse(model))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }.getOrNull()
                if (bmp != null) memCache.put(model, bmp)
                return@withContext bmp
            }

            val cacheDir = File(context.filesDir, "aura_offline_vault/images").apply { mkdirs() }
            val diskFile = File(cacheDir, "${hashUrl(model)}.jpg")

            // 1. Offline disk cache hit
            if (diskFile.exists()) {
                val cached = runCatching { BitmapFactory.decodeFile(diskFile.absolutePath) }.getOrNull()
                if (cached != null) {
                    memCache.put(model, cached)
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
                        runCatching {
                            FileOutputStream(diskFile).use { it.write(bytes) }
                        }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()

            if (downloaded != null) memCache.put(model, downloaded)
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
    var bitmap by remember(model) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(model) {
        bitmap = if (!model.isNullOrBlank()) AuraImageCache.load(context, model) else null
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
