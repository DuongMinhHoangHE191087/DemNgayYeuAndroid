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
    /// app-backend EntitlementView: `pro` is "grant", "revoked" or "none".
    public var pro: String
    public var devicesOk: Bool
    public var productId: String?
    public var expiresAt: String?
    public var entitlementJwt: String?
    public var isTestUser: Bool
    public var adsOverride: String
    public var source: String

    public init(
        pro: String = "none",
        devicesOk: Bool = true,
        productId: String? = nil,
        expiresAt: String? = nil,
        entitlementJwt: String? = nil,
        isTestUser: Bool = false,
        adsOverride: String = "default",
        source: String = "none"
    ) {
        self.pro = pro
        self.devicesOk = devicesOk
        self.productId = productId
        self.expiresAt = expiresAt
        self.entitlementJwt = entitlementJwt
        self.isTestUser = isTestUser
        self.adsOverride = adsOverride
        self.source = source
    }

    /// Every field is optional on the wire: an unknown or missing key never breaks decoding, and an old cache
    /// written in the previous (`isVip`) shape decodes as `pro == "none"`.
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        self.pro = try c.decodeIfPresent(String.self, forKey: .pro) ?? "none"
        self.devicesOk = try c.decodeIfPresent(Bool.self, forKey: .devicesOk) ?? true
        self.productId = try c.decodeIfPresent(String.self, forKey: .productId)
        self.expiresAt = try c.decodeIfPresent(String.self, forKey: .expiresAt)
        self.entitlementJwt = try c.decodeIfPresent(String.self, forKey: .entitlementJwt)
        self.isTestUser = try c.decodeIfPresent(Bool.self, forKey: .isTestUser) ?? false
        self.adsOverride = try c.decodeIfPresent(String.self, forKey: .adsOverride) ?? "default"
        self.source = try c.decodeIfPresent(String.self, forKey: .source) ?? "none"
    }

    /// grant -> VIP, revoked -> force not VIP, anything else -> keep the store result (nil). Same rule as Kotlin.
    public var vipOverride: Bool? {
        switch pro {
        case "grant": return true
        case "revoked": return false
        default: return nil
        }
    }
}

public struct RemoteBootstrapPayload: Codable, Equatable, Sendable {
    public var serverTimeMs: Int64
    public var versions: RemoteVersions
    public var adPolicy: RemoteAdPolicyConfig?
    public var holidays: [RemoteHolidayItem]
    public var entitlement: RemoteEntitlementSummary?

    public init(
        serverTimeMs: Int64 = 0,
        versions: RemoteVersions = RemoteVersions(),
        adPolicy: RemoteAdPolicyConfig? = nil,
        holidays: [RemoteHolidayItem] = [],
        entitlement: RemoteEntitlementSummary? = nil
    ) {
        self.serverTimeMs = serverTimeMs
        self.versions = versions
        self.adPolicy = adPolicy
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
    public var holidays: [RemoteHolidayItem]
    public var entitlement: RemoteEntitlementSummary?
    public var lastSyncedAtMs: Int64
    public var pendingMutations: [PendingServerMutation]

    public init(
        etag: String? = nil,
        versions: RemoteVersions = RemoteVersions(),
        adPolicy: RemoteAdPolicyConfig = RemoteAdPolicyConfig(),
        holidays: [RemoteHolidayItem] = [],
        entitlement: RemoteEntitlementSummary? = nil,
        lastSyncedAtMs: Int64 = 0,
        pendingMutations: [PendingServerMutation] = []
    ) {
        self.etag = etag
        self.versions = versions
        self.adPolicy = adPolicy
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
