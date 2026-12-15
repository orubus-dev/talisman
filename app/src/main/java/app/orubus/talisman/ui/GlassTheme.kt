package app.orubus.talisman.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object TalismanColors {
    val Veil = Color(0xFF0E0B1E)
    val Veil2 = Color(0xFF1A1240)
    val Arcane = Color(0xFF7C5CFF)
    val ArcaneSoft = Color(0xFFB39DFF)
    val GlassFill = Color.White.copy(alpha = 0.08f)
    val GlassStroke = Color.White.copy(alpha = 0.18f)
    val TextPrimary = Color(0xFFEEEAF9)
    val TextSecondary = Color(0xFF9A92B8)
    val Danger = Color(0xFFFF6B81)
}

private val TalismanScheme = darkColorScheme(
    primary = TalismanColors.Arcane,
    secondary = TalismanColors.ArcaneSoft,
    background = TalismanColors.Veil,
    surface = TalismanColors.Veil,
    onPrimary = Color.White,
    onBackground = TalismanColors.TextPrimary,
    onSurface = TalismanColors.TextPrimary,
    onSurfaceVariant = TalismanColors.TextSecondary
)

@Composable
fun GlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TalismanScheme, content = content)
}

/** Full-screen liquid-glass backdrop: deep veil + floating blurred orbs. */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(TalismanColors.Veil, TalismanColors.Veil2, TalismanColors.Veil)
                )
            )
    ) {
        Box(
            Modifier
                .align(Alignment.TopStart)
                .size(280.dp)
                .offset(-80.dp, -60.dp)
                .background(
                    Brush.radialGradient(
                        listOf(TalismanColors.Arcane.copy(alpha = 0.55f), Color.Transparent),
                        tileMode = TileMode.Clamp
                    ),
                    RoundedCornerShape(50)
                )
                .blur(80.dp)
        )
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .size(320.dp)
                .offset(90.dp, 90.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF3E8BFF).copy(alpha = 0.40f), Color.Transparent),
                        tileMode = TileMode.Clamp
                    ),
                    RoundedCornerShape(50)
                )
                .blur(90.dp)
        )
        Box(
            Modifier
                .align(Alignment.Center)
                .size(200.dp)
                .offset(40.dp, -120.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFFF6BD6).copy(alpha = 0.25f), Color.Transparent),
                        tileMode = TileMode.Clamp
                    ),
                    RoundedCornerShape(50)
                )
                .blur(70.dp)
        )
    }
}

/** Frosted glass card used for panels and pads. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(corner),
        color = TalismanColors.GlassFill,
        border = BorderStroke(1.dp, TalismanColors.GlassStroke),
        content = { Box(Modifier, content = { content() }) }
    )
}
