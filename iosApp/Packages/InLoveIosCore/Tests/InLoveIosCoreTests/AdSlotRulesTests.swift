import XCTest
@testable import InLoveIosCore

/// The eight-slot display rule (shared contract, section 2). Same matrix as AdSlotRulesTest.kt in :shared.
final class AdSlotRulesTests: XCTestCase {
    private let now: Int64 = 400_000
    private let forced: [AdSlotFormat] = [.interstitial, .rewardedInterstitial, .appOpen]

    private let allOn = RemoteAdPolicyConfig(
        bannerEnabled: true,
        appOpenEnabled: true,
        interstitialEnabled: true,
        rewardedEnabled: true,
        collapsibleEnabled: true,
        rectEnabled: true,
        nativeEnabled: true,
        rewardedInterstitialEnabled: true
    )

    private let ready = AdSessionSnapshot(hasConsent: true)

    private func placement(_ format: AdSlotFormat) -> AdPlacement {
        switch format {
        case .banner: return .bnDefault
        case .bannerCollapsible: return .bnCollapsible
        case .rect: return .rectSettings
        case .native: return .ntMemories
        case .interstitial: return .fullDefault
        case .rewarded: return .giftAdfree
        case .rewardedInterstitial: return .rwiDefault
        case .appOpen: return .fullResume
        }
    }

    private func decide(
        _ format: AdSlotFormat,
        placement custom: AdPlacement? = nil,
        hasUnit: Bool = true,
        opportunity: AdOpportunity = AdOpportunity(),
        session: AdSessionSnapshot? = nil,
        config: RemoteAdPolicyConfig? = nil,
        scenario: RemoteAdScenario = RemoteAdScenario(),
        at: Int64? = nil
    ) -> AdSuppressionReason {
        AdSlotRules.evaluate(
            placement: custom ?? placement(format),
            hasAdUnit: hasUnit,
            opportunity: opportunity,
            session: session ?? ready,
            config: config ?? allOn,
            scenario: scenario,
            nowEpochMs: at ?? now
        )
    }

    private func switchedOff(_ format: AdSlotFormat) -> RemoteAdPolicyConfig {
        var config = allOn
        switch format {
        case .banner: config.bannerEnabled = false
        case .bannerCollapsible: config.collapsibleEnabled = false
        case .rect: config.rectEnabled = false
        case .native: config.nativeEnabled = false
        case .interstitial: config.interstitialEnabled = false
        case .rewarded: config.rewardedEnabled = false
        case .rewardedInterstitial: config.rewardedInterstitialEnabled = false
        case .appOpen: config.appOpenEnabled = false
        }
        return config
    }

    func testCatalogMatchesTheContract() {
        XCTAssertEqual(
            Set(AdPlacement.allCases.map(\.rawValue)),
            ["bn_default", "bn_collapsible", "rect_settings", "nt_memories", "full_default", "gift_adfree", "rwi_default", "full_splash", "full_resume"]
        )
        XCTAssertEqual(Set(AdPlacement.allCases.map(\.format)), Set(AdSlotFormat.allCases))
        XCTAssertEqual(
            AdSlotFormat.allCases.map(\.rawValue),
            ["banner", "banner_collapsible", "rect", "native", "interstitial", "rewarded", "rewarded_interstitial", "app_open"]
        )
    }

    func testEveryFormatShowsWhenAllConditionsHold() {
        for format in AdSlotFormat.allCases {
            XCTAssertEqual(decide(format), .allowed, "\(format)")
        }
    }

    func testDefaultPolicyShowsOnlyTheBanner() {
        for format in AdSlotFormat.allCases {
            let expected: AdSuppressionReason = format == .banner ? .allowed : .remoteDisabled
            XCTAssertEqual(decide(format, config: RemoteAdPolicyConfig()), expected, "\(format)")
        }
    }

    func testPlatformConsentAndMissingUnitBlockEveryFormat() {
        var platformOff = allOn
        platformOff.iosAdsEnabled = false
        for format in AdSlotFormat.allCases {
            XCTAssertEqual(decide(format, config: platformOff), .remoteDisabled, "\(format)")
            XCTAssertEqual(decide(format, session: AdSessionSnapshot(hasConsent: false)), .noConsent, "\(format)")
            XCTAssertEqual(decide(format, hasUnit: false), .noAdUnit, "\(format)")
        }
        var androidOff = allOn
        androidOff.androidAdsEnabled = false
        XCTAssertEqual(decide(.banner, config: androidOff), .allowed)
    }

