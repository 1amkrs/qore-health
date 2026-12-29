import Charts
import SwiftUI

struct SleepView: View {
    @Environment(QoreStore.self) private var store
    @State private var range: TimeRange = .week

    private var sleepWindow: [(dateIso: String, session: SleepSession?)] {
        HealthMath.sleepCalendarWindow(sessions: store.state.sleepSessions, endDateIso: store.todayIso, days: range.days)
    }

    private var avgMinutes: Int? {
        HealthMath.averageSleepMinutes(sleepWindow.compactMap(\.session))
    }

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 16) {
                Picker("Range", selection: $range) {
                    ForEach(TimeRange.allCases) { r in Text(r.rawValue).tag(r) }
                }
                .pickerStyle(.segmented)

                // Hero Duration Card
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Label("Last Night", systemImage: "moon.stars.fill")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(QoreColors.sleep)
                        Spacer()
                        if let score = store.todaySleep?.sleepScore {
                            MetricPillBadge(text: "Score \(score)", color: QoreColors.sleep)
                        } else if store.sleepStreakDays >= 2 {
                            MetricPillBadge(text: "\(store.sleepStreakDays)d streak", systemImage: "flame.fill", color: QoreColors.sleep)
                        }
                    }

                    Text(store.todaySleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "No sleep data")
                        .font(.system(size: 36, weight: .bold, design: .rounded))
                        .monospacedDigit()

                    if let s = store.todaySleep {
                        Text("\(DateUtils.timeString(epochMs: s.startEpochMs)) – \(DateUtils.timeString(epochMs: s.endEpochMs)) · Goal \(DateUtils.formatDurationMinutes(store.state.goals.dailySleepMinutes))")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    } else {
                        Text("Sync a compatible wearable or Apple Health to view sleep duration and stages.")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .qoreCard(padding: 18, cornerRadius: 20)

                // Stage breakdown (strictly only when reported!)
                if let sleep = store.todaySleep, sleep.hasStageBreakdown {
                    VStack(alignment: .leading, spacing: 12) {
                        Text("Stages")
                            .font(.headline)

                        stageRow("Deep", minutes: sleep.deepMinutes, session: sleep, color: .indigo)
                        stageRow("Core / Light", minutes: sleep.lightMinutes, session: sleep, color: .blue)
                        stageRow("REM", minutes: sleep.remMinutes, session: sleep, color: .cyan)
                        stageRow("Awake", minutes: sleep.awakeMinutes, session: sleep, color: .orange)
                    }
                    .qoreCard(padding: 16, cornerRadius: 20)
                }

                // Trend Chart
                if range != .day {
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Sleep Trend")
                                .font(.headline)
                            Spacer()
                            if let avg = avgMinutes {
                                Text("Avg \(DateUtils.formatDurationMinutes(avg))")
                                    .font(.caption.weight(.semibold).monospacedDigit())
                                    .foregroundStyle(QoreColors.sleep)
                            }
                        }

                        Chart(sleepWindow, id: \.dateIso) { item in
                            let hours = Double(item.session?.totalDurationMinutes ?? 0) / 60.0
                            BarMark(
                                x: .value("Day", DateUtils.shortMonthDay(iso: item.dateIso)),
                                y: .value("Hours", hours)
                            )
                            .cornerRadius(5)
                            .foregroundStyle(QoreColors.sleep.gradient)
                        }
                        .chartXAxis {
                            if range == .month {
                                AxisMarks(values: .stride(by: 5))
                            } else {
                                AxisMarks()
                            }
                        }
                        .chartYAxisLabel("hrs")
                        .frame(height: 175)
                    }
                    .qoreCard(padding: 16, cornerRadius: 20)
                }
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 90)
        }
        .background(QoreColors.groupedBackground)
        .navigationTitle("Sleep")
        .navigationBarTitleDisplayMode(.large)
    }

    @ViewBuilder
    private func stageRow(_ label: String, minutes: Int?, session: SleepSession, color: Color) -> some View {
        if let mins = minutes, mins > 0 {
            let pct = HealthMath.sleepStagePercent(minutes: mins, session: session)
            let frac = HealthMath.sleepStageFraction(minutes: mins, session: session)
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(label).font(.subheadline.weight(.medium))
                    Spacer()
                    Text("\(DateUtils.formatDurationMinutes(mins)) (\(pct)%)")
                        .font(.subheadline.weight(.semibold).monospacedDigit())
                        .foregroundStyle(color)
                }
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(color.opacity(0.16))
                        Capsule().fill(color).frame(width: geo.size.width * frac)
                    }
                }
                .frame(height: 8)
            }
        }
    }
}
