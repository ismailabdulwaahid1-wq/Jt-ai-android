package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val JtAiLightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = Color.White,
    primaryContainer = SoftIndigoMist,
    onPrimaryContainer = DeepNavy,
    secondary = ScholarTeal,
    onSecondary = Color.White,
    secondaryContainer = PaleMint,
    onSecondaryContainer = DeepTeal,
    tertiary = WarmGold,
    onTertiary = Color.White,
    tertiaryContainer = SoftAmber,
    onTertiaryContainer = Color(0xFF78350F),
    background = PaperIvory,
    onBackground = TextPrimaryLight,
    surface = SurfaceWhite,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceMutedLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    error = ErrorCrimson,
    onError = Color.White,
    errorContainer = ErrorSoft,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val JtAiDarkColorScheme = darkColorScheme(
    primary = SoftBlueAccent,
    onPrimary = DeepNavyDark,
    primaryContainer = SlateBlue,
    onPrimaryContainer = SoftIndigoMist,
    secondary = ScholarTealLight,
    onSecondary = DeepTeal,
    secondaryContainer = DeepTeal,
    onSecondaryContainer = PaleMint,
    tertiary = GoldLight,
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF78350F),
    onTertiaryContainer = SoftAmber,
    background = NightCanvas,
    onBackground = TextPrimaryDark,
    surface = NightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NightSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2)
)

val JtAiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun JtAiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) JtAiDarkColorScheme else JtAiLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = JtAiTypography,
        shapes = JtAiShapes,
        content = content
    )
}
