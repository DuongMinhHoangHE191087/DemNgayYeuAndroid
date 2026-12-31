import Foundation

/// What the app knows about one placement so far.
public struct AdPlacementUsage: Equatable, Sendable {
    public var lastShownEpochMs: Int64
    public var shownThisSession: Int
    public var shownToday: Int

    public init(lastShownEpochMs: Int64 = 0, shownThisSession: Int = 0, shownToday: Int = 0) {
        self.lastShownEpochMs = lastShownEpochMs
        self.shownThisSession = shownThisSession
        self.shownToday = shownToday
    }
}

/// One chance to show an ad. The roll (0..99) and the usage are fixed when the chance appears, so an ad that is
/// already on screen is not taken away by its own impression.
public struct AdOpportunity: Equatable, Sendable {
    public var rateRoll: Int
    public var usage: AdPlacementUsage
    /// 1-based; "every N" shows a forced ad at the Nth opportunity. 0 means "every N does not matter" (preloading).
    public var index: Int

    public init(rateRoll: Int = 0, usage: AdPlacementUsage = AdPlacementUsage(), index: Int = 1) {
        self.rateRoll = rateRoll
        self.usage = usage
        self.index = index
    }
}

public struct AdSessionSnapshot: Equatable, Sendable {
    public var isPro: Bool
    public var hasConsent: Bool
    public var isCelebrationDay: Bool
    public var activeSacredZones: Set<SacredZone>
    public var sessionStartEpochMs: Int64
    public var lastFullScreenEpochMs: Int64
    public var fullScreenShownThisSession: Int
    public var adFreeUntilEpochMs: Int64

    public init(
        isPro: Bool = false,
        hasConsent: Bool = false,
        isCelebrationDay: Bool = false,
        activeSacredZones: Set<SacredZone> = [],
        sessionStartEpochMs: Int64 = 0,
        lastFullScreenEpochMs: Int64 = 0,
        fullScreenShownThisSession: Int = 0,
        adFreeUntilEpochMs: Int64 = 0
    ) {
        self.isPro = isPro
        self.hasConsent = hasConsent
        self.isCelebrationDay = isCelebrationDay
        self.activeSacredZones = activeSacredZones
        self.sessionStartEpochMs = sessionStartEpochMs
        self.lastFullScreenEpochMs = lastFullScreenEpochMs
        self.fullScreenShownThisSession = fullScreenShownThisSession
        self.adFreeUntilEpochMs = adFreeUntilEpochMs
    }
}

/// The display rule of the shared contract (section 2), kept in step with AdPlacementPolicy.evaluateSlot in :shared.
public enum AdSlotRules {
    /// Later than this after launch the user is already using the app, so the cold-start ad is dropped.
    public static let splashWindowMs: Int64 = 10_000

    /// Every condition must hold; the first one that fails is the reason.
    /// Sacred zones and celebration days block every format, including a rewarded ad the user asked for.
    public static func evaluate(
        placement: AdPlacement,
        hasAdUnit: Bool,
        opportunity: AdOpportunity,
        session: AdSessionSnapshot,
        config: RemoteAdPolicyConfig,
        scenario: RemoteAdScenario,
        nowEpochMs: Int64
    ) -> AdSuppressionReason {
        let config = config.clamped()
        let format = placement.format
        let askedForByUser = format == .rewarded

        if session.isPro && !askedForByUser { return .proEntitlement }
        if !session.hasConsent { return .noConsent }
        if !config.iosAdsEnabled { return .remoteDisabled }
        if !hasAdUnit { return .noAdUnit }
        if !config.isFormatEnabled(format) { return .remoteDisabled }
        let entry = scenario.entry(for: placement)
        if let entry, !entry.enabled { return .placementDisabled }
        if nowEpochMs < session.adFreeUntilEpochMs && !askedForByUser { return .rewardedAdFreeActive }
        if session.isCelebrationDay { return .celebrationDay }
        if let zone = session.activeSacredZones.sorted(by: { $0.rawValue < $1.rawValue }).first {
            return .sacredZone(zone)
        }

        if format.forcesFullScreen {
            // The cold-start slot opens the session: it has a latest moment instead of the session warmup.
            let sessionAgeMs = nowEpochMs - session.sessionStartEpochMs
            if placement == .fullSplash {
                if sessionAgeMs > splashWindowMs { return .launchWindowPassed }
            } else if sessionAgeMs < config.sessionWarmupMs {
                return .warmupActive
            }
            if session.fullScreenShownThisSession >= config.maxInterstitialsPerSession { return .sessionCapReached }
            if session.lastFullScreenEpochMs > 0
                && nowEpochMs - session.lastFullScreenEpochMs < config.interstitialCooldownMs {
                return .cooldownActive
            }
        }

        guard let entry else { return .allowed }
        let usage = opportunity.usage
        if entry.cooldownSec > 0 && usage.lastShownEpochMs > 0
            && nowEpochMs - usage.lastShownEpochMs < Int64(entry.cooldownSec) * 1_000 {
            return .placementLimit
        }
        if entry.sessionCap > 0 && usage.shownThisSession >= entry.sessionCap { return .placementLimit }
        if entry.dailyCap > 0 && usage.shownToday >= entry.dailyCap { return .placementLimit }
        if format.forcesFullScreen && opportunity.index % (entry.everyN ?? 1) != 0 { return .placementLimit }
        return opportunity.rateRoll < entry.showRatePct ? .allowed : .rateSkipped
    }

