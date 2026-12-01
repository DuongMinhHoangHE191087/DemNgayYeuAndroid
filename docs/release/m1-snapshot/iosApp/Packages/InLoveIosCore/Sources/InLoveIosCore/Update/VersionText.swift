public struct VersionText: Comparable, Hashable, Sendable {
    private let parts: [Int]

    public init?(_ text: String) {
        let segments = text.split(separator: ".", omittingEmptySubsequences: false)
        guard (1...4).contains(segments.count) else { return nil }
        var parsed: [Int] = []
        for segment in segments {
            guard !segment.isEmpty,
                  segment.utf8.allSatisfy({ $0 >= 48 && $0 <= 57 }),
                  let value = Int(segment) else { return nil }
            parsed.append(value)
        }
        parsed.append(contentsOf: repeatElement(0, count: 4 - parsed.count))
        parts = parsed
    }

    public static func < (lhs: VersionText, rhs: VersionText) -> Bool {
        lhs.parts.lexicographicallyPrecedes(rhs.parts)
    }
}
