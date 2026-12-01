package com.example.ui.viewmodel.controllers

import com.example.data.catalog.CatalogSyncStatus
import com.example.data.catalog.LoveCatalogRepository
import com.example.shared.ai.GeminiSuggestedCatalogItem
import com.example.shared.ai.GeminiSuggestionKind
import com.example.shared.catalog.BudgetTier
import com.example.shared.catalog.CatalogOverlayDocument
import com.example.shared.catalog.CatalogRecommendationQuery
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.catalog.LoveCatalogDocument
import com.example.shared.catalog.LoveCatalogRecommendationEngine
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.MilestoneKind
import com.example.shared.catalog.RecipientTarget
import com.example.shared.catalog.ScoredCoupleItem
import com.example.shared.catalog.ScoredDiningSpot
import com.example.shared.catalog.ScoredGiftCombo
import com.example.shared.catalog.ScoredOutingTrend
import com.example.shared.catalog.SubtletyLevel
import com.example.shared.dossier.PartnerDossier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CatalogCategoryTab {
    COMBOS,
    COUPLE_ITEMS,
    DINING,
    OUTINGS,
    MILESTONES,
}

/**
 * Controller orchestrating Dynamic Love Catalog presentation state, filters,
 * multi-factor recommendation queries, and custom/AI item saving.
 */
