package com.example.shared.catalog

import com.example.shared.dossier.LoveLanguage
import com.example.shared.dossier.PartnerDossier
import com.example.shared.dossier.PartnerInterestCatalog
import kotlinx.serialization.Serializable

@Serializable
data class CatalogRecommendationQuery(
    val marketCode: String = "VN",
    val dossier: PartnerDossier = PartnerDossier(),
    val budgetTier: BudgetTier? = null,
    val maxBudgetVnd: Long? = null,
    val occasionId: String? = null,
    val recipient: RecipientTarget? = null,
    val flowerTypeId: String? = null,
    val subtlety: SubtletyLevel? = null,
    val dietaryFilter: String? = null,
    val searchQuery: String = "",
    val isEnglish: Boolean = false,
    val limit: Int = 20,
)

@Serializable
data class ScoredGiftCombo(
    val item: GiftComboItem,
    val score: Int,
    val matchReasons: List<LocalizedText>,
)

@Serializable
data class ScoredCoupleItem(
    val item: CoupleItemEntry,
    val score: Int,
    val matchReasons: List<LocalizedText>,
)

@Serializable
data class ScoredDiningSpot(
    val item: DiningSpotIdea,
    val score: Int,
    val matchReasons: List<LocalizedText>,
)

@Serializable
data class ScoredOutingTrend(
    val item: OutingTrendIdea,
    val score: Int,
    val matchReasons: List<LocalizedText>,
)

object LoveCatalogRecommendationEngine {

    private val ALLERGY_ALIASES: Map<String, List<String>> = mapOf(
        "pollen" to listOf("pollen", "phan hoa", "hoa", "flower"),
        "nuts" to listOf("nuts", "peanuts", "peanut", "dau phong", "lac", "hat"),
        "dairy" to listOf("dairy", "milk", "sua", "lactose", "cheese", "phomai"),
        "caffeine" to listOf("caffeine", "coffee", "ca phe", "espresso"),
        "scent" to listOf("scent", "perfume", "nuoc hoa", "mui nong", "huong lieu", "fragrance"),
        "seafood" to listOf("seafood", "hai san", "tom", "cua", "ca", "muc", "shrimp", "crab"),
        "alcohol" to listOf("alcohol", "con", "ruou", "bia", "wine", "beer", "cocktail"),
        "gluten" to listOf("gluten", "lua mi", "wheat", "bread", "banh mi"),
    )

    private class PreparedQuery(query: CatalogRecommendationQuery) {
        val dossier: PartnerDossier = query.dossier
        val marketNorm: String = query.marketCode.trim().uppercase()
        val effectiveMaxVnd: Long? = query.maxBudgetVnd ?: dossier.budgetMaxVnd.takeIf { it > 0L }
        val cleanSearch: String = PartnerInterestCatalog.stripDiacritics(query.searchQuery.trim().lowercase())
        val occasionId: String? = query.occasionId
        val dossierLoveLanguages: Set<LoveLanguage> = dossier.loveLanguages

        val allergyChecks: List<Pair<String, List<String>>> = run {
            val raw = dossier.foodAndCare.allergies + dossier.foodAndCare.dislikesOrTaboos
            if (raw.isEmpty()) emptyList()
            else raw.mapNotNull { item ->
                val clean = PartnerInterestCatalog.stripDiacritics(item.trim().lowercase())
                if (clean.isBlank()) null
                else {
                    val aliases = ALLERGY_ALIASES.entries.firstOrNull { (_, list) ->
                        list.any { alias -> clean.contains(alias) || alias.contains(clean) }
                    }?.value ?: listOf(clean)
                    clean to aliases
                }
            }
        }

        val normalizedDossierInterests: Set<String> = if (dossier.interestCategories.isEmpty()) {
            emptySet()
        } else {
            dossier.interestCategories
                .map { PartnerInterestCatalog.normalizeInterestKey(it) }
                .filter { it.isNotBlank() }
                .toSet()
        }

