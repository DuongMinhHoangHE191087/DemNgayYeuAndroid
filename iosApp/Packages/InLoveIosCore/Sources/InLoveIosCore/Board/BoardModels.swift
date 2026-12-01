import Foundation

/// One board element. Stroke: c/w/b/p. Text: s/x/y/size/c/f. Icon: k/x/y/size/r (degrees).
/// Mirrors shared/.../board/BoardModels.kt; the JSON omits `z` when it is 0 and the decoder fills defaults.
public struct BoardElement: Codable, Equatable, Sendable {
    public var t: String
    public var by: String
    public var at: Int64
    public var z: Int
    public var c: String?
    public var w: Int?
    public var b: String?
    public var p: String?
    public var s: String?
    public var x: Int?
    public var y: Int?
    public var size: Int?
    public var f: String?
    public var k: String?
    public var r: Int?

    public init(
        t: String, by: String, at: Int64, z: Int = 0,
        c: String? = nil, w: Int? = nil, b: String? = nil, p: String? = nil,
        s: String? = nil, x: Int? = nil, y: Int? = nil, size: Int? = nil,
        f: String? = nil, k: String? = nil, r: Int? = nil
    ) {
        self.t = t; self.by = by; self.at = at; self.z = z
        self.c = c; self.w = w; self.b = b; self.p = p
        self.s = s; self.x = x; self.y = y; self.size = size
        self.f = f; self.k = k; self.r = r
    }

    private enum CodingKeys: String, CodingKey {
        case t, by, at, z, c, w, b, p, s, x, y, size, f, k, r
    }

    public init(from decoder: Decoder) throws {
        let v = try decoder.container(keyedBy: CodingKeys.self)
        t = try v.decode(String.self, forKey: .t)
        by = try v.decode(String.self, forKey: .by)
        at = try v.decode(Int64.self, forKey: .at)
        z = try v.decodeIfPresent(Int.self, forKey: .z) ?? 0
        c = try v.decodeIfPresent(String.self, forKey: .c)
        w = try v.decodeIfPresent(Int.self, forKey: .w)
        b = try v.decodeIfPresent(String.self, forKey: .b)
        p = try v.decodeIfPresent(String.self, forKey: .p)
        s = try v.decodeIfPresent(String.self, forKey: .s)
        x = try v.decodeIfPresent(Int.self, forKey: .x)
        y = try v.decodeIfPresent(Int.self, forKey: .y)
        size = try v.decodeIfPresent(Int.self, forKey: .size)
        f = try v.decodeIfPresent(String.self, forKey: .f)
        k = try v.decodeIfPresent(String.self, forKey: .k)
        r = try v.decodeIfPresent(Int.self, forKey: .r)
    }

    public func encode(to encoder: Encoder) throws {
        var v = encoder.container(keyedBy: CodingKeys.self)
        try v.encode(t, forKey: .t)
        try v.encode(by, forKey: .by)
        try v.encode(at, forKey: .at)
        if z != 0 { try v.encode(z, forKey: .z) }
        try v.encodeIfPresent(c, forKey: .c)
        try v.encodeIfPresent(w, forKey: .w)
        try v.encodeIfPresent(b, forKey: .b)
        try v.encodeIfPresent(p, forKey: .p)
        try v.encodeIfPresent(s, forKey: .s)
        try v.encodeIfPresent(x, forKey: .x)
        try v.encodeIfPresent(y, forKey: .y)
        try v.encodeIfPresent(size, forKey: .size)
        try v.encodeIfPresent(f, forKey: .f)
        try v.encodeIfPresent(k, forKey: .k)
        try v.encodeIfPresent(r, forKey: .r)
    }
}

public enum BoardElementType {
    public static let stroke = "stroke"
    public static let text = "text"
    public static let icon = "icon"
}

public struct BoardReaction: Codable, Equatable, Sendable {
    public var e: String
    public var at: Int64

    public init(e: String, at: Int64) {
        self.e = e
        self.at = at
    }
}

public struct BoardDoc: Codable, Equatable, Sendable {
    public var schema: Int
    public var rev: Int64
    public var updatedBy: String
    public var updatedAtMs: Int64
    public var frameId: String
    public var background: String
    public var elements: [String: BoardElement]
    public var reactions: [String: BoardReaction]

    public init(
        schema: Int = 1, rev: Int64 = 0, updatedBy: String = "", updatedAtMs: Int64 = 0,
        frameId: String = "chalk_classic", background: String = "black",
        elements: [String: BoardElement] = [:], reactions: [String: BoardReaction] = [:]
    ) {
        self.schema = schema; self.rev = rev; self.updatedBy = updatedBy; self.updatedAtMs = updatedAtMs
        self.frameId = frameId; self.background = background
        self.elements = elements; self.reactions = reactions
    }

    private enum CodingKeys: String, CodingKey {
        case schema, rev, updatedBy, updatedAtMs, frameId, background, elements, reactions
    }

    /// Missing keys take the Kotlin defaults (the Kotlin encoder omits default values).
    public init(from decoder: Decoder) throws {
        let v = try decoder.container(keyedBy: CodingKeys.self)
        schema = try v.decodeIfPresent(Int.self, forKey: .schema) ?? 1
        rev = try v.decodeIfPresent(Int64.self, forKey: .rev) ?? 0
        updatedBy = try v.decodeIfPresent(String.self, forKey: .updatedBy) ?? ""
        updatedAtMs = try v.decodeIfPresent(Int64.self, forKey: .updatedAtMs) ?? 0
        frameId = try v.decodeIfPresent(String.self, forKey: .frameId) ?? "chalk_classic"
        background = try v.decodeIfPresent(String.self, forKey: .background) ?? "black"
        elements = try v.decodeIfPresent([String: BoardElement].self, forKey: .elements) ?? [:]
        reactions = try v.decodeIfPresent([String: BoardReaction].self, forKey: .reactions) ?? [:]
    }
}

public struct BoardPatch: Equatable, Sendable {
    public var set: [String: BoardElement]
    public var delete: Set<String>
    public var frameId: String?
    public var background: String?

    public init(
        set: [String: BoardElement] = [:], delete: Set<String> = [],
        frameId: String? = nil, background: String? = nil
    ) {
        self.set = set; self.delete = delete; self.frameId = frameId; self.background = background
    }

    public var isEmpty: Bool {
        self.set.isEmpty && delete.isEmpty && frameId == nil && background == nil
    }
}

public enum BoardJson {
    public static func encode(_ doc: BoardDoc) throws -> Data {
        let enc = JSONEncoder()
        enc.outputFormatting = [.sortedKeys]
        return try enc.encode(doc)
    }

    /// nil on any failure.
    public static func decode(_ data: Data) -> BoardDoc? {
        try? JSONDecoder().decode(BoardDoc.self, from: data)
    }

    public static func decode(_ text: String) -> BoardDoc? {
        decode(Data(text.utf8))
    }
}

public enum BoardIds {
    private static let alphabet = Array("ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789")
    public static let length = 12

    public static func newId() -> String {
        String((0..<length).map { _ in alphabet[Int.random(in: 0..<alphabet.count)] })
    }
}

/// The widget reads the board JSON from the App Group (not a PNG) so it can draw each expiry state itself.
public enum BoardWidgetContract {
    public static let kind = "InLoveBoardWidget"
    public static let fileName = "board_widget.json"
    public static let appGroup = WidgetSnapshotStorage.appGroupIdentifier
}
