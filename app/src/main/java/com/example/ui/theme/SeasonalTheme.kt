package com.example.ui.theme

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** User-selectable seasonal appearance mode for InLove. */
enum class InLoveThemeMode(val storageKey: String) {
  ROMANTIC_ROSE("romantic_rose"),
  COZY_CHRISTMAS("cozy_christmas");

  companion object {
    fun fromStorageKey(raw: String?): InLoveThemeMode =
      entries.firstOrNull { it.storageKey == raw?.trim()?.lowercase() } ?: ROMANTIC_ROSE
  }
}

/** Semantic accent & backdrop palette tokens scoped by the active [InLoveThemeMode]. */
data class SeasonalThemeTokens(
  val mode: InLoveThemeMode,
  val isCozyChristmas: Boolean,
  val accentPrimary: Color,
  val accentHighlight: Color,
  val goldAccent: Color,
  val goldSubtleBg: Color,
  val pineAccent: Color,
  val pineTint: Color,
  val frameBorderColor: Color,
  val backdropTintColors: List<Color>,
  val appShellGradient: List<Color>,
)

val RomanticRoseSeasonalTokens = SeasonalThemeTokens(
  mode = InLoveThemeMode.ROMANTIC_ROSE,
  isCozyChristmas = false,
  accentPrimary = Primary,
  accentHighlight = Color(0xFF880E4F),
  goldAccent = VipGold,
  goldSubtleBg = VipGoldContainer,
  pineAccent = Primary,
  pineTint = SurfaceContainerLow,
  frameBorderColor = CardBorder,
  backdropTintColors = listOf(
    Color(0x70FFF5F8),
    Color(0x55FFE4E1),
    Color(0x75FCE4EC),
    Color(0xF5FFF0F5),
  ),
  appShellGradient = listOf(Surface, SurfaceContainerLowest, Color(0xFFFFF7F9)),
)

val CozyChristmasSeasonalTokens = SeasonalThemeTokens(
  mode = InLoveThemeMode.COZY_CHRISTMAS,
  isCozyChristmas = true,
  accentPrimary = Color(0xFFA91D3A),
  accentHighlight = Color(0xFF14532D),
  goldAccent = Color(0xFFC69214),
  goldSubtleBg = Color(0xFFFFFBF0),
  pineAccent = Color(0xFF1B5E3A),
  pineTint = Color(0xFFECF5EF),
  frameBorderColor = Color(0xFFC69214),
  backdropTintColors = listOf(
    Color(0x68143B28),
    Color(0x45A91D3A),
    Color(0x70FBF6EE),
    Color(0xF2FDF9F5),
  ),
  appShellGradient = listOf(Color(0xFFFDF9F5), Color(0xFFF7FBF8), Color(0xFFFFFBF2)),
)

val LocalSeasonalTheme = staticCompositionLocalOf { RomanticRoseSeasonalTokens }
val LocalReduceMotion = staticCompositionLocalOf { false }

/** Applies [themeMode] colors and [LocalSeasonalTheme] without altering [LocalDensity] scaling. */
@Composable
fun SeasonalThemeOverlay(
  themeMode: InLoveThemeMode,
  reduceMotionOverride: Boolean? = null,
  content: @Composable () -> Unit,
) {
  val isChristmas = themeMode == InLoveThemeMode.COZY_CHRISTMAS
  val seasonalTokens = if (isChristmas) CozyChristmasSeasonalTokens else RomanticRoseSeasonalTokens
  val colorScheme = if (isChristmas) ChristmasLightColorScheme else LightColorScheme
  val reduceMotion = reduceMotionOverride ?: rememberSystemReduceMotion()
  androidx.compose.runtime.CompositionLocalProvider(
    LocalSeasonalTheme provides seasonalTokens,
    LocalReduceMotion provides reduceMotion,
  ) {
    androidx.compose.material3.MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = androidx.compose.material3.MaterialTheme.shapes,
      content = content,
    )
  }
}

/** Reads Android's animator duration scale safely, defaulting to animations enabled in tests. */
@Composable
fun rememberSystemReduceMotion(): Boolean {
  val context = LocalContext.current
  return remember(context) {
    runCatching {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      ) == 0f
    }.getOrDefault(false)
  }
}
