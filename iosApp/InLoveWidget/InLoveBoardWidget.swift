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

    var body: some View {
        Group {
            if let doc = entry.doc {
                Canvas { context, size in
                    let side = min(size.width, size.height)
                    context.withCGContext { cg in
                        cg.translateBy(x: (size.width - side) / 2, y: (size.height - side) / 2)
                        BoardCGRenderer.draw(in: cg, doc: doc, now: entry.date, size: side)
                    }
                }
            } else {
                Text("Ghép đôi online để dùng Bảng Đen")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.white)
                    .multilineTextAlignment(.center)
                    .padding()
            }
        }
        .widgetURL(URL(string: "inlove://board"))
        .containerBackground(for: .widget) {
            Color.black
        }
    }
}

struct InLoveBoardWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: BoardWidgetContract.kind, provider: InLoveBoardProvider()) { entry in
            InLoveBoardEntryView(entry: entry)
        }
        .configurationDisplayName(Locale.preferredLanguages.first?.hasPrefix("vi") == true ? "Bảng Đen" : "Chalkboard")
        .description(Locale.preferredLanguages.first?.hasPrefix("vi") == true ? "Bảng vẽ chung của hai bạn, ngay trên màn hình chính." : "Your shared drawing board, right on your home screen.")
        .supportedFamilies([.systemSmall, .systemLarge])
    }
}
