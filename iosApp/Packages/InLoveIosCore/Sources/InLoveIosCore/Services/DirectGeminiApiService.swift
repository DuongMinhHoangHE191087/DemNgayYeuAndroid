import Foundation

public protocol DirectGeminiNetworkTransport: Sendable {
    func execute(request: URLRequest) async throws -> (Data, HTTPURLResponse)
}

public struct UrlSessionGeminiTransport: DirectGeminiNetworkTransport {
    private let session: URLSession

    public init(session: URLSession? = nil) {
        if let session {
            self.session = session
        } else {
            let config = URLSessionConfiguration.ephemeral
            config.timeoutIntervalForRequest = 35
            config.timeoutIntervalForResource = 60
            config.requestCachePolicy = .reloadIgnoringLocalAndRemoteCacheData
            config.httpShouldSetCookies = false
            self.session = URLSession(configuration: config)
        }
    }

    public func execute(request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let (data, response) = try await session.data(for: request)
        guard let http = response as? HTTPURLResponse else {
            throw NSError(domain: "DirectGeminiApiService", code: -2, userInfo: [NSLocalizedDescriptionKey: "Non-HTTP response"])
        }
        return (data, http)
    }
}

public final class DirectGeminiApiService: Sendable {
    private let transport: DirectGeminiNetworkTransport

    public init(transport: DirectGeminiNetworkTransport = UrlSessionGeminiTransport()) {
        self.transport = transport
    }

    public func buildEndpointUrl(modelId: String) -> URL {
        let clean = GeminiModelCatalog.sanitizeModelId(modelId)
        let str = "https://generativelanguage.googleapis.com/v1beta/models/\(clean):generateContent"
        return URL(string: str)!
    }

    public func testConnection(apiKey: String, modelId: String) async -> ByokTestResult {
        let trimmedKey = apiKey.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedKey.isEmpty else {
            return ByokTestResult(
                success: false,
                modelId: modelId,
                errorCode: .emptyKey,
                messageVi: "Chưa nhập khóa API Gemini",
                messageEn: "API key is empty"
            )
        }

        let url = buildEndpointUrl(modelId: modelId)
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue(trimmedKey, forHTTPHeaderField: "x-goog-api-key")

        let testBody = """
        {
          "contents": [{"parts": [{"text": "Reply with valid JSON: {\\"status\\":\\"ok\\"}"}]}],
          "generationConfig": {
            "responseMimeType": "application/json",
            "maxOutputTokens": 32
          }
        }
        """
        req.httpBody = Data(testBody.utf8)

        let start = Date()
        do {
            let (data, http) = try await transport.execute(request: req)
            let latency = Int64(Date().timeIntervalSince(start) * 1000)

            if http.statusCode == 200 {
                return ByokTestResult(
                    success: true,
                    modelId: modelId,
                    latencyMs: latency,
                    errorCode: nil,
                    messageVi: "Kết nối Google Gemini thành công (\(latency)ms)",
                    messageEn: "Connected to Google Gemini successfully (\(latency)ms)"
                )
            } else {
                return mapHttpError(status: http.statusCode, modelId: modelId, latencyMs: latency, rawData: data)
            }
        } catch {
            let latency = Int64(Date().timeIntervalSince(start) * 1000)
            return ByokTestResult(
                success: false,
                modelId: modelId,
                latencyMs: latency,
                errorCode: .networkError,
                messageVi: "Lỗi mạng khi kết nối Gemini: \(error.localizedDescription)",
                messageEn: "Network error connecting to Gemini: \(error.localizedDescription)"
            )
        }
    }

    public func askLoveAssistant(apiKey: String, modelId: String, request: GeminiQaRequest) async throws -> GeminiQaResponse {
        let trimmedKey = apiKey.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedKey.isEmpty else {
            throw NSError(domain: "DirectGeminiApiService", code: 401, userInfo: [NSLocalizedDescriptionKey: "Empty API key"])
        }

        let url = buildEndpointUrl(modelId: modelId)
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue(trimmedKey, forHTTPHeaderField: "x-goog-api-key")

        let promptJson = buildInteractiveQaRequestBody(request: request)
        req.httpBody = Data(promptJson.utf8)

        let (data, http) = try await transport.execute(request: req)
        guard http.statusCode == 200 else {
            let errResult = mapHttpError(status: http.statusCode, modelId: modelId, latencyMs: 0, rawData: data)
            throw NSError(domain: "DirectGeminiApiService", code: http.statusCode, userInfo: [NSLocalizedDescriptionKey: request.isEnglish ? errResult.messageEn : errResult.messageVi])
        }

        return parseInteractiveQaResponse(data: data, modelId: modelId, nowEpochMs: Int64(Date().timeIntervalSince1970 * 1000))
    }

