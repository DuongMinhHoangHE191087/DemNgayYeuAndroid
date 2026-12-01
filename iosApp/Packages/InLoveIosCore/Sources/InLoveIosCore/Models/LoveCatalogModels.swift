import Foundation

public let loveCatalogSchemaVersion: Int = 1

public struct LocalizedText: Codable, Equatable, Hashable, Sendable {
    public let vi: String
    public let en: String

    public init(vi: String = "", en: String = "") {
        self.vi = vi
        self.en = en
    }

    public func resolve(isEnglish: Bool) -> String {
        if isEnglish {
            return en.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? vi : en
        } else {
            return vi.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? en : vi
        }
    }
}

public enum CatalogMarket: String, Codable, CaseIterable, Sendable {
    case vn = "VN"
    case us = "US"
    case eu = "EU"
    case kr = "KR"
    case jp = "JP"
    case global = "GLOBAL"
}

public enum BudgetTier: String, Codable, CaseIterable, Sendable {
    case under300k = "UNDER_300K"
    case mid300k800k = "MID_300K_800K"
    case premium800k2m = "PREMIUM_800K_2M"
    case luxury2mPlus = "LUXURY_2M_PLUS"
    case flexible = "FLEXIBLE"

    public func label(isEnglish: Bool) -> String {
        switch self {
        case .under300k: return isEnglish ? "< $15 / 300k" : "< 300k đ"
        case .mid300k800k: return isEnglish ? "$15 - $40 / 300k - 800k" : "300k - 800k đ"
        case .premium800k2m: return isEnglish ? "$40 - $100 / 800k - 2M" : "800k - 2 triệu"
        case .luxury2mPlus: return isEnglish ? "> $100 / 2M+" : "> 2 triệu"
        case .flexible: return isEnglish ? "Flexible" : "Linh hoạt"
        }
    }
}

public enum RecipientTarget: String, Codable, CaseIterable, Sendable {
    case forHer = "FOR_HER"
    case forHim = "FOR_HIM"
    case forBoth = "FOR_BOTH"
    case any = "ANY"

    public func label(isEnglish: Bool) -> String {
        switch self {
        case .forHer: return isEnglish ? "For Her" : "Cho nàng"
        case .forHim: return isEnglish ? "For Him" : "Cho chàng"
        case .forBoth: return isEnglish ? "For Both" : "Cho cả hai"
        case .any: return isEnglish ? "Any" : "Tất cả"
        }
    }
}

public enum SubtletyLevel: String, Codable, CaseIterable, Sendable {
    case subtleEveryday = "SUBTLE_EVERYDAY"
    case balanced = "BALANCED"
    case playfulStatement = "PLAYFUL_STATEMENT"

    public func label(isEnglish: Bool) -> String {
        switch self {
        case .subtleEveryday: return isEnglish ? "Subtle / Everyday" : "Tinh tế hàng ngày"
        case .balanced: return isEnglish ? "Balanced" : "Hài hòa"
        case .playfulStatement: return isEnglish ? "Playful Statement" : "Nổi bật / Phá cách"
        }
    }
}

public enum MilestoneKind: String, Codable, CaseIterable, Sendable {
    case dayMilestone = "DAY_MILESTONE"
    case yearAnniversary = "YEAR_ANNIVERSARY"
    case coupleOccasion = "COUPLE_OCCASION"
}

public enum ItemSourceOrigin: String, Codable, CaseIterable, Sendable {
    case bundledSeed = "BUNDLED_SEED"
    case remoteDynamic = "REMOTE_DYNAMIC"
    case userCustom = "USER_CUSTOM"
    case userAiSaved = "USER_AI_SAVED"
}

public struct TaxonomyOption: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let label: LocalizedText
    public let emoji: String
    public let aliases: [String]
    public let group: String
    public let deprecated: Bool

    public init(
        id: String,
        label: LocalizedText,
        emoji: String = "",
        aliases: [String] = [],
        group: String = "",
        deprecated: Bool = false
    ) {
        self.id = id
        self.label = label
        self.emoji = emoji
        self.aliases = aliases
        self.group = group
        self.deprecated = deprecated
    }
}

public struct PreferenceTaxonomy: Codable, Equatable, Sendable {
    public var markets: [TaxonomyOption]
    public var interests: [TaxonomyOption]
    public var occasions: [TaxonomyOption]
    public var flowerTypes: [TaxonomyOption]
    public var dietaryTags: [TaxonomyOption]
    public var vibeTags: [TaxonomyOption]

