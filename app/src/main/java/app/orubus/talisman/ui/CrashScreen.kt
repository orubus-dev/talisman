package app.orubus.talisman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orubus.talisman.data.CrashLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Crash log list: timestamps, share, clear. */
@Composable
fun CrashScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var files by remember { mutableStateOf(CrashLog.files(context)) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()) }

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
            Text(
                "Crashes",
                color = TalismanColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            if (files.isNotEmpty()) {
                GlassIconButton(
                    icon = Icons.Outlined.Delete,
                    desc = "Clear",
                    onClick = {
                        CrashLog.clear(context)
                        files = emptyList()
                    }
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        if (files.isEmpty()) {
            Spacer(Modifier.height(40.dp))
            Text(
                "No crashes",
                color = TalismanColors.TextSecondary,
                fontSize = 15.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(files, key = { it.absolutePath }) { file ->
                    GlassPanel(corner = 20.dp) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    file.name,
                                    color = TalismanColors.TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    fmt.format(Date(file.lastModified())),
                                    color = TalismanColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }
                            GlassIconButton(
                                icon = Icons.Outlined.Share,
                                desc = "Share",
                                onClick = {
                                    try {
                                        context.startActivity(CrashLog.shareIntent(context, file))
                                    } catch (_: Exception) { }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
