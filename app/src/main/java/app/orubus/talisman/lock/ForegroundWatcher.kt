package app.orubus.talisman.lock

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Primary foreground-app detector. Polls UsageStatsManager events while the
 * screen is on. Survives accessibility being killed by OEM battery managers -
 * this is Talisman's heartbeat.
 */
class ForegroundWatcher(private val context: Context) {

    @Volatile private var running = false
    private var lastForeground: String? = null
    private var lastQueryStart: Long = System.currentTimeMillis() - 1_500
    private var job: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val usm: UsageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val pm: PowerManager =
        context.getSystemService(Context.POWER_SERVICE) as PowerManager

    fun start() {
        if (running) return
        running = true
        job = scope.launch {
            while (isActive && running) {
                if (pm.isInteractive) {
                    try {
                        poll()
                    } catch (_: Exception) {
                        // Usage access revoked or transient failure: keep looping,
                        // KeepAliveDoctor surfaces the permission problem to the user.
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        running = false
        job?.cancel()
        job = null
    }

    private fun poll() {
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(lastQueryStart, now)
        lastQueryStart = now

        val resumedType =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                UsageEvents.Event.ACTIVITY_RESUMED
            else
                @Suppress("DEPRECATION") UsageEvents.Event.MOVE_TO_FOREGROUND

        val e = UsageEvents.Event()
        var fg = lastForeground
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == resumedType && e.packageName != null) fg = e.packageName
        }
        if (fg != null && fg != lastForeground) {
            lastForeground = fg
            AppLockController.onAppForeground(fg)
        }
    }

    companion object {
        private const val POLL_INTERVAL_MS = 350L
    }
}
