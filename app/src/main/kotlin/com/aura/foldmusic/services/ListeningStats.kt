package com.aura.foldmusic.services

import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.models.MusicSourceKind
import com.aura.foldmusic.models.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** One song in a month, and how long it was really heard. */
@Serializable
data class HeardSong(
    val title: String, val artist: String, val seconds: Double = 0.0, val plays: Int = 0, val url: String? = null,
    /** When it was played last, in milliseconds; 0 for songs from before Aura kept that. */
    val last: Long = 0,
    /** Its address in Spotify, where that is known. */
    val uri: String = ""
) {
    companion object {
        /** The same for one song however a player writes its name. */
        fun key(title: String, artist: String) = "${LyricsService.normalizeTitle(title)}|${LyricsService.normalizeArtist(artist)}".lowercase()
    }
}

class HeardArtist(val name: String, val seconds: Double, val songs: Int, val best: HeardSong)

/** Everything heard in one month. [id] is "2026-12"; [days] holds seconds per day of the month. */
@Serializable
data class HeardMonth(val id: String, val songs: List<HeardSong> = emptyList(), val days: Map<Int, Double> = emptyMap()) {
    val seconds: Double get() = songs.sumOf { it.seconds }
    val isEmpty: Boolean get() = seconds < 60
    val name: String get() = title(id)
    val short: String get() = YearMonth.parse(id).month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())

    fun topSongs(n: Int = 10): List<HeardSong> = songs.filter { it.seconds >= 20 }.sortedByDescending { it.seconds }.take(n)

    fun topArtists(n: Int = 10): List<HeardArtist> = songs.filter { it.seconds >= 20 }.groupBy { LyricsService.normalizeArtist(it.artist) }
        .map { (name, all) -> HeardArtist(name, all.sumOf { it.seconds }, all.size, all.maxBy { it.seconds }) }.sortedByDescending { it.seconds }.take(n)

    companion object {
        fun title(id: String): String = YearMonth.parse(id).format(DateTimeFormatter.ofPattern("LLLL yyyy", Locale.getDefault()))

        /** "42" to "minutes", "17" to "hours": a number worth printing large, and its word. */
        fun big(seconds: Double): Pair<String, String> {
            val minutes = (seconds / 60).toInt()
            val hours = seconds / 3600
            return when {
                minutes < 60 -> "$minutes" to if (minutes == 1) "minute" else "minutes"
                hours < 10 -> ("%.1f".format(Locale.getDefault(), hours).removeSuffix("0").removeSuffix(".").removeSuffix(",")).let { it to if (it == "1") "hour" else "hours" }
                else -> "${hours.toInt()}" to "hours"
            }
        }

        fun words(seconds: Double): String {
            val m = (seconds / 60).toInt()
            return if (m < 1) "under a minute" else if (m < 60) "$m min" else if (m % 60 == 0) "${m / 60} h" else "${m / 60} h ${m % 60} min"
        }
    }
}

