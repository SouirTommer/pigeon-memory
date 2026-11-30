package com.tommer.pigeonmemory.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Material 3 Expressive（material3 1.5.0 官方庫）：MaterialExpressiveTheme + 彈性動效 MotionScheme.expressive()。
// API 31+（Android 12+）跟隨使用者桌布動態取色（Material You）；
// 低於 API 31 時回退到固定種子色（石板藍 primary + 暖琥珀 tertiary）。
private val PigeonTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp)
)

private val PigeonShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val SeedLight = lightColorScheme(
    primary = Color(0xFF2F6DB3),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E9F8),
    onPrimaryContainer = Color(0xFF0A2C4E),
    secondary = Color(0xFF5A6B7D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE4EC),
    onSecondaryContainer = Color(0xFF16232F),
    tertiary = Color(0xFFB26A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3B8),
    onTertiaryContainer = Color(0xFF3A2400),
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF141A21),
    surface = Color(0xFFF7F9FC),
    onSurface = Color(0xFF141A21),
    surfaceVariant = Color(0xFFE3EAF1),
    onSurfaceVariant = Color(0xFF43536A),
    outline = Color(0xFF8A9BAE),
    outlineVariant = Color(0xFFC9D5E1),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF1F5F9),
    surfaceContainer = Color(0xFFEAF0F6),
    surfaceContainerHigh = Color(0xFFE1EAF2),
    surfaceContainerHighest = Color(0xFFD8E3EE),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B)
)

private val SeedDark = darkColorScheme(
    primary = Color(0xFF8FC3F2),
    onPrimary = Color(0xFF06325E),
    primaryContainer = Color(0xFF1D4E79),
    onPrimaryContainer = Color(0xFFD8E9F8),
    secondary = Color(0xFFB7C7D9),
    onSecondary = Color(0xFF22303F),
    secondaryContainer = Color(0xFF36475B),
    onSecondaryContainer = Color(0xFFDCE4EC),
    tertiary = Color(0xFFFFC46B),
    onTertiary = Color(0xFF3A2400),
    tertiaryContainer = Color(0xFF6B4700),
    onTertiaryContainer = Color(0xFFFFE3B8),
    background = Color(0xFF0D1117),
    onBackground = Color(0xFFE6EDF3),
    surface = Color(0xFF0D1117),
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = Color(0xFF2A3644),
    onSurfaceVariant = Color(0xFFB9C7D4),
    outline = Color(0xFF63758A),
    outlineVariant = Color(0xFF3A4757),
    surfaceContainerLowest = Color(0xFF090D12),
    surfaceContainerLow = Color(0xFF141B24),
    surfaceContainer = Color(0xFF18212C),
    surfaceContainerHigh = Color(0xFF202B38),
    surfaceContainerHighest = Color(0xFF283646),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

@Composable
fun PigeonTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme: ColorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SeedDark
        else -> SeedLight
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = PigeonTypography,
        shapes = PigeonShapes,
        content = content
    )
}
