package com.example.shared.catalog

import kotlinx.serialization.Serializable

@Serializable
data class CatalogCacheMetadata(
    val remoteVersion: String? = null,
    val remoteEtag: String? = null,
    val remoteSourceUrl: String? = null,
    val lastFetchedAtEpochMs: Long = 0L,
)

interface LoveCatalogStore {
    suspend fun loadBundledSeedJson(): String
    suspend fun loadCachedRemoteJson(): String?
    suspend fun saveCachedRemoteJson(rawJson: String, metadata: CatalogCacheMetadata)
    suspend fun loadCacheMetadata(): CatalogCacheMetadata
    suspend fun loadUserOverlay(): CatalogOverlayDocument
    suspend fun saveUserOverlay(overlay: CatalogOverlayDocument)

    suspend fun getMergedCatalog(): LoveCatalogDocument {
        val bundledJson = loadBundledSeedJson()
        val bundled = LoveCatalogJson.decodeDocumentOrNull(bundledJson) ?: LoveCatalogDocument()
        val remoteJson = loadCachedRemoteJson()
        val remote = remoteJson?.let { LoveCatalogJson.decodeDocumentOrNull(it) }
        val overlay = loadUserOverlay()
        return LoveCatalogMerger.merge(bundled, remote, overlay)
    }

    suspend fun saveOverlay(overlay: CatalogOverlayDocument) {
        saveUserOverlay(overlay)
    }

    suspend fun addCustomItem(item: Any): CatalogOverlayDocument {
        val current = loadUserOverlay()
        val updated = when (item) {
            is GiftComboItem -> current.copy(
                giftCombos = current.giftCombos.filter { it.id != item.id } + item.copy(
                    origin = if (item.origin == ItemSourceOrigin.BUNDLED_SEED || item.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                        ItemSourceOrigin.USER_CUSTOM
                    } else item.origin,
                ),
            )
            is CoupleItemEntry -> current.copy(
                coupleItems = current.coupleItems.filter { it.id != item.id } + item.copy(
                    origin = if (item.origin == ItemSourceOrigin.BUNDLED_SEED || item.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                        ItemSourceOrigin.USER_CUSTOM
                    } else item.origin,
                ),
            )
            is DiningSpotIdea -> current.copy(
                diningSpots = current.diningSpots.filter { it.id != item.id } + item.copy(
                    origin = if (item.origin == ItemSourceOrigin.BUNDLED_SEED || item.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                        ItemSourceOrigin.USER_CUSTOM
                    } else item.origin,
                ),
            )
            is OutingTrendIdea -> current.copy(
                outingTrends = current.outingTrends.filter { it.id != item.id } + item.copy(
                    origin = if (item.origin == ItemSourceOrigin.BUNDLED_SEED || item.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                        ItemSourceOrigin.USER_CUSTOM
                    } else item.origin,
                ),
            )
            is MilestoneGuideItem -> current.copy(
                milestones = current.milestones.filter { it.id != item.id } + item.copy(
                    origin = if (item.origin == ItemSourceOrigin.BUNDLED_SEED || item.origin == ItemSourceOrigin.REMOTE_DYNAMIC) {
                        ItemSourceOrigin.USER_CUSTOM
                    } else item.origin,
                ),
            )
            else -> current
        }
        saveUserOverlay(updated)
        return updated
    }
}
