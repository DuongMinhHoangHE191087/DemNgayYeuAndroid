package com.example.data.remotesync

import com.example.data.catalog.LoveCatalogRepository
import com.example.monetization.AdPolicyGate
import com.example.shared.catalog.CatalogCacheMetadata
import com.example.shared.catalog.LoveCatalogStore
import com.example.shared.monetization.RemoteAdPolicyConfig
import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.LocalRemoteSyncCache
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.PurchaseClaimOutcome
import com.example.shared.sync.PurchaseClaimResult
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteHolidayItem
import com.example.shared.sync.RemoteSyncGateway
import com.example.shared.sync.RemoteSyncStore
import com.example.shared.sync.StorePurchase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

data class RemoteSyncUiState(
    val isOnline: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val pendingMutationCount: Int = 0,
    val holidays: List<RemoteHolidayItem> = emptyList(),
    val adPolicy: RemoteAdPolicyConfig = RemoteAdPolicyConfig(),
)

/**
 * Offline-first coordinator:
 * - Serves cached holidays, ad policy, and gift catalog immediately offline.
 * - Queues couple mutations locally when offline and flushes them automatically once online.
 */
class RemoteSyncRepository(
    private val store: RemoteSyncStore,
    private val gateway: RemoteSyncGateway,
    private val adPolicyGate: AdPolicyGate,
    private val catalogStore: LoveCatalogStore? = null,
    private val catalogRepository: LoveCatalogRepository? = null,
    private val isOnlineFlow: StateFlow<Boolean>,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
    private val clock: () -> Long = { System.currentTimeMillis() },
    /** `revokedByAdmin` now means the server answered `revoked` (admin, refund or a device pushed out). */
    private val onServerEntitlement: ((isVip: Boolean, productId: String?, revokedByAdmin: Boolean, isTestUser: Boolean) -> Unit)? = null,
) {
    private val _uiState = MutableStateFlow(RemoteSyncUiState(isOnline = isOnlineFlow.value))
    val uiState: StateFlow<RemoteSyncUiState> = _uiState.asStateFlow()

    @Volatile
    private var latestDevicePayload: DeviceRegistrationPayload? = null

    @Volatile
    private var latestOwnedPurchases: List<StorePurchase> = emptyList()

    // ponytail: in-memory only, so every app start claims each owned purchase once more (the server ignores the
    // duplicate but it costs a Google check). Persist this set in LocalRemoteSyncCache if the Play API quota matters.
    private val settledTokens = mutableSetOf<String>()
    /** One lock for every read-modify-write of the cache and every claim: sync, claim and queued mutations never interleave. */
    private val syncMutex = Mutex()

    suspend fun initialize(countryCode: String, locale: String) {
        val cached = store.load()
        applyCache(cached, isOnlineFlow.value)
        if (isOnlineFlow.value) {
            syncNow(countryCode, locale)
        }
        scope.launch {
            isOnlineFlow.collect { online ->
                _uiState.value = _uiState.value.copy(isOnline = online)
                if (online) {
                    syncNow(countryCode, locale)
                }
            }
        }
    }

    fun updateDeviceRegistrationTarget(payload: DeviceRegistrationPayload) {
        latestDevicePayload = payload
        if (isOnlineFlow.value) {
            scope.launch { gateway.registerDevice(payload) }
        }
    }

    suspend fun enqueueOfflineOrSyncMutation(
        mutation: PendingServerMutation,
        countryCode: String,
        locale: String,
    ) {
        syncMutex.withLock {
            val cached = store.load()
            val updated = cached.copy(
                pendingMutations = (cached.pendingMutations.filter { it.mutationId != mutation.mutationId } + mutation)
                    .takeLast(100),
            )
            store.save(updated)
            applyCache(updated, isOnlineFlow.value)
        }
        if (isOnlineFlow.value) {
            syncNow(countryCode, locale)
        }
    }

    suspend fun syncNow(countryCode: String, locale: String): Boolean {
        if (!isOnlineFlow.value) return false
        _uiState.value = _uiState.value.copy(isSyncing = true)
        return try {
            syncMutex.withLock { syncLocked(countryCode, locale) }
        } finally {
            _uiState.value = _uiState.value.copy(isSyncing = false)
        }
    }

    /**
     * Flush + register + claim + bootstrap + merge + save, all under [syncMutex]: a slower, older bootstrap can then
     * never overwrite a newer claim result (or queued mutations) saved by a concurrent caller.
     */
    private suspend fun syncLocked(countryCode: String, locale: String): Boolean =
        run {
            var current = store.load()
            if (current.pendingMutations.isNotEmpty()) {
                val acked = gateway.flushMutations(current.pendingMutations).toSet()
                if (acked.isNotEmpty()) {
                    current = current.copy(
                        pendingMutations = current.pendingMutations.filterNot { it.mutationId in acked },
                    )
                    store.save(current)
                }
            }
            latestDevicePayload?.let { gateway.registerDevice(it) }
            // Claim before bootstrap so the bootstrap that follows already reflects the bound purchase.
            claimLocked()
            current = store.load()

            when (val res = gateway.fetchBootstrap(countryCode, locale, current.etag)) {
                is RemoteBootstrapResult.Success -> {
                    val merged = current.copy(
                        etag = res.etag ?: current.etag,
                        versions = res.payload.versions,
                        adPolicy = res.payload.adPolicy?.clamped() ?: current.adPolicy,
                        holidays = res.payload.holidays,
                        templates = res.payload.notificationTemplates,
                        serverEntitlement = res.payload.entitlement ?: current.serverEntitlement,
                        entitlementJwt = res.payload.entitlement?.entitlementJwt ?: current.entitlementJwt,
                        lastSyncedAtMs = clock(),
                    )
                    store.save(merged)
                    persistGiftCatalogIfPresent(res.rawJson, res.etag)
                    applyCache(merged, true)
                    true
                }
                RemoteBootstrapResult.NotModified -> {
                    val refreshed = current.copy(lastSyncedAtMs = clock())
                    store.save(refreshed)
                    applyCache(refreshed, true)
                    true
                }
                RemoteBootstrapResult.Unconfigured,
                is RemoteBootstrapResult.Failure -> {
                    applyCache(current, isOnlineFlow.value)
                    false
                }
            }
        }

    private suspend fun persistGiftCatalogIfPresent(rawBootstrapJson: String, etag: String?) {
        val storeRef = catalogStore ?: return
        val giftCatalogStr = runCatching {
            JSONObject(rawBootstrapJson).optJSONObject("giftCatalog")?.toString()
        }.getOrNull() ?: return
        storeRef.saveCachedRemoteJson(
            giftCatalogStr,
            CatalogCacheMetadata(remoteEtag = etag, lastFetchedAtEpochMs = clock()),
        )
        catalogRepository?.initialize()
    }

    fun reportAdEvent(countryCode: String, adFormat: String, event: String) {
        if (!isOnlineFlow.value) return
        scope.launch {
            gateway.reportAdEvent("android", countryCode, adFormat, event)
        }
    }

    /** The VIP purchases the store reports; bound to the account on the server by [claimPending]. */
    fun updateOwnedPurchases(purchases: List<StorePurchase>) {
        latestOwnedPurchases = purchases
        if (isOnlineFlow.value) {
            scope.launch { claimPending() }
        }
    }

    /**
     * Sends each owned purchase to the server once. CLAIMED / REJECTED settle the token; RETRY keeps it for the next
     * sync or app start. Never throws: VIP on the device stays decided by the store, not by this call.
     */
    private suspend fun claimPending() = syncMutex.withLock { claimLocked() }

    /** Caller must hold [syncMutex] (Mutex is not reentrant). */
    private suspend fun claimLocked() {
        val deviceHash = latestDevicePayload?.deviceHash ?: return
        if (!isOnlineFlow.value) return
        for (purchase in latestOwnedPurchases) {
            if (purchase.purchaseToken in settledTokens) continue
            val outcome = runCatching { gateway.claimPurchase(purchase, deviceHash) }
                .getOrElse { if (it is CancellationException) throw it else PurchaseClaimOutcome(PurchaseClaimResult.RETRY) }
            if (outcome.result != PurchaseClaimResult.RETRY) settledTokens += purchase.purchaseToken
            outcome.entitlement?.let { ent ->
                // The server just bound this purchase: show it now, even over a cached `revoked`.
                val updated = store.load().copy(serverEntitlement = ent, entitlementJwt = ent.entitlementJwt)
                store.save(updated)
                applyCache(updated, true)
            }
        }
    }

    private fun applyCache(cache: LocalRemoteSyncCache, online: Boolean) {
        val clampedPolicy = cache.adPolicy.clamped()
        adPolicyGate.updateRemoteAdPolicy(clampedPolicy)
        cache.serverEntitlement?.let { ent ->
            val override = ent.vipOverride(clock())
            if (override != null) adPolicyGate.updateVip(override)
            onServerEntitlement?.invoke(override == true, ent.productId, override == false, ent.isTestUser)
        }
        _uiState.value = _uiState.value.copy(
            isOnline = online,
            lastSyncedAtMs = cache.lastSyncedAtMs,
            pendingMutationCount = cache.pendingMutations.size,
            holidays = cache.holidays,
            adPolicy = clampedPolicy,
        )
    }
}
