package com.example.shared.update

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateNoticeRulesTest {

    @Test
    fun shouldShowNotice_installedAtOrAboveMin_isFalse() {
        assertFalse(shouldShowNotice(installed = 5, store = 6, minVersion = 5, dismissedFor = null))
        assertFalse(shouldShowNotice(installed = 7, store = 7, minVersion = 5, dismissedFor = null))
    }

    @Test
    fun shouldShowNotice_storeNull_isFalse() {
        assertFalse(shouldShowNotice(installed = 1, store = null, minVersion = 5, dismissedFor = null))
    }

    @Test
    fun shouldShowNotice_storeBelowMin_isFalse() {
        assertFalse(shouldShowNotice(installed = 1, store = 4, minVersion = 5, dismissedFor = null))
    }

    @Test
    fun shouldShowNotice_dismissedForMin_isFalse() {
        assertFalse(shouldShowNotice(installed = 1, store = 5, minVersion = 5, dismissedFor = 5))
    }

    @Test
    fun shouldShowNotice_allMet_isTrue() {
        assertTrue(shouldShowNotice(installed = 1, store = 5, minVersion = 5, dismissedFor = null))
    }

    @Test
    fun shouldShowNotice_dismissedForOlderMin_isTrue() {
        assertTrue(shouldShowNotice(installed = 1, store = 6, minVersion = 5, dismissedFor = 3))
    }

    @Test
    fun isDue_nullLast_isTrue() {
        assertTrue(isDue(lastMs = null, nowMs = 1_000L))
    }

    @Test
    fun isDue_exactlyPeriodElapsed_isTrue() {
        assertTrue(isDue(lastMs = 1_000L, nowMs = 1_000L + NOTICE_PERIOD_MS))
    }

    @Test
    fun isDue_justUnderPeriod_isFalse() {
        assertFalse(isDue(lastMs = 1_000L, nowMs = 1_000L + NOTICE_PERIOD_MS - 1))
    }

    @Test
    fun isDue_clockWentBackwards_isTrue() {
        assertTrue(isDue(lastMs = 5_000L, nowMs = 1_000L))
    }
}
