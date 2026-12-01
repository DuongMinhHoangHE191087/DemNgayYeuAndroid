package com.example.shared.catalog

import com.example.shared.dossier.LoveLanguage
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

const val LOVE_CATALOG_SCHEMA_VERSION: Int = 1

@Serializable
data class LocalizedText(
    val vi: String = "",
    val en: String = "",
) {
    fun resolve(isEnglish: Boolean): String =
        if (isEnglish) en.ifBlank { vi } else vi.ifBlank { en }
}

@Serializable
enum class CatalogMarket(val code: String) {
    VN("VN"),
    US("US"),
    EU("EU"),
    KR("KR"),
    JP("JP"),
    GLOBAL("GLOBAL");

    companion object {
        fun fromCode(code: String?): CatalogMarket {
            val upper = code?.trim()?.uppercase() ?: return GLOBAL
            return entries.firstOrNull { it.code == upper } ?: GLOBAL
        }
    }
}

@Serializable
enum class BudgetTier {
    UNDER_300K,
    MID_300K_800K,
    PREMIUM_800K_2M,
    LUXURY_2M_PLUS,
    FLEXIBLE,
}

@Serializable
enum class RecipientTarget { FOR_HER, FOR_HIM, FOR_BOTH, ANY }

@Serializable
enum class SubtletyLevel { SUBTLE_EVERYDAY, BALANCED, PLAYFUL_STATEMENT }

@Serializable
enum class MilestoneKind { DAY_MILESTONE, YEAR_ANNIVERSARY, COUPLE_OCCASION }

@Serializable
enum class ItemSourceOrigin { BUNDLED_SEED, REMOTE_DYNAMIC, USER_CUSTOM, USER_AI_SAVED }

@Serializable
data class TaxonomyOption(
    val id: String,
    val label: LocalizedText,
    val emoji: String = "",
    val aliases: List<String> = emptyList(),
    val group: String = "",
    val deprecated: Boolean = false,
)

@Serializable
data class PreferenceTaxonomy(
    val markets: List<TaxonomyOption> = emptyList(),
    val interests: List<TaxonomyOption> = emptyList(),
    val occasions: List<TaxonomyOption> = emptyList(),
    val flowerTypes: List<TaxonomyOption> = emptyList(),
    val dietaryTags: List<TaxonomyOption> = emptyList(),
    val vibeTags: List<TaxonomyOption> = emptyList(),
)

