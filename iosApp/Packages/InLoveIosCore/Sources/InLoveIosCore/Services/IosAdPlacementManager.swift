import Combine
import Foundation

public enum AdSuppressionReason: Equatable, Sendable {
    case allowed
    case proEntitlement
    case noConsent
    case remoteDisabled
    case rewardedAdFreeActive
    case sacredZone(SacredZone)
    case celebrationDay
    case warmupActive
    case launchWindowPassed
    case cooldownActive
    case sessionCapReached
    case noAdUnit
    case placementDisabled
    case placementLimit
    case rateSkipped

    /// Loading ahead is harmless while only time holds the ad back; every other refusal means "do not load".
    public var allowsPreload: Bool {
        self == .allowed || self == .warmupActive || self == .cooldownActive
    }
}

@MainActor
public final class IosAdPlacementManager: ObservableObject {
    @Published public private(set) var activeSacredZones: Set<SacredZone> = []
    @Published public private(set) var interstitialsShownThisSession: Int = 0
    @Published public private(set) var lastInterstitialEpochMs: Int64 = 0
    @Published public private(set) var hasConsent: Bool
    @Published public private(set) var isCelebrationDay: Bool
    @Published public private(set) var remoteConfig: RemoteAdPolicyConfig = RemoteAdPolicyConfig()
    @Published public private(set) var remoteScenario: RemoteAdScenario = RemoteAdScenario()
    @Published public private(set) var resolvedAdUnits: RemoteAdUnitsPlatform = RemoteAdUnitsPlatform()
    @Published public private(set) var rewardedAdFreeUntilEpochMs: Int64 = 0

    @Published public private(set) var isPro: Bool

    public let sessionStartEpochMs: Int64
    private static let usageKey = "inlove.adUsage"
    private let usageDefaults: UserDefaults?
    private var usageTracker: AdUsageTracker {
        didSet { usageDefaults?.set(usageTracker.encoded, forKey: Self.usageKey) }
    }

