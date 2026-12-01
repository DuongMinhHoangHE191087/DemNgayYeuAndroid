import InLoveIosCore
import SwiftUI

public struct ByokGeminiSettingsSection: View {
    @EnvironmentObject private var env: AppEnvironment
    @State private var inputKey: String = ""
    @State private var isShowingKey: Bool = false
    @State private var showDeleteConfirmation: Bool = false
    @State private var toastMessage: String? = nil

    public init() {}

    public var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            headerRow
            privacyBadge
            keyInputRow
            modelSelector
            actionButtonsRow
            testResultFeedback
            assistantEntryButton
            Divider().background(InLoveColors.cardBorder)
            catalogStatusRow
        }
        .inLoveCard()
        .sheet(isPresented: $env.catalogState.showByokAssistantSheet) {
            GeminiAssistantSheetView()
                .environmentObject(env)
        }
        .sheet(isPresented: $env.catalogState.showCustomItemSheet) {
            CustomCatalogItemSheet()
                .environmentObject(env)
        }
        .alert(
            env.isEnglish ? "Delete Gemini Key?" : "Xóa khóa Gemini?",
            isPresented: $showDeleteConfirmation
        ) {
            Button(env.isEnglish ? "Cancel" : "Hủy", role: .cancel) {}
            Button(env.isEnglish ? "Delete" : "Xóa", role: .destructive) {
                try? env.catalogState.clearKey()
                inputKey = ""
            }
        } message: {
            Text(
                env.isEnglish
                    ? "Your API key will be permanently removed from this device."
                    : "Khóa API sẽ được xóa hoàn toàn khỏi thiết bị của bạn."
            )
        }
    }

    private var headerRow: some View {
        HStack {
            Text(env.isEnglish ? "Personal Gemini & Catalog" : "Gemini Cá Nhân & Kho Ý Tưởng")
                .font(InLoveTypography.serifHeadline)
                .foregroundStyle(InLoveColors.deepPlum)
            Spacer()
            if env.catalogState.hasByokKey {
                Text(env.isEnglish ? "Active" : "Đã kích hoạt")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(InLoveColors.emeraldCheck)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(Capsule().fill(InLoveColors.emeraldContainer))
            }
        }
    }

    private var privacyBadge: some View {
        HStack(spacing: 6) {
            Image(systemName: "lock.shield.fill")
                .foregroundStyle(InLoveColors.emeraldCheck)
            Text(
                env.isEnglish
                    ? "Locally encrypted • Direct to Google • Zero InLove server relay"
                    : "Chỉ lưu mã hóa trên máy • Gửi thẳng Google • Không qua máy chủ InLove"
            )
            .font(.caption2.weight(.medium))
            .foregroundStyle(InLoveColors.emeraldCheck)
        }
        .padding(8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: 8)
                .fill(InLoveColors.emeraldContainer.opacity(0.6))
        )
    }

    private var keyInputRow: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(env.isEnglish ? "Google Gemini API Key" : "Khóa API Google Gemini")
                .font(.caption.weight(.semibold))
                .foregroundStyle(InLoveColors.subtlePlum)

            HStack {
                if env.catalogState.hasByokKey && !isShowingKey && inputKey.isEmpty {
                    Text(env.catalogState.maskedPreview)
                        .font(.body.monospaced())
                        .foregroundStyle(InLoveColors.deepPlum)
                        .frame(maxWidth: .infinity, alignment: .leading)
                } else {
                    if isShowingKey {
                        TextField(env.isEnglish ? "Paste AIzaSy..." : "Dán khóa AIzaSy...", text: $inputKey)
                            .textInputAutocapitalization(.never)
                            .disableAutocorrection(true)
                    } else {
                        SecureField(env.isEnglish ? "Paste AIzaSy..." : "Dán khóa AIzaSy...", text: $inputKey)
                            .textInputAutocapitalization(.never)
                            .disableAutocorrection(true)
                    }
                }

                Button {
                    isShowingKey.toggle()
                } label: {
                    Image(systemName: isShowingKey ? "eye.slash" : "eye")
                        .foregroundStyle(InLoveColors.subtlePlum)
                }
                .inLoveTapTarget()
            }
            .padding(10)
            .background(
                RoundedRectangle(cornerRadius: 10)
                    .stroke(InLoveColors.cardBorder, lineWidth: 1)
                    .background(RoundedRectangle(cornerRadius: 10).fill(InLoveColors.surfaceContainerLow))
            )
        }
    }

    private var modelSelector: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(env.isEnglish ? "AI Model" : "Mô hình AI")
                .font(.caption.weight(.semibold))
                .foregroundStyle(InLoveColors.subtlePlum)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(GeminiModelCatalog.models) { option in
                        let selected = env.catalogState.selectedModelId == option.id
                        Button {
                            env.catalogState.selectedModelId = option.id
                            env.catalogState.keyStore.saveSelectedModelId(option.id)
                        } label: {
                            VStack(alignment: .leading, spacing: 2) {
                                HStack(spacing: 4) {
                                    Text(option.displayName)
                                        .font(.caption.weight(.bold))
                                    if option.recommended {
                                        Text("★")
                                            .font(.caption2)
                                            .foregroundStyle(InLoveColors.vipGoldText)
                                    }
                                }
                                Text(option.tagline(isEnglish: env.isEnglish))
                                    .font(.caption2)
                                    .lineLimit(1)
                            }
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .foregroundStyle(selected ? InLoveColors.pearl : InLoveColors.deepPlum)
                            .background(
                                Capsule().fill(selected ? InLoveColors.rose : InLoveColors.surfaceContainerLow)
                            )
                        }
                    }
                }
            }
        }
    }

    private var actionButtonsRow: some View {
        HStack(spacing: 10) {
            Button {
                Task { await env.catalogState.testConnection() }
            } label: {
                if env.catalogState.isTestingKey {
                    ProgressView().tint(InLoveColors.deepPlum)
                } else {
                    Text(env.isEnglish ? "Test" : "Kiểm tra")
                }
            }
            .buttonStyle(InLoveSecondaryButtonStyle())
            .inLoveTapTarget()
            .disabled(env.catalogState.isTestingKey)

            if !inputKey.isEmpty {
                Button(env.isEnglish ? "Save Key" : "Lưu khóa") {
                    try? env.catalogState.saveKey(inputKey)
                    inputKey = ""
                }
                .buttonStyle(InLovePrimaryButtonStyle())
                .inLoveTapTarget()
            }

            if env.catalogState.hasByokKey {
                Button(env.isEnglish ? "Delete" : "Xóa") {
                    showDeleteConfirmation = true
                }
                .buttonStyle(InLoveSecondaryButtonStyle())
                .inLoveTapTarget()
            }
        }
    }

    @ViewBuilder
    private var testResultFeedback: some View {
        if let res = env.catalogState.testResult {
            HStack(spacing: 6) {
                Image(systemName: res.success ? "checkmark.circle.fill" : "exclamationmark.triangle.fill")
                    .foregroundStyle(res.success ? InLoveColors.emeraldCheck : InLoveColors.rose)
                Text(res.message(isEnglish: env.isEnglish))
                    .font(.caption)
                    .foregroundStyle(res.success ? InLoveColors.emeraldCheck : InLoveColors.rose)
            }
            .padding(.vertical, 4)
        }
    }

    private var assistantEntryButton: some View {
        Button {
            env.catalogState.showByokAssistantSheet = true
        } label: {
            HStack {
                Image(systemName: "sparkles")
                Text(env.isEnglish ? "Ask Gemini & Add Ideas" : "Hỏi Gemini & Gợi Ý Thêm Ý Tưởng")
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption)
            }
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(InLoveColors.rose)
            .padding(.vertical, 4)
        }
        .inLoveTapTarget()
    }

    private var catalogStatusRow: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(env.isEnglish ? "Love Catalog v\(env.catalogState.catalogVersion)" : "Kho ý tưởng v\(env.catalogState.catalogVersion)")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(InLoveColors.deepPlum)
                Text(
                    env.isEnglish
                        ? "\(env.catalogState.customItemsCount) custom ideas saved"
                        : "\(env.catalogState.customItemsCount) ý tưởng tự lưu"
                )
                .font(.caption2)
                .foregroundStyle(InLoveColors.subtlePlum)
            }
            Spacer()
            Button(env.isEnglish ? "Custom / Import" : "Tự tạo / Nhập gói") {
                env.catalogState.showCustomItemSheet = true
            }
            .buttonStyle(InLoveSecondaryButtonStyle())
            .inLoveTapTarget()
        }
    }
}
