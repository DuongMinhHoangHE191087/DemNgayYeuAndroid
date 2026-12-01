import XCTest
@testable import InLoveIosCore

private let prefix = "inlove.rem."

private var utc: Calendar {
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = TimeZone(identifier: "UTC")!
    return calendar
}

private func at(_ y: Int, _ m: Int, _ d: Int, _ h: Int = 0, _ min: Int = 0) -> Date {
    utc.date(from: DateComponents(year: y, month: m, day: d, hour: h, minute: min))!
}

private func milestone(_ value: Int, _ iso: String) -> LoveMilestoneInfo {
    LoveMilestoneInfo(
        value: value,
        titleVi: "Mốc \(value)",
        titleEn: "Milestone \(value)",
        targetDateIso: iso,
        daysRemaining: 10
    )
}

@MainActor
private final class FakeScheduler: LocalNotificationScheduling {
    enum Op { case status, request, add, remove }

    var status: NotificationAuthorization
    var grantOnRequest = true
    var pending: [String]
    var log: [String] = []
    var addCount = 0
    var requestCount = 0
    private var pauseOp: Op?
    private var continuation: CheckedContinuation<Void, Never>?

    init(status: NotificationAuthorization = .authorized, pending: [String] = []) {
        self.status = status
        self.pending = pending
    }

    var isPaused: Bool { continuation != nil }
    var owned: [String] { pending.filter { $0.hasPrefix(prefix) } }

    func pauseNext(_ op: Op) { pauseOp = op }

    func release() {
        continuation?.resume()
        continuation = nil
    }

    private func gate(_ op: Op) async {
        guard pauseOp == op else { return }
        pauseOp = nil
        await withCheckedContinuation { continuation = $0 }
    }

    func authorizationStatus() async -> NotificationAuthorization {
        log.append("status")
        let value = status
        await gate(.status)
        return value
    }

    func requestAuthorization() async -> Bool {
        requestCount += 1
        log.append("request:start")
        await gate(.request)
        if grantOnRequest { status = .authorized } else { status = .denied }
        log.append("request:done")
        return grantOnRequest
    }

    func pendingIdentifiers() async -> [String] {
        log.append("pending")
        return pending
    }

    func add(_ reminder: PlannedReminder) async {
        await gate(.add)
        addCount += 1
        log.append("add:\(reminder.id)")
        pending.removeAll { $0 == reminder.id }
        pending.append(reminder.id)
    }

    func remove(identifiers: [String]) async {
        await gate(.remove)
        log.append("remove")
        pending.removeAll { identifiers.contains($0) }
    }
}

@MainActor
final class ReminderPlannerTests: XCTestCase {
    // MARK: planner

    func testThreeRemindersPerMilestoneAtRightTimes() {
        let plan = ReminderPlanner.plan(
            milestones: [milestone(100, "2026-02-10")],
            now: at(2026, 1, 1),
            isEnglish: false,
            calendar: utc
        )
        XCTAssertEqual(plan.map(\.fireDate), [at(2026, 2, 7, 9, 0), at(2026, 2, 9, 9, 0), at(2026, 2, 10, 8, 30)])
        XCTAssertEqual(plan.map(\.id), ["\(prefix)d_100.3d", "\(prefix)d_100.1d", "\(prefix)d_100.0d"])
        XCTAssertEqual(plan.first?.title, "Mốc 100")
    }

    func testNonGregorianDeviceCalendarStillReadsIsoAsGregorian() {
        var buddhist = Calendar(identifier: .buddhist)
        buddhist.timeZone = TimeZone(identifier: "UTC")!
        let plan = ReminderPlanner.plan(
            milestones: [milestone(100, "2026-06-10")],
            now: at(2026, 1, 1),
            isEnglish: false,
            calendar: buddhist
        )
        XCTAssertEqual(plan.count, 3)
        XCTAssertEqual(plan.last?.fireDate, at(2026, 6, 10, 8, 30))
    }

    func testEnglishCopyUsesEnglishTitle() {
        let plan = ReminderPlanner.plan(
            milestones: [milestone(100, "2026-02-10")],
            now: at(2026, 1, 1),
            isEnglish: true,
            calendar: utc
        )
        XCTAssertEqual(plan.first?.title, "Milestone 100")
        XCTAssertEqual(plan.last?.body, "Today is the day.")
    }

    func testMonthiversaryIdKeepsItsOwnNamespace() {
        let info = LoveMilestoneInfo(
            value: 5, titleVi: "t", titleEn: "t", targetDateIso: "2026-02-10", daysRemaining: 1, isMonthiversary: true
        )
        let plan = ReminderPlanner.plan(milestones: [info], now: at(2026, 1, 1), isEnglish: false, calendar: utc)
        XCTAssertEqual(plan.first?.id, "\(prefix)m_5.3d")
    }

