package com.example.data.remotesync

import com.example.data.catalog.LoveCatalogRepository
import com.example.monetization.AdPolicyGate
import com.example.shared.catalog.CatalogCacheMetadata
import com.example.shared.catalog.LoveCatalogStore
import com.example.shared.monetization.RemoteAdPolicyConfig
import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.LocalRemoteSyncCache
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.RemoteAdUnitsBundle
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteGiftAiCapability
import com.example.shared.sync.RemoteHolidayItem
import com.example.shared.sync.RemoteSyncGateway
import com.example.shared.sync.RemoteSyncStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

data class RemoteSyncUiState(
    val isOnline: Boolean = false,
    val isSyncing: Boolean = false,
    val isBackendConfigured: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val pendingMutationCount: Int = 0,
    val holidays: List<RemoteHolidayItem> = emptyList(),
    val adPolicy: RemoteAdPolicyConfig = RemoteAdPolicyConfig(),
    val adUnits: RemoteAdUnitsBundle = RemoteAdUnitsBundle(),
    val giftAiCapability: RemoteGiftAiCapability = RemoteGiftAiCapability(),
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
    private val onServerEntitlement: ((isVip: Boolean, productId: String?, revokedByAdmin: Boolean, isTestUser: Boolean) -> Unit)? = null,
    private val onAdUnitsUpdated: ((RemoteAdUnitsBundle) -> Unit)? = null,
    private val onAppPluginPlacementJson: ((String) -> Unit)? = null,
) {
    private val _uiState = MutableStateFlow(RemoteSyncUiState(isOnline = isOnlineFlow.value))
    val uiState: StateFlow<RemoteSyncUiState> = _uiState.asStateFlow()

    @Volatile
    private var latestDevicePayload: DeviceRegistrationPayload? = null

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
        val cached = store.load()
        val updated = cached.copy(
            pendingMutations = (cached.pendingMutations.filter { it.mutationId != mutation.mutationId } + mutation)
                .takeLast(100),
        )
        store.save(updated)
        applyCache(updated, isOnlineFlow.value)
        if (isOnlineFlow.value) {
            syncNow(countryCode, locale)
        }
    }

    suspend fun syncNow(countryCode: String, locale: String): Boolean {
        if (!isOnlineFlow.value) return false
        _uiState.value = _uiState.value.copy(isSyncing = true)
        return try {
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
            val fetchedAiStatus = runCatching { gateway.fetchGiftAiStatus() }.getOrNull()

            when (val res = gateway.fetchBootstrap(countryCode, locale, current.etag)) {
                is RemoteBootstrapResult.Success -> {
                    val merged = current.copy(
                        etag = res.etag ?: current.etag,
                        versions = res.payload.versions,
                        adPolicy = res.payload.adPolicy?.clamped() ?: current.adPolicy,
                        adScenario = if (res.payload.hasScenario()) res.payload.scenario() else current.adScenario,
                        adUnits = res.payload.adUnits ?: current.adUnits,
                        holidays = res.payload.holidays,
                        templates = res.payload.notificationTemplates,
                        serverEntitlement = res.payload.entitlement ?: current.serverEntitlement,
                        entitlementJwt = res.payload.entitlement?.entitlementJwt ?: current.entitlementJwt,
                        giftAiCapability = fetchedAiStatus ?: res.payload.giftAi ?: current.giftAiCapability,
                        lastSyncedAtMs = clock(),
                    )
                    store.save(merged)
                    persistGiftCatalogIfPresent(res.rawJson, res.etag)
                    applyAppPluginRcIfPresent(res.rawJson)
                    applyCache(merged, true, backendConfigured = true)
                    true
                }
                RemoteBootstrapResult.NotModified -> {
                    val refreshed = current.copy(
                        giftAiCapability = fetchedAiStatus ?: current.giftAiCapability,
                        lastSyncedAtMs = clock(),
                    )
                    store.save(refreshed)
                    applyCache(refreshed, true, backendConfigured = true)
                    true
                }
                RemoteBootstrapResult.Unconfigured -> {
                    applyCache(current, isOnlineFlow.value, backendConfigured = false)
                    false
                }
                is RemoteBootstrapResult.Failure -> {
                    applyCache(current, isOnlineFlow.value, backendConfigured = true)
                    false
                }
            }
        } finally {
            _uiState.value = _uiState.value.copy(isSyncing = false)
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

    private fun applyAppPluginRcIfPresent(rawBootstrapJson: String) {
        val callback = onAppPluginPlacementJson ?: return
        val placementJson = runCatching {
            val rc = JSONObject(rawBootstrapJson).optJSONObject("appPluginRc") ?: return
            when (val cf = rc.opt("cf_ads_placement")) {
                is JSONObject -> cf.toString()
                is String -> cf.trim().takeIf { it.startsWith("{") }
                else -> null
            }
        }.getOrNull() ?: return
        callback(placementJson)
    }

    fun reportAdEvent(countryCode: String, adFormat: String, event: String) {
        if (!isOnlineFlow.value) return
        scope.launch {
            gateway.reportAdEvent("android", countryCode, adFormat, event)
        }
    }

    private fun applyCache(
        cache: LocalRemoteSyncCache,
        online: Boolean,
        backendConfigured: Boolean = _uiState.value.isBackendConfigured,
    ) {
        val clampedPolicy = cache.adPolicy.clamped()
        adPolicyGate.updateRemoteAdPolicy(clampedPolicy)
        adPolicyGate.updateAdScenario(cache.adScenario)
        cache.serverEntitlement?.let { ent ->
            if (ent.revokedByAdmin) {
                adPolicyGate.updateVip(false)
            } else if (ent.isVip || ent.isTestUser) {
                adPolicyGate.updateVip(true)
            }
            onServerEntitlement?.invoke(ent.isVip, ent.activeProductId, ent.revokedByAdmin, ent.isTestUser)
        }
        onAdUnitsUpdated?.invoke(cache.adUnits)
        _uiState.value = _uiState.value.copy(
            isOnline = online,
            isBackendConfigured = backendConfigured,
            lastSyncedAtMs = cache.lastSyncedAtMs,
            pendingMutationCount = cache.pendingMutations.size,
            holidays = cache.holidays,
            adPolicy = clampedPolicy,
            adUnits = cache.adUnits,
            giftAiCapability = cache.giftAiCapability,
        )
    }
}
