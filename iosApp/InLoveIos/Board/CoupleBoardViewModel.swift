import Foundation
import InLoveIosCore
import SwiftUI

enum BoardTool: String, CaseIterable, Identifiable {
    case pen, eraser, text, icon, move
    var id: String { rawValue }
}

/// Board copy from Localizable.strings, honouring the in-app language switch (not only the system language).
struct BoardL10n {
    let isEnglish: Bool

    private var bundle: Bundle {
        Bundle.main.path(forResource: isEnglish ? "en" : "vi", ofType: "lproj").flatMap { Bundle(path: $0) } ?? .main
    }

    func callAsFunction(_ key: String) -> String {
        NSLocalizedString(key, bundle: bundle, comment: "")
    }

    func partnerReacted(_ emoji: String) -> String {
        String(format: self("board.partner_reacted"), emoji)
    }
}

/// Mirrors the Android board view model (T21) on InLoveIosCore: edits a draft, rebases it on every server snapshot,
/// undo/redo (cap 50), diff-send, expiry ticker, Pro checks, keepsake and widget refresh.
@MainActor
final class CoupleBoardViewModel: ObservableObject {
    @Published private(set) var draft = BoardDoc()
    @Published private(set) var base: BoardDoc?
    @Published private(set) var renderNow = Date()
    @Published private(set) var undoCount = 0
    @Published private(set) var redoCount = 0
    @Published private(set) var isSending = false
    @Published private(set) var isPaired = false
    @Published var message: String?

    @Published var tool: BoardTool = .pen
    @Published var color = BoardPolicy.freeColors[0]
    @Published var width = BoardPolicy.freeWidths[0]
    @Published var brush = BoardPolicy.freeBrushes[0]
    @Published var emoji = BoardPolicy.freeEmoji[0]
    @Published var textSize = 3
    /// Set by a Pro lock tap; the view presents the paywall from inside the board sheet and resets it.
    @Published var paywallRequested = false

    var l10n: BoardL10n
    private let service: BoardFirestoreService
    private let relIdProvider: @MainActor () -> String?
    private let uidProvider: @MainActor () -> String?
    private let isProProvider: @MainActor () -> Bool

    private var activeRelId: String?
    private var activeUid: String?
    private var stopListening: (() -> Void)?
    private var undoStack: [BoardDoc] = []
    private var redoStack: [BoardDoc] = []
    private var tickerTask: Task<Void, Never>?
    /// Bumped by start() and stop(); a queued listener callback from an older generation is ignored.
    private var listenerGeneration = 0
    private var lastPartnerReactionAt: Int64 = 0
    private var moveSnapshot: BoardDoc?
    private var moveId: String?
    private var moveStart: QPoint?

    init(
        isEnglish: Bool,
        relIdProvider: @escaping @MainActor () -> String?,
        isPro: @escaping @MainActor () -> Bool,
        uidProvider: @escaping @MainActor () -> String? = { BoardAuth.currentUid() },
        service: BoardFirestoreService = BoardFirestoreService()
    ) {
        l10n = BoardL10n(isEnglish: isEnglish)
        self.relIdProvider = relIdProvider
        self.isProProvider = isPro
        self.uidProvider = uidProvider
        self.service = service
    }

    deinit {
        tickerTask?.cancel()
        stopListening?()
    }

    var isPro: Bool { isProProvider() }
    var uid: String { activeUid ?? "" }
    var hasUnsent: Bool { !currentPatch().isEmpty }
    var canUndo: Bool { undoCount > 0 }
    var canRedo: Bool { redoCount > 0 }
    var myReaction: String? { draft.reactions[uid].flatMap { visibleReaction($0) } }
    var partnerReaction: String? {
        draft.reactions.first { $0.key != uid && visibleReaction($0.value) != nil }?.value.e
    }

    private func nowMs() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

    private func visibleReaction(_ r: BoardReaction) -> String? {
        r.at > nowMs() - BoardPolicy.ttlMs ? r.e : nil
    }

    // MARK: lifecycle

    /// Starts listening. Unpaired, signed out or without the SDK: stays in the "not paired" state.
    func start() {
        stop()
        guard BoardFirestoreService.isAvailable, let relId = relIdProvider(), let uid = uidProvider() else {
            isPaired = false
            return
        }
        activeRelId = relId
        activeUid = uid
        isPaired = true
        let generation = listenerGeneration
        stopListening = service.listen(
            relId: relId,
            onData: { [weak self] doc in
                Task { @MainActor in
                    guard let self, self.listenerGeneration == generation else { return }
                    self.handleSnapshot(doc, relId: relId, uid: uid)
                }
            },
            onError: { [weak self] denied in
                Task { @MainActor in
                    guard let self, denied, self.listenerGeneration == generation else { return }
                    self.clearWidgetIfCurrent(relId)
                    self.stop()
                }
            }
        )
    }

    func stop() {
        listenerGeneration += 1
        stopListening?()
        stopListening = nil
        tickerTask?.cancel()
        tickerTask = nil
        isPaired = false
    }

