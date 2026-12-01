import CryptoKit
import Foundation
import InLoveIosCore
import UIKit
import UserNotifications
#if canImport(FirebaseMessaging)
import FirebaseMessaging
#endif
#if canImport(FirebaseFirestore)
import FirebaseFirestore
#endif

/// Remembers whose board the widget file holds (relId + uid) and counts every write/clear, so a slow fetch can tell
/// that the account or pair changed while it waited (mirrors Android BoardWidgetCache's owner check).
/// ponytail: the owner lives in a sidecar App Group default; the widget reader (BoardWidgetStore) does not check it yet.
enum BoardWidgetOwner {
    private static let lock = NSLock()
    private static var counter = 0
    private static let key = "board_widget_owner"

    private static var defaults: UserDefaults {
        UserDefaults(suiteName: BoardWidgetContract.appGroup) ?? .standard
    }

    /// Bumped by every write and clear.
    static var generation: Int {
        lock.lock()
        defer { lock.unlock() }
        return counter
    }

    private static func bump() {
        lock.lock()
        counter += 1
        lock.unlock()
    }

    /// The pair and user whose board is in the widget file; nil when unknown.
    static var current: (relId: String, uid: String)? {
        guard let parts = defaults.string(forKey: key)?.split(separator: "|", maxSplits: 1).map(String.init),
              parts.count == 2 else { return nil }
        return (parts[0], parts[1])
    }

    static func write(_ doc: BoardDoc, relId: String, uid: String) {
        bump()
        defaults.set("\(relId)|\(uid)", forKey: key)
        BoardWidgetSync.write(doc)
    }

    static func clear() {
        bump()
        defaults.removeObject(forKey: key)
        BoardWidgetSync.clear()
    }

    /// Clears only when the stored board belongs to `relId` (or has no owner record).
    static func clearIfOwned(by relId: String) {
        if let owner = current, owner.relId != relId { return }
        clear()
    }
}

/// The pair the app currently treats as active (main-thread writes from AppEnvironment, any-thread reads), so a push
/// fetch can tell that the pair changed while it waited. Unpair keeps the uid, so uid + generation alone cannot see it.
enum BoardActiveRelationship {
    private static let lock = NSLock()
    private static var relId: String?

    static var current: String? {
        lock.lock()
        defer { lock.unlock() }
        return relId
    }

    /// Records the active pair. Leaving a pair (unpair or switch) clears that pair's widget copy, which also bumps the
    /// widget generation so in-flight writers give up. The first value after launch (old == nil) clears nothing.
    static func update(_ new: String?) {
        lock.lock()
        let old = relId
        relId = new
        lock.unlock()
        if let old, old != new { BoardWidgetOwner.clearIfOwned(by: old) }
    }
}

/// Stores the FCM token at users/{uid}/pushTokens/{sha256hex.prefix(32)} (same doc id as the Android PushTokenRegistrar).
/// T22, UNVERIFIED: needs the Push Notifications capability and an APNs key uploaded to Firebase.
enum BoardPushRegistrar {
    static func docId(_ token: String) -> String {
        let hex = SHA256.hash(data: Data(token.utf8)).map { String(format: "%02x", $0) }.joined()
        return String(hex.prefix(32))
    }

    private static var asked = false

