import XCTest
@testable import InLoveIosCore

private final class StubFeedbackTransport: FeedbackTransport, @unchecked Sendable {
    var nextStatus = 201
    var nextData = Data()
    var lastAppId: String?
    var lastIdempotencyKey: String?

    func send(request: URLRequest) async throws -> (statusCode: Int, data: Data) {
        lastAppId = request.value(forHTTPHeaderField: "x-app-id")
        lastIdempotencyKey = request.value(forHTTPHeaderField: "Idempotency-Key")
        return (nextStatus, nextData)
    }
}

final class FeedbackServiceTests: XCTestCase {
    func testSubmitTicketValidatesShortMessageAndParsesReceipt() async throws {
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        let transport = StubFeedbackTransport()
        let service = IosFeedbackService(directoryURL: dir, transport: transport)

        let bad = await service.submitTicket(
            apiBaseUrl: "https://api.example.com",
            request: FeedbackTicketRequest(message: "hi"),
            isEnglish: true
        )
        if case .validationError = bad {} else { XCTFail("Expected validationError") }

        transport.nextStatus = 201
        transport.nextData = try JSONSerialization.data(withJSONObject: [
            "ok": true,
            "id": "fb-ios-1",
            "ticketCode": "TKT-IOS999",
            "status": "open",
            "deduplicated": false,
        ])

        let outcome = await service.submitTicket(
            apiBaseUrl: "https://api.example.com",
            request: FeedbackTicketRequest(
                category: .bug,
                severity: .high,
                subject: "Widget refresh",
                message: "Widget did not update after midnight",
                idempotencyKey: "inlove-ios-test-001"
            ),
            isEnglish: true
        )
        guard case let .success(receipt) = outcome else {
            return XCTFail("Expected success receipt")
        }
        XCTAssertEqual(receipt.ticketCode, "TKT-IOS999")
        XCTAssertEqual(transport.lastAppId, "inlove")
        XCTAssertEqual(transport.lastIdempotencyKey, "inlove-ios-test-001")
    }

    func testLookupTicketValidatesFormatAndDecodesStatus() async throws {
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        let transport = StubFeedbackTransport()
        let service = IosFeedbackService(directoryURL: dir, transport: transport)

        let invalid = await service.lookupTicket(apiBaseUrl: "https://api.example.com", ticketCode: "bad")
        XCTAssertEqual(invalid, .invalidCode)

        transport.nextStatus = 200
        transport.nextData = try JSONSerialization.data(withJSONObject: [
            "ticketCode": "TKT-IOS999",
            "category": "bug",
            "severity": "high",
            "status": "resolved",
            "createdAt": "2026-12-16T00:00:00Z",
            "updatedAt": "2026-12-16T02:00:00Z",
            "hasAdminResponse": true,
        ])
        let found = await service.lookupTicket(apiBaseUrl: "https://api.example.com", ticketCode: "tkt-ios999")
        guard case let .success(status) = found else {
            return XCTFail("Expected success status")
        }
        XCTAssertEqual(status.status, "resolved")
        XCTAssertTrue(status.hasAdminResponse)
    }
}
