package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class LocalTubeStyleConfig(
    val isDark: Boolean = true,
    val glassEnabled: Boolean = true,
    val blurIntensity: Float = 0.65f,
    val cornerRadius: Dp = 18.dp,
    val backgroundKey: String = "obsidian",
    val animationsEnabled: Boolean = true,
    val logoVariant: String = "ring_play",
    val accentPreset: AccentPreset = AccentPreset.VIOLET
)

val LocalStyleConfig = staticCompositionLocalOf { LocalTubeStyleConfig() }

@Composable
fun LocalTubeTheme(
    themeMode: String = "dark",
    accentKey: String = "violet",
    glassEnabled: Boolean = true,
    blurIntensity: Float = 0.65f,
    cornerRadiusDp: Int = 18,
    backgroundKey: String = "obsidian",
    animationsEnabled: Boolean = true,
    logoVariant: String = "ring_play",
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode.lowercase()) {
        "light" -> false
        "auto" -> systemDark
        else -> true
    }
    val preset = AccentPreset.fromKey(accentKey)
    val clampedRadius = cornerRadiusDp.coerceIn(8, 28).dp

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = preset.primaryDark,
            onPrimary = Color(0xFF130626),
            primaryContainer = preset.containerDark,
            onPrimaryContainer = Color(0xFFF3EBFF),
            secondary = preset.secondaryDark,
            onSecondary = Color(0xFF1A0930),
            secondaryContainer = ObsidianSurfaceElevated,
            onSecondaryContainer = DarkTextPrimary,
            tertiary = CyanOffline,
            onTertiary = Color(0xFF042622),
            tertiaryContainer = CyanOfflineDark,
            onTertiaryContainer = Color(0xFFB3FFF3),
            background = when (backgroundKey) {
                "midnight" -> Color(0xFF050712)
                "nebula" -> Color(0xFF0A0415)
                "minimal" -> Color(0xFF09090D)
                else -> ObsidianBlack
            },
            onBackground = DarkTextPrimary,
            surface = ObsidianDeep,
            onSurface = DarkTextPrimary,
            surfaceVariant = ObsidianSurfaceElevated,
            onSurfaceVariant = DarkTextSecondary,
            surfaceContainerLowest = ObsidianBlack,
            surfaceContainerLow = ObsidianDeep,
            surfaceContainer = ObsidianSurface,
            surfaceContainerHigh = ObsidianSurfaceElevated,
            surfaceContainerHighest = ObsidianSurfaceHighest,
            outline = ObsidianBorder,
            outlineVariant = Color(0xFF23183C),
            error = RoseError,
            onError = Color(0xFF2B0010)
        )
    } else {
        lightColorScheme(
            primary = preset.primaryLight,
            onPrimary = Color.White,
            primaryContainer = preset.containerLight,
            onPrimaryContainer = LightTextPrimary,
            secondary = Color(0xFF7C3AED),
            onSecondary = Color.White,
            secondaryContainer = LightSurfaceVariant,
            onSecondaryContainer = LightTextPrimary,
            tertiary = Color(0xFF0D9488),
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFCCFBF1),
            onTertiaryContainer = Color(0xFF064E3B),
            background = LightBg,
            onBackground = LightTextPrimary,
            surface = LightSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightTextSecondary,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFBF9FF),
            surfaceContainer = LightSurface,
            surfaceContainerHigh = LightSurfaceVariant,
            surfaceContainerHighest = Color(0xFFE3DBF5),
            outline = LightBorder,
            outlineVariant = Color(0xFFE7E0F6),
            error = Color(0xFFE11D48),
            onError = Color.White
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape((clampedRadius * 0.4f).coerceAtLeast(4.dp)),
        small = RoundedCornerShape((clampedRadius * 0.65f).coerceAtLeast(6.dp)),
        medium = RoundedCornerShape(clampedRadius),
        large = RoundedCornerShape((clampedRadius * 1.15f).coerceAtMost(32.dp)),
        extraLarge = RoundedCornerShape((clampedRadius * 1.35f).coerceAtMost(36.dp))
    )

    val styleConfig = LocalTubeStyleConfig(
        isDark = useDark,
        glassEnabled = glassEnabled,
        blurIntensity = blurIntensity,
        cornerRadius = clampedRadius,
        backgroundKey = backgroundKey,
        animationsEnabled = animationsEnabled,
        logoVariant = logoVariant,
        accentPreset = preset
    )

    CompositionLocalProvider(LocalStyleConfig provides styleConfig) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LocalTubeTypography,
            shapes = shapes,
            content = content
        )
    }
}
