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

    fun recommendGiftCombos(
        catalog: LoveCatalogDocument,
        query: CatalogRecommendationQuery,
    ): List<ScoredGiftCombo> {
        val effectiveMaxVnd = query.maxBudgetVnd ?: query.dossier.budgetMaxVnd.takeIf { it > 0L }
        val cleanSearch = PartnerInterestCatalog.stripDiacritics(query.searchQuery.trim().lowercase())

        return catalog.giftCombos.asSequence()
            .filter { !it.removed }
            .filter { hasNoAllergyConflict(query.dossier, it.allergenTags, it.tabooConcepts, listOf(it.title.vi, it.title.en, it.summary.vi, it.summary.en)) }
            .filter { matchesBudgetTier(query.budgetTier, it.budgetTier) }
            .filter { effectiveMaxVnd == null || it.minVnd <= 0L || it.minVnd <= effectiveMaxVnd }
            .filter { matchesRecipient(query.recipient, it.recipient) }
            .filter { query.flowerTypeId.isNullOrBlank() || it.flowerPairing?.flowerTypeId.equals(query.flowerTypeId, ignoreCase = true) }
            .filter { query.occasionId.isNullOrBlank() || it.occasionIds.isEmpty() || it.occasionIds.contains("any") || it.occasionIds.contains(query.occasionId) }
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
                    marketCode = query.marketCode,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                    query = query,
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
        val effectiveMaxVnd = query.maxBudgetVnd ?: query.dossier.budgetMaxVnd.takeIf { it > 0L }
        val cleanSearch = PartnerInterestCatalog.stripDiacritics(query.searchQuery.trim().lowercase())

        return catalog.coupleItems.asSequence()
            .filter { !it.removed }
            .filter { hasNoAllergyConflict(query.dossier, it.allergenTags, emptyList(), listOf(it.title.vi, it.title.en, it.subtitle.vi, it.subtitle.en)) }
            .filter { matchesBudgetTier(query.budgetTier, it.budgetTier) }
            .filter { effectiveMaxVnd == null || it.minVnd <= 0L || it.minVnd <= effectiveMaxVnd }
            .filter { query.subtlety == null || it.subtlety == query.subtlety }
            .filter { query.occasionId.isNullOrBlank() || it.occasionIds.isEmpty() || it.occasionIds.contains("any") || it.occasionIds.contains(query.occasionId) }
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
                    marketCode = query.marketCode,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                    query = query,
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
        val effectiveMaxVnd = query.maxBudgetVnd ?: query.dossier.budgetMaxVnd.takeIf { it > 0L }
        val cleanSearch = PartnerInterestCatalog.stripDiacritics(query.searchQuery.trim().lowercase())

        return catalog.diningSpots.asSequence()
            .filter { !it.removed }
            .filter {
                val dishes = it.signatureDishes.flatMap { d -> listOf(d.vi, d.en) }
                hasNoAllergyConflict(query.dossier, it.allergenTags, emptyList(), listOf(it.title.vi, it.title.en) + dishes)
            }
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
                    marketCode = query.marketCode,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                    query = query,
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
        val effectiveMaxVnd = query.maxBudgetVnd ?: query.dossier.budgetMaxVnd.takeIf { it > 0L }
        val cleanSearch = PartnerInterestCatalog.stripDiacritics(query.searchQuery.trim().lowercase())

        return catalog.outingTrends.asSequence()
            .filter { !it.removed }
            .filter { hasNoAllergyConflict(query.dossier, it.allergenTags, emptyList(), listOf(it.title.vi, it.title.en, it.vibeSummary.vi, it.vibeSummary.en)) }
            .filter { matchesBudgetTier(query.budgetTier, it.budgetTier) }
            .filter { effectiveMaxVnd == null || it.minVnd <= 0L || it.minVnd <= effectiveMaxVnd }
            .filter { query.occasionId.isNullOrBlank() || it.occasionIds.isEmpty() || it.occasionIds.contains("any") || it.occasionIds.contains(query.occasionId) }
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
                    marketCode = query.marketCode,
                    markets = item.markets,
                    occasionIds = item.occasionIds,
                    interestTags = item.interestTags,
                    loveLanguages = item.loveLanguages,
                    origin = item.origin,
                    titleVi = item.title.vi,
                    titleEn = item.title.en,
                    query = query,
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
        dossier: PartnerDossier,
        allergenTags: List<String>,
        tabooConcepts: List<String>,
        textSnippets: List<String>,
    ): Boolean {
        val allergiesAndDislikes = (dossier.foodAndCare.allergies + dossier.foodAndCare.dislikesOrTaboos)
            .map { PartnerInterestCatalog.stripDiacritics(it.trim().lowercase()) }
            .filter { it.isNotBlank() }

        if (allergiesAndDislikes.isEmpty()) return true

        val itemTokens = mutableSetOf<String>()
        allergenTags.forEach { itemTokens.add(PartnerInterestCatalog.stripDiacritics(it.lowercase())) }
        tabooConcepts.forEach { itemTokens.add(PartnerInterestCatalog.stripDiacritics(it.lowercase())) }
        val combinedText = PartnerInterestCatalog.stripDiacritics(textSnippets.joinToString(" ").lowercase())

        for (allergy in allergiesAndDislikes) {
            if (itemTokens.any { it.contains(allergy) || allergy.contains(it) }) return false

            val aliases = ALLERGY_ALIASES.entries.firstOrNull { (_, list) ->
                list.any { alias -> allergy.contains(alias) || alias.contains(allergy) }
            }?.value ?: listOf(allergy)

            for (alias in aliases) {
                if (itemTokens.contains(alias)) return false
                if (alias.length >= 3 && combinedText.contains(alias)) return false
            }
        }

        return true
    }

    private fun scoreItem(
        marketCode: String,
        markets: List<String>,
        occasionIds: List<String>,
        interestTags: List<String>,
        loveLanguages: List<LoveLanguage>,
        origin: ItemSourceOrigin,
        titleVi: String,
        titleEn: String,
        query: CatalogRecommendationQuery,
    ): Pair<Int, List<LocalizedText>> {
        var score = 20
        val reasons = mutableListOf<LocalizedText>()
        val dossier = query.dossier
        val marketNorm = marketCode.trim().uppercase()

        if (markets.any { it.equals(marketNorm, ignoreCase = true) }) {
            score += 14
        } else if (markets.any { it.equals("GLOBAL", ignoreCase = true) }) {
            score += 6
        } else {
            score -= 18
        }

        val normalizedDossierInterests = dossier.interestCategories.map {
            PartnerInterestCatalog.normalizeInterestKey(it)
        }.filter { it.isNotBlank() }.toSet()

        var interestHits = 0
        for (tag in interestTags) {
            val normTag = PartnerInterestCatalog.normalizeInterestKey(tag)
            if (normTag in normalizedDossierInterests) {
                interestHits++
            }
        }
        if (interestHits > 0) {
            val boost = (interestHits * 16).coerceAtMost(48)
            score += boost
            val meta = PartnerInterestCatalog.metaFor(interestTags.firstOrNull() ?: "")
            val labelVi = meta?.labelVi ?: "sở thích"
            val labelEn = meta?.labelEn ?: "interest"
            reasons.add(LocalizedText(vi = "Hợp sở thích $labelVi", en = "Matches $labelEn"))
        }

        var loveLangHits = 0
        for (lang in loveLanguages) {
            if (lang in dossier.loveLanguages) {
                loveLangHits++
            }
        }
        if (loveLangHits > 0) {
            val boost = (loveLangHits * 12).coerceAtMost(24)
            score += boost
            val lang = loveLanguages.firstOrNull { it in dossier.loveLanguages }
            val vi = lang?.titleVi ?: "ngôn ngữ yêu"
            val en = lang?.titleEn ?: "love language"
            reasons.add(LocalizedText(vi = "Đúng $vi", en = "Fits $en"))
        }

        val freeform = PartnerInterestCatalog.stripDiacritics(
            "${dossier.freeformLikes} ${dossier.foodAndCare.favoriteFoods.joinToString(" ")} " +
                "${dossier.foodAndCare.goToDrinks} ${dossier.sizes.favoriteColors.joinToString(" ")} " +
                dossier.sizes.favoriteScents.joinToString(" ")
        ).lowercase()

        val itemText = PartnerInterestCatalog.stripDiacritics("$titleVi $titleEn").lowercase()
        var tokenHits = 0
        if (freeform.isNotBlank()) {
            val words = freeform.split(' ', ',', ';', '.').map { it.trim() }.filter { it.length >= 3 }
            for (w in words) {
                if (itemText.contains(w)) {
                    tokenHits++
                }
            }
        }
        if (tokenHits > 0) {
            val boost = (tokenHits * 8).coerceAtMost(24)
            score += boost
            reasons.add(LocalizedText(vi = "Khớp gu chi tiết của người thương", en = "Matches partner's specific tastes"))
        }

        if (!query.occasionId.isNullOrBlank()) {
            if (occasionIds.contains(query.occasionId) || occasionIds.contains("any")) {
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

        val cleanTitleVi = PartnerInterestCatalog.stripDiacritics(titleVi.trim().lowercase())
        val cleanTitleEn = PartnerInterestCatalog.stripDiacritics(titleEn.trim().lowercase())
        val givenTitles = dossier.giftHistory.map {
            PartnerInterestCatalog.stripDiacritics(it.title.trim().lowercase())
        }
        if (givenTitles.any { it.isNotBlank() && (it == cleanTitleVi || it == cleanTitleEn || cleanTitleVi.contains(it) || cleanTitleEn.contains(it)) }) {
            score -= 35
        }

        return score to reasons
    }
}