    /// One full-screen ad per turn: a ready rewarded interstitial first, otherwise the interstitial, otherwise none.
    public static func chooseFullScreen(
        rewardedInterstitial: AdSuppressionReason,
        rewardedInterstitialReady: Bool,
        interstitial: AdSuppressionReason
    ) -> AdPlacement? {
        if rewardedInterstitial == .allowed && rewardedInterstitialReady { return .rwiDefault }
        return interstitial == .allowed ? .fullDefault : nil
    }
}

/// Counters behind the scenario limits. Daily counts reset at the UTC day change; the daily count and the "every N"
/// count are kept across launches through `encoded`, the session count and the last shown time are not.
public struct AdUsageTracker: Sendable {
    private struct Counters: Codable {
        var day: Int64 = 0
        var shownToday = 0
        var opportunities = 0
        var shownThisSession = 0
        var lastShownEpochMs: Int64 = 0

        enum CodingKeys: String, CodingKey {
            case day, shownToday, opportunities
        }
    }

    private static let dayMs: Int64 = 86_400_000
    /// Keyed by the placement's raw value, which is also the saved form.
    private var counters: [String: Counters] = [:]

    /// `data` is what an earlier launch got from `encoded`; anything unreadable starts from zero.
    public init(restoring data: Data? = nil) {
        counters = data.flatMap { try? JSONDecoder().decode([String: Counters].self, from: $0) } ?? [:]
    }

    public var encoded: Data? { try? JSONEncoder().encode(counters) }

    public func usage(_ placement: AdPlacement, nowEpochMs: Int64) -> AdPlacementUsage {
        let saved = counters[placement.rawValue] ?? Counters()
        return AdPlacementUsage(
            lastShownEpochMs: saved.lastShownEpochMs,
            shownThisSession: saved.shownThisSession,
            shownToday: saved.day == nowEpochMs / Self.dayMs ? saved.shownToday : 0
        )
    }

    public mutating func nextOpportunity(_ placement: AdPlacement) -> Int {
        counters[placement.rawValue, default: Counters()].opportunities += 1
        return counters[placement.rawValue]?.opportunities ?? 1
    }

    public mutating func recordShown(_ placement: AdPlacement, nowEpochMs: Int64) {
        let shownToday = usage(placement, nowEpochMs: nowEpochMs).shownToday
        var updated = counters[placement.rawValue] ?? Counters()
        updated.day = nowEpochMs / Self.dayMs
        updated.shownToday = shownToday + 1
        updated.shownThisSession += 1
        updated.lastShownEpochMs = nowEpochMs
        counters[placement.rawValue] = updated
    }
}

/// Call `beforeExternalFlow` right before the app sends the user out (share sheet, restore purchases): an app open ad
/// on the way back would punish them for using a feature. It covers one return, within two minutes.
public struct AppOpenGuard: Sendable {
    public static let windowMs: Int64 = 120_000
    private var untilEpochMs: Int64 = 0

    public init() {}

    public mutating func beforeExternalFlow(nowEpochMs: Int64) {
        untilEpochMs = nowEpochMs + Self.windowMs
    }

    /// True for the return that follows `beforeExternalFlow`; the flag is cleared either way.
    public mutating func consume(nowEpochMs: Int64) -> Bool {
        defer { untilEpochMs = 0 }
        return nowEpochMs < untilEpochMs
    }
}

public enum NativeAdLayout {
    public static let maxAdsPerList = 3

    /// Splits a list into groups of `everyN` items; a native ad goes after every group except the last one.
    public static func groups(itemCount: Int, everyN: Int, maxAds: Int = maxAdsPerList) -> [Range<Int>] {
        var groups: [Range<Int>] = []
        var start = 0
        while start < itemCount {
            let end = groups.count < maxAds ? min(start + max(everyN, 1), itemCount) : itemCount
            groups.append(start..<end)
            start = end
        }
        return groups
    }
}
