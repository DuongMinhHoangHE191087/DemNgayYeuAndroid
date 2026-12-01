import InLoveIosCore
import SwiftUI

public struct LoveCatalogDiscoverySection: View {
    @EnvironmentObject private var env: AppEnvironment
    @State private var showCustomSheet = false
    @State private var showAssistantSheet = false

    private let flowerOptions: [(id: String?, labelVi: String, labelEn: String)] = [
        (nil, "Tất cả hoa", "All flowers"),
        ("pastel_rose", "Hồng pastel", "Pastel Rose"),
        ("tulip", "Tulip", "Tulip"),
        ("sunflower", "Hướng dương", "Sunflower"),
        ("babys_breath", "Baby", "Baby's Breath"),
        ("peony", "Mẫu đơn", "Peony"),
        ("hydrangea", "Cẩm tú cầu", "Hydrangea"),
        ("lily", "Hoa ly", "Lily")
    ]

    private let categoriesVi = ["Hoa & Combo", "Đồ Đôi", "Ăn Uống", "Trend Hẹn Hò", "Cột Mốc"]
    private let categoriesEn = ["Flowers & Combos", "Couple Items", "Dining", "Outing Trends", "Milestones"]

    public init() {}

    public var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            headerRow
            marketSelectorRow
            categoryTabsRow
            if env.catalogState.activeDiscoveryTab == 0 {
                flowerCompanionFilterRow
            }
            searchBar
            contentForSelectedCategory
        }
        .padding(.vertical, 8)
        .sheet(isPresented: $showCustomSheet) {
            CustomCatalogItemSheet()
                .environmentObject(env)
        }
        .sheet(isPresented: $showAssistantSheet) {
            GeminiAssistantSheetView()
                .environmentObject(env)
        }
    }

    private var headerRow: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(env.isEnglish ? "InLove Discovery Catalog" : "Kho Gợi Ý & Trải Nghiệm")
                    .font(InLoveTypography.serifHeadline)
                    .foregroundStyle(InLoveColors.deepPlum)
                Text(env.isEnglish ? "Curated romantic ideas tailored to your partner" : "Ý tưởng lãng mạn chọn lọc dành riêng cho đôi bạn")
                    .font(.caption)
                    .foregroundStyle(InLoveColors.subtlePlum)
            }
            Spacer()
            Button {
                showAssistantSheet = true
            } label: {
                Label(env.isEnglish ? "Gemini" : "Hỏi AI", systemImage: "sparkles")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(InLoveColors.rose)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 6)
                    .background(Capsule().fill(InLoveColors.surfaceContainerLow))
            }
            .inLoveTapTarget()
        }
    }

    private var marketSelectorRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 6) {
                ForEach(["VN", "GLOBAL", "US", "KR", "JP"], id: \.self) { market in
                    let selected = env.catalogState.selectedMarket == market
                    Button {
                        env.catalogState.selectedMarket = market
                        env.catalogState.refreshRecommendations(dossier: env.dossier, isEnglish: env.isEnglish)
                    } label: {
                        Text(market)
                            .font(.caption2.weight(.bold))
                            .foregroundStyle(selected ? InLoveColors.pearl : InLoveColors.deepPlum)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(Capsule().fill(selected ? InLoveColors.rose : InLoveColors.surfaceContainerLow))
                    }
                }
            }
        }
    }

    private var categoryTabsRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                let titles = env.isEnglish ? categoriesEn : categoriesVi
                ForEach(0..<titles.count, id: \.self) { idx in
                    let selected = env.catalogState.activeDiscoveryTab == idx
                    Button {
                        env.catalogState.activeDiscoveryTab = idx
                    } label: {
                        Text(titles[idx])
                            .font(.subheadline.weight(selected ? .bold : .medium))
                            .foregroundStyle(selected ? InLoveColors.rose : InLoveColors.deepPlum)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 6)
                            .background(
                                Capsule().fill(selected ? InLoveColors.softBlush : InLoveColors.surfaceContainerLow)
                            )
                            .overlay(
                                Capsule().stroke(selected ? InLoveColors.rose : Color.clear, lineWidth: 1)
                            )
                    }
                }
            }
        }
    }

    private var flowerCompanionFilterRow: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(env.isEnglish ? "Flower & Companion Gift Pairing:" : "Tặng hoa kèm theo quà gì?")
                .font(.caption.weight(.semibold))
                .foregroundStyle(InLoveColors.subtlePlum)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(flowerOptions, id: \.labelVi) { option in
                        let selected = env.catalogState.selectedFlowerTypeId == option.id
                        Button {
                            env.catalogState.selectedFlowerTypeId = option.id
                            env.catalogState.refreshRecommendations(dossier: env.dossier, isEnglish: env.isEnglish)
                        } label: {
                            Text(env.isEnglish ? option.labelEn : option.labelVi)
                                .font(.caption2)
                                .foregroundStyle(selected ? InLoveColors.pearl : InLoveColors.deepPlum)
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(Capsule().fill(selected ? InLoveColors.rose : InLoveColors.surfaceContainerLow))
                        }
                    }
                }
            }
        }
    }

    private var searchBar: some View {
        HStack {
            Image(systemName: "magnifyingglass")
                .foregroundStyle(InLoveColors.subtlePlum)
            TextField(env.isEnglish ? "Search ideas, dishes, places..." : "Tìm kiếm ý tưởng, món ăn, địa điểm...", text: $env.catalogState.searchQuery)
                .textFieldStyle(.plain)
                .font(.caption)
                .onChange(of: env.catalogState.searchQuery) { _, _ in
                    env.catalogState.refreshRecommendations(dossier: env.dossier, isEnglish: env.isEnglish)
                }
            if !env.catalogState.searchQuery.isEmpty {
                Button {
                    env.catalogState.searchQuery = ""
                    env.catalogState.refreshRecommendations(dossier: env.dossier, isEnglish: env.isEnglish)
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .foregroundStyle(InLoveColors.subtlePlum)
                }
            }
        }
        .padding(8)
        .background(
            RoundedRectangle(cornerRadius: 10)
                .fill(InLoveColors.pearl)
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(InLoveColors.cardBorder, lineWidth: 1))
        )
    }

    @ViewBuilder
    private var contentForSelectedCategory: some View {
        switch env.catalogState.activeDiscoveryTab {
        case 0:
            combosList
        case 1:
            coupleItemsList
        case 2:
            diningSpotsList
        case 3:
            outingTrendsList
        default:
            milestonesList
        }
    }

    private var combosList: some View {
        VStack(spacing: 10) {
            ForEach(env.catalogState.scoredCombos) { scored in
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text(scored.item.title.resolve(isEnglish: env.isEnglish))
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(InLoveColors.deepPlum)
                        Spacer()
                        Text(scored.item.budgetTier.label(isEnglish: env.isEnglish))
                            .font(.caption2)
                            .foregroundStyle(InLoveColors.rose)
                    }

                    if let pairing = scored.item.flowerPairing {
                        HStack(spacing: 4) {
                            Text("💐 \(pairing.flowerName.resolve(isEnglish: env.isEnglish))")
                            Text("+")
                            Text("🎁 \(pairing.companionGift.resolve(isEnglish: env.isEnglish))")
                        }
                        .font(.caption2.weight(.medium))
                        .foregroundStyle(InLoveColors.rose)
                    }

                    Text(scored.item.summary.resolve(isEnglish: env.isEnglish))
                        .font(.caption)
                        .foregroundStyle(InLoveColors.subtlePlum)

                    if !scored.matchReasons.isEmpty {
                        HStack(spacing: 4) {
                            ForEach(scored.matchReasons, id: \.vi) { reason in
                                Text("• \(reason.resolve(isEnglish: env.isEnglish))")
                                    .font(.caption2)
                                    .foregroundStyle(InLoveColors.emeraldCheck)
                            }
                        }
                    }
                }
                .inLoveCard()
            }
        }
    }

    private var coupleItemsList: some View {
        VStack(spacing: 10) {
            ForEach(env.catalogState.scoredCoupleItems) { scored in
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text(scored.item.title.resolve(isEnglish: env.isEnglish))
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(InLoveColors.deepPlum)
                        Spacer()
                        Text(scored.item.subtlety.label(isEnglish: env.isEnglish))
                            .font(.caption2)
                            .foregroundStyle(InLoveColors.rose)
                    }
                    Text(scored.item.subtitle.resolve(isEnglish: env.isEnglish))
                        .font(.caption)
                        .foregroundStyle(InLoveColors.subtlePlum)
                }
                .inLoveCard()
            }
        }
    }

    private var diningSpotsList: some View {
        VStack(spacing: 10) {
            ForEach(env.catalogState.scoredDiningSpots) { scored in
                VStack(alignment: .leading, spacing: 6) {
                    HStack {
                        Text(scored.item.title.resolve(isEnglish: env.isEnglish))
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(InLoveColors.deepPlum)
                        Spacer()
                        Text(scored.item.cuisineCategory.resolve(isEnglish: env.isEnglish))
                            .font(.caption2)
                            .foregroundStyle(InLoveColors.rose)
                    }
                    Text(scored.item.ambience.resolve(isEnglish: env.isEnglish))
                        .font(.caption)
                        .foregroundStyle(InLoveColors.subtlePlum)
                }
                .inLoveCard()
            }
        }
    }

    private var outingTrendsList: some View {
        VStack(spacing: 10) {
            ForEach(env.catalogState.scoredOutings) { scored in
                VStack(alignment: .leading, spacing: 6) {
                    Text(scored.item.title.resolve(isEnglish: env.isEnglish))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(InLoveColors.deepPlum)
                    Text(scored.item.vibeSummary.resolve(isEnglish: env.isEnglish))
                        .font(.caption)
                        .foregroundStyle(InLoveColors.subtlePlum)
                }
                .inLoveCard()
            }
        }
    }

    private var milestonesList: some View {
        VStack(spacing: 10) {
            ForEach(env.catalogState.filteredMilestones) { item in
                VStack(alignment: .leading, spacing: 6) {
                    Text(item.title.resolve(isEnglish: env.isEnglish))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(InLoveColors.deepPlum)
                    Text(item.emotionalMeaning.resolve(isEnglish: env.isEnglish))
                        .font(.caption)
                        .foregroundStyle(InLoveColors.subtlePlum)
                }
                .inLoveCard()
            }
        }
    }
}
