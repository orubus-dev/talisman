package app.orubus.talisman.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.orubus.talisman.auth.IntruderCapture
import app.orubus.talisman.auth.SecretStore

/** First-run: choose PIN, pattern or password, then confirm it. */
@Composable
fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    var kind by remember { mutableStateOf("pin") }
    var first by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        val type = when (kind) {
            "pin" -> SecretStore.Type.PIN
            "pattern" -> SecretStore.Type.PATTERN
            else -> SecretStore.Type.PASSWORD
        }
        if (first.isEmpty()) { error = "Enter a secret first"; return }
        if (kind == "pin") {
            if (!first.all { it.isDigit() }) { error = "PIN must be digits only"; return }
            if (first.length < 4 || first.length > 12) { error = "PIN is 4 to 12 digits"; return }
        }
        if (kind == "pattern" && first.split("-").filter { it.isNotBlank() }.size < 2) {
            error = "Connect at least 2 dots"; return
        }
        if (first != confirm) { error = "The two secrets don't match"; return }
        SecretStore.saveSecret(context, type, first)
        onDone()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Choose your talisman", style = MaterialTheme.typography.headlineSmall,
            color = TalismanColors.TextPrimary)
        Spacer(Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = kind == "pin", onClick = { kind = "pin" }, label = { Text("PIN") })
            FilterChip(selected = kind == "pattern", onClick = { kind = "pattern" }, label = { Text("Pattern") })
            FilterChip(selected = kind == "password", onClick = { kind = "password" }, label = { Text("Password") })
        }

        Spacer(Modifier.height(24.dp))
        GlassPanel {
            Column(
                Modifier.padding(20.dp).width(300.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (kind == "pattern") {
                    Text("Draw once, then draw again to confirm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TalismanColors.TextSecondary)
                    Spacer(Modifier.height(12.dp))
                    PatternView(onPatternEntered = { p ->
                        if (first.isEmpty()) first = p else confirm = p
                        if (first.isNotEmpty() && confirm.isNotEmpty()) save()
                    })
                    Text(
                        when {
                            first.isEmpty() -> "Step 1 of 2"
                            else -> "Step 2 of 2"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TalismanColors.ArcaneSoft
                    )
                } else {
                    OutlinedTextField(
                        value = first,
                        onValueChange = { first = it },
                        label = { Text(if (kind == "pin") "PIN (4-12 digits)" else "Password (any word)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (kind == "pin") KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text("Confirm") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (kind == "pin") KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        isError = error != null,
                        supportingText = error?.let { { Text(it, color = TalismanColors.Danger) } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { save() },
                        colors = ButtonDefaults.buttonColors(containerColor = TalismanColors.Arcane)
                    ) { Text("Protect my apps") }
                }
            }
        }
        if (kind == "pattern") {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { first = ""; confirm = ""; error = null }) { Text("Restart pattern") }
        }
    }
}
