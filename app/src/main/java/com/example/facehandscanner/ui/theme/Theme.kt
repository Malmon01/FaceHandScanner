package com.example.facehandscanner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Explicit foreground/background pairs keep every screen readable, independent of wallpaper.
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF), onPrimary = Color(0xFF241044),
    primaryContainer = Color(0xFF453264), onPrimaryContainer = Color(0xFFF0E5FF),
    secondary = Color(0xFFCAC4D8), onSecondary = Color(0xFF292536),
    secondaryContainer = Color(0xFF403B4D), onSecondaryContainer = Color(0xFFF0EAF8),
    tertiary = Color(0xFF8ED9B0), onTertiary = Color(0xFF003921),
    background = Color(0xFF121016), onBackground = Color(0xFFF6F2FA),
    surface = Color(0xFF18151E), onSurface = Color(0xFFF6F2FA),
    surfaceVariant = Color(0xFF302B39), onSurfaceVariant = Color(0xFFD4CDDE),
    outline = Color(0xFFA79DB7),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF583589), onPrimary = Color.White,
    primaryContainer = Color(0xFFEBDDFF), onPrimaryContainer = Color(0xFF241044),
    secondary = Color(0xFF575064), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8E0F0), onSecondaryContainer = Color(0xFF292536),
    tertiary = Color(0xFF14653D), onTertiary = Color.White,
    background = Color(0xFFFCF9FF), onBackground = Color(0xFF201B27),
    surface = Color(0xFFFCF9FF), onSurface = Color(0xFF201B27),
    surfaceVariant = Color(0xFFECE6F2), onSurfaceVariant = Color(0xFF4E465A),
    outline = Color(0xFF766A84),
    error = Color(0xFFAA231C), onError = Color.White
)

@Composable
fun FaceHandScannerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        content = content
    )
}
