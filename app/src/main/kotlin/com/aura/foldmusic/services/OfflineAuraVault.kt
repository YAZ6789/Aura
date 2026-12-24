package com.aura.foldmusic.services

import com.aura.foldmusic.ui.components.AuraImageCache
import com.aura.foldmusic.ui.components.replaceWith
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.ArtistRelease
import com.aura.foldmusic.models.ArtistSongItem
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.LyricWord
import com.aura.foldmusic.models.SongLyrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

data class VaultStats(
    val cachedLyricsCount: Int = 0,
    val cachedArtworkCount: Int = 0,
    val cachedArtistsCount: Int = 0
)

/**
 * Persistent Offline Vault on Android internal storage:
 * - Caches synced lyrics (LRCLIB / Lyrics.ovh / imported .lrc) so repeat plays work 100% offline.
 * - Caches album cover bitmaps (Spotify / Apple Music / iTunes / local art) for instant offline cover art.
 * - Caches Artist Profiles (Top Songs & Albums) for offline Artist Drawer browsing.
 */
class OfflineAuraVault(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val rootDir = File(context.filesDir, "aura_offline_vault").apply { mkdirs() }
    private val lyricsDir = File(rootDir, "lyrics").apply { mkdirs() }
    private val timedDir = File(rootDir, "lyrics_timed").apply { mkdirs() }
    private val artworkDir = File(rootDir, "artwork").apply { mkdirs() }
    private val artistDir = File(rootDir, "artists").apply { mkdirs() }

    @Serializable
    private data class CachedLyricLine(
        val timestamp: Double,
        val endTime: Double,
        val text: String
    )

    @Serializable
    private data class CachedArtistRelease(
        val title: String,
        val releaseDate: String,
        val subtitle: String,
        val artworkUrl: String? = null
    )

    @Serializable
    private data class CachedArtistSong(
        val title: String,
        val album: String,
        val year: String,
        val artworkUrl: String? = null
    )

    @Serializable
    private data class CachedArtistProfile(
        val name: String,
        val stylizedName: String,
        val genre: String,
        val origin: String,
        val activeYear: String,
        val heroArtworkUrl: String? = null,
        val latestRelease: CachedArtistRelease? = null,
        val topSongs: List<CachedArtistSong> = emptyList(),
        val albums: List<CachedArtistRelease> = emptyList()
    )

    private fun trackKey(title: String, artist: String): String {
        val raw = "${LyricsService.normalizeArtist(artist).lowercase()}|${LyricsService.normalizeTitle(title).lowercase()}"
        val md = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun artistKey(artist: String): String {
        val raw = LyricsService.normalizeArtist(artist).lowercase()
        val md = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return md.take(12).joinToString("") { "%02x".format(it) }
    }

    // MARK: - Offline Synced Lyrics

    @Serializable
    private data class SavedWord(val text: String, val start: Double, val end: Double)

    @Serializable
    private data class SavedLine(val start: Double, val end: Double, val text: String, val words: List<SavedWord> = emptyList())

    @Serializable
    private data class SavedLyrics(
        val lines: List<SavedLine>,
        val timed: Boolean,
        val wordTimed: Boolean = false,
        val imported: Boolean = false,
        val savedAt: Long = 0
    )

    /** [keep] is false when a better version is worth looking for: old saves, or words without timing. */
    class Saved(val lyrics: SongLyrics, val keep: Boolean)

    suspend fun loadLyrics(title: String, artist: String, duration: Double): Saved? = withContext(Dispatchers.IO) {
        val name = "${trackKey(title, artist)}.json"
        File(timedDir, name).takeIf { it.exists() }?.let { file ->
            runCatching {
                val s = json.decodeFromString<SavedLyrics>(file.readText())
                val lines = s.lines.map { l ->
                    if (l.words.isEmpty()) LyricLine(timestamp = l.start, endTime = l.end, text = l.text)
                    else LyricLine(timestamp = l.start, endTime = l.end, text = l.text, words = l.words.map { LyricWord(text = it.text, startTime = it.start, endTime = it.end) })
                }
                val fresh = System.currentTimeMillis() - s.savedAt < 3L * 24 * 3600 * 1000
                Saved(SongLyrics(lines, s.timed, s.wordTimed), keep = s.imported || s.timed || fresh)
            }.getOrNull()?.let { return@withContext it }
        }
        // Saved by an earlier version of Aura. Those could hold guessed times, which always began at 7% of the song.
        val old = File(lyricsDir, name).takeIf { it.exists() } ?: return@withContext null
        runCatching {
            val lines = json.decodeFromString<List<CachedLyricLine>>(old.readText())
            val guessed = duration > 5 && lines.isNotEmpty() && kotlin.math.abs(lines.first().timestamp - minOf(14.0, duration * 0.07)) < 0.15
            Saved(SongLyrics(lines.map { LyricLine(timestamp = it.timestamp, endTime = it.endTime, text = it.text) }, timed = !guessed), keep = false)
        }.getOrNull()
    }

    suspend fun saveLyrics(title: String, artist: String, lyrics: SongLyrics, imported: Boolean = false) = withContext(Dispatchers.IO) {
        if (lyrics.isEmpty) return@withContext
        runCatching {
            val payload = SavedLyrics(
                lyrics.lines.map { l ->
                    SavedLine(l.timestamp, l.endTime, l.text, if (lyrics.wordTimed) l.words.map { SavedWord(it.text, it.startTime, it.endTime) } else emptyList())
                },
                lyrics.timed, lyrics.wordTimed, imported, System.currentTimeMillis()
            )
            File(timedDir, "${trackKey(title, artist)}.json").replaceWith { it.writeText(json.encodeToString(payload)) }
        }
    }

    suspend fun importLocalLrcUri(uri: Uri, title: String, artist: String, duration: Double): SongLyrics =
        withContext(Dispatchers.IO) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            val lines = LyricsService.parseLRC(raw, duration)
            val lyrics = SongLyrics(lines, timed = lines.isNotEmpty(), wordTimed = raw.contains(Regex("""<\d{1,3}:\d{2}""")))
            saveLyrics(title, artist, lyrics, imported = true)
            lyrics
        }

    /** The lyrics files you added yourself, by the name they are kept under. All others can be fetched again. */
    internal suspend fun ownLyrics(): Map<String, String> = withContext(Dispatchers.IO) {
        timedDir.listFiles().orEmpty().mapNotNull { f -> runCatching { f.readText() }.getOrNull()?.takeIf(::isOwn)?.let { f.name to it } }.toMap()
    }

    internal suspend fun restoreLyrics(files: Map<String, String>) = withContext(Dispatchers.IO) {
        for ((name, text) in files) if (LYRICS_NAME.matches(name) && isOwn(text)) runCatching { File(timedDir, name).replaceWith { it.writeText(text) } }
    }

    private fun isOwn(text: String) = runCatching { json.decodeFromString<SavedLyrics>(text).imported }.getOrDefault(false)

    // MARK: - Offline Album Cover Art

    suspend fun loadArtwork(title: String, artist: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(artworkDir, "${trackKey(title, artist)}.jpg")
        if (!file.exists()) return@withContext null
        runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    suspend fun saveArtwork(title: String, artist: String, bitmap: Bitmap) = withContext(Dispatchers.IO) {
        if (bitmap.isRecycled) return@withContext
        val file = File(artworkDir, "${trackKey(title, artist)}.jpg")
        runCatching {
            file.replaceWith { next -> next.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) } }
        }
    }

    // MARK: - Offline Artist Profiles

    suspend fun loadArtistProfile(artist: String): ArtistProfile? = withContext(Dispatchers.IO) {
        val file = File(artistDir, "${artistKey(artist)}.json")
        if (!file.exists()) return@withContext null
        runCatching {
            val c = json.decodeFromString<CachedArtistProfile>(file.readText())
            ArtistProfile(
                name = c.name,
                stylizedName = c.stylizedName,
                genre = c.genre,
                origin = c.origin,
                activeYear = c.activeYear,
                heroArtworkUrl = c.heroArtworkUrl,
                latestRelease = c.latestRelease?.let {
                    ArtistRelease(title = it.title, releaseDate = it.releaseDate, subtitle = it.subtitle, artworkUrl = it.artworkUrl)
                },
                topSongs = c.topSongs.map {
                    ArtistSongItem(title = it.title, album = it.album, year = it.year, artworkUrl = it.artworkUrl)
                },
                albums = c.albums.map {
                    ArtistRelease(title = it.title, releaseDate = it.releaseDate, subtitle = it.subtitle, artworkUrl = it.artworkUrl)
                }
            )
        }.getOrNull()
    }

    suspend fun saveArtistProfile(artist: String, profile: ArtistProfile) = withContext(Dispatchers.IO) {
        val file = File(artistDir, "${artistKey(artist)}.json")
        runCatching {
            val c = CachedArtistProfile(
                name = profile.name,
                stylizedName = profile.stylizedName,
                genre = profile.genre,
                origin = profile.origin,
                activeYear = profile.activeYear,
                heroArtworkUrl = profile.heroArtworkUrl,
                latestRelease = profile.latestRelease?.let {
                    CachedArtistRelease(it.title, it.releaseDate, it.subtitle, it.artworkUrl)
                },
                topSongs = profile.topSongs.map {
                    CachedArtistSong(it.title, it.album, it.year, it.artworkUrl)
                },
                albums = profile.albums.map {
                    CachedArtistRelease(it.title, it.releaseDate, it.subtitle, it.artworkUrl)
                }
            )
            file.replaceWith { it.writeText(json.encodeToString(c)) }
        }
    }

    fun getStats(): VaultStats = VaultStats(
        cachedLyricsCount = (lyricsDir.list().orEmpty().toSet() + timedDir.list().orEmpty()).size,
        cachedArtworkCount = artworkDir.listFiles()?.size ?: 0,
        cachedArtistsCount = artistDir.listFiles()?.size ?: 0
    )

    fun clearAll() {
        lyricsDir.listFiles()?.forEach { it.delete() }
        timedDir.listFiles()?.forEach { it.delete() }
        artworkDir.listFiles()?.forEach { it.delete() }
        artistDir.listFiles()?.forEach { it.delete() }
        AuraImageCache.trim(context, limit = 0) // downloaded covers and wallpapers too
    }
}

private val LYRICS_NAME = Regex("[0-9a-f]{24}\\.json")
