package com.example.ios

import com.example.shared.ai.AiGiftAdviceBundle
import com.example.shared.ai.AiGiftAdviceJson
import com.example.shared.ai.AiGiftRequest
import com.example.shared.ai.GeminiModelCatalog
import com.example.shared.ai.GeminiModelOption
import com.example.shared.ai.GeminiQaRequest
import com.example.shared.ai.GeminiQaResponse
import com.example.shared.ai.GeminiRestWireCodec
import com.example.shared.catalog.CatalogOverlayDocument
import com.example.shared.catalog.CatalogRecommendationQuery
import com.example.shared.catalog.CatalogValidationResult
import com.example.shared.catalog.LoveCatalogDocument
import com.example.shared.catalog.LoveCatalogJson
import com.example.shared.catalog.LoveCatalogMerger
import com.example.shared.catalog.LoveCatalogRecommendationEngine
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.MilestoneKind
import com.example.shared.catalog.ScoredCoupleItem
import com.example.shared.catalog.ScoredDiningSpot
import com.example.shared.catalog.ScoredGiftCombo
import com.example.shared.catalog.ScoredOutingTrend
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Pure KMP catalog retrieval, merging and recommendation engine bridge for Swift.
 */
class IosLoveCatalogFacade {

    fun mergeCatalogJson(bundledJson: String, remoteJson: String, overlayJson: String): String { // no-throw: falls back to bundled JSON on malformed remote/overlay
        val bundled = LoveCatalogJson.decodeDocumentOrNull(bundledJson) ?: LoveCatalogDocument()
        val remote = LoveCatalogJson.decodeDocumentOrNull(remoteJson)
        val overlay = LoveCatalogJson.decodeOverlayOrNull(overlayJson)
        val merged = LoveCatalogMerger.merge(bundled, remote, overlay)
        return LoveCatalogJson.encodeDocument(merged)
    }

    fun validateCatalogJson(rawJson: String): String { // no-throw: returns serialized CatalogValidationResult
        val doc = LoveCatalogJson.decodeDocumentOrNull(rawJson)
        val result = if (doc == null) {
            CatalogValidationResult(isValid = false, errors = listOf("Malformed or empty JSON document"))
        } else {
            LoveCatalogMerger.validateDocument(doc)
        }
        return LoveCatalogJson.json.encodeToString(CatalogValidationResult.serializer(), result)
    }

    @Throws(Exception::class)
    fun recommendGiftCombosJson(catalogJson: String, queryJson: String): String {
        val catalog = LoveCatalogJson.decodeDocumentOrNull(catalogJson)
            ?: throw IllegalArgumentException("Invalid catalog JSON")
        val query = LoveCatalogJson.json.decodeFromString(CatalogRecommendationQuery.serializer(), queryJson)
        val results = LoveCatalogRecommendationEngine.recommendGiftCombos(catalog, query)
        return LoveCatalogJson.json.encodeToString(ListSerializer(ScoredGiftCombo.serializer()), results)
    }

    @Throws(Exception::class)
    fun recommendCoupleItemsJson(catalogJson: String, queryJson: String): String {
        val catalog = LoveCatalogJson.decodeDocumentOrNull(catalogJson)
            ?: throw IllegalArgumentException("Invalid catalog JSON")
        val query = LoveCatalogJson.json.decodeFromString(CatalogRecommendationQuery.serializer(), queryJson)
        val results = LoveCatalogRecommendationEngine.recommendCoupleItems(catalog, query)
        return LoveCatalogJson.json.encodeToString(ListSerializer(ScoredCoupleItem.serializer()), results)
    }

    @Throws(Exception::class)
    fun recommendDiningSpotsJson(catalogJson: String, queryJson: String): String {
        val catalog = LoveCatalogJson.decodeDocumentOrNull(catalogJson)
            ?: throw IllegalArgumentException("Invalid catalog JSON")
        val query = LoveCatalogJson.json.decodeFromString(CatalogRecommendationQuery.serializer(), queryJson)
        val results = LoveCatalogRecommendationEngine.recommendDiningSpots(catalog, query)
        return LoveCatalogJson.json.encodeToString(ListSerializer(ScoredDiningSpot.serializer()), results)
    }

