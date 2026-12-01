import Foundation

public struct GeminiModelOption: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let displayName: String
    public let taglineVi: String
    public let taglineEn: String
    public let recommended: Bool

    public init(
        id: String,
        displayName: String,
        taglineVi: String,
        taglineEn: String,
        recommended: Bool = false
    ) {
        self.id = id
        self.displayName = displayName
        self.taglineVi = taglineVi
        self.taglineEn = taglineEn
        self.recommended = recommended
    }

    public func tagline(isEnglish: Bool) -> String {
        isEnglish ? taglineEn : taglineVi
    }
}

public enum GeminiModelCatalog {
    public static let defaultModelId = "gemini-2.5-flash"

    public static let models: [GeminiModelOption] = [
        GeminiModelOption(
            id: "gemini-2.5-flash",
            displayName: "Gemini 2.5 Flash",
            taglineVi: "Cân bằng tốc độ & sáng tạo (Khuyên dùng)",
            taglineEn: "Balanced speed & reasoning (Recommended)",
            recommended: true
        ),
        GeminiModelOption(
            id: "gemini-2.5-flash-lite",
            displayName: "Gemini 2.5 Flash-Lite",
            taglineVi: "Siêu nhanh & tiết kiệm hạn mức",
            taglineEn: "Ultra fast & lightweight",
            recommended: false
        ),
        GeminiModelOption(
            id: "gemini-2.5-pro",
            displayName: "Gemini 2.5 Pro",
            taglineVi: "Tư duy sâu & cá nhân hóa tinh tế",
            taglineEn: "Deep reasoning & nuanced writing",
            recommended: false
        )
    ]

    public static func sanitizeModelId(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return defaultModelId }
        let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: ".-_"))
        // Reject (do not strip) anything outside [A-Za-z0-9._-]: the id goes into the request URL path.
        let valid = trimmed.unicodeScalars.allSatisfy { $0.isASCII && allowed.contains($0) }
        return (valid && trimmed.count >= 3 && trimmed.count <= 64) ? trimmed : defaultModelId
    }

    public static func maskApiKey(_ rawKey: String?) -> String {
        guard let key = rawKey?.trimmingCharacters(in: .whitespacesAndNewlines), !key.isEmpty else {
            return ""
        }
        if key.count <= 8 {
            return "••••"
        }
        let prefix = String(key.prefix(4))
        let suffix = String(key.suffix(4))
        return "\(prefix)••••\(suffix)"
    }
}

public enum ByokErrorCode: String, Codable, Sendable {
    case emptyKey = "EMPTY_KEY"
    case invalidKeyOrPermission = "INVALID_KEY_OR_PERMISSION"
    case modelNotFound = "MODEL_NOT_FOUND"
    case rateLimited = "RATE_LIMITED"
    case networkError = "NETWORK_ERROR"
    case parseError = "PARSE_ERROR"
    case unknown = "UNKNOWN"
}

public struct ByokTestResult: Codable, Equatable, Sendable {
    public let success: Bool
    public let modelId: String
    public let latencyMs: Int64
    public let errorCode: ByokErrorCode?
    public let messageVi: String
    public let messageEn: String

    public init(
        success: Bool,
        modelId: String,
        latencyMs: Int64 = 0,
        errorCode: ByokErrorCode? = nil,
        messageVi: String,
        messageEn: String
    ) {
        self.success = success
        self.modelId = modelId
        self.latencyMs = latencyMs
        self.errorCode = errorCode
        self.messageVi = messageVi
        self.messageEn = messageEn
    }

    public func message(isEnglish: Bool) -> String {
        isEnglish ? messageEn : messageVi
    }
}

public struct GeminiChatTurn: Codable, Equatable, Sendable {
    public let role: String
    public let text: String

    public init(role: String, text: String) {
        self.role = role
        self.text = text
    }
}

public enum GeminiSuggestionKind: String, Codable, CaseIterable, Sendable {
    case giftCombo = "GIFT_COMBO"
    case coupleItem = "COUPLE_ITEM"
    case diningSpot = "DINING_SPOT"
    case outingTrend = "OUTING_TREND"
    case milestoneOccasion = "MILESTONE_OCCASION"
}

public struct GeminiSuggestedCatalogItem: Codable, Equatable, Identifiable, Sendable {
    public var id: String { suggestionId }
    public let suggestionId: String
    public let kind: GeminiSuggestionKind
    public var giftCombo: GiftComboItem?
    public var coupleItem: CoupleItemEntry?
    public var diningSpot: DiningSpotIdea?
    public var outingTrend: OutingTrendIdea?
    public var milestone: MilestoneGuideItem?

    public init(
        suggestionId: String,
        kind: GeminiSuggestionKind,
        giftCombo: GiftComboItem? = nil,
        coupleItem: CoupleItemEntry? = nil,
        diningSpot: DiningSpotIdea? = nil,
        outingTrend: OutingTrendIdea? = nil,
        milestone: MilestoneGuideItem? = nil
    ) {
        self.suggestionId = suggestionId
        self.kind = kind
        self.giftCombo = giftCombo
        self.coupleItem = coupleItem
        self.diningSpot = diningSpot
        self.outingTrend = outingTrend
        self.milestone = milestone
    }
}

public struct GeminiQaRequest: Codable, Equatable, Sendable {
    public var question: String
    public var marketCode: String
    public var dossier: PartnerDossier
    public var loveDays: Int
    public var occasionTitle: String
    public var isEnglish: Bool
    public var history: [GeminiChatTurn]

    public init(
        question: String,
        marketCode: String = "VN",
        dossier: PartnerDossier = PartnerDossier(),
        loveDays: Int = 0,
        occasionTitle: String = "",
        isEnglish: Bool = false,
        history: [GeminiChatTurn] = []
    ) {
        self.question = question
        self.marketCode = marketCode
        self.dossier = dossier
        self.loveDays = loveDays
        self.occasionTitle = occasionTitle
        self.isEnglish = isEnglish
        self.history = history
    }
}

public struct GeminiQaResponse: Codable, Equatable, Sendable {
    public let answerMarkdown: String
    public let suggestions: [GeminiSuggestedCatalogItem]
    public let followUpPrompts: [String]
    public let modelUsed: String

    public init(
        answerMarkdown: String,
        suggestions: [GeminiSuggestedCatalogItem] = [],
        followUpPrompts: [String] = [],
        modelUsed: String = ""
    ) {
        self.answerMarkdown = answerMarkdown
        self.suggestions = suggestions
        self.followUpPrompts = followUpPrompts
        self.modelUsed = modelUsed
    }
}
