package com.aura.foldmusic.services

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.LruCache
import com.aura.foldmusic.ui.components.AuraImageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Finds the cover of a song that is only known by name, such as one waiting in Spotify's queue. The nearest place
 * is asked first: what is in memory, your own library, covers saved earlier, Spotify, and last the internet.
 */
class CoverFinder(private val context: Context, private val spotify: SpotifyLibrary, private val vault: OfflineAuraVault) {
    private val ready = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    private val known = ConcurrentHashMap<String, String>()
    private val missedAt = ConcurrentHashMap<String, Long>()
    private val online = Semaphore(2)
    private val asking = Mutex()
    private var askedQueueAt = -QUEUE_PAUSE
    private var index: Map<String, String> = emptyMap()
    private var indexed: Map<String, List<LibraryTrack>>? = null

    private fun key(title: String, artist: String) = "${LyricsService.normalizeTitle(title)}|${LyricsService.normalizeArtist(artist)}".lowercase()

    fun peek(title: String, artist: String): Bitmap? = ready.get(key(title, artist))?.takeIf { !it.isRecycled }

    fun keep(title: String, artist: String, cover: Bitmap) { ready.put(key(title, artist), shrink(cover)) }

    /** [queued] songs can be asked from Spotify all at once. */
    suspend fun find(title: String, artist: String, url: String? = null, queued: Boolean = false): Bitmap? {
        val k = key(title, artist)
        peek(title, artist)?.let { return it }
        suspend fun at(address: String?) = address?.let { AuraImageCache.load(context, it) }
        val cover = at(url) ?: at(known[k]) ?: at(fromLibrary(k)) ?: vault.loadArtwork(title, artist)
            ?: at(if (queued) fromQueue(k) else null) ?: at(fromInternet(k, title, artist))
        return cover?.let { c -> withContext(Dispatchers.Default) { shrink(c) }.also { ready.put(k, it) } }
    }

    private fun shrink(cover: Bitmap): Bitmap {
        val side = maxOf(cover.width, cover.height)
        if (side <= SIDE) return cover
        return runCatching { Bitmap.createScaledBitmap(cover, cover.width * SIDE / side, cover.height * SIDE / side, true) }.getOrDefault(cover)
    }

    private val indexing = Mutex()

    /** One at a time: a shelf asks for many covers at once, and the library need only be gone through once. */
    private suspend fun fromLibrary(k: String): String? = indexing.withLock {
        val songs = spotify.state.value.tracks
        if (songs !== indexed) {
            index = withContext(Dispatchers.Default) {
                HashMap<String, String>().apply { songs.values.forEach { list -> list.forEach { t -> t.artworkUrl?.let { putIfAbsent(key(t.title, t.mainArtist.ifBlank { t.artist }), it) } } } }
            }
            indexed = songs
        }
        index[k]
    }

    private suspend fun fromQueue(k: String): String? = asking.withLock {
        known[k]?.let { return it }
        if (SystemClock.elapsedRealtime() - askedQueueAt < QUEUE_PAUSE) return null
        askedQueueAt = SystemClock.elapsedRealtime()
        spotify.queue().forEach { t -> t.artworkUrl?.let { known[key(t.title, t.mainArtist)] = it } }
        known[k]
    }

    private suspend fun fromInternet(k: String, title: String, artist: String): String? = online.withPermit {
        known[k]?.let { return it }
        val missed = missedAt[k]
        if (missed != null && SystemClock.elapsedRealtime() - missed < RETRY) return null
        LyricsService.fetchCover(title, artist).also { if (it != null) known[k] = it else missedAt[k] = SystemClock.elapsedRealtime() }
    }

    private companion object {
        const val SIDE = 360
        const val QUEUE_PAUSE = 20_000L
        const val RETRY = 10 * 60_000L
    }
}
