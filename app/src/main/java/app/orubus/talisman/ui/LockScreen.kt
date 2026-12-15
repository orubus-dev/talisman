package app.orubus.talisman.ui

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.orubus.talisman.auth.BiometricGate
import app.orubus.talisman.auth.IntruderCapture
import app.orubus.talisman.auth.SecretStore
import kotlinx.coroutines.delay

private val KEY_LETTERS = mapOf(
    "1" to "", "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
    "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ", "0" to ""
)

/**
 * The liquid-glass lock screen. Passcode view per design: dynamic dots,
 * circular glass keys with letter hints, Cancel bottom-left. Pattern needs
 * just 2 dots; PIN is 4+; intruder selfie fires on every failure once the
 * threshold (default 2) is reached.
 */
@Composable
fun LockScreen(
    lockedPkg: String,
    showBiometrics: Boolean,
    shufflePad: Boolean,
    intruderEnabled: Boolean,
    intruderThreshold: Int,
    liveBlurActive: Boolean,
    onUnlocked: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val type = SecretStore.secretType(context)
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var failures by remember { mutableIntStateOf(SecretStore.failedAttempts(context)) }
    var shuffleSeed by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }

    val digits = remember(shuffleSeed, shufflePad) {
        val base = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        if (shufflePad) base.shuffled(java.util.Random(shuffleSeed.toLong())) else base
    }

    fun fail(msg: String) {
        error = msg
        failures = SecretStore.registerFailure(context)
        entry = ""
        if (shufflePad) shuffleSeed++
    }

    fun success() {
        SecretStore.resetAttempts(context)
        onUnlocked()
    }

    fun verify(raw: String) {
        if (raw.isEmpty()) return
        val ok = type?.let { SecretStore.verify(context, it, raw) } ?: false
        if (ok) success() else fail("Wrong passcode - try again")
    }

    // intruder selfie: from the Nth failure onward, snap on every failure
    LaunchedEffect(failures) {
        if (intruderEnabled && failures >= intruderThreshold) {
            (context as? androidx.fragment.app.FragmentActivity)?.let { act ->
                IntruderCapture.capture(
                    owner = act,
                    context = act,
                    lockedPkg = lockedPkg,
                    mainExecutor = ContextCompat.getMainExecutor(act)
                ) { /* stored silently */ }
            }
        }
    }

    LaunchedEffect(error) {
        if (error != null) {
            repeat(3) {
                shake.animateTo(-12f)
                shake.animateTo(12f)
            }
            shake.animateTo(0f)
            delay(1200)
            error = null
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Enter Passcode",
            style = MaterialTheme.typography.headlineMedium,
            color = TalismanColors.TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (liveBlurActive) "Enter your passcode to unlock - live glass"
            else "Enter your passcode to unlock",
            style = MaterialTheme.typography.bodyMedium,
            color = TalismanColors.TextSecondary
        )
        Spacer(Modifier.height(28.dp))

        when (type) {
            SecretStore.Type.PATTERN -> {
                error?.let {
                    Text(it, color = TalismanColors.Danger, style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                }
                GlassPanel {
                    Column(
                        Modifier.padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Draw your pattern (2+ dots)",
                            color = TalismanColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        PatternView(onPatternEntered = { verify(it) })
                    }
                }
            }
            SecretStore.Type.PASSWORD -> {
                var pw by remember { mutableStateOf("") }
                GlassPanel {
                    Column(
                        Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = pw,
                            onValueChange = { pw = it },
                            label = { Text(if (error != null) error!! else "Password") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Password
                            ),
                            isError = error != null,
                            modifier = Modifier.size(width = 260.dp, height = 72.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        androidx.compose.material3.Button(
                            onClick = { verify(pw) },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = TalismanColors.Arcane
                            )
                        ) { Text("Unlock") }
                    }
                }
            }
            else -> { // PIN - 4 digits and above
                Row(horizontalArrangement = Arrangement.spacedBy(13.dp)) {
                    repeat(entry.length.coerceAtLeast(4)) { i ->
                        Box(
                            Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (i < entry.length) TalismanColors.ArcaneSoft
                                    else Color.White.copy(alpha = 0.25f)
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    error ?: if (entry.length < 4) "Enter 4 or more digits" else "",
                    color = if (error != null) TalismanColors.Danger else TalismanColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(22.dp))

                PinPad(
                    digits = digits,
                    shakeX = shake.value,
                    entryLen = entry.length,
                    onDigit = { d -> if (entry.length < 12) entry += d },
                    onBackspace = { if (entry.isNotEmpty()) entry = entry.dropLast(1) },
                    onBiometric = {
                        (context as? androidx.fragment.app.FragmentActivity)?.let { act ->
                            BiometricGate.prompt(act, onSuccess = { success() })
                        }
                    },
                    onSubmit = { if (entry.length >= 4) verify(entry) },
                    submitReady = entry.length >= 4,
                    biometricsAvailable = showBiometrics
                )
            }
        }

        // Cancel bottom-left: exits without revealing the guarded app
        Spacer(Modifier.height(24.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            Text(
                "Cancel",
                color = TalismanColors.TextSecondary,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCancel)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun PinPad(
    digits: List<String>,
    shakeX: Float,
    entryLen: Int,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit,
    onSubmit: () -> Unit,
    submitReady: Boolean,
    biometricsAvailable: Boolean
) {
    Column(
        Modifier.graphicsLayer { translationX = shakeX },
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        digits.take(9).chunked(3).forEach { rowDigits ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                rowDigits.forEach { d -> RoundKey(d, KEY_LETTERS[d] ?: "") { onDigit(d) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (biometricsAvailable) {
                RoundIcon(Icons.Outlined.Fingerprint, "Fingerprint") { onBiometric() }
            } else {
                Spacer(Modifier.size(64.dp))
            }
            RoundKey("0", "") { onDigit("0") }
            RoundIcon(Icons.AutoMirrored.Filled.Backspace, "Delete") { onBackspace() }
        }
        if (submitReady) {
            RowIcon(
                icon = Icons.Filled.Check,
                label = "Submit passcode",
                tint = TalismanColors.ArcaneSoft
            ) { onSubmit() }
        }
    }
}

@Composable
private fun RoundKey(label: String, letters: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(66.dp)
            .clip(CircleShape)
            .background(TalismanColors.GlassFill)
            .border(1.dp, TalismanColors.GlassStroke, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = TalismanColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
            if (letters.isNotEmpty()) {
                Text(letters, color = TalismanColors.TextSecondary,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(66.dp)
            .clip(CircleShape)
            .background(TalismanColors.GlassFill)
            .border(1.dp, TalismanColors.GlassStroke, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = TalismanColors.ArcaneSoft)
    }
}

@Composable
private fun RowIcon(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(TalismanColors.GlassFill)
            .border(1.dp, TalismanColors.GlassStroke, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint)
        Text(label, color = TalismanColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
    }
}
