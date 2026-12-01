package com.example.shared.catalog

import com.example.shared.catalog.fakes.FakeLoveCatalogStore
import com.example.shared.dossier.LoveLanguage
import com.example.shared.dossier.PartnerDossier
import com.example.shared.dossier.PartnerFoodAndCare
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LoveCatalogTest {

    @Test
    fun catalogModels_serializeAndDeserializeCleanly() {
        val doc = LoveCatalogDocument(
            schemaVersion = 1,
            catalogVersion = "1.0.0",
            updatedAtIso = "2026-11-20T12:00:00Z",
            taxonomy = PreferenceTaxonomy(
                markets = listOf(
                    TaxonomyOption(id = "VN", label = LocalizedText(vi = "Việt Nam", en = "Vietnam")),
                ),
            ),
            milestones = listOf(
                MilestoneGuideItem(
                    id = "m_100",
                    kind = MilestoneKind.DAY_MILESTONE,
                    dayCount = 100,
                    title = LocalizedText(vi = "100 Ngày Yêu", en = "100 Days of Love"),
                ),
            ),
            giftCombos = listOf(
                GiftComboItem(
                    id = "combo_1",
                    title = LocalizedText(vi = "Hoa hồng & nến thơm", en = "Pastel roses & scented candle"),
                    summary = LocalizedText(vi = "Bộ đôi lãng mạn", en = "Romantic duo"),
                    recipient = RecipientTarget.FOR_HER,
                    budgetTier = BudgetTier.MID_300K_800K,
                    minVnd = 350_000L,
                    maxVnd = 600_000L,
                    flowerPairing = FlowerCompanionPairing(
                        flowerTypeId = "pastel_rose",
                        flowerName = LocalizedText(vi = "Hoa hồng pastel", en = "Pastel roses"),
                        flowerMeaning = LocalizedText(vi = "Tình yêu dịu dàng", en = "Gentle love"),
                        companionGift = LocalizedText(vi = "Nến thơm tinh dầu", en = "Aromatherapy candle"),
                        whyItWorks = LocalizedText(vi = "Hương thơm dịu kết hợp sắc hoa", en = "Soft scent complements flower colors"),
                    ),
                    interestTags = listOf("flowers_scents"),
                    loveLanguages = listOf(LoveLanguage.RECEIVING_GIFTS),
                    markets = listOf("VN", "GLOBAL"),
                ),
            ),
        )

        val jsonString = LoveCatalogJson.encodeDocument(doc)
        val decoded = LoveCatalogJson.decodeDocumentOrNull(jsonString)

        assertNotNull(decoded)
        assertEquals(doc.schemaVersion, decoded.schemaVersion)
        assertEquals(doc.catalogVersion, decoded.catalogVersion)
        assertEquals(1, decoded.milestones.size)
        assertEquals(1, decoded.giftCombos.size)
        assertEquals("combo_1", decoded.giftCombos.first().id)
        assertNotNull(decoded.giftCombos.first().flowerPairing)
        assertEquals("pastel_rose", decoded.giftCombos.first().flowerPairing?.flowerTypeId)
    }

    @Test
    fun catalogMerger_mergesBundledRemoteAndOverlayDeterministically() {
        val bundled = LoveCatalogDocument(
            catalogVersion = "1.0.0",
            giftCombos = listOf(
                GiftComboItem(id = "c1", title = LocalizedText("C1 Bundled", "C1 Bundled")),
                GiftComboItem(id = "c2", title = LocalizedText("C2 Bundled", "C2 Bundled")),
            ),
        )

        val remote = LoveCatalogDocument(
            catalogVersion = "1.1.0",
            giftCombos = listOf(
                GiftComboItem(id = "c2", title = LocalizedText("C2 Remote", "C2 Remote")),
                GiftComboItem(id = "c3", title = LocalizedText("C3 Remote", "C3 Remote")),
            ),
        )

        val overlay = CatalogOverlayDocument(
            giftCombos = listOf(
                GiftComboItem(id = "c1", title = LocalizedText("C1 User Custom", "C1 User Custom")),
                GiftComboItem(id = "c4", title = LocalizedText("C4 User Custom", "C4 User Custom")),
            ),
            deletedIds = setOf("c3"),
        )

        val merged = LoveCatalogMerger.merge(bundled, remote, overlay)

        assertEquals("1.1.0", merged.catalogVersion)
        val comboIds = merged.giftCombos.map { it.id }
        assertEquals(listOf("c1", "c2", "c4"), comboIds)
        assertEquals("C1 User Custom", merged.giftCombos.first { it.id == "c1" }.title.vi)
        assertEquals(ItemSourceOrigin.USER_CUSTOM, merged.giftCombos.first { it.id == "c1" }.origin)
        assertEquals("C2 Remote", merged.giftCombos.first { it.id == "c2" }.title.vi)
        assertEquals(ItemSourceOrigin.REMOTE_DYNAMIC, merged.giftCombos.first { it.id == "c2" }.origin)
        assertFalse(merged.giftCombos.any { it.id == "c3" })
    }

    @Test
    fun recommendationEngine_excludesAllergiesAndDislikes() {
        val catalog = LoveCatalogDocument(
            giftCombos = listOf(
                GiftComboItem(
                    id = "combo_flowers",
                    title = LocalizedText("Bó hoa tươi", "Fresh flower bouquet"),
                    summary = LocalizedText("Hoa thơm", "Sweet flowers"),
                    allergenTags = listOf("pollen"),
                ),
                GiftComboItem(
                    id = "combo_book",
                    title = LocalizedText("Cuốn sách kỷ niệm", "Anniversary memory book"),
                    summary = LocalizedText("Ý nghĩa", "Meaningful"),
                    interestTags = listOf("books"),
                ),
            ),
            diningSpots = listOf(
                DiningSpotIdea(
                    id = "dining_seafood",
                    title = LocalizedText("Nhà hàng hải sản biển", "Seafood Bistro"),
                    cuisineCategory = LocalizedText("Hải sản", "Seafood"),
                    signatureDishes = listOf(LocalizedText("Cua rang me", "Tamarind crab")),
                    allergenTags = listOf("seafood"),
                ),
                DiningSpotIdea(
                    id = "dining_pasta",
                    title = LocalizedText("Nhà hàng Ý ấm cúng", "Cozy Italian Pasta"),
                    cuisineCategory = LocalizedText("Ý", "Italian"),
                    signatureDishes = listOf(LocalizedText("Mì Ý sốt kem nấm", "Truffle mushroom pasta")),
                ),
            ),
        )

        val dossier = PartnerDossier(
            foodAndCare = PartnerFoodAndCare(
                allergies = listOf("hải sản", "phấn hoa"),
            ),
            interestCategories = setOf("books"),
        )

        val comboQuery = CatalogRecommendationQuery(dossier = dossier)
        val combos = LoveCatalogRecommendationEngine.recommendGiftCombos(catalog, comboQuery)
        assertEquals(1, combos.size)
        assertEquals("combo_book", combos.first().item.id)

        val diningQuery = CatalogRecommendationQuery(dossier = dossier)
        val spots = LoveCatalogRecommendationEngine.recommendDiningSpots(catalog, diningQuery)
        assertEquals(1, spots.size)
        assertEquals("dining_pasta", spots.first().item.id)
    }

    @Test
    fun recommendationEngine_flowerPairingFilter_andBudgetFiltering() {
        val catalog = LoveCatalogDocument(
            giftCombos = listOf(
                GiftComboItem(
                    id = "combo_rose",
                    title = LocalizedText("Hồng đỏ & Socola", "Red Roses & Chocolates"),
                    summary = LocalizedText("Combo cổ điển", "Classic combo"),
                    budgetTier = BudgetTier.MID_300K_800K,
                    minVnd = 500_000L,
                    flowerPairing = FlowerCompanionPairing(
                        flowerTypeId = "rose",
                        flowerName = LocalizedText("Hoa hồng", "Roses"),
                        flowerMeaning = LocalizedText("Tình yêu", "Love"),
                        companionGift = LocalizedText("Socola", "Chocolates"),
                        whyItWorks = LocalizedText("Kinh điển", "Classic"),
                    ),
                ),
                GiftComboItem(
                    id = "combo_tulip",
                    title = LocalizedText("Tulip & Son dưỡng", "Tulips & Lip balm"),
                    summary = LocalizedText("Dễ thương", "Cute"),
                    budgetTier = BudgetTier.MID_300K_800K,
                    minVnd = 400_000L,
                    flowerPairing = FlowerCompanionPairing(
                        flowerTypeId = "tulip",
                        flowerName = LocalizedText("Tulip", "Tulips"),
                        flowerMeaning = LocalizedText("Sự hoàn hảo", "Perfection"),
                        companionGift = LocalizedText("Son dưỡng", "Lip balm"),
                        whyItWorks = LocalizedText("Dịu ngọt", "Gentle"),
                    ),
                ),
                GiftComboItem(
                    id = "combo_luxury",
                    title = LocalizedText("Trang sức & Hoa lan", "Jewelry & Orchids"),
                    summary = LocalizedText("Sang trọng", "Luxury"),
                    budgetTier = BudgetTier.LUXURY_2M_PLUS,
                    minVnd = 3_000_000L,
                ),
            ),
        )

        val tulipQuery = CatalogRecommendationQuery(
            flowerTypeId = "tulip",
            maxBudgetVnd = 1_000_000L,
        )
        val tulipCombos = LoveCatalogRecommendationEngine.recommendFlowerPairings(catalog, "tulip", tulipQuery)
        assertEquals(1, tulipCombos.size)
        assertEquals("combo_tulip", tulipCombos.first().item.id)

        val budgetQuery = CatalogRecommendationQuery(
            maxBudgetVnd = 600_000L,
        )
        val budgetCombos = LoveCatalogRecommendationEngine.recommendGiftCombos(catalog, budgetQuery)
        assertEquals(2, budgetCombos.size)
        assertFalse(budgetCombos.any { it.item.id == "combo_luxury" })
    }

    @Test
    fun fakeLoveCatalogStore_getMergedCatalogAndAddCustomItem() = runTest {
        val initialDoc = LoveCatalogDocument(
            catalogVersion = "1.0.0",
            giftCombos = listOf(
                GiftComboItem(id = "init_1", title = LocalizedText("Init 1", "Init 1")),
            ),
        )
        val store = FakeLoveCatalogStore(
            seedJson = LoveCatalogJson.encodeDocument(initialDoc),
        )

        val merged = store.getMergedCatalog()
        assertEquals(1, merged.giftCombos.size)

        val customCombo = GiftComboItem(
            id = "custom_1",
            title = LocalizedText("Custom combo", "Custom combo"),
            summary = LocalizedText("Mine", "Mine"),
        )
        val updatedOverlay = store.addCustomItem(customCombo)
        assertEquals(1, updatedOverlay.giftCombos.size)
        assertEquals("custom_1", updatedOverlay.giftCombos.first().id)
        assertEquals(ItemSourceOrigin.USER_CUSTOM, updatedOverlay.giftCombos.first().origin)

        val mergedAfterCustom = store.getMergedCatalog()
        assertEquals(2, mergedAfterCustom.giftCombos.size)
        assertTrue(mergedAfterCustom.giftCombos.any { it.id == "custom_1" })
    }
}
