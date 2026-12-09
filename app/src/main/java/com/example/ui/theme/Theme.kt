package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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

private val UchqurDarkColorScheme = darkColorScheme(
    primary = UyghurSkyBright,
    onPrimary = UyghurDeepLapis,
    primaryContainer = UyghurCobaltContainer,
    onPrimaryContainer = UyghurSkyMist,
    secondary = AtlasGoldLight,
    onSecondary = UyghurDeepLapis,
    secondaryContainer = AtlasAmberDark,
    onSecondaryContainer = AtlasCream,
    tertiary = AtlasCrimsonLight,
    onTertiary = UyghurDeepLapis,
    tertiaryContainer = AtlasCrimsonDark,
    onTertiaryContainer = AtlasRoseTint,
    background = UyghurDeepLapis,
    onBackground = DarkTextPrimary,
    surface = UyghurMidnightSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = UyghurMidnightVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = OutlineDark,
    outlineVariant = OutlineDark.copy(alpha = 0.6f)
)

private val UchqurLightColorScheme = lightColorScheme(
    primary = UyghurSkyBlue,
    onPrimary = SilkWhite,
    primaryContainer = UyghurSkyMist,
    onPrimaryContainer = UyghurDeepLapis,
    secondary = AtlasGoldDeep,
    onSecondary = SilkWhite,
    secondaryContainer = AtlasCream,
    onSecondaryContainer = UyghurDeepLapis,
    tertiary = AtlasCrimson,
    onTertiary = SilkWhite,
    tertiaryContainer = AtlasRoseTint,
    onTertiaryContainer = AtlasCrimsonDark,
    background = SilkAlabaster,
    onBackground = InkDeep,
    surface = SilkWhite,
    onSurface = InkDeep,
    surfaceVariant = TileSurfaceVariant,
    onSurfaceVariant = InkMuted,
    outline = OutlineLight,
    outlineVariant = OutlineLight.copy(alpha = 0.7f)
)

val UchqurShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun UchqurTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) UchqurDarkColorScheme else UchqurLightColorScheme
    // Enforce Uyghur RTL layout direction across the entire app
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = UchqurShapes,
            content = content
        )
    }
}
