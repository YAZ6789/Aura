package com.aura.foldmusic.services

import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.ArtistRelease
import com.aura.foldmusic.models.ArtistSongItem
import com.aura.foldmusic.models.LyricLine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Multi-tier live Internet lyrics & metadata service (identical pipeline to Mac Aura):
 * 1) LRCLIB exact time-synced match (/api/get)
 * 2) LRCLIB fuzzy search (/api/search) with title/artist normalization
 * 3) Lyrics.ovh fallback (/v1/<artist>/<title>) auto-timed cleanly across track duration
 * Plus iTunes Search API for Artist Profiles, Top Songs, Albums, and high-res artwork fallback.
 */
object LyricsService {

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class LRCLibResponse(
        val trackName: String? = null,
        val artistName: String? = null,
        val syncedLyrics: String? = null,
        val plainLyrics: String? = null,
        val duration: Double? = null
    )

    @Serializable
    private data class LyricsOVHResponse(
        val lyrics: String? = null
    )

    @Serializable
    private data class ITunesSearchResponse(
        val results: List<ITunesTrack> = emptyList()
    )

    @Serializable
    private data class ITunesTrack(
        val trackName: String? = null,
        val artistName: String? = null,
        val collectionName: String? = null,
        val artworkUrl100: String? = null,
        val primaryGenreName: String? = null,
        val releaseDate: String? = null
    )

    suspend fun fetchSyncedLyrics(title: String, artist: String, duration: Double): List<LyricLine> =
        withContext(Dispatchers.IO) {
            val cleanTitle = normalizeTitle(title)
            val cleanArtist = normalizeArtist(artist)

            fetchLRCLibExact(cleanTitle, cleanArtist, duration)?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
            fetchLRCLibSearch("$cleanTitle $cleanArtist", duration)?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
            if (cleanTitle.length >= 3) {
                fetchLRCLibSearch(cleanTitle, duration)?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
            }
            fetchLyricsOVH(cleanTitle, cleanArtist, duration)?.takeIf { it.isNotEmpty() }?.let { return@withContext it }
            emptyList()
        }

    private fun fetchLRCLibExact(title: String, artist: String, duration: Double): List<LyricLine>? {
        val url = "https://lrclib.net/api/get?track_name=${encode(title)}&artist_name=${encode(artist)}&duration=${duration.toInt()}"
        val body = httpGet(url, 5000) ?: return null
        return runCatching {
            val decoded = json.decodeFromString<LRCLibResponse>(body)
            when {
                !decoded.syncedLyrics.isNullOrBlank() -> parseLRC(decoded.syncedLyrics, duration)
                !decoded.plainLyrics.isNullOrBlank() -> distributePlainLyrics(decoded.plainLyrics, duration)
                else -> null
            }
        }.getOrNull()
    }

    private fun fetchLRCLibSearch(query: String, duration: Double): List<LyricLine>? {
        val url = "https://lrclib.net/api/search?q=${encode(query)}"
        val body = httpGet(url, 6000) ?: return null
        return runCatching {
            val results = json.decodeFromString<List<LRCLibResponse>>(body)
            if (results.isEmpty()) return null
            val best = results.sortedWith(
                compareByDescending<LRCLibResponse> { !it.syncedLyrics.isNullOrBlank() }
                    .thenBy { abs((it.duration ?: duration) - duration) }
            ).firstOrNull() ?: return null

            when {
                !best.syncedLyrics.isNullOrBlank() -> parseLRC(best.syncedLyrics, duration)
                !best.plainLyrics.isNullOrBlank() -> distributePlainLyrics(best.plainLyrics, duration)
                else -> null
            }
        }.getOrNull()
    }

    private fun fetchLyricsOVH(title: String, artist: String, duration: Double): List<LyricLine>? {
        val url = "https://api.lyrics.ovh/v1/${encodePath(artist)}/${encodePath(title)}"
        val body = httpGet(url, 5000) ?: return null
        return runCatching {
            val decoded = json.decodeFromString<LyricsOVHResponse>(body)
            decoded.lyrics?.takeIf { it.isNotBlank() }?.let { distributePlainLyrics(it, duration) }
        }.getOrNull()
    }

