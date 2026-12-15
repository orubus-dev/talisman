package app.orubus.talisman.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.orubus.talisman.auth.IntruderCapture
import app.orubus.talisman.auth.SecretStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Encrypted intruder shots, decrypted only in memory while viewing. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun IntruderGallery(onBack: () -> Unit) {
    val context = LocalContext.current
    var records by remember { mutableStateOf(SecretStore.intruderRecords(context)) }
    var viewing by remember { mutableStateOf<Pair<String, android.graphics.Bitmap>?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()) }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("Intruders", color = TalismanColors.TextPrimary) },
            navigationIcon = {
                IconButton(onClick = {
                    viewing = null
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = TalismanColors.TextPrimary)
                }
            }
        )

        viewing?.let { (file, bmp) ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .clickable { viewing = null }
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = null)
                Spacer(Modifier.height(8.dp))
                Text(
                    records.firstOrNull { it.file == file }?.let {
                        "${fmt.format(Date(it.timestamp))} - ${it.pkg}"
                    } ?: file,
                    color = TalismanColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            return@Column
        }

        if (records.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("No intruders captured yet", color = TalismanColors.TextSecondary)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(records, key = { it.file }) { rec ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                IntruderCapture.decryptToBitmap(context, rec.file)?.let { bmp ->
                                    viewing = rec.file to bmp
                                }
                            }
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        IntruderCapture.decryptToBitmap(context, rec.file)?.let { thumb ->
                            Image(
                                bitmap = thumb.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(52.dp)
                            )
                        }
                        Column {
                            Text(fmt.format(Date(rec.timestamp)),
                                color = TalismanColors.TextPrimary,
                                style = MaterialTheme.typography.bodyLarge)
                            Text(rec.pkg, color = TalismanColors.TextSecondary,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                SecretStore.removeIntruderRecord(context, rec.file)
                                records = SecretStore.intruderRecords(context)
                            }
                        ) { Text("Delete") }
                    }
                }
            }
        }
    }
}
