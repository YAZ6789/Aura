package com.aura.foldmusic.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.ArtistRelease
import com.aura.foldmusic.models.ArtistSongItem
import com.aura.foldmusic.models.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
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

    suspend fun loadLyrics(title: String, artist: String): List<LyricLine>? = withContext(Dispatchers.IO) {
        val file = File(lyricsDir, "${trackKey(title, artist)}.json")
        if (!file.exists()) return@withContext null
        runCatching {
            val cached = json.decodeFromString<List<CachedLyricLine>>(file.readText())
            cached.map { LyricLine(timestamp = it.timestamp, endTime = it.endTime, text = it.text) }
        }.getOrNull()
    }

    suspend fun saveLyrics(title: String, artist: String, lines: List<LyricLine>) = withContext(Dispatchers.IO) {
        if (lines.isEmpty()) return@withContext
        val file = File(lyricsDir, "${trackKey(title, artist)}.json")
        runCatching {
            val payload = lines.map { CachedLyricLine(it.timestamp, it.endTime, it.text) }
            file.writeText(json.encodeToString(payload))
        }
    }

    suspend fun importLocalLrcUri(uri: Uri, title: String, artist: String, duration: Double): List<LyricLine> =
        withContext(Dispatchers.IO) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull().orEmpty()
            if (raw.isBlank()) return@withContext emptyList()
            val parsed = LyricsService.parseLRC(raw, duration)
            if (parsed.isNotEmpty()) {
                saveLyrics(title, artist, parsed)
            }
            parsed
        }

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
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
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
            file.writeText(json.encodeToString(c))
        }
    }

    fun getStats(): VaultStats = VaultStats(
        cachedLyricsCount = lyricsDir.listFiles()?.size ?: 0,
        cachedArtworkCount = artworkDir.listFiles()?.size ?: 0,
        cachedArtistsCount = artistDir.listFiles()?.size ?: 0
    )

    fun clearAll() {
        lyricsDir.listFiles()?.forEach { it.delete() }
        artworkDir.listFiles()?.forEach { it.delete() }
        artistDir.listFiles()?.forEach { it.delete() }
    }
}
