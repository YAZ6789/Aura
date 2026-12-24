package com.aura.foldmusic.ui.screens.library

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.ImageBitmap
import com.aura.foldmusic.models.Track
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.services.LibraryCollection
import com.aura.foldmusic.services.LibraryTrack
import com.aura.foldmusic.services.SpotifyLibrary
import com.aura.foldmusic.services.SpotifyLibraryState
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
    val canLike: Boolean = false
)

/** Everything a tap in the library can do. */
internal interface LibraryActions {
    fun play(collection: String, track: String? = null, shuffle: Boolean = false) {}
    fun playQueued(id: String) {}
    fun play(found: LibraryTrack) {}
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

internal enum class LibraryLayout { LIST, GRID, FLOW }

internal enum class SongSort { ORDER, NAME, TIME, ARTIST, ALBUM, ADDED }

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

internal fun sortLines(lines: List<SongLine>, by: SongSort, descending: Boolean): List<SongLine> {
    val sorted = when (by) {
        SongSort.ORDER -> lines
        SongSort.NAME -> lines.map { sortName(it.track.title) to it }.sortedBy { it.first }.map { it.second }
        SongSort.TIME -> lines.sortedBy { it.track.duration }
        SongSort.ARTIST -> lines.map { Triple(sortName(it.track.artist), sortName(it.track.album), it) }.sortedWith(compareBy({ it.first }, { it.second })).map { it.third }
        SongSort.ALBUM -> lines.map { sortName(it.track.album) to it }.sortedBy { it.first }.map { it.second }
        SongSort.ADDED -> lines.sortedBy { it.track.addedAt }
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

internal fun libraryPage(key: String, library: SpotifyLibraryState, queue: List<Track>, queueTitle: String): LibraryPage {
    val note = library.notes[key]
    val loading = key in library.loading
    fun shelf(title: String, list: List<LibraryCollection>) =
        LibraryPage(key, title, collections = list, loading = loading || (library.isLoading && list.isEmpty()), note = note)
    return when {
        key == NOW -> LibraryPage(key, "Now Playing")
        key == QUEUE -> LibraryPage(key, queueTitle, songs = queueLines(queue))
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

internal fun letter(s: String): String = sortName(s).firstOrNull()?.let { if (it.isLetter()) it.uppercase() else "#" } ?: "#"
