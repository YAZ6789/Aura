package com.aura.foldmusic.services

import com.aura.foldmusic.TroubleLog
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
import java.util.UUID

/** One line of the pen on the label. [points] are x, y, x, y… measured in widths of the cassette. */
@Serializable
data class InkLine(val color: Int, val points: List<Float>)

/** A tape the user made. [shell] is the id of a cassette design. */
@Serializable
data class Mixtape(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val ink: List<InkLine> = emptyList(),
    val shell: String = "chrome",
    val songs: List<LibraryTrack> = emptyList(),
    val madeAt: Long = 0L
) {
    val uri: String get() = PREFIX + id
    val seconds: Double get() = songs.sumOf { it.duration }

    /** Side A holds the first half of the music, side B the rest. */
    val sides: Pair<List<LibraryTrack>, List<LibraryTrack>>
        get() {
            var sum = 0.0
            val half = seconds / 2
            val a = songs.takeWhile { t -> (sum < half).also { sum += t.duration } }
            return a to songs.drop(a.size)
        }

    fun has(title: String, artist: String) = songs.any { it.title.equals(title, true) && (artist.isBlank() || it.mainArtist.isBlank() || artist.contains(it.mainArtist, true)) }

    companion object {
        const val PREFIX = "aura:mixtape:"
        /** Spotify takes a list of at most this many songs. */
        const val MAX = 100
    }
}

/** The tapes you made, kept in one small file on this phone. */
class Mixtapes(private val file: File) {
    @Serializable
    private data class Box(val tapes: List<Mixtape> = emptyList())

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + TroubleLog.catcher)
    private val saving = Mutex()
    private val _all = MutableStateFlow(runCatching { json.decodeFromString<Box>(file.readText()).tapes }.getOrElse { TroubleLog.keepUnreadable(file, it); emptyList() })
    /** Newest first. */
    val all: StateFlow<List<Mixtape>> = _all.asStateFlow()

    fun of(id: String?): Mixtape? = _all.value.firstOrNull { it.id == id }

    fun new(): Mixtape = Mixtape(name = generateSequence(1) { it + 1 }.map { "Mixtape $it" }.first { n -> _all.value.none { it.name == n } }, madeAt = System.currentTimeMillis())

    fun put(tape: Mixtape) {
        _all.value = if (of(tape.id) != null) _all.value.map { if (it.id == tape.id) tape else it } else listOf(tape) + _all.value
        save()
    }

    fun delete(id: String) {
        _all.value = _all.value.filterNot { it.id == id }
        save()
    }

    /** Adds the tapes of a backup that aren't here. */
    internal fun restore(tapes: List<Mixtape>) {
        _all.value = (_all.value + tapes.filter { of(it.id) == null }.distinctBy { it.id }).sortedByDescending { it.madeAt }
        save()
    }

    private fun save() {
        scope.launch {
            withContext(Dispatchers.IO) {
                saving.withLock {
                    runCatching {
                        file.parentFile?.mkdirs()
                        val next = File(file.path + ".new")
                        next.writeText(json.encodeToString(Box(_all.value))) // always the latest, however many saves are waiting
                        if (!next.renameTo(file)) { file.delete(); next.renameTo(file) }
                    }
                }
            }
        }
    }
}