    @Throws(Exception::class)
    fun recommendOutingTrendsJson(catalogJson: String, queryJson: String): String {
        val catalog = LoveCatalogJson.decodeDocumentOrNull(catalogJson)
            ?: throw IllegalArgumentException("Invalid catalog JSON")
        val query = LoveCatalogJson.json.decodeFromString(CatalogRecommendationQuery.serializer(), queryJson)
        val results = LoveCatalogRecommendationEngine.recommendOutingTrends(catalog, query)
        return LoveCatalogJson.json.encodeToString(ListSerializer(ScoredOutingTrend.serializer()), results)
    }

    fun filterMilestonesJson(catalogJson: String, marketCode: String, kindName: String, searchQuery: String): String { // no-throw: safe decode and filter
        val catalog = LoveCatalogJson.decodeDocumentOrNull(catalogJson) ?: LoveCatalogDocument()
        val targetKind = runCatching { MilestoneKind.valueOf(kindName.trim().uppercase()) }.getOrNull()
        val cleanSearch = searchQuery.trim().lowercase()

        val filtered = catalog.milestones.filter { item ->
            if (item.removed) return@filter false
            if (targetKind != null && item.kind != targetKind) return@filter false
            if (cleanSearch.isNotEmpty()) {
                val matches = item.title.vi.lowercase().contains(cleanSearch) || item.title.en.lowercase().contains(cleanSearch)
                if (!matches) return@filter false
            }
            true
        }
        return LoveCatalogJson.json.encodeToString(ListSerializer(MilestoneGuideItem.serializer()), filtered)
    }
}

/**
 * Pure KMP wire codec facade for BYOK Gemini requests and response parsing.
 */
class IosByokGeminiCodecFacade {

    fun defaultModelId(): String = GeminiModelCatalog.DEFAULT_MODEL_ID // no-throw: constant string

    fun supportedModelsJson(): String { // no-throw: serializes static catalog
        return LoveCatalogJson.json.encodeToString(
            ListSerializer(GeminiModelOption.serializer()),
            GeminiModelCatalog.MODELS
        )
    }

    fun maskApiKey(rawKey: String): String = GeminiModelCatalog.maskApiKey(rawKey) // no-throw: pure string masking

    fun buildEndpointUrl(modelId: String): String = GeminiRestWireCodec.buildEndpointUrl(modelId) // no-throw: sanitized URL

    fun buildTestConnectionBody(): String = GeminiRestWireCodec.buildTestConnectionRequestBody() // no-throw: constant JSON body

    @Throws(Exception::class)
    fun buildGiftAdviceBody(requestJson: String): String {
        val request = LoveCatalogJson.json.decodeFromString(AiGiftRequest.serializer(), requestJson)
        return GeminiRestWireCodec.buildGiftAdviceRequestBody(request)
    }

    @Throws(Exception::class)
    fun buildInteractiveQaBody(qaRequestJson: String): String {
        val request = LoveCatalogJson.json.decodeFromString(GeminiQaRequest.serializer(), qaRequestJson)
        return GeminiRestWireCodec.buildInteractiveQaRequestBody(request)
    }

    fun parseGiftAdviceResponseJson(rawResponseJson: String, requestJson: String, nowEpochMs: Long): String { // no-throw: returns empty string on parse error
        val request = runCatching {
            LoveCatalogJson.json.decodeFromString(AiGiftRequest.serializer(), requestJson)
        }.getOrNull() ?: return ""

        val bundle = GeminiRestWireCodec.parseGiftAdviceResponse(rawResponseJson, request, nowEpochMs) ?: return ""
        return AiGiftAdviceJson.encodeBundle(bundle)
    }

    fun parseInteractiveQaResponseJson(rawResponseJson: String, modelId: String, nowEpochMs: Long): String { // no-throw: returns empty string on parse error
        val response = GeminiRestWireCodec.parseInteractiveQaResponse(rawResponseJson, modelId, nowEpochMs) ?: return ""
        return LoveCatalogJson.json.encodeToString(GeminiQaResponse.serializer(), response)
    }
}