        val freeformWords: List<String> = run {
            val freeform = PartnerInterestCatalog.stripDiacritics(
                buildString {
                    append(dossier.freeformLikes)
                    if (dossier.foodAndCare.favoriteFoods.isNotEmpty()) {
                        append(' '); dossier.foodAndCare.favoriteFoods.joinTo(this, " ")
                    }
                    if (dossier.foodAndCare.goToDrinks.isNotEmpty()) {
                        append(' '); append(dossier.foodAndCare.goToDrinks)
                    }
                    if (dossier.sizes.favoriteColors.isNotEmpty()) {
                        append(' '); dossier.sizes.favoriteColors.joinTo(this, " ")
                    }
                    if (dossier.sizes.favoriteScents.isNotEmpty()) {
                        append(' '); dossier.sizes.favoriteScents.joinTo(this, " ")
                    }
                }
            ).lowercase()
            if (freeform.isBlank()) emptyList()
            else freeform.split(' ', ',', ';', '.').mapNotNull { w ->
                val t = w.trim()
                if (t.length >= 3) t else null
            }
        }

        val givenTitles: List<String> = if (dossier.giftHistory.isEmpty()) {
            emptyList()
        } else {
            dossier.giftHistory.mapNotNull { rec ->
                PartnerInterestCatalog.stripDiacritics(rec.title.trim().lowercase()).ifBlank { null }
            }
        }
    }

    fun recommendGiftCombos(
        catalog: LoveCatalogDocument,
        query: CatalogRecommendationQuery,
    ): List<ScoredGiftCombo> {
        val prepared = PreparedQuery(query)
        val effectiveMaxVnd = prepared.effectiveMaxVnd
        val cleanSearch = prepared.cleanSearch

        return catalog.giftCombos.asSequence()
            .filter { !it.removed }
            .filter { matchesBudgetTier(query.budgetTier, it.budgetTier) }
            .filter { effectiveMaxVnd == null || it.minVnd <= 0L || it.minVnd <= effectiveMaxVnd }
            .filter { matchesRecipient(query.recipient, it.recipient) }
            .filter { query.flowerTypeId.isNullOrBlank() || it.flowerPairing?.flowerTypeId.equals(query.flowerTypeId, ignoreCase = true) }
            .filter { query.occasionId.isNullOrBlank() || it.occasionIds.isEmpty() || it.occasionIds.contains("any") || it.occasionIds.contains(query.occasionId) }
            .filter { hasNoAllergyConflict(prepared, it.allergenTags, it.tabooConcepts, it.title.vi, it.title.en, it.summary.vi, it.summary.en) }
            .filter {
                if (cleanSearch.isEmpty()) true else {
                    val searchable = PartnerInterestCatalog.stripDiacritics(
                        "${it.title.vi} ${it.title.en} ${it.summary.vi} ${it.summary.en} ${it.interestTags.joinToString(" ")}"
                    ).lowercase()
                    searchable.contains(cleanSearch)
                }
            }
            .map { item ->
                val (score, reasons) = scoreItem(
                    prepared = prepared,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                )
                ScoredGiftCombo(item = item, score = score, matchReasons = reasons)
            }
            .sortedWith(compareByDescending<ScoredGiftCombo> { it.score }.thenBy { it.item.id })
            .take(query.limit.coerceAtLeast(1))
            .toList()
    }

    fun recommendFlowerPairings(
        catalog: LoveCatalogDocument,
        flowerTypeId: String?,
        query: CatalogRecommendationQuery,
    ): List<ScoredGiftCombo> {
        val flowerQuery = query.copy(flowerTypeId = flowerTypeId?.takeIf { it.isNotBlank() })
        return recommendGiftCombos(catalog, flowerQuery)
            .filter { it.item.flowerPairing != null }
    }

    fun recommendCoupleItems(
        catalog: LoveCatalogDocument,
        query: CatalogRecommendationQuery,
    ): List<ScoredCoupleItem> {
        val prepared = PreparedQuery(query)
        val effectiveMaxVnd = prepared.effectiveMaxVnd
        val cleanSearch = prepared.cleanSearch

        return catalog.coupleItems.asSequence()
            .filter { !it.removed }
            .filter { matchesBudgetTier(query.budgetTier, it.budgetTier) }
            .filter { effectiveMaxVnd == null || it.minVnd <= 0L || it.minVnd <= effectiveMaxVnd }
            .filter { query.subtlety == null || it.subtlety == query.subtlety }
            .filter { query.occasionId.isNullOrBlank() || it.occasionIds.isEmpty() || it.occasionIds.contains("any") || it.occasionIds.contains(query.occasionId) }
            .filter { hasNoAllergyConflict(prepared, it.allergenTags, emptyList(), it.title.vi, it.title.en, it.subtitle.vi, it.subtitle.en) }
            .filter {
                if (cleanSearch.isEmpty()) true else {
                    val searchable = PartnerInterestCatalog.stripDiacritics(
                        "${it.title.vi} ${it.title.en} ${it.subtitle.vi} ${it.subtitle.en} ${it.interestTags.joinToString(" ")}"
                    ).lowercase()
                    searchable.contains(cleanSearch)
                }
            }
            .map { item ->
                val (score, reasons) = scoreItem(
                    prepared = prepared,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                )
                ScoredCoupleItem(item = item, score = score, matchReasons = reasons)
            }
            .sortedWith(compareByDescending<ScoredCoupleItem> { it.score }.thenBy { it.item.id })
            .take(query.limit.coerceAtLeast(1))
            .toList()
    }

