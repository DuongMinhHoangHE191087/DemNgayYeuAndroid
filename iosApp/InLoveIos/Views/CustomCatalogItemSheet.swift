import InLoveIosCore
import SwiftUI

public struct CustomCatalogItemSheet: View {
    @EnvironmentObject private var env: AppEnvironment
    @Environment(\.dismiss) private var dismiss

    @State private var selectedTab: Int = 0 // 0: Manual, 1: Import JSON
    @State private var itemType: Int = 0 // 0: Combo, 1: Couple, 2: Dining, 3: Outing
    @State private var titleVi: String = ""
    @State private var titleEn: String = ""
    @State private var descVi: String = ""
    @State private var descEn: String = ""
    @State private var budgetTier: BudgetTier = .mid300k800k
    @State private var minVndText: String = "300000"
    @State private var maxVndText: String = "600000"

    // JSON import
    @State private var rawJsonInput: String = ""
    @State private var importMessage: String? = nil
    @State private var importSuccess: Bool = false

    public init() {}

    public var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(env.isEnglish ? "Mode" : "Chế độ", selection: $selectedTab) {
                        Text(env.isEnglish ? "Add Custom Idea" : "Tạo ý tưởng").tag(0)
                        Text(env.isEnglish ? "Import JSON Pack" : "Nhập gói gợi ý").tag(1)
                    }
                    .pickerStyle(.segmented)
                }

                if selectedTab == 0 {
                    manualEntrySection
                } else {
                    jsonImportSection
                }
            }
            .navigationTitle(env.isEnglish ? "Custom Ideas & Packs" : "Ý Tưởng Tự Tạo & Gói Gợi Ý")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button(env.isEnglish ? "Cancel" : "Hủy") { dismiss() }
                        .inLoveTapTarget()
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button(env.isEnglish ? "Save" : "Lưu") {
                        if selectedTab == 0 {
                            saveManualItem()
                        } else {
                            executeImportJson()
                        }
                    }
                    .font(.body.weight(.bold))
                    .inLoveTapTarget()
                }
            }
        }
    }

    private var manualEntrySection: some View {
        Group {
            Section(env.isEnglish ? "Category" : "Phân loại ý tưởng") {
                Picker(env.isEnglish ? "Type" : "Loại ý tưởng", selection: $itemType) {
                    Text(env.isEnglish ? "Gift Combo" : "Combo quà tặng").tag(0)
                    Text(env.isEnglish ? "Couple Item" : "Đồ đôi").tag(1)
                    Text(env.isEnglish ? "Dining & Food" : "Quán ăn & Món ngon").tag(2)
                    Text(env.isEnglish ? "Outing Trend" : "Trend hẹn hò").tag(3)
                }
            }

            Section(env.isEnglish ? "Title & Description" : "Tiêu đề & Mô tả") {
                TextField(env.isEnglish ? "Title (Vietnamese)" : "Tiêu đề (Tiếng Việt)", text: $titleVi)
                TextField(env.isEnglish ? "Title (English)" : "Tiêu đề (English)", text: $titleEn)
                TextField(env.isEnglish ? "Short description (Vietnamese)" : "Mô tả ngắn (Tiếng Việt)", text: $descVi)
                TextField(env.isEnglish ? "Short description (English)" : "Mô tả ngắn (English)", text: $descEn)
            }

            Section(env.isEnglish ? "Budget" : "Ngân sách dự tính") {
                Picker(env.isEnglish ? "Budget Tier" : "Mức giá", selection: $budgetTier) {
                    ForEach(BudgetTier.allCases, id: \.self) { tier in
                        Text(tier.label(isEnglish: env.isEnglish)).tag(tier)
                    }
                }
                HStack {
                    Text(env.isEnglish ? "Min (VND):" : "Tối thiểu (VND):")
                    TextField("300000", text: $minVndText)
                        .keyboardType(.numberPad)
                }
                HStack {
                    Text(env.isEnglish ? "Max (VND):" : "Tối đa (VND):")
                    TextField("600000", text: $maxVndText)
                        .keyboardType(.numberPad)
                }
            }
        }
    }

    private var jsonImportSection: some View {
        Section(
            header: Text(env.isEnglish ? "Paste JSON Pack" : "Dán nội dung JSON gói gợi ý"),
            footer: Text(
                env.isEnglish
                    ? "Paste a compatible InLove catalog JSON or overlay pack to extend your local ideas without app update."
                    : "Dán tệp JSON gói gợi ý tương thích để mở rộng danh sách ý tưởng mà không cần cập nhật ứng dụng."
            )
        ) {
            TextEditor(text: $rawJsonInput)
                .frame(minHeight: 180)
                .font(.caption.monospaced())

            if let msg = importMessage {
                Text(msg)
                    .font(.caption)
                    .foregroundStyle(importSuccess ? InLoveColors.emeraldCheck : InLoveColors.rose)
            }
        }
    }

    private func saveManualItem() {
        let title = LocalizedText(vi: titleVi.trimmingCharacters(in: .whitespacesAndNewlines), en: titleEn.trimmingCharacters(in: .whitespacesAndNewlines))
        let desc = LocalizedText(vi: descVi.trimmingCharacters(in: .whitespacesAndNewlines), en: descEn.trimmingCharacters(in: .whitespacesAndNewlines))
        guard !title.vi.isEmpty || !title.en.isEmpty else { return }

        let minVnd = Int64(minVndText) ?? 0
        let maxVnd = Int64(maxVndText) ?? 0
        let newId = "user_\(Int64(Date().timeIntervalSince1970 * 1000))"

        switch itemType {
        case 0:
            let item = GiftComboItem(
                id: newId,
                title: title,
                summary: desc,
                budgetTier: budgetTier,
                minVnd: minVnd,
                maxVnd: maxVnd,
                origin: .userCustom
            )
            env.catalogState.catalogService.saveCustomGiftCombo(item)
        case 1:
            let item = CoupleItemEntry(
                id: newId,
                title: title,
                subtitle: desc,
                budgetTier: budgetTier,
                minVnd: minVnd,
                maxVnd: maxVnd,
                origin: .userCustom
            )
            env.catalogState.catalogService.saveCustomCoupleItem(item)
        case 2:
            let item = DiningSpotIdea(
                id: newId,
                title: title,
                cuisineCategory: LocalizedText(vi: "Ẩm thực", en: "Dining"),
                ambience: desc,
                budgetTier: budgetTier,
                minVnd: minVnd,
                maxVnd: maxVnd,
                origin: .userCustom
            )
            env.catalogState.catalogService.saveCustomDiningSpot(item)
        default:
            let item = OutingTrendIdea(
                id: newId,
                title: title,
                vibeSummary: desc,
                budgetTier: budgetTier,
                minVnd: minVnd,
                maxVnd: maxVnd,
                origin: .userCustom
            )
            env.catalogState.catalogService.saveCustomOutingTrend(item)
        }

        env.catalogState.refreshRecommendations(dossier: env.dossier, isEnglish: env.isEnglish)
        dismiss()
    }

    private func executeImportJson() {
        let trimmed = rawJsonInput.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else {
            importMessage = env.isEnglish ? "JSON is empty" : "Chưa nhập nội dung JSON"
            importSuccess = false
            return
        }

        let success = env.catalogState.importJsonPack(trimmed)
        importSuccess = success
        if success {
            importMessage = env.isEnglish ? "Imported successfully!" : "Nhập gói gợi ý thành công!"
            env.catalogState.refreshRecommendations(dossier: env.dossier, isEnglish: env.isEnglish)
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.0) {
                dismiss()
            }
        } else {
            importMessage = env.isEnglish ? "Invalid JSON format" : "Định dạng JSON chưa đúng chuẩn"
        }
    }
}
