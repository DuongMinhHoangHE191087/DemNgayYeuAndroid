import Combine
import Foundation
import InLoveIosCore
import UIKit
#if canImport(GoogleMobileAds)
import GoogleMobileAds
#endif

/// The screen that can host an ad or a consent form right now.
@MainActor
enum AdHost {
    static var activeRoot: UIViewController? {
        let scene = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .first { $0.activationState == .foregroundActive }
        return scene?.windows.first { $0.isKeyWindow }?.rootViewController
    }

    /// nil while a sheet, alert, share sheet or picker is up: nothing full screen may cover those.
    static var idleRoot: UIViewController? {
        activeRoot.flatMap { $0.presentedViewController == nil ? $0 : nil }
    }

    /// Gives a closing sheet or alert up to two seconds to finish.
    static func waitForIdleRoot() async -> UIViewController? {
        for _ in 0..<20 {
            if let root = idleRoot { return root }
            try? await Task.sleep(nanoseconds: 100_000_000)
        }
        return idleRoot
    }
}

/// Full-screen ads of InLove. Every request and every show asks the slot rules in InLoveIosCore first
/// (`IosAdPlacementManager.evaluate`); this class only holds loaded ads and presents them.
/// Started by `IosMonetizationBrainBootstrap` after the consent answer; until then every slot stays empty.
@MainActor
public final class InLoveAdsService: NSObject, ObservableObject {
    private static let adFreeUntilKey = "inlove.adFreeUntilMs"
    private static let rewardedInterstitialAdFreeHours = 1

    @Published public private(set) var isStarted = false

    private let manager: IosAdPlacementManager
    private let defaults: UserDefaults
    private var openAdGuard = AppOpenGuard()
    private var wasInBackground = false
    private var coldStartOffered = false

    #if canImport(GoogleMobileAds)
    private struct LoadedAd {
        let ad: any FullScreenPresentingAd
        let loadedAtEpochMs: Int64
    }

    private struct Presentation {
        let placement: AdPlacement
        var earnedReward = false
        let finish: CheckedContinuation<Bool, Never>
    }

    private var loadedAds: [AdSlotFormat: LoadedAd] = [:]
    private var loading: Set<AdSlotFormat> = []
    private var presentation: Presentation?
    #endif

    public init(manager: IosAdPlacementManager, defaults: UserDefaults = .standard) {
        self.manager = manager
        self.defaults = defaults
        super.init()
        let savedUntil = (defaults.object(forKey: Self.adFreeUntilKey) as? NSNumber)?.int64Value ?? 0
        manager.restoreRewardedAdFree(untilEpochMs: savedUntil)
    }

    private static var nowMs: Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

    // MARK: Start and stop

    /// Call only after consent allows ad requests.
    func start() {
        #if canImport(GoogleMobileAds)
        guard !isStarted else { return }
        MobileAds.shared.start(completionHandler: nil)
        isStarted = true
        preloadForcedFormats()
        #endif
    }

    /// Kill switch or withdrawn consent: every slot disappears and nothing new is requested.
    func stop() {
        if isStarted { isStarted = false }
        #if canImport(GoogleMobileAds)
        loadedAds = [:]
        #endif
    }

    // MARK: Rules

    public func isAllowed(_ placement: AdPlacement, _ opportunity: AdOpportunity) -> Bool {
        isStarted && manager.evaluate(placement, opportunity) == .allowed
    }

    /// Loads ahead when the rules allow it (or only time holds the ad back); shows nothing.
    public func preload(_ placement: AdPlacement) {
        var opportunity = manager.inlineOpportunity(placement)
        opportunity.rateRoll = 0
        opportunity.index = 0
        guard isStarted, manager.evaluate(placement, opportunity).allowsPreload else { return }
        load(placement.format)
    }

    public func preloadForcedFormats() {
        [AdPlacement.rwiDefault, .fullDefault, .fullResume].forEach(preload)
    }

    // MARK: Interstitial and rewarded interstitial