    func testFormatSwitchBlocksThatFormatOnly() {
        for format in AdSlotFormat.allCases {
            let config = switchedOff(format)
            for other in AdSlotFormat.allCases {
                XCTAssertEqual(decide(other, config: config), other == format ? .remoteDisabled : .allowed, "\(other) with \(format) off")
            }
        }
    }

    func testProSeesOnlyTheRewardedAdTheUserAsksFor() {
        let pro = AdSessionSnapshot(isPro: true, hasConsent: true)
        for format in AdSlotFormat.allCases {
            XCTAssertEqual(decide(format, session: pro), format == .rewarded ? .allowed : .proEntitlement, "\(format)")
        }
    }

    func testAdFreeWindowBlocksAllButRewardedAndEnds() {
        let adFree = AdSessionSnapshot(hasConsent: true, adFreeUntilEpochMs: now + 1_000)
        for format in AdSlotFormat.allCases {
            XCTAssertEqual(decide(format, session: adFree), format == .rewarded ? .allowed : .rewardedAdFreeActive, "\(format)")
        }
        XCTAssertEqual(decide(.banner, session: adFree, at: now + 1_000), .allowed)
    }

    func testSacredZonesAndCelebrationDayBlockEveryFormat() {
        for format in AdSlotFormat.allCases {
            for zone in SacredZone.allCases {
                XCTAssertEqual(decide(format, session: AdSessionSnapshot(hasConsent: true, activeSacredZones: [zone])), .sacredZone(zone))
            }
            XCTAssertEqual(decide(format, session: AdSessionSnapshot(hasConsent: true, isCelebrationDay: true)), .celebrationDay)
        }
    }

    func testForcedFormatsShareWarmupCooldownAndCap() {
        let afterOne = AdSessionSnapshot(hasConsent: true, lastFullScreenEpochMs: now, fullScreenShownThisSession: 1)
        let capped = AdSessionSnapshot(hasConsent: true, lastFullScreenEpochMs: 1, fullScreenShownThisSession: 3)
        for format in forced {
            XCTAssertEqual(decide(format, at: 59_999), .warmupActive, "\(format)")
            XCTAssertEqual(decide(format, at: 60_000), .allowed, "\(format)")
            XCTAssertEqual(decide(format, session: afterOne, at: now + 119_999), .cooldownActive, "\(format)")
            XCTAssertEqual(decide(format, session: afterOne, at: now + 120_000), .allowed, "\(format)")
            XCTAssertEqual(decide(format, session: capped), .sessionCapReached, "\(format)")
        }
        for format in AdSlotFormat.allCases where !forced.contains(format) {
            XCTAssertEqual(decide(format, session: capped, at: 1), .allowed, "\(format)")
        }
    }

    func testSplashSkipsTheWarmupButNotTheSharedCap() {
        XCTAssertEqual(decide(.appOpen, placement: .fullSplash, at: 1_000), .allowed)
        XCTAssertEqual(decide(.appOpen, placement: .fullResume, at: 1_000), .warmupActive)
        let capped = AdSessionSnapshot(hasConsent: true, fullScreenShownThisSession: 3)
        XCTAssertEqual(decide(.appOpen, placement: .fullSplash, session: capped, at: 1_000), .sessionCapReached)
    }

    func testSplashIsDroppedMoreThanTenSecondsAfterLaunch() {
        XCTAssertEqual(decide(.appOpen, placement: .fullSplash, at: 10_000), .allowed)
        XCTAssertEqual(decide(.appOpen, placement: .fullSplash, at: 10_001), .launchWindowPassed)
        XCTAssertFalse(AdSuppressionReason.launchWindowPassed.allowsPreload)
    }

    func testSplashObeysTheSharedCooldown() {
        let another = AdSessionSnapshot(hasConsent: true, lastFullScreenEpochMs: 2_000, fullScreenShownThisSession: 1)
        XCTAssertEqual(decide(.appOpen, placement: .fullSplash, session: another, at: 3_000), .cooldownActive)
    }