    func testDropsPastAndEqualNow() {
        let plan = ReminderPlanner.plan(
            milestones: [milestone(100, "2026-02-10")],
            now: at(2026, 2, 9, 9, 0),
            isEnglish: false,
            calendar: utc
        )
        XCTAssertEqual(plan.map(\.fireDate), [at(2026, 2, 10, 8, 30)])
    }

    func testSortsByTimeAcrossMilestones() {
        let plan = ReminderPlanner.plan(
            milestones: [milestone(2, "2026-03-20"), milestone(1, "2026-03-10")],
            now: at(2026, 1, 1),
            isEnglish: false,
            calendar: utc
        )
        XCTAssertEqual(plan.map(\.fireDate), plan.map(\.fireDate).sorted())
        XCTAssertEqual(plan.first?.id, "\(prefix)d_1.3d")
    }

    func testCapsAtSixtyEarliest() {
        let all = (1...30).map { index in
            milestone(index, utcIso(at(2026, 3, 1), plusDays: index * 10))
        }
        let plan = ReminderPlanner.plan(milestones: all, now: at(2026, 1, 1), isEnglish: false, calendar: utc)
        XCTAssertEqual(plan.count, 60)
        let expected = Set((1...20).flatMap { ["\(prefix)d_\($0).3d", "\(prefix)d_\($0).1d", "\(prefix)d_\($0).0d"] })
        XCTAssertEqual(Set(plan.map(\.id)), expected)
    }

    func testBadIsoIsSkipped() {
        let plan = ReminderPlanner.plan(
            milestones: [milestone(1, "not-a-date"), milestone(2, "2026-02-10")],
            now: at(2026, 1, 1),
            isEnglish: false,
            calendar: utc
        )
        XCTAssertEqual(plan.count, 3)
    }

    // MARK: coordinator basics

    func testDisableRemovesOnlyOwnedIds() async {
        let fake = FakeScheduler(pending: ["\(prefix)d_1.3d", "other.id", "\(prefix)d_2.0d"])
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        await coordinator.sync(enabled: false, milestones: [], now: at(2026, 1, 1), isEnglish: false).value
        XCTAssertEqual(fake.pending, ["other.id"])
    }

    func testEnabledAddsPlanAndReplacesOnChange() async {
        let fake = FakeScheduler(pending: ["other.id"])
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        let now = at(2026, 1, 1)
        await coordinator.sync(enabled: true, milestones: [milestone(1, "2026-02-10")], now: now, isEnglish: false).value
        XCTAssertEqual(Set(fake.owned), ["\(prefix)d_1.3d", "\(prefix)d_1.1d", "\(prefix)d_1.0d"])
        await coordinator.sync(enabled: true, milestones: [milestone(2, "2026-03-10")], now: now, isEnglish: false).value
        XCTAssertEqual(Set(fake.owned), ["\(prefix)d_2.3d", "\(prefix)d_2.1d", "\(prefix)d_2.0d"])
        XCTAssertTrue(fake.pending.contains("other.id"))
    }

    func testCancelledTaskDoesNothing() async {
        let fake = FakeScheduler()
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        let task = coordinator.sync(enabled: true, milestones: [milestone(1, "2026-02-10")], now: at(2026, 1, 1), isEnglish: false)
        task.cancel()
        await task.value
        XCTAssertTrue(fake.log.isEmpty)
    }

    // MARK: authorization

    func testSyncNeverAsksForPermission() async {
        let fake = FakeScheduler(status: .notDetermined)
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        await coordinator.sync(enabled: true, milestones: [milestone(1, "2026-02-10")], now: at(2026, 1, 1), isEnglish: false).value
        XCTAssertEqual(fake.requestCount, 0)
        XCTAssertEqual(fake.addCount, 0)
    }

    func testEnableAndSyncAsksExactlyOnceThenAdds() async {
        let fake = FakeScheduler(status: .notDetermined)
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        await coordinator.enableAndSync(milestones: [milestone(1, "2026-02-10")], now: at(2026, 1, 1), isEnglish: false).value
        XCTAssertEqual(fake.requestCount, 1)
        XCTAssertEqual(fake.addCount, 3)
    }

    func testEnableAndSyncDeniedAddsNothingAndDoesNotAsk() async {
        let fake = FakeScheduler(status: .denied)
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        await coordinator.enableAndSync(milestones: [milestone(1, "2026-02-10")], now: at(2026, 1, 1), isEnglish: false).value
        XCTAssertEqual(fake.requestCount, 0)
        XCTAssertEqual(fake.addCount, 0)
    }

    func testEnableAndSyncUserRefusesAddsNothing() async {
        let fake = FakeScheduler(status: .notDetermined)
        fake.grantOnRequest = false
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        await coordinator.enableAndSync(milestones: [milestone(1, "2026-02-10")], now: at(2026, 1, 1), isEnglish: false).value
        XCTAssertEqual(fake.requestCount, 1)
        XCTAssertEqual(fake.addCount, 0)
    }

    // MARK: races

