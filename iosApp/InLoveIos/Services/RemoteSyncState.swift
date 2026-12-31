import Foundation
import InLoveIosCore

@MainActor
public final class RemoteSyncState: ObservableObject {
    @Published public private(set) var cachedHolidays: [RemoteHolidayItem] = []
    @Published public private(set) var pendingMutationsCount: Int = 0
    @Published public private(set) var lastSyncedAtMs: Int64 = 0
    @Published public private(set) var serverIsVip: Bool = false
    @Published public private(set) var serverIsTestUser: Bool = false
    @Published public private(set) var serverRevokedByAdmin: Bool = false

    private let service = IosRemoteSyncService()

    public init() {}

    /// Last known policy, scenario and entitlement; needs no network, so it runs before the ads SDK starts.
    public func applyCache(adManager: IosAdPlacementManager) async {
        apply(await service.loadCache(), adManager: adManager)
    }

    public func bootstrap(isEnglish: Bool, isOnline: Bool, adManager: IosAdPlacementManager) async {
        await applyCache(adManager: adManager)
        guard isOnline else { return }
        let baseUrl = (Bundle.main.object(forInfoDictionaryKey: "INLOVE_API_BASE_URL") as? String) ?? ""
        let country = Locale.current.region?.identifier ?? "GLOBAL"
        let locale = isEnglish ? "en" : "vi"
        let outcome = await service.syncNow(
            apiBaseUrl: baseUrl,
            countryCode: country,
            locale: locale,
            isOnline: isOnline,
            idToken: nil
        )
        if case let .updated(updated) = outcome {
            apply(updated, adManager: adManager)
        }
    }

    public func enqueueOfflineMutation(kind: String, payloadJson: String) async {
        let mut = PendingServerMutation(
            mutationId: UUID().uuidString,
            kind: kind,
            payloadJson: payloadJson,
            createdAtMs: Int64(Date().timeIntervalSince1970 * 1000)
        )
        let updated = await service.enqueueOfflineMutation(mut)
        pendingMutationsCount = updated.pendingMutations.count
    }

    public func reportAdEvent(adFormat: String, event: String) async {
        let baseUrl = (Bundle.main.object(forInfoDictionaryKey: "INLOVE_API_BASE_URL") as? String) ?? ""
        let country = Locale.current.region?.identifier ?? "GLOBAL"
        _ = await service.reportAdEvent(
            apiBaseUrl: baseUrl,
            countryCode: country,
            adFormat: adFormat,
            event: event,
            idToken: nil
        )
    }

    private func apply(_ cache: LocalRemoteSyncCache, adManager: IosAdPlacementManager) {
        cachedHolidays = cache.holidays
        pendingMutationsCount = cache.pendingMutations.count
        lastSyncedAtMs = cache.lastSyncedAtMs
        adManager.applyRemoteConfig(cache.adPolicy)
        adManager.applyRemoteScenario(cache.adScenario ?? RemoteAdScenario())
        #if DEBUG
        let isDebug = true
        #else
        let isDebug = false
        #endif
        let fallbackUnits = RemoteAdUnitsPlatform(
            banner: Bundle.main.object(forInfoDictionaryKey: "ADMOB_BANNER_UNIT_ID") as? String,
            interstitial: Bundle.main.object(forInfoDictionaryKey: "ADMOB_INTERSTITIAL_UNIT_ID") as? String,
            rewarded: Bundle.main.object(forInfoDictionaryKey: "ADMOB_REWARDED_UNIT_ID") as? String,
            app_open: Bundle.main.object(forInfoDictionaryKey: "ADMOB_APP_OPEN_UNIT_ID") as? String,
            native: Bundle.main.object(forInfoDictionaryKey: "ADMOB_NATIVE_UNIT_ID") as? String,
            rewarded_interstitial: Bundle.main.object(forInfoDictionaryKey: "ADMOB_REWARDED_INTERSTITIAL_UNIT_ID") as? String,
            banner_collapsible: Bundle.main.object(forInfoDictionaryKey: "ADMOB_BANNER_COLLAPSIBLE_UNIT_ID") as? String,
            rect: Bundle.main.object(forInfoDictionaryKey: "ADMOB_RECT_UNIT_ID") as? String
        )
        adManager.applyRemoteAdUnits(cache.adUnits, fallback: fallbackUnits, isDebugBuild: isDebug)
        if let ent = cache.entitlement {
            serverIsVip = ent.isVip
            serverIsTestUser = ent.isTestUser
            serverRevokedByAdmin = ent.revokedByAdmin
            if ent.revokedByAdmin {
                adManager.updateProStatus(false)
            } else if ent.isVip || ent.isTestUser {
                adManager.updateProStatus(true)
            }
        }
    }
}
