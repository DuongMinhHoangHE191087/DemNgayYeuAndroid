import Foundation

/// Ad policy from `/api/v1/sync/bootstrap`. A missing key means what InLove shows today: only the banner is on.
public struct RemoteAdPolicyConfig: Codable, Equatable, Sendable {
    public var androidAdsEnabled: Bool
    public var iosAdsEnabled: Bool
    public var sessionWarmupMs: Int64
    public var interstitialCooldownMs: Int64
    public var maxInterstitialsPerSession: Int
    public var rewardedAdFreeHours: Int
    public var bannerEnabled: Bool
    public var appOpenEnabled: Bool
    public var interstitialEnabled: Bool
    public var rewardedEnabled: Bool
    public var collapsibleEnabled: Bool
    public var rectEnabled: Bool
    public var nativeEnabled: Bool
    public var rewardedInterstitialEnabled: Bool

    public init(
        androidAdsEnabled: Bool = true,
        iosAdsEnabled: Bool = true,
        sessionWarmupMs: Int64 = 60_000,
        interstitialCooldownMs: Int64 = 120_000,
        maxInterstitialsPerSession: Int = 3,
        rewardedAdFreeHours: Int = 24,
        bannerEnabled: Bool = true,
        appOpenEnabled: Bool = false,
        interstitialEnabled: Bool = false,
        rewardedEnabled: Bool = false,
        collapsibleEnabled: Bool = false,
        rectEnabled: Bool = false,
        nativeEnabled: Bool = false,
        rewardedInterstitialEnabled: Bool = false
    ) {
        self.androidAdsEnabled = androidAdsEnabled
        self.iosAdsEnabled = iosAdsEnabled
        self.sessionWarmupMs = sessionWarmupMs
        self.interstitialCooldownMs = interstitialCooldownMs
        self.maxInterstitialsPerSession = maxInterstitialsPerSession
        self.rewardedAdFreeHours = rewardedAdFreeHours
        self.bannerEnabled = bannerEnabled
        self.appOpenEnabled = appOpenEnabled
        self.interstitialEnabled = interstitialEnabled
        self.rewardedEnabled = rewardedEnabled
        self.collapsibleEnabled = collapsibleEnabled
        self.rectEnabled = rectEnabled
        self.nativeEnabled = nativeEnabled
        self.rewardedInterstitialEnabled = rewardedInterstitialEnabled
    }

    public init(from decoder: Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        self.init()
        func read<T: Decodable>(_ key: CodingKeys, _ field: WritableKeyPath<RemoteAdPolicyConfig, T>) throws {
            if let value = try values.decodeIfPresent(T.self, forKey: key) { self[keyPath: field] = value }
        }
        try read(.androidAdsEnabled, \.androidAdsEnabled)
        try read(.iosAdsEnabled, \.iosAdsEnabled)
        try read(.sessionWarmupMs, \.sessionWarmupMs)
        try read(.interstitialCooldownMs, \.interstitialCooldownMs)
        try read(.maxInterstitialsPerSession, \.maxInterstitialsPerSession)
        try read(.rewardedAdFreeHours, \.rewardedAdFreeHours)
        try read(.bannerEnabled, \.bannerEnabled)
        try read(.appOpenEnabled, \.appOpenEnabled)
        try read(.interstitialEnabled, \.interstitialEnabled)
        try read(.rewardedEnabled, \.rewardedEnabled)
        try read(.collapsibleEnabled, \.collapsibleEnabled)
        try read(.rectEnabled, \.rectEnabled)
        try read(.nativeEnabled, \.nativeEnabled)
        try read(.rewardedInterstitialEnabled, \.rewardedInterstitialEnabled)
    }

    public func clamped() -> RemoteAdPolicyConfig {
        var copy = self
        copy.sessionWarmupMs = min(max(sessionWarmupMs, 30_000), 300_000)
        copy.interstitialCooldownMs = min(max(interstitialCooldownMs, 60_000), 600_000)
        copy.maxInterstitialsPerSession = min(max(maxInterstitialsPerSession, 0), 5)
        copy.rewardedAdFreeHours = min(max(rewardedAdFreeHours, 1), 72)
        return copy
    }

