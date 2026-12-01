import XCTest
@testable import InLoveIosCore

private let lastKey = "notice_last_check_ms"
private let storeKey = "notice_store_version"
private let dismissedKey = "notice_dismissed_for"

private func lookupJSON(_ version: String) -> Data {
    Data(#"{"resultCount":1,"results":[{"version":"\#(version)"}]}"#.utf8)
}

private let emptyLookup = Data(#"{"resultCount":0,"results":[]}"#.utf8)

@MainActor
private final class Rig {
    let suite = "UpdateNoticeServiceTests." + UUID().uuidString
    let defaults: UserDefaults
    var now: Int64 = 5_000_000_000_000
    var requests: [URLRequest] = []
    var opened: [URL] = []
    var pending: CheckedContinuation<(Data, Int), Error>?
    var handler: @MainActor (URLRequest) async throws -> (Data, Int) = { _ in (lookupJSON("1.2.0"), 200) }

    init() {
        defaults = UserDefaults(suiteName: suite)!
    }

    var lastCheck: Int64? { (defaults.object(forKey: lastKey) as? NSNumber)?.int64Value }
    var storeVersion: String? { defaults.object(forKey: storeKey) as? String }
    var dismissed: String? { defaults.object(forKey: dismissedKey) as? String }

    func seed(store: String? = nil, dismissed: String? = nil, last: Int64? = nil) {
        if let store { defaults.set(store, forKey: storeKey) }
        if let dismissed { defaults.set(dismissed, forKey: dismissedKey) }
        if let last { defaults.set(NSNumber(value: last), forKey: lastKey) }
    }

    func perform(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        requests.append(request)
        let (data, status) = try await handler(request)
        let response = HTTPURLResponse(url: request.url!, statusCode: status, httpVersion: nil, headerFields: nil)!
        return (data, response)
    }

    func suspend() async throws -> (Data, Int) {
        try await withCheckedThrowingContinuation { continuation in
            pending = continuation
        }
    }

    func waitForPending() async {
        for _ in 0..<500 where pending == nil {
            await Task.yield()
        }
    }

    func finishPending(_ data: Data, status: Int = 200) {
        pending?.resume(returning: (data, status))
        pending = nil
    }

    func makeService(
        appStoreId: String? = "123456789",
        installed: String? = "1.0.1",
        region: String? = "VN"
    ) -> UpdateNoticeService {
        UpdateNoticeService(
            defaults: defaults,
            fetch: { request in try await self.perform(request) },
            nowMs: { self.now },
            region: { region },
            bundleId: "com.example.inlove.test",
            installedVersion: installed,
            appStoreId: appStoreId,
            openURL: { url in self.opened.append(url) }
        )
    }
}

@MainActor
final class UpdateNoticeServiceTests: XCTestCase {

    private func makeRig() -> Rig {
        let rig = Rig()
        let name = rig.suite
        addTeardownBlock {
            UserDefaults(suiteName: name)?.removePersistentDomain(forName: name)
        }
        return rig
    }

    // MARK: (a) success

    func testLookup_a_storesStoreVersionAndCheckTime() async {
        let rig = makeRig()
        let service = rig.makeService()
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 1)
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertEqual(rig.lastCheck, rig.now)
    }

    func testLookup_a_unparseableVersionKeepsOldAndStampsTime() async {
        let rig = makeRig()
        rig.seed(store: "1.1.5")
        rig.handler = { _ in (lookupJSON("1.x"), 200) }
        let service = rig.makeService()
        await service.onActive()
        XCTAssertEqual(rig.storeVersion, "1.1.5")
        XCTAssertEqual(rig.lastCheck, rig.now)
    }

    // MARK: (b) resultCount = 0

    func testLookup_b_zeroResultsRemovesVersionAndStampsTime() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        rig.handler = { _ in (emptyLookup, 200) }
        let service = rig.makeService()
        await service.onActive()
        XCTAssertNil(rig.storeVersion)
        XCTAssertEqual(rig.lastCheck, rig.now)
    }

    // MARK: (c) failures keep the old store version

    func testLookup_c_http500KeepsVersionAndStampsTime() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        rig.handler = { _ in (lookupJSON("9.9.9"), 500) }
        let service = rig.makeService()
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 1)
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertEqual(rig.lastCheck, rig.now)
    }

    func testLookup_c_thrownErrorKeepsVersionAndStampsTime() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        rig.handler = { _ in throw URLError(.timedOut) }
        let service = rig.makeService()
        await service.onActive()
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertEqual(rig.lastCheck, rig.now)
    }

    func testLookup_c_decodeFailureKeepsVersionAndStampsTime() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        rig.handler = { _ in (Data("not json".utf8), 200) }
        let service = rig.makeService()
        await service.onActive()
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertEqual(rig.lastCheck, rig.now)
    }

    func testLookup_c_missingFieldKeepsVersionAndStampsTime() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        rig.handler = { _ in (Data(#"{"resultCount":1,"results":[{}]}"#.utf8), 200) }
        let service = rig.makeService()
        await service.onActive()
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertEqual(rig.lastCheck, rig.now)
    }

    // MARK: (d) cancelled writes nothing

    func testLookup_d_cancelledErrorWritesNothing() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        rig.handler = { _ in throw CancellationError() }
        let service = rig.makeService()
        let task = Task { await service.onActive() }
        task.cancel()
        await task.value
        XCTAssertEqual(rig.requests.count, 1)
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertNil(rig.lastCheck)
    }

    func testLookup_d_urlErrorCancelledWritesNothing() async {
        let rig = makeRig()
        rig.handler = { _ in throw URLError(.cancelled) }
        let service = rig.makeService()
        let task = Task { await service.onActive() }
        task.cancel()
        await task.value
        XCTAssertNil(rig.storeVersion)
        XCTAssertNil(rig.lastCheck)
    }

    func testLookup_d_cancellationErrorFromUncancelledCallerWritesNothing() async {
        let errors: [Error] = [CancellationError(), URLError(.cancelled)]
        for error in errors {
            let rig = makeRig()
            rig.seed(store: "1.2.0")
            rig.handler = { _ in throw error }
            let service = rig.makeService()
            await service.onActive()
            XCTAssertEqual(rig.requests.count, 1)
            XCTAssertEqual(rig.storeVersion, "1.2.0")
            XCTAssertNil(rig.lastCheck)
            await service.onActive()
            XCTAssertEqual(rig.requests.count, 2)
        }
    }

    func testLookup_d_cancelledAfterSuspensionWritesNothing() async {
        let rig = makeRig()
        rig.handler = { [rig] _ in try await rig.suspend() }
        let service = rig.makeService()
        let task = Task { await service.onActive() }
        await rig.waitForPending()
        task.cancel()
        rig.finishPending(lookupJSON("1.2.0"))
        await task.value
        XCTAssertNil(rig.storeVersion)
        XCTAssertNil(rig.lastCheck)
        XCTAssertFalse(service.visible)
    }

    // MARK: (e) close

    func testClose_e_writesDismissedMarkAndHidesImmediately() async {
        let rig = makeRig()
        let service = rig.makeService()
        await service.onActive()
        XCTAssertTrue(service.visible)
        service.close()
        XCTAssertFalse(service.visible)
        XCTAssertEqual(rig.dismissed, UpdateNoticeService.noticeMin)
        await service.onActive()
        XCTAssertFalse(service.visible)
    }

    // MARK: (f) preconditions on appStoreId and region

    func testNoFetch_f_nilAppStoreId() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        let service = rig.makeService(appStoreId: nil)
        await service.onActive()
        XCTAssertTrue(rig.requests.isEmpty)
        XCTAssertNil(rig.lastCheck)
        XCTAssertFalse(service.visible)
    }

    func testNoFetch_f_regionNil() async {
        let rig = makeRig()
        let service = rig.makeService(region: nil)
        await service.onActive()
        XCTAssertTrue(rig.requests.isEmpty)
        XCTAssertNil(rig.lastCheck)
        XCTAssertNil(rig.storeVersion)
    }

    func testNoFetch_f_regionNilHidesCachedNotice() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        let service = rig.makeService(region: nil)
        XCTAssertFalse(service.visible)
        await service.onActive()
        XCTAssertFalse(service.visible)
        XCTAssertTrue(rig.requests.isEmpty)
    }

    func testNoFetch_f_regionNotTwoLetters() async {
        for bad in ["", "V", "VNM", "1A", "V1", "ÉÉ"] {
            let rig = makeRig()
            let service = rig.makeService(region: bad)
            await service.onActive()
            XCTAssertTrue(rig.requests.isEmpty, bad)
            XCTAssertNil(rig.lastCheck, bad)
        }
    }

    // MARK: (g) installed version missing

    func testNoFetch_g_installedVersionNil() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0")
        let service = rig.makeService(installed: nil)
        await service.onActive()
        XCTAssertTrue(rig.requests.isEmpty)
        XCTAssertNil(rig.lastCheck)
        XCTAssertFalse(service.visible)
    }

    func testNoVisible_g_installedVersionUnparseable() async {
        let rig = makeRig()
        rig.seed(store: "1.2.0", last: 5_000_000_000_000)
        let service = rig.makeService(installed: "1.0.x")
        await service.onActive()
        XCTAssertFalse(service.visible)
    }

    // MARK: (h) request shape

    func testRequest_h_timeoutIsTenSecondsAndUrlCarriesBundleAndLowercaseCountry() async {
        let rig = makeRig()
        let service = rig.makeService(region: "VN")
        await service.onActive()
        let request = try? XCTUnwrap(rig.requests.first)
        XCTAssertEqual(request?.timeoutInterval, 10)
        XCTAssertEqual(request?.httpMethod, "GET")
        let components = request?.url.flatMap { URLComponents(url: $0, resolvingAgainstBaseURL: false) }
        XCTAssertEqual(components?.host, "itunes.apple.com")
        XCTAssertEqual(components?.path, "/lookup")
        XCTAssertEqual(components?.queryItems?.first { $0.name == "bundleId" }?.value, "com.example.inlove.test")
        XCTAssertEqual(components?.queryItems?.first { $0.name == "country" }?.value, "vn")
    }

    // MARK: (i) (j) (k) visibility

    func testVisible_i_firstSuccessfulLookupShowsCardImmediately() async {
        let rig = makeRig()
        let service = rig.makeService(installed: "1.0.1")
        XCTAssertFalse(service.visible)
        await service.onActive()
        XCTAssertTrue(service.visible)
    }

    func testVisible_j_zeroResultsHidesVisibleCardImmediately() async {
        let rig = makeRig()
        let service = rig.makeService()
        await service.onActive()
        XCTAssertTrue(service.visible)
        rig.now += noticePeriodMs
        rig.handler = { _ in (emptyLookup, 200) }
        await service.onActive()
        XCTAssertFalse(service.visible)
        XCTAssertNil(rig.storeVersion)
    }

    func testClose_k_duringInFlightLookupStaysHiddenWithoutSecondOnActive() async {
        let rig = makeRig()
        rig.handler = { [rig] _ in try await rig.suspend() }
        let service = rig.makeService()
        let task = Task { await service.onActive() }
        await rig.waitForPending()
        XCTAssertNotNil(rig.pending)
        service.close()
        XCTAssertFalse(service.visible)
        rig.finishPending(lookupJSON("1.2.0"))
        await task.value
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertEqual(rig.dismissed, UpdateNoticeService.noticeMin)
        XCTAssertFalse(service.visible)
    }

    // MARK: visible rule through the service

    func testVisible_rule_followsInstalledStoreAndDismissedVersions() async {
        let cases: [(installed: String, store: String?, dismissed: String?, expected: Bool)] = [
            ("1.0.1", "1.1.0", nil, true),
            ("1.1", "1.2.0", nil, false),
            ("1.0.1", "1.0.9", nil, false),
            ("1.0.1", nil, nil, false),
            ("1.0.1", "garbage", nil, false),
            ("1.0.1", "1.2.0", "1.1", false),
            ("1.0.1", "1.2.0", "1.0.5", true),
            ("1.0.1", "1.2.0", "garbage", true),
        ]
        for item in cases {
            let rig = makeRig()
            rig.seed(store: item.store, dismissed: item.dismissed, last: rig.now)
            let service = rig.makeService(installed: item.installed)
            await service.onActive()
            XCTAssertTrue(rig.requests.isEmpty)
            XCTAssertEqual(service.visible, item.expected, "\(item)")
        }
    }

    // MARK: storage types

    func testStorage_keysRoundTripWithDocumentedTypes() async {
        let rig = makeRig()
        let service = rig.makeService()
        await service.onActive()
        service.close()
        XCTAssertTrue(rig.defaults.object(forKey: lastKey) is NSNumber)
        XCTAssertEqual((rig.defaults.object(forKey: lastKey) as? NSNumber)?.int64Value, rig.now)
        XCTAssertTrue(rig.defaults.object(forKey: storeKey) is String)
        XCTAssertTrue(rig.defaults.object(forKey: dismissedKey) is String)
        XCTAssertEqual(rig.storeVersion, "1.2.0")
        XCTAssertEqual(rig.dismissed, "1.1.0")
    }

    func testStorage_lastCheckZeroIsDistinctFromAbsent() async {
        let rig = makeRig()
        XCTAssertNil(rig.lastCheck)
        rig.seed(last: 0)
        XCTAssertEqual(rig.lastCheck, 0)
    }

    // MARK: cadence and single flight

    func testCadence_notDueMeansNoFetchAndDueMeansOneFetch() async {
        let rig = makeRig()
        let service = rig.makeService()
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 1)
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 1)
        rig.now += noticePeriodMs - 1
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 1)
        rig.now += 1
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 2)
    }

    func testSingleFlight_secondOnActiveWhileRunningDoesNotFetchAndFlagClearsAfterwards() async {
        let rig = makeRig()
        rig.handler = { [rig] _ in try await rig.suspend() }
        let service = rig.makeService()
        let task = Task { await service.onActive() }
        await rig.waitForPending()
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 1)
        rig.finishPending(lookupJSON("1.2.0"))
        await task.value
        XCTAssertEqual(rig.requests.count, 1)

        rig.now += noticePeriodMs
        rig.handler = { _ in throw URLError(.notConnectedToInternet) }
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 2)

        rig.now += noticePeriodMs
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 3)
        XCTAssertEqual(rig.storeVersion, "1.2.0")
    }

    func testSingleFlight_flagClearsAfterCancel() async {
        let rig = makeRig()
        rig.handler = { _ in throw CancellationError() }
        let service = rig.makeService()
        let task = Task { await service.onActive() }
        task.cancel()
        await task.value
        rig.handler = { _ in (lookupJSON("1.2.0"), 200) }
        await service.onActive()
        XCTAssertEqual(rig.requests.count, 2)
        XCTAssertEqual(rig.storeVersion, "1.2.0")
    }

    // MARK: openStore

    func testOpenStore_usesAppStoreUrlOnlyWhenIdPresent() {
        let rig = makeRig()
        rig.makeService(appStoreId: "123456789").openStore()
        XCTAssertEqual(rig.opened.map(\.absoluteString), ["https://apps.apple.com/app/id123456789"])
        rig.makeService(appStoreId: nil).openStore()
        XCTAssertEqual(rig.opened.count, 1)
    }

    func testProduction_isOffUntilOwnerSuppliesAppStoreId() {
        XCTAssertNil(UpdateNoticeService.productionAppStoreId)
        XCTAssertEqual(UpdateNoticeService.noticeMin, "1.1.0")
    }
}