    suspend fun fetchArtistProfile(artist: String): ArtistProfile? = withContext(Dispatchers.IO) {
        val cleanArtist = normalizeArtist(artist)
        if (cleanArtist.isBlank()) return@withContext null
        val url = "https://itunes.apple.com/search?term=${encode(cleanArtist)}&entity=song&limit=8"
        val body = httpGet(url, 5000) ?: return@withContext null

        runCatching {
            val decoded = json.decodeFromString<ITunesSearchResponse>(body)
            val first = decoded.results.firstOrNull() ?: return@runCatching null

            fun hiRes(raw: String?): String? = raw?.replace("100x100bb", "600x600bb")

            val topSongs = decoded.results.take(6).map { item ->
                ArtistSongItem(
                    title = item.trackName ?: "Untitled",
                    album = item.collectionName ?: "",
                    year = (item.releaseDate ?: "").take(4),
                    artworkUrl = hiRes(item.artworkUrl100)
                )
            }

            val seenAlbums = mutableSetOf<String>()
            val albums = mutableListOf<ArtistRelease>()
            for (item in decoded.results) {
                val name = item.collectionName.orEmpty()
                if (name.isNotBlank() && seenAlbums.add(name)) {
                    albums.add(
                        ArtistRelease(
                            title = name,
                            releaseDate = (item.releaseDate ?: "").take(4),
                            subtitle = "Album",
                            artworkUrl = hiRes(item.artworkUrl100)
                        )
                    )
                }
            }

            ArtistProfile(
                name = first.artistName ?: artist,
                stylizedName = first.artistName ?: artist,
                genre = first.primaryGenreName ?: "Music",
                origin = "",
                activeYear = (first.releaseDate ?: "").take(4),
                heroArtworkUrl = hiRes(first.artworkUrl100),
                latestRelease = albums.firstOrNull(),
                topSongs = topSongs,
                albums = albums.take(5)
            )
        }.getOrNull()
    }

    fun normalizeTitle(title: String): String {
        var s = title
        val patterns = listOf(
            Regex("""\s*\((feat\.?|ft\.?|with|remaster|deluxe|radio edit|explicit|live|bonus)[^)]*\)""", RegexOption.IGNORE_CASE),
            Regex("""\s*\[[^\]]*\]""", RegexOption.IGNORE_CASE),
            Regex("""\s*-\s*(remaster|single|radio edit|live|deluxe).*$""", RegexOption.IGNORE_CASE)
        )
        for (p in patterns) s = p.replace(s, "")
        return s.trim()
    }

    fun normalizeArtist(artist: String): String {
        val first = artist.split(",").firstOrNull()?.trim()
        return if (!first.isNullOrEmpty()) first else artist.trim()
    }

    fun parseLRC(lrc: String, totalDuration: Double): List<LyricLine> {
        val regex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\]\s*(.*)""")
        val raw = mutableListOf<Pair<Double, String>>()

        for (line in lrc.lines()) {
            val match = regex.find(line) ?: continue
            val minVal = match.groupValues[1].toDoubleOrNull() ?: 0.0
            val secVal = match.groupValues[2].toDoubleOrNull() ?: 0.0
            val fracStr = match.groupValues[3]
            val fracVal = if (fracStr.isNotEmpty()) {
                (fracStr.toDoubleOrNull() ?: 0.0) / 10.0.pow(fracStr.length.toDouble())
            } else 0.0
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                raw.add((minVal * 60.0 + secVal + fracVal) to text)
            }
        }

        raw.sortBy { it.first }
        return raw.mapIndexed { idx, item ->
            val nextStart = if (idx + 1 < raw.size) raw[idx + 1].first else min(totalDuration, item.first + 4.5)
            LyricLine(timestamp = item.first, endTime = max(item.first + 0.6, nextStart), text = item.second)
        }
    }

    private fun distributePlainLyrics(text: String, totalDuration: Double): List<LyricLine> {
        val lines = text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.lowercase().startsWith("paroles de la chanson") }
        if (lines.isEmpty()) return emptyList()

        val introOffset = min(14.0, totalDuration * 0.07)
        val outroMargin = min(10.0, totalDuration * 0.05)
        val usable = max(20.0, totalDuration - introOffset - outroMargin)
        val weights = lines.map { max(8, it.length).toDouble() + 6.0 }
        val totalWeight = max(1.0, weights.sum())

        var cursor = introOffset
        return lines.mapIndexed { idx, line ->
            val lineDur = usable * (weights[idx] / totalWeight)
            val item = LyricLine(timestamp = cursor, endTime = cursor + max(0.8, lineDur), text = line)
            cursor += lineDur
            item
        }
    }

    private fun httpGet(urlStr: String, timeoutMs: Int): String? {
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", "AuraFoldPlayer/2.0")
            }
            try {
                if (conn.responseCode == 200) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else null
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    private fun encode(v: String): String = URLEncoder.encode(v, "UTF-8")
    private fun encodePath(v: String): String = URLEncoder.encode(v, "UTF-8").replace("+", "%20")
}
