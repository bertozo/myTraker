package com.mytraker.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.mytraker.app.data.ThemeMode

private val Dark = darkColorScheme(
    primary = Color(0xFF8DE5CF), onPrimary = Color(0xFF06251E),
    primaryContainer = Color(0xFF1F4A40), onPrimaryContainer = Color(0xFFD5F7EE),
    secondaryContainer = Color(0xFF2C3A37), onSecondaryContainer = Color(0xFFDCEBE7),
    background = Color.Black, onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF161818), onSurface = Color(0xFFEDEDED),
    onSurfaceVariant = Color(0xFFB0B5B4),
    surfaceContainerLowest = Color(0xFF0C0D0D), surfaceContainerLow = Color(0xFF161818),
    surfaceContainer = Color(0xFF1C1F1F), surfaceContainerHigh = Color(0xFF252929),
    surfaceContainerHighest = Color(0xFF2F3434),
    outline = Color(0xFF5B6261), outlineVariant = Color(0xFF333838),
)

private val Light = lightColorScheme(
    primary = Color(0xFF12715E), onPrimary = Color.White,
    primaryContainer = Color(0xFFC6F0E4), onPrimaryContainer = Color(0xFF05352B),
    secondaryContainer = Color(0xFFDCEBE7), onSecondaryContainer = Color(0xFF1C322D),
    background = Color(0xFFF4F6F5), onBackground = Color(0xFF171A19),
    surface = Color.White, onSurface = Color(0xFF171A19),
    onSurfaceVariant = Color(0xFF555C5A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEFF2F1), surfaceContainerHigh = Color(0xFFE6EAE9),
    surfaceContainerHighest = Color(0xFFDDE2E0),
    outline = Color(0xFF8A918F), outlineVariant = Color(0xFFD3D9D7),
)

@Composable
fun isDark(mode: ThemeMode) = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun MyTrakerTheme(dark: Boolean, content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)

val Palette = listOf(
    0xFF64B5F6, 0xFF4DB6AC, 0xFF81C784, 0xFFF6C95C, 0xFFF7A35C, 0xFFEF7373,
    0xFFF08CB4, 0xFFB18FE0, 0xFF8290DC, 0xFF45C4D6, 0xFFA1887F, 0xFF8A9BA5,
).map { it.toInt() }

fun inkOn(c: Color) = if (c.luminance() > .18f) Color(0xFF101312) else Color.White