    /// After a memory is saved: the rewarded interstitial first, the interstitial only when that one is not available.
    public func offerAfterMemorySaved(isEnglish: Bool) async {
        guard isStarted, let host = await AdHost.waitForIdleRoot() else { return }
        let rewarded = manager.evaluate(.rwiDefault, manager.nextFullScreenOpportunity(.rwiDefault))
        let interstitial = manager.evaluate(.fullDefault, manager.nextFullScreenOpportunity(.fullDefault))
        let choice = AdSlotRules.chooseFullScreen(
            rewardedInterstitial: rewarded,
            rewardedInterstitialReady: hasLoaded(.rewardedInterstitial),
            interstitial: interstitial
        )
        if rewarded == .allowed { load(.rewardedInterstitial) }
        if interstitial == .allowed { load(.interstitial) }
        guard let choice, hasLoaded(choice.format) else { return }

        if choice == .rwiDefault {
            // The offer itself uses up the turn, so declining it does not bring it back at the next save.
            manager.recordShown(choice)
            guard await askToWatch(from: host, isEnglish: isEnglish), await AdHost.waitForIdleRoot() != nil else { return }
        }
        _ = await present(choice)
        preloadForcedFormats()
    }

    /// AdMob requires this intro for rewarded interstitials: it names the reward and lets the user skip the ad.
    private func askToWatch(from host: UIViewController, isEnglish: Bool) async -> Bool {
        await withCheckedContinuation { answer in
            let alert = UIAlertController(
                title: isEnglish ? "One hour without ads" : "Một giờ không quảng cáo",
                message: isEnglish
                    ? "Watch one short video and ads stay off for the next hour."
                    : "Xem một video ngắn để tắt quảng cáo trong một giờ tới.",
                preferredStyle: .alert
            )
            alert.addAction(UIAlertAction(title: isEnglish ? "Skip" : "Bỏ qua", style: .cancel) { _ in
                answer.resume(returning: false)
            })
            alert.addAction(UIAlertAction(title: isEnglish ? "Watch" : "Xem video", style: .default) { _ in
                answer.resume(returning: true)
            })
            host.present(alert, animated: true)
        }
    }

    // MARK: Rewarded, started by the user

    /// Returns true when the reward (no ads for `rewardedAdFreeHours`) was granted; false when no video is ready yet.
    public func watchAdForAdFreeTime() async -> Bool {
        guard isAllowed(.giftAdfree, manager.inlineOpportunity(.giftAdfree)) else { return false }
        guard hasLoaded(.rewarded) else {
            load(.rewarded)
            return false
        }
        return await present(.giftAdfree)
    }

    // MARK: App open

    /// Once per launch, after the consent answer. Waits at most four seconds: after that the user is already in the app.
    func offerColdStartAd() async {
        guard !coldStartOffered else { return }
        coldStartOffered = true
        await offerAppOpen(.fullSplash, waitSteps: 8)
    }

    func sceneEnteredBackground() {
        wasInBackground = true
    }

    func sceneBecameActive() {
        guard wasInBackground else { return }
        wasInBackground = false
        Task {
            // Lets the app lock and any returning sheet settle first.
            try? await Task.sleep(nanoseconds: 1_000_000_000)
            await offerAppOpen(.fullResume, waitSteps: 0)
        }
    }

    /// Call right before a share sheet or an App Store prompt that can take the user out of the app.
    public func beforeExternalFlow() {
        openAdGuard.beforeExternalFlow(nowEpochMs: Self.nowMs)
    }

    private func offerAppOpen(_ placement: AdPlacement, waitSteps: Int) async {
        guard isStarted, AdHost.idleRoot != nil, !openAdGuard.consume(nowEpochMs: Self.nowMs) else { return }
        let opportunity = manager.nextFullScreenOpportunity(placement)
        guard manager.evaluate(placement, opportunity) == .allowed else { return }
        load(.appOpen)
        var stepsLeft = waitSteps
        while !hasLoaded(.appOpen), stepsLeft > 0 {
            stepsLeft -= 1
            try? await Task.sleep(nanoseconds: 500_000_000)
        }
        // Time passed while the ad was loading: the same chance must still hold (launch window, cooldown, zone, Pro).
        guard hasLoaded(.appOpen), isAllowed(placement, opportunity) else { return }
        _ = await present(placement)
        preload(.fullResume)
    }
}

