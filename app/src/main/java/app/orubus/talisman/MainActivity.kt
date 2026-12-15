package app.orubus.talisman

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import app.orubus.talisman.auth.SecretStore
import app.orubus.talisman.lock.LockEngineService
import app.orubus.talisman.ui.GlassTheme
import app.orubus.talisman.ui.KeepAliveDoctor
import app.orubus.talisman.ui.SettingsScreen
import app.orubus.talisman.ui.SetupScreen

/**
 * Talisman shell: onboarding (choose your secret) -> settings.
 * FragmentActivity so BiometricPrompt works everywhere in the app.
 */
class MainActivity : FragmentActivity() {

    private var screen by mutableStateOf("home")

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        // Arm protection as soon as we're in the foreground and a secret exists.
        if (SecretStore.hasSecret(this)) {
            LockEngineService.start(this)
        }

        setContent {
            GlassTheme {
                when (screen) {
                    "doctor" -> KeepAliveDoctor(onBack = { screen = "home" })
                    else ->
                        if (SecretStore.hasSecret(this)) {
                            SettingsScreen(
                                onOpenDoctor = { screen = "doctor" },
                                onSecretChanged = { recreate() }
                            )
                        } else {
                            SetupScreen(onDone = {
                                LockEngineService.start(this)
                                recreate()
                            })
                        }
                }
            }
        }
    }
}
