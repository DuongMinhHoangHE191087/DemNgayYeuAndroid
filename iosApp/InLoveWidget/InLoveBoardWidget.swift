import InLoveIosCore
import SwiftUI
import WidgetKit

struct InLoveBoardEntry: TimelineEntry {
    let date: Date
    /// nil when the app has not stored a board yet (not paired online).
    let doc: BoardDoc?
    let snapshot: CoupleWidgetSnapshotRecord
}

struct InLoveBoardProvider: TimelineProvider {
    func placeholder(in context: Context) -> InLoveBoardEntry {
        InLoveBoardEntry(date: Date(), doc: nil, snapshot: .preview)
    }

    func getSnapshot(in context: Context, completion: @escaping (InLoveBoardEntry) -> Void) {
        let record = context.isPreview ? .preview : CoupleWidgetSnapshotRecord.loadFromAppGroup()
        completion(InLoveBoardEntry(date: Date(), doc: BoardWidgetStore().read(), snapshot: record))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<InLoveBoardEntry>) -> Void) {
        let now = Date()
        let record = CoupleWidgetSnapshotRecord.loadFromAppGroup()
        guard let doc = BoardWidgetStore().read() else {
            // other reloads come from the app (WidgetCenter.reloadTimelines)
            completion(Timeline(entries: [InLoveBoardEntry(date: now, doc: nil, snapshot: record)], policy: .never))
            return
        }
        let plan = BoardExpiry.widgetTimeline(doc: doc, now: now)
        let entries = plan.dates.map { InLoveBoardEntry(date: $0, doc: doc, snapshot: record) }
        completion(Timeline(entries: entries, policy: plan.more ? .atEnd : .never))
    }
}

struct InLoveBoardEntryView: View {
    let entry: InLoveBoardEntry

    private var isVietnamese: Bool {
        Locale.preferredLanguages.first?.hasPrefix("vi") == true
    }

    private var nowMs: Int64 {
        Int64((entry.date.timeIntervalSince1970 * 1000.0).rounded(.down))
    }

    private var isExpiredFallback: Bool {
        guard let doc = entry.doc else { return false }
        return !BoardExpiry.hasActiveElements(doc, nowMs: nowMs) && entry.snapshot.fallbackToLoveDaysOnExpiry
    }

    private var countdownBadgeText: String? {
        guard let doc = entry.doc,
              let remainingMs = BoardExpiry.remainingUntilEmptyMs(doc, nowMs: nowMs) else {
            return nil
        }
        let mins = max((remainingMs + 59_999) / 60_000, 1)
        let hours = mins / 60
        if hours > 0 {
            return isVietnamese ? "Còn \(hours)g" : "\(hours)h left"
        }
        return isVietnamese ? "Còn \(mins)p" : "\(mins)m left"
    }

    private var activeReactions: [String] {
        guard let doc = entry.doc else { return [] }
        let visible = BoardExpiry.visible(doc, nowMs: nowMs)
        return visible.reactions
            .sorted { $0.value.at > $1.value.at }
            .map { $0.value.e }
            .prefix(2)
            .map { $0 }
    }

    var body: some View {
        Group {
            if isExpiredFallback {
                expiredLoveDaysFallbackView
            } else if let doc = entry.doc {
                ZStack {
                    Canvas { context, size in
                        let side = min(size.width, size.height)
                        context.withCGContext { cg in
                            cg.translateBy(x: (size.width - side) / 2, y: (size.height - side) / 2)
                            BoardCGRenderer.draw(in: cg, doc: doc, now: entry.date, size: side)
                        }
                    }
                    if let badge = countdownBadgeText {
                        VStack {
                            HStack {
                                Text(badge)
                                    .font(.caption2.weight(.semibold))
                                    .foregroundStyle(.white)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(.ultraThinMaterial, in: Capsule())
                                Spacer()
                            }
                            Spacer()
                        }
                        .padding(6)
                    }
                    if !activeReactions.isEmpty {
                        VStack {
                            Spacer()
                            HStack {
                                Spacer()
                                HStack(spacing: 4) {
                                    ForEach(Array(activeReactions.enumerated()), id: \.offset) { _, emoji in
                                        Text(emoji).font(.system(size: 14))
                                    }
                                }
                                .padding(.horizontal, 8)
                                .padding(.vertical, 4)
                                .background(.ultraThinMaterial, in: Capsule())
                            }
                        }
                        .padding(6)
                    }
                }
            } else {
                Text(isVietnamese ? "Ghép đôi online để dùng Bảng Đen" : "Pair online to use the board")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.white)
                    .multilineTextAlignment(.center)
                    .padding()
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .widgetURL(URL(string: "inlove://board"))
        .containerBackground(for: .widget) {
            if isExpiredFallback {
                Color(red: 1.0, green: 0.961, blue: 0.973)
            } else {
                Color(red: 0.106, green: 0.106, blue: 0.106)
            }
        }
    }

    private var expiredLoveDaysFallbackView: some View {
        let data = entry.snapshot.displaySnapshot()
        let deepPlum = Color(red: 0.122, green: 0.016, blue: 0.086)
        let subtlePlum = Color(red: 0.29, green: 0.098, blue: 0.204)
        let rose = Color(red: 0.914, green: 0.118, blue: 0.388)
        return VStack(spacing: 4) {
            Text("\(data.partner1Name) ❤ \(data.partner2Name)")
                .font(.caption2.weight(.bold))
                .foregroundStyle(rose)
                .lineLimit(1)
                .privacySensitive()
            Text("\(data.loveDays)")
                .font(.system(size: 36, weight: .heavy, design: .rounded))
                .foregroundStyle(deepPlum)
                .minimumScaleFactor(0.7)
            Text(isVietnamese ? "ngày bên nhau" : "days together")
                .font(.caption.weight(.semibold))
                .foregroundStyle(subtlePlum)
            if !data.nextOccasionTitle.isEmpty {
                Text(data.nextOccasionTitle)
                    .font(.caption2)
                    .foregroundStyle(subtlePlum)
                    .lineLimit(1)
                    .privacySensitive()
            }
            Text(isVietnamese ? "24h kết thúc · Nhấn để vẽ lại" : "24h expired · Tap to draw")
                .font(.system(size: 9, weight: .semibold))
                .foregroundStyle(rose)
                .padding(.top, 2)
        }
        .padding(10)
    }
}

struct InLoveBoardWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: BoardWidgetContract.kind, provider: InLoveBoardProvider()) { entry in
            InLoveBoardEntryView(entry: entry)
        }
        .configurationDisplayName(Locale.preferredLanguages.first?.hasPrefix("vi") == true ? "Bảng Đen Đôi" : "Couple Board")
        .description(
            Locale.preferredLanguages.first?.hasPrefix("vi") == true
                ? "Bảng vẽ chung của hai bạn hiển thị trực tiếp trên màn hình chính."
                : "Your shared drawing board updated live on both partners' home screens."
        )
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
    }
}
