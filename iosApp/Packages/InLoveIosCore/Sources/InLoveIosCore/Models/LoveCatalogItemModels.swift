import Foundation

public struct FlowerCompanionPairing: Codable, Equatable, Sendable {
    public let flowerTypeId: String
    public let flowerName: LocalizedText
    public let flowerMeaning: LocalizedText
    public let companionGift: LocalizedText
    public let whyItWorks: LocalizedText
    public let cardNoteSample: LocalizedText

    public init(
        flowerTypeId: String,
        flowerName: LocalizedText,
        flowerMeaning: LocalizedText,
        companionGift: LocalizedText,
        whyItWorks: LocalizedText,
        cardNoteSample: LocalizedText = LocalizedText()
    ) {
        self.flowerTypeId = flowerTypeId
        self.flowerName = flowerName
        self.flowerMeaning = flowerMeaning
        self.companionGift = companionGift
        self.whyItWorks = whyItWorks
        self.cardNoteSample = cardNoteSample
    }
}

public struct MilestoneGuideItem: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let kind: MilestoneKind
    public let dayCount: Int?
    public let yearCount: Int?
    public let dateRule: String
    public let title: LocalizedText
    public let traditionalTheme: LocalizedText
    public let modernTheme: LocalizedText
    public let symbolicFlower: LocalizedText
    public let emotionalMeaning: LocalizedText
    public let prepLeadDays: Int
    public let prepChecklist: [LocalizedText]
    public let culturalTaboos: [LocalizedText]
    public let markets: [String]
    public let tags: [String]
    public let origin: ItemSourceOrigin
    public let removed: Bool

    public init(
        id: String,
        kind: MilestoneKind = .coupleOccasion,
        dayCount: Int? = nil,
        yearCount: Int? = nil,
        dateRule: String = "",
        title: LocalizedText,
        traditionalTheme: LocalizedText = LocalizedText(),
        modernTheme: LocalizedText = LocalizedText(),
        symbolicFlower: LocalizedText = LocalizedText(),
        emotionalMeaning: LocalizedText = LocalizedText(),
        prepLeadDays: Int = 7,
        prepChecklist: [LocalizedText] = [],
        culturalTaboos: [LocalizedText] = [],
        markets: [String] = ["GLOBAL"],
        tags: [String] = [],
        origin: ItemSourceOrigin = .bundledSeed,
        removed: Bool = false
    ) {
        self.id = id
        self.kind = kind
        self.dayCount = dayCount
        self.yearCount = yearCount
        self.dateRule = dateRule
        self.title = title
        self.traditionalTheme = traditionalTheme
        self.modernTheme = modernTheme
        self.symbolicFlower = symbolicFlower
        self.emotionalMeaning = emotionalMeaning
        self.prepLeadDays = prepLeadDays
        self.prepChecklist = prepChecklist
        self.culturalTaboos = culturalTaboos
        self.markets = markets
        self.tags = tags
        self.origin = origin
        self.removed = removed
    }
}

public struct GiftComboItem: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let title: LocalizedText
    public let summary: LocalizedText
    public let recipient: RecipientTarget
    public let budgetTier: BudgetTier
    public let minVnd: Int64
    public let maxVnd: Int64
    public let minUsd: Int
    public let maxUsd: Int
    public let flowerPairing: FlowerCompanionPairing?
    public let components: [LocalizedText]
    public let whyItWorks: LocalizedText
    public let prepTips: LocalizedText
    public let leadTimeDays: Int
    public let occasionIds: [String]
    public let interestTags: [String]
    public let loveLanguages: [LoveLanguage]
    public let allergenTags: [String]
    public let tabooConcepts: [String]
    public let markets: [String]
    public let origin: ItemSourceOrigin
    public let removed: Bool

    public init(
        id: String,
        title: LocalizedText,
        summary: LocalizedText,
        recipient: RecipientTarget = .any,
        budgetTier: BudgetTier = .mid300k800k,
        minVnd: Int64 = 0,
        maxVnd: Int64 = 0,
        minUsd: Int = 0,
        maxUsd: Int = 0,
        flowerPairing: FlowerCompanionPairing? = nil,
        components: [LocalizedText] = [],
        whyItWorks: LocalizedText = LocalizedText(),
        prepTips: LocalizedText = LocalizedText(),
        leadTimeDays: Int = 1,
        occasionIds: [String] = [],
        interestTags: [String] = [],
        loveLanguages: [LoveLanguage] = [],
        allergenTags: [String] = [],
        tabooConcepts: [String] = [],
        markets: [String] = ["GLOBAL"],
        origin: ItemSourceOrigin = .bundledSeed,
        removed: Bool = false
    ) {
        self.id = id
        self.title = title
        self.summary = summary
        self.recipient = recipient
        self.budgetTier = budgetTier
        self.minVnd = minVnd
        self.maxVnd = maxVnd
        self.minUsd = minUsd
        self.maxUsd = maxUsd
        self.flowerPairing = flowerPairing
        self.components = components
        self.whyItWorks = whyItWorks
        self.prepTips = prepTips
        self.leadTimeDays = leadTimeDays
        self.occasionIds = occasionIds
        self.interestTags = interestTags
        self.loveLanguages = loveLanguages
        self.allergenTags = allergenTags
        self.tabooConcepts = tabooConcepts
        self.markets = markets
        self.origin = origin
        self.removed = removed
    }
}