    public init(
        markets: [TaxonomyOption] = [],
        interests: [TaxonomyOption] = [],
        occasions: [TaxonomyOption] = [],
        flowerTypes: [TaxonomyOption] = [],
        dietaryTags: [TaxonomyOption] = [],
        vibeTags: [TaxonomyOption] = []
    ) {
        self.markets = markets
        self.interests = interests
        self.occasions = occasions
        self.flowerTypes = flowerTypes
        self.dietaryTags = dietaryTags
        self.vibeTags = vibeTags
    }
}

public struct LoveCatalogDocument: Codable, Equatable, Sendable {
    public var schemaVersion: Int
    public var catalogVersion: String
    public var updatedAtIso: String
    public var taxonomy: PreferenceTaxonomy
    public var milestones: [MilestoneGuideItem]
    public var giftCombos: [GiftComboItem]
    public var coupleItems: [CoupleItemEntry]
    public var diningSpots: [DiningSpotIdea]
    public var outingTrends: [OutingTrendIdea]

    public init(
        schemaVersion: Int = loveCatalogSchemaVersion,
        catalogVersion: String = "1.0.0",
        updatedAtIso: String = "",
        taxonomy: PreferenceTaxonomy = PreferenceTaxonomy(),
        milestones: [MilestoneGuideItem] = [],
        giftCombos: [GiftComboItem] = [],
        coupleItems: [CoupleItemEntry] = [],
        diningSpots: [DiningSpotIdea] = [],
        outingTrends: [OutingTrendIdea] = []
    ) {
        self.schemaVersion = schemaVersion
        self.catalogVersion = catalogVersion
        self.updatedAtIso = updatedAtIso
        self.taxonomy = taxonomy
        self.milestones = milestones
        self.giftCombos = giftCombos
        self.coupleItems = coupleItems
        self.diningSpots = diningSpots
        self.outingTrends = outingTrends
    }
}

public struct CatalogOverlayDocument: Codable, Equatable, Sendable {
    public var schemaVersion: Int
    public var overlayId: String
    public var updatedAtEpochMs: Int64
    public var taxonomyPatch: PreferenceTaxonomy
    public var milestones: [MilestoneGuideItem]
    public var giftCombos: [GiftComboItem]
    public var coupleItems: [CoupleItemEntry]
    public var diningSpots: [DiningSpotIdea]
    public var outingTrends: [OutingTrendIdea]
    public var deletedIds: Set<String>

    public init(
        schemaVersion: Int = loveCatalogSchemaVersion,
        overlayId: String = "user_local",
        updatedAtEpochMs: Int64 = 0,
        taxonomyPatch: PreferenceTaxonomy = PreferenceTaxonomy(),
        milestones: [MilestoneGuideItem] = [],
        giftCombos: [GiftComboItem] = [],
        coupleItems: [CoupleItemEntry] = [],
        diningSpots: [DiningSpotIdea] = [],
        outingTrends: [OutingTrendIdea] = [],
        deletedIds: Set<String> = []
    ) {
        self.schemaVersion = schemaVersion
        self.overlayId = overlayId
        self.updatedAtEpochMs = updatedAtEpochMs
        self.taxonomyPatch = taxonomyPatch
        self.milestones = milestones
        self.giftCombos = giftCombos
        self.coupleItems = coupleItems
        self.diningSpots = diningSpots
        self.outingTrends = outingTrends
        self.deletedIds = deletedIds
    }
}

public struct CatalogValidationResult: Codable, Equatable, Sendable {
    public let isValid: Bool
    public let errors: [String]
    public let warnings: [String]

    public init(isValid: Bool, errors: [String] = [], warnings: [String] = []) {
        self.isValid = isValid
        self.errors = errors
        self.warnings = warnings
    }
}

public struct CatalogRecommendationQuery: Codable, Equatable, Sendable {
    public var marketCode: String
    public var dossier: PartnerDossier
    public var budgetTier: BudgetTier?
    public var maxBudgetVnd: Int64?
    public var occasionId: String?
    public var recipient: RecipientTarget?
    public var flowerTypeId: String?
    public var subtlety: SubtletyLevel?
    public var dietaryFilter: String?
    public var searchQuery: String
    public var isEnglish: Bool
    public var limit: Int

