package app.orubus.talisman.ui

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.orubus.talisman.admin.TalismanDeviceAdmin
import app.orubus.talisman.auth.SecretStore
import app.orubus.talisman.data.CrashLog
import app.orubus.talisman.data.LockSettings
import app.orubus.talisman.data.LockedAppsStore
import app.orubus.talisman.lock.AppLockController
import app.orubus.talisman.system.SystemPerms
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private const val REPO_URL = "https://github.com/orubus-dev/talisman"
private const val WEBSITE_URL = "https://talismanapp.pages.dev"
private const val WEBSITE_FALLBACK_URL = "https://talismanapp.pages.dev"

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) { }
}

fun openWebsite(context: Context) {
    openUrl(context, WEBSITE_URL)
}

fun openGithub(context: Context) {
    openUrl(context, REPO_URL)
}

/** Settings: appearance, protection controls, anchors, secret, links. Plain rows. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenDoctor: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenCrashes: () -> Unit,
    onSecretChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccent.current

    var settings by remember { mutableStateOf(LockSettings()) }
    var engineOn by remember { mutableStateOf(AppLockController.engineAlive.value) }
    var adminActive by remember { mutableStateOf(false) }
    var sysOk by remember { mutableStateOf(SystemPerms.hasPermission()) }
    var shizukuLog by remember { mutableStateOf(listOf<String>()) }
    var updateState by remember { mutableStateOf("checking") }
    var crashCount by remember { mutableStateOf(CrashLog.count(context)) }
    var lookStyle by remember { mutableStateOf("frost") }

    val dpm = remember { context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? android.app.admin.DevicePolicyManager }
    val adminComp = remember { ComponentName(context, TalismanDeviceAdmin::class.java) }

    fun refresh() {
        adminActive = dpm?.isAdminActive(adminComp) == true
        sysOk = SystemPerms.hasPermission()
        engineOn = AppLockController.engineAlive.value
        crashCount = CrashLog.count(context)
        scope.launch { lookStyle = LockedAppsStore.lookFlow(context).first().style }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    DisposableEffect(Unit) {
        val listener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == 9001) sysOk = grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        Shizuku.addRequestPermissionResultListener(listener)
        onDispose { Shizuku.removeRequestPermissionResultListener(listener) }
    }

    LaunchedEffect(Unit) {
        settings = LockedAppsStore.settingsFlow(context).first()
        refresh()
    }

    // update check against GitHub releases: /releases/latest redirects to /releases/tag/<tag>
    LaunchedEffect(Unit) {
        val current = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (_: Exception) { null }
        val finalUrl = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (java.net.URL("$REPO_URL/releases/latest").openConnection()
                        as java.net.HttpURLConnection)
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.requestMethod = "GET"
                conn.responseCode
                val u = conn.url.toString()
                conn.disconnect()
                u
            }.getOrNull()
        }
        val tag = finalUrl?.let {
            Regex("releases/tag/(v[^/?#]+)").find(it)?.groupValues?.get(1)
        }
        updateState = when {
            tag == null || current == null -> "unknown"
            tag.removePrefix("v") == current -> "latest"
            else -> "available"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(icon = Icons.AutoMirrored.Filled.ArrowBack, desc = "Back", onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text(
                "Settings",
                color = TalismanColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(16.dp))

        // ---- Protection ----
        SectionTitle("PROTECTION")
        Spacer(Modifier.height(6.dp))
        GlassPanel(corner = 24.dp) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                GlassRow(
                    icon = Icons.Outlined.Fingerprint,
                    title = "Face / fingerprint",
                    value = if (settings.biometricsEnabled) "On" else "Off",
                    onClick = {
                        val on = !settings.biometricsEnabled
                        settings = settings.copy(biometricsEnabled = on)
                        scope.launch { LockedAppsStore.setBiometrics(context, on) }
                    }
                )
                GlassRow(
                    icon = Icons.Outlined.Shuffle,
                    title = "Shuffle pad",
                    value = if (settings.shufflePad) "On" else "Off",
                    onClick = {
                        val on = !settings.shufflePad
                        settings = settings.copy(shufflePad = on)
                        scope.launch { LockedAppsStore.setShufflePad(context, on) }
                    }
                )
                GlassRow(
                    icon = Icons.Outlined.PhotoCamera,
                    title = "Intruder snaps",
                    value = if (settings.intruderSelfie) "On" else "Off",
                    onClick = {
                        val on = !settings.intruderSelfie
                        settings = settings.copy(intruderSelfie = on)
                        scope.launch { LockedAppsStore.setIntruderSelfie(context, on) }
                    }
                )
                if (settings.intruderSelfie) {
                    Column(Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            "Capture after ${settings.intruderThreshold} failures",
                            color = TalismanColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        Slider(
                            value = settings.intruderThreshold.toFloat(),
                            onValueChange = { f ->
                                settings = settings.copy(intruderThreshold = f.toInt().coerceIn(1, 10))
                            },
                            onValueChangeFinished = {
                                scope.launch {
                                    LockedAppsStore.setIntruderThreshold(context, settings.intruderThreshold)
                                }
                            },
                            valueRange = 1f..10f,
                            steps = 8,
                            colors = SliderDefaults.colors(
                                activeTrackColor = accent.primary,
                                thumbColor = accent.primarySoft
                            )
                        )
                        GlassRow(
                            icon = Icons.Outlined.PhotoCamera,
                            title = "View snaps",
                            value = SecretStore.intruderRecords(context).size.toString(),
                            onClick = onOpenGallery
                        )
                    }
                }
                Column(Modifier.padding(horizontal = 6.dp)) {
                    Text(
                        "Re-lock delay ${settings.relockDelayMs / 1000}s",
                        color = TalismanColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Slider(
                        value = settings.relockDelayMs.toFloat(),
                        onValueChange = { f ->
                            settings = settings.copy(relockDelayMs = (f.toLong() / 1000) * 1000)
                        },
                        onValueChangeFinished = {
                            scope.launch { LockedAppsStore.setRelockDelay(context, settings.relockDelayMs) }
                        },
                        valueRange = 0f..60000f,
                        colors = SliderDefaults.colors(
                            activeTrackColor = accent.primary,
                            thumbColor = accent.primarySoft
                        )
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // ---- Appearance ----
        SectionTitle("APPEARANCE")
        Spacer(Modifier.height(6.dp))
        GlassPanel(corner = 24.dp) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                GlassRow(
                    icon = Icons.Outlined.Palette,
                    title = "UI color",
                    value = accent.label
                )
                Row(
                    Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeAccent.entries.forEach { a ->
                        Box(
                            Modifier
                                .size(34.dp)
                                .border(
                                    width = 2.dp,
                                    color = if (a.id == accent.id) TalismanColors.TextPrimary
                                    else TalismanColors.GlassStroke,
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                                .background(a.primary, CircleShape)
                                .clickable {
                                    scope.launch { LockedAppsStore.setAccent(context, a.id) }
                                }
                        )
                    }
                }
                GlassRow(
                    icon = Icons.Outlined.Edit,
                    title = "Lock screen",
                    value = when (lookStyle) { "clear" -> "Clear"; "ink" -> "Ink"; else -> "Frost" },
                    onClick = onOpenEditor
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // ---- Anchors ----
        SectionTitle("ANCHORS")
        Spacer(Modifier.height(6.dp))
        GlassPanel(corner = 24.dp) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                GlassRow(
                    icon = Icons.Outlined.AdminPanelSettings,
                    title = "Anti-uninstall",
                    value = if (adminActive) "On" else "Off",
                    valueTint = if (adminActive) TalismanColors.TextSecondary else TalismanColors.Danger,
                    onClick = {
                        if (!adminActive) {
                            try {
                                context.startActivity(
                                    Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                                        .putExtra(
                                            android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                                            adminComp
                                        )
                                        .putExtra(
                                            android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                                            "Keep Talisman installed while it guards your apps."
                                        )
                                )
                            } catch (_: Exception) { }
                        }
                    }
                )
                GlassRow(
                    icon = Icons.Outlined.HealthAndSafety,
                    title = "Keep-alive",
                    value = if (engineOn) "On" else "Off",
                    onClick = onOpenDoctor
                )
                GlassRow(
                    icon = Icons.Outlined.Code,
                    title = "System permissions",
                    value = if (sysOk) "Granted" else {
                        if (SystemPerms.shizukuAvailable()) "Shizuku ready" else "Wireless debug"
                    },
                    valueTint = if (sysOk) TalismanColors.TextSecondary else accent.primarySoft,
                    onClick = {
                        if (!sysOk) SystemPerms.requestPermission { ok -> sysOk = ok }
                    }
                )
                if (SystemPerms.shizukuAvailable() && !sysOk) {
                    Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                        Text(
                            "Pair Shizuku in Developer options > Wireless debugging, then grant.",
                            color = TalismanColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    GlassRow(
                        icon = Icons.Outlined.Code,
                        title = "Grant system permissions",
                        onClick = {
                            SystemPerms.grantAll(
                                context,
                                onLine = { line -> shizukuLog = shizukuLog + line },
                                onDone = { ok -> sysOk = ok }
                            )
                        }
                    )
                }
                if (shizukuLog.isNotEmpty()) {
                    Text(
                        shizukuLog.takeLast(3).joinToString("\n"),
                        color = TalismanColors.TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        // ---- Secret ----
        SectionTitle("SECRET")
        Spacer(Modifier.height(6.dp))
        GlassPanel(corner = 24.dp) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                GlassRow(
                    icon = Icons.Outlined.Shield,
                    title = "Unlock method",
                    value = SecretStore.secretType(context)?.name ?: "None"
                )
                GlassRow(
                    icon = Icons.Outlined.Edit,
                    title = "Change secret",
                    onClick = onSecretChanged
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // ---- About ----
        SectionTitle("ABOUT")
        Spacer(Modifier.height(6.dp))
        GlassPanel(corner = 24.dp) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                GlassRow(
                    icon = Icons.Outlined.SystemUpdate,
                    title = "App update",
                    value = when (updateState) {
                        "checking" -> "Checking"
                        "latest" -> "Up to date"
                        "available" -> "Update available"
                        else -> "Open releases"
                    },
                    valueTint = if (updateState == "available") accent.primarySoft else TalismanColors.TextSecondary,
                    onClick = { openUrl(context, "$REPO_URL/releases/latest") }
                )
                GlassRow(
                    icon = Icons.Outlined.BugReport,
                    title = "Crashes",
                    value = crashCount.toString(),
                    valueTint = if (crashCount > 0) accent.primarySoft else TalismanColors.TextSecondary,
                    onClick = onOpenCrashes
                )
                GlassRow(
                    icon = Icons.Outlined.Code,
                    title = "GitHub",
                    onClick = { openGithub(context) }
                )
                GlassRow(
                    icon = Icons.Outlined.Language,
                    title = "Website",
                    onClick = {
                        openUrl(context, WEBSITE_URL)
                    }
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}
