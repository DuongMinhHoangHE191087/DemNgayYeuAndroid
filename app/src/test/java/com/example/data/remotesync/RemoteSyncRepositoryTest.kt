package com.example.data.remotesync

import com.example.monetization.AdPlacementPolicyGate
import com.example.shared.monetization.AdBlockReason
import com.example.shared.monetization.AdPlacementType
import com.example.shared.monetization.RemoteAdPolicyConfig
import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.LocalRemoteSyncCache
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.PurchaseClaimResult
import com.example.shared.sync.RemoteBootstrapPayload
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteEntitlementSummary
import com.example.shared.sync.RemoteHolidayItem
import com.example.shared.sync.RemoteSyncGateway
import com.example.shared.sync.RemoteVersions
import com.example.shared.sync.StorePurchase
import com.example.shared.sync.fakes.FakeRemoteSyncGateway
import com.example.shared.sync.fakes.FakeRemoteSyncStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteSyncRepositoryTest {

    @Test
    fun queuesMutationsOfflineAndFlushesWhenOnline() = runTest(UnconfinedTestDispatcher()) {
        val store = FakeRemoteSyncStore()
        val gateway = FakeRemoteSyncGateway(
            nextBootstrap = RemoteBootstrapResult.Success(
                payload = RemoteBootstrapPayload(
                    serverTimeMs = 1_730_000_000_000L,
                    versions = RemoteVersions(catalogVersion = 2L, holidaysVersion = 3L, notificationsVersion = 2L),
                    adPolicy = RemoteAdPolicyConfig(androidAdsEnabled = false),
                    holidays = listOf(RemoteHolidayItem(id = "h1", code = "c1", title_vi = "Lễ Đôi", title_en = "Couple Day")),
                ),
                rawJson = "{}",
                etag = "\"v2\"",
            )
        )
        val gate = AdPlacementPolicyGate(clock = { 100_000L }).apply { updateConsent(true) }
        val onlineFlow = MutableStateFlow(false)

        val repo = RemoteSyncRepository(
            store = store,
            gateway = gateway,
            adPolicyGate = gate,
            isOnlineFlow = onlineFlow,
            scope = backgroundScope,
            clock = { 500_000L },
        )

        repo.initialize("VN", "vi")
        repo.enqueueOfflineOrSyncMutation(
            PendingServerMutation("mut_1", "COUPLE_SYNC", "{\"startDate\":\"2026-02-14\"}", 1000L),
            "VN",
            "vi",
        )
        assertEquals(1, repo.uiState.value.pendingMutationCount)
        assertTrue(gateway.flushedMutationIds.isEmpty())

        onlineFlow.value = true
        assertEquals(0, repo.uiState.value.pendingMutationCount)
        assertEquals(listOf("mut_1"), gateway.flushedMutationIds)
        assertEquals(1, repo.uiState.value.holidays.size)

        val adDecision = gate.evaluate(AdPlacementType.BANNER, nowMs = 500_000L)
        assertFalse(adDecision.allowed)
        assertEquals(AdBlockReason.REMOTE_DISABLED, adDecision.blockReason)
    }

    @Test
    fun preservesCachedHolidaysWhenServerIsUnconfigured() = runTest(UnconfinedTestDispatcher()) {
        val store = FakeRemoteSyncStore()
        val gateway = FakeRemoteSyncGateway(nextBootstrap = RemoteBootstrapResult.Unconfigured)
        val gate = AdPlacementPolicyGate()
        val repo = RemoteSyncRepository(
            store = store,
            gateway = gateway,
            adPolicyGate = gate,
            isOnlineFlow = MutableStateFlow(true),
            scope = backgroundScope,
        )

        val synced = repo.syncNow("US", "en")
        assertFalse(synced)
        assertFalse(repo.uiState.value.isSyncing)
    }

    @Test
    fun propagatesServerTesterOverrideAndReportsAdTelemetryWhenOnline() = runTest(UnconfinedTestDispatcher()) {
        val store = FakeRemoteSyncStore()
        val gateway = FakeRemoteSyncGateway(
            nextBootstrap = RemoteBootstrapResult.Success(
                payload = RemoteBootstrapPayload(
                    entitlement = RemoteEntitlementSummary(
                        pro = "grant",
                        productId = "vip_lifetime",
                        isTestUser = true,
                        adsOverride = "force_hide",
                        source = "test_account",
                    ),
                ),
                rawJson = "{}",
                etag = "\"v3\"",
            )
        )
        val gate = AdPlacementPolicyGate()
        var receivedTester = false
        var receivedVip = false
        val repo = RemoteSyncRepository(
            store = store,
            gateway = gateway,
            adPolicyGate = gate,
            isOnlineFlow = MutableStateFlow(true),
            scope = backgroundScope,
            onServerEntitlement = { isVip, _, _, isTest ->
                receivedVip = isVip
                receivedTester = isTest
            },
        )

        repo.initialize("VN", "vi")
        assertTrue(receivedVip)
        assertTrue(receivedTester)
        assertTrue(gate.sessionState.value.isVip)

        repo.reportAdEvent("VN", "banner", "impression")
        assertEquals(listOf("android:VN:banner:impression"), gateway.reportedAdEvents)
    }

    private fun bootstrapWith(pro: String) = RemoteBootstrapResult.Success(
        payload = RemoteBootstrapPayload(entitlement = RemoteEntitlementSummary(pro = pro, productId = "vip_yearly")),
        rawJson = "{}",
        etag = "\"e-$pro\"",
    )

    @Test
    fun serverRevokedForcesNotVip() = runTest(UnconfinedTestDispatcher()) {
        val gateway = FakeRemoteSyncGateway(nextBootstrap = bootstrapWith("revoked"))
        val gate = AdPlacementPolicyGate().apply { updateVip(true) }
        val got = mutableListOf<List<Any?>>()
        val repo = RemoteSyncRepository(
            store = FakeRemoteSyncStore(),
            gateway = gateway,
            adPolicyGate = gate,
            isOnlineFlow = MutableStateFlow(true),
            scope = backgroundScope,
            onServerEntitlement = { vip, product, revoked, test -> got.add(listOf(vip, product, revoked, test)) },
        )

        repo.initialize("VN", "vi")

        assertEquals(listOf(false, "vip_yearly", true, false), got.last())
        assertFalse(gate.sessionState.value.isVip)
    }

    @Test
    fun serverNoneKeepsStoreResult() = runTest(UnconfinedTestDispatcher()) {
        val gateway = FakeRemoteSyncGateway(nextBootstrap = bootstrapWith("none"))
        val gate = AdPlacementPolicyGate().apply { updateVip(true) }
        val got = mutableListOf<List<Any?>>()
        val repo = RemoteSyncRepository(
            store = FakeRemoteSyncStore(),
            gateway = gateway,
            adPolicyGate = gate,
            isOnlineFlow = MutableStateFlow(true),
            scope = backgroundScope,
            onServerEntitlement = { vip, product, revoked, test -> got.add(listOf(vip, product, revoked, test)) },
        )

        repo.initialize("VN", "vi")

        assertEquals(listOf(false, "vip_yearly", false, false), got.last())
        assertTrue(gate.sessionState.value.isVip)
    }

    // ---- purchase claims (money path) ----

    private val purchase = StorePurchase("vip_yearly", "tok1")
    private val devicePayload = DeviceRegistrationPayload(
        deviceHash = "devhash01", platform = "android", ianaTimezone = "Asia/Ho_Chi_Minh", countryCode = "VN", locale = "vi",
    )

    private fun TestScope.claimRepo(
        gateway: FakeRemoteSyncGateway,
        online: MutableStateFlow<Boolean> = MutableStateFlow(true),
        store: FakeRemoteSyncStore = FakeRemoteSyncStore(),
        gate: AdPlacementPolicyGate = AdPlacementPolicyGate(),
    ) = RemoteSyncRepository(
        store = store,
        gateway = gateway,
        adPolicyGate = gate,
        isOnlineFlow = online,
        scope = backgroundScope,
    )

    @Test
    fun claimsOwnedPurchaseOnceWhenOnline() = runTest(UnconfinedTestDispatcher()) {
        val gateway = FakeRemoteSyncGateway()
        val repo = claimRepo(gateway)
        repo.updateDeviceRegistrationTarget(devicePayload)

        repo.updateOwnedPurchases(listOf(purchase))
        repo.syncNow("VN", "vi")
        repo.syncNow("VN", "vi")

        assertEquals(listOf(purchase to "devhash01"), gateway.claimedPurchases)
    }

    @Test
    fun retryResultIsSentAgainOnNextSync() = runTest(UnconfinedTestDispatcher()) {
        val gateway = FakeRemoteSyncGateway().apply { claimResult = PurchaseClaimResult.RETRY }
        val repo = claimRepo(gateway)
        repo.updateDeviceRegistrationTarget(devicePayload)

        repo.updateOwnedPurchases(listOf(purchase)) // 1st send
        repo.syncNow("VN", "vi") // 2nd
        repo.syncNow("VN", "vi") // 3rd

        assertEquals(3, gateway.claimedPurchases.size)
    }

    @Test
    fun rejectedIsNotRetried() = runTest(UnconfinedTestDispatcher()) {
        val gateway = FakeRemoteSyncGateway().apply { claimResult = PurchaseClaimResult.REJECTED }
        val repo = claimRepo(gateway)
        repo.updateDeviceRegistrationTarget(devicePayload)

        repo.updateOwnedPurchases(listOf(purchase))
        repo.syncNow("VN", "vi")
        repo.syncNow("VN", "vi")

        assertEquals(1, gateway.claimedPurchases.size)
    }

    @Test
    fun noClaimWithoutDevicePayloadOrOffline() = runTest(UnconfinedTestDispatcher()) {
        // No device payload yet: nothing is sent even when online.
        val noPayload = FakeRemoteSyncGateway()
        val repo1 = claimRepo(noPayload)
        repo1.updateOwnedPurchases(listOf(purchase))
        repo1.syncNow("VN", "vi")
        assertTrue(noPayload.claimedPurchases.isEmpty())
        repo1.updateDeviceRegistrationTarget(devicePayload)
        repo1.syncNow("VN", "vi")
        assertEquals(1, noPayload.claimedPurchases.size)

        // Offline: nothing is sent; once online the next sync sends it.
        val gateway = FakeRemoteSyncGateway()
        val online = MutableStateFlow(false)
        val repo2 = claimRepo(gateway, online)
        repo2.initialize("VN", "vi")
        repo2.updateDeviceRegistrationTarget(devicePayload)
        repo2.updateOwnedPurchases(listOf(purchase))
        assertTrue(gateway.claimedPurchases.isEmpty())
        online.value = true
        assertEquals(1, gateway.claimedPurchases.size)
    }

    @Test
    fun claimGrantUpdatesVipEvenWhenCachedEntitlementIsRevoked() = runTest(UnconfinedTestDispatcher()) {
        val store = FakeRemoteSyncStore(
            LocalRemoteSyncCache(serverEntitlement = RemoteEntitlementSummary(pro = "revoked")),
        )
        val gate = AdPlacementPolicyGate()
        val gateway = FakeRemoteSyncGateway().apply {
            claimEntitlement = RemoteEntitlementSummary(pro = "grant", productId = "vip_yearly", source = "google_play")
        }
        val repo = claimRepo(gateway, store = store, gate = gate)
        repo.initialize("VN", "vi")
        assertFalse(gate.sessionState.value.isVip)
        repo.updateDeviceRegistrationTarget(devicePayload)

        repo.updateOwnedPurchases(listOf(purchase))

        assertTrue(gate.sessionState.value.isVip)
        assertEquals("grant", store.current.serverEntitlement?.pro)
    }

    /** Delegates to [inner] but holds the bootstrap answer (already computed, so "older") until [release] completes. */
    private class SlowBootstrapGateway(
        private val inner: FakeRemoteSyncGateway,
        val release: CompletableDeferred<Unit>,
    ) : RemoteSyncGateway by inner {
        override suspend fun fetchBootstrap(countryCode: String, locale: String, ifNoneMatch: String?): RemoteBootstrapResult {
            val answer = inner.fetchBootstrap(countryCode, locale, ifNoneMatch)
            release.await()
            return answer
        }
    }

    @Test
    fun slowOlderBootstrapDoesNotOverwriteAClaimedGrant() = runTest(UnconfinedTestDispatcher()) {
        val inner = FakeRemoteSyncGateway(nextBootstrap = bootstrapWith("revoked")).apply {
            claimEntitlement = RemoteEntitlementSummary(pro = "grant", productId = "vip_yearly", entitlementJwt = "jwt-grant")
        }
        val release = CompletableDeferred<Unit>()
        val store = FakeRemoteSyncStore()
        val gate = AdPlacementPolicyGate()
        val repo = RemoteSyncRepository(
            store = store,
            gateway = SlowBootstrapGateway(inner, release),
            adPolicyGate = gate,
            isOnlineFlow = MutableStateFlow(true),
            scope = backgroundScope,
            clock = { 0L },
        )
        repo.updateDeviceRegistrationTarget(devicePayload)

        val sync = launch { repo.syncNow("VN", "vi") } // parked inside fetchBootstrap, answer = revoked
        repo.updateOwnedPurchases(listOf(purchase)) // the claim answers grant meanwhile
        release.complete(Unit)
        sync.join()

        assertTrue(gate.sessionState.value.isVip)
        assertEquals("grant", store.current.serverEntitlement?.pro)
        assertEquals("jwt-grant", store.current.entitlementJwt)
    }

    @Test
    fun expiredCachedGrantIsTreatedAsNone() = runTest(UnconfinedTestDispatcher()) {
        val store = FakeRemoteSyncStore(
            LocalRemoteSyncCache(
                serverEntitlement = RemoteEntitlementSummary(
                    pro = "grant", productId = "vip_yearly", expiresAt = "2027-01-01T00:00:00.000Z",
                ),
            ),
        )
        val gate = AdPlacementPolicyGate().apply { updateVip(false) }
        val got = mutableListOf<List<Any?>>()
        val repo = RemoteSyncRepository(
            store = store,
            gateway = FakeRemoteSyncGateway(),
            adPolicyGate = gate,
            isOnlineFlow = MutableStateFlow(false),
            scope = backgroundScope,
            clock = { 1_800_000_000_000L }, // 2027-01-15, after the expiry
            onServerEntitlement = { vip, product, revoked, test -> got.add(listOf(vip, product, revoked, test)) },
        )

        repo.initialize("VN", "vi")

        assertEquals(listOf(false, "vip_yearly", false, false), got.last())
        assertFalse(gate.sessionState.value.isVip)
    }
}
