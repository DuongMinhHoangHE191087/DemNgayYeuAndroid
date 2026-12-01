package com.example.data.remotesync

import com.example.monetization.AdPlacementPolicyGate
import com.example.shared.monetization.AdBlockReason
import com.example.shared.monetization.AdPlacementType
import com.example.shared.monetization.RemoteAdPolicyConfig
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.RemoteBootstrapPayload
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteEntitlementSummary
import com.example.shared.sync.RemoteHolidayItem
import com.example.shared.sync.RemoteVersions
import com.example.shared.sync.fakes.FakeRemoteSyncGateway
import com.example.shared.sync.fakes.FakeRemoteSyncStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
                        isVip = true,
                        activeProductId = "vip_lifetime",
                        revokedByAdmin = false,
                        isTestUser = true,
                        adsOverride = "force_hide",
                        entitlementSource = "test_account",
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
}
