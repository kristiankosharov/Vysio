package com.vysio.ui.theme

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

private val LightColors = lightColorScheme(
    primary = Color(0xFF4A2FD6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5DEFF),
    onPrimaryContainer = Color(0xFF170065),
    secondary = Color(0xFFC21E6B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E6),
    onSecondaryContainer = Color(0xFF3E0021),
    tertiary = Color(0xFF006B5F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFF9EF2E2),
    onTertiaryContainer = Color(0xFF00201C),
    background = Color(0xFFF6F4FF),
    onBackground = Color(0xFF1B1830),
    surface = Color(0xFFF6F4FF),
    onSurface = Color(0xFF1B1830),
    surfaceVariant = Color(0xFFE7E2F7),
    onSurfaceVariant = Color(0xFF4A4560),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F4FF),
    surfaceContainer = Color(0xFFF1EDFC),
    surfaceContainerHigh = Color(0xFFEBE6FA),
    surfaceContainerHighest = Color(0xFFE5E0F5),
    outline = Color(0xFF7A7591),
    outlineVariant = Color(0xFFCBC4E0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9A6FF),
    onPrimary = Color(0xFF2A0F8C),
    primaryContainer = Color(0xFF3D22C0),
    onPrimaryContainer = Color(0xFFE5DEFF),
    secondary = Color(0xFFFFB0CC),
    onSecondary = Color(0xFF5E1134),
    secondaryContainer = Color(0xFF7D2950),
    onSecondaryContainer = Color(0xFFFFD9E6),
    tertiary = Color(0xFF7CDCCB),
    onTertiary = Color(0xFF003731),
    tertiaryContainer = Color(0xFF005047),
    onTertiaryContainer = Color(0xFF9EF2E2),
    background = Color(0xFF0E0B1F),
    onBackground = Color(0xFFE7E1F8),
    surface = Color(0xFF0E0B1F),
    onSurface = Color(0xFFE7E1F8),
    surfaceVariant = Color(0xFF2C2645),
    onSurfaceVariant = Color(0xFFCAC3DF),
    surfaceContainerLowest = Color(0xFF17132C),
    surfaceContainerLow = Color(0xFF1A1631),
    surfaceContainer = Color(0xFF1F1A38),
    surfaceContainerHigh = Color(0xFF282141),
    surfaceContainerHighest = Color(0xFF312A4C),
    outline = Color(0xFF948DAA),
    outlineVariant = Color(0xFF49435F),
)

@Composable
fun VysioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Off by default: the brand colours are the point. Turn on to follow the wallpaper (Android 12+).
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
