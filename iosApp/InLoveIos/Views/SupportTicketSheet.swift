import InLoveIosCore
import SwiftUI

@MainActor
public struct SupportTicketSheet: View {
    @EnvironmentObject private var env: AppEnvironment
    @Environment(\.dismiss) private var dismiss

    @State private var category: FeedbackCategory = .bug
    @State private var severity: FeedbackSeverity = .medium
    @State private var subject: String = ""
    @State private var message: String = ""
    @State private var email: String = ""
    @State private var idempotencyKey: String = FeedbackTicketRequest.generateIdempotencyKey()
    @State private var isSubmitting = false
    @State private var submitError: String?
    @State private var receipt: FeedbackTicketReceipt?
    @State private var recentReceipts: [FeedbackTicketReceipt] = []
    @State private var lookupCode: String = ""
    @State private var lookupStatus: FeedbackTicketStatus?
    @State private var lookupError: String?
    @State private var isLookingUp = false
    @State private var copiedTicketCode = false

    private let service = IosFeedbackService()

    public init() {}

    private var apiBaseUrl: String {
        (Bundle.main.object(forInfoDictionaryKey: "INLOVE_API_BASE_URL") as? String) ?? ""
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: InLoveMetrics.sectionGap) {
                    if let currentReceipt = receipt {
                        receiptCard(currentReceipt)
                    } else {
                        ticketFormCard
                    }
                    lookupCard
                }
                .padding(.horizontal, InLoveMetrics.screenMargin)
                .padding(.vertical, 12)
            }
            .background(InLoveColors.softBlush.ignoresSafeArea())
            .navigationTitle(env.isEnglish ? "Support & Bug Report" : "Hỗ trợ & Báo lỗi")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(env.isEnglish ? "Done" : "Xong") { dismiss() }
                        .foregroundStyle(InLoveColors.rose)
                        .inLoveTapTarget()
                }
            }
            .task {
                recentReceipts = await service.loadReceipts()
            }
        }
    }

    private var ticketFormCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(env.isEnglish ? "Category" : "Phân loại")
                .font(.caption.weight(.bold))
                .foregroundStyle(InLoveColors.rose)
            Picker(env.isEnglish ? "Category" : "Phân loại", selection: $category) {
                ForEach(FeedbackCategory.allCases, id: \.self) { item in
                    Text(item.label(isEnglish: env.isEnglish)).tag(item)
                }
            }
            .pickerStyle(.segmented)

            Text(env.isEnglish ? "Severity" : "Mức độ")
                .font(.caption.weight(.bold))
                .foregroundStyle(InLoveColors.rose)
            Picker(env.isEnglish ? "Severity" : "Mức độ", selection: $severity) {
                ForEach(FeedbackSeverity.allCases, id: \.self) { item in
                    Text(item.label(isEnglish: env.isEnglish)).tag(item)
                }
            }
            .pickerStyle(.segmented)

            TextField(env.isEnglish ? "Subject (optional)" : "Tiêu đề ngắn (tuỳ chọn)", text: $subject)
                .textFieldStyle(.roundedBorder)
                .frame(minHeight: InLoveMetrics.minTapTarget)

            TextEditor(text: $message)
                .frame(minHeight: 96)
                .padding(6)
                .background(RoundedRectangle(cornerRadius: 12).stroke(InLoveColors.cardBorder))

            Text("\(message.trimmingCharacters(in: .whitespacesAndNewlines).count)/4000")
                .font(InLoveTypography.metadataCaption)
                .foregroundStyle(InLoveColors.subtlePlum)

            TextField(env.isEnglish ? "Contact email (optional)" : "Email liên hệ (tuỳ chọn)", text: $email)
                .keyboardType(.emailAddress)
                .textInputAutocapitalization(.never)
                .textFieldStyle(.roundedBorder)
                .frame(minHeight: InLoveMetrics.minTapTarget)

            if let submitError {
                Text(submitError)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(InLoveColors.urgentCrimson)
            }

            Button {
                Task { await submit() }
            } label: {
                if isSubmitting {
                    ProgressView()
                } else {
                    Text(submitError != nil
                         ? (env.isEnglish ? "Retry Sending" : "Thử gửi lại")
                         : (env.isEnglish ? "Submit Ticket" : "Gửi phiếu hỗ trợ"))
                }
            }
            .buttonStyle(InLovePrimaryButtonStyle())
            .disabled(isSubmitting)
            .inLoveTapTarget()
        }
        .inLoveCard()
    }

    private func receiptCard(_ item: FeedbackTicketReceipt) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Label(
                env.isEnglish ? "Ticket Received" : "Đã tiếp nhận phiếu hỗ trợ",
                systemImage: "checkmark.circle.fill"
            )
            .font(InLoveTypography.serifHeadline)
            .foregroundStyle(InLoveColors.emeraldCheck)

            Text(item.ticketCode)
                .font(InLoveTypography.metricNumber)
                .foregroundStyle(InLoveColors.deepPlum)

            HStack(spacing: 10) {
                Button(copiedTicketCode ? (env.isEnglish ? "Copied" : "Đã chép") : (env.isEnglish ? "Copy Code" : "Chép mã")) {
                    #if os(iOS)
                    UIPasteboard.general.string = item.ticketCode
                    #endif
                    copiedTicketCode = true
                }
                .buttonStyle(InLoveSecondaryButtonStyle())
                .inLoveTapTarget()

                Button(env.isEnglish ? "New Ticket" : "Gửi phiếu khác") {
                    receipt = nil
                    subject = ""
                    message = ""
                    submitError = nil
                    idempotencyKey = FeedbackTicketRequest.generateIdempotencyKey()
                }
                .buttonStyle(InLoveSecondaryButtonStyle())
                .inLoveTapTarget()
            }
        }
        .inLoveCard()
    }

    private var lookupCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(env.isEnglish ? "Check Ticket Status" : "Tra cứu trạng thái phiếu")
                .font(InLoveTypography.serifHeadline)
                .foregroundStyle(InLoveColors.deepPlum)

            HStack(spacing: 8) {
                TextField("TKT-XXXXXX", text: $lookupCode)
                    .textInputAutocapitalization(.characters)
                    .textFieldStyle(.roundedBorder)
                    .frame(minHeight: InLoveMetrics.minTapTarget)

                Button(isLookingUp ? "..." : (env.isEnglish ? "Check" : "Tra cứu")) {
                    Task { await lookup(lookupCode) }
                }
                .buttonStyle(InLoveSecondaryButtonStyle())
                .inLoveTapTarget()
            }

            if let lookupError {
                Text(lookupError)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(InLoveColors.urgentCrimson)
            }
            if let lookupStatus {
                Text("\(lookupStatus.ticketCode) · \(lookupStatus.status.uppercased()) (\(lookupStatus.severity))")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(InLoveColors.emeraldCheck)
            }
            if !recentReceipts.isEmpty {
                ForEach(recentReceipts.prefix(3)) { prev in
                    Button("\(prev.ticketCode) · \(prev.status)") {
                        lookupCode = prev.ticketCode
                        Task { await lookup(prev.ticketCode) }
                    }
                    .font(.caption.weight(.medium))
                    .foregroundStyle(InLoveColors.rose)
                    .inLoveTapTarget()
                }
            }
        }
        .inLoveCard()
    }

    private func submit() async {
        isSubmitting = true
        submitError = nil
        let version = (Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String) ?? "1.1.0"
        let req = FeedbackTicketRequest(
            category: category,
            severity: severity,
            subject: subject,
            message: message,
            email: email,
            supportCode: env.coupleCode,
            platform: "ios",
            appVersion: version,
            osVersion: ProcessInfo.processInfo.operatingSystemVersionString,
            deviceModel: "iPhone",
            screenName: "SettingsView",
            diagnostics: [
                "isPro": env.isPro.description,
                "loveDays": String(env.loveDays),
                "locale": env.isEnglish ? "en" : "vi",
            ],
            idempotencyKey: idempotencyKey
        )
        let outcome = await service.submitTicket(apiBaseUrl: apiBaseUrl, request: req, isEnglish: env.isEnglish)
        switch outcome {
        case let .success(created):
            receipt = created
            lookupCode = created.ticketCode
            recentReceipts = await service.loadReceipts()
            idempotencyKey = FeedbackTicketRequest.generateIdempotencyKey()
        case let .validationError(msg), let .error(_, msg, _):
            submitError = msg
        case .unconfigured:
            submitError = env.isEnglish ? "Support URL is not configured yet." : "Máy chủ hỗ trợ chưa được cấu hình."
        }
        isSubmitting = false
    }

    private func lookup(_ code: String) async {
        isLookingUp = true
        lookupError = nil
        let outcome = await service.lookupTicket(apiBaseUrl: apiBaseUrl, ticketCode: code, isEnglish: env.isEnglish)
        switch outcome {
        case let .success(status):
            lookupStatus = status
            recentReceipts = await service.loadReceipts()
        case .invalidCode:
            lookupError = env.isEnglish ? "Invalid ticket code." : "Mã phiếu không hợp lệ."
        case .notFound:
            lookupError = env.isEnglish ? "Ticket not found." : "Không tìm thấy phiếu."
        case let .error(_, msg, _):
            lookupError = msg
        case .unconfigured:
            lookupError = env.isEnglish ? "Support URL is not configured yet." : "Máy chủ hỗ trợ chưa được cấu hình."
        }
        isLookingUp = false
    }
}
