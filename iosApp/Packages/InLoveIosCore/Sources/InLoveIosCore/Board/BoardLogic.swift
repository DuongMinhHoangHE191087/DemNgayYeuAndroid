import Foundation

/// Pure patch maths for the couple board: what changed, apply it, replay it on a newer base.
public enum BoardDiff {
    /// `base == nil` is an empty board. frameId/background are set only when they differ.
    public static func diff(_ base: BoardDoc?, _ draft: BoardDoc) -> BoardPatch {
        let b = base ?? BoardDoc()
        return BoardPatch(
            set: draft.elements.filter { b.elements[$0.key] != $0.value },
            delete: Set(b.elements.keys.filter { draft.elements[$0] == nil }),
            frameId: draft.frameId != b.frameId ? draft.frameId : nil,
            background: draft.background != b.background ? draft.background : nil
        )
    }

    /// Deleting an id that is already gone is harmless.
    public static func apply(_ base: BoardDoc?, _ patch: BoardPatch) -> BoardDoc {
        var b = base ?? BoardDoc()
        b.frameId = patch.frameId ?? b.frameId
        b.background = patch.background ?? b.background
        for id in patch.delete { b.elements.removeValue(forKey: id) }
        b.elements.merge(patch.set) { _, new in new }
        return b
    }

    /// Replays my edits (oldBase -> doc) on top of newBase. Used for the draft and every undo/redo snapshot.
    public static func rebase(_ oldBase: BoardDoc?, _ newBase: BoardDoc?, _ doc: BoardDoc) -> BoardDoc {
        apply(newBase, diff(oldBase, doc))
    }

    public static func nextZ(_ doc: BoardDoc) -> Int {
        (doc.elements.values.map { $0.z }.max() ?? -1) + 1
    }
}

public enum BoardExpiry {
    /// Upper bound for a stored `at` (year 3000 in ms); the Firestore mapper drops anything outside [0, maxAtMs].
    public static let maxAtMs: Int64 = 32_503_680_000_000

    public static func isSaneAt(_ at: Int64) -> Bool { at >= 0 && at <= maxAtMs }

    /// Keeps elements and reactions with `at > nowMs - ttlMs` (exactly ttl old is gone).
    public static func visible(_ doc: BoardDoc, nowMs: Int64, ttlMs: Int64 = BoardPolicy.ttlMs) -> BoardDoc {
        let cutoff = nowMs - ttlMs
        var out = doc
        out.elements = doc.elements.filter { $0.value.at > cutoff }
        out.reactions = doc.reactions.filter { $0.value.at > cutoff }
        return out
    }

    public static func expiredIds(_ doc: BoardDoc, nowMs: Int64, ttlMs: Int64 = BoardPolicy.ttlMs) -> Set<String> {
        let cutoff = nowMs - ttlMs
        return Set(doc.elements.filter { $0.value.at <= cutoff }.keys)
    }

    /// True when at least one drawing element (stroke, text, icon) is still within its 24h TTL.
    public static func hasActiveElements(_ doc: BoardDoc, nowMs: Int64, ttlMs: Int64 = BoardPolicy.ttlMs) -> Bool {
        let cutoff = nowMs - ttlMs
        return doc.elements.values.contains { $0.at > cutoff }
    }

    /// Milliseconds remaining until the last visible element expires, or nil when already empty.
    public static func remainingUntilEmptyMs(_ doc: BoardDoc, nowMs: Int64, ttlMs: Int64 = BoardPolicy.ttlMs) -> Int64? {
        let cutoff = nowMs - ttlMs
        var latestExpiry: Int64? = nil
        for elem in doc.elements.values where elem.at > cutoff {
            let (exp, overflow) = elem.at.addingReportingOverflow(ttlMs)
            if !overflow && exp > nowMs {
                if let current = latestExpiry {
                    if exp > current { latestExpiry = exp }
                } else {
                    latestExpiry = exp
                }
            }
        }
        return latestExpiry.map { $0 - nowMs }
    }

    /// Smallest `at + ttlMs` strictly after nowMs over elements and reactions; nil when none.
    public static func nextExpiryMs(_ doc: BoardDoc, nowMs: Int64, ttlMs: Int64 = BoardPolicy.ttlMs) -> Int64? {
        futureExpiries(doc, nowMs: nowMs, ttlMs: ttlMs).first
    }

