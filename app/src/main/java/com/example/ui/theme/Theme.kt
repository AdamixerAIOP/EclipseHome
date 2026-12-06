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
import com.example.data.model.AnimationStyleSetting
import com.example.data.model.CustomThemePreset
import com.example.data.model.ThemeModeSetting

@Immutable
data class EclipsePalette(
    val isDark: Boolean,
    val backdropTop: Color,
    val backdropMid: Color,
    val backdropBottom: Color,
    val ambientTopGlow: Color,
    val ambientBottomGlow: Color,
    val cardColor: Color,
    val cardHighlightedColor: Color,
    val sheetSurface: Color,
    val hairline: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val primary: Color,
    val primaryDeep: Color,
    val accent: Color,
    val glow: Color,
    val lavenderWash: Color,
    val switchTrackOff: Color,
    val navShellColors: List<Color>,
    val navPillColors: List<Color>,
    val navSelectedTint: Color,
    val navUnselectedTint: Color,
    val geminiBgTop: Color,
    val geminiBgBottom: Color,
    val geminiComposerBg: Color,
    val geminiBlueAction: Color,
    val geminiMenuBg: Color,
    val animationScale: Float,
    val ambientMotionEnabled: Boolean
)

val LightEclipsePalette = EclipsePalette(
    isDark = false,
    backdropTop = ResidentialCloud,
    backdropMid = ResidentialMist,
    backdropBottom = Color(0xFFF9FAFD),
    ambientTopGlow = LavenderSoftWash,
    ambientBottomGlow = Color(0xFFE8F3F5),
    cardColor = MatteCardWhite,
    cardHighlightedColor = MatteCardLavender,
    sheetSurface = MatteSheetSurface,
    hairline = MatteHairline,
    inkPrimary = InkPrimary,
    inkSecondary = InkSecondary,
    primary = VioletPrimary,
    primaryDeep = VioletDeep,
    accent = CyanTelemetry,
    glow = OrchidGlow,
    lavenderWash = LavenderSoftWash,
    switchTrackOff = SwitchTrackOff,
    navShellColors = listOf(
        Color.White.copy(alpha = 0.88f),
        Color(0xFFFAF9FE).copy(alpha = 0.82f),
        Color(0xFFF3EFFB).copy(alpha = 0.80f)
    ),
    navPillColors = listOf(
        Color.White.copy(alpha = 0.78f),
        LavenderSoftWash.copy(alpha = 0.80f),
        Color(0xFFE3DBFC).copy(alpha = 0.74f)
    ),
    navSelectedTint = VioletDeep,
    navUnselectedTint = InkSecondary,
    geminiBgTop = Color(0xFFF5F7FF),
    geminiBgBottom = Color(0xFFEBF0FF),
    geminiComposerBg = Color(0xFFFFFFFF),
    geminiBlueAction = Color(0xFF2962FF),
    geminiMenuBg = Color(0xFFFFFFFF),
    animationScale = 1f,
    ambientMotionEnabled = true
)

val DarkEclipsePalette = EclipsePalette(
    isDark = true,
    backdropTop = Color(0xFF060913),
    backdropMid = Color(0xFF0B1224),
    backdropBottom = Color(0xFF0A1432),
    ambientTopGlow = Color(0xFF1E3A8A),
    ambientBottomGlow = Color(0xFF132A6B),
    cardColor = Color(0xFF141B2D),
    cardHighlightedColor = Color(0xFF19233C),
    sheetSurface = Color(0xFF131926),
    hairline = Color(0xFF2A3550),
    inkPrimary = Color(0xFFF2F5FF),
    inkSecondary = Color(0xFFA2AEC9),
    primary = Color(0xFF5C8AFF),
    primaryDeep = Color(0xFF2B64F6),
    accent = Color(0xFF38BDF8),
    glow = Color(0xFF81A4FF),
    lavenderWash = Color(0xFF1D2949),
    switchTrackOff = Color(0xFF2D3856),
    navShellColors = listOf(
        Color(0xFF1C2438).copy(alpha = 0.90f),
        Color(0xFF151C2E).copy(alpha = 0.88f),
        Color(0xFF111829).copy(alpha = 0.90f)
    ),
    navPillColors = listOf(
        Color(0xFF354A7B).copy(alpha = 0.76f),
        Color(0xFF293B66).copy(alpha = 0.80f),
        Color(0xFF223157).copy(alpha = 0.78f)
    ),
    navSelectedTint = Color(0xFFDCE6FF),
    navUnselectedTint = Color(0xFF94A3C4),
    geminiBgTop = Color(0xFF060913),
    geminiBgBottom = Color(0xFF0B1A48),
    geminiComposerBg = Color(0xFF1A202E),
    geminiBlueAction = Color(0xFF2D65E6),
    geminiMenuBg = Color(0xFF1D222D),
    animationScale = 1f,
    ambientMotionEnabled = true
)

val LocalEclipsePalette = staticCompositionLocalOf { LightEclipsePalette }

object EclipseTheme {
    val palette: EclipsePalette
        @Composable get() = LocalEclipsePalette.current
}

