import InLoveIosCore
import SwiftUI
#if canImport(GoogleMobileAds)
import GoogleMobileAds
#endif

/// Ads that live inside a screen: banner, collapsible banner, rectangle and native.
/// Each view asks the slot rules first and is empty when they say no; one rate roll per appearance.

/// Banner (`bn_default`), collapsible banner (`bn_collapsible`) or 300x250 rectangle (`rect_settings`).
@MainActor
struct BannerAdSlot: View {
    private let placement: AdPlacement
    private let isEnglish: Bool
    @ObservedObject private var ads: InLoveAdsService
    @ObservedObject private var manager: IosAdPlacementManager
    @State private var opportunity: AdOpportunity
    /// No ad came back: the reserved space is given back to the screen.
    @State private var collapsed = false
    @State private var loadedOnce = false

    init(_ placement: AdPlacement, env: AppEnvironment) {
        self.placement = placement
        isEnglish = env.isEnglish
        ads = env.ads
        manager = env.adManager
        _opportunity = State(initialValue: env.adManager.inlineOpportunity(placement))
    }

    var body: some View {
        if ads.isAllowed(placement, opportunity), let unitId = manager.resolvedAdUnits.unitId(for: placement.format) {
            #if canImport(GoogleMobileAds)
            let size = adSize
            VStack(alignment: .leading, spacing: 4) {
                if placement == .rectSettings, !collapsed { AdLabel(isEnglish: isEnglish) }
                GoogleBannerView(unitId: unitId, size: size, collapsible: placement == .bnCollapsible) { received in
                    // A failed refresh leaves the earlier ad on screen.
                    collapsed = !received && !loadedOnce
                    guard received, !loadedOnce else { return }
                    loadedOnce = true
                    manager.recordShown(placement)
                }
                .id(unitId)
                .frame(width: size.size.width, height: collapsed ? 0 : size.size.height)
            }
            .frame(maxWidth: .infinity)
            // Keeps the rectangle at least 16 pt away from the nearest button.
            .padding(.vertical, placement == .rectSettings && !collapsed ? 16 : 0)
            .background(InLoveColors.softBlush.ignoresSafeArea(edges: .top))
            #endif
        }
    }

    #if canImport(GoogleMobileAds)
    private var adSize: AdSize {
        if placement == .rectSettings { return AdSizeMediumRectangle }
        return portraitAnchoredAdaptiveBanner(width: AdHost.activeRoot?.view.bounds.width ?? 320)
    }
    #endif
}

/// Cuts a list into groups with a full-width native ad (`nt_memories`) between them.
/// While the rules say no there is one group and no ad. Use it directly inside a lazy grid.
@MainActor
struct NativeAdGroups<Item: Identifiable, Cell: View>: View {
    private let items: [Item]
    private let isEnglish: Bool
    private let cell: (Item) -> Cell
    @ObservedObject private var ads: InLoveAdsService
    @ObservedObject private var manager: IosAdPlacementManager
    @State private var opportunity: AdOpportunity

    init(items: [Item], env: AppEnvironment, @ViewBuilder cell: @escaping (Item) -> Cell) {
        self.items = items
        self.cell = cell
        isEnglish = env.isEnglish
        ads = env.ads
        manager = env.adManager
        _opportunity = State(initialValue: env.adManager.inlineOpportunity(.ntMemories))
    }

    var body: some View {
        if ads.isAllowed(.ntMemories, opportunity), let unitId = manager.resolvedAdUnits.unitId(for: .native) {
            let groups = NativeAdLayout.groups(itemCount: items.count, everyN: manager.remoteScenario.nativeEveryN)
            ForEach(Array(groups.enumerated()), id: \.offset) { index, range in
                Section {
                    ForEach(Array(items[range]), content: cell)
                } footer: {
                    if index < groups.count - 1 {
                        NativeAdSlot(unitId: unitId, isEnglish: isEnglish) { manager.recordShown(.ntMemories) }
                            .id(unitId)
                    }
                }
            }
        } else {
            ForEach(items, content: cell)
        }
    }
}

private struct AdLabel: View {
    let isEnglish: Bool

    var body: some View {
        Text(isEnglish ? "Ad" : "Quảng cáo")
            .font(.caption2)
            .foregroundStyle(InLoveColors.subtlePlum)
    }
}

#if canImport(GoogleMobileAds)
private struct GoogleBannerView: UIViewRepresentable {
    let unitId: String
    let size: AdSize
    let collapsible: Bool
    let onResult: (Bool) -> Void

    func makeCoordinator() -> Coordinator { Coordinator(onResult: onResult) }

    func makeUIView(context: Context) -> BannerView {
        let banner = BannerView(adSize: size)
        banner.adUnitID = unitId
        banner.rootViewController = AdHost.activeRoot
        banner.delegate = context.coordinator
        let request = Request()
        if collapsible {
            let extras = Extras()
            extras.additionalParameters = ["collapsible": "bottom"]
            request.register(extras)
        }
        banner.load(request)
        return banner
    }

    func updateUIView(_ banner: BannerView, context: Context) {
        context.coordinator.onResult = onResult
    }

