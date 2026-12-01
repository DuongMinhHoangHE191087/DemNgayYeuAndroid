package com.example.shared.calendar

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CareerDayCatalogTest {

    private fun md(key: String, region: String) =
        CareerDayCatalog.daysFor(key, region).map { it.day to it.month }

    @Test
    fun occupations_followD2Order() {
        assertEquals(
            listOf(
                "teacher", "doctor", "nurse", "pharmacist", "journalist", "police",
                "lawyer", "architect", "business", "it_engineer", "other",
            ),
            CareerDayCatalog.occupations.map { it.key },
        )
    }

    @Test
    fun noDateOccupations_returnEmpty() {
        for (key in listOf("", "  ", "unknown", "other", "it_engineer")) {
            assertTrue(CareerDayCatalog.daysFor(key, "VN").isEmpty(), key)
            assertTrue(CareerDayCatalog.daysFor(key, "INTL").isEmpty(), key)
        }
    }

    @Test
    fun lawyer_vnOnly() {
        // Decision 149/QD-TTg (14/01/2013): Vietnamese Lawyers' Traditional Day = 10/10.
        assertEquals(listOf(10 to 10), md("lawyer", "VN"))
        assertTrue(md("lawyer", "INTL").isEmpty())
    }

    @Test
    fun architect_vnOnly() {
        // Law 40/2019/QH14 on Architecture: Vietnam Architecture Day = 27/04.
        assertEquals(listOf(27 to 4), md("architect", "VN"))
        assertTrue(md("architect", "INTL").isEmpty())
    }

    @Test
    fun teacher_vnAndIntl() {
        assertEquals(listOf(20 to 11, 5 to 10), md("teacher", "VN"))
        assertEquals(listOf(5 to 10), md("teacher", "INTL"))
    }

    @Test
    fun doctor_vnOnly() {
        assertEquals(listOf(27 to 2), md("doctor", "VN"))
        assertTrue(md("doctor", "INTL").isEmpty())
    }

    @Test
    fun nurse_vnAndIntl() {
        assertEquals(listOf(27 to 2, 12 to 5), md("nurse", "VN"))
        assertEquals(listOf(12 to 5), md("nurse", "INTL"))
    }

    @Test
    fun otherShippedRows() {
        assertEquals(listOf(27 to 2, 25 to 9), md("pharmacist", "VN"))
        assertEquals(listOf(25 to 9), md("pharmacist", "INTL"))
        assertEquals(listOf(21 to 6), md("journalist", "VN"))
        assertEquals(listOf(19 to 8), md("police", "VN"))
        assertEquals(listOf(13 to 10), md("business", "VN"))
        assertTrue(md("police", "INTL").isEmpty())
    }

    @Test
    fun allDayKeys_areUniqueAndDatesValid() {
        val all = CareerDayCatalog.occupations.flatMap { CareerDayCatalog.daysFor(it.key, "VN") }
        assertEquals(all.size, all.map { it.key }.toSet().size)
        val maxDays = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        for (d in all) {
            assertTrue(d.month in 1..12, d.key)
            assertTrue(d.day in 1..maxDays[d.month - 1], d.key)
        }
    }
}