    fun recommendDiningSpots(
        catalog: LoveCatalogDocument,
        query: CatalogRecommendationQuery,
    ): List<ScoredDiningSpot> {
        val prepared = PreparedQuery(query)
        val effectiveMaxVnd = prepared.effectiveMaxVnd
        val cleanSearch = prepared.cleanSearch

        return catalog.diningSpots.asSequence()
            .filter { !it.removed }
            .filter { matchesBudgetTier(query.budgetTier, it.budgetTier) }
            .filter { effectiveMaxVnd == null || it.minVnd <= 0L || it.minVnd <= effectiveMaxVnd }
            .filter {
                query.dietaryFilter.isNullOrBlank() || it.dietaryTags.any { tag ->
                    tag.contains(query.dietaryFilter, ignoreCase = true)
                } || it.cuisineCategory.vi.contains(query.dietaryFilter, ignoreCase = true) ||
                    it.cuisineCategory.en.contains(query.dietaryFilter, ignoreCase = true)
            }
            .filter { query.occasionId.isNullOrBlank() || it.occasionIds.isEmpty() || it.occasionIds.contains("any") || it.occasionIds.contains(query.occasionId) }
            .filter {
                if (prepared.allergyChecks.isEmpty()) true else {
                    val snippets = ArrayList<String>(2 + it.signatureDishes.size * 2)
                    snippets.add(it.title.vi); snippets.add(it.title.en)
                    it.signatureDishes.forEach { d -> snippets.add(d.vi); snippets.add(d.en) }
                    hasNoAllergyConflictList(prepared, it.allergenTags, emptyList(), snippets)
                }
            }
            .filter {
                if (cleanSearch.isEmpty()) true else {
                    val dishes = it.signatureDishes.joinToString(" ") { d -> "${d.vi} ${d.en}" }
                    val searchable = PartnerInterestCatalog.stripDiacritics(
                        "${it.title.vi} ${it.title.en} ${it.cuisineCategory.vi} ${it.cuisineCategory.en} $dishes"
                    ).lowercase()
                    searchable.contains(cleanSearch)
                }
            }
            .map { item ->
                val (score, reasons) = scoreItem(
                    prepared = prepared,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                )
                ScoredDiningSpot(item = item, score = score, matchReasons = reasons)
            }
            .sortedWith(compareByDescending<ScoredDiningSpot> { it.score }.thenBy { it.item.id })
            .take(query.limit.coerceAtLeast(1))
            .toList()
    }

    fun recommendOutingTrends(
        catalog: LoveCatalogDocument,
        query: CatalogRecommendationQuery,
    ): List<ScoredOutingTrend> {
        val prepared = PreparedQuery(query)
        val effectiveMaxVnd = prepared.effectiveMaxVnd
        val cleanSearch = prepared.cleanSearch

        return catalog.outingTrends.asSequence()
            .filter { !it.removed }
            .filter { matchesBudgetTier(query.budgetTier, it.budgetTier) }
            .filter { effectiveMaxVnd == null || it.minVnd <= 0L || it.minVnd <= effectiveMaxVnd }
            .filter { query.occasionId.isNullOrBlank() || it.occasionIds.isEmpty() || it.occasionIds.contains("any") || it.occasionIds.contains(query.occasionId) }
            .filter { hasNoAllergyConflict(prepared, it.allergenTags, emptyList(), it.title.vi, it.title.en, it.vibeSummary.vi, it.vibeSummary.en) }
            .filter {
                if (cleanSearch.isEmpty()) true else {
                    val searchable = PartnerInterestCatalog.stripDiacritics(
                        "${it.title.vi} ${it.title.en} ${it.vibeSummary.vi} ${it.vibeSummary.en} ${it.trendSource} ${it.interestTags.joinToString(" ")}"
                    ).lowercase()
                    searchable.contains(cleanSearch)
                }
            }
            .map { item ->
                val (score, reasons) = scoreItem(
                    prepared = prepared,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                )
                ScoredOutingTrend(item = item, score = score, matchReasons = reasons)
            }
            .sortedWith(compareByDescending<ScoredOutingTrend> { it.score }.thenBy { it.item.id })
            .take(query.limit.coerceAtLeast(1))
            .toList()
    }

