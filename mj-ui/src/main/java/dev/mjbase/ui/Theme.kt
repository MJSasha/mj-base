package dev.mjbase.ui

import dev.mjbase.foundation.MjDimensions

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val WatchMint = Color(0xFF31F5C8)
private val DarkBackground = Color(0xFF161622)
private val DarkSurface = Color(0xFF222232)
private val DarkHigh = Color(0xFF2B2C40)
private val DarkInk = Color(0xFFF4F4FA)
private val LightBackground = Color(0xFFF7F9F8)
private val LightSurface = Color(0xFFECF0EF)
private val LightHigh = Color(0xFFE0E8E5)
private val LightInk = Color(0xFF172420)
private val DeepGreen = Color(0xFF00674F)

private val WatchDark = darkColorScheme(
    primary = WatchMint,
    onPrimary = DarkBackground,
    primaryContainer = Color(0xFF06543F),
    onPrimaryContainer = WatchMint,
    secondary = WatchMint,
    onSecondary = DarkBackground,
    secondaryContainer = DarkHigh,
    onSecondaryContainer = DarkInk,
    tertiary = Color(0xFF73E6F2),
    onTertiary = DarkBackground,
    tertiaryContainer = Color(0xFF19404A),
    onTertiaryContainer = Color(0xFF73E6F2),
    background = DarkBackground,
    surface = DarkSurface,
    surfaceVariant = DarkHigh,
    surfaceTint = WatchMint,
    surfaceContainer = DarkSurface,
    surfaceContainerLow = DarkSurface,
    surfaceContainerHigh = DarkHigh,
    surfaceContainerHighest = DarkHigh,
    surfaceContainerLowest = DarkBackground,
    onSurface = DarkInk,
    onBackground = DarkInk,
    onSurfaceVariant = Color(0xFFB6BACD),
    outline = Color(0xFF777A92),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)
private val WatchLight = lightColorScheme(
    primary = DeepGreen,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F5E5),
    onPrimaryContainer = DeepGreen,
    secondary = DeepGreen,
    onSecondary = Color.White,
    secondaryContainer = LightHigh,
    onSecondaryContainer = LightInk,
    tertiary = Color(0xFF006273),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1F2F6),
    onTertiaryContainer = Color(0xFF006273),
    background = LightBackground,
    surface = LightSurface,
    surfaceVariant = LightHigh,
    surfaceTint = DeepGreen,
    surfaceContainer = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainerHigh = LightHigh,
    surfaceContainerHighest = LightHigh,
    surfaceContainerLowest = LightBackground,
    onSurface = LightInk,
    onBackground = LightInk,
    onSurfaceVariant = Color(0xFF455650),
    outline = Color(0xFF64776F),
    error = Color(0xFFA32323),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)
private val MjShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(MjDimensions.MEDIUM_CORNER_RADIUS_DP.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
private val MjTypography = Typography(
    headlineLarge = mjTextStyle(34, 40, FontWeight.Bold),
    headlineMedium = mjTextStyle(28, 36, FontWeight.Bold),
    titleLarge = mjTextStyle(22, 28, FontWeight.Bold),
    titleMedium = mjTextStyle(18, 24, FontWeight.Medium),
    bodyLarge = mjTextStyle(16, 24),
    bodyMedium = mjTextStyle(14, 20),
    bodySmall = mjTextStyle(12, 16),
    labelLarge = mjTextStyle(14, 20, FontWeight.Medium),
)

private fun mjTextStyle(size: Int, height: Int, weight: FontWeight? = null) = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = height.sp,
)

enum class MjThemeMode { System, Light, Dark }

object MjDefaults {
    val lightColorScheme: ColorScheme = WatchLight
    val darkColorScheme: ColorScheme = WatchDark
    val minimumTarget = MjDimensions.MIN_TOUCH_TARGET_DP.dp
    val primaryActionHeight = MjDimensions.PRIMARY_ACTION_HEIGHT_DP.dp
    val screenWidth = MjDimensions.CONTENT_MAX_WIDTH_DP.dp
    val compactWidth = 600.dp
    val expandedWidth = 840.dp
}

@Composable
fun MjTheme(
    mode: MjThemeMode = MjThemeMode.System,
    lightColors: ColorScheme = MjDefaults.lightColorScheme,
    darkColors: ColorScheme = MjDefaults.darkColorScheme,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        MjThemeMode.System -> isSystemInDarkTheme()
        MjThemeMode.Light -> false
        MjThemeMode.Dark -> true
    }
    MaterialTheme(
        colorScheme = if (dark) darkColors else lightColors,
        typography = MjTypography,
        shapes = MjShapes,
        content = content,
    )
}