    public func generateGiftAdvice(apiKey: String, modelId: String, request: GiftAdviceRequest) async throws -> AiGiftAdviceBundle {
        let trimmedKey = apiKey.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedKey.isEmpty else {
            throw NSError(domain: "DirectGeminiApiService", code: 401, userInfo: [NSLocalizedDescriptionKey: "Empty API key"])
        }

        let url = buildEndpointUrl(modelId: modelId)
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue(trimmedKey, forHTTPHeaderField: "x-goog-api-key")

        let bodyJson = buildGiftAdviceRequestBody(request: request)
        req.httpBody = Data(bodyJson.utf8)

        let (data, http) = try await transport.execute(request: req)
        guard http.statusCode == 200 else {
            let errResult = mapHttpError(status: http.statusCode, modelId: modelId, latencyMs: 0, rawData: data)
            throw NSError(domain: "DirectGeminiApiService", code: http.statusCode, userInfo: [NSLocalizedDescriptionKey: request.isEnglish ? errResult.messageEn : errResult.messageVi])
        }

        return parseGiftAdviceResponse(data: data, request: request)
    }

    // MARK: - Request Builders

    private func buildInteractiveQaRequestBody(request: GeminiQaRequest) -> String {
        let cleanPrompt = escapeJsonString(request.question)
        let market = escapeJsonString(request.marketCode)
        let langInstruction = request.isEnglish ? "Write answers in warm English." : "Trả lời bằng tiếng Việt tình cảm, ấm áp, tinh tế."
        let systemInstruction = """
        You are InLove AI Assistant, an empathetic relationship concierge.
        Context: market=\(market), loveDays=\(request.loveDays), occasion=\(escapeJsonString(request.occasionTitle)).
        \(langInstruction)
        Always return a valid JSON object with the exact schema:
        {
          "answerMarkdown": "warm markdown answer with advice, tips, empathy",
          "followUpPrompts": ["short prompt 1", "short prompt 2", "short prompt 3"],
          "suggestions": [
            {
              "suggestionId": "sug_1",
              "kind": "GIFT_COMBO",
              "giftCombo": {
                "id": "ai_combo_1",
                "title": {"vi": "...", "en": "..."},
                "summary": {"vi": "...", "en": "..."},
                "budgetTier": "MID_300K_800K",
                "minVnd": 350000,
                "maxVnd": 600000,
                "components": [{"vi": "...", "en": "..."}],
                "whyItWorks": {"vi": "...", "en": "..."},
                "prepTips": {"vi": "...", "en": "..."}
              }
            }
          ]
        }
        """

        var contentsArray: [[String: Any]] = []
        for turn in request.history.suffix(6) {
            contentsArray.append([
                "role": turn.role == "model" ? "model" : "user",
                "parts": [["text": turn.text]]
            ])
        }
        contentsArray.append([
            "role": "user",
            "parts": [["text": cleanPrompt]]
        ])

        let payload: [String: Any] = [
            "systemInstruction": [
                "parts": [["text": systemInstruction]]
            ],
            "contents": contentsArray,
            "generationConfig": [
                "responseMimeType": "application/json",
                "temperature": 0.7,
                "maxOutputTokens": 2048
            ]
        ]

        if let data = try? JSONSerialization.data(withJSONObject: payload, options: []),
           let str = String(data: data, encoding: .utf8) {
            return str
        }
        return "{}"
    }

