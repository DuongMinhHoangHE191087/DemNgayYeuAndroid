package com.example.ui.screens.gift

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareerHintTest {

  private val noInternationalDayVi = "Chưa có ngày quốc tế cho nghề này. Chọn Việt Nam để nhận ngày của nghề ở Việt Nam."
  private val noInternationalDayEn = "No international day for this job yet. Choose Vietnam to get its Vietnamese day."
  private val noDayAtAllVi = "Nghề này chưa có ngày kỷ niệm riêng nên chưa có nhắc."
  private val noDayAtAllEn = "This job has no day of its own, so there is no reminder."

  @Test
  fun noOccupationShowsNoHint() {
    assertNull(careerHint("", "VN", isEnglish = false))
    assertNull(careerHint("", "INTL", isEnglish = true))
  }

  @Test
  fun vietnameseListsTheDatesAsDayAndMonth() {
    assertEquals("Nhắc 1 ngày trước và đúng ngày 27/02", careerHint("doctor", "VN", isEnglish = false))
  }

  // English readers cannot tell 02/03 from 03/02, so the hint names the month.
  @Test
  fun englishNamesTheMonth() {
    assertEquals("Reminder 1 day before and on 27 Feb", careerHint("doctor", "VN", isEnglish = true))
    assertEquals("Reminder 1 day before and on 12 May", careerHint("nurse", "INTL", isEnglish = true))
  }

  @Test
  fun everyDayOfTheChoiceIsListed() {
    val vi = careerHint("teacher", "VN", isEnglish = false).orEmpty()
    assertTrue(vi, "20/11" in vi && "05/10" in vi)
    val en = careerHint("teacher", "VN", isEnglish = true).orEmpty()
    assertTrue(en, "20 Nov" in en && "5 Oct" in en)
  }

  @Test
  fun aVietnameseOnlyJobOutsideVietnamSaysWhyAndHowToGetTheDay() {
    assertEquals(noInternationalDayVi, careerHint("doctor", "INTL", isEnglish = false))
    assertEquals(noInternationalDayEn, careerHint("doctor", "INTL", isEnglish = true))
  }

  @Test
  fun aJobWithoutAnyDaySaysThereIsNoReminder() {
    listOf("it_engineer", "other", "a_key_from_an_older_build").forEach { key ->
      listOf("VN", "INTL").forEach { region ->
        assertEquals("$key $region", noDayAtAllVi, careerHint(key, region, isEnglish = false))
        assertEquals("$key $region", noDayAtAllEn, careerHint(key, region, isEnglish = true))
      }
    }
  }

  @Test
  fun aNeverSavedEnglishSheetOpensOnInternational() {
    assertEquals("INTL", initialRegion("VN", updatedAtEpochMs = 0L, isEnglish = true))
    assertEquals("INTL", initialRegion("", updatedAtEpochMs = 0L, isEnglish = true))
  }

  @Test
  fun aNeverSavedVietnameseSheetOpensOnVietnam() {
    assertEquals("VN", initialRegion("VN", updatedAtEpochMs = 0L, isEnglish = false))
    assertEquals("VN", initialRegion("", updatedAtEpochMs = 0L, isEnglish = false))
  }

  // Once saved the choice belongs to the user, whatever language the screen is in now.
  @Test
  fun aSavedDossierKeepsItsOwnRegion() {
    assertEquals("VN", initialRegion("VN", updatedAtEpochMs = 5L, isEnglish = true))
    assertEquals("INTL", initialRegion("INTL", updatedAtEpochMs = 5L, isEnglish = false))
    assertEquals("VN", initialRegion("", updatedAtEpochMs = 5L, isEnglish = true))
  }

  @Test
  fun aNeverSavedDossierWithAnExplicitRegionKeepsIt() {
    assertEquals("HN", initialRegion("HN", updatedAtEpochMs = 0L, isEnglish = true))
  }

  @Test
  fun thePermissionIsAskedOnlyForAJobThatWillRemindOnAndroid13AndUp() {
    assertTrue(shouldAskNotificationPermission(33, granted = false, occupation = "doctor", region = "VN"))
    assertTrue(shouldAskNotificationPermission(35, granted = false, occupation = "nurse", region = "INTL"))
    assertFalse("already granted", shouldAskNotificationPermission(33, granted = true, occupation = "doctor", region = "VN"))
    assertFalse("no runtime permission before 13", shouldAskNotificationPermission(32, granted = false, occupation = "doctor", region = "VN"))
    assertFalse("a Vietnamese-only job abroad makes no reminder", shouldAskNotificationPermission(33, granted = false, occupation = "doctor", region = "INTL"))
    assertFalse("no occupation", shouldAskNotificationPermission(33, granted = false, occupation = "", region = "VN"))
    assertFalse("a job without a day", shouldAskNotificationPermission(34, granted = false, occupation = "it_engineer", region = "VN"))
  }
}
