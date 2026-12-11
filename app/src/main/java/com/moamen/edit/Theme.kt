package com.moamen.edit

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Bg = Color(0xFF0E0B16)
val Surface1 = Color(0xFF171325)
val Surface2 = Color(0xFF221C34)
val Surface3 = Color(0xFF2E2645)
val Gold = Color(0xFFFFC65C)
val GoldDeep = Color(0xFFEF9F1C)
val Violet = Color(0xFF7C5CFF)
val TextMain = Color(0xFFF3EFFF)
val TextMuted = Color(0xFFA79FC4)
val Danger = Color(0xFFFF6B6B)

private val scheme = darkColorScheme(
    primary = Gold,
    onPrimary = Color(0xFF2A1A00),
    primaryContainer = Surface2,
    onPrimaryContainer = Gold,
    secondary = Violet,
    onSecondary = Color.White,
    background = Bg,
    onBackground = TextMain,
    surface = Surface1,
    onSurface = TextMain,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextMuted,
    error = Danger,
    outline = Color(0xFF3A3252)
)

private val typo = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 15.sp),
    bodySmall = TextStyle(fontSize = 13.sp),
    labelSmall = TextStyle(fontSize = 11.sp)
)

@Composable
fun MoamenTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typo, content = content)
}
