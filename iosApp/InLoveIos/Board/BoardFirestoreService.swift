import Foundation
import InLoveIosCore
#if canImport(FirebaseFirestore)
import FirebaseFirestore
#endif
#if canImport(FirebaseFunctions)
import FirebaseFunctions
#endif
#if canImport(FirebaseAuth)
import FirebaseAuth
#endif
#if canImport(WidgetKit)
import WidgetKit
#endif

enum BoardSendResult { case sent, queuedOffline, failed }

enum BoardFetchResult {
    case found(BoardDoc?)
    case denied
    case unavailable
}

enum BoardKeepsakeResult { case saved, empty, failed }

/// Signed-in user id (nil without the Firebase Auth SDK or when signed out).
enum BoardAuth {
    static func currentUid() -> String? {
        #if canImport(FirebaseAuth)
        return Auth.auth().currentUser?.uid
        #else
        return nil
        #endif
    }
}

/// The app writes the board JSON for the widget; the widget draws it itself (plan T22/T23).
enum BoardWidgetSync {
    static func write(_ doc: BoardDoc) {
        try? BoardWidgetStore().write(doc: doc)
        reload()
    }

    static func clear() {
        BoardWidgetStore().clear()
        reload()
    }

    static func reload() {
        #if canImport(WidgetKit)
        WidgetCenter.shared.reloadTimelines(ofKind: BoardWidgetContract.kind)
        #endif
    }
}

/// Pure map <-> BoardDoc conversion; mirrors app/.../data/board/BoardFirestoreMapper.kt (same field paths).
/// Sentinels (delete / serverTimestamp / increment) are injected by the caller so this stays SDK-free.
enum BoardFirestoreMapper {
    static func fromData(_ data: [String: Any]?) -> BoardDoc? {
        guard let data else { return nil }
        var elements: [String: BoardElement] = [:]
        for (id, raw) in (data["elements"] as? [String: Any]) ?? [:] {
            if let e = parseElement(raw as? [String: Any]) { elements[id] = e }
        }
        var reactions: [String: BoardReaction] = [:]
        for (uid, raw) in (data["reactions"] as? [String: Any]) ?? [:] {
            guard let m = raw as? [String: Any], let e = m["e"] as? String,
                  let at = (m["at"] as? NSNumber)?.int64Value, BoardExpiry.isSaneAt(at) else { continue }
            reactions[uid] = BoardReaction(e: e, at: at)
        }
        let d = BoardDoc()
        return BoardDoc(
            schema: (data["schema"] as? NSNumber)?.intValue ?? d.schema,
            rev: (data["rev"] as? NSNumber)?.int64Value ?? d.rev,
            updatedBy: data["updatedBy"] as? String ?? d.updatedBy,
            updatedAtMs: toMs(data["updatedAt"]),
            frameId: data["frameId"] as? String ?? d.frameId,
            background: data["background"] as? String ?? d.background,
            elements: elements,
            reactions: reactions
        )
    }

    private static func toMs(_ v: Any?) -> Int64 {
        #if canImport(FirebaseFirestore)
        if let t = v as? Timestamp { return Int64(t.dateValue().timeIntervalSince1970 * 1000) }
        #endif
        if let d = v as? Date { return Int64(d.timeIntervalSince1970 * 1000) }
        return 0
    }

    private static func parseElement(_ m: [String: Any]?) -> BoardElement? {
        guard let m, let t = m["t"] as? String, let by = m["by"] as? String,
              let at = (m["at"] as? NSNumber)?.int64Value, BoardExpiry.isSaneAt(at) else { return nil }
        func str(_ k: String) -> String? { m[k] as? String }
        func int(_ k: String) -> Int? { (m[k] as? NSNumber)?.intValue }
        return BoardElement(
            t: t, by: by, at: at, z: int("z") ?? 0,
            c: str("c"), w: int("w"), b: str("b"), p: str("p"),
            s: str("s"), x: int("x"), y: int("y"), size: int("size"),
            f: str("f"), k: str("k"), r: int("r")
        )
    }

    static func elementToMap(_ e: BoardElement) -> [String: Any] {
        var out: [String: Any] = ["t": e.t, "by": e.by, "at": e.at, "z": e.z]
        if let v = e.c { out["c"] = v }
        if let v = e.w { out["w"] = v }
        if let v = e.b { out["b"] = v }
        if let v = e.p { out["p"] = v }
        if let v = e.s { out["s"] = v }
        if let v = e.x { out["x"] = v }
        if let v = e.y { out["y"] = v }
        if let v = e.size { out["size"] = v }
        if let v = e.f { out["f"] = v }
        if let v = e.k { out["k"] = v }
        if let v = e.r { out["r"] = v }
        return out
    }

    /// Nested payload plus the field paths to merge.
    static func setPayload(
        uid: String, patch: BoardPatch, delete: Any, serverTimestamp: Any, increment: Any
    ) -> (payload: [String: Any], paths: [[String]]) {
        var payload: [String: Any] = [
            "schema": 1, "updatedBy": uid, "updatedAt": serverTimestamp, "rev": increment,
        ]
        var paths: [[String]] = [["schema"], ["updatedBy"], ["updatedAt"], ["rev"]]
        var elements: [String: Any] = [:]
        // A delete wins over a set of the same id, and each path appears once.
        for (id, e) in patch.set.sorted(by: { $0.key < $1.key }) where !patch.delete.contains(id) {
            elements[id] = elementToMap(e)
            paths.append(["elements", id])
        }
        for id in patch.delete.sorted() {
            elements[id] = delete
            paths.append(["elements", id])
        }
        if !elements.isEmpty { payload["elements"] = elements }
        if let f = patch.frameId {
            payload["frameId"] = f
            paths.append(["frameId"])
        }
        if let b = patch.background {
            payload["background"] = b
            paths.append(["background"])
        }
        return (payload, paths)
    }

