package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.platform.SharedPrefsAppSettings
import com.example.ui.screens.WALLPAPER_NOEL_CRANBERRY_SNOW
import com.example.ui.screens.WALLPAPER_NOEL_PINE_GOLD
import com.example.ui.screens.WALLPAPER_PRESETS
import com.example.ui.screens.home.AmbientChristmasSnowCanvas
import com.example.ui.screens.settings.HomeSeasonalThemeChip
import com.example.ui.screens.settings.SeasonalThemeSettingsCard
import com.example.ui.testing.FakeAppSettings
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SeasonalThemeTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun contrastRatio(fg: Color, bg: Color): Double {
    val l1 = fg.luminance() + 0.05
    val l2 = bg.luminance() + 0.05
    return max(l1, l2) / min(l1, l2)
  }

  @Test
  fun cozyChristmasPaletteMeetsContrastAndRoundTripsStorageKeys() {
    assertEquals(InLoveThemeMode.ROMANTIC_ROSE, InLoveThemeMode.fromStorageKey(null))
    assertEquals(InLoveThemeMode.ROMANTIC_ROSE, InLoveThemeMode.fromStorageKey("unknown"))
    assertEquals(InLoveThemeMode.COZY_CHRISTMAS, InLoveThemeMode.fromStorageKey("cozy_christmas"))

    val whiteContrastPrimary = contrastRatio(CozyChristmasSeasonalTokens.accentPrimary, Color.White)
    val whiteContrastHighlight = contrastRatio(CozyChristmasSeasonalTokens.accentHighlight, Color.White)
    assertTrue("Cranberry primary contrast ($whiteContrastPrimary) must be >= 4.5", whiteContrastPrimary >= 4.5)
    assertTrue("Pine highlight contrast ($whiteContrastHighlight) must be >= 4.5", whiteContrastHighlight >= 4.5)
  }

  @Test
  fun appSettingsPersistsThemeModeAndChristmasHeroFrameAcrossFakeAndSharedPrefs() {
    val fake = FakeAppSettings()
    assertEquals("romantic_rose", fake.seasonalThemeMode())
    assertTrue(fake.christmasHeroFrameEnabled())
    fake.saveSeasonalThemeMode(InLoveThemeMode.COZY_CHRISTMAS.storageKey)
    fake.setChristmasHeroFrameEnabled(false)
    assertEquals("cozy_christmas", fake.seasonalThemeMode())
    assertFalse(fake.christmasHeroFrameEnabled())

    val ctx = ApplicationProvider.getApplicationContext<Context>()
    ctx.getSharedPreferences("inlove_appearance", Context.MODE_PRIVATE).edit().clear().commit()
    val prefsSettings = SharedPrefsAppSettings(ctx)
    assertEquals("romantic_rose", prefsSettings.seasonalThemeMode())
    prefsSettings.saveSeasonalThemeMode("cozy_christmas")
    prefsSettings.setChristmasHeroFrameEnabled(false)
    assertEquals("cozy_christmas", prefsSettings.seasonalThemeMode())
    assertFalse(prefsSettings.christmasHeroFrameEnabled())
  }

  @Test
  fun christmasWallpapersIncludedFirstInPresetsAndUnderSizeCap() {
    val urls = WALLPAPER_PRESETS.map { it.url }
    assertEquals(WALLPAPER_NOEL_PINE_GOLD, urls[0])
    assertEquals(WALLPAPER_NOEL_CRANBERRY_SNOW, urls[1])

    val ctx = ApplicationProvider.getApplicationContext<Context>()
    listOf("wallpapers/noel_pine_gold.webp", "wallpapers/noel_cranberry_snow.webp").forEach { assetPath ->
      val bytes = ctx.assets.open(assetPath).use { it.readBytes() }
      assertTrue("Asset $assetPath should be non-empty", bytes.isNotEmpty())
      assertTrue("Asset $assetPath (${bytes.size} B) must be <= 80 KB", bytes.size <= 80 * 1024)
    }
  }

  @Test
  fun seasonalThemeCardSwitchesModesAndRevealsFrameAndWallpaperControls() {
    var mode by mutableStateOf(InLoveThemeMode.ROMANTIC_ROSE)
    var frameEnabled by mutableStateOf(true)
    var wallpaperClicks = 0

    composeTestRule.setContent {
      MyApplicationTheme(themeMode = mode, reduceMotionOverride = true) {
        SeasonalThemeSettingsCard(
          currentMode = mode,
          christmasFrameEnabled = frameEnabled,
          isEnglish = true,
          onSelectMode = { mode = it },
          onToggleChristmasFrame = { frameEnabled = it },
          onPickChristmasWallpaper = { wallpaperClicks++ },
        )
      }
    }

    composeTestRule.onNodeWithTag("settings_seasonal_theme_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("btn_theme_mode_christmas").performClick()

    assertEquals(InLoveThemeMode.COZY_CHRISTMAS, mode)
    composeTestRule.onNodeWithTag("seasonal_active_pill").assertIsDisplayed().assertTextContains("Cozy Xmas")
    composeTestRule.onNodeWithTag("switch_christmas_hero_frame").performClick()
    assertFalse(frameEnabled)
    composeTestRule.onNodeWithTag("btn_open_christmas_wallpapers").performClick()
    assertEquals(1, wallpaperClicks)
  }

  @Test
  fun snowfallAndHomeThemeChipWorkCleanlyUnderReduceMotion() {
    var mode by mutableStateOf(InLoveThemeMode.COZY_CHRISTMAS)
    composeTestRule.setContent {
      MyApplicationTheme(themeMode = mode, reduceMotionOverride = true) {
        AmbientChristmasSnowCanvas(modifier = Modifier.size(120.dp))
        HomeSeasonalThemeChip(
          currentMode = mode,
          isEnglish = false,
          onToggleMode = {
            mode = if (mode == InLoveThemeMode.COZY_CHRISTMAS) InLoveThemeMode.ROMANTIC_ROSE else InLoveThemeMode.COZY_CHRISTMAS
          },
        )
      }
    }

    composeTestRule.onNodeWithTag("btn_home_theme_switcher").assertIsDisplayed().assertTextContains("Noel Ấm Áp", substring = true)
    composeTestRule.onNodeWithTag("btn_home_theme_switcher").performClick()
    assertEquals(InLoveThemeMode.ROMANTIC_ROSE, mode)
  }
}
