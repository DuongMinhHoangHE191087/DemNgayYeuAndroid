import Foundation

public struct QPoint: Equatable, Sendable {
    public var x: Int
    public var y: Int

    public init(_ x: Int, _ y: Int) {
        self.x = x
        self.y = y
    }
}

/// Stroke points on a 0..1023 grid <-> zigzag-varint deltas, base64. Byte-identical to the Kotlin and JS codecs (golden vectors).
public enum StrokeCodec {
    private static let coordMax = 1023
    private static let maxB64 = 8192
    private static let maxPoints = 8192

    public static func quantize(_ v: Float, extent: Float) -> Int {
        if extent <= 0 { return 0 }
        let r = (v / extent * Float(coordMax)).rounded(.toNearestOrAwayFromZero)
        if !r.isFinite { return 0 }
        return Int(min(max(r, 0), Float(coordMax)))
    }

    /// Iterative Ramer-Douglas-Peucker on squared distances to the segment. Keeps first and last.
    public static func simplify(_ points: [QPoint], epsilon: Double) -> [QPoint] {
        if points.count < 3 { return points }
        var keep = [Bool](repeating: false, count: points.count)
        keep[0] = true
        keep[points.count - 1] = true
        var stack: [(Int, Int)] = [(0, points.count - 1)]
        let eps2 = epsilon * epsilon
        while let (lo, hi) = stack.popLast() {
            if hi - lo < 2 { continue }
            let a = points[lo]
            let b = points[hi]
            let dx = Double(b.x - a.x)
            let dy = Double(b.y - a.y)
            let len2 = dx * dx + dy * dy
            var best = -1.0
            var bestIdx = -1
            for i in (lo + 1)..<hi {
                let px = Double(points[i].x - a.x)
                let py = Double(points[i].y - a.y)
                let d2: Double
                if len2 == 0 {
                    d2 = px * px + py * py
                } else {
                    // distance to the segment: past an end the nearest point is that end (exact for collinear points)
                    let dot = px * dx + py * dy
                    if dot <= 0 {
                        d2 = px * px + py * py
                    } else if dot >= len2 {
                        let ex = px - dx
                        let ey = py - dy
                        d2 = ex * ex + ey * ey
                    } else {
                        let cross = dx * py - dy * px
                        d2 = cross * cross / len2
                    }
                }
                if d2 > best {
                    best = d2
                    bestIdx = i
                }
            }
            if bestIdx >= 0 && best > eps2 {
                keep[bestIdx] = true
                stack.append((lo, bestIdx))
                stack.append((bestIdx, hi))
            }
        }
        return points.enumerated().filter { keep[$0.offset] }.map { $0.element }
    }

    public static func encode(_ points: [QPoint], epsilon: Double = 2.0) -> String {
        var clean: [QPoint] = []
        clean.reserveCapacity(points.count)
        for p in points {
            let q = QPoint(min(max(p.x, 0), coordMax), min(max(p.y, 0), coordMax))
            if clean.last != q { clean.append(q) }
        }
        var eps = epsilon
        var current = simplify(clean, epsilon: eps)
        var out = write(current)
        var retries = 0
        while out.count > maxB64 && retries < 6 {
            eps *= 2
            current = simplify(clean, epsilon: eps)
            out = write(current)
            retries += 1
        }
        while out.count > maxB64 && current.count > 2 {
            let last = current.count - 1
            current = current.enumerated()
                .filter { $0.offset == 0 || $0.offset == last || ($0.offset - 1) % 2 == 0 }
                .map { $0.element }
            out = write(current)
        }
        return out
    }

    /// Empty array on any malformed input; never traps.
    public static func decode(_ p: String) -> [QPoint] {
        guard let data = Data(base64Encoded: p) else { return [] }
        return read([UInt8](data))
    }

    private static func write(_ points: [QPoint]) -> String {
        var out: [UInt8] = []
        out.reserveCapacity(points.count * 4 + 4)
        putVarint(&out, points.count)
        var px = 0
        var py = 0
        for (i, pt) in points.enumerated() {
            let dx = i == 0 ? pt.x : pt.x - px
            let dy = i == 0 ? pt.y : pt.y - py
            putVarint(&out, zigzag(dx))
            putVarint(&out, zigzag(dy))
            px = pt.x
            py = pt.y
        }
        return Data(out).base64EncodedString()
    }

    private static func zigzag(_ n: Int) -> Int {
        n < 0 ? (-n << 1) - 1 : n << 1
    }

    private static func putVarint(_ out: inout [UInt8], _ value: Int) {
        var v = value
        while (v & ~0x7F) != 0 {
            out.append(UInt8((v & 0x7F) | 0x80))
            v >>= 7
        }
        out.append(UInt8(v))
    }

    private static func read(_ bytes: [UInt8]) -> [QPoint] {
        var pos = 0
        // nil on a truncated or over-long varint
        func varint() -> Int? {
            var result = 0
            var shift = 0
            while pos < bytes.count && shift < 35 {
                let b = Int(bytes[pos])
                pos += 1
                result |= (b & 0x7F) << shift
                if (b & 0x80) == 0 { return result <= Int(Int32.max) ? result : nil }
                shift += 7
            }
            return nil
        }
        guard let count = varint(), count <= maxPoints, count <= bytes.count else { return [] }
        var result: [QPoint] = []
        result.reserveCapacity(count)
        var x = 0
        var y = 0
        for i in 0..<count {
            guard let zx = varint(), let zy = varint() else { return [] }
            let dx = (zx >> 1) ^ -(zx & 1)
            let dy = (zy >> 1) ^ -(zy & 1)
            x = i == 0 ? dx : x + dx
            y = i == 0 ? dy : y + dy
            if x < 0 || x > coordMax || y < 0 || y > coordMax { return [] }
            result.append(QPoint(x, y))
        }
        if pos != bytes.count { return [] }
        return result
    }
}
