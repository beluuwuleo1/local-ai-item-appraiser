package com.beluuwuleo.itemappraiser.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColors = lightColorScheme(
    primary = Color(0xFF46664F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E8D6),
    onPrimaryContainer = Color(0xFF122015),
    secondary = Color(0xFF59655A),
    background = Color(0xFFF5F7F1),
    surface = Color(0xFFF5F7F1),
    surfaceVariant = Color(0xFFE2E8DE),
    error = Color(0xFFBA1A1A),
)

@Composable
fun ItemAppraiserTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColors,
        content = content,
    )
}