    public func isFormatEnabled(_ format: AdSlotFormat) -> Bool {
        switch format {
        case .banner: return bannerEnabled
        case .bannerCollapsible: return collapsibleEnabled
        case .rect: return rectEnabled
        case .native: return nativeEnabled
        case .interstitial: return interstitialEnabled
        case .rewarded: return rewardedEnabled
        case .rewardedInterstitial: return rewardedInterstitialEnabled
        case .appOpen: return appOpenEnabled
        }
    }
}

public struct RemoteHolidayItem: Codable, Equatable, Identifiable, Sendable {
    public var id: String
    public var code: String
    public var title_vi: String
    public var title_en: String
    public var description_vi: String
    public var description_en: String
    public var month: Int
    public var day: Int
    public var is_lunar: Bool
    public var countries: [String]
    public var category: String
    public var is_active: Bool

    public init(
        id: String,
        code: String,
        title_vi: String,
        title_en: String,
        description_vi: String = "",
        description_en: String = "",
        month: Int = 1,
        day: Int = 1,
        is_lunar: Bool = false,
        countries: [String] = ["GLOBAL"],
        category: String = "romantic",
        is_active: Bool = true
    ) {
        self.id = id
        self.code = code
        self.title_vi = title_vi
        self.title_en = title_en
        self.description_vi = description_vi
        self.description_en = description_en
        self.month = month
        self.day = day
        self.is_lunar = is_lunar
        self.countries = countries
        self.category = category
        self.is_active = is_active
    }

    public func localizedTitle(isEnglish: Bool) -> String {
        isEnglish ? (title_en.isEmpty ? title_vi : title_en) : (title_vi.isEmpty ? title_en : title_vi)
    }
}

public struct RemoteVersions: Codable, Equatable, Sendable {
    public var catalogVersion: Int64
    public var holidaysVersion: Int64
    public var notificationsVersion: Int64

    public init(catalogVersion: Int64 = 1, holidaysVersion: Int64 = 1, notificationsVersion: Int64 = 1) {
        self.catalogVersion = catalogVersion
        self.holidaysVersion = holidaysVersion
        self.notificationsVersion = notificationsVersion
    }
}

public struct RemoteEntitlementSummary: Codable, Equatable, Sendable {
    public var isVip: Bool
    public var activeProductId: String?
    public var revokedByAdmin: Bool
    public var isTestUser: Bool
    public var adsOverride: String
    public var entitlementSource: String

    public init(
        isVip: Bool = false,
        activeProductId: String? = nil,
        revokedByAdmin: Bool = false,
        isTestUser: Bool = false,
        adsOverride: String = "default",
        entitlementSource: String = "none"
    ) {
        self.isVip = isVip
        self.activeProductId = activeProductId
        self.revokedByAdmin = revokedByAdmin
        self.isTestUser = isTestUser
        self.adsOverride = adsOverride
        self.entitlementSource = entitlementSource
    }
}

public struct RemoteAdUnitsPlatform: Codable, Equatable, Sendable {
    public var banner: String?
    public var interstitial: String?
    public var rewarded: String?
    public var app_open: String?
    public var native: String?
    public var rewarded_interstitial: String?
    public var banner_collapsible: String?
    public var rect: String?

    public init(
        banner: String? = nil,
        interstitial: String? = nil,
        rewarded: String? = nil,
        app_open: String? = nil,
        native: String? = nil,
        rewarded_interstitial: String? = nil,
        banner_collapsible: String? = nil,
        rect: String? = nil
    ) {
        self.banner = banner
        self.interstitial = interstitial
        self.rewarded = rewarded
        self.app_open = app_open
        self.native = native
        self.rewarded_interstitial = rewarded_interstitial
        self.banner_collapsible = banner_collapsible
        self.rect = rect
    }

