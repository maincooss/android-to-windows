package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = Color(0xFF02201B),
    primaryContainer = SignalCyanContainer,
    onPrimaryContainer = SignalCyanBright,
    secondary = SignalAmber,
    onSecondary = Color(0xFF281900),
    secondaryContainer = SignalAmberContainer,
    onSecondaryContainer = SignalAmber,
    tertiary = SignalIndigo,
    onTertiary = Color(0xFF0B1437),
    tertiaryContainer = SignalIndigoContainer,
    onTertiaryContainer = Color(0xFFDDE3FF),
    error = SignalCoral,
    onError = Color(0xFF2F0507),
    errorContainer = SignalCoralContainer,
    onErrorContainer = Color(0xFFFFB4B6),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = Color(0xFF11151B),
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle
)

private val LightColorScheme = lightColorScheme(
    primary = AlumTeal,
    onPrimary = Color.White,
    primaryContainer = AlumTealContainer,
    onPrimaryContainer = Color(0xFF003B32),
    secondary = AlumAmber,
    onSecondary = Color.White,
    secondaryContainer = AlumAmberContainer,
    onSecondaryContainer = Color(0xFF422500),
    tertiary = AlumIndigo,
    onTertiary = Color.White,
    tertiaryContainer = AlumIndigoContainer,
    onTertiaryContainer = Color(0xFF12236E),
    error = AlumCoral,
    onError = Color.White,
    errorContainer = AlumCoralContainer,
    onErrorContainer = Color(0xFF410004),
    background = AlumBg,
    onBackground = AlumTextPrimary,
    surface = AlumSurface,
    onSurface = AlumTextPrimary,
    surfaceVariant = AlumSurfaceHigh,
    onSurfaceVariant = AlumTextSecondary,
    surfaceContainerLowest = AlumBg,
    surfaceContainerLow = Color(0xFFF6F8FB),
    surfaceContainer = AlumSurface,
    surfaceContainerHigh = AlumSurfaceHigh,
    surfaceContainerHighest = AlumSurfaceHighest,
    outline = AlumOutline,
    outlineVariant = AlumOutlineSubtle
)

private val LanPadShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Immutable
data class ConsoleColors(
    val trackpadSurface: Color,
    val trackpadGridDot: Color,
    val keycapTop: Color,
    val keycapBottom: Color,
    val onlineGreen: Color,
    val tcpAmber: Color,
    val udpCyan: Color,
    val hybridIndigo: Color,
    val dangerRed: Color,
    val subtleDivider: Color
)

private val DarkConsoleColors = ConsoleColors(
    trackpadSurface = Color(0xFF11151C),
    trackpadGridDot = Color(0xFF283242),
    keycapTop = Color(0xFF222A36),
    keycapBottom = Color(0xFF171D26),
    onlineGreen = SignalEmerald,
    tcpAmber = SignalAmber,
    udpCyan = SignalCyan,
    hybridIndigo = SignalIndigo,
    dangerRed = SignalCoral,
    subtleDivider = Color(0xFF212936)
)

private val LightConsoleColors = ConsoleColors(
    trackpadSurface = Color(0xFFE9EEF5),
    trackpadGridDot = Color(0xFFBDC8D8),
    keycapTop = Color(0xFFFFFFFF),
    keycapBottom = Color(0xFFF2F5F9),
    onlineGreen = Color(0xFF059669),
    tcpAmber = AlumAmber,
    udpCyan = AlumTeal,
    hybridIndigo = AlumIndigo,
    dangerRed = AlumCoral,
    subtleDivider = Color(0xFFD8E0EC)
)

val LocalConsoleColors = staticCompositionLocalOf { DarkConsoleColors }

@Composable
fun LanPadTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val consoleColors = if (darkTheme) DarkConsoleColors else LightConsoleColors

    CompositionLocalProvider(LocalConsoleColors provides consoleColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LanPadTypography,
            shapes = LanPadShapes,
            content = content
        )
    }
}
