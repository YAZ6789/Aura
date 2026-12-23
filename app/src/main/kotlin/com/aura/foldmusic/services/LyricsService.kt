package com.aura.foldmusic.services

import com.aura.foldmusic.models.ArtistProfile
import com.aura.foldmusic.models.ArtistRelease
import com.aura.foldmusic.models.ArtistSongItem
import com.aura.foldmusic.models.LyricLine
import com.aura.foldmusic.models.LyricWord
import com.aura.foldmusic.models.SongLyrics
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
import kotlin.math.roundToInt

/**
 * Finds lyrics and when each line, and often each word, is sung.
 *
 * LRCLIB holds many uploads per song: album cut, single, video version, live. Picking the wrong one is
 * what makes lyrics run early or late, so results are matched on title, artist and length, and between
 * equally good matches the one most uploads agree with wins. If only the words can be found they are
 * returned untimed instead of guessing when they are sung.
 */
object LyricsService {

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    internal data class LRCLibResponse(
        val trackName: String? = null,
        val artistName: String? = null,
        val syncedLyrics: String? = null,
        val plainLyrics: String? = null,
        val duration: Double? = null,
        val hasWordSync: Boolean = false,
        val lyricsfile: String? = null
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

    /** Null when the search itself failed (no connection), so it can be tried again later. */
    suspend fun fetchLyrics(title: String, artist: String, album: String, duration: Double): SongLyrics? =
        withContext(Dispatchers.IO) {
            val cleanTitle = normalizeTitle(title)
            val cleanArtist = normalizeArtist(artist)
            val found = ArrayList<LRCLibResponse>()
            var reached = false
            fun search(query: String): Boolean {
                val body = httpGet("https://lrclib.net/api/search?$query", 7000) ?: return false
                reached = true
                runCatching { found += json.decodeFromString<List<LRCLibResponse>>(body) }
                return pick(found, title, artist, duration)?.timed == true
            }
            search("track_name=${encode(cleanTitle)}&artist_name=${encode(cleanArtist)}") ||
                (cleanTitle != title && search("track_name=${encode(title)}&artist_name=${encode(cleanArtist)}")) ||
                search("q=${encode("$cleanTitle $cleanArtist")}")

            pick(found, title, artist, duration)?.takeIf { it.timed }?.let { return@withContext it }

            // Last resorts: the exact-match endpoint also looks in other catalogs, then words without timing
            val length = if (duration > 5) "&duration=${duration.roundToInt()}" else ""
            httpGet("https://lrclib.net/api/get?track_name=${encode(cleanTitle)}&artist_name=${encode(cleanArtist)}&album_name=${encode(album)}$length", 8000)?.let { body ->
                reached = true
                runCatching { found += json.decodeFromString<LRCLibResponse>(body) }
            }
            pick(found, title, artist, duration)
                ?: fetchLyricsOVH(cleanTitle, cleanArtist)
                ?: if (reached) SongLyrics.none else null
        }

    /** Chooses the upload that fits this recording, or null when none is this song. */
    internal fun pick(results: List<LRCLibResponse>, title: String, artist: String, duration: Double): SongLyrics? {
        val same = results.filter { sameSong(it, title, artist) }
        if (same.isEmpty()) return null
        fun off(r: LRCLibResponse) = if (duration > 5 && r.duration != null) abs(r.duration - duration) else 0.0
        val timed = same.filter { off(it) <= 3.0 }.mapNotNull { r ->
            val lines = r.lyricsfile?.takeIf { r.hasWordSync }?.let { parseLyricsFile(it) }?.takeIf { it.size > 1 }
            val byLine = lines ?: r.syncedLyrics?.let { parseLRC(it, duration.takeIf { d -> d > 5 } ?: r.duration ?: 0.0) }
            byLine?.takeIf { it.size > 1 }?.let { Triple(r, it, lines != null) }
        }
        if (timed.isNotEmpty()) {
            // Uploads that start much earlier or later than the rest belong to another version
            val starts = timed.map { it.second.first().timestamp }.sorted()
            val usual = starts[starts.size / 2]
            val best = timed.minBy { (r, lines, words) ->
                abs(lines.first().timestamp - usual).coerceAtMost(6.0) * 2.0 + off(r) * 1.2 + if (words) 0.0 else 1.5
            }
            return SongLyrics(best.second, timed = true, wordTimed = best.third)
        }
        val words = same.firstNotNullOfOrNull { it.plainLyrics?.takeIf(String::isNotBlank) }
            ?: same.firstNotNullOfOrNull { r -> r.syncedLyrics?.let { parseLRC(it, 0.0).joinToString("\n") { l -> l.text } }?.takeIf(String::isNotBlank) }
        return words?.let { untimed(it) }
    }

    private fun sameSong(r: LRCLibResponse, title: String, artist: String): Boolean {
        val t = key(normalizeTitle(r.trackName ?: return false))
        val want = key(normalizeTitle(title))
        if (t.isEmpty() || want.isEmpty()) return r.trackName.trim().equals(title.trim(), ignoreCase = true)
        val titleOk = t == want || (min(t.length, want.length) >= 4 && (t.startsWith(want) || want.startsWith(t)))
        if (!titleOk) return false
        val theirs = key(r.artistName.orEmpty())
        val ours = artist.split(",", "&", " feat", " ft.", ";").map { key(it) }.filter { it.isNotEmpty() }
        return ours.isEmpty() || theirs.isEmpty() || ours.any { theirs.contains(it) || it.contains(theirs) }
    }

    /** Letters and digits only, without accents, in any alphabet. */
    private fun key(s: String): String = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .filter { it.isLetterOrDigit() }

    /**
     * LRCLIB's word-timed format: YAML with a fixed shape, so only that shape is read.
     * Lines are "- text / start_ms / end_ms / words", words are "- text / start_ms" indented by two.
     */
    internal fun parseLyricsFile(yaml: String): List<LyricLine> {
        class Word(val text: String, var start: Double = -1.0)
        class Line(val text: String, var start: Double = -1.0, var end: Double = -1.0, val words: MutableList<Word> = ArrayList())

        fun scalar(raw: String): String {
            val v = raw.trim('\r')
            return when {
                v.length >= 2 && v.trimStart().startsWith("'") && v.trimEnd().endsWith("'") -> v.trim().drop(1).dropLast(1).replace("''", "'")
                v.length >= 2 && v.trimStart().startsWith("\"") -> runCatching { json.decodeFromString<String>(v.trim()) }.getOrDefault(v.trim().trim('"'))
                else -> v
            }
        }
        val lines = ArrayList<Line>()
        var inside = false
        for (row in yaml.lineSequence()) {
            if (!inside) { if (row.trimEnd() == "lines:") inside = true; continue }
            if (row.isNotEmpty() && !row.startsWith(" ") && !row.startsWith("-")) break
            when {
                row.startsWith("- text:") -> lines += Line(scalar(row.removePrefix("- text:").removePrefix(" ")))
                row.startsWith("  - text:") -> lines.lastOrNull()?.words?.add(Word(scalar(row.removePrefix("  - text:").removePrefix(" "))))
                row.startsWith("    start_ms:") -> lines.lastOrNull()?.words?.lastOrNull()?.start = (row.substringAfter(':').trim().toDoubleOrNull() ?: -1000.0) / 1000
                row.startsWith("  start_ms:") -> lines.lastOrNull()?.start = (row.substringAfter(':').trim().toDoubleOrNull() ?: -1000.0) / 1000
                row.startsWith("  end_ms:") -> lines.lastOrNull()?.end = (row.substringAfter(':').trim().toDoubleOrNull() ?: -1000.0) / 1000
            }
        }
        val sung = lines.filter { it.start >= 0 && it.text.isNotBlank() }.sortedBy { it.start }
        return sung.mapIndexed { i, line ->
            val next = sung.getOrNull(i + 1)?.start ?: (line.start + 6.0)
            val end = line.end.takeIf { it > line.start } ?: next
            val timed = line.words.filter { it.start >= 0 && it.text.isNotBlank() }
            // Pieces of one word come without a space between them; join those so words are never split
            val joined = ArrayList<Pair<StringBuilder, Double>>()
            var open = false
            for (w in timed) {
                if (open) joined.last().first.append(w.text.trim()) else joined += StringBuilder(w.text.trim()) to w.start
                open = !w.text.endsWith(" ")
            }
            val words = joined.mapIndexed { k, (text, start) ->
                LyricWord(text = text.toString(), startTime = start, endTime = joined.getOrNull(k + 1)?.second ?: max(end, start + 0.25))
            }
            if (words.isEmpty()) LyricLine(timestamp = line.start, endTime = end, text = line.text.trim())
            else LyricLine(timestamp = line.start, endTime = end, text = line.text.trim(), words = words)
        }
    }

    private fun fetchLyricsOVH(title: String, artist: String): SongLyrics? {
        val body = httpGet("https://api.lyrics.ovh/v1/${encodePath(artist)}/${encodePath(title)}", 5000) ?: return null
        return runCatching { json.decodeFromString<LyricsOVHResponse>(body).lyrics }.getOrNull()
            ?.takeIf { it.isNotBlank() }?.let { untimed(it) }
    }

    private fun untimed(text: String): SongLyrics = SongLyrics(
        text.lines().map { it.trim() }
            .filter { it.isNotEmpty() && !it.lowercase().startsWith("paroles de la chanson") }
            .map { LyricLine(timestamp = 0.0, endTime = 0.0, text = it, words = emptyList()) },
        timed = false
    )

    suspend fun fetchArtistProfile(artist: String): ArtistProfile? = withContext(Dispatchers.IO) {
        val cleanArtist = normalizeArtist(artist)
        if (cleanArtist.isBlank()) return@withContext null
        val url = "https://itunes.apple.com/search?term=${encode(cleanArtist)}&entity=song&limit=40"
        val body = httpGet(url, 5000) ?: return@withContext null

        runCatching {
            val decoded = json.decodeFromString<ITunesSearchResponse>(body)
            // A search for a name also finds songs about it, and other artists who share a word of it
            val all = decoded.results
            val own = all.filter { it.artistName.orEmpty().contains(cleanArtist, true) }.ifEmpty { all }
            val first = own.firstOrNull { it.artistName.equals(cleanArtist, true) } ?: own.firstOrNull() ?: return@runCatching null

            fun hiRes(raw: String?): String? = raw?.replace("100x100bb", "600x600bb")

            val topSongs = own.distinctBy { normalizeTitle(it.trackName.orEmpty()).lowercase() }.take(6).map { item ->
                ArtistSongItem(
                    title = item.trackName ?: "Untitled",
                    album = item.collectionName ?: "",
                    year = (item.releaseDate ?: "").take(4),
                    artworkUrl = hiRes(item.artworkUrl100)
                )
            }

            val seenAlbums = mutableSetOf<String>()
            val albums = mutableListOf<ArtistRelease>()
            for (item in own) {
                val name = item.collectionName.orEmpty()
                if (name.isNotBlank() && seenAlbums.add(name)) {
                    albums.add(
                        ArtistRelease(
                            title = name,
                            releaseDate = (item.releaseDate ?: "").take(4),
                            subtitle = if (name.endsWith(" - Single")) "Single" else "Album",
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
                albums = albums.take(10)
            )
        }.getOrNull()
    }

    /** The address of a song's cover, when a song with this name by this artist is found. */
    suspend fun fetchCover(title: String, artist: String): String? = withContext(Dispatchers.IO) {
        val name = normalizeTitle(title)
        val by = normalizeArtist(artist)
        val body = httpGet("https://itunes.apple.com/search?term=${encode("$name $by")}&entity=song&limit=5", 6000) ?: return@withContext null
        runCatching {
            json.decodeFromString<ITunesSearchResponse>(body).results.firstOrNull { r ->
                val a = key(r.artistName.orEmpty())
                val b = key(by)
                b.isNotEmpty() && a.isNotEmpty() && (b in a || a in b)
            }?.artworkUrl100?.replace("100x100bb", "300x300bb")
        }.getOrNull()
    }

    // Made once: names are cleaned up thousands of times while a library is gone through
    private val titleExtras = listOf(
        Regex("""\s*[(\[](feat\.?|ft\.?|with |remaster|\d{4} remaster|deluxe|radio edit|single|explicit|bonus|from )[^)\]]*[)\]]""", RegexOption.IGNORE_CASE),
        Regex("""\s+-\s+(\d{4}\s+)?(remaster|single|radio edit|deluxe|mono|stereo|from |bonus|feat|with ).*$""", RegexOption.IGNORE_CASE)
    )

    fun normalizeTitle(title: String): String {
        var s = title
        for (p in titleExtras) s = p.replace(s, "")
        return s.trim()
    }

    fun normalizeArtist(artist: String): String {
        val first = artist.split(",").firstOrNull()?.trim()
        return if (!first.isNullOrEmpty()) first else artist.trim()
    }

    private val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val wordStamp = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    private fun MatchResult.seconds(): Double =
        groupValues[1].toDouble() * 60 + groupValues[2].toDouble() + groupValues[3].let { if (it.isEmpty()) 0.0 else it.toDouble() / 10.0.pow(it.length) }

    /** Reads .lrc text, including repeated lines with several times, word times and the file's own offset. */
    fun parseLRC(lrc: String, totalDuration: Double): List<LyricLine> {
        // By convention a positive offset means the lyrics should appear sooner
        val shift = (offsetTag.find(lrc)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0) / 1000
        val raw = ArrayList<Pair<Double, String>>()
        for (line in lrc.lines()) {
            var at = 0
            val times = ArrayList<Double>()
            while (true) {
                val m = stamp.matchAt(line, at) ?: break
                times += m.seconds()
                at = m.range.last + 1
                while (at < line.length && line[at] == ' ') at++
            }
            val text = line.substring(at).trim()
            times.forEach { raw += max(0.0, it - shift) to text }
        }
        raw.sortBy { it.first }
        // An empty line marks where singing stops, so it ends the line before it
        return raw.mapIndexedNotNull { i, (start, text) ->
            val plain = wordStamp.replace(text, "").replace(Regex("\\s+"), " ").trim()
            if (plain.isEmpty()) return@mapIndexedNotNull null
            val last = if (totalDuration > start) min(totalDuration, start + 6.0) else start + 6.0
            val end = max(start + 0.4, raw.getOrNull(i + 1)?.first ?: last)
            val marks = wordStamp.findAll(text).toList()
            val words = marks.mapIndexedNotNull { k, m ->
                val t = text.substring(m.range.last + 1, marks.getOrNull(k + 1)?.range?.first ?: text.length).trim()
                val from = max(0.0, m.seconds() - shift)
                if (t.isEmpty()) null
                else LyricWord(text = t, startTime = from, endTime = marks.getOrNull(k + 1)?.let { max(from, it.seconds() - shift) } ?: end)
            }
            if (words.isEmpty()) LyricLine(timestamp = start, endTime = end, text = plain)
            else LyricLine(timestamp = start, endTime = end, text = plain, words = words)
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
