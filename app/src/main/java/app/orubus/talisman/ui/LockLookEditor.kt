package app.orubus.talisman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import app.orubus.talisman.data.LockLook
import app.orubus.talisman.data.LockedAppsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Edit the lock screen look: glass style (Frost / Clear / Ink), app icon
 * visibility, live blur strength. Reached by long-pressing the lock screen
 * or from the Lock screen card.
 */
@Composable
fun LockLookEditor(
    look: LockLook,
    onChange: (LockLook) -> Unit,
    onDone: () -> Unit
) {
    val accent = LocalAccent.current

    @Composable
    fun styleChip(id: String, label: String) {
        GlassKey(
            modifier = Modifier.width(104.dp).height(44.dp),
            accent = look.style == id,
            onClick = { onChange(look.copy(style = id)) }
        ) {
            Text(
                label,
                color = if (look.style == id) accent.primarySoft else TalismanColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "Edit lock screen",
            color = TalismanColors.TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            styleChip("frost", "Frost")
            styleChip("clear", "Clear")
            styleChip("ink", "Ink")
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "App icon",
                color = TalismanColors.TextPrimary,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = look.showAppIcon,
                onCheckedChange = { onChange(look.copy(showAppIcon = it)) },
                colors = SwitchDefaults.colors(
                    checkedTrackColor = accent.primary,
                    checkedThumbColor = accent.primarySoft
                )
            )
        }

        Column {
            Text(
                "Blur ${look.blur}",
                color = TalismanColors.TextSecondary,
                fontSize = 13.sp
            )
            Slider(
                value = look.blur.toFloat(),
                onValueChange = { f -> onChange(look.copy(blur = f.toInt().coerceIn(12, 44))) },
                valueRange = 12f..44f,
                colors = SliderDefaults.colors(
                    activeTrackColor = accent.primary,
                    thumbColor = accent.primarySoft
                )
            )
        }

        GlassKey(
            modifier = Modifier.fillMaxWidth().height(46.dp),
            accent = true,
            onClick = onDone
        ) {
            Text("Done", color = accent.primarySoft, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** Standalone editor screen opened from Home. */
@Composable
fun LockLookEditorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var look by remember { mutableStateOf(LockLook()) }

    LaunchedEffect(Unit) {
        look = LockedAppsStore.lookFlow(context).first()
    }

    androidx.compose.foundation.layout.Box(
        Modifier
            .fillMaxWidth()
            .fillMaxSize()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    desc = "Back",
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    "Lock screen",
                    color = TalismanColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(6.dp))
            GlassPanel(corner = 26.dp, modifier = Modifier.padding(horizontal = 20.dp)) {
                LockLookEditor(
                    look = look,
                    onChange = { next ->
                        look = next
                        scope.launch { LockedAppsStore.setLook(context, next) }
                    },
                    onDone = onBack
                )
            }
        }
    }
}
