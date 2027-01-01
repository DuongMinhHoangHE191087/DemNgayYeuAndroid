import Foundation

/// The eight ad slots of the shared contract; the raw values are the `format` values of `adScenario`.
public enum AdSlotFormat: String, Codable, CaseIterable, Sendable {
    case banner
    case bannerCollapsible = "banner_collapsible"
    case rect
    case native
    case interstitial
    case rewarded
    case rewardedInterstitial = "rewarded_interstitial"
    case appOpen = "app_open"

    /// These take over the screen without being asked for; they share one cooldown and one session cap.
    public var forcesFullScreen: Bool {
        self == .interstitial || self == .rewardedInterstitial || self == .appOpen
    }

    var hasPosition: Bool {
        self == .banner || self == .bannerCollapsible || self == .rect || self == .native
    }

    /// Google's limits for showing a preloaded ad: 4 hours for app open, 1 hour for the other full-screen formats.
    public func isFresh(loadedAtEpochMs: Int64, nowEpochMs: Int64) -> Bool {
        nowEpochMs - loadedAtEpochMs < (self == .appOpen ? 4 : 1) * 3_600_000
    }
}

public enum AdSlotPosition: String, Codable, Sendable {
    case top
    case bottom
    case inline
}

/// InLove placements (contract section 4); the raw value is the `adScenario` key, same as AdPlacementCatalog.kt in :shared.
public enum AdPlacement: String, CaseIterable, Sendable {
    case bnDefault = "bn_default"
    case bnCollapsible = "bn_collapsible"
    case rectSettings = "rect_settings"
    case ntMemories = "nt_memories"
    case fullDefault = "full_default"
    /// Always started by a button the user taps, so Pro and the shared cooldown do not apply to it.
    case giftAdfree = "gift_adfree"
    case rwiDefault = "rwi_default"
    case fullSplash = "full_splash"
    case fullResume = "full_resume"

    public var format: AdSlotFormat {
        switch self {
        case .bnDefault: return .banner
        case .bnCollapsible: return .bannerCollapsible
        case .rectSettings: return .rect
        case .ntMemories: return .native
        case .fullDefault: return .interstitial
        case .giftAdfree: return .rewarded
        case .rwiDefault: return .rewardedInterstitial
        case .fullSplash, .fullResume: return .appOpen
        }
    }
}

/// One entry of the server `adScenario`. Decoding throws on an unknown format or an out-of-range value, so the entry is dropped.
public struct AdPlacementScenario: Codable, Equatable, Sendable {
    public var format: AdSlotFormat
    public var enabled: Bool
    public var screen: String
    public var position: AdSlotPosition?
    public var showRatePct: Int
    public var everyN: Int?
    public var cooldownSec: Int
    public var sessionCap: Int
    public var dailyCap: Int

    public init(
        format: AdSlotFormat,
        enabled: Bool = true,
        screen: String = "",
        position: AdSlotPosition? = nil,
        showRatePct: Int = 100,
        everyN: Int? = nil,
        cooldownSec: Int = 0,
        sessionCap: Int = 0,
        dailyCap: Int = 0
    ) {
        self.format = format
        self.enabled = enabled
        self.screen = screen
        self.position = position
        self.showRatePct = showRatePct
        self.everyN = everyN
        self.cooldownSec = cooldownSec
        self.sessionCap = sessionCap
        self.dailyCap = dailyCap
    }

    public init(from decoder: Decoder) throws {
        let values = try decoder.container(keyedBy: CodingKeys.self)
        func bounded(_ key: CodingKeys, _ range: ClosedRange<Int>) throws -> Int? {
            guard let value = try values.decodeIfPresent(Int.self, forKey: key) else { return nil }
            guard range.contains(value) else {
                throw DecodingError.dataCorruptedError(forKey: key, in: values, debugDescription: "out of range")
            }
            return value
        }
        format = try values.decode(AdSlotFormat.self, forKey: .format)
        enabled = try values.decode(Bool.self, forKey: .enabled)
        screen = try values.decodeIfPresent(String.self, forKey: .screen) ?? ""
        guard screen.utf16.count <= 40 else {
            throw DecodingError.dataCorruptedError(forKey: .screen, in: values, debugDescription: "too long")
        }
        position = try values.decodeIfPresent(AdSlotPosition.self, forKey: .position)
        guard position == nil || format.hasPosition else {
            throw DecodingError.dataCorruptedError(forKey: .position, in: values, debugDescription: "full-screen formats have no position")
        }
        showRatePct = try bounded(.showRatePct, 0...100) ?? 100
        everyN = try bounded(.everyN, 1...50)
        cooldownSec = try bounded(.cooldownSec, 0...3_600) ?? 0
        sessionCap = try bounded(.sessionCap, 0...50) ?? 0
        dailyCap = try bounded(.dailyCap, 0...200) ?? 0
    }
}

/// Per-placement settings from the server. A bad entry is dropped (that placement keeps the app default), never the whole scenario.
public struct RemoteAdScenario: Codable, Equatable, Sendable {
    public static let maxPlacements = 40
    public static let defaultNativeEveryN = 8

    public var placements: [String: AdPlacementScenario]

    public init(placements: [String: AdPlacementScenario] = [:]) {
        self.placements = placements
    }

    private struct Key: CodingKey {
        let stringValue: String
        var intValue: Int? { nil }
        init(stringValue: String) { self.stringValue = stringValue }
        init?(intValue: Int) { nil }

        /// `^[a-z][a-z0-9_]{1,39}$`
        var isValidPlacement: Bool {
            let bytes = Array(stringValue.utf8)
            func isLetter(_ byte: UInt8) -> Bool { (UInt8(ascii: "a")...UInt8(ascii: "z")).contains(byte) }
            func isDigit(_ byte: UInt8) -> Bool { (UInt8(ascii: "0")...UInt8(ascii: "9")).contains(byte) }
            guard (2...40).contains(bytes.count), isLetter(bytes[0]) else { return false }
            return bytes.allSatisfy { isLetter($0) || isDigit($0) || $0 == UInt8(ascii: "_") }
        }
    }

    public init(from decoder: Decoder) throws {
        placements = [:]
        guard let root = try? decoder.container(keyedBy: Key.self),
              let table = try? root.nestedContainer(keyedBy: Key.self, forKey: Key(stringValue: "placements")) else {
            return
        }
        for key in table.allKeys.sorted(by: { $0.stringValue < $1.stringValue }) where key.isValidPlacement {
            guard placements.count < Self.maxPlacements else { break }
            if let entry = try? table.decode(AdPlacementScenario.self, forKey: key) {
                placements[key.stringValue] = entry
            }
        }
    }

    /// The entry for `placement`, or nil when absent or written for a different format.
    public func entry(for placement: AdPlacement) -> AdPlacementScenario? {
        placements[placement.rawValue].flatMap { $0.format == placement.format ? $0 : nil }
    }

    public var nativeEveryN: Int {
        entry(for: .ntMemories)?.everyN ?? Self.defaultNativeEveryN
    }
}
