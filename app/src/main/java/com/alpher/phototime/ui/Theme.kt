package com.alpher.phototime.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F6BFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE6FF),
    onPrimaryContainer = Color(0xFF00174A),
    secondary = Color(0xFF4F5563),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF14171C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14171C),
    surfaceVariant = Color(0xFFEDF0F5),
    onSurfaceVariant = Color(0xFF454B57),
    outline = Color(0xFFB9C0CC),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB8FF),
    onPrimary = Color(0xFF00246B),
    primaryContainer = Color(0xFF1B3E8F),
    onPrimaryContainer = Color(0xFFDDE6FF),
    secondary = Color(0xFFC2C7D4),
    onSecondary = Color(0xFF2B303B),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE6E8EE),
    surface = Color(0xFF181B21),
    onSurface = Color(0xFFE6E8EE),
    surfaceVariant = Color(0xFF23272F),
    onSurfaceVariant = Color(0xFFC2C7D4),
    outline = Color(0xFF4A505C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

/** 圆角统一一档：对话框 28、卡片 14、小控件 10 —— 比原来到处 4/8/10 混用更整齐 */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
