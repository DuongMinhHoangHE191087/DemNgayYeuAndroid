import Foundation
import InLoveIosCore
import SwiftUI

@MainActor
public final class CatalogAndGeminiState: ObservableObject {
    public let catalogService: IosLoveCatalogService
    public let keyStore: any GeminiApiKeyStoring
    public let directGeminiApi: DirectGeminiApiService

    @Published public private(set) var catalogVersion: String = "1.0.0"
    @Published public private(set) var customItemsCount: Int = 0
    @Published public var selectedMarket: String = "VN"
    @Published public var activeDiscoveryTab: Int = 0
    @Published public var selectedFlowerTypeId: String? = nil
    @Published public var selectedBudgetTier: BudgetTier? = nil
    @Published public var selectedRecipient: RecipientTarget? = nil
    @Published public var searchQuery: String = ""

    @Published public private(set) var scoredCombos: [ScoredGiftCombo] = []
    @Published public private(set) var scoredCoupleItems: [ScoredCoupleItem] = []
    @Published public private(set) var scoredDiningSpots: [ScoredDiningSpot] = []
    @Published public private(set) var scoredOutings: [ScoredOutingTrend] = []
    @Published public private(set) var filteredMilestones: [MilestoneGuideItem] = []

    // BYOK Gemini State
    @Published public private(set) var hasByokKey: Bool = false
    @Published public private(set) var maskedPreview: String = ""
    @Published public var selectedModelId: String = GeminiModelCatalog.defaultModelId
    @Published public var isTestingKey: Bool = false
    @Published public var testResult: ByokTestResult? = nil
    @Published public var showByokAssistantSheet: Bool = false
    @Published public var showCustomItemSheet: Bool = false

    // Interactive Assistant Chat
    @Published public var chatHistory: [GeminiChatTurn] = []
    @Published public var isAskingAssistant: Bool = false
    @Published public var lastAssistantResponse: GeminiQaResponse? = nil
    @Published public var savedSuggestionIds: Set<String> = []

    public init(
        catalogService: IosLoveCatalogService = IosLoveCatalogService(),
        keyStore: any GeminiApiKeyStoring = LocalGeminiKeychainStore(),
        directGeminiApi: DirectGeminiApiService = DirectGeminiApiService()
    ) {
        self.catalogService = catalogService
        self.keyStore = keyStore
        self.directGeminiApi = directGeminiApi
    }

    public func bootstrap() async {
        refreshKeyStatus()
        refreshCatalogStats()
    }

    public func refreshKeyStatus() {
        self.hasByokKey = keyStore.hasKey()
        self.maskedPreview = keyStore.maskedPreview()
        self.selectedModelId = keyStore.selectedModelId()
    }

    public func refreshCatalogStats() {
        let cat = catalogService.getEffectiveCatalog()
        self.catalogVersion = cat.catalogVersion
        let overlay = catalogService.getUserOverlay()
        self.customItemsCount = overlay.giftCombos.count + overlay.coupleItems.count +
            overlay.diningSpots.count + overlay.outingTrends.count + overlay.milestones.count
    }

    public func refreshRecommendations(dossier: PartnerDossier, isEnglish: Bool) {
        let query = CatalogRecommendationQuery(
            marketCode: selectedMarket,
            dossier: dossier,
            budgetTier: selectedBudgetTier,
            recipient: selectedRecipient,
            flowerTypeId: selectedFlowerTypeId,
            searchQuery: searchQuery,
            isEnglish: isEnglish,
            limit: 25
        )

        self.scoredCombos = catalogService.recommendGiftCombos(query: query)
        self.scoredCoupleItems = catalogService.recommendCoupleItems(query: query)
        self.scoredDiningSpots = catalogService.recommendDiningSpots(query: query)
        self.scoredOutings = catalogService.recommendOutingTrends(query: query)
        self.filteredMilestones = catalogService.filterMilestones(
            marketCode: selectedMarket,
            kind: nil,
            searchQuery: searchQuery
        )
        refreshCatalogStats()
    }

    // MARK: - Key Management

    public func saveKey(_ raw: String) throws {
        try keyStore.saveKey(raw)
        keyStore.saveSelectedModelId(selectedModelId)
        refreshKeyStatus()
    }

    public func clearKey() throws {
        try keyStore.clearKey()
        testResult = nil
        refreshKeyStatus()
    }

    public func testConnection() async {
        guard let key = keyStore.readKey(), !key.isEmpty else {
            testResult = ByokTestResult(
                success: false,
                modelId: selectedModelId,
                errorCode: .emptyKey,
                messageVi: "Chưa nhập khóa API Gemini",
                messageEn: "API key is empty"
            )
            return
        }

        isTestingKey = true
        let res = await directGeminiApi.testConnection(apiKey: key, modelId: selectedModelId)
        self.testResult = res
        self.isTestingKey = false
        if res.success {
            keyStore.markVerified(epochMs: Int64(Date().timeIntervalSince1970 * 1000))
        }
    }

    // MARK: - Interactive Assistant

    public func askAssistant(prompt: String, dossier: PartnerDossier, loveDays: Int, occasionTitle: String, isEnglish: Bool) async throws {
        guard let key = keyStore.readKey(), !key.isEmpty else {
            throw NSError(domain: "CatalogAndGeminiState", code: 401, userInfo: [NSLocalizedDescriptionKey: isEnglish ? "Please configure your Gemini API key in Settings" : "Vui lòng cài đặt khóa API Gemini trong Cài đặt"])
        }

        isAskingAssistant = true
        chatHistory.append(GeminiChatTurn(role: "user", text: prompt))

        let req = GeminiQaRequest(
            question: prompt,
            marketCode: selectedMarket,
            dossier: dossier,
            loveDays: loveDays,
            occasionTitle: occasionTitle,
            isEnglish: isEnglish,
            history: chatHistory
        )

        do {
            let resp = try await directGeminiApi.askLoveAssistant(apiKey: key, modelId: selectedModelId, request: req)
            self.lastAssistantResponse = resp
            self.chatHistory.append(GeminiChatTurn(role: "model", text: resp.answerMarkdown))
            self.isAskingAssistant = false
        } catch {
            self.isAskingAssistant = false
            throw error
        }
    }

    public func saveSuggestionToCatalog(_ suggestion: GeminiSuggestedCatalogItem) {
        catalogService.saveSuggestion(suggestion)
        savedSuggestionIds.insert(suggestion.suggestionId)
        refreshCatalogStats()
    }

    public func directGeminiAdviceIfConfigured(request: GiftAdviceRequest) async -> AiGiftAdviceBundle? {
        guard let key = keyStore.readKey(), !key.isEmpty else { return nil }
        return try? await directGeminiApi.generateGiftAdvice(apiKey: key, modelId: selectedModelId, request: request)
    }

    public func importJsonPack(_ raw: String) -> Bool {
        let ok = catalogService.importJsonPack(raw)
        if ok { refreshCatalogStats() }
        return ok
    }
}