/** Counts what you listen to, month by month. It stays on this phone. */
class ListeningStats(private val dir: File, private val zone: () -> ZoneId = { ZoneId.systemDefault() }) {
    private class Tally(var song: HeardSong)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + TroubleLog.catcher)
    private val saving = Mutex()

    private var id = ""
    private val songs = LinkedHashMap<String, Tally>()
    private val days = HashMap<Int, Double>()
    private var unsaved = 0.0
    private var listenKey = ""
    private var listened = 0.0
    private var counted = false
    private var lastAt = 0.0
    private var day: LocalDate = LocalDate.MIN
    private var dayCheckedMs = 0L

    private val _month = MutableStateFlow(HeardMonth(YearMonth.now(zone()).toString()))
    /** This month so far, renewed about twice a minute while music plays. */
    val month: StateFlow<HeardMonth> = _month.asStateFlow()
    private val _ids = MutableStateFlow<List<String>>(emptyList())
    /** Months with something in them, newest first. */
    val ids: StateFlow<List<String>> = _ids.asStateFlow()

    init {
        open(YearMonth.now(zone()).toString())
        _ids.value = (dir.list().orEmpty().filter { NAME.matches(it) }.map { it.removeSuffix(".json") } + id).distinct().sortedDescending()
    }

    private fun file(month: String) = File(dir, "$month.json")

    private fun read(month: String): HeardMonth = runCatching { json.decodeFromString<HeardMonth>(file(month).readText()) }.getOrElse { TroubleLog.keepUnreadable(file(month), it); HeardMonth(month) }

    suspend fun load(month: String): HeardMonth = if (month == id) snapshot() else withContext(Dispatchers.IO) { read(month) }

    private fun open(month: String) {
        val m = read(month)
        id = month
        songs.clear()
        days.clear()
        m.songs.forEach { songs[HeardSong.key(it.title, it.artist)] = Tally(it) }
        days.putAll(m.days)
        _month.value = m
    }

    private fun snapshot() = HeardMonth(id, songs.values.map { it.song }, days.toMap())

    /** [seconds] more of [track] were heard; [at] is where in the song it is now. Called many times a second. */
    fun hear(track: Track, seconds: Double, at: Double, nowMs: Long = System.currentTimeMillis()) {
        if (seconds <= 0 || track.source !in MUSIC || track.artist.isBlank() || track.title.equals("Advertisement", true)) return
        if (nowMs - dayCheckedMs > 5_000 || nowMs < dayCheckedMs) {
            dayCheckedMs = nowMs
            day = Instant.ofEpochMilli(nowMs).atZone(zone()).toLocalDate()
            val month = YearMonth.from(day).toString()
            if (month != id) {
                save()
                open(month)
                _ids.value = (_ids.value + month).distinct().sortedDescending()
            }
        }
        val k = HeardSong.key(track.title, track.artist)
        if (k != listenKey || (at < 5 && lastAt > at + 20)) { listenKey = k; listened = 0.0; counted = false } // another song, or once more from the top
        lastAt = at
        listened += seconds
        val tally = songs.getOrPut(k) { Tally(HeardSong(track.title, track.artist)) }
        val play = !counted && listened >= if (track.duration > 5) minOf(30.0, track.duration / 2) else 30.0
        if (play) counted = true
        tally.song = tally.song.copy(
            seconds = tally.song.seconds + seconds, plays = tally.song.plays + if (play) 1 else 0, url = track.remoteArtworkUrl?.takeIf { it.startsWith("https://") } ?: tally.song.url,
            last = if (play) nowMs else tally.song.last, uri = track.uri.ifEmpty { tally.song.uri }
        )
        days.merge(day.dayOfMonth, seconds, Double::plus)
        unsaved += seconds
        if (unsaved >= 25) save()
    }

    /** Also called when the music stops, so nothing heard is lost. */
    fun save() {
        if (unsaved <= 0) return
        unsaved = 0.0
        val m = snapshot()
        _month.value = m
        scope.launch { write(m) }
    }

    private suspend fun write(m: HeardMonth) = withContext(Dispatchers.IO) {
        saving.withLock {
            runCatching {
                dir.mkdirs()
                val next = File(dir, "${m.id}.new")
                next.writeText(json.encodeToString(m))
                if (!next.renameTo(file(m.id))) { file(m.id).delete(); next.renameTo(file(m.id)) }
            }
        }
    }

    /** Every song of the months before this one, which don't change any more. */
    private var before: Map<String, HeardSong>? = null
    private var beforeId = ""

    /** Every song ever counted, all months together, by [HeardSong.key]. */
    suspend fun everything(): Map<String, HeardSong> {
        val now = snapshot()
        val older = before?.takeIf { beforeId == now.id }
            ?: _ids.value.filter { it != now.id }.map { load(it) }.let { all -> withContext(Dispatchers.Default) { sum(all) } }.also { before = it; beforeId = now.id }
        return withContext(Dispatchers.Default) { sum(listOf(now), older) }
    }

    private fun sum(months: List<HeardMonth>, to: Map<String, HeardSong> = emptyMap()): Map<String, HeardSong> {
        val all = HashMap(to)
        months.forEach { m ->
            m.songs.forEach { s ->
                all.merge(HeardSong.key(s.title, s.artist), s) { a, b ->
                    val newer = if (b.last > a.last) b else a
                    newer.copy(seconds = a.seconds + b.seconds, plays = a.plays + b.plays, url = newer.url ?: a.url ?: b.url, uri = newer.uri.ifEmpty { a.uri.ifEmpty { b.uri } })
                }
            }
        }
        return all
    }

    internal suspend fun everyMonth(): List<HeardMonth> = _ids.value.map { load(it) }.filter { it.songs.isNotEmpty() }

    /** Takes the months of a backup. Where a month is on this phone too, the one with more music in it stays. */
    internal suspend fun restore(months: List<HeardMonth>) {
        for (m in months) {
            if (!NAME.matches("${m.id}.json") || m.seconds <= load(m.id).seconds) continue
            write(m)
            before = null
            if (m.id == id) { unsaved = 0.0; open(id) }
            _ids.value = (_ids.value + m.id).distinct().sortedDescending()
        }
    }

    fun forget() {
        dir.listFiles()?.filter { NAME.matches(it.name) }?.forEach { it.delete() }
        unsaved = 0.0
        before = null
        open(id)
        _ids.value = listOf(id)
    }

    private companion object {
        val NAME = Regex("""\d{4}-\d{2}\.json""")
        val MUSIC = setOf(MusicSourceKind.SPOTIFY, MusicSourceKind.APPLE_MUSIC, MusicSourceKind.YOUTUBE_MUSIC, MusicSourceKind.SAMSUNG_MUSIC, MusicSourceKind.LOCAL_FILES)
    }
}