public struct CoupleItemEntry: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let title: LocalizedText
    public let subtitle: LocalizedText
    public let subtlety: SubtletyLevel
    public let category: String
    public let budgetTier: BudgetTier
    public let minVnd: Int64
    public let maxVnd: Int64
    public let minUsd: Int
    public let maxUsd: Int
    public let whyCouplesLoveIt: LocalizedText
    public let sizingOrPrepHint: LocalizedText
    public let occasionIds: [String]
    public let interestTags: [String]
    public let loveLanguages: [LoveLanguage]
    public let allergenTags: [String]
    public let markets: [String]
    public let origin: ItemSourceOrigin
    public let removed: Bool

    public init(
        id: String,
        title: LocalizedText,
        subtitle: LocalizedText,
        subtlety: SubtletyLevel = .subtleEveryday,
        category: String = "accessories",
        budgetTier: BudgetTier = .mid300k800k,
        minVnd: Int64 = 0,
        maxVnd: Int64 = 0,
        minUsd: Int = 0,
        maxUsd: Int = 0,
        whyCouplesLoveIt: LocalizedText = LocalizedText(),
        sizingOrPrepHint: LocalizedText = LocalizedText(),
        occasionIds: [String] = [],
        interestTags: [String] = [],
        loveLanguages: [LoveLanguage] = [],
        allergenTags: [String] = [],
        markets: [String] = ["GLOBAL"],
        origin: ItemSourceOrigin = .bundledSeed,
        removed: Bool = false
    ) {
        self.id = id
        self.title = title
        self.subtitle = subtitle
        self.subtlety = subtlety
        self.category = category
        self.budgetTier = budgetTier
        self.minVnd = minVnd
        self.maxVnd = maxVnd
        self.minUsd = minUsd
        self.maxUsd = maxUsd
        self.whyCouplesLoveIt = whyCouplesLoveIt
        self.sizingOrPrepHint = sizingOrPrepHint
        self.occasionIds = occasionIds
        self.interestTags = interestTags
        self.loveLanguages = loveLanguages
        self.allergenTags = allergenTags
        self.markets = markets
        self.origin = origin
        self.removed = removed
    }
}

public struct DiningSpotIdea: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let title: LocalizedText
    public let cuisineCategory: LocalizedText
    public let signatureDishes: [LocalizedText]
    public let ambience: LocalizedText
    public let budgetTier: BudgetTier
    public let minVnd: Int64
    public let maxVnd: Int64
    public let minUsd: Int
    public let maxUsd: Int
    public let reservationTips: LocalizedText
    public let dietaryTags: [String]
    public let allergenTags: [String]
    public let interestTags: [String]
    public let loveLanguages: [LoveLanguage]
    public let occasionIds: [String]
    public let markets: [String]
    public let origin: ItemSourceOrigin
    public let removed: Bool

    public init(
        id: String,
        title: LocalizedText,
        cuisineCategory: LocalizedText,
        signatureDishes: [LocalizedText] = [],
        ambience: LocalizedText = LocalizedText(),
        budgetTier: BudgetTier = .mid300k800k,
        minVnd: Int64 = 0,
        maxVnd: Int64 = 0,
        minUsd: Int = 0,
        maxUsd: Int = 0,
        reservationTips: LocalizedText = LocalizedText(),
        dietaryTags: [String] = [],
        allergenTags: [String] = [],
        interestTags: [String] = [],
        loveLanguages: [LoveLanguage] = [],
        occasionIds: [String] = [],
        markets: [String] = ["GLOBAL"],
        origin: ItemSourceOrigin = .bundledSeed,
        removed: Bool = false
    ) {
        self.id = id
        self.title = title
        self.cuisineCategory = cuisineCategory
        self.signatureDishes = signatureDishes
        self.ambience = ambience
        self.budgetTier = budgetTier
        self.minVnd = minVnd
        self.maxVnd = maxVnd
        self.minUsd = minUsd
        self.maxUsd = maxUsd
        self.reservationTips = reservationTips
        self.dietaryTags = dietaryTags
        self.allergenTags = allergenTags
        self.interestTags = interestTags
        self.loveLanguages = loveLanguages
        self.occasionIds = occasionIds
        self.markets = markets
        self.origin = origin
        self.removed = removed
    }
}

