package com.example.shared.calendar

/** An occupation the user can pick. [key] is the stable value stored in the dossier. */
data class Occupation(val key: String, val labelVi: String, val labelEn: String, val emoji: String)

/** One yearly career day. [key] is globally unique and stable (used to derive reminder rows). */
data class CareerDay(
    val key: String,
    val month: Int,
    val day: Int,
    val titleVi: String,
    val titleEn: String,
    val emoji: String,
)

/**
 * Verified career days (plan 2026-11-23 section 3). Occupations without a shipped date
 * (it_engineer, other) return an empty list.
 * Scope rule (D3): ALL days always apply, VN_ONLY days apply only when region == "VN".
 */
object CareerDayCatalog {

    /** D2 order. */
    val occupations: List<Occupation> = listOf(
        Occupation("teacher", "Giáo viên", "Teacher", "👩‍🏫"),
        Occupation("doctor", "Bác sĩ", "Doctor", "🩺"),
        Occupation("nurse", "Điều dưỡng", "Nurse", "💉"),
        Occupation("pharmacist", "Dược sĩ", "Pharmacist", "💊"),
        Occupation("journalist", "Nhà báo", "Journalist", "📰"),
        Occupation("police", "Công an", "Police officer", "👮"),
        Occupation("lawyer", "Luật sư", "Lawyer", "⚖️"),
        Occupation("architect", "Kiến trúc sư", "Architect", "📐"),
        Occupation("business", "Doanh nhân", "Business owner", "💼"),
        Occupation("it_engineer", "Kỹ sư CNTT", "IT engineer", "💻"),
        Occupation("other", "Khác", "Other", "✨"),
    )

    private enum class Scope { ALL, VN_ONLY }

    private class Row(val scope: Scope, val day: CareerDay)

    private fun row(
        scope: Scope, occ: String, month: Int, day: Int,
        titleVi: String, titleEn: String, emoji: String,
    ) = Row(scope, CareerDay("${occ}_${day.toString().padStart(2, '0')}_${month.toString().padStart(2, '0')}", month, day, titleVi, titleEn, emoji))

    private val byOccupation: Map<String, List<Row>> = mapOf(
        "teacher" to listOf(
            row(Scope.VN_ONLY, "teacher", 11, 20, "Ngày Nhà giáo Việt Nam", "Vietnamese Teachers' Day", "🌻"),
            row(Scope.ALL, "teacher", 10, 5, "Ngày Quốc tế Nhà giáo", "World Teachers' Day", "🎓"),
        ),
        "doctor" to listOf(
            row(Scope.VN_ONLY, "doctor", 2, 27, "Ngày Thầy thuốc Việt Nam", "Vietnamese Doctors' Day", "🩺"),
        ),
        "nurse" to listOf(
            row(Scope.VN_ONLY, "nurse", 2, 27, "Ngày Thầy thuốc Việt Nam", "Vietnamese Doctors' Day", "🩺"),
            row(Scope.ALL, "nurse", 5, 12, "Ngày Quốc tế Điều dưỡng", "International Nurses Day", "💉"),
        ),
        "pharmacist" to listOf(
            row(Scope.VN_ONLY, "pharmacist", 2, 27, "Ngày Thầy thuốc Việt Nam", "Vietnamese Doctors' Day", "🩺"),
            row(Scope.ALL, "pharmacist", 9, 25, "Ngày Dược sĩ Thế giới", "World Pharmacists Day", "💊"),
        ),
        "journalist" to listOf(
            row(Scope.VN_ONLY, "journalist", 6, 21, "Ngày Báo chí Cách mạng Việt Nam", "Vietnamese Revolutionary Press Day", "📰"),
        ),
        "police" to listOf(
            row(Scope.VN_ONLY, "police", 8, 19, "Ngày Truyền thống Công an nhân dân", "Vietnamese People's Police Day", "👮"),
        ),
        "business" to listOf(
            row(Scope.VN_ONLY, "business", 10, 13, "Ngày Doanh nhân Việt Nam", "Vietnamese Entrepreneurs' Day", "💼"),
        ),
        // Decision 149/QD-TTg (14/01/2013), from Decree 46/SL of 10/10/1945.
        "lawyer" to listOf(
            row(Scope.VN_ONLY, "lawyer", 10, 10, "Ngày truyền thống Luật sư Việt Nam", "Vietnamese Lawyers' Traditional Day", "⚖️"),
        ),
        // Law 40/2019/QH14 on Architecture (earlier Decision 2008/QD-TTg of 04/11/2010).
        "architect" to listOf(
            row(Scope.VN_ONLY, "architect", 4, 27, "Ngày Kiến trúc Việt Nam", "Vietnam Architecture Day", "📐"),
        ),
    )

    fun daysFor(occupationKey: String, region: String): List<CareerDay> =
        byOccupation[occupationKey].orEmpty()
            .filter { it.scope == Scope.ALL || region == "VN" }
            .map { it.day }
}
