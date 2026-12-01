import Foundation
import Security

public protocol GeminiApiKeyStoring: Sendable {
    func hasKey() -> Bool
    func readKey() -> String?
    func saveKey(_ rawKey: String) throws
    func clearKey() throws
    func selectedModelId() -> String
    func saveSelectedModelId(_ modelId: String)
    func lastVerifiedEpochMs() -> Int64
    func markVerified(epochMs: Int64)
    func maskedPreview() -> String
}

public final class LocalGeminiKeychainStore: GeminiApiKeyStoring, @unchecked Sendable {
    private let service: String
    private let account: String
    private let modelDefaultsKey = "inlove_byok_gemini_model_id"
    private let verifiedDefaultsKey = "inlove_byok_gemini_verified_epoch_ms"
    private let lock = NSLock()

    public init(
        service: String = "com.aistudio.inlove.byok.gemini",
        account: String = "gemini_api_key"
    ) {
        self.service = service
        self.account = account
    }

    public func hasKey() -> Bool {
        return readKey() != nil
    }

    public func readKey() -> String? {
        lock.lock()
        defer { lock.unlock() }

        var query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: kCFBooleanTrue as Any,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        #if !os(macOS)
        query[kSecAttrSynchronizable as String] = kCFBooleanFalse
        #endif

        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)
        guard status == errSecSuccess, let data = item as? Data else {
            return nil
        }
        let key = String(data: data, encoding: .utf8)?.trimmingCharacters(in: .whitespacesAndNewlines)
        return (key?.isEmpty == false) ? key : nil
    }

    public func saveKey(_ rawKey: String) throws {
        lock.lock()
        defer { lock.unlock() }

        let trimmed = rawKey.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            try deleteInternal()
            return
        }
        guard let data = trimmed.data(using: .utf8) else {
            throw NSError(domain: "LocalGeminiKeychainStore", code: -1, userInfo: [NSLocalizedDescriptionKey: "Invalid key encoding"])
        }

        // Try update first
        var query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        #if !os(macOS)
        query[kSecAttrSynchronizable as String] = kCFBooleanFalse
        #endif

        let updateAttributes: [String: Any] = [
            kSecValueData as String: data
        ]

        let updateStatus = SecItemUpdate(query as CFDictionary, updateAttributes as CFDictionary)
        if updateStatus == errSecItemNotFound {
            // Add new
            var addQuery: [String: Any] = [
                kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: service,
                kSecAttrAccount as String: account,
                kSecValueData as String: data,
                kSecAttrAccessible as String: kSecAttrAccessibleWhenUnlockedThisDeviceOnly
            ]
            #if !os(macOS)
            addQuery[kSecAttrSynchronizable as String] = kCFBooleanFalse
            #endif
            let addStatus = SecItemAdd(addQuery as CFDictionary, nil)
            guard addStatus == errSecSuccess else {
                throw NSError(domain: "LocalGeminiKeychainStore", code: Int(addStatus), userInfo: [NSLocalizedDescriptionKey: "Keychain add error \(addStatus)"])
            }
        } else if updateStatus != errSecSuccess {
            throw NSError(domain: "LocalGeminiKeychainStore", code: Int(updateStatus), userInfo: [NSLocalizedDescriptionKey: "Keychain update error \(updateStatus)"])
        }
    }

    public func clearKey() throws {
        lock.lock()
        defer { lock.unlock() }
        try deleteInternal()
        UserDefaults.standard.removeObject(forKey: verifiedDefaultsKey)
    }

    private func deleteInternal() throws {
        var query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        #if !os(macOS)
        query[kSecAttrSynchronizable as String] = kCFBooleanFalse
        #endif
        let status = SecItemDelete(query as CFDictionary)
        if status != errSecSuccess && status != errSecItemNotFound {
            throw NSError(domain: "LocalGeminiKeychainStore", code: Int(status), userInfo: [NSLocalizedDescriptionKey: "Keychain delete error \(status)"])
        }
    }

    public func selectedModelId() -> String {
        let stored = UserDefaults.standard.string(forKey: modelDefaultsKey)
        return GeminiModelCatalog.sanitizeModelId(stored ?? GeminiModelCatalog.defaultModelId)
    }

    public func saveSelectedModelId(_ modelId: String) {
        let clean = GeminiModelCatalog.sanitizeModelId(modelId)
        UserDefaults.standard.set(clean, forKey: modelDefaultsKey)
    }

    public func lastVerifiedEpochMs() -> Int64 {
        return Int64(UserDefaults.standard.double(forKey: verifiedDefaultsKey))
    }

    public func markVerified(epochMs: Int64) {
        UserDefaults.standard.set(Double(epochMs), forKey: verifiedDefaultsKey)
    }

    public func maskedPreview() -> String {
        return GeminiModelCatalog.maskApiKey(readKey())
    }
}

public final class InMemoryGeminiKeyStore: GeminiApiKeyStoring, @unchecked Sendable {
    private var key: String?
    private var modelId: String = GeminiModelCatalog.defaultModelId
    private var verifiedEpoch: Int64 = 0
    private let lock = NSLock()

    public init(initialKey: String? = nil, initialModel: String = GeminiModelCatalog.defaultModelId) {
        self.key = initialKey
        self.modelId = initialModel
    }

    public func hasKey() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return key != nil && key?.isEmpty == false
    }

    public func readKey() -> String? {
        lock.lock()
        defer { lock.unlock() }
        return key
    }

    public func saveKey(_ rawKey: String) throws {
        lock.lock()
        defer { lock.unlock() }
        let trimmed = rawKey.trimmingCharacters(in: .whitespacesAndNewlines)
        self.key = trimmed.isEmpty ? nil : trimmed
    }

    public func clearKey() throws {
        lock.lock()
        defer { lock.unlock() }
        self.key = nil
        self.verifiedEpoch = 0
    }

    public func selectedModelId() -> String {
        lock.lock()
        defer { lock.unlock() }
        return modelId
    }

    public func saveSelectedModelId(_ modelId: String) {
        lock.lock()
        defer { lock.unlock() }
        self.modelId = GeminiModelCatalog.sanitizeModelId(modelId)
    }

    public func lastVerifiedEpochMs() -> Int64 {
        lock.lock()
        defer { lock.unlock() }
        return verifiedEpoch
    }

    public func markVerified(epochMs: Int64) {
        lock.lock()
        defer { lock.unlock() }
        self.verifiedEpoch = epochMs
    }

    public func maskedPreview() -> String {
        lock.lock()
        defer { lock.unlock() }
        return GeminiModelCatalog.maskApiKey(key)
    }
}