    /// nil means the slot does not exist in this build; one slot never borrows another slot's unit.
    public func unitId(for format: AdSlotFormat) -> String? {
        switch format {
        case .banner: return banner
        case .bannerCollapsible: return banner_collapsible
        case .rect: return rect
        case .native: return native
        case .interstitial: return interstitial
        case .rewarded: return rewarded
        case .rewardedInterstitial: return rewarded_interstitial
        case .appOpen: return app_open
        }
    }
}

public struct RemoteAdUnitsBundle: Codable, Equatable, Sendable {
    public var android: RemoteAdUnitsPlatform?
    public var ios: RemoteAdUnitsPlatform?

    public init(android: RemoteAdUnitsPlatform? = nil, ios: RemoteAdUnitsPlatform? = nil) {
        self.android = android
        self.ios = ios
    }
}

public enum IosAdUnitsResolver {
    private static let googleTestPublisher = "3940256099942544"
    private static let pattern = #"^ca-app-pub-(?!0{16})\d{16}/(?!0{10})\d{10}$"#
    private static let appIdPattern = #"^ca-app-pub-(?!0{16})\d{16}~(?!0{10})\d{10}$"#

    /// The ads SDK is started only with a real-looking `GADApplicationIdentifier`; anything else means "no ads in this build".
    public static func isUsableAppId(_ raw: String?, isDebugBuild: Bool) -> Bool {
        guard let raw, raw.range(of: appIdPattern, options: .regularExpression) != nil else { return false }
        return isDebugBuild || !raw.contains(googleTestPublisher)
    }

    public static func isValidUnitId(_ raw: String?, isDebugBuild: Bool) -> Bool {
        let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !trimmed.isEmpty, trimmed.range(of: pattern, options: .regularExpression) != nil else {
            return false
        }
        // Test units in Debug only, and only test units in Debug: a developer's taps must never reach a live unit.
        return trimmed.contains(googleTestPublisher) == isDebugBuild
    }

    public static func resolveUnit(remote: String?, fallback: String?, isDebugBuild: Bool) -> String? {
        if isValidUnitId(remote, isDebugBuild: isDebugBuild) {
            return remote?.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        if isValidUnitId(fallback, isDebugBuild: isDebugBuild) {
            return fallback?.trimmingCharacters(in: .whitespacesAndNewlines)
        }
        return nil
    }

    public static func resolveIos(
        bundle: RemoteAdUnitsBundle?,
        fallback: RemoteAdUnitsPlatform,
        isDebugBuild: Bool
    ) -> RemoteAdUnitsPlatform {
        let remote = bundle?.ios
        return RemoteAdUnitsPlatform(
            banner: resolveUnit(remote: remote?.banner, fallback: fallback.banner, isDebugBuild: isDebugBuild),
            interstitial: resolveUnit(remote: remote?.interstitial, fallback: fallback.interstitial, isDebugBuild: isDebugBuild),
            rewarded: resolveUnit(remote: remote?.rewarded, fallback: fallback.rewarded, isDebugBuild: isDebugBuild),
            app_open: resolveUnit(remote: remote?.app_open, fallback: fallback.app_open, isDebugBuild: isDebugBuild),
            native: resolveUnit(remote: remote?.native, fallback: fallback.native, isDebugBuild: isDebugBuild),
            rewarded_interstitial: resolveUnit(remote: remote?.rewarded_interstitial, fallback: fallback.rewarded_interstitial, isDebugBuild: isDebugBuild),
            banner_collapsible: resolveUnit(remote: remote?.banner_collapsible, fallback: fallback.banner_collapsible, isDebugBuild: isDebugBuild),
            rect: resolveUnit(remote: remote?.rect, fallback: fallback.rect, isDebugBuild: isDebugBuild)
        )
    }
}

public struct RemoteBootstrapPayload: Codable, Equatable, Sendable {
    public var serverTimeMs: Int64
    public var versions: RemoteVersions
    public var adPolicy: RemoteAdPolicyConfig?
    public var adUnits: RemoteAdUnitsBundle?
    public var adScenario: RemoteAdScenario?
    public var holidays: [RemoteHolidayItem]
    public var entitlement: RemoteEntitlementSummary?

