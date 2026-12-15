package app.orubus.talisman.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Switchable UI color themes. Default: Material 3 red + yellow. */
enum class ThemeAccent(
    val id: String,
    val label: String,
    val primary: Color,
    val primarySoft: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color
) {
    CRIMSON(
        "crimson", "Crimson",
        primary = Color(0xFFE2443B),      // vermilion red
        primarySoft = Color(0xFFF2B33D),  // talisman gold
        orb1 = Color(0xFFD93A2E),
        orb2 = Color(0xFFF2B33D),
        orb3 = Color(0xFFB03A22)
    ),
    JADE(
        "jade", "Jade",
        primary = Color(0xFF3EA56F),
        primarySoft = Color(0xFFD9C36A),
        orb1 = Color(0xFF2E8B57),
        orb2 = Color(0xFFC9B458),
        orb3 = Color(0xFF1F6E44)
    ),
    AZURE(
        "azure", "Azure",
        primary = Color(0xFF4F8DF7),
        primarySoft = Color(0xFFF2B33D),
        orb1 = Color(0xFF3E6FD9),
        orb2 = Color(0xFFE8B54D),
        orb3 = Color(0xFF2C55A8)
    ),
    INK(
        "ink", "Ink",
        primary = Color(0xFFC9C3B9),
        primarySoft = Color(0xFFE2443B),
        orb1 = Color(0xFF8A8378),
        orb2 = Color(0xFFC05A4A),
        orb3 = Color(0xFF5C564D)
    );

    companion object {
        fun byId(id: String?): ThemeAccent =
            entries.firstOrNull { it.id == id } ?: CRIMSON
    }
}

object TalismanColors {
    // warm lacquer base - no purple anywhere
    val Veil = Color(0xFF171011)
    val Veil2 = Color(0xFF2A1813)
    val GlassFill = Color.White.copy(alpha = 0.08f)
    val GlassFillStrong = Color.White.copy(alpha = 0.14f)
    val GlassStroke = Color.White.copy(alpha = 0.18f)
    val TextPrimary = Color(0xFFF5EDE4)
    val TextSecondary = Color(0xFFB7A79A)
    val Danger = Color(0xFFFF6B5E)
}

/** Current accent; provided by GlassTheme so every screen can switch colors live. */
val LocalAccent = staticCompositionLocalOf { ThemeAccent.CRIMSON }

private fun schemeOf(accent: ThemeAccent) = darkColorScheme(
    primary = accent.primary,
    secondary = accent.primarySoft,
    tertiary = accent.primarySoft,
    background = TalismanColors.Veil,
    surface = TalismanColors.Veil,
    onPrimary = Color(0xFF221010),
    onSecondary = Color(0xFF221604),
    onBackground = TalismanColors.TextPrimary,
    onSurface = TalismanColors.TextPrimary,
    onSurfaceVariant = TalismanColors.TextSecondary,
    error = TalismanColors.Danger
)

@Composable
fun GlassTheme(
    accent: ThemeAccent = ThemeAccent.CRIMSON,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalAccent provides accent) {
        MaterialTheme(colorScheme = schemeOf(accent), content = content)
    }
}

/** Full-screen liquid-glass backdrop: warm lacquer veil + accent orbs. */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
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
                        listOf(accent.orb1.copy(alpha = 0.50f), Color.Transparent),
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
                        listOf(accent.orb2.copy(alpha = 0.38f), Color.Transparent),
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
                        listOf(accent.orb3.copy(alpha = 0.22f), Color.Transparent),
                        tileMode = TileMode.Clamp
                    ),
                    RoundedCornerShape(50)
                )
                .blur(70.dp)
        )
    }
}

/** Frosted glass card: translucent fill, sheen, refraction highlight edge. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    corner: Dp = 26.dp,
    strong: Boolean = false,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(corner),
        color = Color.Transparent,
        border = BorderStroke(1.dp, TalismanColors.GlassStroke)
    ) {
        Box {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                if (strong) TalismanColors.GlassFillStrong else TalismanColors.GlassFill,
                                Color.White.copy(alpha = 0.03f)
                            )
                        )
                    )
            )
            // refraction sheen along the top edge
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.13f), Color.Transparent),
                            startY = 0f,
                            endY = 90f
                        )
                    )
            )
            Box(Modifier.padding(0.dp)) { content() }
        }
    }
}

/** Liquid-glass search bar with a trailing slot (settings gear on Home). */
@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "Search",
    trailing: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null
) {
    GlassPanel(modifier = modifier.height(54.dp), corner = 27.dp) {
        Row(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            leading?.invoke() ?: Icon(
                Icons.Filled.Search,
                contentDescription = null,
                tint = TalismanColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = TalismanColors.TextPrimary,
                    fontSize = 16.sp
                ),
                cursorBrush = Brush.verticalGradient(
                    listOf(LocalAccent.current.primary, LocalAccent.current.primary)
                ),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) {
                            Text(hint, color = TalismanColors.TextSecondary, fontSize = 16.sp)
                        }
                        inner()
                    }
                }
            )
            trailing?.invoke()
        }
    }
}

/** Bottom liquid-glass navigation bar. */
@Composable
fun GlassNavBar(
    selected: String,
    onSelect: (String) -> Unit,
    items: List<Triple<String, ImageVector, String>>
) {
    val accent = LocalAccent.current
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        corner = 30.dp,
        strong = true
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (id, icon, label) ->
                val sel = id == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(vertical = 8.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (sel) accent.primary.copy(alpha = 0.24f) else Color.Transparent)
                        .clickable { onSelect(id) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = if (sel) accent.primary else TalismanColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        if (sel) {
                            Text(
                                label,
                                color = accent.primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

/** One-line plain text row used everywhere - no supporting text, no fluff. */
@Composable
fun GlassRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    valueTint: Color = TalismanColors.TextSecondary,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val accent = LocalAccent.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent.primary, modifier = Modifier.size(22.dp))
        Text(
            title,
            color = TalismanColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (value != null) Text(value, color = valueTint, fontSize = 14.sp)
        trailing?.invoke()
    }
}

/** Compact glass circle button with an icon. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    desc: String,
    size: Dp = 34.dp,
    tint: Color = TalismanColors.TextPrimary,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(TalismanColors.GlassFill)
            .border(1.dp, TalismanColors.GlassStroke, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(size / 2))
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        color = TalismanColors.TextSecondary,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
    )
}
