package com.aura.foldmusic.services

import android.content.Context
import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.models.upToDate
import com.aura.foldmusic.TroubleLog
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/** The settings as they are kept on this phone. */
internal class SavedSettings(context: Context) {
    private val prefs = context.getSharedPreferences("aura_fold_prefs_v1", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    fun save(settings: GlowSettings) {
        runCatching {
            prefs.edit().putString("glow_settings_v3", json.encodeToString(settings)).apply()
        }
    }

    /** Settings as text and back, also those an older Aura wrote. */
    fun write(settings: GlowSettings): JsonObject = json.encodeToJsonElement(settings).jsonObject
    fun read(from: JsonObject): GlowSettings = json.decodeFromJsonElement(from.upToDate())

    fun load(): GlowSettings {
        val raw = prefs.getString("glow_settings_v3", null) ?: return GlowSettings()
        return runCatching { read(json.parseToJsonElement(raw).jsonObject) }.getOrElse { e ->
            TroubleLog.note(e)
            prefs.edit().putString("glow_settings_unreadable", raw).apply() // kept: the next change writes over the other
            GlowSettings()
        }
    }
}
