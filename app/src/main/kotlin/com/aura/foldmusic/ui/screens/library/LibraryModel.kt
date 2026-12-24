package com.aura.foldmusic.ui.screens.library

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.aura.foldmusic.models.LibraryLayout
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.HeardSong
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.services.SpotifyLibraryState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// What the library shows: pages, songs in order, and what a tap can do

/** The parts of the player the library needs. Kept apart from AuraUiState, which changes many times a second. */
@Immutable
internal data class LibraryNow(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val duration: Double = 0.0,
    val isPlaying: Boolean = false,
    val volume: Float = 0.8f,
    val artwork: ImageBitmap? = null,
    val queueTitle: String = "Up Next",
    val liked: Boolean? = null,
    val canLike: Boolean = false,
    /** Shuffle and repeat, and whether they can be switched for what is playing. */
    val shuffles: Boolean = false,
    val repeats: Boolean = false,
    val canMix: Boolean = false
)

/** Everything a tap in the library can do. */
internal interface LibraryActions {
    fun play(collection: String, track: String? = null, shuffle: Boolean = false) {}
    fun playQueued(id: String) {}
    fun play(found: LibraryTrack) {}
    fun play(songs: List<LibraryTrack>, from: LibraryTrack?, shuffle: Boolean) {}
    fun shuffle() {}
    fun repeat() {}
    fun layout(layout: LibraryLayout) {}
    fun art(on: Boolean) {}
    fun lyrics(on: Boolean) {}
    fun visualizer() {}
    fun ipod() {}
    fun like() {}
    /** The address of the page of an artist or an album, if Spotify knows them. */
    suspend fun artist(name: String): String? = null
    suspend fun album(title: String, artist: String): String? = null
    suspend fun search(words: String) {}
    fun dark(on: Boolean) {}
    fun settings() {}
    fun queue(track: LibraryTrack) {}
    fun load(collection: String) {}
    fun refresh() {}
    fun clearError() {}
    fun openInSpotify(uri: String) {}
    fun connect() {}
    fun togglePlay() {}
    fun next() {}
    fun previous() {}
    fun scrubStart() {}
    fun scrub(ratio: Float) {}
    fun scrubEnd(ratio: Float) {}
    fun volume(level: Float) {}
    fun close() {}
}

internal const val NOW = "now"
internal const val QUEUE = "queue"
/** Songs that only the search knows. */
internal const val FOUND = "found"
internal const val ALL = "all"
internal const val ALBUMS = "albums"
internal const val ARTISTS = "artists"
internal const val LIKED = SpotifyLibrary.LIKED

/** Lists that keep themselves up to date from what Aura counts and what you save. */
internal const val TOP = "smart:top"
internal const val RECENT = "smart:recent"
internal const val ADDED = "smart:added"

internal enum class SongSort { ORDER, NAME, TIME, ARTIST, ALBUM, ADDED, PLAYS, LAST }

/** One line of the song table. [from] is the collection it plays in. */
@Immutable
internal data class SongLine(val key: String, val number: Int, val track: LibraryTrack, val from: String)

@Immutable
internal class LibraryPage(
    val key: String,
    val title: String,
    val subtitle: String = "",
    val songs: List<SongLine>? = null,
    val collections: List<LibraryCollection>? = null,
    val loading: Boolean = false,
    val note: String? = null
) {
    /** What Play starts, when the page as a whole can be played. */
    val playable: String? get() = key.takeIf { it == LIKED || it.startsWith("spotify:") }
}

private val articles = Regex("^(the|a|an) ")

/** "The Beatles" belongs under B. */
internal fun sortName(s: String) = s.trim().lowercase(Locale.ROOT).trimStart('"', '\'', '(', '[', '.', '“', '‘').replace(articles, "")

