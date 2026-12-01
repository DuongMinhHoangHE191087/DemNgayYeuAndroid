import Foundation

/// Hands the board JSON from the app to the widget through the App Group container (the widget draws it itself).
/// Tests inject `directory`; production leaves it nil and uses the App Group.
public struct BoardWidgetStore {
    private let directory: URL?

    public init(directory: URL? = nil) {
        self.directory = directory
    }

    private var fileURL: URL? {
        let dir = directory ?? FileManager.default.containerURL(
            forSecurityApplicationGroupIdentifier: BoardWidgetContract.appGroup
        )
        return dir?.appendingPathComponent(BoardWidgetContract.fileName, isDirectory: false)
    }

    public enum StoreError: Error {
        case containerUnavailable
    }

    /// Atomic write of `BoardJson`-compatible JSON.
    public func write(doc: BoardDoc) throws {
        guard let url = fileURL else { throw StoreError.containerUnavailable }
        try FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        try BoardJson.encode(doc).write(to: url, options: .atomic)
    }

    /// nil on a missing or corrupt file.
    public func read() -> BoardDoc? {
        guard let url = fileURL, let data = try? Data(contentsOf: url) else { return nil }
        return BoardJson.decode(data)
    }

    public func clear() {
        if let url = fileURL { try? FileManager.default.removeItem(at: url) }
    }
}
