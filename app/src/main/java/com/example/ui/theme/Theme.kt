package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AkilliKapiDarkColorScheme = darkColorScheme(
    primary = EmeraldSignal,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = EmeraldOnContainer,
    secondary = TelemetryCyan,
    onSecondary = CyanOnSecondary,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = CyanOnContainer,
    tertiary = AmberWarning,
    onTertiary = AmberOnTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = AmberOnContainer,
    error = CrimsonAlert,
    onError = CrimsonOnError,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonOnContainer,
    background = ObsidianCanvas,
    onBackground = TextPrimary,
    surface = NightSlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = CarbonNavyContainer,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = DeepInputSurface,
    surfaceContainer = NightSlateSurface,
    surfaceContainerHigh = CarbonNavyContainer,
    surfaceContainerHighest = ElevatedConsoleCard,
    outline = ConsoleBorderBright,
    outlineVariant = ConsoleBorder
)

val AkilliKapiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AkilliKapiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AkilliKapiDarkColorScheme,
        typography = AppTypography,
        shapes = AkilliKapiShapes,
        content = content
    )
}
