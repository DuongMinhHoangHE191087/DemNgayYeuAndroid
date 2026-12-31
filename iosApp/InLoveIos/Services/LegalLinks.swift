import Foundation

/// Public policy pages. The site comes from LEGAL_BASE_URL (Config/Base.xcconfig, Secrets.xcconfig can override it).
enum LegalLinks {
    static let privacy = page("privacy")
    static let terms = page("terms")
    static let deleteAccount = page("delete-account")

    private static func page(_ path: String) -> URL? {
        guard let raw = Bundle.main.object(forInfoDictionaryKey: "LEGAL_BASE_URL") as? String,
              let base = URL(string: raw), base.host != nil else { return nil }
        return base.appendingPathComponent(path)
    }
}
