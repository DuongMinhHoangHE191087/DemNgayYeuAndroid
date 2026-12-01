import InLoveIosCore
import SwiftUI

public struct GeminiAssistantSheetView: View {
    @EnvironmentObject private var env: AppEnvironment
    @Environment(\.dismiss) private var dismiss
    @State private var inputPrompt: String = ""
    @State private var errorMessage: String? = nil

    private let starterPromptsVi = [
        "Gợi ý combo hoa tulip & quà tặng lãng mạn",
        "Ý tưởng hẹn hò buổi tối dưới 500k",
        "Món đồ đôi tinh tế đeo đi làm mỗi ngày",
        "Kỷ niệm 1 năm nên chuẩn bị gì bất ngờ?"
    ]

    private let starterPromptsEn = [
        "Tulip flower pairing with companion gift",
        "Evening date ideas under $30",
        "Subtle matching couple accessories for work",
        "1-year anniversary surprise ideas"
    ]

    public init() {}

    public var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                messagesScrollView
                Divider()
                if let last = env.catalogState.lastAssistantResponse, !last.followUpPrompts.isEmpty {
                    followUpChipsView(prompts: last.followUpPrompts)
                }
                inputBar
            }
            .background(InLoveColors.softBlush.ignoresSafeArea())
            .navigationTitle(env.isEnglish ? "Gemini Love Concierge" : "Trợ Lý Tình Yêu Gemini")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(env.isEnglish ? "Done" : "Xong") { dismiss() }
                        .inLoveTapTarget()
                }
            }
        }
    }

    private var messagesScrollView: some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(spacing: 12) {
                    if env.catalogState.chatHistory.isEmpty {
                        emptyStateStarterView
                    } else {
                        ForEach(Array(env.catalogState.chatHistory.enumerated()), id: \.offset) { idx, turn in
                            chatBubbleView(turn: turn)
                                .id(idx)
                        }
                    }

                    if env.catalogState.isAskingAssistant {
                        HStack {
                            ProgressView()
                                .tint(InLoveColors.rose)
                            Text(env.isEnglish ? "Gemini is thinking..." : "Gemini đang suy nghĩ gợi ý...")
                                .font(.caption)
                                .foregroundStyle(InLoveColors.subtlePlum)
                            Spacer()
                        }
                        .padding(.horizontal, 16)
                    }

                    if let err = errorMessage {
                        Text(err)
                            .font(.caption)
                            .foregroundStyle(InLoveColors.rose)
                            .padding(.horizontal, 16)
                    }
                }
                .padding(.vertical, 16)
            }
            .onChange(of: env.catalogState.chatHistory.count) { _, newCount in
                if newCount > 0 {
                    withAnimation {
                        proxy.scrollTo(newCount - 1, anchor: .bottom)
                    }
                }
            }
        }
    }

    private var emptyStateStarterView: some View {
        VStack(spacing: 16) {
            Image(systemName: "sparkles")
                .font(.system(size: 36))
                .foregroundStyle(InLoveColors.rose)

            Text(env.isEnglish ? "How can Gemini inspire you today?" : "Bạn muốn Gemini gợi ý điều gì?")
                .font(InLoveTypography.serifHeadline)
                .foregroundStyle(InLoveColors.deepPlum)

            VStack(spacing: 8) {
                let starters = env.isEnglish ? starterPromptsEn : starterPromptsVi
                ForEach(starters, id: \.self) { prompt in
                    Button {
                        submitPrompt(prompt)
                    } label: {
                        HStack {
                            Text(prompt)
                                .font(.caption.weight(.medium))
                                .foregroundStyle(InLoveColors.deepPlum)
                                .multilineTextAlignment(.leading)
                            Spacer()
                            Image(systemName: "arrow.up.circle.fill")
                                .foregroundStyle(InLoveColors.rose)
                        }
                        .padding(10)
                        .background(
                            RoundedRectangle(cornerRadius: 10)
                                .fill(InLoveColors.pearl)
                                .overlay(RoundedRectangle(cornerRadius: 10).stroke(InLoveColors.cardBorder, lineWidth: 1))
                        )
                    }
                    .inLoveTapTarget()
                }
            }
            .padding(.horizontal, 16)
        }
        .padding(.vertical, 24)
    }

    private func chatBubbleView(turn: GeminiChatTurn) -> some View {
        let isUser = turn.role == "user"
        return HStack {
            if isUser { Spacer(minLength: 40) }
            VStack(alignment: isUser ? .trailing : .leading, spacing: 8) {
                Text(turn.text)
                    .font(.subheadline)
                    .foregroundStyle(isUser ? InLoveColors.pearl : InLoveColors.deepPlum)
                    .padding(12)
                    .background(
                        RoundedRectangle(cornerRadius: 14)
                            .fill(isUser ? InLoveColors.rose : InLoveColors.pearl)
                            .overlay(
                                RoundedRectangle(cornerRadius: 14)
                                    .stroke(isUser ? Color.clear : InLoveColors.cardBorder, lineWidth: 1)
                            )
                    )

                if !isUser, let resp = env.catalogState.lastAssistantResponse, !resp.suggestions.isEmpty {
                    suggestionsListView(suggestions: resp.suggestions)
                }
            }
            if !isUser { Spacer(minLength: 40) }
        }
        .padding(.horizontal, 16)
    }

    private func suggestionsListView(suggestions: [GeminiSuggestedCatalogItem]) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(env.isEnglish ? "Suggested Ideas:" : "Ý tưởng đính kèm:")
                .font(.caption2.weight(.bold))
                .foregroundStyle(InLoveColors.subtlePlum)

            ForEach(suggestions) { sug in
                let isSaved = env.catalogState.savedSuggestionIds.contains(sug.suggestionId)
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(suggestionTitle(sug))
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(InLoveColors.deepPlum)
                        Text(suggestionSubtitle(sug))
                            .font(.caption2)
                            .foregroundStyle(InLoveColors.subtlePlum)
                            .lineLimit(2)
                    }
                    Spacer()
                    Button {
                        env.catalogState.saveSuggestionToCatalog(sug)
                    } label: {
                        Text(isSaved ? (env.isEnglish ? "Saved ✓" : "Đã lưu ✓") : (env.isEnglish ? "Save Idea" : "Lưu ý tưởng"))
                            .font(.caption2.weight(.bold))
                            .foregroundStyle(isSaved ? InLoveColors.emeraldCheck : InLoveColors.rose)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 4)
                            .background(
                                Capsule().fill(isSaved ? InLoveColors.emeraldContainer : InLoveColors.surfaceContainerLow)
                            )
                    }
                    .disabled(isSaved)
                    .inLoveTapTarget()
                }
                .padding(8)
                .background(
                    RoundedRectangle(cornerRadius: 8)
                        .fill(InLoveColors.surfaceContainerLow)
                        .overlay(RoundedRectangle(cornerRadius: 8).stroke(InLoveColors.cardBorder, lineWidth: 1))
                )
            }
        }
    }

    private func followUpChipsView(prompts: [String]) -> some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(prompts, id: \.self) { prompt in
                    Button {
                        submitPrompt(prompt)
                    } label: {
                        Text(prompt)
                            .font(.caption2.weight(.medium))
                            .foregroundStyle(InLoveColors.deepPlum)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Capsule().fill(InLoveColors.surfaceContainerLow))
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 6)
        }
        .background(InLoveColors.pearl)
    }

    private var inputBar: some View {
        HStack(spacing: 8) {
            TextField(env.isEnglish ? "Ask a question..." : "Nhập câu hỏi...", text: $inputPrompt)
                .textFieldStyle(.plain)
                .padding(10)
                .background(
                    RoundedRectangle(cornerRadius: 20)
                        .fill(InLoveColors.surfaceContainerLow)
                        .overlay(RoundedRectangle(cornerRadius: 20).stroke(InLoveColors.cardBorder, lineWidth: 1))
                )

            Button {
                let text = inputPrompt
                inputPrompt = ""
                submitPrompt(text)
            } label: {
                Image(systemName: "arrow.up.circle.fill")
                    .font(.system(size: 32))
                    .foregroundStyle(inputPrompt.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? InLoveColors.subtlePlum : InLoveColors.rose)
            }
            .disabled(inputPrompt.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty || env.catalogState.isAskingAssistant)
            .inLoveTapTarget()
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .background(InLoveColors.pearl)
    }

    private func submitPrompt(_ text: String) {
        let clean = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !clean.isEmpty else { return }
        errorMessage = nil

        Task {
            do {
                try await env.catalogState.askAssistant(
                    prompt: clean,
                    dossier: env.dossier,
                    loveDays: env.loveDays,
                    occasionTitle: env.nextReadiness?.localizedTitle(isEnglish: env.isEnglish) ?? "",
                    isEnglish: env.isEnglish
                )
            } catch {
                errorMessage = error.localizedDescription
            }
        }
    }

    private func suggestionTitle(_ sug: GeminiSuggestedCatalogItem) -> String {
        if let combo = sug.giftCombo { return combo.title.resolve(isEnglish: env.isEnglish) }
        if let couple = sug.coupleItem { return couple.title.resolve(isEnglish: env.isEnglish) }
        if let dining = sug.diningSpot { return dining.title.resolve(isEnglish: env.isEnglish) }
        if let outing = sug.outingTrend { return outing.title.resolve(isEnglish: env.isEnglish) }
        if let mile = sug.milestone { return mile.title.resolve(isEnglish: env.isEnglish) }
        return env.isEnglish ? "Romantic Idea" : "Ý tưởng lãng mạn"
    }

    private func suggestionSubtitle(_ sug: GeminiSuggestedCatalogItem) -> String {
        if let combo = sug.giftCombo { return combo.summary.resolve(isEnglish: env.isEnglish) }
        if let couple = sug.coupleItem { return couple.subtitle.resolve(isEnglish: env.isEnglish) }
        if let dining = sug.diningSpot { return dining.ambience.resolve(isEnglish: env.isEnglish) }
        if let outing = sug.outingTrend { return outing.vibeSummary.resolve(isEnglish: env.isEnglish) }
        if let mile = sug.milestone { return mile.emotionalMeaning.resolve(isEnglish: env.isEnglish) }
        return ""
    }
}