    /// Call on foreground and after sign-in changes: a different pair or user clears the widget copy and restarts.
    func refreshIdentity() {
        guard activeRelId != nil else { return }
        if relIdProvider() != activeRelId || uidProvider() != activeUid {
            BoardWidgetOwner.clear()
            if uidProvider() != activeUid { BoardPushRegistrar.registerCurrentToken() }
            draft = BoardDoc()
            base = nil
            undoStack = []
            redoStack = []
            syncCounts()
            start()
        }
    }

    private func clearWidgetIfCurrent(_ relId: String) {
        if relId == activeRelId { BoardWidgetOwner.clearIfOwned(by: relId) }
    }

    // MARK: snapshots

    private func handleSnapshot(_ doc: BoardDoc?, relId: String, uid: String) {
        guard relId == relIdProvider(), uid == uidProvider() else {
            if relId == activeRelId { refreshIdentity() }
            return
        }
        let old = base
        draft = BoardDiff.rebase(old, doc, draft)
        undoStack = undoStack.map { BoardDiff.rebase(old, doc, $0) }
        redoStack = redoStack.map { BoardDiff.rebase(old, doc, $0) }
        moveSnapshot = moveSnapshot.map { BoardDiff.rebase(old, doc, $0) }
        base = doc
        renderNow = Date()
        if let doc {
            BoardWidgetOwner.write(doc, relId: relId, uid: uid)
            announcePartnerReaction(doc)
        }
        scheduleTicker()
    }

    private func announcePartnerReaction(_ doc: BoardDoc) {
        guard let r = doc.reactions.first(where: { $0.key != uid })?.value,
              r.at > lastPartnerReactionAt else { return }
        if lastPartnerReactionAt != 0, visibleReaction(r) != nil { message = l10n.partnerReacted(r.e) }
        lastPartnerReactionAt = r.at
    }

    // MARK: expiry ticker

