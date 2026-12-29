import XCTest
@testable import InLoveIosCore
#if canImport(CoreGraphics)
import CoreGraphics
#endif

final class CoupleBoardTests: XCTestCase {
    private let day: Int64 = 86_400_000

    private func stroke(at: Int64 = 1_000, z: Int = 0, w: Int = 2, c: String = "#FFFFFF", b: String = "pen") -> BoardElement {
        BoardElement(t: "stroke", by: "u1", at: at, z: z, c: c, w: w, b: b, p: StrokeCodec.encode([QPoint(0, 0), QPoint(10, 0), QPoint(10, 10)], epsilon: 0.0))
    }

    private func doc(_ elements: [String: BoardElement]) -> BoardDoc {
        BoardDoc(elements: elements)
    }

    // MARK: codec

    func testGoldenVectorsEncode() {
        XCTAssertEqual("AwAAFAAAFA==", StrokeCodec.encode([QPoint(0, 0), QPoint(10, 0), QPoint(10, 10)], epsilon: 0.0))
        XCTAssertEqual("Av4P/g8tAA==", StrokeCodec.encode([QPoint(1023, 1023), QPoint(1000, 1023)], epsilon: 0.0))
        XCTAssertEqual("AA==", StrokeCodec.encode([]))
    }

    func testGoldenVectorsDecode() {
        XCTAssertEqual([QPoint(0, 0), QPoint(10, 0), QPoint(10, 10)], StrokeCodec.decode("AwAAFAAAFA=="))
        XCTAssertEqual([QPoint(1023, 1023), QPoint(1000, 1023)], StrokeCodec.decode("Av4P/g8tAA=="))
        XCTAssertEqual([], StrokeCodec.decode("AA=="))
    }

    private func lcgWalk(count: Int, step: Int, seed: UInt64) -> [QPoint] {
        var state = seed
        func next(_ bound: Int) -> Int {
            state = state &* 6364136223846793005 &+ 1442695040888963407
            return Int((state >> 33) % UInt64(bound))
        }
        var x = 512
        var y = 512
        return (0..<count).map { _ in
            x = min(max(x + next(2 * step + 1) - step, 0), 1023)
            y = min(max(y + next(2 * step + 1) - step, 0), 1023)
            return QPoint(x, y)
        }
    }

    func testRandomWalkRoundTripsToSimplified() {
        let walk = lcgWalk(count: 500, step: 9, seed: 42)
        var deduped: [QPoint] = []
        for p in walk where deduped.last != p { deduped.append(p) }
        XCTAssertEqual(StrokeCodec.simplify(deduped, epsilon: 2.0), StrokeCodec.decode(StrokeCodec.encode(walk)))
    }

    func testStraightLineSimplifiesToTwoPoints() {
        let line = (0..<100).map { QPoint($0 * 10, $0 * 10) }
        XCTAssertEqual([line[0], line[99]], StrokeCodec.simplify(line, epsilon: 0.0))
    }

    func testOutAndBackStrokeKeepsItsTurn() {
        let pts = [QPoint(0, 0), QPoint(1023, 0), QPoint(1, 0)]
        XCTAssertEqual(pts, StrokeCodec.simplify(pts, epsilon: 2.0))
    }

    func testMalformedInputDecodesToEmpty() {
        for bad in ["!!!", "", "Aw==", "AgAA", "AQAAAA=="] {
            XCTAssertEqual([], StrokeCodec.decode(bad), bad)
        }
    }

    func testHugeStrokeFitsInLimit() {
        let pts = lcgWalk(count: 20_000, step: 600, seed: 7)
        let encoded = StrokeCodec.encode(pts)
        XCTAssertLessThanOrEqual(encoded.count, 8192)
        XCTAssertGreaterThanOrEqual(StrokeCodec.decode(encoded).count, 2)
    }

