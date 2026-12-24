package com.aura.foldmusic.services

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.KeyEvent
import kotlinx.coroutines.launch

/** The music apps on this phone, and Android's own pages about Aura. */
class OtherApps internal constructor(private val context: Context) {
    fun isInstalled(packageName: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess

    fun install(packageName: String) = openFirst(
        Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")),
        Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
    )

    fun open(packageName: String) {
        val launch = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        }
    }

    /** Presses play on a player that isn't running yet, and leaves you where you are. */
    internal fun pressPlay(packageName: String) {
        val button = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(packageName)
        val info = context.packageManager.queryBroadcastReceivers(button, 0).firstOrNull()?.activityInfo ?: return
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            runCatching {
                context.sendBroadcast(
                    Intent(Intent.ACTION_MEDIA_BUTTON)
                        .setComponent(ComponentName(info.packageName, info.name))
                        .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY))
                )
            }
        }
    }

    /** Whether Aura may hear what plays on this phone. */
    fun mayListen(): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val comp = ComponentName(context, AuraMediaListenerService::class.java).flattenToString()
        return flat.contains(comp) || flat.contains(context.packageName)
    }

    /** Opens Aura's own switch directly instead of the long list of every app. */
    fun openMusicAccess() = openFirst(
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            ComponentName(context, AuraMediaListenerService::class.java).flattenToString()
        ),
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    )

    fun openAppInfo() = openFirst(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    )

    private fun openFirst(vararg intents: Intent) {
        for (i in intents) {
            if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }
}
