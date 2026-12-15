package app.orubus.talisman.lock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fired by the resurrection alarm after the OS kills the engine. */
class ResurrectReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        LockEngineService.start(context)
    }
}
