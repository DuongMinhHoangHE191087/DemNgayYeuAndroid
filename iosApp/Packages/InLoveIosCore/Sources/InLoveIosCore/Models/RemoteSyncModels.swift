import Foundation

public struct RemoteAdPolicyConfig: Codable, Equatable, Sendable {
    public var androidAdsEnabled: Bool
    public var iosAdsEnabled: Bool
    public var sessionWarmupMs: Int64
    public var interstitialCooldownMs: Int64
    public var maxInterstitialsPerSession: Int
    public var rewardedAdFreeHours: Int
    public var bannerEnabled: Bool
    public var appOpenEnabled: Bool

    public init(
        androidAdsEnabled: Bool = true,
        iosAdsEnabled: Bool = true,
        sessionWarmupMs: Int64 = 60_000,
        interstitialCooldownMs: Int64 = 120_000,
        maxInterstitialsPerSession: Int = 3,
        rewardedAdFreeHours: Int = 24,
        bannerEnabled: Bool = true,
        appOpenEnabled: Bool = true
    ) {
        self.androidAdsEnabled = androidAdsEnabled
        self.iosAdsEnabled = iosAdsEnabled
        self.sessionWarmupMs = sessionWarmupMs
        self.interstitialCooldownMs = interstitialCooldownMs
        self.maxInterstitialsPerSession = maxInterstitialsPerSession
        self.rewardedAdFreeHours = rewardedAdFreeHours
        self.bannerEnabled = bannerEnabled
        self.appOpenEnabled = appOpenEnabled
    }

    public func clamped() -> RemoteAdPolicyConfig {
        RemoteAdPolicyConfig(
            androidAdsEnabled: androidAdsEnabled,
            iosAdsEnabled: iosAdsEnabled,
            sessionWarmupMs: min(max(sessionWarmupMs, 30_000), 300_000),
            interstitialCooldownMs: min(max(interstitialCooldownMs, 60_000), 600_000),
            maxInterstitialsPerSession: min(max(maxInterstitialsPerSession, 0), 5),
            rewardedAdFreeHours: min(max(rewardedAdFreeHours, 1), 72),
            bannerEnabled: bannerEnabled,
            appOpenEnabled: appOpenEnabled
        )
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

    public init(
        banner: String? = nil,
        interstitial: String? = nil,
        rewarded: String? = nil,
        app_open: String? = nil,
        native: String? = nil,
        rewarded_interstitial: String? = nil
    ) {
        self.banner = banner
        self.interstitial = interstitial
        self.rewarded = rewarded
        self.app_open = app_open
        self.native = native
        self.rewarded_interstitial = rewarded_interstitial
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
    private static let pattern = #"^ca-app-pub-\d{16}/\d{10}$"#

    public static func isValidUnitId(_ raw: String?, isDebugBuild: Bool) -> Bool {
        let trimmed = raw?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        guard !trimmed.isEmpty, trimmed.range(of: pattern, options: .regularExpression) != nil else {
            return false
        }
        if !isDebugBuild && trimmed.contains(googleTestPublisher) {
            return false
        }
        return true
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
            rewarded_interstitial: resolveUnit(remote: remote?.rewarded_interstitial, fallback: fallback.rewarded_interstitial, isDebugBuild: isDebugBuild)
        )
    }
}

public struct RemoteBootstrapPayload: Codable, Equatable, Sendable {
    public var serverTimeMs: Int64
    public var versions: RemoteVersions
    public var adPolicy: RemoteAdPolicyConfig?
    public var adUnits: RemoteAdUnitsBundle?
    public var holidays: [RemoteHolidayItem]
    public var entitlement: RemoteEntitlementSummary?

    public init(
        serverTimeMs: Int64 = 0,
        versions: RemoteVersions = RemoteVersions(),
        adPolicy: RemoteAdPolicyConfig? = nil,
        adUnits: RemoteAdUnitsBundle? = nil,
        holidays: [RemoteHolidayItem] = [],
        entitlement: RemoteEntitlementSummary? = nil
    ) {
        self.serverTimeMs = serverTimeMs
        self.versions = versions
        self.adPolicy = adPolicy
        self.adUnits = adUnits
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
    public var holidays: [RemoteHolidayItem]
    public var entitlement: RemoteEntitlementSummary?
    public var lastSyncedAtMs: Int64
    public var pendingMutations: [PendingServerMutation]

    public init(
        etag: String? = nil,
        versions: RemoteVersions = RemoteVersions(),
        adPolicy: RemoteAdPolicyConfig = RemoteAdPolicyConfig(),
        adUnits: RemoteAdUnitsBundle = RemoteAdUnitsBundle(),
        holidays: [RemoteHolidayItem] = [],
        entitlement: RemoteEntitlementSummary? = nil,
        lastSyncedAtMs: Int64 = 0,
        pendingMutations: [PendingServerMutation] = []
    ) {
        self.etag = etag
        self.versions = versions
        self.adPolicy = adPolicy
        self.adUnits = adUnits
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
