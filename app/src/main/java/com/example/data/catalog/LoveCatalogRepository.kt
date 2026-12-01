package com.example.data.catalog

import com.example.shared.catalog.CatalogOverlayDocument
import com.example.shared.catalog.CoupleItemEntry
import com.example.shared.catalog.DiningSpotIdea
import com.example.shared.catalog.GiftComboItem
import com.example.shared.catalog.ItemSourceOrigin
import com.example.shared.catalog.LoveCatalogDocument
import com.example.shared.catalog.LoveCatalogJson
import com.example.shared.catalog.LoveCatalogStore
import com.example.shared.catalog.MilestoneGuideItem
import com.example.shared.catalog.OutingTrendIdea
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class CatalogSyncStatus {
    IDLE,
    SYNCING,
    SUCCESS,
    ERROR,
}

data class CatalogImportResult(
    val success: Boolean,
    val itemCount: Int = 0,
    val message: String = "",
)

typealias DynamicLoveCatalogRepository = LoveCatalogRepository

/**
 * High-level repository orchestrating the Dynamic Love Catalog:
 * - Reactive [mergedCatalog] combining Bundled Base + Cached Remote Pack + User Overlays.
 * - Dynamic remote refresh via [RemoteCatalogSyncGateway].
 * - Local custom overlay CRUD (Custom items, AI-saved ideas, item deletions).
 * - User JSON pack import (manual file or direct HTTPS link).
 */
