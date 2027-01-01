import XCTest
@testable import InLoveIosCore

/// Reading the six new switches and `adScenario` (shared contract, section 3): one bad value never breaks the sync.
final class RemoteAdScenarioTests: XCTestCase {
    private func decode<T: Decodable>(_ type: T.Type, _ json: String) throws -> T {
        try JSONDecoder().decode(type, from: Data(json.utf8))
    }

    func testMissingSwitchesEnableOnlyTheBanner() throws {
        let old = #"{"androidAdsEnabled":true,"iosAdsEnabled":true,"sessionWarmupMs":60000,"interstitialCooldownMs":120000,"maxInterstitialsPerSession":3,"rewardedAdFreeHours":24,"bannerEnabled":true}"#
        for json in ["{}", old] {
            let config = try decode(RemoteAdPolicyConfig.self, json)
            XCTAssertEqual(config, RemoteAdPolicyConfig())
            for format in AdSlotFormat.allCases {
                XCTAssertEqual(config.isFormatEnabled(format), format == .banner, "\(format)")
            }
        }
    }

    func testNewSwitchesAreReadAndSurviveClampingAndTheCache() throws {
        let json = #"{"appOpenEnabled":true,"interstitialEnabled":true,"rewardedEnabled":true,"collapsibleEnabled":true,"rectEnabled":true,"nativeEnabled":true,"rewardedInterstitialEnabled":true,"sessionWarmupMs":1}"#
        let config = try decode(RemoteAdPolicyConfig.self, json).clamped()
        XCTAssertEqual(config.sessionWarmupMs, 30_000)
        XCTAssertTrue(AdSlotFormat.allCases.allSatisfy(config.isFormatEnabled))
        XCTAssertEqual(try JSONDecoder().decode(RemoteAdPolicyConfig.self, from: JSONEncoder().encode(config)), config)
    }

    func testScenarioReadsAllFields() throws {
        let scenario = try decode(RemoteAdScenario.self, #"{"placements":{"nt_memories":{"format":"native","enabled":true,"screen":"Memories","position":"inline","showRatePct":50,"everyN":5,"cooldownSec":10,"sessionCap":2,"dailyCap":9},"full_resume":{"format":"app_open","enabled":false}}}"#)
        XCTAssertEqual(
            scenario.entry(for: .ntMemories),
            AdPlacementScenario(format: .native, screen: "Memories", position: .inline, showRatePct: 50, everyN: 5, cooldownSec: 10, sessionCap: 2, dailyCap: 9)
        )
        XCTAssertEqual(scenario.nativeEveryN, 5)
        XCTAssertEqual(scenario.entry(for: .fullResume), AdPlacementScenario(format: .appOpen, enabled: false))
        XCTAssertNil(scenario.entry(for: .fullSplash))
        XCTAssertEqual(RemoteAdScenario().nativeEveryN, 8)
        XCTAssertEqual(try JSONDecoder().decode(RemoteAdScenario.self, from: JSONEncoder().encode(scenario)), scenario)
    }

    func testBadEntriesAreDroppedOneByOne() throws {
        let bad = [
            #"{"enabled":true}"#,
            #"{"format":"rect"}"#,
            #"{"format":"popup","enabled":true}"#,
            #"{"format":"rect","enabled":"yes"}"#,
            #"{"format":"rect","enabled":true,"position":"left"}"#,
            #"{"format":"interstitial","enabled":true,"position":"top"}"#,
            #"{"format":"rect","enabled":true,"showRatePct":101}"#,
            #"{"format":"rect","enabled":true,"everyN":0}"#,
            #"{"format":"rect","enabled":true,"everyN":51}"#,
            #"{"format":"rect","enabled":true,"cooldownSec":3601}"#,
            #"{"format":"rect","enabled":true,"sessionCap":51}"#,
            #"{"format":"rect","enabled":true,"dailyCap":-1}"#,
            #"{"format":"rect","enabled":true,"screen":"\#(String(repeating: "x", count: 41))"}"#,
            "7",
        ]
        for entry in bad {
            let json = #"{"placements":{"rect_settings":\#(entry),"bn_default":{"format":"banner","enabled":false}}}"#
            let scenario = try decode(RemoteAdScenario.self, json)
            XCTAssertNil(scenario.entry(for: .rectSettings), entry)
            XCTAssertNotNil(scenario.entry(for: .bnDefault), entry)
        }
    }

    func testBadKeysAndShapesGiveAnEmptyScenario() throws {
        let entry = #"{"format":"rect","enabled":true}"#
        for key in ["Rect", "r", "1rect", "rect-x", String(repeating: "r", count: 41)] {
            XCTAssertEqual(try decode(RemoteAdScenario.self, #"{"placements":{"\#(key)":\#(entry)}}"#).placements, [:], key)
        }
        for json in ["{}", "[]", #"{"placements":[]}"#, #"{"placements":null}"#] {
            XCTAssertEqual(try decode(RemoteAdScenario.self, json).placements, [:], json)
        }
        let many = (0..<50).map { #""slot_\#($0)":\#(entry)"# }.joined(separator: ",")
        XCTAssertEqual(try decode(RemoteAdScenario.self, "{\"placements\":{\(many)}}").placements.count, 40)
    }

    func testAnOldCacheFileWithoutAScenarioStillLoads() throws {
        var cache = LocalRemoteSyncCache(etag: "v1")
        cache.pendingMutations = [PendingServerMutation(mutationId: "m1", kind: "COUPLE_SYNC", payloadJson: "{}", createdAtMs: 1)]
        var object = try XCTUnwrap(JSONSerialization.jsonObject(with: JSONEncoder().encode(cache)) as? [String: Any])
        object["adScenario"] = nil
        object["adPolicy"] = ["bannerEnabled": true]
        let loaded = try JSONDecoder().decode(LocalRemoteSyncCache.self, from: JSONSerialization.data(withJSONObject: object))
        XCTAssertEqual(loaded.pendingMutations.count, 1)
        XCTAssertNil(loaded.adScenario)
    }
}
