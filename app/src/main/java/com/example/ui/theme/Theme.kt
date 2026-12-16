package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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

@Immutable
data class ExtendedColors(
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val whatsapp: Color,
    val whatsappContainer: Color,
    val onWhatsappContainer: Color
)

private val LightExtendedColors = ExtendedColors(
    warning = AmberWarn,
    warningContainer = AmberWarnContainer,
    onWarningContainer = AmberWarnInk,
    whatsapp = WhatsAppGreen,
    whatsappContainer = WhatsAppContainer,
    onWhatsappContainer = WhatsAppInk
)

private val DarkExtendedColors = ExtendedColors(
    warning = AmberWarnDarkInk,
    warningContainer = AmberWarnDarkContainer,
    onWarningContainer = AmberWarnDarkInk,
    whatsapp = WhatsAppDarkInk,
    whatsappContainer = WhatsAppDarkContainer,
    onWhatsappContainer = WhatsAppDarkInk
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = IndigoInk,
    onPrimary = IvoryWhite,
    primaryContainer = ChalkBlue,
    onPrimaryContainer = IndigoInkDeep,
    secondary = MarigoldAccent,
    onSecondary = IvoryWhite,
    secondaryContainer = ApricotTint,
    onSecondaryContainer = ApricotInk,
    tertiary = TulsiGreen,
    onTertiary = IvoryWhite,
    tertiaryContainer = TulsiContainer,
    onTertiaryContainer = TulsiInk,
    error = KumkumRed,
    onError = IvoryWhite,
    errorContainer = KumkumContainer,
    onErrorContainer = KumkumInk,
    background = PaperCream,
    onBackground = CharcoalInk,
    surface = PaperCream,
    onSurface = CharcoalInk,
    surfaceVariant = SoftSand,
    onSurfaceVariant = WarmSlate,
    surfaceContainerLowest = IvoryWhite,
    surfaceContainerLow = IvoryWhite,
    surfaceContainer = SoftSand,
    surfaceContainerHigh = WarmSand,
    surfaceContainerHighest = DeepSand,
    outline = HairlineOutline,
    outlineVariant = HairlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9EC0F0),
    onPrimary = IndigoInkDeep,
    primaryContainer = ChalkBlueDark,
    onPrimaryContainer = ChalkBlue,
    secondary = MarigoldLight,
    onSecondary = ApricotInk,
    secondaryContainer = ApricotTintDark,
    onSecondaryContainer = ApricotTint,
    tertiary = TulsiGreenLight,
    onTertiary = TulsiInk,
    tertiaryContainer = TulsiContainerDark,
    onTertiaryContainer = TulsiContainer,
    error = KumkumRedLight,
    onError = KumkumInk,
    errorContainer = KumkumContainerDark,
    onErrorContainer = KumkumContainer,
    background = DarkSlateBg,
    onBackground = DarkInk,
    surface = DarkSlateBg,
    onSurface = DarkInk,
    surfaceVariant = DarkSlateHigh,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = Color(0xFF0E1116),
    surfaceContainerLow = DarkSlateSurface,
    surfaceContainer = DarkSlateSurface,
    surfaceContainerHigh = DarkSlateHigh,
    surfaceContainerHighest = DarkSlateHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VivekCoachingTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors
    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object VivekThemeExtras {
    val colors: ExtendedColors
        @Composable get() = LocalExtendedColors.current
}
