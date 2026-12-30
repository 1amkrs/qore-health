import SwiftUI
import WidgetKit

struct QoreTodayEntry: TimelineEntry {
    let date: Date
    let snapshot: QoreSharedSnapshot?
}

struct QoreTodayProvider: TimelineProvider {
    func placeholder(in context: Context) -> QoreTodayEntry {
        QoreTodayEntry(date: Date(), snapshot: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (QoreTodayEntry) -> Void) {
        completion(QoreTodayEntry(date: Date(), snapshot: QoreSharedSnapshotStore.load()))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<QoreTodayEntry>) -> Void) {
        let now = Date()
        let entry = QoreTodayEntry(date: now, snapshot: QoreSharedSnapshotStore.load())
        let nextRefresh = Calendar.current.date(byAdding: .minute, value: 30, to: now) ?? now.addingTimeInterval(1800)
        completion(Timeline(entries: [entry], policy: .after(nextRefresh)))
    }
}

struct QoreTodayWidget: Widget {
    let kind: String = QoreAppConstants.widgetKindToday

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: QoreTodayProvider()) { entry in
            QoreTodayWidgetView(entry: entry)
                .containerBackground(Color.black, for: .widget)
        }
        .configurationDisplayName("Qore Today")
        .description("Live steps, heart rate, sleep, and paired band battery.")
        .supportedFamilies([.systemSmall, .systemMedium, .accessoryCircular, .accessoryRectangular])
    }
}

private struct QoreTodayWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: QoreTodayEntry

    private let lime = Color(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0)
    private let moveGreen = Color(red: 0.19, green: 0.87, blue: 0.35)
    private let heartRed = Color(red: 0.99, green: 0.20, blue: 0.38)
    private let sleepIndigo = Color(red: 0.38, green: 0.44, blue: 1.00)

    var body: some View {
        switch family {
        case .systemSmall:
            smallView
                .widgetURL(URL(string: "\(QoreAppConstants.urlScheme)://summary"))
        case .systemMedium:
            mediumView
                .widgetURL(URL(string: "\(QoreAppConstants.urlScheme)://summary"))
        case .accessoryCircular:
            accessoryCircularView
        case .accessoryRectangular:
            accessoryRectangularView
        default:
            smallView
        }
    }

    private var steps: Int { entry.snapshot?.steps ?? 0 }
    private var stepGoal: Int { max(1, entry.snapshot?.stepGoal ?? 10_000) }
    private var stepProgress: Double { min(1.0, max(0.0, Double(steps) / Double(stepGoal))) }

    private var sleepText: String {
        guard let mins = entry.snapshot?.sleepMinutes, mins > 0 else { return "—" }
        let h = mins / 60
        let m = mins % 60
        return h > 0 ? "\(h)h \(m)m" : "\(m)m"
    }

    private var hrText: String {
        guard let hr = entry.snapshot?.avgHeartRateBpm, hr > 0 else { return "—" }
        return "\(hr) bpm"
    }

    private var formattedSteps: String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        return formatter.string(from: NSNumber(value: steps)) ?? "\(steps)"
    }

    private var smallView: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Image(systemName: "figure.walk")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(moveGreen)
                Text("STEPS")
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(.secondary)
                Spacer()
                if let pct = entry.snapshot?.batteryPercent {
                    Text("\(pct)%")
                        .font(.caption2.weight(.bold).monospacedDigit())
                        .foregroundStyle(pct <= 20 && entry.snapshot?.isCharging != true ? heartRed : lime)
                }
            }

            Spacer(minLength: 0)

            Text(entry.snapshot == nil ? "—" : formattedSteps)
                .font(.system(size: 28, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(.white)
                .minimumScaleFactor(0.7)
                .lineLimit(1)

            Text(entry.snapshot == nil ? "Open to sync" : "of \(stepGoal.formatted())")
                .font(.caption2)
                .foregroundStyle(.secondary)

            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(moveGreen.opacity(0.22))
                    Capsule()
                        .fill(moveGreen)
                        .frame(width: max(0, geo.size.width * stepProgress))
                }
            }
            .frame(height: 6)
        }
        .padding(2)
    }

    private var mediumView: some View {
        HStack(spacing: 16) {
            ZStack {
                Circle()
                    .stroke(moveGreen.opacity(0.22), lineWidth: 10)
                Circle()
                    .trim(from: 0, to: stepProgress)
                    .stroke(moveGreen, style: StrokeStyle(lineWidth: 10, lineCap: .round))
                    .rotationEffect(.degrees(-90))
                VStack(spacing: 1) {
                    Text(entry.snapshot == nil ? "—" : formattedSteps)
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(.white)
                        .minimumScaleFactor(0.6)
                        .lineLimit(1)
                    Text("STEPS")
                        .font(.system(size: 9, weight: .bold))
                        .foregroundStyle(.secondary)
                }
                .padding(.horizontal, 8)
            }
            .frame(width: 96, height: 96)

            VStack(alignment: .leading, spacing: 9) {
                HStack {
                    Text("Qore Health")
                        .font(.caption.weight(.bold))
                        .foregroundStyle(.secondary)
                    Spacer()
                    if let pct = entry.snapshot?.batteryPercent {
                        let isLow = pct <= 20 && entry.snapshot?.isCharging != true
                        Link(destination: URL(string: "\(QoreAppConstants.urlScheme)://device")!) {
                            Text(entry.snapshot?.isCharging == true ? "Chg \(pct)%" : (isLow ? "Low \(pct)%" : "Band \(pct)%"))
                                .font(.caption2.weight(.bold).monospacedDigit())
                                .foregroundStyle(isLow ? .white : .black)
                                .padding(.horizontal, 7)
                                .padding(.vertical, 3)
                                .background(Capsule().fill(isLow ? heartRed : lime))
                        }
                    }
                }

                metricRow(icon: "heart.fill", label: "Heart", value: hrText, tint: heartRed)
                metricRow(icon: "moon.stars.fill", label: "Sleep", value: sleepText, tint: sleepIndigo)
                metricRow(icon: "flame.fill", label: "Energy", value: entry.snapshot.map { "\($0.caloriesKcal) kcal" } ?? "—", tint: .orange)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(2)
    }

    private func metricRow(icon: String, label: String, value: String, tint: Color) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon)
                .font(.caption2.weight(.bold))
                .foregroundStyle(tint)
                .frame(width: 14)
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
            Spacer()
            Text(value)
                .font(.caption.weight(.bold).monospacedDigit())
                .foregroundStyle(.white)
        }
    }

    private var accessoryCircularView: some View {
        Gauge(value: stepProgress) {
            Image(systemName: "figure.walk")
        } currentValueLabel: {
            Text(entry.snapshot == nil ? "—" : "\(Int((stepProgress * 100).rounded()))")
                .font(.caption2.weight(.bold).monospacedDigit())
        }
        .gaugeStyle(.accessoryCircular)
    }

    private var accessoryRectangularView: some View {
        VStack(alignment: .leading, spacing: 2) {
            HStack(spacing: 4) {
                Image(systemName: "figure.walk")
                Text(entry.snapshot == nil ? "Qore Health" : "\(formattedSteps) steps")
                    .font(.headline.monospacedDigit())
            }
            if entry.snapshot != nil {
                ProgressView(value: stepProgress)
                Text("HR \(hrText) · Sleep \(sleepText)")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            } else {
                Text("Open app to sync")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
            }
        }
    }
}
