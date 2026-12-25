package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AccentTheme

data class MojibVisualConfig(
    val glassAlpha: Float = 0.72f,
    val accentSecondary: Color = NeonViolet,
    val accentTertiary: Color = CyberBlue,
    val isPureBlack: Boolean = true
)

val LocalMojibVisualConfig = staticCompositionLocalOf { MojibVisualConfig() }

val MojibShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MojibVoiceTheme(
    accentTheme: AccentTheme = AccentTheme.ELECTRIC_CYAN,
    pureBlack: Boolean = true,
    glassIntensity: Float = 0.72f,
    content: @Composable () -> Unit
) {
    val (primary, secondary, tertiary) = when (accentTheme) {
        AccentTheme.ELECTRIC_CYAN -> Triple(ElectricCyan, NeonViolet, CyberBlue)
        AccentTheme.NEON_VIOLET -> Triple(NeonViolet, ElectricCyan, CyberBlue)
        AccentTheme.CYBER_BLUE -> Triple(CyberBlue, ElectricCyan, NeonViolet)
        AccentTheme.EMERALD_PULSE -> Triple(EmeraldPulse, ElectricCyan, CyberBlue)
    }

    val background = if (pureBlack) AmoledBlack else DeepObsidian
    val colorScheme = darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF02060B),
        primaryContainer = primary.copy(alpha = 0.18f),
        onPrimaryContainer = primary,
        secondary = secondary,
        onSecondary = Color(0xFF090414),
        secondaryContainer = secondary.copy(alpha = 0.18f),
        onSecondaryContainer = secondary,
        tertiary = tertiary,
        onTertiary = Color(0xFF020814),
        tertiaryContainer = tertiary.copy(alpha = 0.18f),
        onTertiaryContainer = tertiary,
        background = background,
        onBackground = TextPrimary,
        surface = background,
        onSurface = TextPrimary,
        surfaceVariant = GlassSurface,
        onSurfaceVariant = TextSecondary,
        surfaceContainerLowest = AmoledBlack,
        surfaceContainerLow = DeepObsidian,
        surfaceContainer = GlassSurface,
        surfaceContainerHigh = GlassSurfaceHigh,
        outline = GlassBorder,
        outlineVariant = Color(0x18FFFFFF),
        error = StatusError,
        onError = Color.White
    )

    CompositionLocalProvider(
        LocalMojibVisualConfig provides MojibVisualConfig(
            glassAlpha = glassIntensity.coerceIn(0.25f, 1.0f),
            accentSecondary = secondary,
            accentTertiary = tertiary,
            isPureBlack = pureBlack
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MojibTypography,
            shapes = MojibShapes,
            content = content
        )
    }
}
