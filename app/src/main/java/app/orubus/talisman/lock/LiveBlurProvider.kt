package app.orubus.talisman.lock

import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Live (non-snapshot) screen blur. Streams display screenshots through the
 * native glass engine at ~3 Hz so the content behind the lock keeps moving -
 * it stays blurred, but alive. Requires the accessibility watcher on API 30+.
 * Without it the lock screen falls back to the static glass backdrop.
 */
object LiveBlurProvider {

    @Volatile internal var watcher: AccessibilityWatcher? = null

    /** Live blur radius; driven by the lock screen look editor. */
    @Volatile var blurRadius: Int = 30

    private val _frame = MutableStateFlow<Bitmap?>(null)
    val frame: StateFlow<Bitmap?> = _frame

    private var latest: Bitmap? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    fun available(): Boolean =
        watcher != null && android.os.Build.VERSION.SDK_INT >= 30

    fun startStreaming() {
        if (job != null || !available()) return
        job = scope.launch {
            while (isActive) {
                val w = watcher
                if (w == null) { delay(600); continue }
                try {
                    val shot = w.captureDisplay()
                    if (shot != null) {
                        val glass = app.orubus.talisman.ui.NativeBlur.glass(
                            shot, radius = blurRadius, refraction = 0.9f, maxDim = 360
                        )
                        val old = latest
                        latest = glass
                        _frame.value = glass
                        old?.recycle()
                    }
                } catch (_: Exception) { }
                delay(350)
            }
        }
    }

    fun stopStreaming() {
        job?.cancel()
        job = null
        _frame.value = null
        latest?.recycle()
        latest = null
    }
}
