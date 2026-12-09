package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val RhythmDarkColorScheme = darkColorScheme(
    primary = AmberPrimary,
    onPrimary = AmberOnPrimary,
    primaryContainer = AmberContainer,
    onPrimaryContainer = AmberOnContainer,
    secondary = CoralSecondary,
    onSecondary = CoralOnSecondary,
    secondaryContainer = CoralContainer,
    onSecondaryContainer = CoralOnContainer,
    tertiary = MintTertiary,
    onTertiary = MintOnTertiary,
    tertiaryContainer = MintContainer,
    onTertiaryContainer = MintOnContainer,
    background = MidnightBg,
    onBackground = TextPrimaryDark,
    surface = MidnightSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerHigh = MidnightSurfaceHigh,
    outline = OutlineDark
)

private val RhythmLightColorScheme = lightColorScheme(
    primary = AmberPrimaryLight,
    onPrimary = IvorySurface,
    primaryContainer = AmberOnContainer,
    onPrimaryContainer = AmberOnPrimary,
    secondary = CoralSecondaryLight,
    onSecondary = IvorySurface,
    secondaryContainer = CoralOnContainer,
    onSecondaryContainer = CoralOnSecondary,
    tertiary = MintTertiaryLight,
    onTertiary = IvorySurface,
    tertiaryContainer = MintOnContainer,
    onTertiaryContainer = MintOnTertiary,
    background = IvoryBg,
    onBackground = TextPrimaryLight,
    surface = IvorySurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight
)

val RhythmShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RhythmTheme(
    darkTheme: Boolean = true,
    accentThemeId: String = "gold",
    content: @Composable () -> Unit
) {
    val baseColors = if (darkTheme) RhythmDarkColorScheme else RhythmLightColorScheme
    val dynamicPrimary = when (accentThemeId) {
        "blue" -> androidx.compose.ui.graphics.Color(0xFF3D7AF5)
        "purple" -> androidx.compose.ui.graphics.Color(0xFF9D4EDD)
        "emerald" -> androidx.compose.ui.graphics.Color(0xFF2EC4B6)
        "ruby" -> androidx.compose.ui.graphics.Color(0xFFE63946)
        else -> if (darkTheme) AmberPrimary else AmberPrimaryLight
    }
    val colors = baseColors.copy(primary = dynamicPrimary)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colors,
            typography = RhythmTypography,
            shapes = RhythmShapes,
            content = content
        )
    }
}
