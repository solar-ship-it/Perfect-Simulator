package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeMode {
    DARK_LAB,
    LIGHT_BLUEPRINT,
    HIGH_CONTRAST_SCOPE,
    SYSTEM
}

@Immutable
data class LabColors(
    val canvasBackground: Color,
    val gridMinor: Color,
    val gridMajor: Color,
    val voltagePositive: Color,
    val voltageNegative: Color,
    val currentFlow: Color,
    val groundColor: Color,
    val faultColor: Color,
    val warningColor: Color,
    val logicHigh: Color,
    val logicLow: Color,
    val traceChannels: List<Color>
)

val LocalLabColors = staticCompositionLocalOf {
    LabColors(
        canvasBackground = LabObsidian,
        gridMinor = Color(0xFF172133),
        gridMajor = Color(0xFF24334D),
        voltagePositive = CyanTrace,
        voltageNegative = FaultRed,
        currentFlow = AmberTrace,
        groundColor = EmeraldTrace,
        faultColor = FaultRed,
        warningColor = WarningYellow,
        logicHigh = EmeraldTrace,
        logicLow = TextSecondaryDark,
        traceChannels = listOf(ScopeCyan, ScopeYellow, ScopeGreen, ScopeMagenta)
    )
}

private val DarkLabColorScheme = darkColorScheme(
    primary = CyanTrace,
    onPrimary = Color(0xFF002029),
    primaryContainer = CyanTraceDim,
    onPrimaryContainer = Color(0xFFB8F3FF),
    secondary = AmberTrace,
    onSecondary = Color(0xFF2C1700),
    secondaryContainer = AmberTraceDim,
    onSecondaryContainer = Color(0xFFFFDDB3),
    tertiary = EmeraldTrace,
    onTertiary = Color(0xFF00291B),
    tertiaryContainer = EmeraldTraceDim,
    onTertiaryContainer = Color(0xFFA7F3D0),
    error = FaultRed,
    onError = Color(0xFF33000B),
    errorContainer = FaultRedDim,
    onErrorContainer = Color(0xFFFFCCD5),
    background = LabObsidian,
    onBackground = TextPrimaryDark,
    surface = LabPanelDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = LabCardDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF080C12),
    surfaceContainerLow = LabPanelDark,
    surfaceContainer = LabCardDark,
    surfaceContainerHigh = LabElevatedDark,
    outline = LabBorderDark,
    outlineVariant = Color(0xFF1E293B)
)

private val HighContrastScopeColorScheme = darkColorScheme(
    primary = ScopeCyan,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF003B46),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = ScopeYellow,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF422006),
    onSecondaryContainer = Color(0xFFFEF08A),
    tertiary = ScopeGreen,
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF052E16),
    onTertiaryContainer = Color(0xFFBBF7D0),
    error = Color(0xFFFF3B5C),
    onError = Color.Black,
    background = ScopeBlack,
    onBackground = Color.White,
    surface = ScopeSurface,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF121C2E),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155)
)

private val LightBlueprintColorScheme = lightColorScheme(
    primary = BlueprintPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF002642),
    secondary = BlueprintSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = BlueprintTertiary,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    error = BlueprintError,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = BlueprintVellum,
    onBackground = TextPrimaryLight,
    surface = BlueprintSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = BlueprintCard,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = BlueprintCard,
    surfaceContainerHigh = Color(0xFFDDE6F2),
    outline = BlueprintBorder,
    outlineVariant = Color(0xFFE2E8F0)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun PerfectSimulatorTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK_LAB,
    isSystemDark: Boolean = androidx.compose.foundation.isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val effectiveMode = when (themeMode) {
        AppThemeMode.SYSTEM -> if (isSystemDark) AppThemeMode.DARK_LAB else AppThemeMode.LIGHT_BLUEPRINT
        else -> themeMode
    }

    val colorScheme = when (effectiveMode) {
        AppThemeMode.DARK_LAB -> DarkLabColorScheme
        AppThemeMode.HIGH_CONTRAST_SCOPE -> HighContrastScopeColorScheme
        AppThemeMode.LIGHT_BLUEPRINT -> LightBlueprintColorScheme
        AppThemeMode.SYSTEM -> DarkLabColorScheme
    }

    val labColors = when (effectiveMode) {
        AppThemeMode.LIGHT_BLUEPRINT -> LabColors(
            canvasBackground = Color(0xFFF8FBFF),
            gridMinor = Color(0xFFE2ECF7),
            gridMajor = Color(0xFFC5D6EA),
            voltagePositive = BlueprintPrimary,
            voltageNegative = BlueprintError,
            currentFlow = BlueprintSecondary,
            groundColor = BlueprintTertiary,
            faultColor = BlueprintError,
            warningColor = Color(0xFFD97706),
            logicHigh = BlueprintTertiary,
            logicLow = TextSecondaryLight,
            traceChannels = listOf(Color(0xFF0284C7), Color(0xFFD97706), Color(0xFF059669), Color(0xFF9333EA))
        )
        AppThemeMode.HIGH_CONTRAST_SCOPE -> LabColors(
            canvasBackground = ScopeBlack,
            gridMinor = Color(0xFF0F1A2E),
            gridMajor = Color(0xFF1E3256),
            voltagePositive = ScopeCyan,
            voltageNegative = Color(0xFFFF3B5C),
            currentFlow = ScopeYellow,
            groundColor = ScopeGreen,
            faultColor = Color(0xFFFF3B5C),
            warningColor = ScopeYellow,
            logicHigh = ScopeGreen,
            logicLow = Color(0xFF94A3B8),
            traceChannels = listOf(ScopeCyan, ScopeYellow, ScopeGreen, ScopeMagenta)
        )
        else -> LabColors(
            canvasBackground = LabObsidian,
            gridMinor = Color(0xFF141D2E),
            gridMajor = Color(0xFF21304A),
            voltagePositive = CyanTrace,
            voltageNegative = FaultRed,
            currentFlow = AmberTrace,
            groundColor = EmeraldTrace,
            faultColor = FaultRed,
            warningColor = WarningYellow,
            logicHigh = EmeraldTrace,
            logicLow = TextSecondaryDark,
            traceChannels = listOf(ScopeCyan, ScopeYellow, ScopeGreen, ScopeMagenta)
        )
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalLabColors provides labColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
