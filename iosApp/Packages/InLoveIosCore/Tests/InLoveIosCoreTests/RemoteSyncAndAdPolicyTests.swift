import XCTest
@testable import InLoveIosCore

private final class StubTransport: RemoteSyncTransport, @unchecked Sendable {
    var nextStatus: Int = 200
    var nextData: Data = Data()
    var nextEtag: String? = "\"v1\""
    var postCalls = 0

    func fetchBootstrap(url: URL, ifNoneMatch: String?, idToken: String?) async throws -> (statusCode: Int, data: Data, etag: String?) {
        return (nextStatus, nextData, nextEtag)
    }

    func postJson(url: URL, body: Data, idToken: String?) async throws -> (statusCode: Int, data: Data) {
        postCalls += 1
        let ack = try JSONSerialization.data(withJSONObject: ["ackedMutationIds": ["m1"]])
        return (200, ack)
    }
}

final class RemoteSyncAndAdPolicyTests: XCTestCase {
    func testOfflineQueueFlushesAndUpdatesRemoteAdPolicy() async throws {
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        let transport = StubTransport()
        let payload = RemoteBootstrapPayload(
            serverTimeMs: 1_730_000_000_000,
            versions: RemoteVersions(catalogVersion: 3, holidaysVersion: 2, notificationsVersion: 2),
            adPolicy: RemoteAdPolicyConfig(androidAdsEnabled: true, iosAdsEnabled: false),
            holidays: [
                RemoteHolidayItem(id: "h1", code: "valentine", title_vi: "Valentine", title_en: "Valentine's Day", month: 2, day: 14)
            ],
            entitlement: RemoteEntitlementSummary(pro: "grant", productId: "vip_lifetime", isTestUser: true, source: "test_account")
        )
        transport.nextData = try JSONEncoder().encode(payload)

        let service = IosRemoteSyncService(directoryURL: dir, transport: transport)
        let queued = await service.enqueueOfflineMutation(
            PendingServerMutation(mutationId: "m1", kind: "COUPLE_SYNC", payloadJson: "{}", createdAtMs: 100)
        )
        XCTAssertEqual(queued.pendingMutations.count, 1)

        let outcome = await service.syncNow(
            apiBaseUrl: "https://example.vercel.app",
            countryCode: "US",
            locale: "en",
            isOnline: true,
            idToken: "fake-token",
            nowMs: 200
        )
        guard case let .updated(cache) = outcome else {
            return XCTFail("Expected .updated outcome")
        }
        XCTAssertEqual(cache.pendingMutations.count, 0)
        XCTAssertEqual(cache.holidays.count, 1)
        XCTAssertFalse(cache.adPolicy.iosAdsEnabled)
        XCTAssertEqual(cache.entitlement?.isTestUser, true)
        XCTAssertEqual(transport.postCalls, 1)

        let reported = await service.reportAdEvent(
            apiBaseUrl: "https://example.vercel.app",
            countryCode: "US",
            adFormat: "banner",
            event: "impression",
            idToken: nil
        )
        XCTAssertTrue(reported)
        XCTAssertEqual(transport.postCalls, 2)
    }

    func testDecodesAppBackendEntitlementWithUnknownKeys() throws {
        let raw = """
        {"pro":"grant","devicesOk":true,"productId":"vip_yearly","expiresAt":null,"entitlementJwt":"x.y.z",
         "isTestUser":false,"adsOverride":"force_hide","source":"google_play","somethingNew":1}
        """
        let ent = try JSONDecoder().decode(RemoteEntitlementSummary.self, from: Data(raw.utf8))
        XCTAssertEqual(ent.pro, "grant")
        XCTAssertEqual(ent.productId, "vip_yearly")
        XCTAssertEqual(ent.entitlementJwt, "x.y.z")
        XCTAssertEqual(ent.source, "google_play")
        XCTAssertEqual(ent.vipOverride, true)
        XCTAssertEqual(RemoteEntitlementSummary(pro: "revoked").vipOverride, false)
    }

    func testEmptyEntitlementDecodesAsNone() throws {
        let ent = try JSONDecoder().decode(RemoteEntitlementSummary.self, from: Data("{}".utf8))
        XCTAssertEqual(ent.pro, "none")
        XCTAssertNil(ent.vipOverride)
    }

    @MainActor
    func testIosAdPlacementRespectsRemoteDisableAndRewardedWindow() {
        let manager = IosAdPlacementManager(sessionStartEpochMs: 0, isPro: false, hasConsent: true)
        manager.applyRemoteConfig(RemoteAdPolicyConfig(iosAdsEnabled: false))
        XCTAssertEqual(manager.evaluateInterstitial(nowEpochMs: 120_000), .remoteDisabled)
        XCTAssertFalse(manager.shouldShowBanner(nowEpochMs: 120_000))

        manager.applyRemoteConfig(RemoteAdPolicyConfig(iosAdsEnabled: true))
        manager.grantRewardedAdFree(hours: 24, nowEpochMs: 100_000)
        XCTAssertEqual(manager.evaluateInterstitial(nowEpochMs: 200_000), .rewardedAdFreeActive)
    }
}
