package com.morainet.mcos.android.demo

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Semantic colors for the management screens and developer console.
 *
 * Semantic accents (not just Material roles):
 * - [accent]  blue — primary CTA, "run", selection
 * - [info]    cyan — AI / info / run-event markers
 * - [warn]    amber — elevated permissions / warnings
 * - [danger]  red — errors / destructive actions
 */
object McosColor {
    val bg = Color(0xFFFFFFFF)
    val surface = Color(0xFFFFFFFF)
    val surfaceAlt = Color(0xFFF0F2F6)
    val console = Color(0xFF17141F)
    val consoleDim = Color(0xFF241F31)

    // Console foregrounds — tuned for the dark console surface (the light-theme
    // semantic accents above are too dim on 0xFF17141F to stay legible).
    val consoleFg = Color(0xFFB9B3D6)
    val consoleFgDim = Color(0xFF8B85AD)
    val consoleInfo = Color(0xFF22D3EE)
    val consoleWarn = Color(0xFFFBBF24)
    val consoleDanger = Color(0xFFF87171)
    val consoleSuccess = Color(0xFF2DD4BF)
    val border = Color(0xFFDCE0E8)

    val fg = Color(0xFF181B24)
    val fgMuted = Color(0xFF586175)

    // Semantic accents.
    val accent = Color(0xFF075CC8)
    val accentDeep = Color(0xFF173A69)
    val accentSoft = Color(0xFFE1ECFF)
    val onAccent = Color(0xFFFFFFFF)
    val info = Color(0xFF0E6E88)
    val warn = Color(0xFFB45309)
    val danger = Color(0xFFDC2626)
    val onDanger = Color(0xFFFFFFFF)
}

/** 4/8-based spacing rhythm. */
object McosSpace {
    val xs = 4.dp
    val sm = 6.dp
    val md = 8.dp
    val lg = 12.dp
    val xl = 16.dp
    val xxl = 20.dp
}

/** Corner-radius scale for cards, fields, and buttons. */
object McosRadius {
    val xs = 6.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 22.dp
    /** Fully-round — pills and the circular send button. */
    val pill = 50.dp
}

/**
 * Type scale for conversation text, navigation titles, and supporting labels.
 * Each role inherits the Android system font and follows system font scaling.
 */
private val McosTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.9).sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 31.sp, letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
)

/** Shape scale mapped from [McosRadius] so Material components round consistently. */
private val McosShapes = Shapes(
    extraSmall = RoundedCornerShape(McosRadius.xs),
    small = RoundedCornerShape(McosRadius.sm),
    medium = RoundedCornerShape(McosRadius.md),
    large = RoundedCornerShape(McosRadius.lg),
    extraLarge = RoundedCornerShape(McosRadius.xl),
)

internal val LocalMcosDarkTheme = staticCompositionLocalOf { false }

private val DarkWarning = Color(0xFFFFCF83)

internal val McosWarningColor: Color
    @Composable get() = if (LocalMcosDarkTheme.current) DarkWarning else McosColor.warn

internal val McosOutgoingBubble: Color
    @Composable get() = if (LocalMcosDarkTheme.current) Color(0xFF2257A6) else Color(0xFF1462C8)

private val McosDarkColors = darkColorScheme(
    primary = Color(0xFF83B5FF),
    onPrimary = Color(0xFF092850),
    primaryContainer = Color(0xFF263A58),
    onPrimaryContainer = Color(0xFFD8E9FF),
    secondary = Color(0xFF8AD8EB),
    tertiary = Color(0xFF81CFA3),
    onTertiary = Color(0xFF113424),
    background = Color(0xFF101216),
    onBackground = Color(0xFFF1F3F8),
    surface = Color(0xFF1A1D24),
    onSurface = Color(0xFFF1F3F8),
    surfaceVariant = Color(0xFF242A34),
    onSurfaceVariant = Color(0xFFB8C0CF),
    surfaceContainer = Color(0xFF151820),
    surfaceContainerHigh = Color(0xFF29303C),
    outline = Color(0xFF818B9F),
    outlineVariant = Color(0xFF353F50),
    error = Color(0xFFFFB4A9),
)

private val McosLightColors = lightColorScheme(
    primary = McosColor.accent,
    onPrimary = McosColor.onAccent,
    primaryContainer = McosColor.accentSoft,
    onPrimaryContainer = McosColor.accentDeep,
    secondary = McosColor.info,
    onSecondary = McosColor.onAccent,
    tertiary = Color(0xFF267745),
    onTertiary = McosColor.onAccent,
    background = McosColor.bg,
    onBackground = McosColor.fg,
    surface = McosColor.surface,
    onSurface = McosColor.fg,
    surfaceVariant = McosColor.surfaceAlt,
    onSurfaceVariant = McosColor.fgMuted,
    surfaceContainer = Color(0xFFF2F2F7),
    surfaceContainerHigh = Color(0xFFE9EDF5),
    outline = Color(0xFF737E90),
    outlineVariant = McosColor.border,
    error = McosColor.danger,
    onError = McosColor.onDanger,
)

@Composable
fun McosTheme(dark: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMcosDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) McosDarkColors else McosLightColors,
            typography = McosTypography,
            shapes = McosShapes,
            content = content,
        )
    }
}
