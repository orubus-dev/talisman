package dev.orubus.talisman.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import dev.orubus.talisman.auth.BiometricGate
import dev.orubus.talisman.auth.IntruderCapture
import dev.orubus.talisman.auth.SecretStore
import kotlinx.coroutines.delay

/**
 * The liquid-glass lock screen: PIN pad, pattern, password, biometric prompt
 * and silent intruder-selfie dispatch on repeated failures.
 */
@Composable
fun LockScreen(
    lockedPkg: String,
    showBiometrics: Boolean,
    shufflePad: Boolean,
    intruderEnabled: Boolean,
    intruderThreshold: Int,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val type = SecretStore.secretType(context)
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var failures by remember { mutableIntStateOf(SecretStore.failedAttempts(context)) }
    var shuffleSeed by remember { mutableIntStateOf(0) }
    val shake = remember { Animatable(0f) }

    val digits = remember(shuffleSeed, shufflePad) {
        val base = ('0'..'9').map { it.toString() }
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
        if (ok) success() else fail("Wrong secret - try again")
    }

    LaunchedEffect(failures) {
        if (intruderEnabled && failures > 0 && failures % intruderThreshold == 0) {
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
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Talisman",
            style = MaterialTheme.typography.headlineMedium,
            color = TalismanColors.TextPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "This app is guarded. Verify it's you.",
            style = MaterialTheme.typography.bodyMedium,
            color = TalismanColors.TextSecondary
        )
        Spacer(Modifier.height(32.dp))

        GlassPanel(Modifier.padding(horizontal = 4.dp)) {
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (type) {
                    SecretStore.Type.PATTERN -> {
                        Text(
                            error ?: "Draw your pattern",
                            color = if (error != null) TalismanColors.Danger else TalismanColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        PatternView(onPatternEntered = { verify(it) })
                    }
                    SecretStore.Type.PASSWORD -> {
                        OutlinedTextField(
                            value = entry,
                            onValueChange = { entry = it },
                            label = { Text(if (error != null) error!! else "Password") },
                            singleLine = true,
                            visualTransformation =
                                if (error != null) VisualTransformation.None
                                else PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            isError = error != null,
                            modifier = Modifier.width(260.dp)
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { verify(entry) },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = TalismanColors.Arcane
                            )
                        ) { Text("Unlock") }
                    }
                    else -> { // PIN (default)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            repeat(6) { i ->
                                Box(
                                    Modifier
                                        .size(13.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (i < entry.length) TalismanColors.ArcaneSoft
                                            else Color.White.copy(alpha = 0.22f)
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            error ?: "Enter your PIN",
                            color = if (error != null) TalismanColors.Danger else TalismanColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(24.dp))
                        PinPad(
                            digits = digits,
                            shakeX = shake.value,
                            onDigit = { d ->
                                if (entry.length < 6) entry += d
                                if (entry.length == 6) verify(entry)
                            },
                            onBackspace = { if (entry.isNotEmpty()) entry = entry.dropLast(1) },
                            onBiometric = {
                                (context as? androidx.fragment.app.FragmentActivity)?.let { act ->
                                    BiometricGate.prompt(act, onSuccess = { success() })
                                }
                            },
                            biometricsAvailable = showBiometrics
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinPad(
    digits: List<String>,
    shakeX: Float,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit,
    biometricsAvailable: Boolean
) {
    GlassPanel(corner = 24.dp, modifier = Modifier.width(280.dp)) {
        Column(
            Modifier
                .padding(14.dp)
                .fillMaxWidth()
                .graphicsLayer { translationX = shakeX },
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            digits.chunked(3).forEach { rowDigits ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowDigits.forEach { d ->
                        PadKey(d, Modifier.weight(1f)) { onDigit(d) }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (biometricsAvailable) {
                    PadIcon(Icons.Outlined.Fingerprint, Modifier.weight(1f)) { onBiometric() }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                PadKey("0", Modifier.weight(1f)) { onDigit("0") }
                PadIcon(Icons.AutoMirrored.Filled.Backspace, Modifier.weight(1f)) { onBackspace() }
            }
        }
    }
}

@Composable
private fun PadKey(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(TalismanColors.GlassFill)
            .border(1.dp, TalismanColors.GlassStroke, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = TalismanColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun PadIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier
            .height(58.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(TalismanColors.GlassFill)
            .border(1.dp, TalismanColors.GlassStroke, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = TalismanColors.ArcaneSoft)
    }
}
