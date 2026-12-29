import Foundation

public protocol FeedbackTransport: Sendable {
    func send(request: URLRequest) async throws -> (statusCode: Int, data: Data)
}

public struct URLSessionFeedbackTransport: FeedbackTransport {
    public init() {}

    public func send(request: URLRequest) async throws -> (statusCode: Int, data: Data) {
        let (data, resp) = try await URLSession.shared.data(for: request)
        let http = resp as? HTTPURLResponse
        return (http?.statusCode ?? 500, data)
    }
}

public actor IosFeedbackService {
    private let transport: any FeedbackTransport
    private let receiptsUrl: URL

    public init(
        directoryURL: URL? = nil,
        transport: any FeedbackTransport = URLSessionFeedbackTransport()
    ) {
        let baseDir = directoryURL ?? FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first!
            .appendingPathComponent("feedback_tickets", isDirectory: true)
        self.receiptsUrl = baseDir.appendingPathComponent("receipts_v1.json")
        self.transport = transport
    }

    public func loadReceipts() -> [FeedbackTicketReceipt] {
        guard let data = try? Data(contentsOf: receiptsUrl),
              let decoded = try? JSONDecoder().decode([FeedbackTicketReceipt].self, from: data) else {
            return []
        }
        return decoded
    }

    private func saveReceipts(_ items: [FeedbackTicketReceipt]) {
        let dir = receiptsUrl.deletingLastPathComponent()
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        if let data = try? JSONEncoder().encode(Array(items.prefix(10))) {
            try? data.write(to: receiptsUrl, options: [.atomic])
        }
    }

    public func submitTicket(
        apiBaseUrl: String,
        request: FeedbackTicketRequest,
        idToken: String? = nil,
        isEnglish: Bool = false
    ) async -> FeedbackSubmitOutcome {
        if let err = request.validationError(isEnglish: isEnglish) {
            return .validationError(err)
        }
        guard let base = validatedBaseUrl(apiBaseUrl) else {
            return .unconfigured
        }
        let url = base.appendingPathComponent("api/v1/feedback")
        var urlReq = URLRequest(url: url)
        urlReq.httpMethod = "POST"
        urlReq.timeoutInterval = 15
        urlReq.setValue("application/json", forHTTPHeaderField: "Content-Type")
        urlReq.setValue("inlove", forHTTPHeaderField: "x-app-id")
        urlReq.setValue(request.idempotencyKey, forHTTPHeaderField: "Idempotency-Key")
        if let idToken, !idToken.isEmpty {
            urlReq.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        }

        guard let body = try? JSONEncoder().encode(request) else {
            return .error(
                code: "ENCODE_ERROR",
                message: isEnglish ? "Unable to prepare ticket." : "Không thể tạo nội dung phiếu.",
                retryable: false
            )
        }
        urlReq.httpBody = body

        do {
            let (status, data) = try await transport.send(request: urlReq)
            let obj = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
            if (200..<300).contains(status),
               let obj,
               (obj["ok"] as? Bool) == true,
               let ticketCode = obj["ticketCode"] as? String,
               !ticketCode.isEmpty {
                let receipt = FeedbackTicketReceipt(
                    id: (obj["id"] as? String) ?? "",
                    ticketCode: ticketCode,
                    status: (obj["status"] as? String) ?? "open",
                    deduplicated: (obj["deduplicated"] as? Bool) ?? false,
                    category: request.category,
                    severity: request.severity,
                    subject: request.subject
                )
                let merged = [receipt] + loadReceipts().filter { $0.ticketCode != receipt.ticketCode }
                saveReceipts(merged)
                return .success(receipt)
            }
            let code = (obj?["error"] as? String) ?? "HTTP_\(status)"
            if status == 429 {
                return .error(
                    code: "RATE_LIMITED",
                    message: isEnglish ? "Too many requests. Try again shortly." : "Bạn gửi quá nhanh. Vui lòng thử lại sau.",
                    retryable: true
                )
            }
            return .error(
                code: code,
                message: isEnglish ? "Unable to submit ticket (\(code))." : "Không thể gửi phiếu (\(code)).",
                retryable: status >= 500
            )
        } catch {
            return .error(
                code: "NETWORK_ERROR",
                message: isEnglish ? "Offline — your draft stays safe. Tap Retry." : "Mất kết nối — nội dung vẫn được giữ để thử lại.",
                retryable: true
            )
        }
    }

    public func lookupTicket(
        apiBaseUrl: String,
        ticketCode rawCode: String,
        idToken: String? = nil,
        isEnglish: Bool = false
    ) async -> FeedbackLookupOutcome {
        let code = rawCode.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        guard code.range(of: #"^TKT-[A-Za-z0-9]{4,16}$"#, options: .regularExpression) != nil else {
            return .invalidCode
        }
        guard let base = validatedBaseUrl(apiBaseUrl) else {
            return .unconfigured
        }
        var comps = URLComponents(url: base.appendingPathComponent("api/v1/feedback"), resolvingAgainstBaseURL: false)
        comps?.queryItems = [URLQueryItem(name: "ticketCode", value: code)]
        guard let url = comps?.url else { return .invalidCode }

        var urlReq = URLRequest(url: url)
        urlReq.httpMethod = "GET"
        urlReq.timeoutInterval = 15
        urlReq.setValue("inlove", forHTTPHeaderField: "x-app-id")
        if let idToken, !idToken.isEmpty {
            urlReq.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        }

        do {
            let (status, data) = try await transport.send(request: urlReq)
            if status == 400 { return .invalidCode }
            if status == 404 { return .notFound }
            if status == 429 {
                return .error(
                    code: "RATE_LIMITED",
                    message: isEnglish ? "Too many lookups. Try again shortly." : "Tra cứu quá nhanh, vui lòng thử lại sau.",
                    retryable: true
                )
            }
            guard (200..<300).contains(status),
                  let decoded = try? JSONDecoder().decode(FeedbackTicketStatus.self, from: data) else {
                return .error(
                    code: "HTTP_\(status)",
                    message: isEnglish ? "Unable to check status." : "Không thể tra cứu trạng thái.",
                    retryable: status >= 500
                )
            }
            let updated = loadReceipts().map { item -> FeedbackTicketReceipt in
                var copy = item
                if copy.ticketCode.caseInsensitiveCompare(decoded.ticketCode) == .orderedSame {
                    copy.status = decoded.status
                }
                return copy
            }
            saveReceipts(updated)
            return .success(decoded)
        } catch {
            return .error(
                code: "NETWORK_ERROR",
                message: isEnglish ? "Offline — unable to refresh status." : "Đang ngoại tuyến — không thể làm mới.",
                retryable: true
            )
        }
    }

    private func validatedBaseUrl(_ raw: String) -> URL? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let url = URL(string: trimmed),
              url.scheme?.lowercased() == "https" else {
            return nil
        }
        return url
    }
}