class DynamicCatalogController(
    private val repository: LoveCatalogRepository,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    val mergedCatalog: StateFlow<LoveCatalogDocument> = repository.mergedCatalog
    val userOverlay: StateFlow<CatalogOverlayDocument> = repository.userOverlay
    val syncStatus: StateFlow<CatalogSyncStatus> = repository.syncStatus

    private val _selectedMarket = MutableStateFlow("VN")
    val selectedMarket: StateFlow<String> = _selectedMarket.asStateFlow()

    private val _selectedTab = MutableStateFlow(CatalogCategoryTab.COMBOS)
    val selectedTab: StateFlow<CatalogCategoryTab> = _selectedTab.asStateFlow()

    private val _flowerPairingFilter = MutableStateFlow<String?>(null)
    val flowerPairingFilter: StateFlow<String?> = _flowerPairingFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedBudgetTier = MutableStateFlow<BudgetTier?>(null)
    val selectedBudgetTier: StateFlow<BudgetTier?> = _selectedBudgetTier.asStateFlow()

    private val _selectedRecipient = MutableStateFlow<RecipientTarget?>(null)
    val selectedRecipient: StateFlow<RecipientTarget?> = _selectedRecipient.asStateFlow()

    private val _selectedSubtlety = MutableStateFlow<SubtletyLevel?>(null)
    val selectedSubtlety: StateFlow<SubtletyLevel?> = _selectedSubtlety.asStateFlow()

    fun selectMarket(marketCode: String) {
        _selectedMarket.value = marketCode.trim().uppercase()
    }

    fun selectTab(tab: CatalogCategoryTab) {
        _selectedTab.value = tab
    }

    fun selectFlowerFilter(flowerTypeId: String?) {
        _flowerPairingFilter.value = flowerTypeId?.takeIf { it.isNotBlank() }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectBudgetTier(tier: BudgetTier?) {
        _selectedBudgetTier.value = tier
    }

    fun selectRecipient(recipient: RecipientTarget?) {
        _selectedRecipient.value = recipient
    }

    fun selectSubtlety(subtlety: SubtletyLevel?) {
        _selectedSubtlety.value = subtlety
    }

    fun clearFilters() {
        _flowerPairingFilter.value = null
        _searchQuery.value = ""
        _selectedBudgetTier.value = null
        _selectedRecipient.value = null
        _selectedSubtlety.value = null
    }

    fun recommendGiftCombos(
        dossier: PartnerDossier = PartnerDossier(),
        isEnglish: Boolean = false,
        limit: Int = 30,
    ): List<ScoredGiftCombo> {
        val query = CatalogRecommendationQuery(
            marketCode = _selectedMarket.value,
            dossier = dossier,
            budgetTier = _selectedBudgetTier.value,
            recipient = _selectedRecipient.value,
            flowerTypeId = _flowerPairingFilter.value,
            searchQuery = _searchQuery.value,
            isEnglish = isEnglish,
            limit = limit,
        )
        return LoveCatalogRecommendationEngine.recommendGiftCombos(repository.mergedCatalog.value, query)
    }

    fun recommendFlowerPairings(
        dossier: PartnerDossier = PartnerDossier(),
        isEnglish: Boolean = false,
        limit: Int = 30,
    ): List<ScoredGiftCombo> {
        val query = CatalogRecommendationQuery(
            marketCode = _selectedMarket.value,
            dossier = dossier,
            budgetTier = _selectedBudgetTier.value,
            recipient = _selectedRecipient.value,
            searchQuery = _searchQuery.value,
            isEnglish = isEnglish,
            limit = limit,
        )
        return LoveCatalogRecommendationEngine.recommendFlowerPairings(
            repository.mergedCatalog.value,
            _flowerPairingFilter.value,
            query
        )
    }

    fun recommendCoupleItems(
        dossier: PartnerDossier = PartnerDossier(),
        isEnglish: Boolean = false,
        limit: Int = 30,
    ): List<ScoredCoupleItem> {
        val query = CatalogRecommendationQuery(
            marketCode = _selectedMarket.value,
            dossier = dossier,
            budgetTier = _selectedBudgetTier.value,
            subtlety = _selectedSubtlety.value,
            searchQuery = _searchQuery.value,
            isEnglish = isEnglish,
            limit = limit,
        )
        return LoveCatalogRecommendationEngine.recommendCoupleItems(repository.mergedCatalog.value, query)
    }

    fun recommendDiningSpots(
        dossier: PartnerDossier = PartnerDossier(),
        isEnglish: Boolean = false,
        dietaryFilter: String? = null,
        limit: Int = 30,
    ): List<ScoredDiningSpot> {
        val query = CatalogRecommendationQuery(
            marketCode = _selectedMarket.value,
            dossier = dossier,
            budgetTier = _selectedBudgetTier.value,
            dietaryFilter = dietaryFilter,
            searchQuery = _searchQuery.value,
            isEnglish = isEnglish,
            limit = limit,
        )
        return LoveCatalogRecommendationEngine.recommendDiningSpots(repository.mergedCatalog.value, query)
    }

    fun recommendOutingTrends(
        dossier: PartnerDossier = PartnerDossier(),
        isEnglish: Boolean = false,
        limit: Int = 30,
    ): List<ScoredOutingTrend> {
        val query = CatalogRecommendationQuery(
            marketCode = _selectedMarket.value,
            dossier = dossier,
            budgetTier = _selectedBudgetTier.value,
            searchQuery = _searchQuery.value,
            isEnglish = isEnglish,
            limit = limit,
        )
        return LoveCatalogRecommendationEngine.recommendOutingTrends(repository.mergedCatalog.value, query)
    }

    fun filterMilestones(
        searchQuery: String = _searchQuery.value,
        kind: MilestoneKind? = null,
    ): List<MilestoneGuideItem> {
        return LoveCatalogRecommendationEngine.filterMilestones(
            catalog = repository.mergedCatalog.value,
            marketCode = _selectedMarket.value,
            kind = kind,
            searchQuery = searchQuery,
        )
    }

    suspend fun addCustomItem(item: Any): CatalogOverlayDocument =
        repository.addCustomItem(item)

    suspend fun saveAiSuggestedItem(item: GeminiSuggestedCatalogItem): CatalogOverlayDocument? {
        val toSave: Any = when (item.kind) {
            GeminiSuggestionKind.GIFT_COMBO -> item.giftCombo?.copy(origin = ItemSourceOrigin.USER_AI_SAVED)
            GeminiSuggestionKind.COUPLE_ITEM -> item.coupleItem?.copy(origin = ItemSourceOrigin.USER_AI_SAVED)
            GeminiSuggestionKind.DINING_SPOT -> item.diningSpot?.copy(origin = ItemSourceOrigin.USER_AI_SAVED)
            GeminiSuggestionKind.OUTING_TREND -> item.outingTrend?.copy(origin = ItemSourceOrigin.USER_AI_SAVED)
            GeminiSuggestionKind.MILESTONE_OCCASION -> item.milestone?.copy(origin = ItemSourceOrigin.USER_AI_SAVED)
        } ?: return null
        return repository.addCustomItem(toSave)
    }

    suspend fun deleteUserItem(id: String): CatalogOverlayDocument =
        repository.deleteUserItem(id)

    suspend fun resetCustomOverlay() {
        repository.resetCustomOverlay()
    }

    suspend fun refreshCatalog(): Boolean =
        repository.refreshFromRemote(force = true)
}
