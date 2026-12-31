import InLoveIosCore
import SwiftUI

/// End of Settings: the "no ads" reward (`gift_adfree`), the ad privacy choices and the rectangle (`rect_settings`).
/// Each row shows only when it applies; with the default server policy none of the ad rows do.
@MainActor
struct SettingsAdsSection: View {
    @EnvironmentObject private var env: AppEnvironment
    @ObservedObject private var ads: InLoveAdsService
    @ObservedObject private var manager: IosAdPlacementManager
    @ObservedObject private var bootstrap: IosMonetizationBrainBootstrap
    @State private var opportunity: AdOpportunity
    @State private var isBusy = false

    init(env: AppEnvironment) {
        ads = env.ads
        manager = env.adManager
        bootstrap = env.monetizationBootstrap
        _opportunity = State(initialValue: env.adManager.inlineOpportunity(.giftAdfree))
    }

    private var hours: Int { manager.remoteConfig.rewardedAdFreeHours }

    private var adsAreOff: Bool {
        manager.rewardedAdFreeUntilEpochMs > Int64(Date().timeIntervalSince1970 * 1000)
    }

    var body: some View {
        if !manager.isPro, ads.isAllowed(.giftAdfree, opportunity) {
            adFreeCard
        }
        if bootstrap.privacyOptionsRequired {
            privacyCard
        }
        BannerAdSlot(.rectSettings, env: env)
    }

    private var adFreeCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(env.isEnglish ? "Hide ads for \(hours) hours" : "Tắt quảng cáo \(hours) giờ")
                .font(InLoveTypography.serifHeadline)
                .foregroundStyle(InLoveColors.deepPlum)
            Text(
                adsAreOff
                    ? (env.isEnglish ? "Ads are off right now." : "Quảng cáo đang được tắt.")
                    : (env.isEnglish ? "Watch one short video, then no ads for \(hours) hours." : "Xem một video ngắn để không còn quảng cáo trong \(hours) giờ.")
            )
            .font(.caption)
            .foregroundStyle(InLoveColors.subtlePlum)
            Button(env.isEnglish ? "Watch video" : "Xem video") {
                isBusy = true
                Task {
                    let granted = await ads.watchAdForAdFreeTime()
                    isBusy = false
                    env.toastBannerMessage = granted
                        ? (env.isEnglish ? "Ads are off for \(hours) hours" : "Đã tắt quảng cáo trong \(hours) giờ")
                        : (env.isEnglish ? "The video is not ready yet, try again in a moment" : "Video chưa sẵn sàng, thử lại sau ít giây")
                }
            }
            .buttonStyle(InLoveSecondaryButtonStyle())
            .inLoveTapTarget()
            .disabled(adsAreOff || isBusy)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .inLoveCard()
        .onAppear { if !adsAreOff { ads.preload(.giftAdfree) } }
    }

    private var privacyCard: some View {
        Button {
            Task { await bootstrap.presentPrivacyOptions() }
        } label: {
            Label(env.isEnglish ? "Ad privacy options" : "Quyền riêng tư quảng cáo", systemImage: "hand.raised")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(InLoveColors.deepPlum)
                .frame(maxWidth: .infinity, minHeight: InLoveMetrics.minTapTarget, alignment: .leading)
        }
        .inLoveCard()
    }
}

extension View {
    /// Put on a ShareLink: coming back from the app it opened must not show an app open ad.
    @MainActor
    func suppressesAppOpenAd(_ ads: InLoveAdsService) -> some View {
        simultaneousGesture(TapGesture().onEnded { ads.beforeExternalFlow() })
    }
}