    /// emoji == nil clears this user's reaction.
    static func reactionPayload(
        uid: String, emoji: String?, nowMs: Int64, delete: Any, serverTimestamp: Any
    ) -> (payload: [String: Any], paths: [[String]]) {
        let mine: Any = emoji.map { ["e": $0, "at": nowMs] as [String: Any] } ?? delete
        let payload: [String: Any] = [
            "schema": 1, "updatedBy": uid, "updatedAt": serverTimestamp, "reactions": [uid: mine],
        ]
        return (payload, [["schema"], ["updatedBy"], ["updatedAt"], ["reactions", uid]])
    }
}

/// Firestore boundary of the couple board. Without the SDK every call is a harmless no-op and `isAvailable` is false.
final class BoardFirestoreService {
    static var isAvailable: Bool {
        #if canImport(FirebaseFirestore)
        return true
        #else
        return false
        #endif
    }

    private static let sendTimeoutSeconds: Double = 5

    init() {}

    private func path(_ relId: String) -> String { "relationships/\(relId)/board/current" }

    /// Returns a closure that stops listening. `onError` gets `permissionDenied == true` when access was revoked.
    func listen(
        relId: String,
        onData: @escaping (BoardDoc?) -> Void,
        onError: @escaping (_ permissionDenied: Bool) -> Void
    ) -> () -> Void {
        #if canImport(FirebaseFirestore)
        let registration = Firestore.firestore().document(path(relId)).addSnapshotListener { snap, err in
            if let err {
                onError(Self.isPermissionDenied(err))
            } else {
                onData(snap.flatMap { $0.exists ? BoardFirestoreMapper.fromData($0.data()) : nil })
            }
        }
        return { registration.remove() }
        #else
        return {}
        #endif
    }

    /// A write that has not finished after 5 s stays queued by the SDK and may commit later: report `queuedOffline`.
    func send(relId: String, uid: String, patch: BoardPatch) async -> BoardSendResult {
        #if canImport(FirebaseFirestore)
        let built = BoardFirestoreMapper.setPayload(
            uid: uid, patch: patch, delete: FieldValue.delete(),
            serverTimestamp: FieldValue.serverTimestamp(), increment: FieldValue.increment(Int64(1))
        )
        return await write(relId: relId, payload: built.payload, paths: built.paths)
        #else
        return .failed
        #endif
    }

    func react(relId: String, uid: String, emoji: String?) async {
        #if canImport(FirebaseFirestore)
        let built = BoardFirestoreMapper.reactionPayload(
            uid: uid, emoji: emoji, nowMs: Int64(Date().timeIntervalSince1970 * 1000),
            delete: FieldValue.delete(), serverTimestamp: FieldValue.serverTimestamp()
        )
        _ = await write(relId: relId, payload: built.payload, paths: built.paths)
        #endif
    }

    /// Server read with no cache fallback: a cached read could resurrect a board the user can no longer see.
    func fetch(relId: String) async -> BoardFetchResult {
        #if canImport(FirebaseFirestore)
        do {
            let snap = try await Firestore.firestore().document(path(relId)).getDocument(source: .server)
            return .found(snap.exists ? BoardFirestoreMapper.fromData(snap.data()) : nil)
        } catch {
            return Self.isPermissionDenied(error) ? .denied : .unavailable
        }
        #else
        return .unavailable
        #endif
    }

    func saveKeepsake(relId: String) async -> BoardKeepsakeResult {
        #if canImport(FirebaseFunctions)
        do {
            let result = try await Functions.functions(region: "asia-southeast1")
                .httpsCallable("saveBoardKeepsake").call(["relId": relId])
            let id = (result.data as? [String: Any])?["id"] as? String
            return (id?.isEmpty == false) ? .saved : .failed
        } catch {
            let ns = error as NSError
            // The Cloud Function answers failed-precondition for an empty board.
            if ns.domain == FunctionsErrorDomain, ns.code == FunctionsErrorCode.failedPrecondition.rawValue {
                return .empty
            }
            return .failed
        }
        #else
        return .failed
        #endif
    }

    #if canImport(FirebaseFirestore)
    private static func isPermissionDenied(_ error: Error) -> Bool {
        let ns = error as NSError
        return ns.domain == FirestoreErrorDomain && ns.code == FirestoreErrorCode.permissionDenied.rawValue
    }

    private func write(relId: String, payload: [String: Any], paths: [[String]]) async -> BoardSendResult {
        let ref = Firestore.firestore().document(path(relId))
        let fields: [Any] = paths.map { FieldPath($0) }
        let timeout = Self.sendTimeoutSeconds
        // Race the write against a timer; the SDK keeps an unfinished write queued, so nothing is cancelled.
        return await withCheckedContinuation { (cont: CheckedContinuation<BoardSendResult, Never>) in
            let gate = ResumeOnce(cont)
            ref.setData(payload, mergeFields: fields) { error in
                gate.resume(error == nil ? .sent : .failed)
            }
            DispatchQueue.global().asyncAfter(deadline: .now() + timeout) { gate.resume(.queuedOffline) }
        }
    }
    #endif
}

/// Resumes a continuation at most once (the write callback and the timeout timer race).
private final class ResumeOnce: @unchecked Sendable {
    private let lock = NSLock()
    private var cont: CheckedContinuation<BoardSendResult, Never>?

    init(_ cont: CheckedContinuation<BoardSendResult, Never>) { self.cont = cont }

    func resume(_ value: BoardSendResult) {
        lock.lock()
        let c = cont
        cont = nil
        lock.unlock()
        c?.resume(returning: value)
    }
}
