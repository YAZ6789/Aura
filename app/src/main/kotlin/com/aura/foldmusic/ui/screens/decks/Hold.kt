package com.aura.foldmusic.ui.screens.decks

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import com.aura.foldmusic.models.SettingsCategory
import com.aura.foldmusic.services.AuraController

private const val HOLD_MS = 520L

/**
 * Holding a quiet part of a player opens its [page] of Settings. Keys, reels, records and lists take the finger for themselves the
 * moment it lands, so this only ever sees what nobody else wants.
 */
internal fun Modifier.holdForSettings(controller: AuraController, page: SettingsCategory) = pointerInput(controller, page) {
    awaitEachGesture {
        val first = awaitFirstDown()
        val still = try {
            withTimeout(HOLD_MS) {
                while (true) {
                    val event = awaitPointerEvent()
                    val c = event.changes.firstOrNull { it.id == first.id }
                    if (c == null || !c.pressed || c.isConsumed || event.changes.size > 1 || (c.position - first.position).getDistance() > viewConfiguration.touchSlop) break
                }
            }
            false
        } catch (_: PointerEventTimeoutCancellationException) { true }
        if (!still) return@awaitEachGesture
        controller.holdForSettings(page)
        // Lifting the finger mustn't press anything any more
        do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
    }
}

/** Keeps a finger that lands here from counting as a hold on the player itself. */
internal fun Modifier.ownsFinger() = pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