    func testQuantizeRoundsAndClamps() {
        XCTAssertEqual(0, StrokeCodec.quantize(0, extent: 100))
        XCTAssertEqual(1023, StrokeCodec.quantize(100, extent: 100))
        XCTAssertEqual(1023, StrokeCodec.quantize(500, extent: 100))
        XCTAssertEqual(0, StrokeCodec.quantize(-5, extent: 100))
        XCTAssertEqual(0, StrokeCodec.quantize(50, extent: 0))
        XCTAssertEqual(512, StrokeCodec.quantize(50, extent: 100))
    }

    // MARK: json and policy

    func testJsonDefaultsAndRoundTrip() throws {
        let decoded = try XCTUnwrap(BoardJson.decode(#"{"elements":{"a":{"t":"icon","by":"u","at":5,"k":"❤️","x":1,"y":2,"size":3}}}"#))
        XCTAssertEqual(1, decoded.schema)
        XCTAssertEqual("chalk_classic", decoded.frameId)
        XCTAssertEqual("black", decoded.background)
        XCTAssertEqual(0, decoded.elements["a"]?.z)
        var full = doc(["a": stroke(z: 3), "b": stroke(at: 9)])
        full.frameId = "hearts"
        full.reactions["r"] = BoardReaction(e: "❤️", at: 7)
        let data = try BoardJson.encode(full)
        XCTAssertEqual(full, BoardJson.decode(data))
        XCTAssertNil(BoardJson.decode("not json"))
    }

    func testPolicyRules() {
        XCTAssertEqual(2, BoardPolicy.nearestFreeWidth(1))
        XCTAssertEqual(2, BoardPolicy.nearestFreeWidth(3))
        XCTAssertEqual(4, BoardPolicy.nearestFreeWidth(5))
        XCTAssertEqual("#FFFFFF", BoardPolicy.nearestFreeColor("zzz"))
        XCTAssertEqual("#FFFFFF", BoardPolicy.nearestFreeColor(nil))
        XCTAssertEqual("#FF5C8A", BoardPolicy.nearestFreeColor("#FF0000"))
        XCTAssertFalse(BoardPolicy.isProElement(stroke()))
        XCTAssertTrue(BoardPolicy.isProElement(stroke(b: "neon")))
        XCTAssertTrue(BoardPolicy.isProElement(stroke(w: 5)))
        let low = BoardPolicy.downgrade(stroke(w: 5, c: "#FF0000", b: "neon"))
        XCTAssertEqual("pen", low?.b)
        XCTAssertEqual(4, low?.w)
        XCTAssertEqual("#FF5C8A", low?.c)
        let proIcon = BoardElement(t: "icon", by: "u", at: 1, x: 1, y: 1, size: 1, k: "💕")
        XCTAssertTrue(BoardPolicy.isProElement(proIcon))
        XCTAssertNil(BoardPolicy.downgrade(proIcon))
        XCTAssertTrue(BoardPolicy.isValidEmoji("💕"))
        XCTAssertFalse(BoardPolicy.isValidEmoji("x"))
        XCTAssertEqual(24, BoardPolicy.freeEmoji.count)
        XCTAssertEqual(126, BoardPolicy.proEmoji.count)
        XCTAssertEqual("hearts", BoardPolicy.frameStyle("hearts").id)
        XCTAssertEqual("chalk_classic", BoardPolicy.frameStyle("nope").id)
    }

    // MARK: diff, rebase, expiry

    func testDiffApplyRoundTrip() {
        let base = doc(["a": stroke(), "b": stroke(at: 2)])
        var draft = base
        draft.elements.removeValue(forKey: "a")
        draft.elements["c"] = stroke(at: 3)
        draft.background = "navy"
        let patch = BoardDiff.diff(base, draft)
        XCTAssertEqual(["a"], patch.delete)
        XCTAssertEqual(["c"], Set(patch.set.keys))
        XCTAssertNil(patch.frameId)
        XCTAssertEqual("navy", patch.background)
        XCTAssertEqual(draft, BoardDiff.apply(base, patch))
        XCTAssertTrue(BoardDiff.diff(base, base).isEmpty)
        XCTAssertEqual(draft.elements, BoardDiff.apply(nil, BoardDiff.diff(nil, draft)).elements)
    }

    func testUndoSnapshotRebasedOntoPartnerAddition() {
        let base = doc([:])
        let mine = doc(["a": stroke()])
        let partnerBase = doc(["p": stroke(at: 5)])
        // undo snapshot = the empty board: the partner's stroke must survive
        XCTAssertEqual(["p"], Set(BoardDiff.rebase(base, partnerBase, base).elements.keys))
        XCTAssertEqual(["a", "p"], Set(BoardDiff.rebase(base, partnerBase, mine).elements.keys))
        XCTAssertEqual(0, BoardDiff.nextZ(doc([:])))
        XCTAssertEqual(4, BoardDiff.nextZ(doc(["a": stroke(z: 3)])))
    }

    func testExpiryBoundary() {
        let now: Int64 = 10 * day
        let d = doc(["old": stroke(at: now - day), "fresh": stroke(at: now - day + 1)])
        XCTAssertEqual(["fresh"], Set(BoardExpiry.visible(d, nowMs: now).elements.keys))
        XCTAssertEqual(["old"], BoardExpiry.expiredIds(d, nowMs: now))
        XCTAssertEqual(now + 1, BoardExpiry.nextExpiryMs(d, nowMs: now))
        XCTAssertNil(BoardExpiry.nextExpiryMs(doc([:]), nowMs: now))
    }

    func testHugeAtDoesNotTrapAndIsRejectedAsInsane() {
        let now: Int64 = 10 * day
        let huge = stroke(at: Int64.max - 5)
        let d = doc(["huge": huge, "ok": stroke(at: now - 1)])
        // Overflowing `at + ttl` is dropped (never expires); the sane element still has its expiry.
        XCTAssertEqual(now - 1 + day, BoardExpiry.nextExpiryMs(d, nowMs: now))
        XCTAssertEqual([now - 1 + day], BoardExpiry.widgetTimeline(doc: d, now: Date(timeIntervalSince1970: Double(now) / 1000)).dates.dropFirst().map { Int64(($0.timeIntervalSince1970 * 1000).rounded()) })
        XCTAssertTrue(BoardExpiry.isSaneAt(0))
        XCTAssertTrue(BoardExpiry.isSaneAt(BoardExpiry.maxAtMs))
        XCTAssertFalse(BoardExpiry.isSaneAt(-1))
        XCTAssertFalse(BoardExpiry.isSaneAt(BoardExpiry.maxAtMs + 1))
        XCTAssertFalse(BoardExpiry.isSaneAt(Int64.max))
    }

    func testProPaletteHasEighteenDistinctHexColors() {
        XCTAssertEqual(18, BoardPolicy.proColors.count)
        XCTAssertEqual(18, Set(BoardPolicy.proColors).count)
        XCTAssertTrue(BoardPolicy.proColors.allSatisfy { $0.count == 7 && $0.hasPrefix("#") })
    }

    func testOrderedAndHit() {
        let d = doc(["b": stroke(at: 1, z: 1), "a": stroke(at: 1, z: 0), "c": stroke(at: 0, z: 1)])
        XCTAssertEqual(["a", "c", "b"], BoardExpiry.ordered(d).map { $0.id })
        XCTAssertEqual("b", BoardHitTest.hit(d, x: 5, y: 0))
        XCTAssertNil(BoardHitTest.hit(d, x: 900, y: 900))
    }

    func testWidgetTimelineCapsAtTenAndSetsMore() {
        let now = Date(timeIntervalSince1970: 1_000_000)
        let nowMs = Int64(now.timeIntervalSince1970 * 1000)
        var many: [String: BoardElement] = [:]
        for i in 0..<12 { many["e\(i)"] = stroke(at: nowMs - 1000 + Int64(i) * 10) }
        let capped = BoardExpiry.widgetTimeline(doc: doc(many), now: now)
        XCTAssertEqual(10, capped.dates.count)
        XCTAssertEqual(now, capped.dates[0])
        XCTAssertTrue(capped.more)
        XCTAssertEqual(capped.dates, capped.dates.sorted())
        let few = BoardExpiry.widgetTimeline(doc: doc(["a": stroke(at: nowMs), "b": stroke(at: nowMs)]), now: now)
        XCTAssertEqual(2, few.dates.count) // now + one distinct expiry
        XCTAssertFalse(few.more)
    }

    // MARK: store

    func testWidgetStoreRoundTrip() throws {
        let dir = FileManager.default.temporaryDirectory.appendingPathComponent("board-\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: dir) }
        let store = BoardWidgetStore(directory: dir)
        XCTAssertNil(store.read())
        let d = doc(["a": stroke()])
        try store.write(doc: d)
        XCTAssertEqual(d, store.read())
        try Data("garbage".utf8).write(to: dir.appendingPathComponent(BoardWidgetContract.fileName))
        XCTAssertNil(store.read())
        store.clear()
        XCTAssertNil(store.read())
        XCTAssertEqual("InLoveBoardWidget", BoardWidgetContract.kind)
    }

    // MARK: renderer

    #if canImport(CoreGraphics) && canImport(CoreText)
    private func centrePixel(_ d: BoardDoc, now: Date = Date(timeIntervalSince1970: 0)) throws -> [UInt8] {
        let n = 512
        let ctx = try XCTUnwrap(CGContext(
            data: nil, width: n, height: n, bitsPerComponent: 8, bytesPerRow: n * 4,
            space: try XCTUnwrap(CGColorSpace(name: CGColorSpace.sRGB)), bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
        ))
        ctx.translateBy(x: 0, y: CGFloat(n))
        ctx.scaleBy(x: 1, y: -1)
        BoardCGRenderer.draw(in: ctx, doc: d, now: now, size: CGFloat(n))
        let p = try XCTUnwrap(ctx.data).assumingMemoryBound(to: UInt8.self)
        let o = (n / 2 * n + n / 2) * 4
        return [p[o], p[o + 1], p[o + 2]]
    }

    /// #1B1B1B is a dark grey; CGColor(red:) is Generic RGB on macOS, so the exact byte drifts per colour space.
    private func isDarkGrey(_ px: [UInt8]) -> Bool {
        px.allSatisfy { $0 < 64 } && (px.max()! - px.min()!) <= 4
    }

    func testRendererEmptyBoardShowsBackgroundAndStrokeChangesCentre() throws {
        let empty = try centrePixel(BoardDoc())
        XCTAssertTrue(isDarkGrey(empty), "\(empty)")
        let line = BoardElement(
            t: "stroke", by: "u", at: 0, c: "#FFFFFF", w: 5, b: "pen",
            p: StrokeCodec.encode([QPoint(100, 512), QPoint(900, 512)], epsilon: 0.0)
        )
        XCTAssertTrue(try centrePixel(doc(["l": line])).allSatisfy { $0 > 200 })
        // expired element is not drawn
        XCTAssertEqual(empty, try centrePixel(doc(["l": line]), now: Date(timeIntervalSince1970: 2 * 86_400)))
    }
    #endif

    func testHasActiveElementsAndRemainingUntilEmpty() throws {
        let elem = stroke(at: 1_000)
        let d = doc(["s": elem])
        XCTAssertTrue(BoardExpiry.hasActiveElements(d, nowMs: 1_000 + day - 1_000))
        XCTAssertEqual(1_000, BoardExpiry.remainingUntilEmptyMs(d, nowMs: 1_000 + day - 1_000))
        XCTAssertFalse(BoardExpiry.hasActiveElements(d, nowMs: 1_000 + day + 1_000))
        XCTAssertNil(BoardExpiry.remainingUntilEmptyMs(d, nowMs: 1_000 + day + 1_000))

        let legacyJson = #"{"version":1,"coupleTitle":"InLove","partner1Name":"A","partner2Name":"B","loveDays":100,"startDateIso":"2026-01-01","nextOccasionTitle":"","redacted":false,"updatedAtEpochMs":0}"#
        let decoded = try WidgetSnapshotStorage.decodeJSON(legacyJson)
        XCTAssertTrue(decoded.fallbackToLoveDaysOnExpiry)
    }
}
