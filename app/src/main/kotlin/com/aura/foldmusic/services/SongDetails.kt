package com.aura.foldmusic.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.PaletteExtractor
import com.aura.foldmusic.models.RGBColor
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.readPicture
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What belongs to the song that is on: its cover and colors, its lyrics and its artist, from the phone or the internet. */
class SongDetails internal constructor(
    private val context: Context,
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<AuraUiState>,
    private val vault: OfflineAuraVault,
    private val covers: CoverFinder
) {
    private val pictures = object : android.util.LruCache<String, Bitmap>(48 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    /** The picture on show is only a stand-in (a saved one, or the artist's), so the player's own may still replace it. */
    private var standIn = false
    private var lookUp: Job? = null
    private val lyricOffsets = context.getSharedPreferences(LYRIC_OFFSETS, Context.MODE_PRIVATE)

    init {
        countVault()
        scope.launch(Dispatchers.IO) { AuraImageCache.trim(context) } // listing folders is not for the thread that draws
    }

    /** The player's own picture is still welcome. */
    internal val wantsCover: Boolean get() = state.value.currentArtwork == null || standIn

    /** Another song is on its way, which nothing is known about yet. */
    internal fun startOver() { standIn = false }

    internal fun remember(key: String, art: Bitmap) { pictures.put(key, art) }
    internal fun remembered(key: String): Bitmap? = pictures.get(key)

    private fun countVault() {
        scope.launch {
            val counted = withContext(Dispatchers.IO) { vault.getStats() }
            state.update { it.copy(vaultStats = counted) }
        }
    }

    /** Shows [bitmap] at once; its colors follow as soon as they are worked out. */
    internal fun show(bitmap: Bitmap, track: Track, standIn: Boolean = false) {
        pictures.put("track:${track.id}", bitmap)
        this.standIn = standIn
        state.update { it.copy(currentArtwork = bitmap) }
        takeColors(bitmap, track.fallbackColors)
        if (!standIn) scope.launch {
            vault.saveArtwork(track.title, track.artist, bitmap)
            countVault()
        }
    }

    internal fun takeColors(art: Bitmap, fallback: List<RGBColor>) {
        val mood = state.value.glowSettings.albumColorMood
        scope.launch {
            val palette = withContext(Dispatchers.Default) { PaletteExtractor.extract(art, mood, fallback) }
            if (state.value.currentArtwork !== art) return@launch
            state.update { it.copy(albumPalette = palette) }
        }
    }

    internal fun load(url: String, track: Track, standIn: Boolean = false) {
        scope.launch {
            // A player's content:// address can be used again for the next song, so it is never remembered by address
            val bmp = if (url.startsWith("content://")) withContext(Dispatchers.IO) { readPicture(ImageDecoder.createSource(context.contentResolver, Uri.parse(url))) }
            else AuraImageCache.load(context, url) // gives up in time, and keeps it for offline
            if (bmp == null || state.value.currentTrack?.id != track.id) return@launch
            if (standIn && state.value.currentArtwork != null) return@launch
            show(bmp, track, standIn)
        }
    }

    /** One odd answer from the internet costs that answer, nothing more. */
    private suspend fun <T> safely(work: suspend () -> T?): T? = try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) { TroubleLog.note(e); null }

    internal fun find(track: Track) {
        state.update { it.copy(isFetchingLyrics = true) }
        lookUp?.cancel()
        lookUp = scope.launch {
            // 1. Instant Offline Vault lookup first (works 100% in Airplane Mode / zero latency!)
            val offlineArt = if (state.value.currentArtwork == null) {
                vault.loadArtwork(track.title, track.artist)
            } else null
            if (offlineArt != null && state.value.currentTrack?.id == track.id && state.value.currentArtwork == null) {
                show(offlineArt, track, standIn = true)
            }

            val saved = vault.loadLyrics(track.title, track.artist, track.duration)
            val cachedProfile = vault.loadArtistProfile(track.artist)
            val stillPlaying = { state.value.currentTrack?.id == track.id }
            if (stillPlaying()) state.update {
                it.copy(
                    isFetchingLyrics = saved == null,
                    currentLyrics = saved?.lyrics?.lines ?: it.currentLyrics,
                    areLyricsTimed = saved?.lyrics?.timed ?: it.areLyricsTimed,
                    areWordsTimed = saved?.lyrics?.wordTimed ?: it.areWordsTimed,
                    lyricOffset = lyricOffsets.getFloat(offsetKey(track), 0f).toDouble(),
                    currentArtistProfile = cachedProfile ?: it.currentArtistProfile
                )
            }

            // 2. Look online when nothing good is saved. Keep what we have unless the new find is better.
            if (saved == null || !saved.keep) {
                val found = safely { LyricsService.fetchLyrics(track.title, track.artist, track.album, track.duration) }
                val better = found != null && !found.isEmpty && (saved == null || found.timed || !saved.lyrics.timed)
                if (better) vault.saveLyrics(track.title, track.artist, found)
                if (stillPlaying()) state.update {
                    if (better) it.copy(isFetchingLyrics = false, currentLyrics = found.lines, areLyricsTimed = found.timed, areWordsTimed = found.wordTimed)
                    else it.copy(isFetchingLyrics = false)
                }
            }
            val profile = cachedProfile ?: artist(track.artist)

            if (!stillPlaying()) return@launch
            state.update { it.copy(currentArtistProfile = profile) }
            countVault()
            if (state.value.currentArtwork == null && profile?.heroArtworkUrl != null) {
                load(profile.heroArtworkUrl, track, standIn = true)
            }
        }
    }

    /** What [name] is known for: from this phone, or looked up and kept. */
    suspend fun artist(name: String): ArtistProfile? =
        vault.loadArtistProfile(name) ?: safely { LyricsService.fetchArtistProfile(name) }?.also { vault.saveArtistProfile(name, it) }

    fun importLyrics(uri: Uri) {
        val track = state.value.currentTrack ?: return
        scope.launch {
            val parsed = vault.importLocalLrcUri(uri, track.title, track.artist, track.duration)
            if (!parsed.isEmpty && state.value.currentTrack?.id == track.id) {
                lookUp?.cancel() // your own file is not to be written over by one still on its way
                state.update {
                    it.copy(
                        currentLyrics = parsed.lines,
                        areLyricsTimed = true,
                        areWordsTimed = parsed.wordTimed,
                        isFetchingLyrics = false
                    )
                }
                countVault()
            }
        }
    }

    fun clearVault() {
        vault.clearAll()
        countVault()
    }

    private fun offsetKey(t: Track) = "${LyricsService.normalizeArtist(t.artist)}|${LyricsService.normalizeTitle(t.title)}".lowercase()

    /** Moves this song's lyrics earlier (+) or later (-). Remembered for the song. */
    fun adjustOffset(delta: Double) {
        val track = state.value.currentTrack ?: return
        val value = ((state.value.lyricOffset + delta) * 10).roundToInt() / 10.0
        lyricOffsets.edit().apply { if (value == 0.0) remove(offsetKey(track)) else putFloat(offsetKey(track), value.toFloat()) }.apply()
        state.update { it.copy(lyricOffset = value) }
    }

    /** A song's cover if it is at hand right now. */
    fun peekCover(t: Track): Bitmap? = (t.artworkCacheKey?.let { pictures.get(it) } ?: pictures.get("track:${t.id}"))?.takeIf { !it.isRecycled }
        ?: covers.peek(t.title, t.artist) ?: AuraImageCache.peek(t.remoteArtworkUrl)

    /** A song's cover, wherever it can be found. */
    suspend fun findCover(t: Track): Bitmap? = peekCover(t)
        ?: if (t.source == MusicSourceKind.LOCAL_FILES) vault.loadArtwork(t.title, t.artist) // your own files are nobody else's business
        else covers.find(t.title, t.artist, t.remoteArtworkUrl, queued = t.id.startsWith(AuraMediaListenerService.QUEUE_ID_PREFIX))
}

/** How far the lyrics of a song are moved, by the name of the song. */
internal const val LYRIC_OFFSETS = "aura_lyric_offsets"
