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
data class LedgerSemanticColors(
  val collect: Color,
  val collectContainer: Color,
  val onCollectContainer: Color,
  val pay: Color,
  val payContainer: Color,
  val onPayContainer: Color,
  val gstBadge: Color,
  val gstContainer: Color,
  val onGstContainer: Color,
)

private val LightSemanticColors =
  LedgerSemanticColors(
    collect = EmeraldCollect,
    collectContainer = EmeraldContainerLight,
    onCollectContainer = OnEmeraldContainerLight,
    pay = TerracottaPay,
    payContainer = TerracottaContainerLight,
    onPayContainer = OnTerracottaContainerLight,
    gstBadge = SaffronAmber,
    gstContainer = SaffronContainerLight,
    onGstContainer = OnSaffronContainerLight,
  )

private val DarkSemanticColors =
  LedgerSemanticColors(
    collect = Color(0xFF5EEAD4),
    collectContainer = Color(0xFF115E59),
    onCollectContainer = Color(0xFFCCFBF1),
    pay = Color(0xFFFCA5A5),
    payContainer = Color(0xFF7F1D1D),
    onPayContainer = Color(0xFFFEE2E2),
    gstBadge = Color(0xFFFBBF24),
    gstContainer = Color(0xFF78350F),
    onGstContainer = Color(0xFFFEF3C7),
  )

val LocalLedgerColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme =
  lightColorScheme(
    primary = IndigoSlate,
    onPrimary = PureSheet,
    primaryContainer = IndigoContainerLight,
    onPrimaryContainer = OnIndigoContainerLight,
    secondary = EmeraldCollect,
    onSecondary = PureSheet,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = OnEmeraldContainerLight,
    tertiary = SaffronAmber,
    onTertiary = PureSheet,
    tertiaryContainer = SaffronContainerLight,
    onTertiaryContainer = OnSaffronContainerLight,
    error = TerracottaPay,
    onError = PureSheet,
    errorContainer = TerracottaContainerLight,
    onErrorContainer = OnTerracottaContainerLight,
    background = AlabasterBg,
    onBackground = WarmInk,
    surface = PureSheet,
    onSurface = WarmInk,
    surfaceVariant = StoneSurfaceVariant,
    onSurfaceVariant = MutedInk,
    surfaceContainerLow = AlabasterBg,
    surfaceContainer = StoneSurfaceVariant,
    surfaceContainerHigh = Color(0xFFEAE7DF),
    outline = HairlineStone,
    outlineVariant = HairlineStone,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkSlateBg,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = DarkSecondary,
    onSecondary = DarkSlateBg,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = DarkTertiary,
    onTertiary = DarkSlateBg,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = DarkSlateBg,
    onBackground = DarkInk,
    surface = DarkElevatedCard,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLow = DarkSlateBg,
    surfaceContainer = DarkElevatedCard,
    surfaceContainerHigh = DarkSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
  )

val LekhaShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
  )

@Composable
fun LekhaBillTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

  CompositionLocalProvider(LocalLedgerColors provides semanticColors) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = AppTypography,
      shapes = LekhaShapes,
      content = content,
    )
  }
}
