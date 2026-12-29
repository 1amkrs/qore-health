import Charts
import SwiftUI

struct HeartHealthView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble
    var initialMetric: VitalMetric = .heartRate
    @State private var range: TimeRange = .day
    @State private var metric: VitalMetric

    init(initialMetric: VitalMetric = .heartRate) {
        self.initialMetric = initialMetric
        _metric = State(initialValue: initialMetric)
    }

    enum VitalMetric: String, CaseIterable, Identifiable {
        case heartRate = "HR"
        case spo2 = "SpO₂"
        case hrv = "HRV"
        case stress = "Stress"
        var id: String { rawValue }
    }

    private var vitalsWindow: [(dateIso: String, summary: VitalsSummary?)] {
        HealthMath.vitalsCalendarWindow(summaries: store.state.vitalsSummaries, endDateIso: store.todayIso, days: range.days)
    }

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 16) {
                Picker("Range", selection: $range) {
                    ForEach(TimeRange.allCases) { r in Text(r.rawValue).tag(r) }
                }
                .pickerStyle(.segmented)

                Picker("Metric", selection: $metric) {
                    ForEach(VitalMetric.allCases) { m in Text(m.rawValue).tag(m) }
                }
                .pickerStyle(.segmented)

                chartCard

                // Summary grid
                let stats = HealthMath.vitalsRangeStats(vitalsWindow.compactMap(\.summary))
                HStack(spacing: 10) {
                    statTile("Resting HR", value: store.todayVitals?.restingHeartRateBpm.map { "\($0) bpm" } ?? "—", tint: QoreColors.heart)
                    statTile("Min / Max", value: (stats.min != nil && stats.max != nil) ? "\(stats.min!)/\(stats.max!)" : "—", tint: QoreColors.heart)
                    statTile("HRV", value: store.todayVitals?.hrvMs.map { "\($0) ms" } ?? "—", tint: QoreColors.hrv)
                }

                // Live Spot Check (only active when Pebble Qore band connected)
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        Label("Live Check", systemImage: "waveform.path.ecg")
                            .font(.headline)
                        Spacer()
                        if ble.liveSensorStatus.activeType != nil {
                            ProgressView()
                                .controlSize(.small)
                        }
                    }

                    if let msg = ble.liveSensorStatus.statusMessage {
                        Text(msg)
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    } else {
                        Text(ble.connectionState == .connected
                             ? "Hold still for ~25 seconds while your band locks onto a reading."
                             : "Connect your Pebble Qore band to run on-demand HR and SpO₂ checks.")
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }

                    HStack(spacing: 10) {
                        Button {
                            if ble.liveSensorStatus.activeType == .heartRate {
                                ble.stopLiveCheck()
                            } else {
                                ble.startLiveCheck(.heartRate)
                            }
                        } label: {
                            Label(ble.liveSensorStatus.activeType == .heartRate ? "Stop HR" : "Check HR", systemImage: "heart.fill")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(QoreColors.heart)
                        .disabled(ble.connectionState != .connected)

                        Button {
                            if ble.liveSensorStatus.activeType == .spo2 {
                                ble.stopLiveCheck()
                            } else {
                                ble.startLiveCheck(.spo2)
                            }
                        } label: {
                            Label(ble.liveSensorStatus.activeType == .spo2 ? "Stop SpO₂" : "Check SpO₂", systemImage: "drop.fill")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.bordered)
                        .tint(QoreColors.spo2)
                        .disabled(ble.connectionState != .connected)
                    }
                }
                .qoreCard(padding: 16, cornerRadius: 20)
            }
            .padding(.horizontal, 16)
            .padding(.bottom, 90)
        }
        .background(QoreColors.groupedBackground)
        .navigationTitle("Heart Health")
        .navigationBarTitleDisplayMode(.large)
    }

    @ViewBuilder
    private var chartCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(metricTitle)
                .font(.headline)

            if metric == .heartRate && range == .day {
                let samples = store.todayHeartRateSamples
                if samples.isEmpty {
                    Text("No heart rate samples logged today.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, minHeight: 160)
                } else {
                    let bpms = samples.map(\.bpm)
                    let minY = max(30, (bpms.min() ?? 50) - 5)
                    let maxY = (bpms.max() ?? 120) + 5
                    Chart(samples) { s in
                        let dt = DateUtils.date(fromEpochMs: s.timestampEpochMs)
                        AreaMark(
                            x: .value("Time", dt),
                            yStart: .value("Base", minY),
                            yEnd: .value("BPM", s.bpm)
                        )
                        .interpolationMethod(.catmullRom)
                        .foregroundStyle(LinearGradient(colors: [QoreColors.heart.opacity(0.26), .clear], startPoint: .top, endPoint: .bottom))
                        LineMark(
                            x: .value("Time", dt),
                            y: .value("BPM", s.bpm)
                        )
                        .foregroundStyle(QoreColors.heart)
                        .interpolationMethod(.catmullRom)
                    }
                    .chartYScale(domain: minY...maxY)
                    .frame(height: 185)
                }
            } else {
                let points = vitalsWindow.compactMap { item -> (label: String, value: Int)? in
                    guard let s = item.summary else { return nil }
                    let val: Int?
                    switch metric {
                    case .heartRate: val = s.avgHeartRateBpm
                    case .spo2: val = s.spo2Percent
                    case .hrv: val = s.hrvMs
                    case .stress: val = s.stressScore
                    }
                    guard let v = val else { return nil }
                    return (DateUtils.shortMonthDay(iso: item.dateIso), v)
                }
                if points.isEmpty {
                    Text("No \(metric.rawValue) data for this period.")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .frame(maxWidth: .infinity, minHeight: 160)
                } else {
                    let values = points.map(\.value)
                    let minY: Int = metric == .spo2 ? max(80, (values.min() ?? 95) - 2) : 0
                    let maxY: Int = metric == .spo2 ? 100 : max(10, (values.max() ?? 100) + max(4, (values.max() ?? 100) / 10))
                    Chart(points, id: \.label) { pt in
                        BarMark(
                            x: .value("Day", pt.label),
                            y: .value(metric.rawValue, pt.value)
                        )
                        .cornerRadius(5)
                        .foregroundStyle(metricTint.gradient)
                    }
                    .chartYScale(domain: minY...maxY)
                    .chartXAxis {
                        if range == .month {
                            AxisMarks(values: .stride(by: 5))
                        } else {
                            AxisMarks()
                        }
                    }
                    .frame(height: 185)
                }
            }
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    private var metricTitle: String {
        switch metric {
        case .heartRate: return "Heart Rate (bpm)"
        case .spo2: return "Blood Oxygen (%)"
        case .hrv: return "Heart Rate Variability (ms)"
        case .stress: return "Stress Score"
        }
    }

    private var metricTint: Color {
        switch metric {
        case .heartRate: return QoreColors.heart
        case .spo2: return QoreColors.spo2
        case .hrv: return QoreColors.hrv
        case .stress: return QoreColors.stress
        }
    }

    private func statTile(_ title: String, value: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.subheadline.weight(.bold).monospacedDigit()).foregroundStyle(tint)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 12, cornerRadius: 16)
    }
}
