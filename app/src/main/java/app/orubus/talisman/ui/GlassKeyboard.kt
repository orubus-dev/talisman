package app.orubus.talisman.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val KEY_LETTERS = mapOf(
    "1" to "", "2" to "ABC", "3" to "DEF", "4" to "GHI", "5" to "JKL",
    "6" to "MNO", "7" to "PQRS", "8" to "TUV", "9" to "WXYZ", "0" to ""
)

/** Core glass key: frosted circle/pill, hairline border, pressable. */
@Composable
fun GlassKey(
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val a = LocalAccent.current
    Box(
        modifier
            .clip(RoundedCornerShape(33.dp))
            .background(
                if (accent) a.primary.copy(alpha = 0.30f) else TalismanColors.GlassFill
            )
            .border(
                1.dp,
                if (accent) a.primary.copy(alpha = 0.55f) else TalismanColors.GlassStroke,
                RoundedCornerShape(33.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Rounded entry dots shared by PIN, pattern and password inputs. */
@Composable
fun GlassDots(filled: Int, total: Int, shakeX: Float = 0f) {
    val accent = LocalAccent.current
    Row(
        Modifier.graphicsLayer { translationX = shakeX },
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        repeat(maxOf(total, filled, 4)) { i ->
            Box(
                Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(if (i < filled) accent.primary else Color.White.copy(alpha = 0.25f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            )
        }
    }
}

@Composable
fun GlassRoundKey(label: String, letters: String, onClick: () -> Unit) {
    GlassKey(modifier = Modifier.size(66.dp), onClick = onClick) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = TalismanColors.TextPrimary, fontSize = 22.sp,
                fontWeight = FontWeight.Medium)
            if (letters.isNotEmpty()) {
                Text(letters, color = TalismanColors.TextSecondary, fontSize = 9.sp)
            }
        }
    }
}

@Composable
fun GlassRoundIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    val accent = LocalAccent.current
    GlassKey(modifier = Modifier.size(66.dp), onClick = onClick) {
        Icon(icon, contentDescription = desc, tint = accent.primary, modifier = Modifier.size(26.dp))
    }
}

/** Liquid-glass numeric pad. Same geometry on the lock screen and setup. */
@Composable
fun GlassPinPad(
    digits: List<String>,
    shakeX: Float,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBiometric: () -> Unit,
    onSubmit: () -> Unit,
    submitReady: Boolean,
    biometricsAvailable: Boolean
) {
    val accent = LocalAccent.current
    Column(
        Modifier.graphicsLayer { translationX = shakeX },
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        digits.take(9).chunked(3).forEach { rowDigits ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                rowDigits.forEach { d -> GlassRoundKey(d, KEY_LETTERS[d] ?: "") { onDigit(d) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (biometricsAvailable) {
                GlassRoundIcon(Icons.Outlined.Fingerprint, "Fingerprint") { onBiometric() }
            } else {
                Spacer(Modifier.size(66.dp))
            }
            GlassRoundKey("0", "") { onDigit("0") }
            GlassRoundIcon(Icons.AutoMirrored.Filled.Backspace, "Delete") { onBackspace() }
        }
        if (submitReady) {
            GlassKey(
                modifier = Modifier
                    .width(130.dp)
                    .height(46.dp),
                accent = true,
                onClick = onSubmit
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = accent.primarySoft,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Submit", color = TalismanColors.TextPrimary, fontSize = 14.sp)
                }
            }
        }
    }
}

/** In-app liquid-glass QWERTY keyboard: no system IME, no clipboard leaks. */
@Composable
fun GlassTextKeyboard(
    value: String,
    onChange: (String) -> Unit,
    onSubmit: () -> Unit,
    submitLabel: String = "Unlock"
) {
    val accent = LocalAccent.current
    var shifted by remember { mutableStateOf(false) }
    var symbols by remember { mutableStateOf(false) }

    val letterRows = listOf(
        listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
        listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
        listOf("z", "x", "c", "v", "b", "n", "m")
    )
    val symbolRows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("!", "@", "#", "$", "%", "&", "*", "(", ")"),
        listOf("-", "_", "+", "=", "?", ".", ",", "/")
    )
    val rows = if (symbols) symbolRows else letterRows

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        rows.forEachIndexed { idx, row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (idx == 2) {
                    GlassKey(
                        modifier = Modifier
                            .width(50.dp)
                            .height(44.dp),
                        onClick = {
                            if (symbols) symbols = false else shifted = !shifted
                        }
                    ) {
                        Text(
                            if (symbols) "ABC" else if (shifted) "A" else "a",
                            color = if (shifted && !symbols) accent.primary else TalismanColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                row.forEach { key ->
                    val label = if (!symbols && shifted) key.uppercase() else key
                    GlassKey(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        onClick = {
                            val ch = if (shifted && !symbols) key.uppercase() else key
                            onChange(value + ch)
                            if (shifted) shifted = false
                        }
                    ) {
                        Text(label, color = TalismanColors.TextPrimary, fontSize = 16.sp)
                    }
                }
                if (idx == 2) {
                    GlassKey(
                        modifier = Modifier
                            .width(50.dp)
                            .height(44.dp),
                        onClick = { onChange(value.dropLast(1)) }
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Backspace",
                            tint = TalismanColors.TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlassKey(
                modifier = Modifier
                    .width(76.dp)
                    .height(44.dp),
                onClick = { symbols = !symbols }
            ) {
                Text(
                    if (symbols) "ABC" else "?123",
                    color = TalismanColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            GlassKey(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                onClick = { onChange(value + " ") }
            ) {
                Text("space", color = TalismanColors.TextPrimary, fontSize = 14.sp)
            }
            GlassKey(
                modifier = Modifier
                    .width(104.dp)
                    .height(44.dp),
                accent = true,
                onClick = onSubmit
            ) {
                Text(submitLabel, color = accent.primarySoft, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
