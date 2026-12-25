package com.vera.open.ui.theme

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
import com.vera.open.data.model.ThemeMode

val VeraEmerald = Color(0xFF4CDAC0)
val VeraEmeraldDeep = Color(0xFF006B5B)
val VeraAmber = Color(0xFFF4B23A)
val VeraCoral = Color(0xFFEF6C5B)
val VeraSky = Color(0xFF53B8F2)

private val DarkColors = darkColorScheme(
    primary = VeraEmerald,
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF0B4F46),
    onPrimaryContainer = Color(0xFFB5F7EA),
    secondary = VeraAmber,
    onSecondary = Color(0xFF3E2800),
    secondaryContainer = Color(0xFF5A3B00),
    onSecondaryContainer = Color(0xFFFFDFAA),
    tertiary = VeraSky,
    background = Color(0xFF091013),
    onBackground = Color(0xFFE7F0F2),
    surface = Color(0xFF0F181C),
    onSurface = Color(0xFFE7F0F2),
    surfaceVariant = Color(0xFF18252B),
    onSurfaceVariant = Color(0xFF9FB4BC),
    outline = Color(0xFF283A42),
    outlineVariant = Color(0xFF1E2D34),
    error = VeraCoral
)

private val LightColors = lightColorScheme(
    primary = VeraEmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F4EA),
    onPrimaryContainer = Color(0xFF00211B),
    secondary = Color(0xFFB27200),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5B8),
    onSecondaryContainer = Color(0xFF2A1900),
    tertiary = Color(0xFF006497),
    background = Color(0xFFF4F8F8),
    onBackground = Color(0xFF0D1B1F),
    surface = Color.White,
    onSurface = Color(0xFF0D1B1F),
    surfaceVariant = Color(0xFFE4ECEF),
    onSurfaceVariant = Color(0xFF455A63),
    outline = Color(0xFFB8C9CF),
    outlineVariant = Color(0xFFD9E4E8),
    error = Color(0xFFC63E2F)
)

private val VeraTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelLarge = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun VeraTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (isDark) DarkColors else LightColors,
        typography = VeraTypography,
        content = content
    )
}
