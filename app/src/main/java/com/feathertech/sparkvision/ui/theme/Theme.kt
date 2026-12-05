package com.feathertech.sparkvision.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val SparkBlack = Color(0xFF0A0A0C)
val SparkGraphite = Color(0xFF1C1C1E)
val SparkGlass = Color(0xCC1C1C1E)
val SparkSilver = Color(0xFFE8E8ED)
val SparkBlue = Color(0xFF6EB5FF)
val SparkBlueDim = Color(0xFF3A7BD5)
val SparkAccent = Color(0xFF64D2FF)
val SparkError = Color(0xFFFF6B6B)
val SparkSuccess = Color(0xFF30D158)

private val SparkDarkColorScheme = darkColorScheme(
    primary = SparkBlue,
    onPrimary = SparkBlack,
    secondary = SparkAccent,
    onSecondary = SparkBlack,
    background = SparkBlack,
    onBackground = SparkSilver,
    surface = SparkGraphite,
    onSurface = SparkSilver,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFFAEAEB2),
    error = SparkError,
    onError = SparkSilver
)

@Composable
fun SparkVisionTheme(
    darkTheme: Boolean = true, // Always dark spatial UI
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SparkDarkColorScheme,
        typography = SparkTypography,
        content = content
    )
}
