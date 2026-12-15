package app.orubus.talisman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.orubus.talisman.auth.SecretStore

/** First-run setup: PIN, pattern or password, entered on the in-app glass keyboards. */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf("pin") }
    var step by remember { mutableIntStateOf(1) }
    var first by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun typeOf() = when (kind) {
        "pin" -> SecretStore.Type.PIN
        "pattern" -> SecretStore.Type.PATTERN
        else -> SecretStore.Type.PASSWORD
    }

    fun validate(raw: String): String? = when (kind) {
        "pin" -> when {
            !raw.all { it.isDigit() } -> "Digits only"
            raw.length < 4 -> "4+ digits"
            raw.length > 12 -> "12 digits max"
            else -> null
        }
        "pattern" -> if (raw.split("-").filter { it.isNotBlank() }.size < 2) "2+ dots" else null
        else -> if (raw.isBlank()) "Enter a word" else null
    }

    fun advance(raw: String) {
        val problem = validate(raw)
        if (problem != null) {
            error = problem
            confirm = ""
            return
        }
        error = null
        if (step == 1) {
            first = raw
            confirm = ""
            step = 2
        } else if (raw == first) {
            SecretStore.saveSecret(context, typeOf(), raw)
            onDone()
        } else {
            error = "Not the same"
            confirm = ""
        }
    }

    fun restart() {
        first = ""
        confirm = ""
        error = null
        step = 1
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassKey(modifier = Modifier.width(96.dp).height(42.dp),
                accent = kind == "pin",
                onClick = { kind = "pin"; restart() }) {
                Text("PIN", color = TalismanColors.TextPrimary, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold)
            }
            GlassKey(modifier = Modifier.width(112.dp).height(42.dp),
                accent = kind == "pattern",
                onClick = { kind = "pattern"; restart() }) {
                Text("Pattern", color = TalismanColors.TextPrimary, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold)
            }
            GlassKey(modifier = Modifier.width(126.dp).height(42.dp),
                accent = kind == "password",
                onClick = { kind = "password"; restart() }) {
                Text("Password", color = TalismanColors.TextPrimary, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(24.dp))
        GlassDots(
            filled = if (step == 1) first.length else confirm.length,
            total = when (kind) {
                "pin" -> 4
                "pattern" -> 0
                else -> 6
            }
        )
        Spacer(Modifier.height(10.dp))

        Text(
            when {
                error != null -> error!!
                step == 1 -> when (kind) {
                    "pattern" -> "Draw your pattern"
                    else -> "Enter"
                }
                else -> when (kind) {
                    "pattern" -> "Draw again to confirm"
                    else -> "Confirm"
                }
            },
            color = if (error != null) TalismanColors.Danger else TalismanColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(18.dp))

        if (kind == "pattern") {
            PatternView(onPatternEntered = { advance(it) })
            if (step == 2 && error != null) {
                Spacer(Modifier.height(8.dp))
                GlassKey(modifier = Modifier.width(120.dp).height(42.dp), onClick = { restart() }) {
                    Text("Restart", color = TalismanColors.TextPrimary, fontSize = 14.sp)
                }
            }
        } else {
            val shown = if (step == 1) first else confirm
            if (kind == "pin") {
                GlassPinPad(
                    digits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                    shakeX = 0f,
                    onDigit = { d -> if (shown.length < 12) { if (step == 1) first += d else confirm += d } },
                    onBackspace = { if (step == 1) first = first.dropLast(1) else confirm = confirm.dropLast(1) },
                    onBiometric = {},
                    onSubmit = { advance(shown) },
                    submitReady = shown.length >= 4,
                    biometricsAvailable = false
                )
            } else {
                GlassTextKeyboard(
                    value = shown,
                    onChange = { next -> if (step == 1) first = next else confirm = next },
                    onSubmit = { advance(shown) },
                    submitLabel = if (step == 1) "Next" else "Save"
                )
            }
        }
    }
}
