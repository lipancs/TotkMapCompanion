package com.totkcompanion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val TotkTeal = Color(0xFF7DD3C7)
val TotkGold = Color(0xFFE4C36A)
val TotkBackground = Color(0xFF101418)
val TotkSurface = Color(0xFF161B20)
val TotkSurfaceVariant = Color(0xFF222A30)
val TotkDanger = Color(0xFFFFB4AB)

private val DarkColors = darkColorScheme(
    primary = TotkTeal,
    onPrimary = Color(0xFF003733),
    primaryContainer = Color(0xFF1F4B46),
    onPrimaryContainer = Color(0xFFA7F3E7),
    secondary = TotkGold,
    onSecondary = Color(0xFF3B2F00),
    secondaryContainer = Color(0xFF4B3E12),
    onSecondaryContainer = Color(0xFFFFE08A),
    tertiary = Color(0xFFB7C8FF),
    onTertiary = Color(0xFF1B2B5B),
    background = TotkBackground,
    onBackground = Color(0xFFE1E3E5),
    surface = TotkSurface,
    onSurface = Color(0xFFE1E3E5),
    surfaceVariant = TotkSurfaceVariant,
    onSurfaceVariant = Color(0xFFC0C8CE),
    error = TotkDanger,
    onError = Color(0xFF690005),
    outline = Color(0xFF8A9299),
)

@Composable
fun TotkCompanionTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = Typography(),
        content = content,
    )
}
