package com.aura.foldmusic.services

import com.aura.foldmusic.models.CoverDeckStyle
import com.aura.foldmusic.models.OverApps
import com.aura.foldmusic.rendering.EdgeLightStateBox

/** Why the edge lights are dark, in the words Settings shows. */
enum class Dark(private val words: String) {
    SWITCHED_OFF("Off"),
    CLOSED("Off right now: the phone is closed"),
    ASLEEP("Off right now: put to sleep from the notification"),
    SCREEN_OFF("Off right now: the screen is off"),
    LOW_BATTERY("Off right now: battery at %d% or less"),
    PAUSED("Off right now: the music is paused"),
    COVERS("Resting while your covers are on the screen"),
    NIGHT_CLOCK("Resting while the night clock is on");

    fun words(batteryLevel: Int) = words.replace("%d", "$batteryLevel")
}

/**
 * What the edge lights do right now. Whoever draws them, listens to the music for them or writes about them goes by this,
 * so there is only one answer to whether they shine.
 */
data class LightPlan(
    /** Nowhere, along the bottom, or all around: one of [EdgeLightStateBox]'s places. */
    val place: Int = EdgeLightStateBox.HIDDEN,
    /** Null while they shine. */
    val dark: Dark? = Dark.CLOSED,
    /** The layer over other apps is up. Inside Aura it is put away and Aura draws its own light. */
    val overApps: Boolean = false,
    /** Nothing but opening the phone or playing music is missing for that layer, so the service behind it stays ready. */
    val ready: Boolean = false,
    /** They shine on the mini player of the outer screen, with the looks chosen for it. */
    val onMini: Boolean = false
) {
    /** False makes a light fade out where it is. Over the covers it leaves its place instead. */
    val isLit get() = dark == null || dark == Dark.COVERS || dark == Dark.NIGHT_CLOCK

    companion object {
        /**
         * [watched] is false as soon as something comes over Aura while it is still in front: the notifications, or the
         * home screen on its way in. From then on the layer over all apps draws the light, or it would shrink away
         * together with Aura and only then start over around the whole screen.
         */
        fun of(s: AuraUiState, inFront: Boolean, halfFolded: Boolean, watched: Boolean = true): LightPlan {
            val gs = s.glowSettings
            val outside = gs.overOtherApps != OverApps.OFF && s.canDrawOverlays
            val covers = s.showShelf && !halfFolded
            val inside = inFront || !outside
            // The mini player has a light of its own, whatever is chosen for the inner screen
            val onMini = inFront && !s.isCurrentlyUnfolded && gs.coverDeckStyle == CoverDeckStyle.MINI && gs.miniLights
            val dark = when {
                !gs.isEnabled && !onMini -> Dark.SWITCHED_OFF
                s.isAppMinimized -> Dark.ASLEEP
                s.lightsRestingForBattery -> Dark.LOW_BATTERY
                !s.isCurrentlyUnfolded && !onMini -> Dark.CLOSED // nowhere else on the outer screen
                s.isScreenOff -> Dark.SCREEN_OFF
                gs.onlyGlowWhilePlaying && !s.isPlaying -> Dark.PAUSED
                inside && s.nightClock -> Dark.NIGHT_CLOCK
                inside && covers -> Dark.COVERS
                else -> null
            }
            return LightPlan(
                place = when {
                    inside -> if (covers || s.nightClock) EdgeLightStateBox.HIDDEN else EdgeLightStateBox.FULL
                    gs.overOtherApps == OverApps.BOTTOM -> EdgeLightStateBox.BOTTOM
                    else -> EdgeLightStateBox.FULL
                },
                dark = dark,
                overApps = outside && dark == null && !onMini && (!inFront || (!watched && !halfFolded)),
                ready = outside && gs.isEnabled && !s.isAppMinimized && !s.lightsRestingForBattery,
                onMini = onMini
            )
        }
    }
}