class LoveCatalogRepository(
    private val catalogStore: LoveCatalogStore,
    private val remoteGateway: RemoteCatalogSyncGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {

    private val mutex = Mutex()

    private val _mergedCatalog = MutableStateFlow(LoveCatalogDocument())
    val mergedCatalog: StateFlow<LoveCatalogDocument> = _mergedCatalog.asStateFlow()

    private val _userOverlay = MutableStateFlow(CatalogOverlayDocument())
    val userOverlay: StateFlow<CatalogOverlayDocument> = _userOverlay.asStateFlow()

    private val _syncStatus = MutableStateFlow(CatalogSyncStatus.IDLE)
    val syncStatus: StateFlow<CatalogSyncStatus> = _syncStatus.asStateFlow()

    @Volatile
    private var customRemoteUrl: String? = null

    @Volatile
    private var isInitialized = false

    suspend fun initialize(): Unit = mutex.withLock {
        withContext(ioDispatcher) {
            val overlay = catalogStore.loadUserOverlay()
            _userOverlay.value = overlay
            val merged = catalogStore.getMergedCatalog()
            _mergedCatalog.value = merged
            isInitialized = true
        }
    }

    suspend fun refreshFromRemote(force: Boolean = false): Boolean = withContext(ioDispatcher) {
        _syncStatus.value = CatalogSyncStatus.SYNCING
        val currentMeta = if (force) null else catalogStore.loadCacheMetadata()
        val result = remoteGateway.fetchLatest(customRemoteUrl, currentMeta)

        when (result) {
            is RemoteCatalogFetchResult.Success -> {
                mutex.withLock {
                    catalogStore.saveCachedRemoteJson(result.rawJson, result.metadata)
                    _mergedCatalog.value = catalogStore.getMergedCatalog()
                }
                _syncStatus.value = CatalogSyncStatus.SUCCESS
                true
            }
            is RemoteCatalogFetchResult.NotModified -> {
                _syncStatus.value = CatalogSyncStatus.SUCCESS
                true
            }
            is RemoteCatalogFetchResult.Failure -> {
                _syncStatus.value = CatalogSyncStatus.ERROR
                false
            }
        }
    }

    suspend fun addCustomItem(item: Any): CatalogOverlayDocument = mutex.withLock {
        withContext(ioDispatcher) {
            val updated = catalogStore.addCustomItem(item)
            _userOverlay.value = updated
            _mergedCatalog.value = catalogStore.getMergedCatalog()
            updated
        }
    }

    suspend fun saveOverlay(overlay: CatalogOverlayDocument): Unit = mutex.withLock {
        withContext(ioDispatcher) {
            catalogStore.saveUserOverlay(overlay)
            _userOverlay.value = overlay
            _mergedCatalog.value = catalogStore.getMergedCatalog()
        }
    }

    suspend fun deleteUserItem(id: String): CatalogOverlayDocument = mutex.withLock {
        withContext(ioDispatcher) {
            val current = catalogStore.loadUserOverlay()
            val updated = current.copy(
                milestones = current.milestones.filter { it.id != id },
                giftCombos = current.giftCombos.filter { it.id != id },
                coupleItems = current.coupleItems.filter { it.id != id },
                diningSpots = current.diningSpots.filter { it.id != id },
                outingTrends = current.outingTrends.filter { it.id != id },
                deletedIds = current.deletedIds + id,
                updatedAtEpochMs = clock(),
            )
            catalogStore.saveUserOverlay(updated)
            _userOverlay.value = updated
            _mergedCatalog.value = catalogStore.getMergedCatalog()
            updated
        }
    }

    suspend fun resetCustomOverlay(): Unit = mutex.withLock {
        withContext(ioDispatcher) {
            val emptyOverlay = CatalogOverlayDocument(updatedAtEpochMs = clock())
            catalogStore.saveUserOverlay(emptyOverlay)
            _userOverlay.value = emptyOverlay
            _mergedCatalog.value = catalogStore.getMergedCatalog()
        }
    }

    suspend fun importJsonPack(rawJson: String): CatalogImportResult = mutex.withLock {
        withContext(ioDispatcher) {
            val parsedOverlay = LoveCatalogJson.parsePackOrOverlay(rawJson)
                ?: return@withContext CatalogImportResult(
                    success = false,
                    message = "Invalid catalog pack or overlay format",
                )

            val current = catalogStore.loadUserOverlay()
            val totalCount = parsedOverlay.milestones.size +
                parsedOverlay.giftCombos.size +
                parsedOverlay.coupleItems.size +
                parsedOverlay.diningSpots.size +
                parsedOverlay.outingTrends.size

            val mergedOverlay = current.copy(
                updatedAtEpochMs = clock(),
                milestones = (current.milestones.filterNot { c -> parsedOverlay.milestones.any { it.id == c.id } } +
                    parsedOverlay.milestones.map { it.copy(origin = ItemSourceOrigin.USER_CUSTOM) }),
                giftCombos = (current.giftCombos.filterNot { c -> parsedOverlay.giftCombos.any { it.id == c.id } } +
                    parsedOverlay.giftCombos.map { it.copy(origin = ItemSourceOrigin.USER_CUSTOM) }),
                coupleItems = (current.coupleItems.filterNot { c -> parsedOverlay.coupleItems.any { it.id == c.id } } +
                    parsedOverlay.coupleItems.map { it.copy(origin = ItemSourceOrigin.USER_CUSTOM) }),
                diningSpots = (current.diningSpots.filterNot { c -> parsedOverlay.diningSpots.any { it.id == c.id } } +
                    parsedOverlay.diningSpots.map { it.copy(origin = ItemSourceOrigin.USER_CUSTOM) }),
                outingTrends = (current.outingTrends.filterNot { c -> parsedOverlay.outingTrends.any { it.id == c.id } } +
                    parsedOverlay.outingTrends.map { it.copy(origin = ItemSourceOrigin.USER_CUSTOM) }),
                deletedIds = current.deletedIds + parsedOverlay.deletedIds,
            )

            catalogStore.saveUserOverlay(mergedOverlay)
            _userOverlay.value = mergedOverlay
            _mergedCatalog.value = catalogStore.getMergedCatalog()

            CatalogImportResult(
                success = true,
                itemCount = totalCount,
                message = "Imported $totalCount items successfully",
            )
        }
    }

    suspend fun importFromHttpsUrl(url: String): CatalogImportResult = withContext(ioDispatcher) {
        val fetchResult = remoteGateway.fetchFromHttps(url)
        when (fetchResult) {
            is RemoteCatalogFetchResult.Success -> importJsonPack(fetchResult.rawJson)
            is RemoteCatalogFetchResult.NotModified -> CatalogImportResult(
                success = true,
                itemCount = 0,
                message = "Pack is already up to date",
            )
            is RemoteCatalogFetchResult.Failure -> CatalogImportResult(
                success = false,
                message = fetchResult.error.message ?: "Failed to fetch remote pack",
            )
        }
    }

    fun setCustomRemoteUrl(url: String?) {
        customRemoteUrl = url?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun getCustomRemoteUrl(): String? = customRemoteUrl

    suspend fun saveCustomGiftCombo(item: GiftComboItem): CatalogOverlayDocument = addCustomItem(item)
    suspend fun saveCustomCoupleItem(item: CoupleItemEntry): CatalogOverlayDocument = addCustomItem(item)
    suspend fun saveCustomDiningSpot(item: DiningSpotIdea): CatalogOverlayDocument = addCustomItem(item)
    suspend fun saveCustomOutingTrend(item: OutingTrendIdea): CatalogOverlayDocument = addCustomItem(item)
    suspend fun saveCustomMilestone(item: MilestoneGuideItem): CatalogOverlayDocument = addCustomItem(item)
}
