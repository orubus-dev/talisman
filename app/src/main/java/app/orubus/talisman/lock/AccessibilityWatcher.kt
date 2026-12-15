package app.orubus.talisman.lock

import android.accessibilityservice.AccessibilityService
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.ColorSpace
import android.graphics.HardwareBuffer
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import androidx.annotation.RequiresApi

/**
 * Optional zero-latency detector + live-blur source. If an OEM battery
 * manager kills this service, Talisman keeps working through
 * ForegroundWatcher - that is the whole point of dual detection.
 */
class AccessibilityWatcher : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        AppLockController.init(applicationContext)
        LiveBlurProvider.watcher = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        AppLockController.init(applicationContext)
        AppLockController.onAppForeground(pkg)
    }

    override fun onInterrupt() { /* nothing to interrupt */ }

    override fun onDestroy() {
        if (LiveBlurProvider.watcher === this) {
            LiveBlurProvider.watcher = null
        }
        super.onDestroy()
    }

    /**
     * API 30+: real display capture. Returns a software ARGB_8888 bitmap or
     * null (older APIs, capture failure, or throttling).
     */
    @RequiresApi(Build.VERSION_CODES.R)
    fun captureDisplay(): Bitmap? {
        var hardware: HardwareBuffer? = null
        return try {
            var shot: Bitmap? = null
            val latch = java.util.concurrent.CountDownLatch(1)
            val callback = object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                    try {
                        hardware = screenshot.hardwareBuffer
                        val wrapped = Bitmap.wrapHardwareBuffer(
                            screenshot.hardwareBuffer, screenshot.colorSpace as ColorSpace?
                        )
                        shot = wrapped?.copy(Bitmap.Config.ARGB_8888, false)
                    } catch (_: Exception) { }
                    latch.countDown()
                }
                override fun onFailure(errorCode: Int) { latch.countDown() }
            }
            takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, callback)
            latch.await(700, java.util.concurrent.TimeUnit.MILLISECONDS)
            shot
        } catch (_: Exception) {
            null
        } finally {
            try { hardware?.close() } catch (_: Exception) { }
        }
    }
}
