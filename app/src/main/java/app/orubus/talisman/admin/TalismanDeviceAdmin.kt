package app.orubus.talisman.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Device-admin receiver: while Talisman is an active device admin it cannot
 * be uninstalled silently - someone must first deactivate it, which requires
 * unlocking settings. This is the "background anchor" that keeps Talisman
 * installed where cheap uninstallers would remove it.
 */
class TalismanDeviceAdmin : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) { /* anchored */ }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence =
        "Talisman app protection stops if you deactivate it. Continue?"
}
