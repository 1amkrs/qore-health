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

                // Hero Duration + Score Arc Showcase
                let sleep = store.todaySleep
                HStack(spacing: 16) {
                    VStack(alignment: .leading, spacing: 6) {
                        if range != .day, sleep != nil {
                            Text("Last Night")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(.secondary)
                        }
                        Text(sleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "No Data")
                            .font(.system(size: 36, weight: .bold, design: .rounded))
                            .monospacedDigit()

                        if let s = sleep {
                            Text("\(DateUtils.timeString(epochMs: s.startEpochMs)) – \(DateUtils.timeString(epochMs: s.endEpochMs))")
                                .font(.caption.weight(.medium).monospacedDigit())
                                .foregroundStyle(.secondary)
                            if store.sleepStreakDays >= 2 {
                                MetricPillBadge(text: "\(store.sleepStreakDays)d streak", systemImage: "flame.fill", color: QoreColors.sleep)
                            }
                        } else {
                            Text("Goal \(DateUtils.formatDurationMinutes(store.state.goals.dailySleepMinutes))")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                    }

                    Spacer(minLength: 4)

                    if let score = sleep?.sleepScore {
                        ScoreArcGauge(score: score, subtitle: "Score", tint: QoreColors.sleep, size: 90, lineWidth: 7.5)
                    } else {
                        ProgressRingView(
                            progress: Double(sleep?.totalDurationMinutes ?? 0) / Double(max(1, store.state.goals.dailySleepMinutes)),
                            lineWidth: 9,
                            color: QoreColors.sleep
                        )
                        .frame(width: 78, height: 78)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .qoreHeroCard(tint: QoreColors.sleep, padding: 20, cornerRadius: 24)

                // Hypnogram Ribbon & Stage Breakdown
                if let sleep, sleep.hasStageBreakdown {
                    VStack(alignment: .leading, spacing: 14) {
                        HStack {
                            Text("Stages")
                                .font(.headline)
                            Spacer()
                            Text("Goal \(DateUtils.formatDurationMinutes(store.state.goals.dailySleepMinutes))")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }

                        SleepStageStrip(session: sleep, height: 22)

                        HStack {
                            Text(DateUtils.timeString(epochMs: sleep.startEpochMs))
                            Spacer()
                            Text(DateUtils.timeString(epochMs: sleep.endEpochMs))
                        }
                        .font(.caption2.monospacedDigit())
                        .foregroundStyle(.tertiary)

                        Divider().opacity(0.45)

                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                            stageTile("Deep", minutes: sleep.deepMinutes, session: sleep, color: .indigo)
                            stageTile("Light", minutes: sleep.lightMinutes, session: sleep, color: .blue)
                            stageTile("REM", minutes: sleep.remMinutes, session: sleep, color: .cyan)
                            stageTile("Awake", minutes: sleep.awakeMinutes, session: sleep, color: .orange)
                        }
                    }
                    .qoreCard(padding: 18, cornerRadius: 22)
                }

                // Trend Chart
                if range != .day {
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Text("Sleep Trend")
                                .font(.headline)
                            Spacer()
                            if let avg = avgMinutes {
                                MetricPillBadge(text: "Avg \(DateUtils.formatDurationMinutes(avg))", color: QoreColors.sleep)
                            }
                        }

                        if sleepWindow.allSatisfy({ $0.session == nil }) {
                            Text("No sleep recorded for this period.")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                                .frame(maxWidth: .infinity, minHeight: 140)
                        } else {
                            Chart {
                                RuleMark(y: .value("Goal", Double(store.state.goals.dailySleepMinutes) / 60.0))
                                    .foregroundStyle(QoreColors.sleep.opacity(0.4))
                                    .lineStyle(StrokeStyle(lineWidth: 1, dash: [4, 4]))

                                ForEach(sleepWindow, id: \.dateIso) { item in
                                    let hours = Double(item.session?.totalDurationMinutes ?? 0) / 60.0
                                    BarMark(
                                        x: .value("Day", DateUtils.shortMonthDay(iso: item.dateIso)),
                                        y: .value("Hours", hours)
                                    )
                                    .cornerRadius(6)
                                    .foregroundStyle(QoreColors.sleep)
                                }
                            }
                            .chartXAxis {
                                if range == .month {
                                    AxisMarks(values: .stride(by: 5))
                                } else {
                                    AxisMarks(values: .stride(by: 2))
                                }
                            }
                            .chartYAxisLabel("hrs")
                            .chartPlotStyle { plot in plot.clipped() }
                            .frame(height: 180)
                        }
                    }
                    .qoreCard(padding: 18, cornerRadius: 22)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: QoreColors.sleep))
        .navigationTitle("Sleep")
        .navigationBarTitleDisplayMode(.large)
    }

    @ViewBuilder
    private func stageTile(_ label: String, minutes: Int?, session: SleepSession, color: Color) -> some View {
        if let mins = minutes, mins > 0 {
            let pct = HealthMath.sleepStagePercent(minutes: mins, session: session)
            let frac = HealthMath.sleepStageFraction(minutes: mins, session: session)
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Circle().fill(color).frame(width: 8, height: 8)
                    Text(label).font(.caption.weight(.medium)).foregroundStyle(.secondary)
                    Spacer()
                    Text("\(pct)%").font(.caption2.weight(.bold).monospacedDigit()).foregroundStyle(color)
                }
                Text(DateUtils.formatDurationMinutes(mins))
                    .font(.headline.monospacedDigit())
                GeometryReader { geo in
                    ZStack(alignment: .leading) {
                        Capsule().fill(color.opacity(0.16))
                        Capsule().fill(color).frame(width: min(geo.size.width, max(4, geo.size.width * min(1, max(0, frac)))))
                    }
                }
                .frame(height: 5)
            }
            .padding(12)
            .background(color.opacity(0.08), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
    }
}