@Serializable
data class MilestoneGuideItem(
    val id: String,
    val kind: MilestoneKind = MilestoneKind.COUPLE_OCCASION,
    val dayCount: Int? = null,
    val yearCount: Int? = null,
    val dateRule: String = "",
    val title: LocalizedText,
    val traditionalTheme: LocalizedText = LocalizedText("", ""),
    val modernTheme: LocalizedText = LocalizedText("", ""),
    val symbolicFlower: LocalizedText = LocalizedText("", ""),
    val emotionalMeaning: LocalizedText = LocalizedText("", ""),
    val prepLeadDays: Int = 7,
    val prepChecklist: List<LocalizedText> = emptyList(),
    val culturalTaboos: List<LocalizedText> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val tags: List<String> = emptyList(),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class FlowerCompanionPairing(
    val flowerTypeId: String,
    val flowerName: LocalizedText,
    val flowerMeaning: LocalizedText,
    val companionGift: LocalizedText,
    val whyItWorks: LocalizedText,
    val cardNoteSample: LocalizedText = LocalizedText("", ""),
)

@Serializable
data class GiftComboItem(
    val id: String,
    val title: LocalizedText,
    val summary: LocalizedText = LocalizedText("", ""),
    val recipient: RecipientTarget = RecipientTarget.ANY,
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val flowerPairing: FlowerCompanionPairing? = null,
    val components: List<LocalizedText> = emptyList(),
    val whyItWorks: LocalizedText = LocalizedText("", ""),
    val prepTips: LocalizedText = LocalizedText("", ""),
    val leadTimeDays: Int = 1,
    val occasionIds: List<String> = emptyList(),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val tabooConcepts: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class CoupleItemEntry(
    val id: String,
    val title: LocalizedText,
    val subtitle: LocalizedText = LocalizedText("", ""),
    val subtlety: SubtletyLevel = SubtletyLevel.SUBTLE_EVERYDAY,
    val category: String = "accessories",
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val whyCouplesLoveIt: LocalizedText = LocalizedText("", ""),
    val sizingOrPrepHint: LocalizedText = LocalizedText("", ""),
    val occasionIds: List<String> = emptyList(),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class DiningSpotIdea(
    val id: String,
    val title: LocalizedText,
    val cuisineCategory: LocalizedText = LocalizedText("", ""),
    val signatureDishes: List<LocalizedText> = emptyList(),
    val ambience: LocalizedText = LocalizedText("", ""),
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val reservationTips: LocalizedText = LocalizedText("", ""),
    val dietaryTags: List<String> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val occasionIds: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class OutingTrendIdea(
    val id: String,
    val title: LocalizedText,
    val trendSource: String = "",
    val vibeSummary: LocalizedText = LocalizedText("", ""),
    val stepByStepPlan: List<LocalizedText> = emptyList(),
    val pairedFoodIdea: LocalizedText = LocalizedText("", ""),
    val durationHours: Double = 3.0,
    val budgetTier: BudgetTier = BudgetTier.MID_300K_800K,
    val minVnd: Long = 0L,
    val maxVnd: Long = 0L,
    val minUsd: Int = 0,
    val maxUsd: Int = 0,
    val prepTips: LocalizedText = LocalizedText("", ""),
    val interestTags: List<String> = emptyList(),
    val loveLanguages: List<LoveLanguage> = emptyList(),
    val occasionIds: List<String> = emptyList(),
    val allergenTags: List<String> = emptyList(),
    val markets: List<String> = listOf("GLOBAL"),
    val origin: ItemSourceOrigin = ItemSourceOrigin.BUNDLED_SEED,
    val removed: Boolean = false,
)

@Serializable
data class LoveCatalogDocument(
    val schemaVersion: Int = LOVE_CATALOG_SCHEMA_VERSION,
    val catalogVersion: String = "1.0.0",
    val updatedAtIso: String = "",
    val taxonomy: PreferenceTaxonomy = PreferenceTaxonomy(),
    val milestones: List<MilestoneGuideItem> = emptyList(),
    val giftCombos: List<GiftComboItem> = emptyList(),
    val coupleItems: List<CoupleItemEntry> = emptyList(),
    val diningSpots: List<DiningSpotIdea> = emptyList(),
    val outingTrends: List<OutingTrendIdea> = emptyList(),
)

@Serializable
data class CatalogOverlayDocument(
    val schemaVersion: Int = LOVE_CATALOG_SCHEMA_VERSION,
    val overlayId: String = "user_local",
    val updatedAtEpochMs: Long = 0L,
    val taxonomyPatch: PreferenceTaxonomy = PreferenceTaxonomy(),
    val milestones: List<MilestoneGuideItem> = emptyList(),
    val giftCombos: List<GiftComboItem> = emptyList(),
    val coupleItems: List<CoupleItemEntry> = emptyList(),
    val diningSpots: List<DiningSpotIdea> = emptyList(),
    val outingTrends: List<OutingTrendIdea> = emptyList(),
    val deletedIds: Set<String> = emptySet(),
)

@Serializable
data class CatalogValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
)

object LoveCatalogJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    fun encodeDocument(doc: LoveCatalogDocument): String =
        json.encodeToString(LoveCatalogDocument.serializer(), doc)

    fun decodeDocumentOrNull(raw: String): LoveCatalogDocument? =
        if (raw.isBlank()) null else runCatching {
            json.decodeFromString(LoveCatalogDocument.serializer(), raw)
        }.getOrNull()

    fun encodeOverlay(overlay: CatalogOverlayDocument): String =
        json.encodeToString(CatalogOverlayDocument.serializer(), overlay)

    fun decodeOverlayOrNull(raw: String): CatalogOverlayDocument? =
        if (raw.isBlank()) null else runCatching {
            json.decodeFromString(CatalogOverlayDocument.serializer(), raw)
        }.getOrNull()

    fun encodeMetadata(metadata: CatalogCacheMetadata): String =
        json.encodeToString(CatalogCacheMetadata.serializer(), metadata)

    fun decodeMetadataOrNull(raw: String): CatalogCacheMetadata? =
        if (raw.isBlank()) null else runCatching {
            json.decodeFromString(CatalogCacheMetadata.serializer(), raw)
        }.getOrNull()

    fun parsePackOrOverlay(rawJson: String): CatalogOverlayDocument? {
        if (rawJson.isBlank()) return null
        val overlay = decodeOverlayOrNull(rawJson)
        if (overlay != null && (overlay.giftCombos.isNotEmpty() || overlay.coupleItems.isNotEmpty() ||
                overlay.diningSpots.isNotEmpty() || overlay.outingTrends.isNotEmpty() ||
                overlay.milestones.isNotEmpty() || overlay.deletedIds.isNotEmpty())) {
            return overlay
        }
        val doc = decodeDocumentOrNull(rawJson) ?: return overlay
        return CatalogOverlayDocument(
            schemaVersion = doc.schemaVersion,
            overlayId = "imported_pack_${doc.catalogVersion}",
            updatedAtEpochMs = 0L,
            taxonomyPatch = doc.taxonomy,
            milestones = doc.milestones,
            giftCombos = doc.giftCombos,
            coupleItems = doc.coupleItems,
            diningSpots = doc.diningSpots,
            outingTrends = doc.outingTrends,
            deletedIds = emptySet(),
        )
    }
}