// MARK: - Google Mobile Ads

#if canImport(GoogleMobileAds)
extension InLoveAdsService: FullScreenContentDelegate {
    private func hasLoaded(_ format: AdSlotFormat) -> Bool {
        guard let loaded = loadedAds[format] else { return false }
        if format.isFresh(loadedAtEpochMs: loaded.loadedAtEpochMs, nowEpochMs: Self.nowMs) { return true }
        loadedAds[format] = nil
        return false
    }

    /// One ad per format is kept; a slot without an ad unit is never requested.
    private func load(_ format: AdSlotFormat) {
        guard let unitId = manager.resolvedAdUnits.unitId(for: format), !hasLoaded(format), !loading.contains(format) else { return }
        loading.insert(format)
        switch format {
        case .interstitial:
            InterstitialAd.load(with: unitId, request: Request()) { [weak self] ad, _ in self?.finishLoading(format, ad) }
        case .rewarded:
            RewardedAd.load(with: unitId, request: Request()) { [weak self] ad, _ in self?.finishLoading(format, ad) }
        case .rewardedInterstitial:
            RewardedInterstitialAd.load(with: unitId, request: Request()) { [weak self] ad, _ in self?.finishLoading(format, ad) }
        case .appOpen:
            AppOpenAd.load(with: unitId, request: Request()) { [weak self] ad, _ in self?.finishLoading(format, ad) }
        case .banner, .bannerCollapsible, .rect, .native:
            loading.remove(format) // these load inside their own views
        }
    }

    nonisolated private func finishLoading(_ format: AdSlotFormat, _ ad: (any FullScreenPresentingAd)?) {
        DispatchQueue.main.async {
            self.loading.remove(format)
            guard let ad else { return }
            ad.fullScreenContentDelegate = self
            self.loadedAds[format] = LoadedAd(ad: ad, loadedAtEpochMs: Self.nowMs)
        }
    }

    /// Returns after the ad is gone; true when it granted its reward.
    private func present(_ placement: AdPlacement) async -> Bool {
        guard presentation == nil, let host = AdHost.idleRoot, hasLoaded(placement.format),
              let ad = loadedAds.removeValue(forKey: placement.format)?.ad else { return false }
        // Tapping the ad can lead out of the app; the way back must not open another ad.
        beforeExternalFlow()
        return await withCheckedContinuation { finish in
            presentation = Presentation(placement: placement, finish: finish)
            switch ad {
            case let ad as InterstitialAd:
                ad.present(from: host)
            case let ad as AppOpenAd:
                ad.present(from: host)
            case let ad as RewardedAd:
                ad.present(from: host) { [weak self] in self?.rewardEarned() }
            case let ad as RewardedInterstitialAd:
                ad.present(from: host) { [weak self] in self?.rewardEarned() }
            default:
                endPresentation()
            }
        }
    }

    private func rewardEarned() {
        guard let placement = presentation?.placement else { return }
        presentation?.earnedReward = true
        manager.grantRewardedAdFree(
            hours: placement == .rwiDefault ? Self.rewardedInterstitialAdFreeHours : manager.remoteConfig.rewardedAdFreeHours
        )
        defaults.set(NSNumber(value: manager.rewardedAdFreeUntilEpochMs), forKey: Self.adFreeUntilKey)
    }

    private func endPresentation() {
        guard let ended = presentation else { return }
        presentation = nil
        ended.finish.resume(returning: ended.earnedReward)
    }

    public func adWillPresentFullScreenContent(_ ad: any FullScreenPresentingAd) {
        guard let placement = presentation?.placement, placement != .rwiDefault else { return }
        manager.recordShown(placement)
    }

    public func adDidDismissFullScreenContent(_ ad: any FullScreenPresentingAd) {
        endPresentation()
    }

    public func ad(_ ad: any FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: any Error) {
        endPresentation()
    }
}
#else
extension InLoveAdsService {
    private func hasLoaded(_ format: AdSlotFormat) -> Bool { false }
    private func load(_ format: AdSlotFormat) {}
    private func present(_ placement: AdPlacement) async -> Bool { false }
}
#endif
