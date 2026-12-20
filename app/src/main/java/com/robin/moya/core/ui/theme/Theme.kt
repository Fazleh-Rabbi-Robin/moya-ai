package com.robin.moya.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MoyaBg = Color(0xFF0A0A0F)
val MoyaSurface = Color(0xFF14141B)
val MoyaSurfaceHigh = Color(0xFF1C1C26)
val MoyaPrimary = Color(0xFF7C5CFF)
val MoyaCyan = Color(0xFF3DD5F3)
val MoyaText = Color(0xFFF2F2F7)
val MoyaTextDim = Color(0xFF9A9AAE)
val MoyaOk = Color(0xFF4ADE80)
val MoyaWarn = Color(0xFFFBBF24)
val MoyaError = Color(0xFFF87171)

private val MoyaColorScheme = darkColorScheme(
    primary = MoyaPrimary,
    onPrimary = Color.White,
    secondary = MoyaCyan,
    background = MoyaBg,
    onBackground = MoyaText,
    surface = MoyaSurface,
    onSurface = MoyaText,
    surfaceVariant = MoyaSurfaceHigh,
    onSurfaceVariant = MoyaTextDim,
    error = MoyaError,
)

@Composable
fun MoyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MoyaColorScheme, content = content)
}
