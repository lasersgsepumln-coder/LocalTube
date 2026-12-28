package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Obsidian & Royal Violet Palette for localTube
val ObsidianBlack = Color(0xFF06040A)
val ObsidianDeep = Color(0xFF0B0714)
val ObsidianSurface = Color(0xFF120C1F)
val ObsidianSurfaceElevated = Color(0xFF1A122C)
val ObsidianSurfaceHighest = Color(0xFF241A3D)
val ObsidianBorder = Color(0xFF2F2250)

val VioletPrimary = Color(0xFFA66CFF)
val VioletBright = Color(0xFFC59DFF)
val VioletDeep = Color(0xFF6B2CF5)
val VioletContainer = Color(0xFF2E1B5E)
val OnVioletContainer = Color(0xFFECE0FF)

val OrchidAccent = Color(0xFFE06BFF)
val OrchidContainer = Color(0xFF471654)
val CyanOffline = Color(0xFF39D2C0)
val CyanOfflineDark = Color(0xFF113836)
val EmeraldSuccess = Color(0xFF34D399)
val AmberWarning = Color(0xFFFBBF24)
val RoseError = Color(0xFFFF5C8A)

// Light mode crisp lavender palette
val LightBg = Color(0xFFF6F3FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFECE6F8)
val LightBorder = Color(0xFFD5C8EE)
val LightTextPrimary = Color(0xFF160E27)
val LightTextSecondary = Color(0xFF564971)

// Dark text hierarchy
val DarkTextPrimary = Color(0xFFF6F2FF)
val DarkTextSecondary = Color(0xFFB5A9D0)
val DarkTextTertiary = Color(0xFF81749F)

enum class AccentPreset(
    val key: String,
    val label: String,
    val primaryDark: Color,
    val secondaryDark: Color,
    val containerDark: Color,
    val primaryLight: Color,
    val containerLight: Color
) {
    VIOLET(
        key = "violet",
        label = "Violeta",
        primaryDark = Color(0xFFA66CFF),
        secondaryDark = Color(0xFFD6A4FF),
        containerDark = Color(0xFF2E1B5E),
        primaryLight = Color(0xFF6D28D9),
        containerLight = Color(0xFFEDE4FF)
    ),
    ORCHID(
        key = "orchid",
        label = "Orquídea",
        primaryDark = Color(0xFFE06BFF),
        secondaryDark = Color(0xFFF5A3FF),
        containerDark = Color(0xFF4A1859),
        primaryLight = Color(0xFFA21CAF),
        containerLight = Color(0xFFFAE8FF)
    ),
    ELECTRIC_INDIGO(
        key = "indigo",
        label = "Índigo",
        primaryDark = Color(0xFF7B8CFF),
        secondaryDark = Color(0xFFAAB5FF),
        containerDark = Color(0xFF1E2659),
        primaryLight = Color(0xFF4338CA),
        containerLight = Color(0xFFE0E7FF)
    ),
    CYAN(
        key = "cyan",
        label = "Cian",
        primaryDark = Color(0xFF38D9C0),
        secondaryDark = Color(0xFF8DF2E2),
        containerDark = Color(0xFF123F3C),
        primaryLight = Color(0xFF0F766E),
        containerLight = Color(0xFFCCFBF1)
    ),
    ROSE(
        key = "rose",
        label = "Neón Rosa",
        primaryDark = Color(0xFFFF6B9E),
        secondaryDark = Color(0xFFFFA3C2),
        containerDark = Color(0xFF4F182F),
        primaryLight = Color(0xFFBE185D),
        containerLight = Color(0xFFFCE7F3)
    ),
    AMBER(
        key = "amber",
        label = "Ámbar",
        primaryDark = Color(0xFFFFB547),
        secondaryDark = Color(0xFFFFD38C),
        containerDark = Color(0xFF4A2F0F),
        primaryLight = Color(0xFFB45309),
        containerLight = Color(0xFFFEF3C7)
    );

    companion object {
        fun fromKey(key: String): AccentPreset = entries.firstOrNull { it.key == key } ?: VIOLET
    }
}
