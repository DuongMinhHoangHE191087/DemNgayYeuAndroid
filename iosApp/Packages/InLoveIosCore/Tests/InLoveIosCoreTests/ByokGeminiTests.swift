import XCTest
@testable import InLoveIosCore

private struct MockNetworkTransport: DirectGeminiNetworkTransport {
    let handler: @Sendable (URLRequest) async throws -> (Data, HTTPURLResponse)

    func execute(request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        try await handler(request)
    }
}

final class ByokGeminiTests: XCTestCase {

    func testGeminiApiKeyMasking() {
        XCTAssertEqual(GeminiModelCatalog.maskApiKey(nil), "")
        XCTAssertEqual(GeminiModelCatalog.maskApiKey(""), "")
        XCTAssertEqual(GeminiModelCatalog.maskApiKey("   "), "")
        XCTAssertEqual(GeminiModelCatalog.maskApiKey("short"), "••••")
        XCTAssertEqual(GeminiModelCatalog.maskApiKey("AIzaSyD1234567890"), "AIza••••7890")
    }

    func testModelSanitization() {
        XCTAssertEqual(GeminiModelCatalog.sanitizeModelId(""), "gemini-2.5-flash")
        XCTAssertEqual(GeminiModelCatalog.sanitizeModelId("gemini-2.5-pro"), "gemini-2.5-pro")
        XCTAssertEqual(GeminiModelCatalog.sanitizeModelId("gemini-3.0-preview"), "gemini-3.0-preview")
        XCTAssertEqual(GeminiModelCatalog.sanitizeModelId("bad/model!id"), "gemini-2.5-flash")
    }

    func testInMemoryKeyStoreOperations() throws {
        let store = InMemoryGeminiKeyStore()
        XCTAssertFalse(store.hasKey())
        XCTAssertNil(store.readKey())
        XCTAssertEqual(store.maskedPreview(), "")

        try store.saveKey("AIzaSyD-SecretKey-1234")
        XCTAssertTrue(store.hasKey())
        XCTAssertEqual(store.readKey(), "AIzaSyD-SecretKey-1234")
        XCTAssertEqual(store.maskedPreview(), "AIza••••1234")

        store.saveSelectedModelId("gemini-2.5-pro")
        XCTAssertEqual(store.selectedModelId(), "gemini-2.5-pro")

        store.markVerified(epochMs: 1700000000000)
        XCTAssertEqual(store.lastVerifiedEpochMs(), 1700000000000)

        try store.clearKey()
        XCTAssertFalse(store.hasKey())
        XCTAssertNil(store.readKey())
        XCTAssertEqual(store.lastVerifiedEpochMs(), 0)
    }

    func testDirectGeminiApiHeadersAndNoUrlQueryKey() async throws {
        let capturedRequest = CapturedRequestBox()

        let mockTransport = MockNetworkTransport { req in
            capturedRequest.set(req)
            let responseData = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [{"text": "{\\"status\\":\\"ok\\"}"}]
                  }
                }
              ]
            }
            """.data(using: .utf8)!
            let http = HTTPURLResponse(url: req.url!, statusCode: 200, httpVersion: nil, headerFields: nil)!
            return (responseData, http)
        }

        let api = DirectGeminiApiService(transport: mockTransport)
        let testKey = "AIzaSyD-SuperSecret-9999"
        let result = await api.testConnection(apiKey: testKey, modelId: "gemini-2.5-flash")

        XCTAssertTrue(result.success)

        let sentReq = capturedRequest.get()
        XCTAssertNotNil(sentReq)

        // NON-NEGOTIABLE SECURITY AUDIT ASSERTIONS:
        // 1. API key MUST NOT appear in URL query string (?key=)
        let urlStr = sentReq?.url?.absoluteString ?? ""
        XCTAssertFalse(urlStr.contains("?key="), "FORBIDDEN: API key leaked in URL query")
        XCTAssertFalse(urlStr.contains(testKey), "FORBIDDEN: API key found in URL")

        // 2. Header-only x-goog-api-key MUST match
        let authHeader = sentReq?.value(forHTTPHeaderField: "x-goog-api-key")
        XCTAssertEqual(authHeader, testKey)
    }
}

private final class CapturedRequestBox: @unchecked Sendable {
    private var request: URLRequest?
    private let lock = NSLock()

    func set(_ req: URLRequest) {
        lock.lock()
        defer { lock.unlock() }
        self.request = req
    }

    func get() -> URLRequest? {
        lock.lock()
        defer { lock.unlock() }
        return request
    }
}