    fun filterMilestones(
        catalog: LoveCatalogDocument,
        marketCode: String = "VN",
        kind: MilestoneKind? = null,
        searchQuery: String = "",
    ): List<MilestoneGuideItem> {
        val cleanSearch = PartnerInterestCatalog.stripDiacritics(searchQuery.trim().lowercase())
        val marketNorm = marketCode.trim().uppercase()

        return catalog.milestones.asSequence()
            .filter { !it.removed }
            .filter { kind == null || it.kind == kind }
            .filter {
                it.markets.isEmpty() || it.markets.any { m ->
                    m.equals(marketNorm, ignoreCase = true) || m.equals("GLOBAL", ignoreCase = true)
                }
            }
            .filter {
                if (cleanSearch.isEmpty()) true else {
                    val searchable = PartnerInterestCatalog.stripDiacritics(
                        "${it.title.vi} ${it.title.en} ${it.dateRule} ${it.traditionalTheme.vi} ${it.traditionalTheme.en} ${it.tags.joinToString(" ")}"
                    ).lowercase()
                    searchable.contains(cleanSearch)
                }
            }
            .toList()
    }

    private fun matchesBudgetTier(filter: BudgetTier?, itemTier: BudgetTier): Boolean =
        filter == null || filter == BudgetTier.FLEXIBLE || itemTier == BudgetTier.FLEXIBLE || filter == itemTier

    private fun matchesRecipient(filter: RecipientTarget?, itemRecipient: RecipientTarget): Boolean =
        filter == null || filter == RecipientTarget.ANY || itemRecipient == RecipientTarget.ANY || filter == itemRecipient

    private fun hasNoAllergyConflict(
        prepared: PreparedQuery,
        allergenTags: List<String>,
        tabooConcepts: List<String>,
        s1: String,
        s2: String,
        s3: String,
        s4: String,
    ): Boolean {
        if (prepared.allergyChecks.isEmpty()) return true
        val combinedText = PartnerInterestCatalog.stripDiacritics("$s1 $s2 $s3 $s4".lowercase())
        return checkAllergyAgainstText(prepared.allergyChecks, allergenTags, tabooConcepts, combinedText)
    }

    private fun hasNoAllergyConflictList(
        prepared: PreparedQuery,
        allergenTags: List<String>,
        tabooConcepts: List<String>,
        textSnippets: List<String>,
    ): Boolean {
        if (prepared.allergyChecks.isEmpty()) return true
        val combinedText = PartnerInterestCatalog.stripDiacritics(textSnippets.joinToString(" ").lowercase())
        return checkAllergyAgainstText(prepared.allergyChecks, allergenTags, tabooConcepts, combinedText)
    }

    private fun checkAllergyAgainstText(
        checks: List<Pair<String, List<String>>>,
        allergenTags: List<String>,
        tabooConcepts: List<String>,
        combinedText: String,
    ): Boolean {
        val itemTokens = HashSet<String>(allergenTags.size + tabooConcepts.size + 2)
        for (i in allergenTags.indices) itemTokens.add(PartnerInterestCatalog.stripDiacritics(allergenTags[i].lowercase()))
        for (i in tabooConcepts.indices) itemTokens.add(PartnerInterestCatalog.stripDiacritics(tabooConcepts[i].lowercase()))

        for (i in checks.indices) {
            val (allergy, aliases) = checks[i]
            if (itemTokens.any { it.contains(allergy) || allergy.contains(it) }) return false
            for (j in aliases.indices) {
                val alias = aliases[j]
                if (alias in itemTokens) return false
                if (alias.length >= 3 && combinedText.contains(alias)) return false
            }
        }
        return true
    }

