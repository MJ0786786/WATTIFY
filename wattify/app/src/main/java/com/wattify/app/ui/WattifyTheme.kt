package com.wattify.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Lime = Color(0xFFC5F36C)
private val Ink = Color(0xFF171A16)
private val Paper = Color(0xFFF4F5F1)

@Composable
fun WattifyTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) {
        "light" -> false
        "dark", "amoled" -> true
        else -> isSystemInDarkTheme()
    }
    val colors = if (dark) {
        val bg = if (theme == "amoled") Color.Black else Color(0xFF111310)
        darkColorScheme(
            primary = Lime,
            onPrimary = Ink,
            secondary = Color(0xFFB6C69A),
            background = bg,
            onBackground = Color(0xFFE8EAE3),
            surface = if (theme == "amoled") Color(0xFF090A08) else Color(0xFF191C17),
            onSurface = Color(0xFFE8EAE3),
            surfaceVariant = if (theme == "amoled") Color(0xFF151714) else Color(0xFF232720),
            onSurfaceVariant = Color(0xFFB8BDB2),
            outline = Color(0xFF41463B)
        )
    } else {
        lightColorScheme(
            primary = Color(0xFF52781E),
            onPrimary = Color.White,
            secondary = Color(0xFF61724B),
            background = Paper,
            onBackground = Ink,
            surface = Color.White,
            onSurface = Ink,
            surfaceVariant = Color(0xFFE9EBE4),
            onSurfaceVariant = Color(0xFF60655B),
            outline = Color(0xFFD5D9CF)
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