    public init(
        marketCode: String = "VN",
        dossier: PartnerDossier = PartnerDossier(),
        budgetTier: BudgetTier? = nil,
        maxBudgetVnd: Int64? = nil,
        occasionId: String? = nil,
        recipient: RecipientTarget? = nil,
        flowerTypeId: String? = nil,
        subtlety: SubtletyLevel? = nil,
        dietaryFilter: String? = nil,
        searchQuery: String = "",
        isEnglish: Bool = false,
        limit: Int = 20
    ) {
        self.marketCode = marketCode
        self.dossier = dossier
        self.budgetTier = budgetTier
        self.maxBudgetVnd = maxBudgetVnd
        self.occasionId = occasionId
        self.recipient = recipient
        self.flowerTypeId = flowerTypeId
        self.subtlety = subtlety
        self.dietaryFilter = dietaryFilter
        self.searchQuery = searchQuery
        self.isEnglish = isEnglish
        self.limit = limit
    }
}

public struct ScoredGiftCombo: Codable, Equatable, Identifiable, Sendable {
    public var id: String { item.id }
    public let item: GiftComboItem
    public let score: Int
    public let matchReasons: [LocalizedText]

    public init(item: GiftComboItem, score: Int, matchReasons: [LocalizedText] = []) {
        self.item = item
        self.score = score
        self.matchReasons = matchReasons
    }
}

public struct ScoredCoupleItem: Codable, Equatable, Identifiable, Sendable {
    public var id: String { item.id }
    public let item: CoupleItemEntry
    public let score: Int
    public let matchReasons: [LocalizedText]

    public init(item: CoupleItemEntry, score: Int, matchReasons: [LocalizedText] = []) {
        self.item = item
        self.score = score
        self.matchReasons = matchReasons
    }
}

public struct ScoredDiningSpot: Codable, Equatable, Identifiable, Sendable {
    public var id: String { item.id }
    public let item: DiningSpotIdea
    public let score: Int
    public let matchReasons: [LocalizedText]

    public init(item: DiningSpotIdea, score: Int, matchReasons: [LocalizedText] = []) {
        self.item = item
        self.score = score
        self.matchReasons = matchReasons
    }
}

public struct ScoredOutingTrend: Codable, Equatable, Identifiable, Sendable {
    public var id: String { item.id }
    public let item: OutingTrendIdea
    public let score: Int
    public let matchReasons: [LocalizedText]

    public init(item: OutingTrendIdea, score: Int, matchReasons: [LocalizedText] = []) {
        self.item = item
        self.score = score
        self.matchReasons = matchReasons
    }
}

// Lenient decoding: catalog JSON (bundled, remote, overlay) may omit any field that has a default.
struct CatalogKey: CodingKey {
    let stringValue: String
    var intValue: Int? { nil }
    init(_ name: String) { stringValue = name }
    init?(stringValue: String) { self.stringValue = stringValue }
    init?(intValue: Int) { nil }
}

extension KeyedDecodingContainer where K == CatalogKey {
    func req<T: Decodable>(_ name: String) throws -> T {
        try decode(T.self, forKey: CatalogKey(name))
    }
    func opt<T: Decodable>(_ name: String, _ fallback: @autoclosure () -> T) throws -> T {
        try decodeIfPresent(T.self, forKey: CatalogKey(name)) ?? fallback()
    }
}

extension TaxonomyOption {
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CatalogKey.self)
        self.init(
            id: try c.req("id"), label: try c.req("label"), emoji: try c.opt("emoji", ""),
            aliases: try c.opt("aliases", []), group: try c.opt("group", ""),
            deprecated: try c.opt("deprecated", false)
        )
    }
}

extension PreferenceTaxonomy {
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CatalogKey.self)
        self.init(
            markets: try c.opt("markets", []), interests: try c.opt("interests", []),
            occasions: try c.opt("occasions", []), flowerTypes: try c.opt("flowerTypes", []),
            dietaryTags: try c.opt("dietaryTags", []), vibeTags: try c.opt("vibeTags", [])
        )
    }
}

extension LoveCatalogDocument {
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CatalogKey.self)
        self.init(
            schemaVersion: try c.opt("schemaVersion", loveCatalogSchemaVersion),
            catalogVersion: try c.opt("catalogVersion", "1.0.0"),
            updatedAtIso: try c.opt("updatedAtIso", ""),
            taxonomy: try c.opt("taxonomy", PreferenceTaxonomy()),
            milestones: try c.opt("milestones", []), giftCombos: try c.opt("giftCombos", []),
            coupleItems: try c.opt("coupleItems", []), diningSpots: try c.opt("diningSpots", []),
            outingTrends: try c.opt("outingTrends", [])
        )
    }
}