    public init(
        serverTimeMs: Int64 = 0,
        versions: RemoteVersions = RemoteVersions(),
        adPolicy: RemoteAdPolicyConfig? = nil,
        adUnits: RemoteAdUnitsBundle? = nil,
        adScenario: RemoteAdScenario? = nil,
        holidays: [RemoteHolidayItem] = [],
        entitlement: RemoteEntitlementSummary? = nil
    ) {
        self.serverTimeMs = serverTimeMs
        self.versions = versions
        self.adPolicy = adPolicy
        self.adUnits = adUnits
        self.adScenario = adScenario
        self.holidays = holidays
        self.entitlement = entitlement
    }
}

public struct PendingServerMutation: Codable, Equatable, Sendable {
    public var mutationId: String
    public var kind: String
    public var payloadJson: String
    public var createdAtMs: Int64

    public init(mutationId: String, kind: String, payloadJson: String, createdAtMs: Int64) {
        self.mutationId = mutationId
        self.kind = kind
        self.payloadJson = payloadJson
        self.createdAtMs = createdAtMs
    }
}

public struct LocalRemoteSyncCache: Codable, Equatable, Sendable {
    public var etag: String?
    public var versions: RemoteVersions
    public var adPolicy: RemoteAdPolicyConfig
    public var adUnits: RemoteAdUnitsBundle
    /// Optional so that a cache file written before this field existed still loads.
    public var adScenario: RemoteAdScenario?
    public var holidays: [RemoteHolidayItem]
    public var entitlement: RemoteEntitlementSummary?
    public var lastSyncedAtMs: Int64
    public var pendingMutations: [PendingServerMutation]

    public init(
        etag: String? = nil,
        versions: RemoteVersions = RemoteVersions(),
        adPolicy: RemoteAdPolicyConfig = RemoteAdPolicyConfig(),
        adUnits: RemoteAdUnitsBundle = RemoteAdUnitsBundle(),
        adScenario: RemoteAdScenario? = nil,
        holidays: [RemoteHolidayItem] = [],
        entitlement: RemoteEntitlementSummary? = nil,
        lastSyncedAtMs: Int64 = 0,
        pendingMutations: [PendingServerMutation] = []
    ) {
        self.etag = etag
        self.versions = versions
        self.adPolicy = adPolicy
        self.adUnits = adUnits
        self.adScenario = adScenario
        self.holidays = holidays
        self.entitlement = entitlement
        self.lastSyncedAtMs = lastSyncedAtMs
        self.pendingMutations = pendingMutations
    }
}

public struct DeviceRegistrationPayload: Codable, Equatable, Sendable {
    public var deviceHash: String
    public var platform: String
    public var fcmToken: String?
    public var ianaTimezone: String
    public var countryCode: String
    public var locale: String
    public var preferredReminderHour: Int
    public var remindersEnabled: Bool
    public var coupleStartDate: String?
    public var appVersion: String

    public init(
        deviceHash: String,
        platform: String = "ios",
        fcmToken: String? = nil,
        ianaTimezone: String = TimeZone.current.identifier,
        countryCode: String = Locale.current.region?.identifier ?? "GLOBAL",
        locale: String = "en",
        preferredReminderHour: Int = 20,
        remindersEnabled: Bool = true,
        coupleStartDate: String? = nil,
        appVersion: String = "1.1.0"
    ) {
        self.deviceHash = deviceHash
        self.platform = platform
        self.fcmToken = fcmToken
        self.ianaTimezone = ianaTimezone
        self.countryCode = countryCode
        self.locale = locale
        self.preferredReminderHour = preferredReminderHour
        self.remindersEnabled = remindersEnabled
        self.coupleStartDate = coupleStartDate
        self.appVersion = appVersion
    }
}