    func testRewardedInterstitialGoesBeforeInterstitialAndNeverTogether() {
        XCTAssertEqual(AdSlotRules.chooseFullScreen(rewardedInterstitial: .allowed, rewardedInterstitialReady: true, interstitial: .allowed), .rwiDefault)
        XCTAssertEqual(AdSlotRules.chooseFullScreen(rewardedInterstitial: .allowed, rewardedInterstitialReady: false, interstitial: .allowed), .fullDefault)
        XCTAssertEqual(AdSlotRules.chooseFullScreen(rewardedInterstitial: .remoteDisabled, rewardedInterstitialReady: true, interstitial: .allowed), .fullDefault)
        XCTAssertNil(AdSlotRules.chooseFullScreen(rewardedInterstitial: .allowed, rewardedInterstitialReady: false, interstitial: .cooldownActive))
    }

    // MARK: Placement scenario

    private func scenario(_ placement: AdPlacement, _ entry: AdPlacementScenario) -> RemoteAdScenario {
        RemoteAdScenario(placements: [placement.rawValue: entry])
    }

    func testScenarioTurnsOffOnePlacementAndIgnoresAnotherFormat() {
        let off = scenario(.fullSplash, AdPlacementScenario(format: .appOpen, enabled: false))
        XCTAssertEqual(decide(.appOpen, placement: .fullSplash, scenario: off), .placementDisabled)
        XCTAssertEqual(decide(.appOpen, placement: .fullResume, scenario: off), .allowed)

        let wrongFormat = scenario(.rectSettings, AdPlacementScenario(format: .native, enabled: false))
        XCTAssertEqual(decide(.rect, scenario: wrongFormat), .allowed)
    }

    func testScenarioLimitsApplyAndZeroMeansNoLimit() {
        let entry = AdPlacementScenario(format: .rect, cooldownSec: 300, sessionCap: 2, dailyCap: 5)
        func rect(_ usage: AdPlacementUsage) -> AdSuppressionReason {
            decide(.rect, opportunity: AdOpportunity(usage: usage), scenario: scenario(.rectSettings, entry))
        }
        XCTAssertEqual(rect(AdPlacementUsage(lastShownEpochMs: now - 299_999)), .placementLimit)
        XCTAssertEqual(rect(AdPlacementUsage(lastShownEpochMs: now - 300_000)), .allowed)
        XCTAssertEqual(rect(AdPlacementUsage(shownThisSession: 2)), .placementLimit)
        XCTAssertEqual(rect(AdPlacementUsage(shownToday: 5)), .placementLimit)

        let heavy = AdOpportunity(usage: AdPlacementUsage(lastShownEpochMs: now, shownThisSession: 999, shownToday: 999))
        XCTAssertEqual(decide(.rect, opportunity: heavy, scenario: scenario(.rectSettings, AdPlacementScenario(format: .rect))), .allowed)
    }

    func testEveryNAppliesToForcedFormatsOnly() {
        let forcedEntry = scenario(.fullDefault, AdPlacementScenario(format: .interstitial, everyN: 3))
        for index in 1...6 {
            XCTAssertEqual(
                decide(.interstitial, opportunity: AdOpportunity(index: index), scenario: forcedEntry),
                index % 3 == 0 ? .allowed : .placementLimit,
                "opportunity \(index)"
            )
        }
        let native = scenario(.ntMemories, AdPlacementScenario(format: .native, everyN: 3))
        XCTAssertEqual(decide(.native, scenario: native), .allowed)
    }

    func testShowRateIsDecidedByTheRoll() {
        let rate = scenario(.rectSettings, AdPlacementScenario(format: .rect, showRatePct: 40))
        XCTAssertEqual(decide(.rect, opportunity: AdOpportunity(rateRoll: 39), scenario: rate), .allowed)
        XCTAssertEqual(decide(.rect, opportunity: AdOpportunity(rateRoll: 40), scenario: rate), .rateSkipped)
        let never = scenario(.rectSettings, AdPlacementScenario(format: .rect, showRatePct: 0))
        XCTAssertEqual(decide(.rect, opportunity: AdOpportunity(rateRoll: 0), scenario: never), .rateSkipped)
    }

    // MARK: Manager

