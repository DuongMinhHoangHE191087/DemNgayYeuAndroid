package com.example.shared.sync.fakes

import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.PurchaseClaimOutcome
import com.example.shared.sync.PurchaseClaimResult
import com.example.shared.sync.RemoteBootstrapPayload
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteEntitlementSummary
import com.example.shared.sync.RemoteSyncGateway
import com.example.shared.sync.StorePurchase

class FakeRemoteSyncGateway(
    var nextBootstrap: RemoteBootstrapResult = RemoteBootstrapResult.Success(
        payload = RemoteBootstrapPayload(),
        rawJson = "{}",
        etag = "\"fake-etag\"",
    ),
    var registerResult: Boolean = true,
) : RemoteSyncGateway {
    val registeredDevices = mutableListOf<DeviceRegistrationPayload>()
    val flushedMutationIds = mutableListOf<String>()
    val reportedAdEvents = mutableListOf<String>()
    var claimResult = PurchaseClaimResult.CLAIMED
    var claimEntitlement: RemoteEntitlementSummary? = null
    val claimedPurchases = mutableListOf<Pair<StorePurchase, String>>()

    override suspend fun claimPurchase(purchase: StorePurchase, deviceHash: String): PurchaseClaimOutcome {
        claimedPurchases.add(purchase to deviceHash)
        return PurchaseClaimOutcome(
            claimResult,
            claimEntitlement.takeIf { claimResult == PurchaseClaimResult.CLAIMED },
        )
    }

    override suspend fun fetchBootstrap(
        countryCode: String,
        locale: String,
        ifNoneMatch: String?,
    ): RemoteBootstrapResult = nextBootstrap

    override suspend fun registerDevice(payload: DeviceRegistrationPayload): Boolean {
        registeredDevices.add(payload)
        return registerResult
    }

    override suspend fun flushMutations(mutations: List<PendingServerMutation>): List<String> {
        val ids = mutations.map { it.mutationId }
        flushedMutationIds.addAll(ids)
        return ids
    }

    override suspend fun reportAdEvent(
        platform: String,
        countryCode: String,
        adFormat: String,
        event: String,
    ): Boolean {
        reportedAdEvents.add("$platform:$countryCode:$adFormat:$event")
        return true
    }
}
