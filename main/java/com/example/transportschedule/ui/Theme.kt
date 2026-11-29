package com.example.transportschedule.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF00695C),
    secondary = Color(0xFF455A64),
    tertiary = Color(0xFFEF6C00)
)
private val Dark = darkColorScheme(
    primary = Color(0xFF80CBC4),
    secondary = Color(0xFFB0BEC5),
    tertiary = Color(0xFFFFB74D)
)

@Composable
fun TransportTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