    // v2 r1: A (on) paused at authorizationStatus; B (on) and C (off) queue behind it.
    func testRaceStaleSyncsNeverAddAndLatestOffWins() async {
        let fake = FakeScheduler(status: .authorized, pending: ["\(prefix)stale.3d"])
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        let now = at(2026, 1, 1)
        let milestones = [milestone(1, "2026-02-10")]
        fake.pauseNext(.status)
        let a = coordinator.sync(enabled: true, milestones: milestones, now: now, isEnglish: false)
        await waitUntilPaused(fake)
        let b = coordinator.sync(enabled: true, milestones: milestones, now: now, isEnglish: false)
        let c = coordinator.sync(enabled: false, milestones: milestones, now: now, isEnglish: false)
        fake.release()
        await a.value
        await b.value
        await c.value
        XCTAssertEqual(fake.addCount, 0)
        XCTAssertTrue(fake.owned.isEmpty)
    }

    // v2 r2: an add already in flight (paused before its effect) must finish before the off cleanup.
    func testRaceInFlightAddThenSyncOff() async {
        let fake = FakeScheduler(status: .authorized)
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        let now = at(2026, 1, 1)
        let milestones = [milestone(1, "2026-02-10")]
        fake.pauseNext(.add)
        let on = coordinator.sync(enabled: true, milestones: milestones, now: now, isEnglish: false)
        await waitUntilPaused(fake)
        let off = coordinator.sync(enabled: false, milestones: milestones, now: now, isEnglish: false)
        fake.release()
        await on.value
        await off.value
        XCTAssertEqual(fake.addCount, 1)
        XCTAssertTrue(fake.owned.isEmpty)
    }

    func testRaceInFlightAddThenEnableAndSyncThenOff() async {
        let fake = FakeScheduler(status: .authorized)
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        let now = at(2026, 1, 1)
        let milestones = [milestone(1, "2026-02-10")]
        fake.pauseNext(.add)
        let on = coordinator.enableAndSync(milestones: milestones, now: now, isEnglish: false)
        await waitUntilPaused(fake)
        let off = coordinator.sync(enabled: false, milestones: milestones, now: now, isEnglish: false)
        fake.release()
        await on.value
        await off.value
        XCTAssertEqual(fake.addCount, 1)
        XCTAssertTrue(fake.owned.isEmpty)
    }

    // v2 r3: permission answer pending; a later off must wait for it and the enable adds nothing.
    func testRacePermissionPendingThenOff() async {
        let fake = FakeScheduler(status: .notDetermined, pending: ["\(prefix)stale.0d"])
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        let now = at(2026, 1, 1)
        let milestones = [milestone(1, "2026-02-10")]
        fake.pauseNext(.request)
        let enable = coordinator.enableAndSync(milestones: milestones, now: now, isEnglish: false)
        await waitUntilPaused(fake)
        let off = coordinator.sync(enabled: false, milestones: milestones, now: now, isEnglish: false)
        fake.release()
        await enable.value
        await off.value
        XCTAssertEqual(fake.addCount, 0)
        XCTAssertTrue(fake.owned.isEmpty)
        let done = fake.log.firstIndex(of: "request:done")
        let removed = fake.log.firstIndex(of: "remove")
        XCTAssertNotNil(done)
        XCTAssertNotNil(removed)
        if let done, let removed { XCTAssertLessThan(done, removed) }
    }

    // MARK: queue progress

    func testFiveMixedRequestsAllFinishInOrderAndLastWins() async {
        let fake = FakeScheduler(status: .authorized)
        let coordinator = ReminderSyncCoordinator(scheduler: fake, calendar: utc)
        let now = at(2026, 1, 1)
        let first = [milestone(1, "2026-02-10")]
        let last = [milestone(9, "2026-04-10")]
        let tasks: [Task<Void, Never>] = [
            coordinator.sync(enabled: true, milestones: first, now: now, isEnglish: false),
            coordinator.enableAndSync(milestones: first, now: now, isEnglish: false),
            coordinator.sync(enabled: false, milestones: first, now: now, isEnglish: false),
            coordinator.sync(enabled: true, milestones: first, now: now, isEnglish: false),
            coordinator.enableAndSync(milestones: last, now: now, isEnglish: false),
        ]
        for task in tasks { await task.value }
        XCTAssertEqual(Set(fake.owned), ["\(prefix)d_9.3d", "\(prefix)d_9.1d", "\(prefix)d_9.0d"])
    }

    // MARK: helpers

    private func waitUntilPaused(_ fake: FakeScheduler) async {
        for _ in 0..<2000 {
            if fake.isPaused { return }
            await Task.yield()
        }
        XCTFail("fake never reached the pause point")
    }
}

private func utcIso(_ start: Date, plusDays days: Int) -> String {
    let day = utc.date(byAdding: .day, value: days, to: start)!
    let parts = utc.dateComponents([.year, .month, .day], from: day)
    return String(format: "%04d-%02d-%02d", parts.year!, parts.month!, parts.day!)
}
