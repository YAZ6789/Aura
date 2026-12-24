package com.aura.foldmusic.rendering

import com.aura.foldmusic.models.GlowSettings
import com.aura.foldmusic.services.Sound

/**
 * How the edge lights look and where they are, read by their view on every frame. [sound] is written by whoever listens
 * to the music.
 */
class EdgeLightStateBox(val sound: Sound = Sound()) {
    /** Whether they shine at all; decided in LightPlan. */
    @Volatile var isLit: Boolean = true
        set(value) { if (field != value) { field = value; wake() } }
    @Volatile var targetColors: Array<FloatArray> = arrayOf(
        floatArrayOf(0.22f, 0.74f, 0.97f),
        floatArrayOf(0.51f, 0.55f, 0.97f),
        floatArrayOf(0.75f, 0.52f, 0.99f),
        floatArrayOf(0.96f, 0.45f, 0.71f)
    )
    @Volatile var intensity: Float = 0.85f
    @Volatile var thickness: Float = 0.36f
    /** 0 is Snappy, 1 is Smooth. */
    @Volatile var feel: Float = 0f
    @Volatile var speed: Float = 0.65f
    @Volatile var direction: Float = 1.0f
    @Volatile var style: Int = 0
    @Volatile var edgeMask: Int = 0
    @Volatile var audioReactive: Boolean = true
    /** The part of the music they follow: one of the numbers below. */
    @Volatile var follows: Int = BEAT
    @Volatile var cornerRadiusDp: Float = 0.0f
    @Volatile var isPlaying: Boolean = false
        set(value) { if (field != value) { field = value; wake() } }
    @Volatile var ecoModeActive: Boolean = false

    /** Something else has the user's attention: another app, or the notifications pulled over Aura. Then fewer frames do. */
    @Volatile var calm: Boolean = false

    /** Where the light is: nowhere, along the bottom, or all around. The view moves it from one to the other. */
    @Volatile var place: Int = FULL
        set(value) { if (field != value) { field = value; wake() } }

    /** Standing like a laptop, Aura draws the lights around the upper half itself and the full-screen layer rests. */
    @Volatile var isLaptop: Boolean = false
        set(value) { if (field != value) { field = value; wake() } }

    /** Views that rest while nothing is lit, and need to hear when the light moves again. */
    val watchers = java.util.concurrent.CopyOnWriteArraySet<() -> Unit>()

    /** Everything that can light a resting view again must pass through here, or it stays dark. */
    fun wake() = watchers.forEach { it() }

    /** Takes over the looks chosen in Settings. */
    fun dress(gs: GlowSettings) {
        intensity = gs.intensity.toFloat()
        thickness = gs.thickness.toFloat()
        feel = gs.feel.toFloat()
        speed = gs.speed.toFloat()
        direction = if (gs.reverseDirection) -1f else 1f
        style = gs.motionStyle.shaderIndex
        edgeMask = gs.edgeMask.maskIndex
        cornerRadiusDp = gs.unfoldedCornerRadius.toFloat()
        audioReactive = gs.audioReactive
        follows = gs.beatReactivityMode.ordinal
    }

    companion object {
        const val HIDDEN = 0
        const val BOTTOM = 1
        const val FULL = 2

        // In the order of BeatReactivityMode
        const val BEAT = 0
        const val BASS = 1
        const val VOICE = 2
    }
}
