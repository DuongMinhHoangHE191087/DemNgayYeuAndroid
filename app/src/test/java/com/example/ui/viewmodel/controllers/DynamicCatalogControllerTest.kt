package com.example.ui.viewmodel.controllers

import com.example.data.catalog.LoveCatalogRepository
import com.example.data.catalog.RemoteCatalogSyncGateway
import com.example.shared.ai.GeminiSuggestedCatalogItem
import com.example.shared.ai.GeminiSuggestionKind
import com.example.shared.catalog.BudgetTier
import com.example.shared.catalog.FlowerCompanionPairing
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.catalog.LocalizedText
import com.example.shared.catalog.LoveCatalogDocument
import com.example.shared.catalog.LoveCatalogJson
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.MilestoneKind
import com.example.shared.catalog.RecipientTarget
import com.example.shared.catalog.fakes.FakeLoveCatalogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DynamicCatalogControllerTest {

    private lateinit var fakeStore: FakeLoveCatalogStore
    private lateinit var repository: LoveCatalogRepository
    private lateinit var controller: DynamicCatalogController

    private val seedDoc = LoveCatalogDocument(
        giftCombos = listOf(
            GiftComboItem(
                id = "combo_1",
                title = LocalizedText(vi = "Hoa hồng pastel & Son dưỡng", en = "Pastel Roses & Lip Balm"),
                summary = LocalizedText(vi = "Combo hoa ngọt ngào", en = "Sweet floral combo"),
                budgetTier = BudgetTier.MID_300K_800K,
                recipient = RecipientTarget.FOR_HER,
                flowerPairing = FlowerCompanionPairing(
                    flowerTypeId = "pastel_rose",
                    flowerName = LocalizedText(vi = "Hoa hồng", en = "Rose"),
                    flowerMeaning = LocalizedText(vi = "Tình yêu dịu dàng", en = "Gentle love"),
                    companionGift = LocalizedText(vi = "Son dưỡng DHC", en = "Lip balm"),
                    whyItWorks = LocalizedText(vi = "Ấm áp và chăm sóc", en = "Warm and caring"),
                ),
                markets = listOf("VN", "GLOBAL"),
            ),
            GiftComboItem(
                id = "combo_2",
                title = LocalizedText(vi = "Bình giữ nhiệt & Cà phê", en = "Tumbler & Coffee"),
                summary = LocalizedText(vi = "Combo thực tế", en = "Practical combo"),
                budgetTier = BudgetTier.UNDER_300K,
                recipient = RecipientTarget.FOR_HIM,
                markets = listOf("VN"),
            ),
        ),
        milestones = listOf(
            MilestoneGuideItem(
                id = "ms_100",
                kind = MilestoneKind.DAY_MILESTONE,
                dayCount = 100,
                title = LocalizedText(vi = "100 Ngày Yêu", en = "100 Days in Love"),
                markets = listOf("VN", "KR", "GLOBAL"),
            ),
        ),
    )

    @Before
    fun setUp() = runBlocking {
        fakeStore = FakeLoveCatalogStore(
            seedJson = LoveCatalogJson.encodeDocument(seedDoc),
        )
        val gateway = RemoteCatalogSyncGateway(
            isOnlineProvider = { false },
            ioDispatcher = Dispatchers.Unconfined,
        )
        repository = LoveCatalogRepository(
            catalogStore = fakeStore,
            remoteGateway = gateway,
            ioDispatcher = Dispatchers.Unconfined,
        )
        repository.initialize()
        controller = DynamicCatalogController(repository)
    }

    @Test
    fun testTabAndFilterSelections() {
        assertEquals("VN", controller.selectedMarket.value)
        assertEquals(CatalogCategoryTab.COMBOS, controller.selectedTab.value)

        controller.selectMarket("KR")
        assertEquals("KR", controller.selectedMarket.value)

        controller.selectTab(CatalogCategoryTab.COUPLE_ITEMS)
        assertEquals(CatalogCategoryTab.COUPLE_ITEMS, controller.selectedTab.value)

        controller.selectFlowerFilter("pastel_rose")
        assertEquals("pastel_rose", controller.flowerPairingFilter.value)

        controller.updateSearchQuery("son")
        assertEquals("son", controller.searchQuery.value)

        controller.selectBudgetTier(BudgetTier.MID_300K_800K)
        assertEquals(BudgetTier.MID_300K_800K, controller.selectedBudgetTier.value)

        controller.clearFilters()
        assertEquals(null, controller.flowerPairingFilter.value)
        assertEquals("", controller.searchQuery.value)
        assertEquals(null, controller.selectedBudgetTier.value)
    }

    @Test
    fun testRecommendGiftCombosWithFilters() {
        val allCombos = controller.recommendGiftCombos()
        assertEquals(2, allCombos.size)

        // Filter by flower
        controller.selectFlowerFilter("pastel_rose")
        val flowerCombos = controller.recommendFlowerPairings()
        assertEquals(1, flowerCombos.size)
        assertEquals("combo_1", flowerCombos.first().item.id)

        // Filter by search
        controller.clearFilters()
        controller.updateSearchQuery("cà phê")
        val searchCombos = controller.recommendGiftCombos()
        assertEquals(1, searchCombos.size)
        assertEquals("combo_2", searchCombos.first().item.id)
    }

    @Test
    fun testAddCustomItemAndOverlayReactiveUpdate() = runBlocking {
        val customCombo = GiftComboItem(
            id = "custom_1",
            title = LocalizedText(vi = "Bữa tối nến thơm", en = "Candlelight dinner"),
            summary = LocalizedText(vi = "Tự nấu tại nhà", en = "Home cooked"),
            budgetTier = BudgetTier.MID_300K_800K,
            origin = ItemSourceOrigin.USER_CUSTOM,
        )

        controller.addCustomItem(customCombo)

        val updatedCombos = controller.recommendGiftCombos()
        assertTrue(updatedCombos.any { it.item.id == "custom_1" })
        assertEquals(1, controller.userOverlay.value.giftCombos.size)
    }

    @Test
    fun testSaveAiSuggestedItem() = runBlocking {
        val aiSuggestion = GeminiSuggestedCatalogItem(
            suggestionId = "sug_1",
            kind = GeminiSuggestionKind.GIFT_COMBO,
            giftCombo = GiftComboItem(
                id = "ai_combo_1",
                title = LocalizedText(vi = "Hộp nhạc gỗ khắc tên", en = "Engraved Music Box"),
                summary = LocalizedText(vi = "Ý tưởng từ Gemini", en = "Idea from Gemini"),
            ),
        )

        val overlay = controller.saveAiSuggestedItem(aiSuggestion)
        assertNotNull(overlay)
        assertEquals(1, overlay?.giftCombos?.size)
        assertEquals(ItemSourceOrigin.USER_AI_SAVED, overlay?.giftCombos?.first()?.origin)
    }

    @Test
    fun testDeleteUserItem() = runBlocking {
        val customCombo = GiftComboItem(
            id = "custom_del",
            title = LocalizedText(vi = "Mục tạm", en = "Temp Item"),
            summary = LocalizedText(vi = "Mô tả", en = "Summary"),
        )
        controller.addCustomItem(customCombo)
        assertEquals(1, controller.userOverlay.value.giftCombos.size)

        controller.deleteUserItem("custom_del")
        assertEquals(0, controller.userOverlay.value.giftCombos.size)
        assertTrue(controller.userOverlay.value.deletedIds.contains("custom_del"))
    }
}
