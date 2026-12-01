package com.example.ui.screens.gift

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.shared.calendar.CareerDayCatalog
import com.example.shared.dossier.PartnerDossier
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class DossierOccupationPickerTest {

  @get:Rule val composeTestRule = createComposeRule()

  // The chip label comes from CareerDayCatalog (nurse = "Điều dưỡng"); "Y tá" is not a catalog label.
  private val nurseLabel = "Điều dưỡng"

  private fun showSheet(dossier: PartnerDossier, isEnglish: Boolean = false, onSave: (PartnerDossier) -> Unit) {
    composeTestRule.setContent {
      MyApplicationTheme {
        PartnerDossierSheet(
          dossier = dossier,
          isVip = false,
          isEnglish = isEnglish,
          onDismiss = {},
          onSaveDossier = onSave,
          onAddSecretNote = { _, _ -> },
          onToggleSecretNotePurchased = { _, _ -> },
          onRemoveSecretNote = {},
          onOpenPaywall = {},
        )
      }
    }
  }

  @Test
  fun selectingNurseAndSavingStoresOccupationKey() {
    var saved: PartnerDossier? = null
    showSheet(PartnerDossier()) { saved = it }

    composeTestRule.onNodeWithText(nurseLabel).performScrollTo().performClick()
    composeTestRule.onNodeWithTag("btn_save_partner_dossier").performClick()

    assertEquals("nurse", saved?.occupation)
  }

  @Test
  fun tappingTheSelectedOccupationAgainClearsIt() {
    var saved: PartnerDossier? = null
    showSheet(PartnerDossier(occupation = "nurse")) { saved = it }

    composeTestRule.onNodeWithText(nurseLabel).performScrollTo().performClick()
    composeTestRule.onNodeWithTag("btn_save_partner_dossier").performClick()

    assertEquals("", saved?.occupation)
  }

  // AGENTS.md / DESIGN.md: every tap target is at least 48 dp. The chips come from InLoveChoiceChip (MinTouchBox).
  @Test
  fun everyOccupationChipKeepsA48dpTouchTarget() {
    showSheet(PartnerDossier()) { }

    val tags = CareerDayCatalog.occupations.map { "dossier_occupation_${it.key}" } + listOf("dossier_region_vn", "dossier_region_intl")
    tags.forEach { tag ->
      composeTestRule.onNodeWithTag(tag)
        .performScrollTo()
        .assertHeightIsAtLeast(48.dp)
        .assertWidthIsAtLeast(48.dp)
    }
  }

  private fun hint() = composeTestRule.onNodeWithTag("dossier_career_hint")

  // The "VN" default was never a choice, so an English reader who never saved starts on International.
  @Test
  fun aNeverSavedEnglishSheetOpensOnInternationalAndSavesIt() {
    var saved: PartnerDossier? = null
    showSheet(PartnerDossier(), isEnglish = true) { saved = it }

    composeTestRule.onNodeWithTag("btn_save_partner_dossier").performClick()

    assertEquals("INTL", saved?.occasionRegion)
  }

  @Test
  fun aNeverSavedVietnameseSheetStaysOnVietnam() {
    var saved: PartnerDossier? = null
    showSheet(PartnerDossier()) { saved = it }

    composeTestRule.onNodeWithTag("btn_save_partner_dossier").performClick()

    assertEquals("VN", saved?.occasionRegion)
  }

  // Once saved the region belongs to the user, whatever language the screen is in now.
  @Test
  fun aSavedDossierKeepsItsOwnRegionWhateverTheLanguage() {
    var saved: PartnerDossier? = null
    showSheet(PartnerDossier(occasionRegion = "VN", updatedAtEpochMs = 5L), isEnglish = true) { saved = it }

    composeTestRule.onNodeWithTag("btn_save_partner_dossier").performClick()

    assertEquals("VN", saved?.occasionRegion)
  }

  @Test
  fun aVietnameseOnlyJobOnInternationalSaysWhyAndTheVietnamChipBringsTheDayBack() {
    showSheet(PartnerDossier(occupation = "doctor"), isEnglish = true) { }

    hint().performScrollTo().assertTextEquals("No international day for this job yet. Choose Vietnam to get its Vietnamese day.")
    composeTestRule.onNodeWithTag("dossier_region_vn").performScrollTo().performClick()

    hint().assertTextEquals("Reminder 1 day before and on 27 Feb")
  }

  @Test
  fun aJobWithoutADaySaysThereIsNoReminder() {
    showSheet(PartnerDossier(occupation = "it_engineer")) { }

    hint().performScrollTo().assertTextEquals("Nghề này chưa có ngày kỷ niệm riêng nên chưa có nhắc.")
  }

  @Test
  fun noOccupationShowsNoHint() {
    showSheet(PartnerDossier()) { }

    hint().assertDoesNotExist()
  }
}