    private fun scoreItem(
        prepared: PreparedQuery,
        markets: List<String>,
        occasionIds: List<String>,
        interestTags: List<String>,
        loveLanguages: List<LoveLanguage>,
        origin: ItemSourceOrigin,
        titleVi: String,
        titleEn: String,
    ): Pair<Int, List<LocalizedText>> {
        var score = 20
        val reasons = ArrayList<LocalizedText>(4)
        val marketNorm = prepared.marketNorm

        if (markets.any { it.equals(marketNorm, ignoreCase = true) }) {
            score += 14
        } else if (markets.any { it.equals("GLOBAL", ignoreCase = true) }) {
            score += 6
        } else {
            score -= 18
        }

        val normalizedInterests = prepared.normalizedDossierInterests
        if (normalizedInterests.isNotEmpty() && interestTags.isNotEmpty()) {
            var interestHits = 0
            for (i in interestTags.indices) {
                if (PartnerInterestCatalog.normalizeInterestKey(interestTags[i]) in normalizedInterests) {
                    interestHits++
                }
            }
            if (interestHits > 0) {
                score += (interestHits * 16).coerceAtMost(48)
                val meta = PartnerInterestCatalog.metaFor(interestTags[0])
                reasons.add(LocalizedText(vi = "Hợp sở thích ${meta?.labelVi ?: "sở thích"}", en = "Matches ${meta?.labelEn ?: "interest"}"))
            }
        }

        val dossierLangs = prepared.dossierLoveLanguages
        if (dossierLangs.isNotEmpty() && loveLanguages.isNotEmpty()) {
            var loveLangHits = 0
            var firstLang: LoveLanguage? = null
            for (i in loveLanguages.indices) {
                val lang = loveLanguages[i]
                if (lang in dossierLangs) {
                    loveLangHits++
                    if (firstLang == null) firstLang = lang
                }
            }
            if (loveLangHits > 0) {
                score += (loveLangHits * 12).coerceAtMost(24)
                reasons.add(LocalizedText(vi = "Đúng ${firstLang?.titleVi ?: "ngôn ngữ yêu"}", en = "Fits ${firstLang?.titleEn ?: "love language"}"))
            }
        }

        val words = prepared.freeformWords
        if (words.isNotEmpty()) {
            val itemText = PartnerInterestCatalog.stripDiacritics("$titleVi $titleEn").lowercase()
            var tokenHits = 0
            for (i in words.indices) {
                if (itemText.contains(words[i])) tokenHits++
            }
            if (tokenHits > 0) {
                score += (tokenHits * 8).coerceAtMost(24)
                reasons.add(LocalizedText(vi = "Khớp gu chi tiết của người thương", en = "Matches partner's specific tastes"))
            }
        }

        val occasionId = prepared.occasionId
        if (!occasionId.isNullOrBlank()) {
            if (occasionIds.contains(occasionId) || occasionIds.contains("any")) {
                score += 15
                reasons.add(LocalizedText(vi = "Hoàn hảo cho dịp này", en = "Perfect for this occasion"))
            }
        }

        if (origin == ItemSourceOrigin.USER_CUSTOM || origin == ItemSourceOrigin.USER_AI_SAVED) {
            score += 8
            val vi = if (origin == ItemSourceOrigin.USER_AI_SAVED) "Gợi ý AI đã lưu" else "Mục tùy chỉnh của bạn"
            val en = if (origin == ItemSourceOrigin.USER_AI_SAVED) "Saved AI idea" else "Your custom idea"
            reasons.add(LocalizedText(vi = vi, en = en))
        }

        val givenTitles = prepared.givenTitles
        if (givenTitles.isNotEmpty()) {
            val cleanTitleVi = PartnerInterestCatalog.stripDiacritics(titleVi.trim().lowercase())
            val cleanTitleEn = PartnerInterestCatalog.stripDiacritics(titleEn.trim().lowercase())
            for (i in givenTitles.indices) {
                val g = givenTitles[i]
                if (g == cleanTitleVi || g == cleanTitleEn || cleanTitleVi.contains(g) || cleanTitleEn.contains(g)) {
                    score -= 35
                    break
                }
            }
        }

        return score to reasons
    }
}
