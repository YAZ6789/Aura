package com.aura.foldmusic

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat

/**
 * Keeps Aura open when the phone is closed, instead of asking for a swipe on the outer screen.
 *
 * Android's "swipe up to continue" is skipped for an app that is keeping the screen on, so Aura does that for the
 * few seconds the phone takes to close. If the phone goes to sleep anyway, Aura wakes the outer screen once and may
 * show over the lock screen. Pressing the power button always locks the phone the normal way.
 */
class FoldContinuity(private val activity: Activity, private val onShut: () -> Unit = {}) {
    private val power = activity.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val handler = Handler(Looper.getMainLooper())
    private val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager

    @Suppress("DEPRECATION") // Still the only lock that keeps a screen on through closing the phone
    private val awake = power.newWakeLock(
        PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "Aura:closing"
    ).apply { setReferenceCounted(false) }

    private var enabled = false
    private var open = false
    /** Which way the hinge is going and how far it got; it has to come back 10 degrees to count as turning around. */
    private var shutting = false
    private var furthest = Float.NaN
    private var wasOpen = false
    private var closing = false
    private var lightsUp = false
    private var closingAt = -10_000L
    private var heldAt = -10_000L

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Closing the phone put the screen out: bring it back, once. Anything else is the user's own doing.
            if (enabled && closing && SystemClock.elapsedRealtime() - closingAt < 2_500L) {
                closing = false
                hold() // the screen may still be turned on by Android itself, until this settles
            } else activity.setShowWhenLocked(false)
        }
    }

    private val settle = Runnable { stand(false) }

    fun create() {
        ContextCompat.registerReceiver(activity, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    fun destroy() {
        runCatching { activity.unregisterReceiver(screenOff) }
        handler.removeCallbacks(settle)
        release()
    }

    /** Called whenever the phone is opened or closed, and when the setting changes. */
    fun update(unfolded: Boolean, on: Boolean) {
        val justClosed = enabled && on && open && !unfolded
        enabled = on
        open = unfolded
        when {
            !on -> { stand(false); activity.setShowWhenLocked(false) }
            // The phone lights the inner screen by itself. Waking it as well is what made it blink.
            unfolded -> { stand(false); activity.setShowWhenLocked(true) }
            justClosed -> {
                stand(true)
                closingAt = SystemClock.elapsedRealtime()
                hold()
                // Within the short time after closing no PIN is needed, so the lock can simply be put aside
                if (keyguard.isKeyguardLocked && !keyguard.isDeviceLocked) keyguard.requestDismissKeyguard(activity, null)
            }
        }
    }

    fun hinge(angle: Float) {
        if (angle > 60f) wasOpen = true
        else if (angle < 14f && wasOpen) { wasOpen = false; onShut() }
        when {
            furthest.isNaN() -> furthest = angle
            shutting -> if (angle < furthest) furthest = angle else if (angle > furthest + 10f) { shutting = false; furthest = angle }
            else -> if (angle > furthest) furthest = angle else if (angle < furthest - 10f) { shutting = true; furthest = angle }
        }
        if (!shutting) {
            // On its way open: let go of whatever was held for closing
            if (closing && angle > 25f) stand(false)
            return
        }
        if (!enabled || !open || angle > 150f) return // only starting from the inner screen is it really closing
        val now = SystemClock.elapsedRealtime()
        stand(true)
        closingAt = now
        if (now - heldAt > 1_000L || !awake.isHeld) hold()
    }

    /** Ready to bring the screen back while the phone is being closed, and at no other time. */
    private fun stand(by: Boolean) {
        if (lightsUp != by) { lightsUp = by; activity.setTurnScreenOn(by) }
        closing = by
        handler.removeCallbacks(settle)
        // Left half closed, it lets go by itself
        if (by) handler.postDelayed(settle, SETTLE_MS) else release()
    }

    private fun hold() {
        heldAt = SystemClock.elapsedRealtime()
        runCatching { awake.acquire(5_000L) }
    }

    private fun release() {
        if (awake.isHeld) runCatching { awake.release() }
    }

    private companion object { const val SETTLE_MS = 4_000L }
}
