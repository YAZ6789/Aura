package com.aura.foldmusic.services

import android.content.Context
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition.PRIMITIVE_CLICK
import android.os.VibrationEffect.Composition.PRIMITIVE_LOW_TICK
import android.os.VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
import android.os.VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
import android.os.VibrationEffect.Composition.PRIMITIVE_THUD
import android.os.VibrationEffect.Composition.PRIMITIVE_TICK
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View

/**
 * Everything you feel in Aura.
 *
 * Each effect is one short, exact pulse or a tiny sequence of them, and only one thing drives the motor
 * at a time. (Before, a system buzz and a custom buzz played on top of each other, which felt mushy.)
 *
 * Three ways to play each effect, best first, because phones differ in what their motor driver accepts:
 * shaped primitives, the phone maker's own tuned click, then a plain timed pulse.
 */
class AuraHaptics(context: Context) {

    /** 0..1, from the Haptic strength setting. */
    @Volatile var strength: Float = 1f

    private val vibrator: Vibrator? = runCatching {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    }.getOrNull()?.takeIf { it.hasVibrator() }

    private val touch = VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_TOUCH).build()
    private val media = VibrationAttributes.Builder().setUsage(VibrationAttributes.USAGE_MEDIA).build()

    /** One pulse: which primitive, how hard, how long after the previous one, and the same thing as a plain pulse. */
    private class Beat(val primitive: Int, val scale: Float, val gapMs: Int = 0, val ms: Int, val amp: Int)

    private val supported = HashMap<Int, Boolean>()
    private fun supports(p: Int) = supported.getOrPut(p) { vibrator?.areAllPrimitivesSupported(p) == true }

    private var lastTick = 0L

    // ---- Wheel, knobs and sliders -----------------------------------------------------------------------------------

    /**
     * One notch of the iPod wheel. [speed] is 0 (slow, deliberate) to 1 (spinning fast): slow notches are
     * crisp and separate, fast ones get lighter so they blur into a purr instead of a rattle.
     */
    fun clickWheelTick(enabled: Boolean = true, view: View? = null, speed: Float = 0f) {
        if (!enabled || !spaced(18)) return
        val s = 1f - 0.45f * speed.coerceIn(0f, 1f)
        play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_TICK, 0.95f * s, ms = 8, amp = (170 * s).toInt()))
    }

    /** A groove or a reel tooth passing under your finger. */
    fun vinylScratchTick(enabled: Boolean = true, view: View? = null) {
        if (!enabled || !spaced(16)) return
        play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_LOW_TICK, 0.75f, ms = 9, amp = 110))
    }

    /** A slider or knob crossing a mark. */
    fun faderDetent(enabled: Boolean = true, view: View? = null) {
        if (!enabled || !spaced(22)) return
        play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_TICK, 0.70f, ms = 8, amp = 130))
    }

    /** The end of a list or a slider: soft, no snap. */
    fun menuBoundaryBump(enabled: Boolean = true, view: View? = null) {
        if (!enabled || !spaced(140)) return
        play(VibrationEffect.EFFECT_CLICK, Beat(PRIMITIVE_THUD, 0.55f, ms = 22, amp = 150))
    }

    // ---- Buttons: a press and a release, like a real switch ----------------------------------------------------------

    /** Finger goes down on a physical button. Pair with [buttonReleaseTick] when it lifts. */
    fun mechanicalClick(enabled: Boolean = true, view: View? = null) {
        if (enabled) play(VibrationEffect.EFFECT_CLICK, Beat(PRIMITIVE_CLICK, 0.90f, ms = 14, amp = 225))
    }

    /** The lighter click as a button springs back up. */
    fun buttonReleaseTick(enabled: Boolean = true, view: View? = null) {
        if (enabled) play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_TICK, 0.50f, ms = 7, amp = 95))
    }

    /** Light tap for on-screen buttons, rows and chips. */
    fun tap(enabled: Boolean = true) {
        if (enabled) play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_CLICK, 0.45f, ms = 9, amp = 130))
    }

    /** A switch turning on (tick then click) or off (click then tick). */
    fun toggle(on: Boolean, enabled: Boolean = true) {
        if (!enabled) return
        val soft = Beat(PRIMITIVE_TICK, 0.45f, gapMs = if (on) 0 else 38, ms = 7, amp = 90)
        val firm = Beat(PRIMITIVE_CLICK, 0.80f, gapMs = if (on) 38 else 0, ms = 13, amp = 205)
        if (on) play(VibrationEffect.EFFECT_CLICK, soft, firm) else play(VibrationEffect.EFFECT_TICK, firm, soft)
    }

    /** Holding something until it gives way. */
    fun settingsLongPress(enabled: Boolean = true, view: View? = null) {
        if (enabled) play(
            VibrationEffect.EFFECT_HEAVY_CLICK,
            Beat(PRIMITIVE_QUICK_RISE, 0.55f, ms = 40, amp = 80), Beat(PRIMITIVE_CLICK, 1f, 8, ms = 16, amp = 255)
        )
    }

    /** Something was saved or connected: two rising notes. */
    fun success(enabled: Boolean = true) {
        if (enabled) play(
            VibrationEffect.EFFECT_DOUBLE_CLICK,
            Beat(PRIMITIVE_TICK, 0.7f, ms = 10, amp = 140), Beat(PRIMITIVE_CLICK, 1f, 90, ms = 15, amp = 240)
        )
    }

    /** That did not work: two dull knocks. */
    fun refuse(enabled: Boolean = true) {
        if (enabled) play(
            VibrationEffect.EFFECT_DOUBLE_CLICK,
            Beat(PRIMITIVE_THUD, 0.6f, ms = 24, amp = 170), Beat(PRIMITIVE_THUD, 0.6f, 70, ms = 24, amp = 170)
        )
    }

    // ---- iPod games: [firm] is a notch stronger, for Brick --------------------------------------------------------------------------------------------------

    private var strongUntil = 0L

    /** The motor plays one thing at a time, so a small notch must not cut off a hit that is still being felt. */
    private fun hold(ms: Long) { strongUntil = SystemClock.uptimeMillis() + ms }
    private fun free() = SystemClock.uptimeMillis() >= strongUntil

    /** Your finger moved the paddle or the block by one notch. */
    fun gameMove(enabled: Boolean = true, firm: Boolean = false) {
        if (!enabled || !free() || !spaced(20)) return
        // A click instead of a tick: on many phones a tick always has the same strength, however hard it is asked for
        if (firm) return play(VibrationEffect.EFFECT_CLICK, Beat(PRIMITIVE_CLICK, 0.62f, ms = 11, amp = 190))
        play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_TICK, 0.62f, ms = 8, amp = 125))
    }

    /** It can't go further that way. */
    fun gameEdge(enabled: Boolean = true) {
        if (!enabled || !free() || !spaced(140)) return
        play(VibrationEffect.EFFECT_CLICK, Beat(PRIMITIVE_THUD, 0.55f, ms = 22, amp = 150))
    }

    /** Something small happened: the ball touched a wall, the snake turned. */
    fun gameTick(enabled: Boolean = true, firm: Boolean = false) {
        if (!enabled || !free()) return
        hold(24)
        if (firm) return play(VibrationEffect.EFFECT_CLICK, Beat(PRIMITIVE_CLICK, 0.50f, ms = 10, amp = 165))
        play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_LOW_TICK, 0.90f, ms = 9, amp = 140))
    }

    /** The ball bounces off your paddle: one clean knock, a little lighter in Brick, where the wheel under your finger counts as well. */
    fun gameBounce(enabled: Boolean = true, firm: Boolean = false) {
        if (!enabled) return
        hold(if (firm) 30 else 55)
        if (firm) return play(VibrationEffect.EFFECT_HEAVY_CLICK, Beat(PRIMITIVE_CLICK, 0.85f, ms = 14, amp = 220))
        play(VibrationEffect.EFFECT_HEAVY_CLICK, Beat(PRIMITIVE_CLICK, 1f, ms = 16, amp = 255))
    }

    /** A brick breaks, a block lands, a bite. */
    fun gameHit(enabled: Boolean = true, firm: Boolean = false) {
        if (!enabled) return
        hold(if (firm) 28 else 40)
        if (firm) return play(VibrationEffect.EFFECT_HEAVY_CLICK, Beat(PRIMITIVE_CLICK, 0.92f, ms = 15, amp = 235))
        play(VibrationEffect.EFFECT_CLICK, Beat(PRIMITIVE_CLICK, 0.70f, ms = 12, amp = 190))
    }

    fun gameGood(enabled: Boolean = true) { if (enabled) { hold(150); success() } }
    fun gameBad(enabled: Boolean = true) { if (enabled) { hold(170); refuse() } }

    // ---- Record player ----------------------------------------------------------------------------------------------

    /** Stylus touches vinyl: a small click, then the weight of the arm settling. */
    fun needleDrop(enabled: Boolean = true, view: View? = null) {
        if (enabled) play(
            VibrationEffect.EFFECT_CLICK,
            Beat(PRIMITIVE_CLICK, 0.65f, ms = 10, amp = 180), Beat(PRIMITIVE_THUD, 0.45f, 26, ms = 26, amp = 95),
            Beat(PRIMITIVE_LOW_TICK, 0.35f, 60, ms = 8, amp = 55)
        )
    }

    // ---- Cassette ---------------------------------------------------------------------------------------------------

    /** A piano key pushed down until it latches: travel, then the latch. */
    fun heavyDeckKey(enabled: Boolean = true, view: View? = null) {
        if (enabled) play(
            VibrationEffect.EFFECT_HEAVY_CLICK,
            Beat(PRIMITIVE_LOW_TICK, 0.6f, ms = 10, amp = 90), Beat(PRIMITIVE_CLICK, 1f, 22, ms = 17, amp = 255),
            Beat(PRIMITIVE_THUD, 0.50f, 6, ms = 26, amp = 120)
        )
    }

    /** The other key popping up when a new one is pressed. */
    fun keyPop(enabled: Boolean = true) {
        if (enabled) play(
            VibrationEffect.EFFECT_CLICK,
            Beat(PRIMITIVE_CLICK, 0.75f, ms = 11, amp = 190), Beat(PRIMITIVE_TICK, 0.4f, 28, ms = 7, amp = 80)
        )
    }

    /** Door opens, tape turns over, door shuts. About 0.4 seconds; start it with the flip animation. */
    fun tapeFlipLatch(enabled: Boolean = true, view: View? = null) {
        if (enabled) play(
            VibrationEffect.EFFECT_DOUBLE_CLICK,
            Beat(PRIMITIVE_CLICK, 0.7f, ms = 11, amp = 180), Beat(PRIMITIVE_LOW_TICK, 0.4f, 90, ms = 8, amp = 60),
            Beat(PRIMITIVE_LOW_TICK, 0.5f, 80, ms = 8, amp = 75), Beat(PRIMITIVE_CLICK, 1f, 110, ms = 16, amp = 250),
            Beat(PRIMITIVE_THUD, 0.55f, 4, ms = 26, amp = 120)
        )
    }

    // ---- Moving between things --------------------------------------------------------------------------------------

    /** A new device slides into place and stops. */
    fun deckSwitchThump(enabled: Boolean = true, view: View? = null) {
        if (enabled) play(
            VibrationEffect.EFFECT_CLICK,
            Beat(PRIMITIVE_CLICK, 0.60f, ms = 11, amp = 170), Beat(PRIMITIVE_THUD, 0.60f, 10, ms = 28, amp = 130)
        )
    }

    /** Next or previous song from a swipe. */
    fun skip(enabled: Boolean = true) {
        if (enabled) play(
            VibrationEffect.EFFECT_CLICK,
            Beat(PRIMITIVE_QUICK_FALL, 0.45f, ms = 24, amp = 70), Beat(PRIMITIVE_CLICK, 0.75f, 10, ms = 12, amp = 200)
        )
    }

    /** A kick drum, when "Feel the beat" is on. Uses the media channel, so it follows media vibration. */
    fun beatKickTick(enabled: Boolean = true, energy: Float = 0.6f) {
        if (!enabled) return
        val e = energy.coerceIn(0.25f, 1f)
        play(VibrationEffect.EFFECT_TICK, Beat(PRIMITIVE_THUD, 0.45f * e, ms = 20, amp = (130 * e).toInt()), attributes = media)
    }

    // ---- Opening animation ------------------------------------------------------------------------------------------

    /**
     * Plays under the opening animation: the record lands, a swell builds as the waves open, and a last
     * click lands as the logo locks. Lands at 0 ms, waves at 250, 370, 490 ms, lock at 760 ms.
     */
    fun opening(enabled: Boolean = true) {
        if (enabled) play(
            VibrationEffect.EFFECT_HEAVY_CLICK,
            Beat(PRIMITIVE_THUD, 0.75f, ms = 34, amp = 190),
            Beat(PRIMITIVE_TICK, 0.45f, 200, ms = 9, amp = 95),
            Beat(PRIMITIVE_TICK, 0.65f, 105, ms = 9, amp = 135),
            Beat(PRIMITIVE_TICK, 0.90f, 105, ms = 10, amp = 180),
            Beat(PRIMITIVE_QUICK_RISE, 0.60f, 60, ms = 60, amp = 90),
            Beat(PRIMITIVE_CLICK, 1f, 20, ms = 18, amp = 255)
        )
    }

    // ---- Player -----------------------------------------------------------------------------------------------------

    private fun spaced(ms: Long): Boolean {
        val now = SystemClock.uptimeMillis()
        if (now - lastTick < ms) return false
        lastTick = now
        return true
    }

    private fun play(predefined: Int, vararg beats: Beat, attributes: VibrationAttributes = touch) {
        val v = vibrator ?: return
        val k = strength.coerceIn(0.1f, 1f)
        runCatching {
            val effect = when {
                beats.all { supports(it.primitive) } -> VibrationEffect.startComposition().apply {
                    beats.forEach { addPrimitive(it.primitive, (it.scale * k).coerceIn(0.05f, 1f), it.gapMs) }
                }.compose()
                // One clean pulse: the maker's own click is better tuned than anything we can time by hand
                beats.size == 1 && k > 0.7f && v.areAllEffectsSupported(predefined) == Vibrator.VIBRATION_EFFECT_SUPPORT_YES ->
                    VibrationEffect.createPredefined(predefined)
                v.hasAmplitudeControl() -> {
                    val times = LongArray(beats.size * 2)
                    val amps = IntArray(beats.size * 2)
                    beats.forEachIndexed { i, b ->
                        times[i * 2] = b.gapMs.toLong()
                        times[i * 2 + 1] = b.ms.toLong()
                        amps[i * 2 + 1] = (b.amp * (0.35f + 0.65f * k)).toInt().coerceIn(1, 255)
                    }
                    VibrationEffect.createWaveform(times, amps, -1)
                }
                else -> VibrationEffect.createPredefined(predefined)
            }
            v.vibrate(effect, attributes)
        }
    }
}
