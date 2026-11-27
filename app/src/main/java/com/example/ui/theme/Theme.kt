package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EclipseLightColorScheme = lightColorScheme(
    primary = VioletDeep,
    onPrimary = WhitePure,
    primaryContainer = LavenderSoftWash,
    onPrimaryContainer = VioletDeep,
    secondary = CyanTelemetry,
    onSecondary = WhitePure,
    secondaryContainer = ResidentialCloud,
    onSecondaryContainer = CyanTelemetry,
    tertiary = EmeraldSafe,
    onTertiary = WhitePure,
    error = CrimsonSosDeep,
    onError = WhitePure,
    errorContainer = CrimsonSos.copy(alpha = 0.12f),
    onErrorContainer = CrimsonSosDeep,
    background = ResidentialMist,
    onBackground = InkPrimary,
    surface = MatteCardWhite,
    onSurface = InkPrimary,
    surfaceVariant = MatteSheetSurface,
    onSurfaceVariant = InkSecondary,
    outline = MatteHairline,
    outlineVariant = SwitchTrackOff
)

val EclipseShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EclipseHomeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EclipseLightColorScheme,
        typography = Typography,
        shapes = EclipseShapes,
        content = content
    )
}
