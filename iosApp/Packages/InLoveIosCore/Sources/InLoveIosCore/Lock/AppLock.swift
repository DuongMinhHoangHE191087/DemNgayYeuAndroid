import Combine
import Foundation
import SwiftUI

public enum DeviceAuthAvailability: Equatable, Sendable {
    case available
    case passcodeNotSet
    case unavailable
}

@MainActor
public protocol DeviceAuthenticating {
    func availability() -> DeviceAuthAvailability
    func authenticate(reason: String) async -> Bool
}

#if canImport(LocalAuthentication)
import LocalAuthentication

/// Face ID / Touch ID, falling back to the device passcode. No PIN lives in the app.
@MainActor
public final class LocalAuthenticationAuthenticator: DeviceAuthenticating {
    public init() {}

    public func availability() -> DeviceAuthAvailability {
        var error: NSError?
        if LAContext().canEvaluatePolicy(.deviceOwnerAuthentication, error: &error) { return .available }
        if let error, error.domain == LAErrorDomain, error.code == LAError.Code.passcodeNotSet.rawValue {
            return .passcodeNotSet
        }
        return .unavailable
    }

    public func authenticate(reason: String) async -> Bool {
        // A fresh context per attempt: a used LAContext stays invalidated.
        let context = LAContext()
        do {
            return try await context.evaluatePolicy(.deviceOwnerAuthentication, localizedReason: reason)
        } catch {
            return false
        }
    }
}
#endif

@MainActor
public final class AppLockState: ObservableObject {
    public static let enabledKey = "app_lock_enabled"

    @Published public private(set) var isLocked: Bool
    @Published public private(set) var enabled: Bool

    private let defaults: UserDefaults
    private let authenticator: DeviceAuthenticating
    private let unlockReason: String
    private var isAuthenticating = false
    /// Bumped on every background lock so a slower, older authentication cannot undo it.
    private var lockGeneration = 0

    public init(
        defaults: UserDefaults = .standard,
        authenticator: DeviceAuthenticating,
        unlockReason: String = "Unlock InLove"
    ) {
        self.defaults = defaults
        self.authenticator = authenticator
        self.unlockReason = unlockReason
        let flag = defaults.bool(forKey: Self.enabledKey)
        // Cold start: locked before the first render. Only a confirmed missing device
        // passcode clears the flag; any other failure stays locked (retry via unlock()).
        if flag, authenticator.availability() == .passcodeNotSet {
            defaults.set(false, forKey: Self.enabledKey)
            enabled = false
            isLocked = false
        } else {
            enabled = flag
            isLocked = flag
        }
    }

    public func onScenePhase(_ phase: ScenePhase) {
        if phase == .background, enabled {
            isLocked = true
            lockGeneration += 1
        }
    }

    /// Turning on requires a usable device passcode or biometrics. Returns whether the flag is now on.
    @discardableResult
    public func setEnabled(_ on: Bool) -> Bool {
        if on {
            guard authenticator.availability() == .available else { return false }
            defaults.set(true, forKey: Self.enabledKey)
            enabled = true
            return true
        }
        defaults.set(false, forKey: Self.enabledKey)
        enabled = false
        isLocked = false
        return false
    }

    /// Returns true when the app is unlocked afterwards. Failure or cancel keeps it locked.
    @discardableResult
    public func unlock() async -> Bool {
        guard isLocked else { return true }
        if enabled, authenticator.availability() == .passcodeNotSet {
            defaults.set(false, forKey: Self.enabledKey)
            enabled = false
            isLocked = false
            return true
        }
        guard !isAuthenticating else { return false }
        isAuthenticating = true
        defer { isAuthenticating = false }
        let generation = lockGeneration
        let ok = await authenticator.authenticate(reason: unlockReason)
        if ok, generation == lockGeneration { isLocked = false }
        return !isLocked
    }
}
