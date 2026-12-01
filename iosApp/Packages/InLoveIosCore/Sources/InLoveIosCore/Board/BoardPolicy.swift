import Foundation

/// Frame drawn around the board. `widthUnits`/`cornerUnits` are board units (1/1024); `motif` is repeated along the border.
public struct BoardFrameStyle: Equatable, Sendable {
    public let id: String
    public let pro: Bool
    public let colors: [String]
    public let widthUnits: Int
    public let dashed: Bool
    public let doubleLine: Bool
    public let cornerUnits: Int
    public let motif: String?
}

/// Constants and Pro rules of the couple board. MUST match BoardPolicy.kt and firebase/functions/src/board/boardPolicy.js
/// (names, values, behaviour); scripts/qa/test/boardIosParity.test.mjs compares them. Each list stays on ONE line.
public enum BoardPolicy {
    public static let freeColors = ["#FFFFFF", "#FF5C8A", "#FFD166", "#06D6A0", "#4CC9F0", "#B388FF"]
    /// UI-only Pro pen palette; mirrors PRO_PALETTE in BoardToolbar.kt (parity-tested). ONE line.
    public static let proColors = ["#FF0000", "#FF7A00", "#FFE600", "#8BC34A", "#00BFA5", "#00B0FF", "#2962FF", "#6200EA", "#D500F9", "#FF4081", "#F8BBD0", "#FFE0B2", "#C8E6C9", "#B3E5FC", "#D1C4E9", "#BDBDBD", "#795548", "#212121"]
    public static let freeWidths = [2, 4]
    public static let strokeWidthUnits = [3, 6, 10, 16, 24]
    public static let textSizeUnits = [32, 44, 60, 80, 104]
    public static let iconSizeUnits = [48, 72, 96, 128, 176]
    public static let freeBrushes = ["pen"]
    public static let proBrushes = ["marker", "neon", "chalk"]
    public static let fonts = ["hand", "serif"]
    public static let freeFrames = ["chalk_classic", "none"]
    public static let proFrames = ["hearts", "polaroid", "gold_line", "neon_pink", "lace", "stars", "film", "washi", "double_line", "sunset"]
    public static let freeBackgrounds = ["black"]
    public static let proBackgrounds = ["slate_green", "navy", "plum", "kraft"]
    public static let defaultFrame = "chalk_classic"
    public static let defaultBackground = "black"
    public static let maxElements = 300
    public static let maxText = 120
    public static let maxStrokeB64 = 8192
    public static let ttlMs: Int64 = 86400000
    public static let maxUndo = 50
    public static let coordMax = 1023
    public static let maxDocBytes = 300000
    public static let futureSkewMs: Int64 = 300000
    public static let pushCoalesceMs: Int64 = 15000
    public static let widgetReactions = ["❤️", "😍", "😂"]
    public static let freeEmoji = ["❤️", "😍", "😘", "😚", "😂", "😊", "😢", "😡", "👍", "👏", "🙏", "🔥", "✨", "🌹", "🎁", "🎂", "🍀", "☕", "🍕", "🌙", "⭐", "🎵", "💋", "🤗"]
    public static let proEmoji = ["💕", "💞", "💓", "💗", "💖", "💘", "💝", "💟", "❣️", "💌", "💑", "💏", "💍", "💐", "🌷", "🌸", "🌺", "🌻", "🦋", "🕊️", "💒", "😁", "😆", "😅", "🤣", "😉", "😇", "🙂", "🙃", "😋", "😛", "😜", "😝", "😏", "🤐", "🤔", "😴", "😔", "😭", "😳", "🤠", "😎", "🍰", "🍮", "🍫", "🍬", "🍭", "🍩", "🍪", "🍓", "🍒", "🍑", "🍉", "🍦", "🍜", "🍣", "🍔", "🍟", "🍿", "🍵", "🍷", "🥂", "🍾", "🌞", "🌈", "☁️", "🌧️", "❄️", "⛄", "🌊", "🌴", "🌵", "🍁", "🍂", "🌼", "🌛", "🌟", "💫", "⚡", "🌍", "🐶", "🐱", "🐰", "🐻", "🎉", "🎊", "🎈", "🎀", "🎶", "🎸", "🎮", "🎬", "📷", "📚", "✈️", "🚗", "🏖️", "🏕️", "⚽", "🏀", "🎯", "🎨", "🎲", "🛍️", "🎡", "💯", "💢", "💤", "💦", "💨", "💥", "✅", "❌", "❓", "❗", "🔔", "🎗️", "🏆", "🥇", "👑", "💎", "🔑", "🗝️", "⏰", "📍", "🎐"]