    static func dismantleUIView(_ banner: BannerView, coordinator: Coordinator) {
        banner.delegate = nil
    }

    @MainActor
    final class Coordinator: NSObject, BannerViewDelegate {
        var onResult: (Bool) -> Void

        init(onResult: @escaping (Bool) -> Void) { self.onResult = onResult }

        func bannerViewDidReceiveAd(_ bannerView: BannerView) { onResult(true) }
        func bannerView(_ bannerView: BannerView, didFailToReceiveAdWithError error: any Error) { onResult(false) }
    }
}

private struct NativeAdSlot: View {
    let unitId: String
    let isEnglish: Bool
    let onShown: () -> Void
    @StateObject private var loader = NativeAdModel()

    var body: some View {
        if let ad = loader.ad {
            VStack(alignment: .leading, spacing: 4) {
                AdLabel(isEnglish: isEnglish)
                NativeAdCard(ad: ad).frame(height: NativeAdCard.height)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .onAppear(perform: onShown)
        } else {
            Color.clear.frame(height: 1).onAppear { loader.load(unitId: unitId) }
        }
    }
}

private final class NativeAdModel: NSObject, ObservableObject, NativeAdLoaderDelegate {
    @Published private(set) var ad: NativeAd?
    private var loader: AdLoader?

    @MainActor
    func load(unitId: String) {
        guard loader == nil else { return }
        let loader = AdLoader(adUnitID: unitId, rootViewController: AdHost.activeRoot, adTypes: [.native], options: nil)
        loader.delegate = self
        loader.load(Request())
        self.loader = loader
    }

    func adLoader(_ adLoader: AdLoader, didReceive nativeAd: NativeAd) {
        DispatchQueue.main.async { self.ad = nativeAd }
    }

    /// The slot stays empty; it is tried again the next time the screen is built.
    func adLoader(_ adLoader: AdLoader, didFailToReceiveAdWithError error: any Error) {}
}

/// One full-width row: media on the left; headline, text and button on the right. The SDK adds the AdChoices icon.
private struct NativeAdCard: UIViewRepresentable {
    /// Google asks for at least 120x120 pt of media when the ad can hold a video.
    static let mediaSide: CGFloat = 120
    static let inset: CGFloat = 12
    static let height: CGFloat = mediaSide + inset * 2

    let ad: NativeAd

    func makeUIView(context: Context) -> NativeAdView {
        let card = NativeAdView()
        card.backgroundColor = UIColor(InLoveColors.pearl)
        card.layer.cornerRadius = InLoveMetrics.cardCornerRadius
        card.layer.borderWidth = 1
        card.layer.borderColor = UIColor(InLoveColors.cardBorder).cgColor
        card.clipsToBounds = true

        let media = MediaView()
        media.contentMode = .scaleAspectFit
        let headline = label(.preferredFont(forTextStyle: .headline), InLoveColors.deepPlum)
        let body = label(.preferredFont(forTextStyle: .footnote), InLoveColors.subtlePlum)
        let action = label(.preferredFont(forTextStyle: .subheadline), InLoveColors.rose)

        let texts = UIStackView(arrangedSubviews: [headline, body, action])
        texts.axis = .vertical
        texts.spacing = 6
        let row = UIStackView(arrangedSubviews: [media, texts])
        row.alignment = .center
        row.spacing = 12
        row.translatesAutoresizingMaskIntoConstraints = false
        card.addSubview(row)
        NSLayoutConstraint.activate([
            media.widthAnchor.constraint(equalToConstant: Self.mediaSide),
            media.heightAnchor.constraint(equalToConstant: Self.mediaSide),
            row.leadingAnchor.constraint(equalTo: card.leadingAnchor, constant: Self.inset),
            // Leaves the top-right corner free for the AdChoices icon.
            row.trailingAnchor.constraint(equalTo: card.trailingAnchor, constant: -28),
            row.topAnchor.constraint(equalTo: card.topAnchor, constant: Self.inset),
            row.bottomAnchor.constraint(equalTo: card.bottomAnchor, constant: -Self.inset),
        ])
        card.mediaView = media
        card.headlineView = headline
        card.bodyView = body
        card.callToActionView = action
        return card
    }

    func updateUIView(_ card: NativeAdView, context: Context) {
        guard card.nativeAd !== ad else { return }
        (card.headlineView as? UILabel)?.text = ad.headline
        (card.bodyView as? UILabel)?.text = ad.body
        (card.callToActionView as? UILabel)?.text = ad.callToAction
        card.bodyView?.isHidden = ad.body == nil
        card.callToActionView?.isHidden = ad.callToAction == nil
        card.mediaView?.mediaContent = ad.mediaContent
        // Last: this registers the views above for clicks.
        card.nativeAd = ad
    }

    private func label(_ font: UIFont, _ color: Color) -> UILabel {
        let label = UILabel()
        label.font = font
        label.textColor = UIColor(color)
        label.numberOfLines = 2
        // The SDK handles the taps.
        label.isUserInteractionEnabled = false
        return label
    }
}
#else
private struct NativeAdSlot: View {
    let unitId: String
    let isEnglish: Bool
    let onShown: () -> Void

    var body: some View { EmptyView() }
}
#endif
