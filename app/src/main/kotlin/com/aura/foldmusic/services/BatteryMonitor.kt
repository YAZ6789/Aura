package com.aura.foldmusic.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

data class BatteryStatus(
    val percentage: Int = 100,
    val isOnBattery: Boolean = false
) {
    companion object {
        val pluggedIn = BatteryStatus(100, false)
    }
}

class BatteryMonitor(
    private val context: Context,
    private val onStatusChanged: (BatteryStatus) -> Unit
) {
    var status: BatteryStatus = readCurrentStatus()
        private set

    private var hasNotifiedForCurrentDischarge = false
    private val channelId = "aura_battery_alerts"

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val newStatus = parseIntent(intent)
            if (newStatus != status) {
                if (!newStatus.isOnBattery) {
                    hasNotifiedForCurrentDischarge = false
                }
                status = newStatus
                onStatusChanged(newStatus)
            }
        }
    }

    init {
        createNotificationChannel()
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(receiver, filter)
    }

    private fun readCurrentStatus(): BatteryStatus {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return parseIntent(intent)
    }

    private fun parseIntent(intent: Intent?): BatteryStatus {
        if (intent == null) return BatteryStatus.pluggedIn
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, 100)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = ((level * 100f) / scale).toInt().coerceIn(0, 100)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        return BatteryStatus(percentage = pct, isOnBattery = plugged == 0)
    }

    fun checkLowBatteryAlert(
        enabled: Boolean,
        threshold: Int,
        onThresholdHit: () -> Unit
    ) {
        if (!enabled || !status.isOnBattery) return
        if (status.percentage <= threshold && !hasNotifiedForCurrentDischarge) {
            hasNotifiedForCurrentDischarge = true
            sendLowBatteryNotification(status.percentage, threshold)
            onThresholdHit()
        }
    }

    fun sendLowBatteryNotification(percent: Int, threshold: Int) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_low_battery)
            .setContentTitle("Aura Battery Guard (${percent}%)")
            .setContentText("Galaxy Z Fold reached your ${threshold}% threshold. Tap to sleep screen-edge lights.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(4201, notif)
    }

    private fun createNotificationChannel() {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            channelId,
            "Aura Battery Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when unplugged battery reaches Aura's low-battery threshold"
        }
        mgr.createNotificationChannel(channel)
    }

    fun stop() {
        runCatching { context.unregisterReceiver(receiver) }
    }
}