    public static let frameStyles: [String: BoardFrameStyle] = Dictionary(uniqueKeysWithValues: ([
        BoardFrameStyle(id: "chalk_classic", pro: false, colors: ["#8B5E3C", "#C8A27A"], widthUnits: 28, dashed: false, doubleLine: false, cornerUnits: 10, motif: nil),
        BoardFrameStyle(id: "none", pro: false, colors: [], widthUnits: 0, dashed: false, doubleLine: false, cornerUnits: 0, motif: nil),
        BoardFrameStyle(id: "hearts", pro: true, colors: ["#FF5C8A"], widthUnits: 18, dashed: false, doubleLine: false, cornerUnits: 16, motif: "♥"),
        BoardFrameStyle(id: "polaroid", pro: true, colors: ["#FFFFFF"], widthUnits: 40, dashed: false, doubleLine: false, cornerUnits: 4, motif: nil),
        BoardFrameStyle(id: "gold_line", pro: true, colors: ["#D4AF37"], widthUnits: 10, dashed: false, doubleLine: true, cornerUnits: 6, motif: nil),
        BoardFrameStyle(id: "neon_pink", pro: true, colors: ["#FF2E88"], widthUnits: 12, dashed: false, doubleLine: false, cornerUnits: 20, motif: nil),
        BoardFrameStyle(id: "lace", pro: true, colors: ["#F8E1E7"], widthUnits: 20, dashed: true, doubleLine: false, cornerUnits: 12, motif: nil),
        BoardFrameStyle(id: "stars", pro: true, colors: ["#FFD166"], widthUnits: 16, dashed: false, doubleLine: false, cornerUnits: 12, motif: "★"),
        BoardFrameStyle(id: "film", pro: true, colors: ["#111111", "#FFFFFF"], widthUnits: 36, dashed: true, doubleLine: false, cornerUnits: 0, motif: nil),
        BoardFrameStyle(id: "washi", pro: true, colors: ["#B5EAD7", "#FFDAC1"], widthUnits: 22, dashed: true, doubleLine: false, cornerUnits: 0, motif: nil),
        BoardFrameStyle(id: "double_line", pro: true, colors: ["#FFFFFF"], widthUnits: 8, dashed: false, doubleLine: true, cornerUnits: 8, motif: nil),
        BoardFrameStyle(id: "sunset", pro: true, colors: ["#FF7E5F", "#FEB47B"], widthUnits: 24, dashed: false, doubleLine: false, cornerUnits: 14, motif: nil),
    ] as [BoardFrameStyle]).map { ($0.id, $0) })

    public static let backgroundColors: [String: String] = [
        "black": "#1B1B1B",
        "slate_green": "#2F4F3A",
        "navy": "#1B2A49",
        "plum": "#3D1F3A",
        "kraft": "#C9A27E",
    ]

    public static func frameStyle(_ id: String) -> BoardFrameStyle {
        frameStyles[id] ?? frameStyles[defaultFrame]!
    }

    public static func backgroundColor(_ id: String) -> String {
        backgroundColors[id] ?? backgroundColors[defaultBackground]!
    }

    /// Size lookups: `w`/`size` is the 1..5 step chosen in the UI; out-of-range values are clamped.
    public static func strokeWidthUnit(_ w: Int) -> Int { strokeWidthUnits[min(max(w, 1), 5) - 1] }

    public static func textSizeUnit(_ size: Int) -> Int { textSizeUnits[min(max(size, 1), 5) - 1] }

    public static func iconSizeUnit(_ size: Int) -> Int { iconSizeUnits[min(max(size, 1), 5) - 1] }

    public static func isValidEmoji(_ k: String?) -> Bool {
        guard let k else { return false }
        return freeEmoji.contains(k) || proEmoji.contains(k)
    }

    private static func isIn<T: Equatable>(_ v: T?, _ list: [T]) -> Bool {
        guard let v else { return false }
        return list.contains(v)
    }

    public static func isProElement(_ e: BoardElement) -> Bool {
        switch e.t {
        case BoardElementType.stroke:
            return !isIn(e.b, freeBrushes) || !isIn(e.c, freeColors) || !isIn(e.w, freeWidths)
        case BoardElementType.text:
            return !isIn(e.c, freeColors)
        case BoardElementType.icon:
            return !isIn(e.k, freeEmoji)
        default:
            return false
        }
    }

    /// `#RRGGBB` (ASCII hex only) -> [r, g, b]; nil when invalid.
    static func rgb(_ hex: String?) -> [Int]? {
        guard let hex else { return nil }
        let u = Array(hex.utf8)
        guard u.count == 7, u[0] == UInt8(ascii: "#") else { return nil }
        var n = 0
        for d in u[1...] {
            let v: Int
            switch d {
            case 48...57: v = Int(d) - 48
            case 65...70: v = Int(d) - 55
            case 97...102: v = Int(d) - 87
            default: return nil
            }
            n = n * 16 + v
        }
        return [(n >> 16) & 255, (n >> 8) & 255, n & 255]
    }

    /// Nearest free color by Euclidean RGB distance; invalid hex gives #FFFFFF; a tie keeps the earlier list entry.
    public static func nearestFreeColor(_ hex: String?) -> String {
        guard let a = rgb(hex) else { return "#FFFFFF" }
        var best = freeColors[0]
        var bestD = Int.max
        for c in freeColors {
            let b = rgb(c)!
            var d = 0
            for i in 0..<3 { d += (a[i] - b[i]) * (a[i] - b[i]) }
            if d < bestD {
                bestD = d
                best = c
            }
        }
        return best
    }

    /// Nearest free width; a tie goes to the lower value (3 -> 2).
    public static func nearestFreeWidth(_ w: Int) -> Int {
        var best = freeWidths[0]
        for f in freeWidths where abs(f - w) < abs(best - w) { best = f }
        return best
    }

    /// Copy lowered to the free tier, or nil when the element must be dropped (Pro icon or unknown type).
    public static func downgrade(_ e: BoardElement) -> BoardElement? {
        var out = e
        switch e.t {
        case BoardElementType.stroke:
            out.b = "pen"
            out.c = nearestFreeColor(e.c)
            out.w = nearestFreeWidth(e.w ?? 0)
            return out
        case BoardElementType.text:
            out.c = nearestFreeColor(e.c)
            return out
        case BoardElementType.icon:
            return isIn(e.k, freeEmoji) ? out : nil
        default:
            return nil
        }
    }

    public static func isProFrame(_ id: String) -> Bool { proFrames.contains(id) }

    public static func isProBackground(_ id: String) -> Bool { proBackgrounds.contains(id) }

    public static func isKnownFrame(_ id: String) -> Bool { freeFrames.contains(id) || isProFrame(id) }

    public static func isKnownBackground(_ id: String) -> Bool { freeBackgrounds.contains(id) || isProBackground(id) }
}
