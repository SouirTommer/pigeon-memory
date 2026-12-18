package com.tommer.pigeonmemory.ui

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tommer.pigeonmemory.R

// Material 3 Expressive（material3 1.5.0 官方庫）：MaterialExpressiveTheme + 彈性動效 MotionScheme.expressive()。
// API 31+（Android 12+）跟隨使用者桌布動態取色（Material You）；
// 低於 API 31 時回退到固定種子色（石板藍 primary + 暖琥珀 tertiary）。
private val PigeonTypography = Typography(
    displayLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 60.sp, lineHeight = 68.sp, letterSpacing = (-0.25).sp),
    displayMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 48.sp, lineHeight = 56.sp),
    displaySmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 38.sp, lineHeight = 46.sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 42.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 38.sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 24.sp, letterSpacing = 0.15.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.5.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.25.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.5.sp)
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
    inversePrimary = Color(0xFF8FC3F2),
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
    surfaceTint = Color(0xFF2F6DB3),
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
    inversePrimary = Color(0xFF2F6DB3),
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
    surfaceTint = Color(0xFF8FC3F2),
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

data class AccentOption(
    val key: String,
    @StringRes val nameRes: Int,
    val swatch: Color
)

val AccentOptions = listOf(
    AccentOption("blue", R.string.accent_blue, Color(0xFF2196F3)),
    AccentOption("teal", R.string.accent_teal, Color(0xFF009688)),
    AccentOption("green", R.string.accent_green, Color(0xFF4CAF50)),
    AccentOption("purple", R.string.accent_purple, Color(0xFF9C27B0)),
    AccentOption("pink", R.string.accent_pink, Color(0xFFE91E63)),
    AccentOption("orange", R.string.accent_orange, Color(0xFFFF9800)),
    AccentOption("red", R.string.accent_red, Color(0xFFF44336)),
    AccentOption("yellow", R.string.accent_yellow, Color(0xFFFBC02D))
)

/**
 * 以指定強調色產生完整配色，替換 primary、secondary、tertiary 三組顏色，
 * 以及對應的 inversePrimary 與 surfaceTint。
 * surface、background、error 等顏色一律沿用種子配色。
 */
