package app.orubus.talisman.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.orubus.talisman.auth.BiometricGate
import app.orubus.talisman.auth.IntruderCapture
import app.orubus.talisman.auth.SecretStore
import app.orubus.talisman.data.LockLook
import kotlinx.coroutines.delay

/**
 * The liquid-glass lock screen: guarded app icon on top, unlock type below,
 * in-app glass keyboards (no system IME). Long-press opens the look editor.
 * Pattern needs just 2 dots; PIN is 4+; password any word; intruder snaps
 * fire from the threshold failure onward.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LockScreen(
    lockedPkg: String,
    showBiometrics: Boolean,
    shufflePad: Boolean,
    intruderEnabled: Boolean,
    intruderThreshold: Int,
    look: LockLook,
    onEditLook: () -> Unit,
    onUnlocked: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val type = SecretStore.secretType(context)
    var entry by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var failures by remember { mutableIntStateOf(SecretStore.failedAttempts(context)) }
    var shuffleSeed by remember { mutableIntStateOf(0) }
    var app by remember { mutableStateOf<AppCatalog.AppEntry?>(null) }
    val shake = remember { Animatable(0f) }

    LaunchedEffect(lockedPkg) {
        app = AppCatalog.entry(context, lockedPkg)
    }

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
        if (ok) success() else fail("Wrong")
    }

    // intruder snaps: from the Nth failure onward, snap on every failure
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
            delay(1000)
            error = null
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .combinedClickable(
                onClick = {},
                onLongClick = onEditLook
            )
            .padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // guarded app identity on top
        if (look.showAppIcon) {
            val bmp = app?.icon
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = app?.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            } else {
                GlassKey(modifier = Modifier.size(64.dp), onClick = {}) {
                    Text(
                        (app?.label ?: "?").take(1),
                        color = TalismanColors.TextPrimary,
                        fontSize = 26.sp
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            app?.label?.let {
                Text(
                    it,
                    color = TalismanColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Text(
            when (type) {
                SecretStore.Type.PIN -> "PIN"
                SecretStore.Type.PATTERN -> "Pattern"
                SecretStore.Type.PASSWORD -> "Password"
                null -> "Locked"
            },
            color = TalismanColors.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.graphicsLayer { translationX = shake.value }
        )
        Spacer(Modifier.height(24.dp))

        when (type) {
            SecretStore.Type.PATTERN -> {
                error?.let {
                    Text(it, color = TalismanColors.Danger, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                PatternView(onPatternEntered = { verify(it) })
            }
            SecretStore.Type.PASSWORD -> {
                error?.let {
                    Text(it, color = TalismanColors.Danger, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                GlassDots(filled = entry.length, total = entry.length.coerceAtLeast(6), shakeX = shake.value)
                Spacer(Modifier.height(20.dp))
                GlassTextKeyboard(
                    value = entry,
                    onChange = { entry = it },
                    onSubmit = { if (entry.isNotEmpty()) verify(entry) }
                )
            }
            else -> { // PIN - 4 digits and above
                error?.let {
                    Text(it, color = TalismanColors.Danger, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                GlassDots(filled = entry.length, total = entry.length.coerceAtLeast(4), shakeX = shake.value)
                Spacer(Modifier.height(22.dp))
                GlassPinPad(
                    digits = digits,
                    shakeX = shake.value,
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

        // exits without revealing the guarded app
        Spacer(Modifier.height(22.dp))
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
                    .combinedClickable(
                        onClick = onCancel,
                        onLongClick = onEditLook
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
