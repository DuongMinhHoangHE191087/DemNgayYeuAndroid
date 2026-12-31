import Foundation

public enum RemoteSyncFetchOutcome: Equatable, Sendable {
    case updated(LocalRemoteSyncCache)
    case notModified
    case unconfigured
    case offlineOrFailed
}

public protocol RemoteSyncTransport: Sendable {
    func fetchBootstrap(url: URL, ifNoneMatch: String?, idToken: String?) async throws -> (statusCode: Int, data: Data, etag: String?)
    func postJson(url: URL, body: Data, idToken: String?) async throws -> (statusCode: Int, data: Data)
}

public struct URLSessionRemoteSyncTransport: RemoteSyncTransport {
    public init() {}

    public func fetchBootstrap(url: URL, ifNoneMatch: String?, idToken: String?) async throws -> (statusCode: Int, data: Data, etag: String?) {
        var req = URLRequest(url: url)
        req.httpMethod = "GET"
        req.timeoutInterval = 15
        req.setValue("inlove", forHTTPHeaderField: "x-app-id")
        if let ifNoneMatch, !ifNoneMatch.isEmpty {
            req.setValue(ifNoneMatch, forHTTPHeaderField: "If-None-Match")
        }
        if let idToken, !idToken.isEmpty {
            req.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        }
        let (data, resp) = try await URLSession.shared.data(for: req)
        let http = resp as? HTTPURLResponse
        return (http?.statusCode ?? 500, data, http?.value(forHTTPHeaderField: "ETag"))
    }

    public func postJson(url: URL, body: Data, idToken: String?) async throws -> (statusCode: Int, data: Data) {
        var req = URLRequest(url: url)
        req.httpMethod = "POST"
        req.timeoutInterval = 15
        req.setValue("application/json", forHTTPHeaderField: "Content-Type")
        req.setValue("inlove", forHTTPHeaderField: "x-app-id")
        if let idToken, !idToken.isEmpty {
            req.setValue("Bearer \(idToken)", forHTTPHeaderField: "Authorization")
        }
        req.httpBody = body
        let (data, resp) = try await URLSession.shared.data(for: req)
        let http = resp as? HTTPURLResponse
        return (http?.statusCode ?? 500, data)
    }
}

