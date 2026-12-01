import Combine
import Foundation

public typealias UpdateLookupFetch = @MainActor (URLRequest) async throws -> (Data, HTTPURLResponse)

private struct LookupBody: Decodable {
    struct Entry: Decodable {
        let version: String?
    }

    let resultCount: Int
    let results: [Entry]?
}

private enum LookupOutcome {
    case store(String)
    case none
    case keep
}

@MainActor
public final class UpdateNoticeService: ObservableObject {
    public nonisolated static let noticeMin = "1.1.0"
    public nonisolated static let productionAppStoreId: String? = nil

    private static let lastCheckKey = "notice_last_check_ms"
    private static let storeVersionKey = "notice_store_version"
    private static let dismissedKey = "notice_dismissed_for"

    @Published public private(set) var visible: Bool = false

    private let defaults: UserDefaults
    private let fetch: UpdateLookupFetch
    private let nowMs: () -> Int64
    private let region: () -> String?
    private let bundleId: String
    private let installedVersion: String?
    private let appStoreId: String?
    private let openURL: (URL) -> Void

    private var isChecking = false
    private var generation = 0

    public init(
        defaults: UserDefaults = .standard,
        fetch: @escaping UpdateLookupFetch = UpdateNoticeService.liveFetch,
        nowMs: @escaping () -> Int64 = { Int64(Date().timeIntervalSince1970 * 1000) },
        region: @escaping () -> String? = { Locale.current.region?.identifier },
        bundleId: String,
        installedVersion: String?,
        appStoreId: String? = UpdateNoticeService.productionAppStoreId,
        openURL: @escaping (URL) -> Void = { _ in }
    ) {
        self.defaults = defaults
        self.fetch = fetch
        self.nowMs = nowMs
        self.region = region
        self.bundleId = bundleId
        self.installedVersion = installedVersion
        self.appStoreId = appStoreId
        self.openURL = openURL
        visible = computeVisible()
    }

    public nonisolated static func liveFetch(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let (data, response) = try await URLSession.shared.data(for: request)
        guard let http = response as? HTTPURLResponse else { throw URLError(.badServerResponse) }
        return (data, http)
    }

    public func onActive() async {
        visible = computeVisible()
        guard appStoreId != nil,
              installedVersion != nil,
              !isChecking,
              isDue(lastMs: lastCheckMs(), nowMs: nowMs()),
              let request = makeRequest() else { return }

        isChecking = true
        defer { isChecking = false }
        generation &+= 1
        let mine = generation

        let outcome: LookupOutcome
        do {
            let (data, http) = try await fetch(request)
            outcome = Self.interpret(http, data)
        } catch is CancellationError {
            return
        } catch let error as URLError where error.code == .cancelled {
            return
        } catch {
            outcome = .keep
        }
        guard !Task.isCancelled, mine == generation else { return }

        switch outcome {
        case .store(let version): defaults.set(version, forKey: Self.storeVersionKey)
        case .none: defaults.removeObject(forKey: Self.storeVersionKey)
        case .keep: break
        }
        defaults.set(NSNumber(value: nowMs()), forKey: Self.lastCheckKey)
        visible = computeVisible()
    }

    public func close() {
        defaults.set(Self.noticeMin, forKey: Self.dismissedKey)
        visible = computeVisible()
    }

    public func openStore() {
        guard let appStoreId, let url = URL(string: "https://apps.apple.com/app/id\(appStoreId)") else { return }
        openURL(url)
    }

    private func lastCheckMs() -> Int64? {
        (defaults.object(forKey: Self.lastCheckKey) as? NSNumber)?.int64Value
    }

    private func validRegion() -> String? {
        guard let country = region(),
              country.utf8.count == 2,
              country.allSatisfy({ $0.isASCII && $0.isLetter }) else { return nil }
        return country
    }

    private func makeRequest() -> URLRequest? {
        guard let country = validRegion(),
              var components = URLComponents(string: "https://itunes.apple.com/lookup") else { return nil }
        components.queryItems = [
            URLQueryItem(name: "bundleId", value: bundleId),
            URLQueryItem(name: "country", value: country.lowercased()),
        ]
        guard let url = components.url else { return nil }
        var request = URLRequest(url: url)
        request.httpMethod = "GET"
        request.timeoutInterval = 10
        return request
    }

    private static func interpret(_ http: HTTPURLResponse, _ data: Data) -> LookupOutcome {
        guard (200...299).contains(http.statusCode),
              let body = try? JSONDecoder().decode(LookupBody.self, from: data) else { return .keep }
        if body.resultCount == 0 { return .none }
        guard let version = body.results?.first?.version, VersionText(version) != nil else { return .keep }
        return .store(version)
    }

    private func computeVisible() -> Bool {
        guard appStoreId != nil,
              validRegion() != nil,
              let installedText = installedVersion,
              let installed = VersionText(installedText),
              let minVersion = VersionText(Self.noticeMin) else { return false }
        let store = defaults.string(forKey: Self.storeVersionKey).flatMap { VersionText($0) }
        let dismissed = defaults.string(forKey: Self.dismissedKey).flatMap { VersionText($0) }
        return shouldShowNotice(installed: installed, store: store, minVersion: minVersion, dismissedFor: dismissed)
    }
}
