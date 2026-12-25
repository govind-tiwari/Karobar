package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class LedgerExtendedColors(
  val collect: Color,
  val collectContainer: Color,
  val onCollectContainer: Color,
  val pay: Color,
  val payContainer: Color,
  val onPayContainer: Color,
  val gstBadge: Color,
  val gstContainer: Color,
  val onGstContainer: Color,
  val ctaOrange: Color = BillbookOrange,
  val ctaOrangeContainer: Color = BillbookOrangeContainer,
  val linkBlue: Color = LinkBlue,
  val whatsappTeal: Color = WhatsAppTeal,
  val cardBorder: Color = BorderLight,
  val canvasAlt: Color = BorderCardBg,
  val mutedInk: Color = InkMuted,
)

private val LightSemanticColors =
  LedgerExtendedColors(
    collect = CollectGreen,
    collectContainer = CollectGreenContainer,
    onCollectContainer = CollectGreenOnContainer,
    pay = PayRed,
    payContainer = PayRedContainer,
    onPayContainer = PayRedOnContainer,
    gstBadge = BillbookOrange,
    gstContainer = BillbookOrangeContainer,
    onGstContainer = BillbookOnOrangeContainer,
    ctaOrange = BillbookOrange,
    ctaOrangeContainer = BillbookOrangeContainer,
    linkBlue = LinkBlue,
    whatsappTeal = WhatsAppTeal,
    cardBorder = BorderLight,
    canvasAlt = BorderCardBg,
    mutedInk = InkMuted,
  )

private val DarkSemanticColors =
  LedgerExtendedColors(
    collect = DarkCollectGreen,
    collectContainer = DarkCollectContainer,
    onCollectContainer = Color(0xFFBBF7D0),
    pay = DarkPayRed,
    payContainer = DarkPayContainer,
    onPayContainer = Color(0xFFFECACA),
    gstBadge = DarkWarningAmber,
    gstContainer = DarkWarningContainer,
    onGstContainer = Color(0xFFFDE68A),
    ctaOrange = BillbookBrightOrange,
    ctaOrangeContainer = Color(0xFF4A210B),
    linkBlue = Color(0xFF60A5FA),
    whatsappTeal = Color(0xFF2DD4BF),
    cardBorder = DarkBorder,
    canvasAlt = DarkSurfaceVariant,
    mutedInk = DarkInkSecondary,
  )

val LocalLedgerColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme =
  lightColorScheme(
    primary = FlobizPrimary,
    onPrimary = PureSheet,
    primaryContainer = FlobizPrimaryContainer,
    onPrimaryContainer = FlobizOnPrimaryContainer,
    secondary = FlobizSecondary,
    onSecondary = PureSheet,
    secondaryContainer = FlobizLight,
    onSecondaryContainer = FlobizOnPrimaryContainer,
    tertiary = BillbookOrange,
    onTertiary = PureSheet,
    tertiaryContainer = BillbookOrangeContainer,
    onTertiaryContainer = BillbookOnOrangeContainer,
    error = PayRed,
    onError = PureSheet,
    errorContainer = PayRedContainer,
    onErrorContainer = PayRedOnContainer,
    background = CanvasBg,
    onBackground = InkPrimary,
    surface = PureSheet,
    onSurface = InkPrimary,
    surfaceVariant = SubtleSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLow = BorderCardBg,
    surfaceContainer = PureSheet,
    surfaceContainerHigh = FlobizLight,
    outline = InputBorder,
    outlineVariant = BorderLight,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = Color(0xFF141132),
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFE5E2FF),
    secondary = FlobizSecondary,
    onSecondary = PureSheet,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = Color(0xFFDCD8FF),
    tertiary = BillbookBrightOrange,
    onTertiary = Color(0xFF2C1003),
    tertiaryContainer = Color(0xFF4A210B),
    onTertiaryContainer = Color(0xFFFFD8C2),
    error = DarkPayRed,
    onError = Color(0xFF3E0B0B),
    errorContainer = DarkPayContainer,
    onErrorContainer = Color(0xFFFECACA),
    background = DarkBg,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLow = DarkBg,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
  )

@Composable
fun LedgerTheme(
  themeMode: String = "LIGHT",
  reducedMotionOverride: Boolean? = null,
  content: @Composable () -> Unit,
) {
  val isDark =
    when (themeMode.uppercase()) {
      "DARK" -> true
      "LIGHT" -> false
      else -> isSystemInDarkTheme()
    }
  val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
  val semanticColors = if (isDark) DarkSemanticColors else LightSemanticColors
  val context = LocalContext.current
  val reducedMotion = reducedMotionOverride ?: rememberSystemReducedMotion(context)

  CompositionLocalProvider(
    LocalLedgerColors provides semanticColors,
    LocalReducedMotion provides reducedMotion,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = LekhaTypography,
      content = content,
    )
  }
}

@Composable
fun LekhaBillTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  reducedMotionOverride: Boolean? = null,
  content: @Composable () -> Unit,
) {
  LedgerTheme(
    themeMode = if (darkTheme) "DARK" else "LIGHT",
    reducedMotionOverride = reducedMotionOverride,
    content = content,
  )
}
