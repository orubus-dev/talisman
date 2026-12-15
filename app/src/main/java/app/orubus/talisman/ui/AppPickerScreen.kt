package app.orubus.talisman.ui

import android.content.Intent
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import app.orubus.talisman.data.LockedAppsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Pick which installed apps Talisman guards. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(
    selected: Set<String>,
    onBack: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    val context = LocalContext.current
    val state = remember { mutableStateMapOf<String, Boolean>().apply {
        selected.forEach { put(it, true) }
    } }

    val launchables: List<Triple<String, String, Drawable>> = remember {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(intent, 0)
            .asSequence()
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { ari ->
                Triple(
                    ari.activityInfo.packageName,
                    ari.loadLabel(pm).toString(),
                    ari.loadIcon(pm)
                )
            }
            .sortedBy { it.second }
            .toList()
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Guarded apps", color = TalismanColors.TextPrimary) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = TalismanColors.TextPrimary)
                }
            },
            actions = {
                Button(
                    onClick = {
                        val chosen = state.filterValues { it }.keys
                        CoroutineScope(Dispatchers.Main).launch {
                            LockedAppsStore.setLockedApps(context, chosen)
                        }
                        onSave(chosen)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TalismanColors.Arcane),
                    modifier = Modifier.padding(end = 12.dp)
                ) { Text("Save") }
            }
        )
        LazyColumn(Modifier.fillMaxSize()) {
            items(launchables, key = { it.first }) { (pkg, label, icon) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { state[pkg] = !(state[pkg] ?: false) }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        bitmap = icon.toBitmap(96, 96).asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.size(38.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(label, color = TalismanColors.TextPrimary,
                            style = MaterialTheme.typography.bodyLarge)
                        Text(pkg, color = TalismanColors.TextSecondary,
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Checkbox(checked = state[pkg] ?: false, onCheckedChange = { state[pkg] = it })
                }
            }
        }
    }
}
