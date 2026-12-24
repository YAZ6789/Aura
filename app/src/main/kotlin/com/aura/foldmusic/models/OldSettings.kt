package com.aura.foldmusic.models

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** Settings saved by an older Aura, with those that were merged since turned into the choice that does the same. */
internal fun JsonObject.upToDate(): JsonObject {
    fun was(key: String) = (this[key] as? JsonPrimitive)?.booleanOrNull
    val new = buildMap {
        if (was("audioReactive") == false) put("beatReactivityMode", "NOTHING")
        was("showAcrossAllApps")?.let { put("overOtherApps", if (!it) "OFF" else if (was("outsideBottomOnly") == false) "ALL" else "BOTTOM") }
        if ((this@upToDate["openTo"] as? JsonPrimitive)?.contentOrNull == "COVERS") put("innerDefault", "COVERS")
        was("keepScreenOnInStage")?.let { put("alwaysOn", if (it) "INNER" else "OFF") }
    }
    return if (new.isEmpty()) this else JsonObject(this + new.mapValues { JsonPrimitive(it.value) })
}