    /// `usageDefaults` keeps the daily and "every N" counters across launches; nil keeps them in memory only.
    public init(
        sessionStartEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000),
        isPro: Bool = false,
        hasConsent: Bool = true,
        isCelebrationDay: Bool = false,
        usageDefaults: UserDefaults? = nil
    ) {
        self.usageDefaults = usageDefaults
        self.usageTracker = AdUsageTracker(restoring: usageDefaults?.data(forKey: Self.usageKey))
        self.sessionStartEpochMs = sessionStartEpochMs
        self.isPro = isPro
        self.hasConsent = hasConsent
        self.isCelebrationDay = isCelebrationDay
    }

    public func updateProStatus(_ isPro: Bool) {
        if self.isPro != isPro { self.isPro = isPro }
    }

    public func updateConsent(_ granted: Bool) {
        self.hasConsent = granted
    }

    public func updateCelebrationDay(_ active: Bool) {
        self.isCelebrationDay = active
    }

    public func applyRemoteConfig(_ config: RemoteAdPolicyConfig) {
        self.remoteConfig = config.clamped()
    }

    public func applyRemoteScenario(_ scenario: RemoteAdScenario) {
        self.remoteScenario = scenario
    }

    public func applyRemoteAdUnits(
        _ bundle: RemoteAdUnitsBundle,
        fallback: RemoteAdUnitsPlatform = RemoteAdUnitsPlatform(),
        isDebugBuild: Bool
    ) {
        self.resolvedAdUnits = IosAdUnitsResolver.resolveIos(
            bundle: bundle,
            fallback: fallback,
            isDebugBuild: isDebugBuild
        )
    }

    public func grantRewardedAdFree(hours: Int, nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) {
        let clampedHours = min(max(hours, 1), 72)
        let until = nowEpochMs + Int64(clampedHours) * 3_600_000
        self.rewardedAdFreeUntilEpochMs = max(self.rewardedAdFreeUntilEpochMs, until)
    }

    /// Puts back a window saved by an earlier launch; never shortens the current one, never longer than the longest reward.
    public func restoreRewardedAdFree(
        untilEpochMs: Int64,
        nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) {
        self.rewardedAdFreeUntilEpochMs = max(self.rewardedAdFreeUntilEpochMs, min(untilEpochMs, nowEpochMs + 72 * 3_600_000))
    }

    public func enterSacredZone(_ zone: SacredZone) {
        activeSacredZones.insert(zone)
    }

    public func exitSacredZone(_ zone: SacredZone) {
        activeSacredZones.remove(zone)
    }

    public func isInSacredZone() -> Bool {
        isCelebrationDay || !activeSacredZones.isEmpty
    }

    /// The slot rule for `placement` against the current session, policy, scenario and ad units. Never touches the SDK.
    public func evaluate(
        _ placement: AdPlacement,
        _ opportunity: AdOpportunity,
        nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) -> AdSuppressionReason {
        evaluate(placement, opportunity, hasAdUnit: resolvedAdUnits.unitId(for: placement.format) != nil, nowEpochMs: nowEpochMs)
    }

    private func evaluate(
        _ placement: AdPlacement,
        _ opportunity: AdOpportunity,
        hasAdUnit: Bool,
        nowEpochMs: Int64
    ) -> AdSuppressionReason {
        AdSlotRules.evaluate(
            placement: placement,
            hasAdUnit: hasAdUnit,
            opportunity: opportunity,
            session: AdSessionSnapshot(
                isPro: isPro,
                hasConsent: hasConsent,
                isCelebrationDay: isCelebrationDay,
                activeSacredZones: activeSacredZones,
                sessionStartEpochMs: sessionStartEpochMs,
                lastFullScreenEpochMs: lastInterstitialEpochMs,
                fullScreenShownThisSession: interstitialsShownThisSession,
                adFreeUntilEpochMs: rewardedAdFreeUntilEpochMs
            ),
            config: remoteConfig,
            scenario: remoteScenario,
            nowEpochMs: nowEpochMs
        )
    }

    /// The chance a view gets when it appears: one roll, and the usage as it was before this appearance.
    public func inlineOpportunity(
        _ placement: AdPlacement,
        nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) -> AdOpportunity {
        AdOpportunity(rateRoll: Int.random(in: 0..<100), usage: usageTracker.usage(placement, nowEpochMs: nowEpochMs))
    }

    /// A moment where a full-screen ad could show; it counts toward "every N" whether or not an ad follows.
    public func nextFullScreenOpportunity(
        _ placement: AdPlacement,
        nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) -> AdOpportunity {
        var opportunity = inlineOpportunity(placement, nowEpochMs: nowEpochMs)
        opportunity.index = usageTracker.nextOpportunity(placement)
        return opportunity
    }

    /// Counts a shown ad; the three forced full-screen formats also count toward the shared cooldown and session cap.
    public func recordShown(_ placement: AdPlacement, nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) {
        usageTracker.recordShown(placement, nowEpochMs: nowEpochMs)
        if placement.format.forcesFullScreen { recordInterstitialShown(nowEpochMs: nowEpochMs) }
    }

    public func shouldShowBanner(nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) -> Bool {
        evaluate(.bnDefault, AdOpportunity(), hasAdUnit: true, nowEpochMs: nowEpochMs) == .allowed
    }

    public func evaluateInterstitial(nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) -> AdSuppressionReason {
        evaluate(.fullDefault, AdOpportunity(), hasAdUnit: true, nowEpochMs: nowEpochMs)
    }

    public func recordInterstitialShown(nowEpochMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) {
        interstitialsShownThisSession += 1
        lastInterstitialEpochMs = nowEpochMs
    }

    public func shouldSuggestSoftPaywall(
        freeAiUsedThisMonth: Int,
        secretNotesCount: Int
    ) -> ProFeature? {
        guard !isPro else { return nil }
        if freeAiUsedThisMonth >= MonetizationLimits.freeAiGenerationsPerMonth {
            return .aiGiftConciergeUnlimited
        }
        if secretNotesCount >= MonetizationLimits.freeSecretNotesLimit {
            return .deepPartnerDossierUnlimited
        }
        return nil
    }
}
