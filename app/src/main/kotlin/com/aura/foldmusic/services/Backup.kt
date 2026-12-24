package com.aura.foldmusic.services

import android.content.Context
import android.net.Uri
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.StageBackgroundMode
import com.aura.foldmusic.ui.screens.decks.IpodGames
import com.aura.foldmusic.versionOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** All that can't be fetched again, as it stands in a backup file. */
@Serializable
private class Kept(
    /** The version of Aura that wrote it. Also how a backup is told from any other file. */
    val aura: String,
    val settings: JsonObject,
    val mixtapes: List<Mixtape> = emptyList(),
    val listening: List<HeardMonth> = emptyList(),
    val lyricOffsets: Map<String, Float> = emptyMap(),
    val lyrics: Map<String, String> = emptyMap(),
    val scores: Map<String, Int> = emptyMap(),
    val clientId: String = ""
)

/**
 * What you chose and made in Aura, in one file that you keep where you like. Needed before Aura is signed with another
 * key: Android then only installs it after the old one, and all it kept, is gone.
 */
internal class Backup(
    private val context: Context,
    private val saved: SavedSettings,
    private val mixtapes: Mixtapes,
    private val stats: ListeningStats,
    private val vault: OfflineAuraVault,
    private val spotify: SpotifyLibrary
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val offsets get() = context.getSharedPreferences(LYRIC_OFFSETS, Context.MODE_PRIVATE)
    private val scores get() = context.getSharedPreferences(IpodGames.SCORES, Context.MODE_PRIVATE)

    /** Writes the file, and says how that went. */
    suspend fun save(to: Uri, settings: GlowSettings): String = try {
        val all = Kept(
            versionOf(context), saved.write(settings), mixtapes.all.value, stats.everyMonth(),
            offsets.all.mapNotNull { (k, v) -> (v as? Float)?.let { k to it } }.toMap(), vault.ownLyrics(),
            scores.all.mapNotNull { (k, v) -> (v as? Int)?.let { k to it } }.toMap(), spotify.state.value.clientId
        )
        withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(to, "wt")!!.use { it.write(json.encodeToString(all).toByteArray()) } }
        "Backup saved"
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TroubleLog.note(e)
        "The backup couldn't be saved there. Try another folder."
    }

    /** Reads the file back. Settings are replaced through [use]; everything else is added to what is here. */
    suspend fun restore(from: Uri, use: (GlowSettings) -> Unit): String {
        val (all, settings) = try {
            withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(from)!!.use { it.readNBytes(MOST) }
                json.decodeFromString<Kept>(bytes.decodeToString()).let { it to saved.read(it.settings) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return "This isn't a backup from Aura."
        }
        use(settings.withoutLostPhoto())
        mixtapes.restore(all.mixtapes)
        stats.restore(all.listening)
        offsets.edit().apply { all.lyricOffsets.forEach { (k, v) -> putFloat(k, v) } }.apply()
        scores.edit().apply { all.scores.forEach { (k, v) -> if (v > scores.getInt(k, 0)) putInt(k, v) } }.apply()
        vault.restoreLyrics(all.lyrics)
        spotify.restoreClientId(all.clientId)
        return "Backup restored"
    }

    /** Android forgets who may see your own photo when an app is removed; it has to be picked again. */
    private fun GlowSettings.withoutLostPhoto(): GlowSettings {
        if (customWallpaperUri == null || context.contentResolver.persistedUriPermissions.any { it.uri.toString() == customWallpaperUri }) return this
        return copy(customWallpaperUri = null, backgroundMode = if (backgroundMode == StageBackgroundMode.CUSTOM_IMAGE) StageBackgroundMode.ALBUM_ART_MOTION else backgroundMode)
    }

    private companion object {
        /** Far more than a backup ever holds; whatever is larger is another file. */
        const val MOST = 32 * 1024 * 1024
    }
}
