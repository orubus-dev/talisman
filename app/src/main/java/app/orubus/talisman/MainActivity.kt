package app.orubus.talisman

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.fragment.app.FragmentActivity
import app.orubus.talisman.auth.SecretStore
import app.orubus.talisman.data.LockedAppsStore
import app.orubus.talisman.lock.LockEngineService
import app.orubus.talisman.ui.AppsScreen
import app.orubus.talisman.ui.CrashScreen
import app.orubus.talisman.ui.GlassBackdrop
import app.orubus.talisman.ui.GlassNavBar
import app.orubus.talisman.ui.GlassTheme
import app.orubus.talisman.ui.HomeScreen
import app.orubus.talisman.ui.IntruderGallery
import app.orubus.talisman.ui.KeepAliveDoctor
import app.orubus.talisman.ui.LockLookEditorScreen
import app.orubus.talisman.ui.SettingsScreen
import app.orubus.talisman.ui.SetupScreen
import app.orubus.talisman.ui.ThemeAccent

/**
 * Talisman shell: setup on first run, then Home / Apps / Settings under a
 * liquid-glass nav bar. FragmentActivity so BiometricPrompt works everywhere.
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
            val accentId by LockedAppsStore.accentFlow(this).collectAsState(initial = "crimson")
            GlassTheme(ThemeAccent.byId(accentId)) {
                GlassBackdrop()
                if (SecretStore.hasSecret(this)) {
                    when (screen) {
                        "home", "apps", "settings" -> {
                            Column(Modifier.fillMaxSize()) {
                                Box(Modifier.weight(1f)) {
                                    when (screen) {
                                        "home" -> HomeScreen(
                                            onOpenApps = { screen = "apps" },
                                            onOpenGallery = { screen = "gallery" },
                                            onOpenDoctor = { screen = "doctor" },
                                            onOpenEditor = { screen = "editor" },
                                            onOpenSettings = { screen = "settings" }
                                        )
                                        "apps" -> AppsScreen(onBack = { screen = "home" })
                                        else -> SettingsScreen(
                                            onBack = { screen = "home" },
                                            onOpenDoctor = { screen = "doctor" },
                                            onOpenGallery = { screen = "gallery" },
                                            onOpenEditor = { screen = "editor" },
                                            onOpenCrashes = { screen = "crashes" },
                                            onSecretChanged = { recreate() }
                                        )
                                    }
                                }
                                GlassNavBar(
                                    selected = screen,
                                    onSelect = { screen = it },
                                    items = listOf(
                                        Triple("home", Icons.Outlined.Shield, "Home"),
                                        Triple("apps", Icons.Outlined.Apps, "Apps"),
                                        Triple("settings", Icons.Outlined.Settings, "Settings")
                                    )
                                )
                            }
                        }
                        "doctor" -> KeepAliveDoctor(onBack = { screen = "home" })
                        "gallery" -> IntruderGallery(onBack = { screen = "home" })
                        "editor" -> LockLookEditorScreen(onBack = { screen = "home" })
                        "crashes" -> CrashScreen(onBack = { screen = "settings" })
                    }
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
