package app.orubus.talisman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orubus.talisman.data.LockedAppsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Add apps to protection: async catalog (no main-thread package scan),
 * search bar at the top, app name + package name per row, plus icon toggles.
 * Newly added apps are locked immediately - WhatsApp, Snapchat and friends
 * get locked the moment they are added.
 */
@Composable
fun AppsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<Set<String>>(emptySet()) }
    var catalog by remember { mutableStateOf<List<AppCatalog.AppEntry>?>(null) }

    LaunchedEffect(Unit) {
        apps = LockedAppsStore.lockedAppsFlow(context).first()
        catalog = AppCatalog.cached.takeIf { it.isNotEmpty() }
        catalog = AppCatalog.load(context, force = true)
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                desc = "Back",
                onClick = onBack
            )
            Spacer(Modifier.width(12.dp))
            GlassSearchBar(
                query = query,
                onQueryChange = { query = it },
                hint = "Search apps",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))

        val list = catalog
        when {
            list == null -> {
                Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Loading apps", color = TalismanColors.TextSecondary, fontSize = 14.sp)
                }
            }
            else -> {
                val filtered = remember(list, query) {
                    val term = query.trim()
                    if (term.isEmpty()) list else list.filter {
                        it.label.contains(term, ignoreCase = true) ||
                            it.pkg.contains(term, ignoreCase = true)
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                if (query.isBlank()) "No apps available" else "No matching apps",
                                color = TalismanColors.TextSecondary,
                                fontSize = 14.sp
                            )
                        }
                    }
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
    }
}
