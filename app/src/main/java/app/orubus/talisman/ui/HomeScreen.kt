package app.orubus.talisman.ui

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.orubus.talisman.data.LockLook
import app.orubus.talisman.data.LockedAppsStore
import app.orubus.talisman.lock.AppLockController
import app.orubus.talisman.lock.LockEngineService
import app.orubus.talisman.system.SystemPerms
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Home: liquid-glass search bar (settings gear at the right end), protection
 * toggle, one-line glass cards. No headers, no captions - plain and simple.
 */
@Composable
fun HomeScreen(
    onOpenApps: () -> Unit,
    onOpenGallery: () -> Unit,
    onOpenDoctor: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = LocalAccent.current

    var query by remember { mutableStateOf("") }
    var engineOn by remember { mutableStateOf(AppLockController.engineAlive.value) }
    var apps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var intruderCount by remember { mutableIntStateOf(SecretStore.intruderRecords(context).size) }
    var look by remember { mutableStateOf(LockLook()) }
    var adminActive by remember { mutableStateOf(false) }
    var sysOk by remember { mutableStateOf(SystemPerms.hasPermission()) }
    var catalog by remember { mutableStateOf<List<AppCatalog.AppEntry>?>(null) }

    val dpm = remember { context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager }
    val adminComp = remember { ComponentName(context, TalismanDeviceAdmin::class.java) }

    fun refresh() {
        adminActive = dpm?.isAdminActive(adminComp) == true
        sysOk = SystemPerms.hasPermission()
        engineOn = AppLockController.engineAlive.value
        intruderCount = SecretStore.intruderRecords(context).size
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refresh()
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(Unit) {
        apps = LockedAppsStore.lockedAppsFlow(context).first()
        look = LockedAppsStore.lookFlow(context).first()
        refresh()
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        GlassSearchBar(
            query = query,
            onQueryChange = { q ->
                query = q
                if (q.isNotEmpty() && catalog == null) {
                    scope.launch { catalog = AppCatalog.load(context) }
                }
            },
            hint = "Search apps",
            trailing = {
                GlassIconButton(
                    icon = Icons.Outlined.Settings,
                    desc = "Settings",
                    onClick = onOpenSettings
                )
            }
        )

        Spacer(Modifier.height(14.dp))

        if (query.isEmpty()) {
            // Protection toggle
            GlassPanel(corner = 22.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Protection",
                        color = TalismanColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = engineOn,
                        onCheckedChange = { on ->
                            if (on) {
                                LockEngineService.start(context)
                                engineOn = true
                                scope.launch {
                                    val locked = LockedAppsStore.lockedAppsFlow(context).first()
                                    if (locked.isEmpty()) onOpenApps()
                                }
                            } else {
                                LockEngineService.stop(context)
                                engineOn = false
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = accent.primary,
                            checkedThumbColor = ColorOn(accent),
                            checkedBorderColor = accent.primary
                        )
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            val cards = listOf(
                CardSpec(Icons.Outlined.Shield, "Guarded apps", apps.size.toString()) { onOpenApps() },
                CardSpec(Icons.Outlined.CameraAlt, "Intruder snaps", intruderCount.toString()) { onOpenGallery() },
                CardSpec(Icons.Outlined.HealthAndSafety, "Keep-alive", if (engineOn) "On" else "Off") { onOpenDoctor() },
                CardSpec(Icons.Outlined.Edit, "Lock screen", styleLabel(look.style)) { onOpenEditor() },
                CardSpec(Icons.Outlined.AdminPanelSettings, "Anti-uninstall", if (adminActive) "On" else "Off") {
                    if (!adminActive) {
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
                    }
                },
                CardSpec(Icons.Outlined.Terminal, "System perms", if (sysOk) "Granted" else "Off") { onOpenSettings() }
            )

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                gridItems(cards) { card ->
                    GlassPanel(corner = 22.dp) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(66.dp)
                                .padding(horizontal = 14.dp)
                                .clickable { card.onClick() },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                card.icon,
                                contentDescription = null,
                                tint = accent.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                card.title,
                                color = TalismanColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                card.value,
                                color = if (card.value == "Off") TalismanColors.Danger else accent.primarySoft,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        } else {
            // search results: every installed app, plus icon adds protection
            val list = catalog ?: emptyList()
            if (catalog == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Loading apps", color = TalismanColors.TextSecondary, fontSize = 14.sp)
                }
            } else {
                val filtered = list.filter {
                    it.label.contains(query, ignoreCase = true) ||
                            it.pkg.contains(query, ignoreCase = true)
                }
                LazyColumn(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.pkg }) { entry ->
                        GlassPanel(corner = 20.dp) {
                            AppListRow(
                                entry = entry,
                                isProtected = entry.pkg in apps,
                                onToggle = {
                                    scope.launch {
                                        if (entry.pkg in apps) {
                                            LockedAppsStore.removeLockedApp(context, entry.pkg)
                                            apps = apps - entry.pkg
                                        } else {
                                            LockedAppsStore.addLockedApp(context, entry.pkg)
                                            apps = apps + entry.pkg
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

private fun ColorOn(accent: ThemeAccent) = accent.primarySoft

private fun styleLabel(style: String) = when (style) {
    "clear" -> "Clear"
    "ink" -> "Ink"
    else -> "Frost"
}

private data class CardSpec(
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val value: String,
    val onClick: () -> Unit
)

/** Row shared by Home search results and the Apps screen. */
@Composable
fun AppListRow(
    entry: AppCatalog.AppEntry,
    isProtected: Boolean,
    onToggle: () -> Unit
) {
    val accent = LocalAccent.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        entry.icon?.let { bmp ->
            androidx.compose.foundation.Image(
                bitmap = bmp,
                contentDescription = null,
                modifier = Modifier.size(38.dp)
            )
        } ?: Box(Modifier.size(38.dp))
        Column(Modifier.weight(1f)) {
            Text(
                entry.label,
                color = TalismanColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                entry.pkg,
                color = TalismanColors.TextSecondary,
                fontSize = 11.sp
            )
        }
        GlassIconButton(
            icon = if (isProtected) Icons.Outlined.Check else Icons.Outlined.Add,
            desc = if (isProtected) "Protected" else "Protect",
            tint = if (isProtected) accent.primary else TalismanColors.TextPrimary,
            onClick = onToggle
        )
    }
}