    private func buildGiftAdviceRequestBody(request: GiftAdviceRequest) -> String {
        let lang = request.isEnglish ? "English" : "Tiếng Việt"
        let prompt = """
        Generate romance anniversary gift recommendations for a couple in market \(request.region).
        Tone: \(request.tone.rawValue). Days together: \(request.daysTogether).
        Occasion: \(request.occasionTitle).
        Language: \(lang).
        Respond strictly with JSON schema matching AiGiftAdviceBundle:
        {
          "recommendations": [
            {
              "id": "rec_1",
              "title": "...",
              "category": "...",
              "priceRangeLabel": "...",
              "estimatedMinVnd": 300000,
              "estimatedMaxVnd": 700000,
              "matchScore": 95,
              "reason": "...",
              "preparationPlan": "...",
              "personalizationHint": "...",
              "culturalCaution": null,
              "matchedInterests": [],
              "matchedLoveLanguages": [],
              "whereToFind": "...",
              "leadTimeDays": 2
            }
          ],
          "loveNotes": [
            {
              "id": "note_1",
              "tone": "\(request.tone.rawValue)",
              "quote": "...",
              "context": "..."
            }
          ],
          "prepTimeline": [
            {
              "id": "tl_1",
              "daysBefore": 3,
              "actionTitle": "...",
              "detail": "..."
            }
          ],
          "tabooWarnings": []
        }
        """

        let payload: [String: Any] = [
            "contents": [
                ["role": "user", "parts": [["text": prompt]]]
            ],
            "generationConfig": [
                "responseMimeType": "application/json",
                "temperature": 0.7,
                "maxOutputTokens": 2048
            ]
        ]

        if let data = try? JSONSerialization.data(withJSONObject: payload, options: []),
           let str = String(data: data, encoding: .utf8) {
            return str
        }
        return "{}"
    }

    // MARK: - Response Parsing

    private func extractCandidateText(data: Data) -> String? {
        guard let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
              let candidates = obj["candidates"] as? [[String: Any]],
              let first = candidates.first,
              let content = first["content"] as? [String: Any],
              let parts = content["parts"] as? [[String: Any]],
              let firstPart = parts.first,
              let text = firstPart["text"] as? String else {
            return nil
        }
        return stripMarkdownFence(text)
    }

