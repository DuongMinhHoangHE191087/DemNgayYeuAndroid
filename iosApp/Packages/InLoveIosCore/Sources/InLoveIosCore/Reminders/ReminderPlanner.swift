import Foundation
@preconcurrency import UserNotifications

public struct PlannedReminder: Equatable, Sendable {
    public let id: String
    public let fireDate: Date
    public let title: String
    public let body: String

    public init(id: String, fireDate: Date, title: String, body: String) {
        self.id = id
        self.fireDate = fireDate
        self.title = title
        self.body = body
    }
}

/// Pure planner: 3 reminders per milestone (3 days before 9:00, 1 day before 9:00, on the day 8:30).
public enum ReminderPlanner {
    public static let idPrefix = "inlove.rem."
    public static let maxReminders = 60

    private struct Slot {
        let suffix: String
        let daysBefore: Int
        let hour: Int
        let minute: Int
        let bodyVi: String
        let bodyEn: String
    }

    private static let slots: [Slot] = [
        Slot(suffix: "3d", daysBefore: 3, hour: 9, minute: 0,
             bodyVi: "Còn 3 ngày nữa là đến mốc này.", bodyEn: "Three days to go."),
        Slot(suffix: "1d", daysBefore: 1, hour: 9, minute: 0,
             bodyVi: "Ngày mai là mốc này.", bodyEn: "That day is tomorrow."),
        Slot(suffix: "0d", daysBefore: 0, hour: 8, minute: 30,
             bodyVi: "Hôm nay là mốc này.", bodyEn: "Today is the day."),
    ]

    public static func plan(
        milestones: [LoveMilestoneInfo],
        now: Date,
        isEnglish: Bool,
        calendar: Calendar
    ) -> [PlannedReminder] {
        var result: [PlannedReminder] = []
        for milestone in milestones {
            guard let target = targetDay(milestone.targetDateIso, calendar: calendar) else { continue }
            for slot in slots {
                guard let day = calendar.date(byAdding: .day, value: -slot.daysBefore, to: target),
                      let fire = calendar.date(bySettingHour: slot.hour, minute: slot.minute, second: 0, of: day),
                      fire > now else { continue }
                result.append(PlannedReminder(
                    id: "\(idPrefix)\(milestone.id).\(slot.suffix)",
                    fireDate: fire,
                    title: milestone.localizedTitle(isEnglish: isEnglish),
                    body: isEnglish ? slot.bodyEn : slot.bodyVi
                ))
            }
        }
        result.sort { ($0.fireDate, $0.id) < ($1.fireDate, $1.id) }
        return Array(result.prefix(maxReminders))
    }

    private static func targetDay(_ iso: String, calendar: Calendar) -> Date? {
        let parts = iso.split(separator: "-", omittingEmptySubsequences: false).map { Int($0) }
        guard parts.count == 3, let year = parts[0], let month = parts[1], let day = parts[2] else { return nil }
        // The ISO date is Gregorian whatever calendar the device uses (e.g. Buddhist).
        var gregorian = Calendar(identifier: .gregorian)
        gregorian.timeZone = calendar.timeZone
        return gregorian.date(from: DateComponents(year: year, month: month, day: day))
    }
}

public enum NotificationAuthorization: Equatable, Sendable {
    case notDetermined
    case denied
    case authorized
    case provisional
}

@MainActor
public protocol LocalNotificationScheduling: AnyObject {
    func authorizationStatus() async -> NotificationAuthorization
    func requestAuthorization() async -> Bool
    func pendingIdentifiers() async -> [String]
    func add(_ reminder: PlannedReminder) async
    func remove(identifiers: [String]) async
}

/// Thin wrapper over UNUserNotificationCenter.
@MainActor
public final class SystemNotificationScheduler: LocalNotificationScheduling {
    private let center: UNUserNotificationCenter
    private let calendar: Calendar

    public init(center: UNUserNotificationCenter = .current(), calendar: Calendar = .current) {
        self.center = center
        self.calendar = calendar
    }

    public func authorizationStatus() async -> NotificationAuthorization {
        let settings = await center.notificationSettings()
        switch settings.authorizationStatus {
        case .notDetermined: return .notDetermined
        case .authorized: return .authorized
        case .provisional: return .provisional
        default: return .denied
        }
    }

