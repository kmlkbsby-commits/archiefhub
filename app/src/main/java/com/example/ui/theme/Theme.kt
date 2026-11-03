package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = HeritageGoldLight,
    onPrimary = Color(0xFF140F03),
    primaryContainer = DarkContainerHighlight,
    onPrimaryContainer = HeritageGoldLight,
    secondary = ArchiveSlateLight,
    onSecondary = Color(0xFF0F1824),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextPrimary,
    tertiary = HeritageGold,
    onTertiary = Color(0xFF140F03),
    tertiaryContainer = Color(0xFF332712),
    onTertiaryContainer = HeritageGoldLight,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkGreyBorder,
    outlineVariant = Color(0xFF283648)
)

private val LightColorScheme = lightColorScheme(
    primary = ArchiveNavy,
    onPrimary = Color.White,
    primaryContainer = ArchiveSlatePale,
    onPrimaryContainer = ArchiveNavyDark,
    secondary = ArchiveSlate,
    onSecondary = Color.White,
    secondaryContainer = SoftContainerHighlight,
    onSecondaryContainer = ArchiveNavy,
    tertiary = HeritageGoldDark,
    onTertiary = Color.White,
    tertiaryContainer = HeritageGoldPale,
    onTertiaryContainer = Color(0xFF4A3405),
    background = SoftParchmentBg,
    onBackground = TextPrimary,
    surface = SoftCardSurface,
    onSurface = TextPrimary,
    surfaceVariant = SoftSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = SoftBorder,
    outlineVariant = Color(0xFFE2DDD3)
)

@Composable
fun ArchiefHubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Preserve editorial branded colors
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    ArchiefHubTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}