public actor IosRemoteSyncService {
    private let cacheFileURL: URL
    private let transport: any RemoteSyncTransport
    private var cached: LocalRemoteSyncCache?

    public init(
        directoryURL: URL? = nil,
        transport: any RemoteSyncTransport = URLSessionRemoteSyncTransport()
    ) {
        let baseDir = directoryURL ?? FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first!
            .appendingPathComponent("remote_sync", isDirectory: true)
        self.cacheFileURL = baseDir.appendingPathComponent("sync_cache_v1.json")
        self.transport = transport
    }

    public func loadCache() -> LocalRemoteSyncCache {
        if let cached { return cached }
        guard let data = try? Data(contentsOf: cacheFileURL),
              let decoded = try? JSONDecoder().decode(LocalRemoteSyncCache.self, from: data) else {
            let empty = LocalRemoteSyncCache()
            cached = empty
            return empty
        }
        cached = decoded
        return decoded
    }

    private func saveCache(_ next: LocalRemoteSyncCache) {
        cached = next
        let dir = cacheFileURL.deletingLastPathComponent()
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        if let data = try? JSONEncoder().encode(next) {
            try? data.write(to: cacheFileURL, options: [.atomic])
        }
    }

    public func enqueueOfflineMutation(_ mutation: PendingServerMutation) -> LocalRemoteSyncCache {
        var current = loadCache()
        current.pendingMutations.removeAll { $0.mutationId == mutation.mutationId }
        current.pendingMutations.append(mutation)
        if current.pendingMutations.count > 100 {
            current.pendingMutations = Array(current.pendingMutations.suffix(100))
        }
        saveCache(current)
        return current
    }

    public func syncNow(
        apiBaseUrl: String,
        countryCode: String,
        locale: String,
        isOnline: Bool,
        idToken: String?,
        nowMs: Int64 = Int64(Date().timeIntervalSince1970 * 1000)
    ) async -> RemoteSyncFetchOutcome {
        let trimmed = apiBaseUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let base = URL(string: trimmed),
              base.scheme?.lowercased() == "https" else {
            return .unconfigured
        }
        guard isOnline else { return .offlineOrFailed }

        var current = loadCache()

        if !current.pendingMutations.isEmpty, let idToken, !idToken.isEmpty {
            let syncUrl = base.appendingPathComponent("api/v1/couple/sync")
            let payload = ["mutations": current.pendingMutations.map {
                ["mutationId": $0.mutationId, "clientTimestampMs": $0.createdAtMs] as [String: Any]
            }]
            if let body = try? JSONSerialization.data(withJSONObject: payload),
               let (status, data) = try? await transport.postJson(url: syncUrl, body: body, idToken: idToken),
               (200..<300).contains(status),
               let json = try? JSONSerialization.jsonObject(with: data) as? [String: Any],
               let acked = json["ackedMutationIds"] as? [String] {
                let ackSet = Set(acked)
                current.pendingMutations.removeAll { ackSet.contains($0.mutationId) }
                saveCache(current)
            }
        }

        var comps = URLComponents(url: base.appendingPathComponent("api/v1/sync/bootstrap"), resolvingAgainstBaseURL: false)
        comps?.queryItems = [
            URLQueryItem(name: "country", value: countryCode.uppercased()),
            URLQueryItem(name: "locale", value: locale),
        ]
        guard let url = comps?.url else { return .offlineOrFailed }

        do {
            let (status, data, etag) = try await transport.fetchBootstrap(url: url, ifNoneMatch: current.etag, idToken: idToken)
            if status == 304 {
                current.lastSyncedAtMs = nowMs
                saveCache(current)
                return .notModified
            }
            guard (200..<300).contains(status) else { return .offlineOrFailed }
            let bootstrap = try JSONDecoder().decode(RemoteBootstrapPayload.self, from: data)
            let updated = LocalRemoteSyncCache(
                etag: etag ?? current.etag,
                versions: bootstrap.versions,
                adPolicy: bootstrap.adPolicy?.clamped() ?? current.adPolicy,
                adUnits: bootstrap.adUnits ?? current.adUnits,
                adScenario: bootstrap.adScenario ?? current.adScenario,
                holidays: bootstrap.holidays,
                entitlement: bootstrap.entitlement ?? current.entitlement,
                lastSyncedAtMs: nowMs,
                pendingMutations: current.pendingMutations
            )
            saveCache(updated)
            return .updated(updated)
        } catch {
            return .offlineOrFailed
        }
    }

    public func registerDevice(
        apiBaseUrl: String,
        payload: DeviceRegistrationPayload,
        idToken: String?
    ) async -> Bool {
        let trimmed = apiBaseUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let base = URL(string: trimmed),
              base.scheme?.lowercased() == "https",
              let idToken, !idToken.isEmpty,
              let body = try? JSONEncoder().encode(payload) else {
            return false
        }
        let url = base.appendingPathComponent("api/v1/device/register")
        guard let (status, _) = try? await transport.postJson(url: url, body: body, idToken: idToken) else {
            return false
        }
        return (200..<300).contains(status)
    }

    public func reportAdEvent(
        apiBaseUrl: String,
        countryCode: String,
        adFormat: String,
        event: String,
        idToken: String?
    ) async -> Bool {
        let trimmed = apiBaseUrl.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty,
              let base = URL(string: trimmed),
              base.scheme?.lowercased() == "https" else {
            return false
        }
        let payload: [String: String] = [
            "platform": "ios",
            "countryCode": countryCode.uppercased(),
            "adFormat": adFormat,
            "event": event,
        ]
        guard let body = try? JSONSerialization.data(withJSONObject: payload) else { return false }
        let url = base.appendingPathComponent("api/v1/telemetry/ad-event")
        guard let (status, _) = try? await transport.postJson(url: url, body: body, idToken: idToken) else {
            return false
        }
        return (200..<300).contains(status)
    }
}
