package com.nbhunter.allconverter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

private val LightColors = lightColorScheme(
    primary = Color(0xFF006B5E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB8F2E5),
    onPrimaryContainer = Color(0xFF00201B),
    secondary = Color(0xFF50616D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4E5F0),
    onSecondaryContainer = Color(0xFF0D1D27),
    tertiary = Color(0xFF695B86),
    background = Color(0xFFF4F7F6),
    surface = Color(0xFFF9FBFA),
    surfaceVariant = Color(0xFFE0E9E6),
    outline = Color(0xFF6F7A77),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7BDCC8),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005145),
    onPrimaryContainer = Color(0xFFB8F2E5),
    secondary = Color(0xFFB8C9D4),
    onSecondary = Color(0xFF23333D),
    secondaryContainer = Color(0xFF394A55),
    onSecondaryContainer = Color(0xFFD4E5F0),
    tertiary = Color(0xFFD3C0F1),
    background = Color(0xFF0D1518),
    surface = Color(0xFF141F22),
    surfaceVariant = Color(0xFF273538),
    outline = Color(0xFF879492),
)

private val AppTypography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
        headlineMedium = base.headlineMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold),
        titleLarge = base.titleLarge.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun AllConverterTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
