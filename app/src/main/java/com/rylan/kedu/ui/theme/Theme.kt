package com.rylan.kedu.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** 主色：沉稳的墨绿，贴近「年轮/刻度」的意象 */
private val Forest = Color(0xFF2E6B52)
private val ForestLight = Color(0xFF4A8F72)
private val Cream = Color(0xFFF7F5F0)
private val Ink = Color(0xFF1C1B1A)
private val Sand = Color(0xFFE8E2D6)

private val LightColors = lightColorScheme(
    primary = Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE8DC),
    onPrimaryContainer = Color(0xFF0C2B1E),
    secondary = ForestLight,
    onSecondary = Color.White,
    background = Cream,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Sand,
    onSurfaceVariant = Color(0xFF5C5750),
    outline = Color(0xFF8C877E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FC8A6),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF1F4F3C),
    onPrimaryContainer = Color(0xFFCFE8DC),
    secondary = Color(0xFF9FD4BB),
    onSecondary = Color(0xFF00382A),
    background = Color(0xFF14140F),
    onBackground = Color(0xFFE6E2DA),
    surface = Color(0xFF1D1D18),
    onSurface = Color(0xFFE6E2DA),
    surfaceVariant = Color(0xFF2B2B24),
    onSurfaceVariant = Color(0xFFB5B0A6),
    outline = Color(0xFF6E6A62),
)

/** 标签配色：8 种，索引取模使用 */
val TagColors = listOf(
    Color(0xFF4A8F72),
    Color(0xFF5B7CB8),
    Color(0xFFC4703E),
    Color(0xFF9B6BA8),
    Color(0xFFB8493F),
    Color(0xFFB08C2E),
    Color(0xFF3E8A96),
    Color(0xFF7A8A5C),
)

fun tagColor(index: Int): Color = TagColors[index.coerceAtLeast(0) % TagColors.size]

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 34.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp),
)

@Composable
fun KeduTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
