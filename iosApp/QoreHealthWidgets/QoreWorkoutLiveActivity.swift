import ActivityKit
import SwiftUI
import WidgetKit

struct QoreWorkoutLiveActivity: Widget {
    private let lime = Color(red: 223.0 / 255.0, green: 252.0 / 255.0, blue: 161.0 / 255.0)
    private let cardioBlue = Color(red: 0.16, green: 0.64, blue: 1.00)
    private let heartRed = Color(red: 0.99, green: 0.20, blue: 0.38)

    var body: some WidgetConfiguration {
        ActivityConfiguration(for: QoreWorkoutAttributes.self) { context in
            lockScreenView(context: context)
                .activityBackgroundTint(.black)
                .activitySystemActionForegroundColor(lime)
        } dynamicIsland: { context in
            DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    HStack(spacing: 6) {
                        Image(systemName: context.attributes.sfSymbol)
                            .foregroundStyle(accent(for: context.attributes.mode))
                        Text(context.attributes.title)
                            .font(.caption.weight(.bold))
                            .lineLimit(1)
                    }
                }
                DynamicIslandExpandedRegion(.trailing) {
                    timerText(state: context.state, compact: false)
                        .font(.title3.weight(.bold).monospacedDigit())
                        .foregroundStyle(context.state.restEndDate != nil ? lime : .white)
                }
                DynamicIslandExpandedRegion(.bottom) {
                    expandedBottom(context: context)
                }
            } compactLeading: {
                Image(systemName: context.state.restEndDate != nil ? "timer" : context.attributes.sfSymbol)
                    .foregroundStyle(context.state.restEndDate != nil ? lime : accent(for: context.attributes.mode))
            } compactTrailing: {
                timerText(state: context.state, compact: true)
                    .font(.caption2.weight(.bold).monospacedDigit())
                    .foregroundStyle(context.state.restEndDate != nil ? lime : .white)
                    .frame(maxWidth: 52)
            } minimal: {
                Image(systemName: context.state.restEndDate != nil ? "timer" : context.attributes.sfSymbol)
                    .foregroundStyle(context.state.restEndDate != nil ? lime : accent(for: context.attributes.mode))
            }
            .widgetURL(URL(string: "\(QoreAppConstants.urlScheme)://workouts"))
            .keylineTint(accent(for: context.attributes.mode))
        }
    }

    private func accent(for mode: QoreWorkoutAttributes.Mode) -> Color {
        mode == .strength ? lime : cardioBlue
    }

    @ViewBuilder
    private func lockScreenView(context: ActivityViewContext<QoreWorkoutAttributes>) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Image(systemName: context.attributes.sfSymbol)
                    .foregroundStyle(accent(for: context.attributes.mode))
                Text(context.attributes.title)
                    .font(.headline)
                    .foregroundStyle(.white)
                Spacer()
                timerText(state: context.state, compact: false)
                    .font(.title2.weight(.bold).monospacedDigit())
                    .foregroundStyle(context.state.restEndDate != nil ? lime : .white)
            }

            HStack(spacing: 12) {
                Text(context.state.subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                Spacer()
                if let hr = context.state.heartRateBpm, hr > 0 {
                    Label("\(hr)", systemImage: "heart.fill")
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(heartRed)
                }
                if let dist = context.state.distanceMeters, dist >= 10 {
                    Text(String(format: "%.2f km", dist / 1000.0))
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(cardioBlue)
                }
                if let done = context.state.completedSets, let total = context.state.totalSets, total > 0 {
                    Text("\(done)/\(total) sets")
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(lime)
                }
            }
        }
        .padding(14)
    }

    @ViewBuilder
    private func expandedBottom(context: ActivityViewContext<QoreWorkoutAttributes>) -> some View {
        HStack(spacing: 12) {
            Text(context.state.subtitle)
                .font(.caption)
                .foregroundStyle(.secondary)
                .lineLimit(1)
            Spacer()
            if let dist = context.state.distanceMeters, dist >= 10 {
                Text(String(format: "%.2f km", dist / 1000.0))
                    .font(.caption.weight(.bold).monospacedDigit())
                    .foregroundStyle(cardioBlue)
            }
            if let hr = context.state.heartRateBpm, hr > 0 {
                Label("\(hr) bpm", systemImage: "heart.fill")
                    .font(.caption.weight(.bold).monospacedDigit())
                    .foregroundStyle(heartRed)
            }
            if let done = context.state.completedSets, let total = context.state.totalSets, total > 0 {
                Text("\(done)/\(total) sets")
                    .font(.caption.weight(.bold).monospacedDigit())
                    .foregroundStyle(lime)
            }
        }
    }

    @ViewBuilder
    private func timerText(state: QoreWorkoutAttributes.ContentState, compact: Bool) -> some View {
        if let restEnd = state.restEndDate, restEnd > Date() {
            Text(timerInterval: Date()...restEnd, countsDown: true)
                .multilineTextAlignment(.trailing)
        } else if state.isPaused {
            let mins = state.pausedElapsedSeconds / 60
            let secs = state.pausedElapsedSeconds % 60
            Text(compact ? String(format: "%d:%02d", mins, secs) : String(format: "PAUSED %d:%02d", mins, secs))
                .multilineTextAlignment(.trailing)
        } else {
            Text(state.timerStartDate, style: .timer)
                .multilineTextAlignment(.trailing)
        }
    }
}
