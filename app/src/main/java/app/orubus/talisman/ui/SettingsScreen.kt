package app.orubus.talisman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.DisposableEffect
import app.orubus.talisman.admin.TalismanDeviceAdmin
import app.orubus.talisman.auth.SecretStore
import app.orubus.talisman.data.LockedAppsStore
import app.orubus.talisman.data.LockSettings
import app.orubus.talisman.lock.AppLockController
import app.orubus.talisman.lock.LockEngineService
import app.orubus.talisman.system.SystemPerms
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

/** Main dashboard: engine status, protected apps, unlock method, extras. */
@Composable
fun SettingsScreen(onOpenDoctor: () -> Unit, onSecretChanged: () -> Unit) {
    val context = LocalContext.current
    var settings by remember { mutableStateOf(LockSettings()) }
    var apps by remember { mutableStateOf(emptySet<String>()) }
    var showPicker by remember { mutableStateOf(false) }
    var showGallery by remember { mutableStateOf(false) }
    var engineOn by remember { mutableStateOf(AppLockController.engineAlive.value) }
    var shizukuOk by remember { mutableStateOf(SystemPerms.hasPermission()) }
    var shizukuLog by remember { mutableStateOf(listOf<String>()) }
    var adminActive by remember { mutableStateOf(false) }

    val dpm = remember { context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager }
    val adminComp = remember { ComponentName(context, TalismanDeviceAdmin::class.java) }

    DisposableEffect(Unit) {
        adminActive = dpm?.isAdminActive(adminComp) == true
        shizukuOk = SystemPerms.hasPermission()
        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == 9001) shizukuOk = grantResult == PackageManager.PERMISSION_GRANTED
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
    }

    LaunchedEffect(Unit) {
        settings = LockedAppsStore.settingsFlow(context).first()
        apps = LockedAppsStore.lockedAppsFlow(context).first()
        engineOn = AppLockController.engineAlive.value
    }

    if (showPicker) {
        AppPickerScreen(
            selected = apps,
            onBack = { showPicker = false },
            onSave = {
                apps = it
                showPicker = false
            }
        )
        return
    }
    if (showGallery) {
        IntruderGallery(onBack = { showGallery = false })
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("Talisman", style = MaterialTheme.typography.headlineMedium,
            color = TalismanColors.TextPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            if (engineOn) "Protection is alive" else "Protection is sleeping - tap 'Arm protection'",
            color = if (engineOn) TalismanColors.ArcaneSoft else TalismanColors.Danger,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(18.dp))

        GlassPanel {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Guarded apps", style = MaterialTheme.typography.titleMedium,
                            color = TalismanColors.TextPrimary)
                        Text("${apps.size} app(s) protected", style = MaterialTheme.typography.bodySmall,
                            color = TalismanColors.TextSecondary)
                    }
                    OutlinedButton(onClick = { showPicker = true }) { Text("Choose") }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Face / fingerprint", style = MaterialTheme.typography.titleMedium,
                            color = TalismanColors.TextPrimary)
                        Text("BiometricPrompt Class 3", style = MaterialTheme.typography.bodySmall,
                            color = TalismanColors.TextSecondary)
                    }
                    Switch(
                        checked = settings.biometricsEnabled,
                        onCheckedChange = { on ->
                            settings = settings.copy(biometricsEnabled = on)
                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                LockedAppsStore.setBiometrics(context, on)
                            }
                        }
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Intruder selfie", style = MaterialTheme.typography.titleMedium,
                            color = TalismanColors.TextPrimary)
                        Text("Silent front-camera shot after failures",
                            style = MaterialTheme.typography.bodySmall,
                            color = TalismanColors.TextSecondary)
                    }
                    Switch(
                        checked = settings.intruderSelfie,
                        onCheckedChange = { on ->
                            settings = settings.copy(intruderSelfie = on)
                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                LockedAppsStore.setIntruderSelfie(context, on)
                            }
                        }
                    )
                }

                if (settings.intruderSelfie) {
                    Column {
                        Text("Capture after ${settings.intruderThreshold} failures",
                            style = MaterialTheme.typography.bodySmall,
                            color = TalismanColors.TextSecondary)
                        Slider(
                            value = settings.intruderThreshold.toFloat(),
                            onValueChange = { f ->
                                settings = settings.copy(intruderThreshold = f.toInt().coerceIn(1, 10))
                            },
                            onValueChangeFinished = {
                                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                    LockedAppsStore.setIntruderThreshold(context, settings.intruderThreshold)
                                }
                            },
                            valueRange = 1f..10f,
                            steps = 8
                        )
                        OutlinedButton(onClick = { showGallery = true }) {
                            Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                            Text("  View captured intruders")
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Shuffle PIN pad", style = MaterialTheme.typography.titleMedium,
                            color = TalismanColors.TextPrimary)
                        Text("Randomizes key order each attempt",
                            style = MaterialTheme.typography.bodySmall,
                            color = TalismanColors.TextSecondary)
                    }
                    Switch(
                        checked = settings.shufflePad,
                        onCheckedChange = { on ->
                            settings = settings.copy(shufflePad = on)
                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                LockedAppsStore.setShufflePad(context, on)
                            }
                        }
                    )
                }

                Column {
                    Text("Re-lock delay: ${settings.relockDelayMs / 1000}s",
                        style = MaterialTheme.typography.titleMedium,
                        color = TalismanColors.TextPrimary)
                    Text("How long an unlocked app stays open",
                        style = MaterialTheme.typography.bodySmall,
                        color = TalismanColors.TextSecondary)
                    Slider(
                        value = settings.relockDelayMs.toFloat(),
                        onValueChange = { f ->
                            settings = settings.copy(relockDelayMs = f.toLong())
                        },
                        onValueChangeFinished = {
                            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                                LockedAppsStore.setRelockDelay(context, settings.relockDelayMs)
                            }
                        },
                        valueRange = 0f..60000f
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    engineOn = !engineOn
                    if (engineOn) LockEngineService.start(context) else LockEngineService.stop(context)
                },
                colors = ButtonDefaults.buttonColors(containerColor = TalismanColors.Arcane),
                modifier = Modifier.weight(1f)
            ) { Text(if (engineOn) "Disarm" else "Arm protection") }

            OutlinedButton(onClick = onOpenDoctor, modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.HealthAndSafety, contentDescription = null)
                Text("  Keep-alive doctor")
            }
        }

        Spacer(Modifier.height(16.dp))

        // Anchors: device admin + system-level permissions via wireless debugging
        GlassPanel {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Anchors \u0026 system permissions", style = MaterialTheme.typography.titleMedium,
                    color = TalismanColors.TextPrimary)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Anti-uninstall (device admin)", style = MaterialTheme.typography.bodyLarge,
                            color = TalismanColors.TextPrimary)
                        Text(
                            if (adminActive) "Active - Talisman can't be uninstalled silently"
                            else "Off - anyone can uninstall Talisman",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (adminActive) TalismanColors.ArcaneSoft else TalismanColors.Danger
                        )
                    }
                    if (!adminActive) {
                        OutlinedButton(onClick = {
                            try {
                                context.startActivity(
                                    android.content.Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                        .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComp)
                                        .putExtra(
                                            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                            "Keep Talisman installed while it guards your apps."
                                        )
                                )
                            } catch (_: Exception) { }
                        }) { Text("Enable") }
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("System permissions (wireless debugging)", style = MaterialTheme.typography.bodyLarge,
                            color = TalismanColors.TextPrimary)
                        Text(
                            when {
                                shizukuOk -> "Granted via Shizuku - hardened survival"
                                SystemPerms.shizukuAvailable() -> "Shizuku running - permission not granted"
                                else -> "Start Shizuku via wireless debugging first"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (shizukuOk) TalismanColors.ArcaneSoft else TalismanColors.TextSecondary
                        )
                    }
                    if (!shizukuOk) {
                        OutlinedButton(onClick = { SystemPerms.requestPermission { shizukuOk = it } }) {
                            Text("Connect")
                        }
                    }
                }

                if (SystemPerms.shizukuAvailable() && !shizukuOk) {
                    Text(
                        "Steps: Developer options > Wireless debugging > pair with Shizuku, then tap Connect, then Grant.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TalismanColors.TextSecondary
                    )
                    OutlinedButton(onClick = {
                        SystemPerms.grantAll(
                            context,
                            onLine = { line -> shizukuLog = shizukuLog + line },
                            onDone = { ok -> shizukuOk = ok }
                        )
                    }) { Text("Grant system permissions") }
                }

                if (shizukuLog.isNotEmpty()) {
                    Text(
                        shizukuLog.takeLast(4).joinToString("\n"),
                        style = MaterialTheme.typography.labelSmall,
                        color = TalismanColors.TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        GlassPanel {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Your secret", style = MaterialTheme.typography.titleMedium,
                    color = TalismanColors.TextPrimary)
                Text(
                    "Type: ${SecretStore.secretType(context)?.name ?: "none"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TalismanColors.TextSecondary
                )
                OutlinedButton(onClick = onSecretChanged) { Text("Change secret (resets Talisman)") }
                Text(
                    "Changing the secret wipes the current one and re-runs setup. Failed attempts reset on success.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TalismanColors.TextSecondary
                )
            }
        }

        Spacer(Modifier.height(40.dp))
    }
}