public struct OutingTrendIdea: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let title: LocalizedText
    public let trendSource: String
    public let vibeSummary: LocalizedText
    public let stepByStepPlan: [LocalizedText]
    public let pairedFoodIdea: LocalizedText
    public let durationHours: Double
    public let budgetTier: BudgetTier
    public let minVnd: Int64
    public let maxVnd: Int64
    public let minUsd: Int
    public let maxUsd: Int
    public let prepTips: LocalizedText
    public let interestTags: [String]
    public let loveLanguages: [LoveLanguage]
    public let occasionIds: [String]
    public let allergenTags: [String]
    public let markets: [String]
    public let origin: ItemSourceOrigin
    public let removed: Bool

    public init(
        id: String,
        title: LocalizedText,
        trendSource: String = "",
        vibeSummary: LocalizedText,
        stepByStepPlan: [LocalizedText] = [],
        pairedFoodIdea: LocalizedText = LocalizedText(),
        durationHours: Double = 3.0,
        budgetTier: BudgetTier = .mid300k800k,
        minVnd: Int64 = 0,
        maxVnd: Int64 = 0,
        minUsd: Int = 0,
        maxUsd: Int = 0,
        prepTips: LocalizedText = LocalizedText(),
        interestTags: [String] = [],
        loveLanguages: [LoveLanguage] = [],
        occasionIds: [String] = [],
        allergenTags: [String] = [],
        markets: [String] = ["GLOBAL"],
        origin: ItemSourceOrigin = .bundledSeed,
        removed: Bool = false
    ) {
        self.id = id
        self.title = title
        self.trendSource = trendSource
        self.vibeSummary = vibeSummary
        self.stepByStepPlan = stepByStepPlan
        self.pairedFoodIdea = pairedFoodIdea
        self.durationHours = durationHours
        self.budgetTier = budgetTier
        self.minVnd = minVnd
        self.maxVnd = maxVnd
        self.minUsd = minUsd
        self.maxUsd = maxUsd
        self.prepTips = prepTips
        self.interestTags = interestTags
        self.loveLanguages = loveLanguages
        self.occasionIds = occasionIds
        self.allergenTags = allergenTags
        self.markets = markets
        self.origin = origin
        self.removed = removed
    }
}

extension FlowerCompanionPairing {
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CatalogKey.self)
        self.init(
            flowerTypeId: try c.req("flowerTypeId"), flowerName: try c.opt("flowerName", LocalizedText()),
            flowerMeaning: try c.opt("flowerMeaning", LocalizedText()),
            companionGift: try c.opt("companionGift", LocalizedText()),
            whyItWorks: try c.opt("whyItWorks", LocalizedText()),
            cardNoteSample: try c.opt("cardNoteSample", LocalizedText())
        )
    }
}

extension MilestoneGuideItem {
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CatalogKey.self)
        self.init(
            id: try c.req("id"), kind: try c.opt("kind", .coupleOccasion),
            dayCount: try c.opt("dayCount", nil), yearCount: try c.opt("yearCount", nil),
            dateRule: try c.opt("dateRule", ""), title: try c.req("title"),
            traditionalTheme: try c.opt("traditionalTheme", LocalizedText()),
            modernTheme: try c.opt("modernTheme", LocalizedText()),
            symbolicFlower: try c.opt("symbolicFlower", LocalizedText()),
            emotionalMeaning: try c.opt("emotionalMeaning", LocalizedText()),
            prepLeadDays: try c.opt("prepLeadDays", 7), prepChecklist: try c.opt("prepChecklist", []),
            culturalTaboos: try c.opt("culturalTaboos", []), markets: try c.opt("markets", ["GLOBAL"]),
            tags: try c.opt("tags", []), origin: try c.opt("origin", .bundledSeed),
            removed: try c.opt("removed", false)
        )
    }
}

extension GiftComboItem {
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CatalogKey.self)
        self.init(
            id: try c.req("id"), title: try c.req("title"), summary: try c.opt("summary", LocalizedText()),
            recipient: try c.opt("recipient", .any), budgetTier: try c.opt("budgetTier", .mid300k800k),
            minVnd: try c.opt("minVnd", 0), maxVnd: try c.opt("maxVnd", 0),
            minUsd: try c.opt("minUsd", 0), maxUsd: try c.opt("maxUsd", 0),
            flowerPairing: try c.opt("flowerPairing", nil), components: try c.opt("components", []),
            whyItWorks: try c.opt("whyItWorks", LocalizedText()), prepTips: try c.opt("prepTips", LocalizedText()),
            leadTimeDays: try c.opt("leadTimeDays", 1), occasionIds: try c.opt("occasionIds", []),
            interestTags: try c.opt("interestTags", []), loveLanguages: try c.opt("loveLanguages", []),
            allergenTags: try c.opt("allergenTags", []), tabooConcepts: try c.opt("tabooConcepts", []),
            markets: try c.opt("markets", ["GLOBAL"]), origin: try c.opt("origin", .bundledSeed),
            removed: try c.opt("removed", false)
        )
    }
}
