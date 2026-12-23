package com.railfinder.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.railfinder.domain.model.TrainLivery

@Immutable
data class LiveryPalette(
    val livery: TrainLivery,
    val isDark: Boolean,
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val surfaceToken: Color,
    val nightGlow: Color,
    val backdropTop: Color,
    val backdropBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val glassTint: Color,
    val glassEdge: Color,
    val onTimeColor: Color,
    val delayMinorColor: Color,
    val delayHighColor: Color
)

fun TrainLivery.toPalette(isDark: Boolean): LiveryPalette {
    val primary = Color(primaryColorHex)
    val secondary = Color(secondaryColorHex)
    val accent = Color(accentColorHex ?: primaryColorHex)
    val surfaceToken = Color(surfaceColorHex)
    val nightGlow = Color(nightGlowHex)

    return if (isDark) {
        val baseDark = Color(glassColorHex ?: 0xFF10141A)
        LiveryPalette(
            livery = this,
            isDark = true,
            primary = primary,
            secondary = secondary,
            accent = accent,
            surfaceToken = surfaceToken,
            nightGlow = nightGlow,
            backdropTop = blendColors(baseDark, primary, 0.24f),
            backdropBottom = Color(0xFF0A0D12),
            orbPrimary = primary.copy(alpha = 0.42f),
            orbSecondary = nightGlow.copy(alpha = 0.22f),
            inkPrimary = Color(0xFFF5F7FA),
            inkSecondary = Color(0xFFB8C2CE),
            glassTint = Color(glassColorHex ?: 0xFF181E26).copy(alpha = 0.46f),
            glassEdge = nightGlow.copy(alpha = 0.30f),
            onTimeColor = Color(0xFF4ADE80),
            delayMinorColor = Color(0xFFFBBF24),
            delayHighColor = Color(0xFFF87171)
        )
    } else {
        LiveryPalette(
            livery = this,
            isDark = false,
            primary = primary,
            secondary = secondary,
            accent = accent,
            surfaceToken = surfaceToken,
            nightGlow = nightGlow,
            backdropTop = blendColors(Color(0xFFF3F6FA), primary, 0.14f),
            backdropBottom = blendColors(Color(0xFFE7EDF5), surfaceToken, 0.28f),
            orbPrimary = primary.copy(alpha = 0.26f),
            orbSecondary = secondary.copy(alpha = 0.32f),
            inkPrimary = Color(0xFF121822),
            inkSecondary = Color(0xFF4B5668),
            glassTint = Color.White.copy(alpha = 0.42f),
            glassEdge = Color.White.copy(alpha = 0.65f),
            onTimeColor = Color(0xFF15803D),
            delayMinorColor = Color(0xFFB45309),
            delayHighColor = Color(0xFFB91C1C)
        )
    }
}

private fun blendColors(first: Color, second: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    val inv = 1f - t
    return Color(
        red = first.red * inv + second.red * t,
        green = first.green * inv + second.green * t,
        blue = first.blue * inv + second.blue * t,
        alpha = 1f
    )
}

val LocalLiveryPalette = staticCompositionLocalOf {
    TrainLivery.VANDE_BHARAT.toPalette(isDark = false)
}

private val RailTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun RailFinderTheme(
    livery: TrainLivery,
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val palette = livery.toPalette(isDark = darkTheme)
    val colorScheme: ColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.nightGlow,
            onPrimary = Color(0xFF0E141B),
            secondary = palette.primary,
            onSecondary = Color.White,
            tertiary = palette.accent,
            background = palette.backdropBottom,
            onBackground = palette.inkPrimary,
            surface = Color(0xFF151B24),
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = Color.White,
            secondary = palette.accent,
            onSecondary = Color.White,
            tertiary = palette.secondary,
            background = palette.backdropTop,
            onBackground = palette.inkPrimary,
            surface = Color(0xFFF9FBFD),
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary
        )
    }

    CompositionLocalProvider(LocalLiveryPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RailTypography,
            content = content
        )
    }
}
