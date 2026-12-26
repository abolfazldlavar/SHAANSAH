package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ShaansahColorScheme = darkColorScheme(
    primary = PersianGold,
    onPrimary = ObsidianPanel,
    primaryContainer = PersianGoldDark,
    onPrimaryContainer = ParchmentText,
    secondary = TurquoiseRoyal,
    onSecondary = ParchmentText,
    secondaryContainer = LapisDeep,
    onSecondaryContainer = TurquoiseLight,
    tertiary = CrimsonBanner,
    onTertiary = ParchmentText,
    background = ObsidianPanel,
    onBackground = ParchmentText,
    surface = ObsidianSurface,
    onSurface = ParchmentText,
    surfaceVariant = BronzeSurface,
    onSurfaceVariant = SandstoneMuted,
    outline = BronzeBorder,
    error = RubyDanger,
    onError = ParchmentText
)

private val ShaansahShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

@Composable
fun ShaansahTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = ShaansahColorScheme,
            typography = Typography,
            shapes = ShaansahShapes,
            content = content
        )
    }
}