    /// One sleeping task aimed at the next expiry; restarted on every change. Only `renderNow` moves, so the canvas redraws.
    private func scheduleTicker() {
        tickerTask?.cancel()
        let nowMs = nowMs()
        guard let next = BoardExpiry.nextExpiryMs(draft, nowMs: nowMs) else { return }
        let delayMs = min(max(next - nowMs, 0) + 50, 3_600_000)
        tickerTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: UInt64(delayMs) * 1_000_000)
            if Task.isCancelled { return }
            self?.renderNow = Date()
            self?.scheduleTicker()
        }
    }

    // MARK: editing

    private func syncCounts() {
        undoCount = undoStack.count
        redoCount = redoStack.count
    }

    private func commit(_ next: BoardDoc) {
        guard next != draft else { return }
        undoStack.append(draft)
        if undoStack.count > BoardPolicy.maxUndo { undoStack.removeFirst() }
        redoStack = []
        draft = next
        renderNow = Date()
        syncCounts()
        scheduleTicker()
    }

    func undo() {
        guard let prev = undoStack.popLast() else { return }
        redoStack.append(draft)
        draft = prev
        renderNow = Date()
        syncCounts()
        scheduleTicker()
    }

    func redo() {
        guard let next = redoStack.popLast() else { return }
        undoStack.append(draft)
        draft = next
        renderNow = Date()
        syncCounts()
        scheduleTicker()
    }

    private func lockedMessage() {
        message = l10n("board.pro_only")
        paywallRequested = true
    }

    func selectColor(_ hex: String) {
        if !BoardPolicy.freeColors.contains(hex) && !isPro { return lockedMessage() }
        color = hex
    }

    func selectWidth(_ w: Int) {
        if !BoardPolicy.freeWidths.contains(w) && !isPro { return lockedMessage() }
        width = w
    }

    func selectBrush(_ b: String) {
        if !BoardPolicy.freeBrushes.contains(b) && !isPro { return lockedMessage() }
        brush = b
    }

    func selectEmoji(_ e: String) {
        if !BoardPolicy.freeEmoji.contains(e) && !isPro { return lockedMessage() }
        emoji = e
    }

    func setFrame(_ id: String) {
        if BoardPolicy.isProFrame(id) && !isPro { return lockedMessage() }
        var next = draft
        next.frameId = id
        commit(next)
    }

    func setBackground(_ id: String) {
        if BoardPolicy.isProBackground(id) && !isPro { return lockedMessage() }
        var next = draft
        next.background = id
        commit(next)
    }

    /// False (with the "full" message) when the board has no room for another element. Expired elements do not count.
    private func hasRoom() -> Bool {
        if BoardExpiry.visible(draft, nowMs: nowMs()).elements.count >= BoardPolicy.maxElements {
            message = l10n("board.full")
            return false
        }
        return true
    }

    private func add(_ element: BoardElement) {
        guard hasRoom() else { return }
        var next = draft
        next.elements[BoardIds.newId()] = element
        commit(next)
    }

    /// Board units (0...1023); the view converts from points with `StrokeCodec.quantize`.
    func addStroke(_ points: [QPoint]) {
        guard !points.isEmpty else { return }
        add(BoardElement(
            t: BoardElementType.stroke, by: uid, at: nowMs(), z: BoardDiff.nextZ(draft),
            c: color, w: width, b: brush, p: StrokeCodec.encode(points)
        ))
    }

    func addText(_ raw: String, x: Int, y: Int) {
        let s = String(raw.trimmingCharacters(in: .whitespacesAndNewlines).prefix(BoardPolicy.maxText))
        guard !s.isEmpty else { return }
        add(BoardElement(
            t: BoardElementType.text, by: uid, at: nowMs(), z: BoardDiff.nextZ(draft),
            c: color, s: s, x: x, y: y, size: textSize, f: BoardPolicy.fonts[0]
        ))
    }

    func addIcon(x: Int, y: Int) {
        add(BoardElement(
            t: BoardElementType.icon, by: uid, at: nowMs(), z: BoardDiff.nextZ(draft),
            x: x, y: y, size: 3, k: emoji, r: 0
        ))
    }

    func erase(x: Int, y: Int) {
        guard let id = BoardHitTest.hit(BoardExpiry.visible(draft, nowMs: nowMs()), x: x, y: y) else { return }
        var next = draft
        next.elements.removeValue(forKey: id)
        commit(next)
    }

    // MARK: move (one undo step per drag)

    func beginMove(x: Int, y: Int) {
        guard let id = BoardHitTest.hit(BoardExpiry.visible(draft, nowMs: nowMs()), x: x, y: y) else { return }
        moveId = id
        moveStart = QPoint(x, y)
        moveSnapshot = draft
    }

    func updateMove(x: Int, y: Int) {
        guard let id = moveId, let start = moveStart, let snap = moveSnapshot,
              let original = snap.elements[id] else { return }
        let dx = x - start.x
        let dy = y - start.y
        var moved = original
        if original.t == BoardElementType.stroke {
            let pts = StrokeCodec.decode(original.p ?? "").map {
                QPoint(min(max($0.x + dx, 0), BoardPolicy.coordMax), min(max($0.y + dy, 0), BoardPolicy.coordMax))
            }
            moved.p = StrokeCodec.encode(pts)
        } else {
            moved.x = min(max((original.x ?? 0) + dx, 0), BoardPolicy.coordMax)
            moved.y = min(max((original.y ?? 0) + dy, 0), BoardPolicy.coordMax)
        }
        var next = snap
        next.elements[id] = moved
        draft = next
    }

    func endMove() {
        defer {
            moveId = nil
            moveStart = nil
            moveSnapshot = nil
        }
        guard let snap = moveSnapshot, snap != draft else { return }
        undoStack.append(snap)
        if undoStack.count > BoardPolicy.maxUndo { undoStack.removeFirst() }
        redoStack = []
        syncCounts()
    }

    // MARK: send / react / keepsake

    private func currentPatch() -> BoardPatch {
        let now = nowMs()
        let expired = BoardExpiry.expiredIds(draft, nowMs: now)
        var patch = BoardDiff.diff(base, draft)
        patch.set = patch.set.filter { !expired.contains($0.key) }
        // Like Android: expired STORED elements are deleted (frees the 300-element cap), computed from the base alone.
        patch.delete.formUnion(BoardExpiry.expiredIds(base ?? BoardDoc(), nowMs: now))
        return patch
    }

    func send() async {
        guard !isSending, let relId = activeRelId, let uid = activeUid else { return }
        let patch = currentPatch()
        if patch.isEmpty { return }
        // Only new elements or a changed Pro attribute need Pro: moving a partner's Pro element stays free.
        let needsPro = patch.set.contains(where: { id, e in
            guard BoardPolicy.isProElement(e) else { return false }
            guard let old = base?.elements[id] else { return true }
            return e.b != old.b || e.c != old.c || e.w != old.w || e.k != old.k
        })
            || (patch.frameId.map(BoardPolicy.isProFrame) ?? false)
            || (patch.background.map(BoardPolicy.isProBackground) ?? false)
        if needsPro && !isPro { return lockedMessage() }
        isSending = true
        defer { isSending = false }
        switch await service.send(relId: relId, uid: uid, patch: patch) {
        case .sent:
            undoStack = []
            redoStack = []
            syncCounts()
        case .queuedOffline:
            undoStack = []
            redoStack = []
            syncCounts()
            message = l10n("board.queued")
        case .failed:
            message = l10n("board.send_failed")
        }
    }

    func react(_ emoji: String) async {
        guard let relId = activeRelId, let uid = activeUid else { return }
        await service.react(relId: relId, uid: uid, emoji: myReaction == emoji ? nil : emoji)
    }

    func saveKeepsake() async {
        guard isPro else { return lockedMessage() }
        guard let relId = activeRelId else { return }
        switch await service.saveKeepsake(relId: relId) {
        case .saved: message = l10n("board.keepsake_saved")
        case .empty: message = l10n("board.keepsake_empty")
        case .failed: message = l10n("board.keepsake_failed")
        }
    }
}
