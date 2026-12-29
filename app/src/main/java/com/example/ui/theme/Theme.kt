package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlin.math.ceil

internal val LightColorScheme = lightColorScheme(
  primary = Primary,
  onPrimary = OnPrimary,
  primaryContainer = PrimaryContainer,
  onPrimaryContainer = OnPrimaryContainer,
  secondary = Secondary,
  onSecondary = OnSecondary,
  secondaryContainer = SecondaryContainer,
  onSecondaryContainer = OnSecondaryContainer,
  tertiary = Tertiary,
  onTertiary = OnTertiary,
  tertiaryContainer = TertiaryContainer,
  onTertiaryContainer = OnTertiaryContainer,
  background = Surface,
  onBackground = OnSurface,
  surface = Surface,
  onSurface = OnSurface,
  surfaceVariant = SurfaceVariant,
  onSurfaceVariant = OnSurfaceVariant,
  surfaceContainer = SurfaceContainer,
  surfaceContainerHigh = SurfaceContainerHigh,
  surfaceContainerHighest = SurfaceContainerHighest,
  surfaceContainerLow = SurfaceContainerLow,
  surfaceContainerLowest = SurfaceContainerLowest,
  outline = Outline,
  outlineVariant = OutlineVariant,
  inverseSurface = InverseSurface,
  inverseOnSurface = InverseOnSurface,
  inversePrimary = InversePrimary
)

private val DarkColorScheme = darkColorScheme(
  primary = PrimaryContainer,
  onPrimary = Color.White,
  primaryContainer = Primary,
  onPrimaryContainer = Color.White,
  secondary = Secondary,
  onSecondary = Color.White,
  secondaryContainer = SecondaryContainer,
  onSecondaryContainer = Color.White,
  tertiary = TertiaryContainer,
  onTertiary = Color.White,
  background = Color(0xFF1E0815),
  onBackground = Color(0xFFFFF0F5),
  surface = Color(0xFF2B0E1E),
  onSurface = Color(0xFFFFF0F5),
  surfaceVariant = Color(0xFF4A1934),
  onSurfaceVariant = Color(0xFFFFD8E6),
  outline = Color(0xFFFF80AB),
  outlineVariant = Color(0xFF8A2E5B)
)

internal val ChristmasLightColorScheme = lightColorScheme(
  primary = Color(0xFFA91D3A),
  onPrimary = Color.White,
  primaryContainer = Color(0xFFC82848),
  onPrimaryContainer = Color.White,
  secondary = Color(0xFF1B5E3A),
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFE3F2E8),
  onSecondaryContainer = Color(0xFF14532D),
  tertiary = Color(0xFFC69214),
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFFF3D6),
  onTertiaryContainer = Color(0xFF4A3300),
  background = Color(0xFFFDF9F5),
  onBackground = Color(0xFF18241C),
  surface = Color(0xFFFDF9F5),
  onSurface = Color(0xFF18241C),
  surfaceVariant = Color(0xFFECF5EF),
  onSurfaceVariant = Color(0xFF344B3B),
  surfaceContainer = Color(0xFFF3EFE8),
  surfaceContainerHigh = Color(0xFFEBE7DE),
  surfaceContainerHighest = Color(0xFFE2DDD2),
  surfaceContainerLow = Color(0xFFF9F6F0),
  surfaceContainerLowest = Color.White,
  outline = Color(0xFF7B6251),
  outlineVariant = Color(0xFFDCC9A8),
)

private val AppShapes = Shapes(
  extraSmall = RoundedCornerShape(10.dp),
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(20.dp),
  large = RoundedCornerShape(28.dp),
  extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = false,
  dynamicColor: Boolean = false,
  themeMode: InLoveThemeMode = InLoveThemeMode.ROMANTIC_ROSE,
  reduceMotionOverride: Boolean? = null,
  content: @Composable () -> Unit,
) {
  val isChristmas = themeMode == InLoveThemeMode.COZY_CHRISTMAS
  val colorScheme = if (isChristmas) ChristmasLightColorScheme else LightColorScheme
  val seasonalTokens = if (isChristmas) CozyChristmasSeasonalTokens else RomanticRoseSeasonalTokens
  val reduceMotion = reduceMotionOverride ?: rememberSystemReduceMotion()

  AppDensity {
    CompositionLocalProvider(
      LocalSeasonalTheme provides seasonalTokens,
      LocalReduceMotion provides reduceMotion,
    ) {
      MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
      )
    }
  }
}

/**
 * Shrinks every dp/sp uniformly so more content fits on a phone screen; system font scale is kept.
 * A Dialog window resets LocalDensity, so full-screen dialogs must wrap their content in this too.
 */
@Composable
fun AppDensity(content: @Composable () -> Unit) {
  val base = LocalDensity.current
  CompositionLocalProvider(
    LocalDensity provides Density(base.density * UI_SCALE, base.fontScale),
    content = content
  )
}

/** Global UI scale. 1f = stock sizes; lower = denser. Tune here only. */
internal const val UI_SCALE = 0.85f

/** Min tap box in layout dp: renders at >= 48dp after AppDensity. */
val MinTouchBox: Dp = ceil(48f / UI_SCALE).dp
