package dev.orubus.talisman.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.orubus.talisman.lock.LockEngineService

/** Restarts protection after reboot (direct-boot safe: we defer to storage-unlocked phase). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.LOCKED_BOOT_COMPLETED"
        ) {
            LockEngineService.start(context)
        }
    }
}
