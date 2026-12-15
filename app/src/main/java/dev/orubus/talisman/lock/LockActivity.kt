package dev.orubus.talisman.lock

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import dev.orubus.talisman.auth.BiometricGate
import dev.orubus.talisman.data.LockedAppsStore
import dev.orubus.talisman.ui.GlassBackdrop
import dev.orubus.talisman.ui.GlassTheme
import dev.orubus.talisman.ui.LockScreen
import kotlinx.coroutines.flow.first

/**
 * Drawn over the protected app as its own task. SHOW_WHEN_LOCKED lets it
 * appear over the keyguard too, FLAG_SECURE blocks screenshots of the pad.
 * Back always sends the user home - never reveals the guarded app.
 */
class LockActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                        or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        val pkg = AppLockController.pendingLock.value ?: ""

        setContent {
            GlassTheme {
                GlassBackdrop()
                var settings by remember { mutableStateOf(LockedAppsStore.LockSettings()) }
                LaunchedEffect(Unit) {
                    settings = LockedAppsStore.settingsFlow(this@LockActivity).first()
                }
                LockScreen(
                    lockedPkg = pkg,
                    showBiometrics = settings.biometricsEnabled &&
                            BiometricGate.canAuthenticate(this) == BiometricManager.BIOMETRIC_SUCCESS,
                    shufflePad = settings.shufflePad,
                    intruderEnabled = settings.intruderSelfie,
                    intruderThreshold = settings.intruderThreshold,
                    onUnlocked = {
                        AppLockController.markUnlocked(pkg)
                        finish()
                    }
                )
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Never reveal the guarded app: send the user home instead.
        try {
            startActivity(
                android.content.Intent(android.content.Intent.ACTION_MAIN)
                    .addCategory(android.content.Intent.CATEGORY_HOME)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) { }
        super.onBackPressed()
    }

    override fun onDestroy() {
        super.onDestroy()
    }
}