fun resolveEclipsePalette(
    themeMode: ThemeModeSetting,
    customPreset: CustomThemePreset,
    customPrimaryHex: Long,
    customAccentHex: Long,
    customSurfaceHex: Long,
    customDarkSurface: Boolean,
    animationStyle: AnimationStyleSetting,
    ambientMotionEnabled: Boolean,
    isPremium: Boolean
): EclipsePalette {
    val effectiveMode = if (themeMode == ThemeModeSetting.CUSTOM && !isPremium) {
        ThemeModeSetting.LIGHT
    } else {
        themeMode
    }

    val base = when (effectiveMode) {
        ThemeModeSetting.LIGHT -> LightEclipsePalette
        ThemeModeSetting.DARK -> DarkEclipsePalette
        ThemeModeSetting.CUSTOM -> {
            val useCustomBuilder = customPreset == CustomThemePreset.CUSTOM_BUILDER
            val primary = Color(if (useCustomBuilder) customPrimaryHex else customPreset.primaryHex)
            val accent = Color(if (useCustomBuilder) customAccentHex else customPreset.accentHex)
            val surfaceBase = Color(if (useCustomBuilder) customSurfaceHex else customPreset.surfaceHex)
            val isDark = if (useCustomBuilder) customDarkSurface else customPreset.isDark

            if (isDark) {
                DarkEclipsePalette.copy(
                    isDark = true,
                    backdropTop = surfaceBase,
                    backdropMid = lerpColor(surfaceBase, primary, 0.14f),
                    backdropBottom = lerpColor(surfaceBase, accent, 0.18f),
                    ambientTopGlow = primary.copy(alpha = 0.35f),
                    ambientBottomGlow = accent.copy(alpha = 0.28f),
                    cardColor = lerpColor(surfaceBase, Color.White, 0.06f),
                    cardHighlightedColor = lerpColor(surfaceBase, primary, 0.16f),
                    sheetSurface = lerpColor(surfaceBase, Color.White, 0.05f),
                    hairline = lerpColor(surfaceBase, Color.White, 0.18f),
                    primary = primary,
                    primaryDeep = primary,
                    accent = accent,
                    glow = lerpColor(primary, Color.White, 0.25f),
                    lavenderWash = primary.copy(alpha = 0.24f),
                    navPillColors = listOf(
                        primary.copy(alpha = 0.45f),
                        accent.copy(alpha = 0.32f),
                        primary.copy(alpha = 0.38f)
                    ),
                    geminiBgTop = surfaceBase,
                    geminiBgBottom = lerpColor(surfaceBase, primary, 0.26f),
                    geminiComposerBg = lerpColor(surfaceBase, Color.White, 0.09f),
                    geminiBlueAction = primary,
                    geminiMenuBg = lerpColor(surfaceBase, Color.White, 0.10f)
                )
            } else {
                LightEclipsePalette.copy(
                    isDark = false,
                    backdropTop = surfaceBase,
                    backdropMid = lerpColor(surfaceBase, primary, 0.04f),
                    backdropBottom = Color.White,
                    ambientTopGlow = primary.copy(alpha = 0.16f),
                    ambientBottomGlow = accent.copy(alpha = 0.14f),
                    cardColor = Color.White,
                    cardHighlightedColor = lerpColor(Color.White, primary, 0.07f),
                    sheetSurface = lerpColor(Color.White, surfaceBase, 0.3f),
                    hairline = lerpColor(surfaceBase, primary, 0.20f),
                    primary = primary,
                    primaryDeep = lerpColor(primary, Color.Black, 0.12f),
                    accent = accent,
                    glow = primary,
                    lavenderWash = primary.copy(alpha = 0.14f),
                    navPillColors = listOf(
                        Color.White.copy(alpha = 0.82f),
                        primary.copy(alpha = 0.18f),
                        accent.copy(alpha = 0.14f)
                    ),
                    navSelectedTint = lerpColor(primary, Color.Black, 0.12f),
                    geminiBgTop = surfaceBase,
                    geminiBgBottom = lerpColor(surfaceBase, primary, 0.12f),
                    geminiBlueAction = primary
                )
            }
        }
    }

    return base.copy(
        animationScale = animationStyle.durationScale,
        ambientMotionEnabled = ambientMotionEnabled
    )
}

private fun lerpColor(a: Color, b: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = a.alpha + (b.alpha - a.alpha) * t
    )
}

val EclipseShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EclipseHomeTheme(
    palette: EclipsePalette = LightEclipsePalette,
    content: @Composable () -> Unit
) {
    val scheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = WhitePure,
            primaryContainer = palette.lavenderWash,
            onPrimaryContainer = palette.inkPrimary,
            secondary = palette.accent,
            onSecondary = WhitePure,
            secondaryContainer = palette.cardHighlightedColor,
            onSecondaryContainer = palette.inkPrimary,
            tertiary = Color(0xFF22C55E),
            onTertiary = Color(0xFF06210E),
            error = Color(0xFFF87171),
            onError = Color(0xFF310707),
            errorContainer = Color(0xFF451212),
            onErrorContainer = Color(0xFFFECACA),
            background = palette.backdropMid,
            onBackground = palette.inkPrimary,
            surface = palette.cardColor,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.sheetSurface,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            outlineVariant = palette.switchTrackOff
        )
    } else {
        lightColorScheme(
            primary = palette.primaryDeep,
            onPrimary = WhitePure,
            primaryContainer = palette.lavenderWash,
            onPrimaryContainer = palette.primaryDeep,
            secondary = palette.accent,
            onSecondary = WhitePure,
            secondaryContainer = palette.backdropTop,
            onSecondaryContainer = palette.accent,
            tertiary = EmeraldSafe,
            onTertiary = WhitePure,
            error = CrimsonSosDeep,
            onError = WhitePure,
            errorContainer = CrimsonSos.copy(alpha = 0.12f),
            onErrorContainer = CrimsonSosDeep,
            background = palette.backdropMid,
            onBackground = palette.inkPrimary,
            surface = palette.cardColor,
            onSurface = palette.inkPrimary,
            surfaceVariant = palette.sheetSurface,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.hairline,
            outlineVariant = palette.switchTrackOff
        )
    }

    CompositionLocalProvider(LocalEclipsePalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            shapes = EclipseShapes,
            content = content
        )
    }
}
