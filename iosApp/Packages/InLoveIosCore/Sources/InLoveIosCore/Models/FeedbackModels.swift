import Foundation

public enum FeedbackCategory: String, CaseIterable, Codable, Sendable {
    case bug
    case feature
    case billing
    case account
    case other

    public func label(isEnglish: Bool) -> String {
        switch self {
        case .bug: return isEnglish ? "Bug" : "Báo lỗi"
        case .feature: return isEnglish ? "Feature" : "Góp ý"
        case .billing: return isEnglish ? "Billing / Pro" : "Gói Pro"
        case .account: return isEnglish ? "Account / Sync" : "Tài khoản"
        case .other: return isEnglish ? "Other" : "Khác"
        }
    }
}

public enum FeedbackSeverity: String, CaseIterable, Codable, Sendable {
    case low
    case medium
    case high
    case critical

    public func label(isEnglish: Bool) -> String {
        switch self {
        case .low: return isEnglish ? "Low" : "Thấp"
        case .medium: return isEnglish ? "Medium" : "Trung bình"
        case .high: return isEnglish ? "High" : "Cao"
        case .critical: return isEnglish ? "Critical" : "Nghiêm trọng"
        }
    }
}

public struct FeedbackTicketRequest: Codable, Equatable, Sendable {
    public var category: FeedbackCategory
    public var severity: FeedbackSeverity
    public var subject: String
    public var message: String
    public var email: String
    public var supportCode: String
    public var platform: String
    public var appVersion: String
    public var osVersion: String
    public var deviceModel: String
    public var screenName: String
    public var diagnostics: [String: String]
    public var idempotencyKey: String

    public init(
        category: FeedbackCategory = .bug,
        severity: FeedbackSeverity = .medium,
        subject: String = "",
        message: String,
        email: String = "",
        supportCode: String = "",
        platform: String = "ios",
        appVersion: String = "1.1.0",
        osVersion: String = "",
        deviceModel: String = "",
        screenName: String = "SettingsView",
        diagnostics: [String: String] = [:],
        idempotencyKey: String = FeedbackTicketRequest.generateIdempotencyKey()
    ) {
        self.category = category
        self.severity = severity
        self.subject = String(subject.trimmingCharacters(in: .whitespacesAndNewlines).prefix(120))
        self.message = String(message.trimmingCharacters(in: .whitespacesAndNewlines).prefix(4000))
        self.email = String(email.trimmingCharacters(in: .whitespacesAndNewlines).prefix(160))
        self.supportCode = String(supportCode.trimmingCharacters(in: .whitespacesAndNewlines).prefix(16))
        self.platform = platform
        self.appVersion = String(appVersion.prefix(32))
        self.osVersion = String(osVersion.prefix(64))
        self.deviceModel = String(deviceModel.prefix(96))
        self.screenName = String(screenName.prefix(96))
        self.diagnostics = Dictionary(uniqueKeysWithValues: diagnostics.prefix(30).map { ($0.key, String($0.value.prefix(240))) })
        self.idempotencyKey = FeedbackTicketRequest.sanitizeIdempotencyKey(idempotencyKey)
    }

    public func validationError(isEnglish: Bool) -> String? {
        let trimmed = message.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.count < 5 {
            return isEnglish ? "Please enter at least 5 characters." : "Vui lòng mô tả ít nhất 5 ký tự."
        }
        if !email.isEmpty {
            let valid = email.range(of: #"^[^\s@]+@[^\s@]+\.[^\s@]+$"#, options: .regularExpression) != nil
            if !valid {
                return isEnglish ? "Please enter a valid contact email." : "Email liên hệ chưa đúng định dạng."
            }
        }
        return nil
    }

    public static func generateIdempotencyKey() -> String {
        "inlove-" + UUID().uuidString.replacingOccurrences(of: "-", with: "").lowercased().prefix(20)
    }

    public static func sanitizeIdempotencyKey(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        let valid = trimmed.range(of: #"^[A-Za-z0-9._:-]{8,128}$"#, options: .regularExpression) != nil
        return valid ? trimmed : generateIdempotencyKey()
    }
}

public struct FeedbackTicketReceipt: Codable, Equatable, Identifiable, Sendable {
    public var id: String
    public var ticketCode: String
    public var status: String
    public var deduplicated: Bool
    public var category: FeedbackCategory
    public var severity: FeedbackSeverity
    public var subject: String

    public init(
        id: String,
        ticketCode: String,
        status: String,
        deduplicated: Bool = false,
        category: FeedbackCategory = .bug,
        severity: FeedbackSeverity = .medium,
        subject: String = ""
    ) {
        self.id = id
        self.ticketCode = ticketCode
        self.status = status
        self.deduplicated = deduplicated
        self.category = category
        self.severity = severity
        self.subject = subject
    }
}

public struct FeedbackTicketStatus: Codable, Equatable, Sendable {
    public var ticketCode: String
    public var category: String
    public var severity: String
    public var status: String
    public var createdAt: String
    public var updatedAt: String
    public var hasAdminResponse: Bool

    public init(
        ticketCode: String,
        category: String,
        severity: String,
        status: String,
        createdAt: String,
        updatedAt: String,
        hasAdminResponse: Bool
    ) {
        self.ticketCode = ticketCode
        self.category = category
        self.severity = severity
        self.status = status
        self.createdAt = createdAt
        self.updatedAt = updatedAt
        self.hasAdminResponse = hasAdminResponse
    }
}

public enum FeedbackSubmitOutcome: Equatable, Sendable {
    case success(FeedbackTicketReceipt)
    case validationError(String)
    case error(code: String, message: String, retryable: Bool)
    case unconfigured
}

public enum FeedbackLookupOutcome: Equatable, Sendable {
    case success(FeedbackTicketStatus)
    case invalidCode
    case notFound
    case error(code: String, message: String, retryable: Bool)
    case unconfigured
}