internal fun sortLines(lines: List<SongLine>, by: SongSort, descending: Boolean, heard: Map<String, HeardSong> = emptyMap()): List<SongLine> {
    val sorted = when (by) {
        SongSort.ORDER -> lines
        SongSort.NAME -> lines.map { sortName(it.track.title) to it }.sortedBy { it.first }.map { it.second }
        SongSort.TIME -> lines.sortedBy { it.track.duration }
        SongSort.ARTIST -> lines.map { Triple(sortName(it.track.artist), sortName(it.track.album), it) }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
        SongSort.ALBUM -> lines.map { sortName(it.track.album) to it }.sortedBy { it.first }.map { it.second }
        SongSort.ADDED -> lines.sortedBy { it.track.addedAt }
        SongSort.PLAYS -> lines.sortedBy { heard[it.track.uri]?.plays ?: 0 }
        SongSort.LAST -> lines.sortedBy { heard[it.track.uri]?.last ?: 0L }
    }
    return if (descending) sorted.asReversed() else sorted
}

/** "123 songs, 7.4 hours", the way the classic status bar counted. */
internal fun libraryTotals(lines: List<SongLine>): String {
    val seconds = lines.sumOf { it.track.duration }
    val length = when {
        seconds < 3600 -> "${(seconds / 60).roundToInt()} minutes"
        seconds < 86400 -> "%.1f hours".format(Locale.US, seconds / 3600)
        else -> "%.1f days".format(Locale.US, seconds / 86400)
    }
    return (if (lines.size == 1) "1 song" else "%,d songs".format(Locale.US, lines.size)) + ", " + length
}

internal fun lines(tracks: List<LibraryTrack>, from: String): List<SongLine> {
    val seen = HashMap<String, Int>()
    return tracks.mapIndexed { i, t ->
        val n = seen.merge(t.uri, 1, Int::plus)
        SongLine("${t.uri}#$n", i + 1, t, from) // the same song can be in a playlist twice
    }
}

internal fun allLines(library: SpotifyLibraryState): List<SongLine> {
    val seen = HashSet<String>()
    val order = listOf(LIKED) + (library.tracks.keys - LIKED)
    val all = ArrayList<SongLine>()
    order.forEach { from -> library.tracks[from]?.forEach { if (seen.add(it.uri)) all += SongLine(it.uri, all.size + 1, it, from) } }
    return all
}

internal fun queueLines(queue: List<Track>) =
    lines(queue.map { LibraryTrack(it.id, it.id, it.title, it.artist, it.album, it.duration, it.remoteArtworkUrl) }, QUEUE)

internal fun libraryPage(key: String, library: SpotifyLibraryState, queue: List<Track>, queueTitle: String, smart: SmartLists = SmartLists()): LibraryPage {
    val note = library.notes[key]
    val loading = key in library.loading
    fun shelf(title: String, list: List<LibraryCollection>) =
        LibraryPage(key, title, collections = list, loading = loading || (library.isLoading && list.isEmpty()), note = note)
    return when {
        key == NOW -> LibraryPage(key, "Now Playing")
        key == QUEUE -> LibraryPage(key, queueTitle, songs = queueLines(queue))
        key == TOP -> LibraryPage(key, "Top 25 Most Played", "Counted by Aura", songs = lines(smart.top, key))
        key == RECENT -> LibraryPage(key, "Recently Played", "The last hundred", songs = lines(smart.recent, key))
        key == ADDED -> LibraryPage(key, "Recently Added", "The newest of your Liked Songs", songs = lines(smart.added, key), loading = LIKED in library.loading)
        key == ALL -> LibraryPage(key, "All Songs", "Every song you've opened", songs = allLines(library), loading = LIKED in library.loading)
        key == ALBUMS -> shelf("Albums", library.albums.sortedBy { sortName(it.title) })
        key == ARTISTS -> shelf("Artists", library.artists.sortedBy { sortName(it.title) })
        key == LIKED -> LibraryPage(key, "Liked Songs", songs = library.tracks[key]?.let { lines(it, key) }, loading = loading, note = note)
        key.startsWith("spotify:artist:") -> LibraryPage(
            key, library.find(key)?.title ?: "Artist", "Albums and singles",
            collections = library.artistAlbums[key].orEmpty(), loading = loading, note = note
        )
        else -> {
            val c = library.find(key)
            LibraryPage(key, c?.title ?: "Playlist", c?.subtitle.orEmpty(), songs = library.tracks[key]?.let { lines(it, key) }, loading = loading, note = note)
        }
    }
}

