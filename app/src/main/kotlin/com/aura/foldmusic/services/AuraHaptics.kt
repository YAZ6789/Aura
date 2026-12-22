package com.aura.foldmusic.services

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * High-definition, unmistakable tactile haptics engine tuned for the Samsung Galaxy Z Fold 8
 * X-axis linear motor. Combines full-strength VibrationEffect.Composition primitives with
 * VibrationAttributes.USAGE_TOUCH + native View.performHapticFeedback(FLAG_IGNORE_VIEW_SETTING)
 * so every click wheel tick, vinyl groove, cassette key, and slide transition feels genuinely physical.
 */
class AuraHaptics(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        mgr?.defaultVibrator
    }.getOrNull()

    private val touchAttributes: VibrationAttributes = VibrationAttributes.Builder()
        .setUsage(VibrationAttributes.USAGE_TOUCH)
        .build()

    @Suppress("DEPRECATION")
    private fun performViewHaptic(view: View?, constant: Int) {
        view?.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING)
    }

    /** Crisp unmistakable iPod Click Wheel notch tick */
    fun clickWheelTick(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.CLOCK_TICK)
        vibrateCompositionOrOneShot(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
            scale = 1.0f,
            fallbackMs = 12L,
            fallbackAmp = 210
        )
    }

    /** Tactile groove tick while scratching/spinning the vinyl platter or winding cassette reels */
    fun vinylScratchTick(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.CLOCK_TICK)
        vibrateCompositionOrOneShot(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            scale = 0.92f,
            fallbackMs = 11L,
            fallbackAmp = 185
        )
    }

    /** Subtle soft click when releasing a physical button */
    fun buttonReleaseTick(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.CLOCK_TICK)
        vibrateCompositionOrOneShot(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
            scale = 0.65f,
            fallbackMs = 8L,
            fallbackAmp = 130
        )
    }

    /** Tactile bump when hitting the top or bottom end-stop of an iPod menu list */
    fun menuBoundaryBump(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.REJECT)
        vibrateCompositionOrOneShot(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_THUD,
            scale = 0.85f,
            fallbackMs = 16L,
            fallbackAmp = 200
        )
    }

    /** Weighted mechanical needle drop / tonearm lift onto the vinyl record */
    fun needleDrop(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.CONFIRM)
        val v = vibrator ?: return
        runCatching {
            if (v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_THUD,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                val fx = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.85f, 28)
                    .compose()
                v.vibrate(fx, touchAttributes)
            } else {
                v.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 22, 24, 14), intArrayOf(0, 230, 0, 180), -1),
                    touchAttributes
                )
            }
        }
    }

    /** Crisp mechanical click for iPod buttons, color switches, RPM toggles & transport controls */
    fun mechanicalClick(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.KEYBOARD_TAP)
        vibrateCompositionOrOneShot(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_CLICK,
            scale = 1.0f,
            fallbackMs = 18L,
            fallbackAmp = 235
        )
    }

    /** Rising tactile confirmation pulse when holding down Center Button to open Settings */
    fun settingsLongPress(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.LONG_PRESS)
        val v = vibrator ?: return
        runCatching {
            if (v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                val fx = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.90f, 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 12)
                    .compose()
                v.vibrate(fx, touchAttributes)
            } else {
                v.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 18, 22, 24), intArrayOf(0, 180, 0, 255), -1),
                    touchAttributes
                )
            }
        }
    }

    /** Two-stage chunky spring-latch clunk for physical Cassette deck piano keys & Technics START/STOP */
    fun heavyDeckKey(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.LONG_PRESS)
        val v = vibrator ?: return
        runCatching {
            if (v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_THUD,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                val fx = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 20)
                    .compose()
                v.vibrate(fx, touchAttributes)
            } else {
                v.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 24, 16, 18), intArrayOf(0, 240, 0, 255), -1),
                    touchAttributes
                )
            }
        }
    }

    /** Mechanical cassette eject & Side A <-> Side B 3D flip latch */
    fun tapeFlipLatch(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.CONFIRM)
        val v = vibrator ?: return
        runCatching {
            if (v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_THUD
                )
            ) {
                val fx = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.95f, 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 52)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 44)
                    .compose()
                v.vibrate(fx, touchAttributes)
            } else {
                v.vibrate(
                    VibrationEffect.createWaveform(longArrayOf(0, 16, 46, 26, 36, 18), intArrayOf(0, 210, 0, 240, 0, 255), -1),
                    touchAttributes
                )
            }
        }
    }

    /** Tactile detent when sliding a pitch fader or dragging the bottom device switcher */
    fun faderDetent(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.CLOCK_TICK)
        vibrateCompositionOrOneShot(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
            scale = 0.95f,
            fallbackMs = 13L,
            fallbackAmp = 200
        )
    }

    /** Magnetic lock-in thump when snapping to Vinyl / iPod / Cassette during bottom slide */
    fun deckSwitchThump(enabled: Boolean = true, view: View? = null) {
        if (!enabled) return
        performViewHaptic(view, HapticFeedbackConstants.CONFIRM)
        val v = vibrator ?: return
        runCatching {
            if (v.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_THUD,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
            ) {
                val fx = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.95f, 0)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.90f, 16)
                    .compose()
                v.vibrate(fx, touchAttributes)
            } else {
                v.vibrate(VibrationEffect.createOneShot(24L, 230), touchAttributes)
            }
        }
    }

    fun beatKickTick(enabled: Boolean = true) {
        if (!enabled) return
        vibrateCompositionOrOneShot(
            primitiveId = VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
            scale = 0.65f,
            fallbackMs = 10L,
            fallbackAmp = 120
        )
    }

    private fun vibrateCompositionOrOneShot(
        primitiveId: Int,
        scale: Float,
        fallbackMs: Long,
        fallbackAmp: Int
    ) {
        val v = vibrator ?: return
        runCatching {
            if (v.areAllPrimitivesSupported(primitiveId)) {
                val fx = VibrationEffect.startComposition()
                    .addPrimitive(primitiveId, scale)
                    .compose()
                v.vibrate(fx, touchAttributes)
            } else {
                v.vibrate(VibrationEffect.createOneShot(fallbackMs, fallbackAmp), touchAttributes)
            }
        }
    }
}
