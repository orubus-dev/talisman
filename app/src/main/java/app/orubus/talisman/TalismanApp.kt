package app.orubus.talisman

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import app.orubus.talisman.data.CrashLog
import app.orubus.talisman.lock.AppLockController

class TalismanApp : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        AppLockController.init(this)
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ENGINE,
                getString(R.string.engine_channel),
                NotificationManager.IMPORTANCE_MIN
            ).apply { setShowBadge(false) }
        )
    }

    companion object {
        const val CHANNEL_ENGINE = "talisman_engine"
    }
}