    /// Asks for notification permission (once per launch, when the paired board opens) and registers for remote notifications.
    @MainActor
    static func requestPermissionAndRegister() async {
        guard !asked else { return }
        asked = true
        let granted = (try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge])) ?? false
        if granted { UIApplication.shared.registerForRemoteNotifications() }
    }

    private static let registeredKey = "board_push_registered"

    /// The "uid|tokenDocId" this device last registered; survives relaunch so a later sign-out can clean it up.
    private static var registered: (uid: String, doc: String)? {
        guard let parts = UserDefaults.standard.string(forKey: registeredKey)?
            .split(separator: "|", maxSplits: 1).map(String.init), parts.count == 2 else { return nil }
        return (parts[0], parts[1])
    }

    /// Writes the current token for the signed-in user and removes the token doc left under a previous user (or an
    /// older token). Call it on every account change, and BEFORE signing out when possible: the delete needs the old
    /// user's rules, so after sign-out it is best effort. A no-op without the SDKs.
    static func registerCurrentToken() {
        #if canImport(FirebaseMessaging) && canImport(FirebaseFirestore)
        let current = BoardAuth.currentUid() ?? ""
        guard !current.isEmpty else {
            releaseStale(keepingUid: nil, keepingDoc: nil)
            return
        }
        let uid = current
        Messaging.messaging().token { token, _ in
            // The account may have changed while the token was fetched: never write under a user that is gone.
            guard let token, !token.isEmpty, BoardAuth.currentUid() == uid else { return }
            let doc = docId(token)
            releaseStale(keepingUid: uid, keepingDoc: doc)
            Firestore.firestore().document("users/\(uid)/pushTokens/\(doc)").setData([
                "token": token, "platform": "ios", "updatedAt": FieldValue.serverTimestamp(),
            ], merge: true)
            UserDefaults.standard.set("\(uid)|\(doc)", forKey: registeredKey)
        }
        #endif
    }

    #if canImport(FirebaseFirestore)
    /// Deletes the remembered token doc unless it is exactly (keepingUid, keepingDoc).
    private static func releaseStale(keepingUid: String?, keepingDoc: String?) {
        guard let old = registered, old.uid != keepingUid || old.doc != keepingDoc else { return }
        Firestore.firestore().document("users/\(old.uid)/pushTokens/\(old.doc)").delete { error in
            // Only forget it once the server confirmed; a failed delete is retried on the next call.
            if error == nil, registered?.uid == old.uid, registered?.doc == old.doc {
                UserDefaults.standard.removeObject(forKey: registeredKey)
            }
        }
    }
    #endif
}

/// Wire later with `@UIApplicationDelegateAdaptor(BoardAppDelegate.self)` in InLoveIosApp (not done in T22).
/// FirebaseApp.configure() must already have run (the existing app entry owns that).
final class BoardAppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        #if canImport(FirebaseMessaging)
        Messaging.messaging().delegate = self
        #endif
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        #if canImport(FirebaseMessaging)
        Messaging.messaging().apnsToken = deviceToken
        #endif
        BoardPushRegistrar.registerCurrentToken()
    }

    /// Board data push: fetch the board from the server and refresh the widget (silent pushes arrive here too).
    func application(
        _ application: UIApplication,
        didReceiveRemoteNotification userInfo: [AnyHashable: Any],
        fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void
    ) {
        guard userInfo["type"] as? String == "board", let relId = userInfo["relId"] as? String, !relId.isEmpty,
              let uid = BoardAuth.currentUid(), !uid.isEmpty else {
            completionHandler(.noData)
            return
        }
        let generation = BoardWidgetOwner.generation
        Task { @MainActor in
            let result = await BoardFirestoreService().fetch(relId: relId)
            // The account, the pair or the widget copy changed while the fetch ran: that newer state wins.
            guard BoardAuth.currentUid() == uid, BoardActiveRelationship.current == relId,
                  BoardWidgetOwner.generation == generation else {
                completionHandler(.noData)
                return
            }
            switch result {
            case .found(let doc?):
                BoardWidgetOwner.write(doc, relId: relId, uid: uid)
                completionHandler(.newData)
            case .found(nil), .denied:
                BoardWidgetOwner.clearIfOwned(by: relId)
                completionHandler(.newData)
            case .unavailable:
                completionHandler(.failed)
            }
        }
    }

    /// Show the board alert as a banner while the app is open too.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound])
    }
}

#if canImport(FirebaseMessaging)
extension BoardAppDelegate: MessagingDelegate {
    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        BoardPushRegistrar.registerCurrentToken()
    }
}
#endif