fun accentColorScheme(accentKey: String, dark: Boolean): ColorScheme {
    val base = if (dark) SeedDark else SeedLight
    fun tone(lightHex: Long, darkHex: Long): Color =
        Color(if (dark) darkHex else lightHex)

    return when (accentKey) {
        "teal" -> base.copy(
            primary = tone(0xFF00695C, 0xFF80D5C8),
            onPrimary = tone(0xFFFFFFFF, 0xFF00372F),
            primaryContainer = tone(0xFFB2DFDB, 0xFF004D40),
            onPrimaryContainer = tone(0xFF00201A, 0xFFB2DFDB),
            inversePrimary = tone(0xFF80D5C8, 0xFF00695C),
            secondary = tone(0xFF4A6360, 0xFFB0CCCA),
            onSecondary = tone(0xFFFFFFFF, 0xFF1B3532),
            secondaryContainer = tone(0xFFCCE8E4, 0xFF324B49),
            onSecondaryContainer = tone(0xFF051F1C, 0xFFCCE8E4),
            tertiary = tone(0xFF456179, 0xFFAFC9E8),
            onTertiary = tone(0xFFFFFFFF, 0xFF152F45),
            tertiaryContainer = tone(0xFFD7E4FF, 0xFF2C4961),
            onTertiaryContainer = tone(0xFF0A1C2E, 0xFFD7E4FF),
            surfaceTint = tone(0xFF00695C, 0xFF80D5C8)
        )
        "green" -> base.copy(
            primary = tone(0xFF2E6B2F, 0xFF8FD684),
            onPrimary = tone(0xFFFFFFFF, 0xFF00390A),
            primaryContainer = tone(0xFFB7F0A7, 0xFF18541E),
            onPrimaryContainer = tone(0xFF062105, 0xFFB7F0A7),
            inversePrimary = tone(0xFF8FD684, 0xFF2E6B2F),
            secondary = tone(0xFF52634E, 0xFFB9CCB2),
            onSecondary = tone(0xFFFFFFFF, 0xFF243422),
            secondaryContainer = tone(0xFFD5E8D0, 0xFF3A4B37),
            onSecondaryContainer = tone(0xFF101F0E, 0xFFD5E8D0),
            tertiary = tone(0xFF38656A, 0xFFA0CED4),
            onTertiary = tone(0xFFFFFFFF, 0xFF00363B),
            tertiaryContainer = tone(0xFFBCEBF0, 0xFF1E4D52),
            onTertiaryContainer = tone(0xFF001F23, 0xFFBCEBF0),
            surfaceTint = tone(0xFF2E6B2F, 0xFF8FD684)
        )
        "purple" -> base.copy(
            primary = tone(0xFF7450A5, 0xFFD9B9FF),
            onPrimary = tone(0xFFFFFFFF, 0xFF2E0B52),
            primaryContainer = tone(0xFFEEDBFF, 0xFF5B3785),
            onPrimaryContainer = tone(0xFF25005A, 0xFFEEDBFF),
            inversePrimary = tone(0xFFD9B9FF, 0xFF7450A5),
            secondary = tone(0xFF645A70, 0xFFCEC2DB),
            onSecondary = tone(0xFFFFFFFF, 0xFF332D3D),
            secondaryContainer = tone(0xFFEADDF1, 0xFF4A4254),
            onSecondaryContainer = tone(0xFF1F1727, 0xFFEADDF1),
            tertiary = tone(0xFF7E5263, 0xFFEFB8CC),
            onTertiary = tone(0xFFFFFFFF, 0xFF492535),
            tertiaryContainer = tone(0xFFFFD8E7, 0xFF63384A),
            onTertiaryContainer = tone(0xFF30101F, 0xFFFFD8E7),
            surfaceTint = tone(0xFF7450A5, 0xFFD9B9FF)
        )
        "pink" -> base.copy(
            primary = tone(0xFFAD3F72, 0xFFFFAFD0),
            onPrimary = tone(0xFFFFFFFF, 0xFF4B0A2B),
            primaryContainer = tone(0xFFFFD8E7, 0xFF7F294F),
            onPrimaryContainer = tone(0xFF3E001F, 0xFFFFD8E7),
            inversePrimary = tone(0xFFFFAFD0, 0xFFAD3F72),
            secondary = tone(0xFF74565F, 0xFFE3BDC5),
            onSecondary = tone(0xFFFFFFFF, 0xFF2A1520),
            secondaryContainer = tone(0xFFFCD9E2, 0xFF5B3F48),
            onSecondaryContainer = tone(0xFF28141C, 0xFFFCD9E2),
            tertiary = tone(0xFF7D563B, 0xFFF0BB98),
            onTertiary = tone(0xFFFFFFFF, 0xFF4A2813),
            tertiaryContainer = tone(0xFFFFDBC8, 0xFF653F2A),
            onTertiaryContainer = tone(0xFF311302, 0xFFFFDBC8),
            surfaceTint = tone(0xFFAD3F72, 0xFFFFAFD0)
        )
        "orange" -> base.copy(
            primary = tone(0xFF9A4A00, 0xFFFFB77A),
            onPrimary = tone(0xFFFFFFFF, 0xFF431200),
            primaryContainer = tone(0xFFFFDBC5, 0xFF713700),
            onPrimaryContainer = tone(0xFF321200, 0xFFFFDBC5),
            inversePrimary = tone(0xFFFFB77A, 0xFF9A4A00),
            secondary = tone(0xFF765847, 0xFFE5BFA9),
            onSecondary = tone(0xFFFFFFFF, 0xFF432B1B),
            secondaryContainer = tone(0xFFFFDBC9, 0xFF5D402E),
            onSecondaryContainer = tone(0xFF2C160B, 0xFFFFDBC9),
            tertiary = tone(0xFF646031, 0xFFCFCA8A),
            onTertiary = tone(0xFFFFFFFF, 0xFF333107),
            tertiaryContainer = tone(0xFFECE6B0, 0xFF4B491B),
            onTertiaryContainer = tone(0xFF1E1C00, 0xFFECE6B0),
            surfaceTint = tone(0xFF9A4A00, 0xFFFFB77A)
        )
        "red" -> base.copy(
            primary = tone(0xFFBA1A1A, 0xFFFFB4AB),
            onPrimary = tone(0xFFFFFFFF, 0xFF690005),
            primaryContainer = tone(0xFFFFDAD6, 0xFF93000A),
            onPrimaryContainer = tone(0xFF410002, 0xFFFFDAD6),
            inversePrimary = tone(0xFFFFB4AB, 0xFFBA1A1A),
            secondary = tone(0xFF775653, 0xFFE7BDB8),
            onSecondary = tone(0xFFFFFFFF, 0xFF442926),
            secondaryContainer = tone(0xFFFFDAD6, 0xFF5D3F3C),
            onSecondaryContainer = tone(0xFF2C1513, 0xFFFFDAD6),
            tertiary = tone(0xFF715B2E, 0xFFE0C38D),
            onTertiary = tone(0xFFFFFFFF, 0xFF402D00),
            tertiaryContainer = tone(0xFFFDE1A6, 0xFF584419),
            onTertiaryContainer = tone(0xFF261900, 0xFFFDE1A6),
            surfaceTint = tone(0xFFBA1A1A, 0xFFFFB4AB)
        )
        "yellow" -> base.copy(
            primary = tone(0xFF6D5E00, 0xFFE7C349),
            onPrimary = tone(0xFFFFFFFF, 0xFF393000),
            primaryContainer = tone(0xFFFFEA6B, 0xFF544600),
            onPrimaryContainer = tone(0xFF221B00, 0xFFFFEA6B),
            inversePrimary = tone(0xFFE7C349, 0xFF6D5E00),
            secondary = tone(0xFF665F3F, 0xFFD0C6A0),
            onSecondary = tone(0xFFFFFFFF, 0xFF353015),
            secondaryContainer = tone(0xFFEDE3B8, 0xFF4D462A),
            onSecondaryContainer = tone(0xFF201C04, 0xFFEDE3B8),
            tertiary = tone(0xFF43664F, 0xFFA9D0B3),
            onTertiary = tone(0xFFFFFFFF, 0xFF113421),
            tertiaryContainer = tone(0xFFC5ECCE, 0xFF2C4D37),
            onTertiaryContainer = tone(0xFF002110, 0xFFC5ECCE),
            surfaceTint = tone(0xFF6D5E00, 0xFFE7C349)
        )
        else -> base
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PigeonTheme(
    darkTheme: Boolean,
    useDynamicColor: Boolean,
    accentColor: String,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colorScheme: ColorScheme = remember(darkTheme, useDynamicColor, accentColor, configuration) {
        when {
            useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            else -> accentColorScheme(accentColor, darkTheme)
        }
    }
    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        typography = PigeonTypography,
        shapes = PigeonShapes,
        content = content
    )
}