    private func stripMarkdownFence(_ text: String) -> String {
        var trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.hasPrefix("```json") {
            trimmed = String(trimmed.dropFirst(7))
        } else if trimmed.hasPrefix("```") {
            trimmed = String(trimmed.dropFirst(3))
        }
        if trimmed.hasSuffix("```") {
            trimmed = String(trimmed.dropLast(3))
        }
        return trimmed.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func parseInteractiveQaResponse(data: Data, modelId: String, nowEpochMs: Int64) -> GeminiQaResponse {
        guard let text = extractCandidateText(data: data),
              let innerData = text.data(using: .utf8),
              let json = try? JSONSerialization.jsonObject(with: innerData) as? [String: Any] else {
            let fallbackText = (try? JSONDecoder().decode(String.self, from: data)) ?? "Không thể phân tích câu trả lời từ Gemini."
            return GeminiQaResponse(answerMarkdown: fallbackText, modelUsed: modelId)
        }

        let answer = (json["answerMarkdown"] as? String) ?? ""
        let followUps = (json["followUpPrompts"] as? [String]) ?? []

        var suggestions: [GeminiSuggestedCatalogItem] = []
        if let rawSuggestions = json["suggestions"] as? [[String: Any]] {
            for (idx, sugDict) in rawSuggestions.enumerated() {
                let kindRaw = (sugDict["kind"] as? String) ?? "GIFT_COMBO"
                let kind = GeminiSuggestionKind(rawValue: kindRaw) ?? .giftCombo
                let sugId = (sugDict["suggestionId"] as? String) ?? "sug_\(nowEpochMs)_\(idx)"

                var item = GeminiSuggestedCatalogItem(suggestionId: sugId, kind: kind)
                if let gcDict = sugDict["giftCombo"] as? [String: Any],
                   let gcData = try? JSONSerialization.data(withJSONObject: gcDict),
                   let gc = try? JSONDecoder().decode(GiftComboItem.self, from: gcData) {
                    item.giftCombo = gc
                } else if let ciDict = sugDict["coupleItem"] as? [String: Any],
                          let ciData = try? JSONSerialization.data(withJSONObject: ciDict),
                          let ci = try? JSONDecoder().decode(CoupleItemEntry.self, from: ciData) {
                    item.coupleItem = ci
                } else if let dsDict = sugDict["diningSpot"] as? [String: Any],
                          let dsData = try? JSONSerialization.data(withJSONObject: dsDict),
                          let ds = try? JSONDecoder().decode(DiningSpotIdea.self, from: dsData) {
                    item.diningSpot = ds
                } else if let otDict = sugDict["outingTrend"] as? [String: Any],
                          let otData = try? JSONSerialization.data(withJSONObject: otDict),
                          let ot = try? JSONDecoder().decode(OutingTrendIdea.self, from: otData) {
                    item.outingTrend = ot
                }
                suggestions.append(item)
            }
        }

        return GeminiQaResponse(
            answerMarkdown: answer,
            suggestions: suggestions,
            followUpPrompts: followUps,
            modelUsed: modelId
        )
    }

    private func parseGiftAdviceResponse(data: Data, request: GiftAdviceRequest) -> AiGiftAdviceBundle {
        if let text = extractCandidateText(data: data),
           let innerData = text.data(using: .utf8),
           let partial = try? JSONDecoder().decode(PartialGiftBundle.self, from: innerData) {
            return AiGiftAdviceBundle(
                generatedAtEpochMs: Int64(Date().timeIntervalSince1970 * 1000),
                recommendations: partial.recommendations ?? [],
                loveNotes: partial.loveNotes ?? [],
                prepTimeline: partial.prepTimeline ?? [],
                tabooWarnings: partial.tabooWarnings ?? [],
                source: .byokDirectGemini,
                usedFreeAllowance: false,
                remainingFreeAllowance: nil
            )
        }

        // Fallback
        return AiGiftAdviceBundle(
            generatedAtEpochMs: Int64(Date().timeIntervalSince1970 * 1000),
            recommendations: [],
            loveNotes: [],
            prepTimeline: [],
            tabooWarnings: [],
            source: .byokDirectGemini,
            usedFreeAllowance: false,
            remainingFreeAllowance: nil
        )
    }

    private func mapHttpError(status: Int, modelId: String, latencyMs: Int64, rawData: Data) -> ByokTestResult {
        let code: ByokErrorCode
        let vi: String
        let en: String

        switch status {
        case 400:
            code = .invalidKeyOrPermission
            vi = "Yêu cầu không hợp lệ hoặc khóa API chưa đúng định dạng"
            en = "Bad request or malformed API key"
        case 401, 403:
            code = .invalidKeyOrPermission
            vi = "Khóa API không có quyền truy cập Gemini hoặc bị từ chối"
            en = "API key unauthorized or lacking Gemini permissions"
        case 404:
            code = .modelNotFound
            vi = "Mô hình '\(modelId)' không tồn tại hoặc chưa hỗ trợ vùng này"
            en = "Model '\(modelId)' not found or unavailable in this region"
        case 429:
            code = .rateLimited
            vi = "Đã vượt hạn mức gọi API (Rate limit), vui lòng chờ giây lát"
            en = "Gemini rate limit exceeded, please retry shortly"
        case 500...599:
            code = .networkError
            vi = "Máy chủ Google Gemini đang bận (HTTP \(status)), vui lòng thử lại"
            en = "Google Gemini service error (HTTP \(status)), retry shortly"
        default:
            code = .unknown
            vi = "Lỗi kết nối Gemini (HTTP \(status))"
            en = "Gemini connection error (HTTP \(status))"
        }

        return ByokTestResult(
            success: false,
            modelId: modelId,
            latencyMs: latencyMs,
            errorCode: code,
            messageVi: vi,
            messageEn: en
        )
    }

    private func escapeJsonString(_ text: String) -> String {
        text.replacingOccurrences(of: "\\", with: "\\\\")
            .replacingOccurrences(of: "\"", with: "\\\"")
            .replacingOccurrences(of: "\n", with: "\\n")
            .replacingOccurrences(of: "\r", with: "\\r")
            .replacingOccurrences(of: "\t", with: "\\t")
    }
}

private struct PartialGiftBundle: Codable {
    let recommendations: [RichGiftRecommendation]?
    let loveNotes: [PersonalizedLoveNote]?
    let prepTimeline: [PrepTimelineStep]?
    let tabooWarnings: [String]?
}