/** True when [line] is the song the player is on. Players report the artists in different ways, so one shared name is enough. */
internal fun isPlayingLine(line: SongLine, now: LibraryNow): Boolean {
    if (now.title.isBlank() || !line.track.title.trim().equals(now.title.trim(), true)) return false
    val a = line.track.artist.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    val b = now.artist.lowercase()
    return a.isEmpty() || b.isBlank() || a.any { b.contains(it) }
}

/** What Aura knows from listening along: the smart lists, and by a song's address how often it was heard and when last. */
@Immutable
internal class SmartLists(
    val top: List<LibraryTrack> = emptyList(), val recent: List<LibraryTrack> = emptyList(), val added: List<LibraryTrack> = emptyList(), val heard: Map<String, HeardSong> = emptyMap(),
    private val all: Map<String, HeardSong> = emptyMap()
) {
    fun named(title: String, artist: String) = all[HeardSong.key(title, artist)]

    companion object {
        /** Goes through everything there is, so never on the thread that draws. */
        fun of(library: SpotifyLibraryState, all: Map<String, HeardSong>): SmartLists {
            val known = HashMap<String, LibraryTrack>()
            val heard = HashMap<String, HeardSong>()
            (listOf(LIKED) + (library.tracks.keys - LIKED)).forEach { from ->
                library.tracks[from]?.forEach { t ->
                    if (t.uri in heard) return@forEach
                    val key = HeardSong.key(t.title, t.artist)
                    known.putIfAbsent(key, t)
                    all[key]?.let { heard[t.uri] = it }
                }
            }
            fun songs(best: List<Map.Entry<String, HeardSong>>) = best.map { (key, s) ->
                known[key] ?: LibraryTrack(key, s.uri.ifEmpty { key }, s.title, s.artist, "", 0.0, s.url).also { heard[it.uri] = s }
            }
            val played = all.entries.filter { it.value.plays > 0 }
            return SmartLists(
                songs(played.sortedWith(compareByDescending<Map.Entry<String, HeardSong>> { it.value.plays }.thenByDescending { it.value.seconds }).take(25)),
                songs(played.filter { it.value.last > 0 }.sortedByDescending { it.value.last }.take(100)),
                library.tracks[LIKED].orEmpty().filter { it.addedAt.isNotEmpty() }.sortedByDescending { it.addedAt }.take(100), heard, all
            )
        }
    }
}

/** "Today", "Yesterday", "Dec 20", or with the year once that is over. */
internal fun lastWords(ms: Long, today: LocalDate = LocalDate.now()): String {
    if (ms <= 0) return ""
    val day = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return when {
        day == today -> "Today"
        day == today.minusDays(1) -> "Yesterday"
        else -> day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "MMM d" else "MMM yyyy", Locale.getDefault()))
    }
}

/** A row of the table with covers beside the songs: a song or an empty line, and which part of its album's cover is in it. */
@Immutable
internal class ArtRow(val key: String, val line: SongLine?, val first: SongLine, val part: Int, val parts: Int)

/**
 * Puts the cover of every album beside its songs. It takes three rows, or two for one or two songs, and so there may be an
 * empty line. With [gather], songs of an album come together where the first of them is.
 */
internal fun artRows(lines: List<SongLine>, gather: Boolean): List<ArtRow> {
    fun album(l: SongLine) = if (l.track.album.isBlank()) l.key else l.track.album + "\n" + l.track.mainArtist
    val groups = ArrayList<List<SongLine>>()
    if (gather) groups += lines.groupBy(::album).values
    else {
        var from = 0
        for (i in 1..lines.size) if (i == lines.size || album(lines[i]) != album(lines[from])) { if (from < i) groups += lines.subList(from, i); from = i }
    }
    val rows = ArrayList<ArtRow>(lines.size + groups.size)
    groups.forEach { g ->
        val parts = if (g.size < 3) 2 else 3
        for (i in 0 until maxOf(g.size, parts)) { val line = g.getOrNull(i); rows += ArtRow(line?.key ?: "${g[0].key} $i", line, g[0], i, parts) }
    }
    return rows
}

internal fun letter(s: String): String = sortName(s).firstOrNull()?.let { if (it.isLetter()) it.uppercase() else "#" } ?: "#"
