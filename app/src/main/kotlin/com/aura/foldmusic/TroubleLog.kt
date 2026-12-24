package com.aura.foldmusic

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineExceptionHandler

/** What this Aura calls itself, like "4.0". */
internal fun versionOf(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()

/**
 * Remembers why Aura closed by itself, so it can be found without a computer. Nothing leaves the phone unless the
 * report is copied by hand.
 */
object TroubleLog {
    private var file: File? = null
    private var version = ""

    /** Work in the background that fails is written down instead of taking the whole app with it. */
    val catcher = CoroutineExceptionHandler { _, e -> note(e) }

    fun start(context: Context) {
        file = File(context.noBackupFilesDir, "trouble.txt")
        version = versionOf(context)
        val system = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            write("CLOSED", e)
            system?.uncaughtException(thread, e)
        }
    }

    /** A save that is there but can't be read is copied aside before anything new is written over it. */
    fun keepUnreadable(saved: File, why: Throwable) {
        if (!saved.exists()) return
        runCatching { saved.copyTo(File(saved.path + ".bad"), overwrite = true) }
        note(why)
    }

    fun note(e: Throwable) {
        Log.w("Aura", "Carried on after", e)
        write("carried on", e)
    }

    @Synchronized
    private fun write(what: String, e: Throwable) {
        runCatching {
            val f = file ?: return
            val entry = "${stamp(System.currentTimeMillis())}  Aura $version  $what\n${Log.getStackTraceString(e).ifBlank { e.toString() }.take(4_000)}\n"
            // The newest first, and never more than a few
            f.writeText((entry + (if (f.exists()) f.readText() else "")).take(16_000))
        }
    }

    private fun stamp(ms: Long) = SimpleDateFormat("d MMM HH:mm:ss", Locale.US).format(Date(ms))

    /** Null when nothing went wrong. Android keeps its own list, which also covers earlier versions of Aura. */
    fun report(context: Context): String? {
        val seen = runCatching {
            context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 16)
                .mapNotNull { x -> kind(x.reason)?.let { "${stamp(x.timestamp)}  $it${x.description?.let { d -> ": ${d.take(300)}" }.orEmpty()}" } }
        }.getOrDefault(emptyList())
        val own = runCatching { file?.takeIf { it.exists() }?.readText() }.getOrNull().orEmpty()
        if (seen.isEmpty() && own.isBlank()) return null
        return "Aura $version, ${Build.MODEL}, Android ${Build.VERSION.RELEASE}\n\nClosed by itself:\n${seen.joinToString("\n").ifEmpty { "never" }}\n\n$own".trim()
    }

    private fun kind(reason: Int) = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "crash"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "crash in system code"
        ApplicationExitInfo.REASON_ANR -> "stopped answering"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "couldn't start"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "used too much power"
        else -> null
    }
}
