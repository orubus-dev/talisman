package dev.orubus.talisman.lock

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.orubus.talisman.MainActivity
import dev.orubus.talisman.R
import dev.orubus.talisman.TalismanApp
import dev.orubus.talisman.data.LockedAppsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Talisman's always-alive core: a sticky foreground service running the
 * ForegroundWatcher. If the OS removes us we schedule a resurrection alarm;
 * if the phone reboots BootReceiver restarts us. Accessibility is a bonus,
 * never a dependency.
 */
class LockEngineService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var watcher: ForegroundWatcher? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> watcher?.start()
                Intent.ACTION_SCREEN_OFF -> watcher?.stop()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppLockController.init(applicationContext)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )

        watcher = ForegroundWatcher(this).also { it.start() }

        scope.launch {
            LockedAppsStore.lockedAppsFlow(applicationContext).collect {
                AppLockController.updateLockedApps(it)
            }
        }
        scope.launch {
            LockedAppsStore.settingsFlow(applicationContext).collect {
                AppLockController.setRelockDelay(it.relockDelayMs)
            }
        }
        AppLockController.setEngineAlive(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        watcher?.start()
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Best-effort resurrection. START_STICKY covers the rest.
        try {
            val pi = PendingIntent.getBroadcast(
                this, REQ_RESURRECT,
                Intent(this, ResurrectReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            (getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager)
                .setAndAllowWhileIdle(
                    android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    android.os.SystemClock.elapsedRealtime() + 2_000, pi
                )
        } catch (_: Exception) { }
    }

    override fun onDestroy() {
        watcher?.stop()
        AppLockController.setEngineAlive(false)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val tap = PendingIntent.getActivity(
            this, REQ_OPEN_APP,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, TalismanApp.CHANNEL_ENGINE)
            .setSmallIcon(R.drawable.ic_talisman)
            .setContentTitle(getString(R.string.engine_notif_title))
            .setContentText(getString(R.string.engine_notif_text))
            .setContentIntent(tap)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 42
        private const val REQ_OPEN_APP = 101
        private const val REQ_RESURRECT = 102

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context, Intent(context, LockEngineService::class.java)
                )
            } catch (_: Exception) {
                // Background-start restrictions: BootReceiver / sticky restart
                // will bring us back; KeepAliveDoctor informs the user.
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, LockEngineService::class.java))
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .cancel(NOTIFICATION_ID)
        }
    }
}
