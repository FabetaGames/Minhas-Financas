package com.fabeta.minhasfinancas.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val IncomeColor = Color(0xFF22A35A)
val ExpenseColor = Color(0xFFE5484D)

val CategoryPalette = listOf(
    Color(0xFF3A5BD9), Color(0xFF00A3A3), Color(0xFFF2994A), Color(0xFF9B51E0),
    Color(0xFFE5484D), Color(0xFF27AE60), Color(0xFFF2C94C), Color(0xFF8D99AE),
)

private val Light = lightColorScheme(
    primary = Color(0xFF3A5BD9),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE3FF),
    onPrimaryContainer = Color(0xFF0B1A5C),
    secondary = Color(0xFF00A3A3),
    secondaryContainer = Color(0xFFD5F4F2),
    onSecondaryContainer = Color(0xFF00403F),
    background = Color(0xFFF4F5FA),
    onBackground = Color(0xFF1A1C22),
    surface = Color(0xFFF4F5FA),
    onSurface = Color(0xFF1A1C22),
    surfaceVariant = Color(0xFFE3E6F0),
    onSurfaceVariant = Color(0xFF5B6070),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEDEFF6),
    surfaceContainerHigh = Color(0xFFE7E9F2),
    surfaceContainerHighest = Color(0xFFE1E4EE),
    outline = Color(0xFFC3C7D4),
    outlineVariant = Color(0xFFDDE0EA),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9BB0FF),
    onPrimary = Color(0xFF0B1A5C),
    primaryContainer = Color(0xFF2A44A8),
    onPrimaryContainer = Color(0xFFDDE3FF),
    secondary = Color(0xFF5FD6D0),
    secondaryContainer = Color(0xFF00504E),
    onSecondaryContainer = Color(0xFFD5F4F2),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE4E6ED),
    surface = Color(0xFF0F1115),
    onSurface = Color(0xFFE4E6ED),
    surfaceVariant = Color(0xFF2A2E38),
    onSurfaceVariant = Color(0xFFA9AEBD),
    surfaceContainerLowest = Color(0xFF0B0D10),
    surfaceContainerLow = Color(0xFF181B21),
    surfaceContainer = Color(0xFF1C1F26),
    surfaceContainerHigh = Color(0xFF23262E),
    surfaceContainerHighest = Color(0xFF2A2E37),
    outline = Color(0xFF4A4F5C),
    outlineVariant = Color(0xFF30343E),
)

@Composable
fun FinancasTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
