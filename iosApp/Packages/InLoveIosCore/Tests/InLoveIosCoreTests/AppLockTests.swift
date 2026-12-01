import SwiftUI
import XCTest
@testable import InLoveIosCore

private let flagKey = "app_lock_enabled"

@MainActor
private final class FakeAuthenticator: DeviceAuthenticating {
    var availabilityNow: DeviceAuthAvailability = .available
    var result = true
    var calls = 0

    func availability() -> DeviceAuthAvailability { availabilityNow }

    func authenticate(reason: String) async -> Bool {
        calls += 1
        return result
    }
}

/// Suspends inside `authenticate` until `finish(_:)`, so a test can move the scene phase meanwhile.
@MainActor
private final class SuspendedAuthenticator: DeviceAuthenticating {
    private var continuation: CheckedContinuation<Bool, Never>?
    var isWaiting: Bool { continuation != nil }

    func availability() -> DeviceAuthAvailability { .available }

    func authenticate(reason: String) async -> Bool {
        await withCheckedContinuation { continuation = $0 }
    }

    func finish(_ result: Bool) {
        continuation?.resume(returning: result)
        continuation = nil
    }
}

@MainActor
final class AppLockTests: XCTestCase {
    private var defaults: UserDefaults!
    private var fake: FakeAuthenticator!

    override func setUp() async throws {
        defaults = UserDefaults(suiteName: "AppLockTests." + UUID().uuidString)!
        fake = FakeAuthenticator()
    }

    private func makeLock(flag: Bool = false) -> AppLockState {
        defaults.set(flag, forKey: flagKey)
        return AppLockState(defaults: defaults, authenticator: fake)
    }

    func testBackgroundLocksWhenEnabled() {
        let lock = makeLock()
        XCTAssertTrue(lock.setEnabled(true))
        XCTAssertFalse(lock.isLocked)
        lock.onScenePhase(.background)
        XCTAssertTrue(lock.isLocked)
    }

    func testInactiveDoesNotLock() {
        let lock = makeLock()
        lock.setEnabled(true)
        lock.onScenePhase(.inactive)
        XCTAssertFalse(lock.isLocked)
    }

    func testBackgroundDoesNotLockWhenDisabled() {
        let lock = makeLock()
        lock.onScenePhase(.background)
        XCTAssertFalse(lock.isLocked)
        lock.setEnabled(true)
        lock.setEnabled(false)
        lock.onScenePhase(.background)
        XCTAssertFalse(lock.isLocked)
        XCTAssertFalse(defaults.bool(forKey: flagKey))
    }

    func testUnlockSucceeds() async {
        let lock = makeLock(flag: true)
        XCTAssertTrue(lock.isLocked)
        let ok = await lock.unlock()
        XCTAssertTrue(ok)
        XCTAssertFalse(lock.isLocked)
        XCTAssertEqual(fake.calls, 1)
    }

    func testUnlockFailureOrCancelStaysLocked() async {
        let lock = makeLock(flag: true)
        fake.result = false
        let ok = await lock.unlock()
        XCTAssertFalse(ok)
        XCTAssertTrue(lock.isLocked)
        XCTAssertTrue(lock.enabled)
    }

    func testBackgroundDuringAuthenticationKeepsAppLocked() async {
        defaults.set(true, forKey: flagKey)
        let suspended = SuspendedAuthenticator()
        let lock = AppLockState(defaults: defaults, authenticator: suspended)
        let attempt = Task { await lock.unlock() }
        while !suspended.isWaiting { await Task.yield() }
        lock.onScenePhase(.background)
        suspended.finish(true)
        let ok = await attempt.value
        XCTAssertFalse(ok)
        XCTAssertTrue(lock.isLocked)
    }

    func testColdStartWithFlagLocksImmediately() {
        let lock = makeLock(flag: true)
        XCTAssertTrue(lock.isLocked)
        XCTAssertTrue(lock.enabled)
        XCTAssertEqual(fake.calls, 0)
    }

    func testColdStartWithoutFlagIsOpen() {
        XCTAssertFalse(makeLock().isLocked)
    }

    func testCannotEnableWithoutPasscode() {
        let lock = makeLock()
        fake.availabilityNow = .passcodeNotSet
        XCTAssertFalse(lock.setEnabled(true))
        XCTAssertFalse(lock.enabled)
        XCTAssertFalse(defaults.bool(forKey: flagKey))
    }

    func testCannotEnableWhenUnavailable() {
        let lock = makeLock()
        fake.availabilityNow = .unavailable
        XCTAssertFalse(lock.setEnabled(true))
        XCTAssertFalse(lock.enabled)
        XCTAssertFalse(defaults.bool(forKey: flagKey))
    }

    func testEnableThenBackgroundLocksOnSameInstance() {
        let lock = makeLock()
        XCTAssertTrue(lock.setEnabled(true))
        lock.onScenePhase(.background)
        XCTAssertTrue(lock.isLocked)
        XCTAssertTrue(defaults.bool(forKey: flagKey))
    }

    func testColdStartPasscodeRemovedAutoDisables() {
        fake.availabilityNow = .passcodeNotSet
        let lock = makeLock(flag: true)
        XCTAssertFalse(lock.isLocked)
        XCTAssertFalse(lock.enabled)
        XCTAssertFalse(defaults.bool(forKey: flagKey))
    }

    func testPasscodeRemovedWhileLockedAutoDisablesOnUnlock() async {
        let lock = makeLock(flag: true)
        fake.availabilityNow = .passcodeNotSet
        let ok = await lock.unlock()
        XCTAssertTrue(ok)
        XCTAssertFalse(lock.isLocked)
        XCTAssertFalse(lock.enabled)
        XCTAssertFalse(defaults.bool(forKey: flagKey))
        XCTAssertEqual(fake.calls, 0)
    }

    func testUnavailableKeepsFlagAndLockAndRetrySucceeds() async {
        fake.availabilityNow = .unavailable
        let lock = makeLock(flag: true)
        XCTAssertTrue(lock.isLocked)
        XCTAssertTrue(lock.enabled)
        XCTAssertTrue(defaults.bool(forKey: flagKey))

        fake.result = false
        let first = await lock.unlock()
        XCTAssertFalse(first)
        XCTAssertTrue(lock.isLocked)
        XCTAssertTrue(defaults.bool(forKey: flagKey))

        fake.result = true
        let retry = await lock.unlock()
        XCTAssertTrue(retry)
        XCTAssertFalse(lock.isLocked)
        XCTAssertTrue(lock.enabled)
        XCTAssertTrue(defaults.bool(forKey: flagKey))
    }
}
