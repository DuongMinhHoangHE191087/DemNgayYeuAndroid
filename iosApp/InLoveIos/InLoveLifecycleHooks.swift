import InLoveIosCore
import SwiftUI

/// App-wide lifecycle hooks (T21): milestone reminders + app lock.
/// Apply once, to the root view, INSIDE `.environmentObject(env)` (it reads `AppEnvironment`).
/// Owns one `ReminderSyncCoordinator` and one `AppLockState`; both live outside the
/// `if lock.isLocked` branch, so they survive locking.
@MainActor
struct InLoveLifecycleHooks: ViewModifier {
    @EnvironmentObject private var env: AppEnvironment
    @Environment(\.scenePhase) private var scenePhase
    @State private var reminders = ReminderSyncCoordinator(scheduler: SystemNotificationScheduler())
    @StateObject private var lock: AppLockState
    @State private var previousNotificationsEnabled: Bool?
    @State private var askedOnSettings = false
    /// True at cold start and after every `.background`: the next `.active` asks to unlock once.
    /// (The Face ID sheet itself bounces the phase, so prompting on every `.active` would loop after a cancel.)
    @State private var autoPromptPending = true

    init() {
        let isVietnamese = Locale.preferredLanguages.first?.hasPrefix("vi") == true
        _lock = StateObject(
            wrappedValue: AppLockState(
                authenticator: LocalAuthenticationAuthenticator(),
                unlockReason: isVietnamese ? "Mở khóa InLove" : "Unlock InLove"
            )
        )
    }

    func body(content: Content) -> some View {
        Group {
            // The lock screen REPLACES the protected content: an overlay would not cover a presented sheet.
            if lock.isLocked {
                InLoveLockView(lock: lock, isEnglish: env.isEnglish)
            } else {
                content.environmentObject(lock)
            }
        }
        .task(id: "\(env.notificationsEnabled)|\(env.startDateIso)|\(env.isEnglish)") {
            runReminderSync()
        }
        .task { await promptUnlockIfNeeded() }
        .onChange(of: lock.isLocked, initial: true) { _, locked in
            // No ad and no consent form over the lock screen.
            if locked { env.adManager.enterSacredZone(.pinLock) } else { env.adManager.exitSacredZone(.pinLock) }
        }
        .onChange(of: scenePhase) { _, phase in
            lock.onScenePhase(phase)
            switch phase {
            case .background:
                autoPromptPending = true
            case .active:
                runReminderSync()
                Task { await promptUnlockIfNeeded() }
            default:
                break
            }
        }
        .onChange(of: env.selectedTab, initial: true) { _, tab in
            if tab == .settings { askForNotificationPermissionOnce() }
        }
    }

    // MARK: Lock

    private func promptUnlockIfNeeded() async {
        guard scenePhase == .active, autoPromptPending else { return }
        autoPromptPending = false
        guard lock.isLocked else { return }
        await lock.unlock()
    }

    // MARK: Reminders

    private func upcomingMilestones() -> [LoveMilestoneInfo] {
        let calculator = LoveDaysCalculator()
        guard let start = calculator.parseDate(env.startDateIso) else { return [] }
        return calculator.upcomingMilestones(startDate: start, referenceDate: Date(), includeMonthiversaries: false)
    }

    /// Single entry for every sync. Permission is requested only when the switch flips off -> on.
    private func runReminderSync() {
        let enabled = env.notificationsEnabled
        let turnedOn = enabled && previousNotificationsEnabled == false
        previousNotificationsEnabled = enabled
        if turnedOn {
            reminders.enableAndSync(milestones: upcomingMilestones(), isEnglish: env.isEnglish)
        } else {
            reminders.sync(enabled: enabled, milestones: upcomingMilestones(), isEnglish: env.isEnglish)
        }
    }

    /// First visit to Settings while the permission is still undecided (and reminders are on).
    private func askForNotificationPermissionOnce() {
        guard !askedOnSettings else { return }
        askedOnSettings = true
        guard env.notificationsEnabled else { return }
        Task {
            guard await SystemNotificationScheduler().authorizationStatus() == .notDetermined,
                  env.notificationsEnabled else { return }
            reminders.enableAndSync(milestones: upcomingMilestones(), isEnglish: env.isEnglish)
        }
    }
}

/// Shown instead of the app while locked. Not tied to any app data.
@MainActor
private struct InLoveLockView: View {
    @ObservedObject var lock: AppLockState
    let isEnglish: Bool

    var body: some View {
        let unlockText = isEnglish ? "Unlock" : "Mở khóa"
        ZStack {
            InLoveColors.softBlush.ignoresSafeArea()
            VStack(spacing: 20) {
                Image(systemName: "lock.fill")
                    .font(.system(size: 48))
                    .foregroundStyle(InLoveColors.rose)
                    .accessibilityHidden(true)
                Text("InLove: Kỷ Niệm Đôi")
                    .font(.title3.weight(.semibold))
                    .foregroundStyle(InLoveColors.deepPlum)
                Button(unlockText) { Task { await lock.unlock() } }
                    .buttonStyle(InLovePrimaryButtonStyle())
                    .inLoveTapTarget()
                    .accessibilityLabel(unlockText)
            }
            .padding(24)
        }
    }
}
