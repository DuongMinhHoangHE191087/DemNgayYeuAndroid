import InLoveIosCore
import SwiftUI

/// Owns the `UpdateNoticeService`, shares it with `UpdateNoticeCard` and runs the checks.
/// Apply it to an always-present ancestor (the Home `ScrollView`): `.task` / `.onChange` on a card
/// that renders nothing while hidden are not guaranteed to fire, so the first lookup could never run.
@MainActor
struct UpdateNoticeHost: ViewModifier {
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var service: UpdateNoticeService

    init() {
        _service = StateObject(
            wrappedValue: UpdateNoticeService(
                bundleId: Bundle.main.bundleIdentifier ?? "",
                installedVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String,
                openURL: { UIApplication.shared.open($0) }
            )
        )
    }

    func body(content: Content) -> some View {
        content
            .environmentObject(service)
            .task { await service.onActive() }
            .onChange(of: scenePhase) { _, phase in
                if phase == .active {
                    Task { await service.onActive() }
                }
            }
    }
}

extension View {
    func updateNoticeHost() -> some View { modifier(UpdateNoticeHost()) }
}

/// Notify-only "new version" card for Home. Renders nothing until the service says it is visible.
/// Needs `.updateNoticeHost()` on an ancestor, which supplies the service.
@MainActor
struct UpdateNoticeCard: View {
    @EnvironmentObject private var env: AppEnvironment
    @EnvironmentObject private var service: UpdateNoticeService

    var body: some View {
        if service.visible {
            card
        }
    }

    private var card: some View {
        let bodyText = env.isEnglish
            ? "A new version of InLove: Kỷ Niệm Đôi is out. Update to get the latest version."
            : "Đã có bản mới của InLove: Kỷ Niệm Đôi. Cập nhật để dùng bản mới nhất."
        let openText = env.isEnglish ? "Update" : "Cập nhật"
        let closeText = env.isEnglish ? "Close" : "Đóng"

        return VStack(alignment: .leading, spacing: 12) {
            Text(bodyText)
                .font(.subheadline)
                .foregroundStyle(InLoveColors.deepPlum)
                .accessibilityLabel(bodyText)

            HStack(spacing: 12) {
                Button(openText) {
                    env.ads.beforeExternalFlow()
                    service.openStore()
                }
                    .buttonStyle(InLovePrimaryButtonStyle())
                    .inLoveTapTarget()
                    .accessibilityLabel(openText)

                Button(closeText) { service.close() }
                    .buttonStyle(InLoveSecondaryButtonStyle())
                    .inLoveTapTarget()
                    .accessibilityLabel(closeText)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .inLoveCard()
    }
}
