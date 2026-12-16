package com.jeromelegaspi.jlsai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val JlsIndigo = Color(0xFF6366F1)
val JlsPurple = Color(0xFFA855F7)
val JlsTeal = Color(0xFF14B8A6)

private val DarkColorScheme = darkColorScheme(
    primary = JlsIndigo,
    onPrimary = Color.White,
    secondary = JlsPurple,
    onSecondary = Color.White,
    tertiary = JlsTeal,
    background = Color(0xFF0F0F12),
    onBackground = Color(0xFFF4F4F6),
    surface = Color(0xFF17171C),
    onSurface = Color(0xFFF4F4F6),
    surfaceVariant = Color(0xFF23232B),
    onSurfaceVariant = Color(0xFFB4B4C2),
    outline = Color(0xFF343440)
)

private val LightColorScheme = lightColorScheme(
    primary = JlsIndigo,
    onPrimary = Color.White,
    secondary = JlsPurple,
    onSecondary = Color.White,
    tertiary = JlsTeal,
    background = Color(0xFFF8F9FC),
    onBackground = Color(0xFF111115),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111115),
    surfaceVariant = Color(0xFFECEEF5),
    onSurfaceVariant = Color(0xFF4B4E5C),
    outline = Color(0xFFD6DAE6)
)

@Composable
fun JlsAiTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