    public func requestAuthorization() async -> Bool {
        (try? await center.requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    public func pendingIdentifiers() async -> [String] {
        await center.pendingNotificationRequests().map(\.identifier)
    }

    public func add(_ reminder: PlannedReminder) async {
        let content = UNMutableNotificationContent()
        content.title = reminder.title
        content.body = reminder.body
        content.sound = .default
        // Trigger components must be Gregorian (the trigger has no calendar of its own).
        var gregorian = Calendar(identifier: .gregorian)
        gregorian.timeZone = calendar.timeZone
        let parts = gregorian.dateComponents([.year, .month, .day, .hour, .minute], from: reminder.fireDate)
        let trigger = UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
        try? await center.add(UNNotificationRequest(identifier: reminder.id, content: content, trigger: trigger))
    }

    public func remove(identifiers: [String]) async {
        center.removePendingNotificationRequests(withIdentifiers: identifiers)
    }
}

/// Serialized writer. Every request is queued behind the previous one (`tail`); only the newest
/// request (`generation`) is allowed to write, older ones exit silently.
@MainActor
public final class ReminderSyncCoordinator {
    private let scheduler: any LocalNotificationScheduling
    private let calendar: Calendar
    private var generation = 0
    private var tail: Task<Void, Never>?

    public init(scheduler: any LocalNotificationScheduling, calendar: Calendar = .current) {
        self.scheduler = scheduler
        self.calendar = calendar
    }

    /// Never asks for permission.
    @discardableResult
    public func sync(
        enabled: Bool,
        milestones: [LoveMilestoneInfo],
        now: Date = Date(),
        isEnglish: Bool
    ) -> Task<Void, Never> {
        enqueue { gen in
            if !enabled {
                await self.clearOwned(gen)
                return
            }
            let status = await self.scheduler.authorizationStatus()
            guard self.isCurrent(gen), Self.isGranted(status) else { return }
            await self.replaceSchedule(gen, milestones, now, isEnglish)
        }
    }

    /// Asks for permission when it is still undecided, then schedules.
    @discardableResult
    public func enableAndSync(
        milestones: [LoveMilestoneInfo],
        now: Date = Date(),
        isEnglish: Bool
    ) -> Task<Void, Never> {
        enqueue { gen in
            var status = await self.scheduler.authorizationStatus()
            guard self.isCurrent(gen) else { return }
            if status == .notDetermined {
                let granted = await self.scheduler.requestAuthorization()
                guard self.isCurrent(gen) else { return }
                status = granted ? .authorized : .denied
            }
            guard Self.isGranted(status) else { return }
            await self.replaceSchedule(gen, milestones, now, isEnglish)
        }
    }

    // Runs synchronously on the main actor, no suspension point:
    // 1) bump generation, 2) capture previous tail, 3) create task, 4) store as tail.
    // The queued closure must never read self.tail (it would be itself and wait forever).
    private func enqueue(_ work: @escaping @MainActor (Int) async -> Void) -> Task<Void, Never> {
        generation += 1
        let gen = generation
        let previous = tail
        let task = Task { @MainActor in
            await previous?.value
            guard self.isCurrent(gen) else { return }
            await work(gen)
        }
        tail = task
        return task
    }

    private func isCurrent(_ gen: Int) -> Bool {
        !Task.isCancelled && gen == generation
    }

    private static func isGranted(_ status: NotificationAuthorization) -> Bool {
        status == .authorized || status == .provisional
    }

    private func ownedPendingIds() async -> [String] {
        await scheduler.pendingIdentifiers().filter { $0.hasPrefix(ReminderPlanner.idPrefix) }
    }

    private func clearOwned(_ gen: Int) async {
        let ids = await ownedPendingIds()
        guard isCurrent(gen), !ids.isEmpty else { return }
        await scheduler.remove(identifiers: ids)
    }

    private func replaceSchedule(_ gen: Int, _ milestones: [LoveMilestoneInfo], _ now: Date, _ isEnglish: Bool) async {
        let old = await ownedPendingIds()
        guard isCurrent(gen) else { return }
        if !old.isEmpty { await scheduler.remove(identifiers: old) }
        let planned = ReminderPlanner.plan(milestones: milestones, now: now, isEnglish: isEnglish, calendar: calendar)
        for reminder in planned {
            guard isCurrent(gen) else { return }
            await scheduler.add(reminder)
        }
    }
}
