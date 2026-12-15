package app.orubus.talisman.data

import android.content.Context
import android.content.Intent
import java.io.File

/**
 * Crash capture: uncaught exceptions are written to filesDir/crash before the
 * default handler runs. Newest 10 kept. Shown in Settings > Crashes.
 */
object CrashLog {

    fun dir(ctx: Context): File = File(ctx.filesDir, "crash")

    fun files(ctx: Context): List<File> =
        dir(ctx).listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun count(ctx: Context): Int = files(ctx).size

    fun clear(ctx: Context) {
        files(ctx).forEach { runCatching { it.delete() } }
    }

    fun install(appCtx: Context) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val d = dir(appCtx)
                d.mkdirs()
                File(d, "crash-${System.currentTimeMillis()}.txt").writeText(
                    buildString {
                        append("thread=").append(thread.name).append("\n\n")
                        append(android.util.Log.getStackTraceString(throwable))
                    }
                )
                files(appCtx).drop(10).forEach { runCatching { it.delete() } }
            } catch (_: Throwable) { }
            prev?.uncaughtException(thread, throwable)
        }
    }

    fun shareIntent(ctx: Context, file: File): Intent {
        val text = runCatching { file.readText() }.getOrDefault("").take(8000)
        return Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, file.name)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