    @MainActor
    func testManagerNeedsAUnitCountsOpportunitiesAndSharesTheCap() {
        let manager = IosAdPlacementManager(sessionStartEpochMs: 0, hasConsent: true)
        manager.applyRemoteConfig(allOn)
        XCTAssertEqual(manager.evaluate(.fullDefault, manager.inlineOpportunity(.fullDefault, nowEpochMs: now), nowEpochMs: now), .noAdUnit)

        let unit = "ca-app-pub-1234567890123456/0987654321"
        manager.applyRemoteAdUnits(
            RemoteAdUnitsBundle(ios: RemoteAdUnitsPlatform(interstitial: unit, app_open: unit)),
            isDebugBuild: false
        )
        manager.applyRemoteScenario(scenario(.fullDefault, AdPlacementScenario(format: .interstitial, everyN: 2)))
        XCTAssertEqual(manager.evaluate(.fullDefault, manager.nextFullScreenOpportunity(.fullDefault, nowEpochMs: now), nowEpochMs: now), .placementLimit)
        XCTAssertEqual(manager.evaluate(.fullDefault, manager.nextFullScreenOpportunity(.fullDefault, nowEpochMs: now), nowEpochMs: now), .allowed)

        manager.recordShown(.fullDefault, nowEpochMs: now)
        XCTAssertEqual(manager.interstitialsShownThisSession, 1)
        XCTAssertEqual(manager.evaluate(.fullResume, AdOpportunity(), nowEpochMs: now + 1), .cooldownActive)

        manager.recordShown(.bnDefault, nowEpochMs: now)
        XCTAssertEqual(manager.interstitialsShownThisSession, 1, "an inline ad never counts toward the full-screen cap")
    }

    @MainActor
    func testRestoredAdFreeWindowNeverShortensOrOutlivesTheLongestReward() {
        let manager = IosAdPlacementManager(sessionStartEpochMs: 0, hasConsent: true)
        manager.restoreRewardedAdFree(untilEpochMs: 1_000, nowEpochMs: 0)
        XCTAssertEqual(manager.rewardedAdFreeUntilEpochMs, 1_000)
        manager.restoreRewardedAdFree(untilEpochMs: 500, nowEpochMs: 0)
        XCTAssertEqual(manager.rewardedAdFreeUntilEpochMs, 1_000)
        manager.restoreRewardedAdFree(untilEpochMs: .max, nowEpochMs: 0)
        XCTAssertEqual(manager.rewardedAdFreeUntilEpochMs, 72 * 3_600_000)
    }

    @MainActor
    func testDailyCapAndEveryNSurviveARelaunchButSessionCountsDoNot() throws {
        let suite = "AdSlotRulesTests.\(UUID().uuidString)"
        let defaults = try XCTUnwrap(UserDefaults(suiteName: suite))
        defer { defaults.removePersistentDomain(forName: suite) }

        let first = IosAdPlacementManager(sessionStartEpochMs: 0, usageDefaults: defaults)
        XCTAssertEqual(first.nextFullScreenOpportunity(.fullDefault, nowEpochMs: now).index, 1)
        first.recordShown(.fullDefault, nowEpochMs: now)

        let relaunched = IosAdPlacementManager(sessionStartEpochMs: 0, usageDefaults: defaults)
        XCTAssertEqual(relaunched.interstitialsShownThisSession, 0)
        let next = relaunched.nextFullScreenOpportunity(.fullDefault, nowEpochMs: now)
        XCTAssertEqual(next.index, 2)
        XCTAssertEqual(next.usage, AdPlacementUsage(shownThisSession: 0, shownToday: 1))
        XCTAssertEqual(relaunched.inlineOpportunity(.fullDefault, nowEpochMs: now + 86_400_000).usage.shownToday, 0)
        XCTAssertEqual(relaunched.inlineOpportunity(.rectSettings, nowEpochMs: now).usage, AdPlacementUsage())
    }

    // MARK: Helpers

    func testUnreadableSavedUsageStartsFromZero() {
        for data in [nil, Data("junk".utf8), Data("[]".utf8)] {
            XCTAssertEqual(AdUsageTracker(restoring: data).usage(.fullDefault, nowEpochMs: now), AdPlacementUsage())
        }
    }

    func testUsageTrackerResetsTheDailyCountOnly() {
        let day: Int64 = 86_400_000
        var tracker = AdUsageTracker()
        tracker.recordShown(.rectSettings, nowEpochMs: day - 1)
        XCTAssertEqual(tracker.usage(.rectSettings, nowEpochMs: day - 1), AdPlacementUsage(lastShownEpochMs: day - 1, shownThisSession: 1, shownToday: 1))
        XCTAssertEqual(tracker.usage(.rectSettings, nowEpochMs: day), AdPlacementUsage(lastShownEpochMs: day - 1, shownThisSession: 1, shownToday: 0))
        XCTAssertEqual(tracker.usage(.ntMemories, nowEpochMs: day), AdPlacementUsage())
    }

