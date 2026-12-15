package dev.orubus.talisman.lock

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * Optional zero-latency detector. If an OEM battery manager kills this
 * service, Talisman keeps working through ForegroundWatcher - that is the
 * whole point of the dual-detection design.
 */
class AccessibilityWatcher : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppLockController.init(applicationContext)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        AppLockController.init(applicationContext)
        AppLockController.onAppForeground(pkg)
    }

    override fun onInterrupt() { /* nothing to interrupt */ }
}
