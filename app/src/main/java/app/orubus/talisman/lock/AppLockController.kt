package app.orubus.talisman.lock

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Central brain of Talisman. Detection sources (UsageStats polling and the
 * optional AccessibilityWatcher) both funnel into [onAppForeground]; Talisman
 * stays functional as long as ANY of them is alive.
 */
object AppLockController {

    private lateinit var appContext: Context

    private val _pendingLock = MutableStateFlow<String?>(null)
    val pendingLock: StateFlow<String?> = _pendingLock

    private val _engineAlive = MutableStateFlow(false)
    val engineAlive: StateFlow<Boolean> = _engineAlive

    @Volatile private var lockedApps: Set<String> = emptySet()
    @Volatile private var relockDelayMs: Long = 0L
    private val unlockedUntil = HashMap<String, Long>()

    private val ignored = setOf(
        "com.android.systemui",
        "com.android.launcher",       // AOSP-ish launchers
        "com.google.android.googlequicksearchbox",
        "com.android.settings"
    )

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        // Never lock ourselves; that would soft-lock the phone.
        lockedApps = lockedApps - appContext.packageName
    }

    fun updateLockedApps(apps: Set<String>) {
        lockedApps = apps - (if (::appContext.isInitialized) setOf(appContext.packageName) else emptySet())
    }

    fun setRelockDelay(ms: Long) { relockDelayMs = ms }

    fun isLockedApp(pkg: String) = pkg in lockedApps

    fun setEngineAlive(alive: Boolean) { _engineAlive.value = alive }

    fun onAppForeground(pkg: String) {
        if (!::appContext.isInitialized) return
        if (pkg == appContext.packageName) return
        if (pkg in ignored) return
        if (_pendingLock.value != null) return
        if (pkg !in lockedApps) return
        val until = unlockedUntil[pkg] ?: 0L
        if (System.currentTimeMillis() < until) return
        _pendingLock.value = pkg
        val intent = Intent(appContext, LockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        try {
            appContext.startActivity(intent)
        } catch (_: Exception) {
            _pendingLock.value = null
        }
    }

    fun markUnlocked(pkg: String) {
        if (relockDelayMs > 0) {
            unlockedUntil[pkg] = System.currentTimeMillis() + relockDelayMs
        }
        _pendingLock.value = null
    }

    /** Back/Cancel on the lock screen: the guarded app "exits" - zero grace. */
    fun backPressed(pkg: String) {
        unlockedUntil.remove(pkg)
        _pendingLock.value = null
    }

    fun cancelLock() { _pendingLock.value = null }
}