    func testAppOpenGuardCoversOneReturnWithinItsWindow() {
        var guardState = AppOpenGuard()
        XCTAssertFalse(guardState.consume(nowEpochMs: 10))
        guardState.beforeExternalFlow(nowEpochMs: 10)
        XCTAssertTrue(guardState.consume(nowEpochMs: 119_999))
        XCTAssertFalse(guardState.consume(nowEpochMs: 119_999), "one return only")
        guardState.beforeExternalFlow(nowEpochMs: 10)
        XCTAssertFalse(guardState.consume(nowEpochMs: 120_010))
    }

    func testLoadedAdsExpire() {
        XCTAssertTrue(AdSlotFormat.interstitial.isFresh(loadedAtEpochMs: 0, nowEpochMs: 3_599_999))
        XCTAssertFalse(AdSlotFormat.interstitial.isFresh(loadedAtEpochMs: 0, nowEpochMs: 3_600_000))
        XCTAssertTrue(AdSlotFormat.appOpen.isFresh(loadedAtEpochMs: 0, nowEpochMs: 14_399_999))
        XCTAssertFalse(AdSlotFormat.appOpen.isFresh(loadedAtEpochMs: 0, nowEpochMs: 14_400_000))
    }

    func testNativeAdsSitBetweenGroupsNeverAtTheEnd() {
        XCTAssertEqual(NativeAdLayout.groups(itemCount: 0, everyN: 8), [])
        XCTAssertEqual(NativeAdLayout.groups(itemCount: 8, everyN: 8), [0..<8])
        XCTAssertEqual(NativeAdLayout.groups(itemCount: 9, everyN: 8), [0..<8, 8..<9])
        XCTAssertEqual(NativeAdLayout.groups(itemCount: 10, everyN: 2, maxAds: 3), [0..<2, 2..<4, 4..<6, 6..<10])
        XCTAssertEqual(NativeAdLayout.groups(itemCount: 2, everyN: 0, maxAds: 3), [0..<1, 1..<2])
    }

    func testAppIdMustLookRealAndNotBeATestIdInRelease() {
        let real = "ca-app-pub-1234567890123456~0987654321"
        let test = "ca-app-pub-3940256099942544~1458002511"
        XCTAssertTrue(IosAdUnitsResolver.isUsableAppId(real, isDebugBuild: false))
        XCTAssertTrue(IosAdUnitsResolver.isUsableAppId(test, isDebugBuild: true))
        XCTAssertFalse(IosAdUnitsResolver.isUsableAppId(test, isDebugBuild: false))
        // The Release.xcconfig placeholder: well formed, so the SDK does not crash at launch, but never "usable".
        XCTAssertFalse(IosAdUnitsResolver.isUsableAppId("ca-app-pub-0000000000000000~0000000000", isDebugBuild: false))
        for bad in [nil, "", "$(ADMOB_APP_ID)", "ca-app-pub-0000000000000000~0000000000", "ca-app-pub-1234567890123456~0000000000", "ca-app-pub-1234567890123456/0987654321"] {
            XCTAssertFalse(IosAdUnitsResolver.isUsableAppId(bad, isDebugBuild: true), bad ?? "nil")
        }
    }

    func testDebugBuildsNeverUseALiveUnit() {
        let live = "ca-app-pub-1234567890123456/0987654321"
        let test = "ca-app-pub-3940256099942544/2934735716"
        XCTAssertEqual(IosAdUnitsResolver.resolveUnit(remote: live, fallback: test, isDebugBuild: true), test)
        XCTAssertNil(IosAdUnitsResolver.resolveUnit(remote: live, fallback: nil, isDebugBuild: true))
        XCTAssertEqual(IosAdUnitsResolver.resolveUnit(remote: nil, fallback: live, isDebugBuild: false), live)
        XCTAssertNil(IosAdUnitsResolver.resolveUnit(remote: "ca-app-pub-0000000000000000/0000000000", fallback: test, isDebugBuild: false))
    }

    func testEverySlotReadsItsOwnUnit() {
        let units = RemoteAdUnitsPlatform(
            banner: "1", interstitial: "2", rewarded: "3", app_open: "4", native: "5", rewarded_interstitial: "6", banner_collapsible: "7", rect: "8"
        )
        XCTAssertEqual(AdSlotFormat.allCases.map { units.unitId(for: $0) }, ["1", "7", "8", "5", "2", "3", "6", "4"])
    }
}