    /// Distinct future expiry instants (each `at + ttl`), ascending.
    static func futureExpiries(_ doc: BoardDoc, nowMs: Int64, ttlMs: Int64) -> [Int64] {
        // Overflow means "never expires" (dropped), so a hostile `at` cannot trap the app or widget.
        let ats = doc.elements.values.map { $0.at } + doc.reactions.values.map { $0.at }
        let all = ats.compactMap { at -> Int64? in
            let (sum, overflow) = at.addingReportingOverflow(ttlMs)
            return overflow ? nil : sum
        }
        return Array(Set(all.filter { $0 > nowMs })).sorted()
    }

    /// Draw order: z, then at, then id.
    public static func ordered(_ doc: BoardDoc) -> [(id: String, element: BoardElement)] {
        doc.elements
            .sorted { l, r in
                if l.value.z != r.value.z { return l.value.z < r.value.z }
                if l.value.at != r.value.at { return l.value.at < r.value.at }
                return l.key < r.key
            }
            .map { (id: $0.key, element: $0.value) }
    }

    /// Widget timeline: `now`, then up to `cap - 1` distinct future expiry instants; `more` when further expiries remain.
    public static func widgetTimeline(
        doc: BoardDoc, now: Date, cap: Int = 10, ttlMs: Int64 = BoardPolicy.ttlMs
    ) -> (dates: [Date], more: Bool) {
        let nowMs = Int64((now.timeIntervalSince1970 * 1000).rounded(.down))
        let future = futureExpiries(doc, nowMs: nowMs, ttlMs: ttlMs)
        let room = max(cap - 1, 0)
        let dates = [now] + future.prefix(room).map { Date(timeIntervalSince1970: Double($0) / 1000) }
        return (dates, future.count > room)
    }
}

public enum BoardHitTest {
    /// Topmost element (reverse draw order) whose shape is within `radius` board units of (x, y).
    public static func hit(_ doc: BoardDoc, x: Int, y: Int, radius: Int = 24) -> String? {
        BoardExpiry.ordered(doc).reversed().first { hits($0.element, x, y, radius) }?.id
    }

    private static func hits(_ e: BoardElement, _ x: Int, _ y: Int, _ radius: Int) -> Bool {
        switch e.t {
        case BoardElementType.stroke:
            return hitsStroke(e, x, y, radius)
        case BoardElementType.text:
            guard let ex = e.x, let ey = e.y else { return false }
            let size = Double(BoardPolicy.textSizeUnit(e.size ?? 1))
            let halfW = Double((e.s ?? "").utf16.count) * size * 0.55 / 2 + Double(radius)
            return Double(abs(x - ex)) <= halfW && Double(abs(y - ey)) <= size / 2.0 + Double(radius)
        case BoardElementType.icon:
            guard let ex = e.x, let ey = e.y else { return false }
            let half = Double(BoardPolicy.iconSizeUnit(e.size ?? 1)) / 2.0 + Double(radius)
            return Double(abs(x - ex)) <= half && Double(abs(y - ey)) <= half
        default:
            return false
        }
    }

    private static func hitsStroke(_ e: BoardElement, _ x: Int, _ y: Int, _ radius: Int) -> Bool {
        guard let p = e.p else { return false }
        let pts = StrokeCodec.decode(p)
        if pts.isEmpty { return false }
        let limit = Double(radius) + Double(BoardPolicy.strokeWidthUnit(e.w ?? 1)) / 2.0
        if pts.count == 1 { return dist(x, y, pts[0], pts[0]) <= limit }
        for i in 0..<(pts.count - 1) where dist(x, y, pts[i], pts[i + 1]) <= limit { return true }
        return false
    }

    /// Distance from (px, py) to the segment a-b (to a when degenerate).
    private static func dist(_ px: Int, _ py: Int, _ a: QPoint, _ b: QPoint) -> Double {
        let dx = Double(b.x - a.x)
        let dy = Double(b.y - a.y)
        let len2 = dx * dx + dy * dy
        let t = len2 == 0 ? 0.0 : max(0.0, min(1.0, (Double(px - a.x) * dx + Double(py - a.y) * dy) / len2))
        let cx = Double(a.x) + t * dx
        let cy = Double(a.y) + t * dy
        return hypot(Double(px) - cx, Double(py) - cy)
    }
}
