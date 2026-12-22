import SwiftUI
import WidgetKit

struct RemoteWidgetEntry: TimelineEntry {
    let date: Date
}

struct RemoteWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> RemoteWidgetEntry {
        RemoteWidgetEntry(date: Date())
    }

    func getSnapshot(in context: Context, completion: @escaping (RemoteWidgetEntry) -> Void) {
        completion(RemoteWidgetEntry(date: Date()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<RemoteWidgetEntry>) -> Void) {
        let entry = RemoteWidgetEntry(date: Date())
        completion(Timeline(entries: [entry], policy: .never))
    }
}

struct RemoteWidgetEntryView: View {
    @Environment(\.widgetFamily) private var family
    var entry: RemoteWidgetEntry

    private let deepLink = URL(string: "webosremote://open")!

    var body: some View {
        switch family {
        case .accessoryCircular:
            ZStack {
                AccessoryWidgetBackground()
                Image(systemName: "appletvremote.gen4.fill")
                    .font(.title3)
            }
            .widgetURL(deepLink)
        case .accessoryRectangular:
            HStack(spacing: 8) {
                Image(systemName: "appletvremote.gen4.fill")
                    .font(.title3)
                VStack(alignment: .leading, spacing: 1) {
                    Text("webOS Remote")
                        .font(.caption.weight(.bold))
                    Text("Smart TV")
                        .font(.caption2)
                        .opacity(0.75)
                }
            }
            .widgetURL(deepLink)
        default:
            VStack(spacing: 8) {
                Image(systemName: "appletvremote.gen4.fill")
                    .font(.largeTitle)
                    .foregroundColor(Color(red: 0.22, green: 0.74, blue: 0.97))
                Text("webOS Remote")
                    .font(.caption.weight(.bold))
                    .foregroundColor(.white)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(Color(red: 0.06, green: 0.09, blue: 0.16))
            .widgetURL(deepLink)
        }
    }
}

@main
struct SmartTVRemoteWidget: Widget {
    let kind: String = "SmartTVRemoteWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: RemoteWidgetProvider()) { entry in
            RemoteWidgetEntryView(entry: entry)
        }
        .configurationDisplayName("webOS Remote")
        .description("Quick launch Smart TV Remote from the Lock Screen.")
        .supportedFamilies([.accessoryCircular, .accessoryRectangular, .systemSmall])
    }
}
