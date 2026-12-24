package com.aura.foldmusic.models

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

/** Settings saved by an older Aura, with those that were merged since turned into the choice that does the same. */
internal fun JsonObject.upToDate(): JsonObject {
    fun was(key: String) = (this[key] as? JsonPrimitive)?.booleanOrNull
    val new = buildMap {
        if (was("audioReactive") == false) put("beatReactivityMode", "NOTHING")
        was("showAcrossAllApps")?.let { put("overOtherApps", if (!it) "OFF" else if (was("outsideBottomOnly") == false) "ALL" else "BOTTOM") }
        was("keepScreenOnInStage")?.let { put("alwaysOn", if (it) "INNER" else "OFF") }
    }
    return if (new.isEmpty()) this else JsonObject(this + new.mapValues { JsonPrimitive(it.value) })
}
