package app.orubus.talisman.ui

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * The reason Talisman keeps working where other app locks die: it detects
 * exactly which OEM switch is killing it and deep-links the user to fix it.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun KeepAliveDoctor(onBack: () -> Unit) {
    val context = LocalContext.current
    var tick by remember { mutableStateOf(0) }

    val checks = buildList {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        add(Check(
            "Battery optimization",
            if (pm.isIgnoringBatteryOptimizations(context.packageName)) State.OK else State.ACTION,
            "The OS can freeze Talisman unless it is exempt.",
            "Exempt Talisman"
        ) {
            try {
                context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:${context.packageName}")))
            } catch (_: Exception) { }
        })

        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(), context.packageName
        )
        add(Check(
            "Usage access",
            if (mode == AppOpsManager.MODE_ALLOWED) State.OK else State.ACTION,
            "Primary foreground detector. Required for Talisman to see which app is opening.",
            "Grant usage access"
        ) {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        })

        val a11yOn = Settings.Secure.getString(
            context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )?.contains(context.packageName) == true
        add(Check(
            "Accessibility watcher (optional)",
            if (a11yOn) State.OK else State.WARN,
            "Zero-latency detection. Talisman still works without it, but enabling it makes locking instant.",
            "Enable watcher"
        ) {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })

        val canOverlay = Settings.canDrawOverlays(context)
        add(Check(
            "Draw over other apps",
            if (canOverlay) State.OK else State.WARN,
            "Used as an extra rendering channel on some OEM skins.",
            "Grant overlay"
        ) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                    .setData(Uri.parse("package:${context.packageName}"))
            )
        })

        if (Build.VERSION.SDK_INT >= 33) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE)
                as android.app.NotificationManager
            val enabled = nm.areNotificationsEnabled()
            add(Check(
                "Notifications",
                if (enabled) State.OK else State.ACTION,
                "The persistent engine notification is what keeps the watcher alive. Do not hide it.",
                "Allow notifications"
            ) {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            })
        }

        // OEM autostart deep-links (names vary across OEM versions; we try + fall back)
        addOemCheck(this, context, "Xiaomi / MIUI", "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
            "Allow autostart for Talisman in Security Center.")
        addOemCheck(this, context, "Huawei / EMUI", "com.huawei.systemmanager",
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
            "Enable 'Manual management' + all startup options for Talisman.")
        addOemCheck(this, context, "OPPO / ColorOS", "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity",
            "Allow 'Run in background' for Talisman.")
        addOemCheck(this, context, "vivo / FuntouchOS", "com.vivo.permissionmanager",
            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
            "Enable background power settings for Talisman.")
        addOemCheck(this, context, "Samsung / One UI", "com.samsung.android.lool",
            "com.samsung.android.sm.battery.ui.battery.BatteryActivity",
            "Remove Talisman from 'Sleeping apps' and set it to 'Unmonitored'.")
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Keep-alive doctor", color = TalismanColors.TextPrimary) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = TalismanColors.TextPrimary)
                }
            }
        )
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text(
                "Every app lock dies when the phone's maker quietly disables it. Fix each switch below and Talisman will keep reviving itself.",
                style = MaterialTheme.typography.bodyMedium,
                color = TalismanColors.TextSecondary
            )
            Spacer(Modifier.height(16.dp))

            checks.forEach { check ->
                GlassPanel(Modifier.padding(vertical = 6.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(check.title, style = MaterialTheme.typography.titleMedium,
                                color = TalismanColors.TextPrimary, modifier = Modifier.weight(1f))
                            Text(
                                when (check.state) {
                                    State.OK -> "OK"
                                    State.WARN -> "OPTIONAL"
                                    State.ACTION -> "FIX ME"
                                },
                                color = when (check.state) {
                                    State.OK -> LocalAccent.current.primarySoft
                                    State.WARN -> TalismanColors.TextSecondary
                                    State.ACTION -> TalismanColors.Danger
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(check.detail, style = MaterialTheme.typography.bodySmall,
                            color = TalismanColors.TextSecondary)
                        if (check.state != State.OK) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(onClick = {
                                check.action()
                                tick++
                            }) { Text(check.button) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

private enum class State { OK, WARN, ACTION }
private data class Check(
    val title: String,
    val state: State,
    val detail: String,
    val button: String,
    val action: () -> Unit
)

private fun addOemCheck(
    list: MutableList<Check>,
    context: Context,
    title: String,
    pkg: String,
    activity: String,
    detail: String
) {
    val installed = try {
        context.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: Exception) { false }
    if (!installed) return
    list.add(Check(
        title,
        State.WARN,
        detail,
        "Open settings"
    ) {
        try {
            context.startActivity(
                Intent().setClassName(pkg, activity)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:${context.packageName}"))
                )
            } catch (_: Exception) { }
        }
    })
}
