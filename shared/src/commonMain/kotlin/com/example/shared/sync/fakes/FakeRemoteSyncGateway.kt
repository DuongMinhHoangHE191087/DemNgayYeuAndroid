package com.example.shared.sync.fakes

import com.example.shared.sync.DeviceRegistrationPayload
import com.example.shared.sync.PendingServerMutation
import com.example.shared.sync.RemoteBootstrapPayload
import com.example.shared.sync.RemoteBootstrapResult
import com.example.shared.sync.RemoteGiftAiCapability
import com.example.shared.sync.RemoteSyncGateway

class FakeRemoteSyncGateway(
    var nextBootstrap: RemoteBootstrapResult = RemoteBootstrapResult.Success(
        payload = RemoteBootstrapPayload(),
        rawJson = "{}",
        etag = "\"fake-etag\"",
    ),
    var registerResult: Boolean = true,
    var nextGiftAiStatus: RemoteGiftAiCapability? = null,
) : RemoteSyncGateway {
    val registeredDevices = mutableListOf<DeviceRegistrationPayload>()
    val flushedMutationIds = mutableListOf<String>()
    val reportedAdEvents = mutableListOf<String>()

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

    override suspend fun fetchGiftAiStatus(): RemoteGiftAiCapability? = nextGiftAiStatus
}
