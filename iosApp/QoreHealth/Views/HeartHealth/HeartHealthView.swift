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
        case heartRate = "Heart"
        case spo2 = "Oxygen"
        case hrv = "Variability"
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

                // Hero Vitals Summary Card
                let stats = HealthMath.vitalsRangeStats(vitalsWindow.compactMap(\.summary))
                VStack(spacing: 14) {
                    HStack(alignment: .center) {
                        VStack(alignment: .leading, spacing: 4) {
                            HStack(spacing: 6) {
                                QoreIconBadge(systemImage: metricSymbol, tint: metricTint, size: 28, iconSize: 13, cornerRadius: 8)
                                Text(metricTitle.uppercased())
                                    .font(.caption2.weight(.bold))
                                    .tracking(0.6)
                                    .foregroundStyle(.secondary)
                            }
                            Text(heroValue)
                                .font(.system(size: 38, weight: .bold, design: .rounded))
                                .monospacedDigit()
                        }
                        Spacer()
                        if let lo = stats.min, let hi = stats.max {
                            MetricPillBadge(text: "\(lo)–\(hi)", color: metricTint)
                        }
                    }

                    chartBody
                        .frame(height: 190)
                }
                .qoreHeroCard(tint: metricTint, padding: 18, cornerRadius: 24)

                // 3-Column Vitals Strip
                VitalsTripleStrip(
                    spo2Text: store.todayVitals?.spo2Percent.map { "\($0)%" } ?? "—",
                    hrvText: store.todayVitals?.hrvMs.map { "\($0) ms" } ?? "—",
                    stressText: store.todayVitals?.stressScore.map { "\($0)" } ?? "—",
                    onTapSpo2: { metric = .spo2; Haptics.selection() },
                    onTapHrv: { metric = .hrv; Haptics.selection() },
                    onTapStress: { metric = .stress; Haptics.selection() }
                )

                // Zone Distribution Bar (for Heart Rate)
                if metric == .heartRate, !store.todayHeartRateSamples.isEmpty {
                    zoneCard
                }

                // Live Spot Check Card
                VStack(alignment: .leading, spacing: 12) {
                    HStack {
                        QoreIconBadge(systemImage: "waveform.path.ecg", tint: QoreColors.heart, size: 32, iconSize: 14, cornerRadius: 9)
                        VStack(alignment: .leading, spacing: 1) {
                            Text("Live Check")
                                .font(.headline)
                            Text(ble.liveSensorStatus.statusMessage ?? (ble.connectionState == .connected ? "Hold still for ~25 seconds" : "Connect your band to measure"))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                        if ble.liveSensorStatus.activeType != nil {
                            ProgressView().controlSize(.small)
                        }
                    }

                    HStack(spacing: 10) {
                        Button {
                            if ble.liveSensorStatus.activeType == .heartRate { ble.stopLiveCheck() }
                            else { ble.startLiveCheck(.heartRate) }
                        } label: {
                            Label(ble.liveSensorStatus.activeType == .heartRate ? "Stop" : "Heart Rate", systemImage: "heart.fill")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .tint(QoreColors.heart)
                        .disabled(ble.connectionState != .connected)

                        Button {
                            if ble.liveSensorStatus.activeType == .spo2 { ble.stopLiveCheck() }
                            else { ble.startLiveCheck(.spo2) }
                        } label: {
                            Label(ble.liveSensorStatus.activeType == .spo2 ? "Stop" : "Oxygen", systemImage: "drop.fill")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.bordered)
                        .tint(QoreColors.spo2)
                        .disabled(ble.connectionState != .connected)
                    }
                }
                .qoreCard(padding: 16, cornerRadius: 22)
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: metricTint))
        .navigationTitle("Heart Health")
        .navigationBarTitleDisplayMode(.large)
    }

    private var heroValue: String {
        switch metric {
        case .heartRate:
            let bpm = store.todayHeartRateSamples.last?.bpm ?? store.todayVitals?.restingHeartRateBpm
            return bpm.map { "\($0) bpm" } ?? "—"
        case .spo2: return store.todayVitals?.spo2Percent.map { "\($0)%" } ?? "—"
        case .hrv: return store.todayVitals?.hrvMs.map { "\($0) ms" } ?? "—"
        case .stress: return store.todayVitals?.stressScore.map { "\($0)" } ?? "—"
        }
    }

    private var zoneCard: some View {
        let maxHr = HealthMath.estimateMaxHeartRate(ageYears: store.state.calcAge)
        let samples = store.todayHeartRateSamples
        let total = max(1, samples.count)
        let zoneCounts = HeartRateZone.allCases.map { z in
            (z, samples.filter { HealthMath.heartRateZoneFor(bpm: $0.bpm, maxHrBpm: maxHr) == z }.count)
        }
        let colors: [HeartRateZone: Color] = [.warmUp: Color.secondary.opacity(0.45), .easy: .blue, .aerobic: .green, .threshold: .orange, .peak: .pink]

        return VStack(alignment: .leading, spacing: 10) {
            Text("Today's Intensity")
                .font(.headline)
            GeometryReader { geo in
                HStack(spacing: 2) {
                    ForEach(zoneCounts, id: \.0.rawValue) { z, count in
                        if count > 0 {
                            RoundedRectangle(cornerRadius: 4)
                                .fill(colors[z] ?? .gray)
                                .frame(width: max(6, geo.size.width * (Double(count) / Double(total))))
                        }
                    }
                }
            }
            .frame(height: 12)
            HStack(spacing: 8) {
                ForEach(zoneCounts.filter { $0.1 > 0 }, id: \.0.rawValue) { z, count in
                    HStack(spacing: 4) {
                        Circle().fill(colors[z] ?? .gray).frame(width: 6, height: 6)
                        Text("\(z.label) \(Int((Double(count) / Double(total) * 100).rounded()))%")
                            .font(.caption2.monospacedDigit())
                            .foregroundStyle(.secondary)
                    }
                }
            }
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    @ViewBuilder
    private var chartBody: some View {
        if metric == .heartRate && range == .day {
            let samples = store.todayHeartRateSamples
            if samples.isEmpty {
                Text("No heart rate samples logged today.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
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
                    .foregroundStyle(LinearGradient(colors: [QoreColors.heart.opacity(0.32), .clear], startPoint: .top, endPoint: .bottom))
                    LineMark(
                        x: .value("Time", dt),
                        y: .value("BPM", s.bpm)
                    )
                    .foregroundStyle(QoreColors.heart)
                    .lineStyle(StrokeStyle(lineWidth: 2.5, lineCap: .round))
                    .interpolationMethod(.catmullRom)
                }
                .chartYScale(domain: minY...maxY)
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
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                let values = points.map(\.value)
                let minY: Int = metric == .spo2 ? max(80, (values.min() ?? 95) - 2) : 0
                let maxY: Int = metric == .spo2 ? 100 : max(10, (values.max() ?? 100) + max(4, (values.max() ?? 100) / 10))
                Chart(points, id: \.label) { pt in
                    BarMark(
                        x: .value("Day", pt.label),
                        y: .value(metric.rawValue, pt.value)
                    )
                    .cornerRadius(6)
                    .foregroundStyle(LinearGradient(colors: [metricTint.opacity(0.95), metricTint.opacity(0.55)], startPoint: .top, endPoint: .bottom))
                }
                .chartYScale(domain: minY...maxY)
                .chartXAxis {
                    if range == .month { AxisMarks(values: .stride(by: 5)) }
                    else { AxisMarks() }
                }
            }
        }
    }

    private var metricTitle: String {
        switch metric {
        case .heartRate: return "Heart Rate"
        case .spo2: return "Blood Oxygen"
        case .hrv: return "Variability"
        case .stress: return "Stress"
        }
    }

    private var metricSymbol: String {
        switch metric {
        case .heartRate: return "heart.fill"
        case .spo2: return "drop.fill"
        case .hrv: return "waveform.path.ecg"
        case .stress: return "brain.head.profile"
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
}
