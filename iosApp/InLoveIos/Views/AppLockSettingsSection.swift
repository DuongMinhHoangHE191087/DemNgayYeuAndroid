import InLoveIosCore
import SwiftUI

/// Settings card with the "unlock with Face ID or passcode" switch.
/// Uses the single `AppLockState` owned by `InLoveLifecycleHooks` (T21), injected as an environment object.
/// The authenticator below is stateless and only reads availability; it never owns lock state.
@MainActor
struct AppLockSettingsSection: View {
    @EnvironmentObject private var env: AppEnvironment
    @EnvironmentObject private var lock: AppLockState
    @Environment(\.scenePhase) private var scenePhase
    @State private var availability: DeviceAuthAvailability = .unavailable

    private let probe = LocalAuthenticationAuthenticator()

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(env.isEnglish ? "App lock" : "Khóa ứng dụng")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(InLoveColors.rose)

            Toggle(toggleTitle, isOn: Binding(
                get: { lock.enabled },
                set: { newValue in
                    lock.setEnabled(newValue)
                    availability = probe.availability()
                }
            ))
            .tint(InLoveColors.rose)
            .frame(minHeight: InLoveMetrics.minTapTarget)
            // Turning off is always allowed; turning on needs a usable passcode or biometrics.
            .disabled(!lock.enabled && availability != .available)
            .accessibilityLabel(toggleTitle)

            if let note = unavailableNote {
                Text(note)
                    .font(.footnote)
                    .foregroundStyle(InLoveColors.subtlePlum)
                    .accessibilityLabel(note)
            }
        }
        .foregroundStyle(InLoveColors.deepPlum)
        .frame(maxWidth: .infinity, alignment: .leading)
        .inLoveCard()
        .onAppear { availability = probe.availability() }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { availability = probe.availability() }
        }
    }

    private var toggleTitle: String {
        env.isEnglish ? "Unlock with Face ID or passcode" : "Mở khóa bằng Face ID / mật mã"
    }

    /// One short line when the switch cannot be turned on; nil when available.
    private var unavailableNote: String? {
        switch availability {
        case .available:
            return nil
        case .passcodeNotSet:
            return env.isEnglish
                ? "Set a passcode on this iPhone to use app lock."
                : "Hãy cài mật mã cho iPhone này để dùng khóa ứng dụng."
        case .unavailable:
            return env.isEnglish
                ? "Face ID, Touch ID and passcode are not available on this device."
                : "Thiết bị này không có Face ID, Touch ID hoặc mật mã để mở khóa."
        }
    }
}
