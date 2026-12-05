import InLoveIosCore
import SwiftUI
import WidgetKit

struct InLoveBoardEntry: TimelineEntry {
    let date: Date
    /// nil when the app has not stored a board yet (not paired online).
    let doc: BoardDoc?
}

struct InLoveBoardProvider: TimelineProvider {
    func placeholder(in context: Context) -> InLoveBoardEntry {
        InLoveBoardEntry(date: Date(), doc: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (InLoveBoardEntry) -> Void) {
        completion(InLoveBoardEntry(date: Date(), doc: BoardWidgetStore().read()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<InLoveBoardEntry>) -> Void) {
        let now = Date()
        guard let doc = BoardWidgetStore().read() else {
            // other reloads come from the app (WidgetCenter.reloadTimelines)
            completion(Timeline(entries: [InLoveBoardEntry(date: now, doc: nil)], policy: .never))
            return
        }
        let plan = BoardExpiry.widgetTimeline(doc: doc, now: now)
        let entries = plan.dates.map { InLoveBoardEntry(date: $0, doc: doc) }
        completion(Timeline(entries: entries, policy: plan.more ? .atEnd : .never))
    }
}

struct InLoveBoardEntryView: View {
    let entry: InLoveBoardEntry

    private var isVietnamese: Bool {
        Locale.preferredLanguages.first?.hasPrefix("vi") == true
    }

    private var activeReactions: [String] {
        guard let doc = entry.doc else { return [] }
        let nowMs = Int64(entry.date.timeIntervalSince1970 * 1000.0)
        let visible = BoardExpiry.visible(doc, nowMs: nowMs)
        return visible.reactions
            .sorted { $0.value.at > $1.value.at }
            .map { $0.value.e }
            .prefix(2)
            .map { $0 }
    }

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            if let doc = entry.doc {
                Canvas { context, size in
                    let side = min(size.width, size.height)
                    context.withCGContext { cg in
                        cg.translateBy(x: (size.width - side) / 2, y: (size.height - side) / 2)
                        BoardCGRenderer.draw(in: cg, doc: doc, now: entry.date, size: side)
                    }
                }
                if !activeReactions.isEmpty {
                    HStack(spacing: 4) {
                        ForEach(Array(activeReactions.enumerated()), id: \.offset) { _, emoji in
                            Text(emoji).font(.system(size: 14))
                        }
                    }
                    .padding(.horizontal, 8)
                    .padding(.vertical, 4)
                    .background(.ultraThinMaterial, in: Capsule())
                    .padding(6)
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
            Color(red: 0.106, green: 0.106, blue: 0.106)
        }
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
