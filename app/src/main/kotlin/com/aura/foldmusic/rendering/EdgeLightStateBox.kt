package com.aura.foldmusic.rendering

/**
 * Lock-free shared GPU state pushed directly from audio beat callbacks at full rate
 * so AGSL shaders render at 60fps (or 30fps Eco Mode) with zero Compose recomposition overhead.
 */
class EdgeLightStateBox {
    @Volatile var isEnabled: Boolean = true
    @Volatile var targetColors: Array<FloatArray> = arrayOf(
        floatArrayOf(0.22f, 0.74f, 0.97f),
        floatArrayOf(0.51f, 0.55f, 0.97f),
        floatArrayOf(0.75f, 0.52f, 0.99f),
        floatArrayOf(0.96f, 0.45f, 0.71f)
    )
    @Volatile var intensity: Float = 0.85f
    @Volatile var thickness: Float = 0.36f
    @Volatile var softness: Float = 0.55f
    @Volatile var speed: Float = 0.65f
    @Volatile var direction: Float = 1.0f
    @Volatile var style: Int = 0
    @Volatile var edgeMask: Int = 0
    @Volatile var audioReactive: Boolean = true
    @Volatile var audioEnergy: Float = 0.0f
    @Volatile var bassEnergy: Float = 0.0f
    @Volatile var midEnergy: Float = 0.0f
    @Volatile var trebleEnergy: Float = 0.0f
    @Volatile var beatPulse: Float = 0.0f
    @Volatile var beatPhase: Float = 0.0f
    @Volatile var spectrumBands: FloatArray = FloatArray(24) { 0.05f }
    @Volatile var cornerRadiusDp: Float = 0.0f
    @Volatile var isPlaying: Boolean = false
    @Volatile var onlyGlowWhilePlaying: Boolean = false
    @Volatile var ecoModeActive: Boolean = false

    /** Where the light is: nowhere, along the bottom, or all around. The view moves it from one to the other. */
    @Volatile var place: Int = FULL
        set(value) { field = value; watchers.forEach { it() } }

    /** Standing like a laptop, Aura draws the lights around the upper half itself and the full-screen layer rests. */
    @Volatile var isLaptop: Boolean = false
        set(value) { field = value; watchers.forEach { it() } }

    /** Views that rest while nothing is lit, and need to hear when the light moves again. */
    val watchers = java.util.concurrent.CopyOnWriteArraySet<() -> Unit>()

    companion object {
        const val HIDDEN = 0
        const val BOTTOM = 1
        const val FULL = 2
    }

    fun shouldGlow(): Boolean = isEnabled && (isPlaying || !onlyGlowWhilePlaying)
}
