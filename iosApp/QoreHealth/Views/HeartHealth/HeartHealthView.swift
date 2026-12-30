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
                VStack(spacing: 14) {
                    HStack(alignment: .center) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(heroValue)
                                .font(.system(size: 38, weight: .bold, design: .rounded))
                                .monospacedDigit()
                        }
                        Spacer()
                        if let pill = activeRangePill {
                            MetricPillBadge(text: pill, color: metricTint)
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
                liveCheckCard
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: metricTint))
        .navigationTitle("Heart Health")
        .navigationBarTitleDisplayMode(.large)
    }

    private var liveCheckCard: some View {
        let status = ble.liveSensorStatus
        let hrActive = status.activeType == .heartRate
        let spo2Active = status.activeType == .spo2
        let isConnected = ble.connectionState == .connected

        return VStack(alignment: .leading, spacing: 14) {
            HStack(spacing: 10) {
                QoreIconBadge(systemImage: "waveform.path.ecg", tint: QoreColors.heart, size: 32, iconSize: 14, cornerRadius: 9)
                Text("Live Check")
                    .font(.headline)
                Spacer()
                if status.activeType != nil {
                    MetricPillBadge(text: "Hold still", color: hrActive ? QoreColors.heart : QoreColors.spo2)
                } else if !isConnected {
                    Text("Connect band")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }

            HStack(spacing: 10) {
                liveResultTile(
                    title: "Heart Rate",
                    symbol: "heart.fill",
                    tint: QoreColors.heart,
                    value: status.lastHrBpm.map { "\($0)" },
                    unit: "bpm",
                    epochMs: status.lastHrEpochMs,
                    isMeasuring: hrActive
                )

                liveResultTile(
                    title: "Oxygen",
                    symbol: "drop.fill",
                    tint: QoreColors.spo2,
                    value: status.lastSpo2Percent.map { "\($0)" },
                    unit: "%",
                    epochMs: status.lastSpo2EpochMs,
                    isMeasuring: spo2Active
                )
            }

            HStack(spacing: 10) {
                Button {
                    if hrActive { ble.stopLiveCheck() }
                    else { ble.startLiveCheck(.heartRate) }
                    Haptics.light()
                } label: {
                    Label(hrActive ? "Stop" : "Measure HR", systemImage: hrActive ? "stop.fill" : "heart.fill")
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                        .minimumScaleFactor(0.85)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 3)
                }
                .buttonStyle(.borderedProminent)
                .tint(QoreColors.heart)
                .disabled(!isConnected)

                Button {
                    if spo2Active { ble.stopLiveCheck() }
                    else { ble.startLiveCheck(.spo2) }
                    Haptics.light()
                } label: {
                    Label(spo2Active ? "Stop" : "Measure SpO₂", systemImage: spo2Active ? "stop.fill" : "drop.fill")
                        .font(.subheadline.weight(.semibold))
                        .lineLimit(1)
                        .minimumScaleFactor(0.85)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 3)
                }
                .buttonStyle(.borderedProminent)
                .tint(Color(red: 0.00, green: 0.50, blue: 0.56))
                .disabled(!isConnected)
            }
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    private func liveResultTile(
        title: String,
        symbol: String,
        tint: Color,
        value: String?,
        unit: String,
        epochMs: Int64?,
        isMeasuring: Bool
    ) -> some View {
        let shape = RoundedRectangle(cornerRadius: 16, style: .continuous)
        let hasValue = value != nil

        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 5) {
                Image(systemName: symbol)
                    .font(.caption.weight(.bold))
                    .foregroundStyle(tint)
                Text(title)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                Spacer(minLength: 2)
                if isMeasuring {
                    ProgressView()
                        .controlSize(.mini)
                        .tint(tint)
                }
            }

            if let value {
                HStack(alignment: .firstTextBaseline, spacing: unit == "%" ? 1 : 3) {
                    Text(value)
                        .font(.system(size: 36, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(tint)
                        .contentTransition(.numericText())
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                    Text(unit)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(tint.opacity(0.85))
                }
            } else {
                Text(isMeasuring ? "…" : "—")
                    .font(.system(size: 36, weight: .bold, design: .rounded))
                    .foregroundStyle(isMeasuring ? tint : Color.secondary.opacity(0.5))
            }

            Text(epochMs.map { DateUtils.relativeTime(epochMs: $0) } ?? (isMeasuring ? "Measuring…" : "No reading"))
                .font(.caption2.weight(.medium))
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, minHeight: 108, alignment: .leading)
        .padding(12)
        .background(shape.fill(QoreColors.elevatedBackground))
        .overlay(
            shape.strokeBorder(
                isMeasuring ? tint : (hasValue ? tint.opacity(0.45) : QoreColors.cardStroke),
                lineWidth: isMeasuring ? 1.5 : (hasValue ? 1.0 : 0.75)
            )
        )
    }

    private var activeRangePill: String? {
        let summaries = vitalsWindow.compactMap(\.summary)
        switch metric {
        case .heartRate:
            if range == .day {
                let bpms = store.todayHeartRateSamples.map(\.bpm)
                if let lo = bpms.min(), let hi = bpms.max(), lo != hi {
                    return "\(lo)–\(hi) bpm"
                }
            }
            let stats = HealthMath.vitalsRangeStats(summaries)
            if let lo = stats.min, let hi = stats.max, lo != hi {
                return "\(lo)–\(hi) bpm"
            }
            return nil
        case .spo2:
            let vals = summaries.compactMap(\.spo2Percent)
            if let lo = vals.min(), let hi = vals.max(), lo != hi {
                return "\(lo)–\(hi)%"
            }
            return nil
        case .hrv:
            let vals = summaries.compactMap(\.hrvMs)
            if let lo = vals.min(), let hi = vals.max(), lo != hi {
                return "\(lo)–\(hi) ms"
            }
            return nil
        case .stress:
            let vals = summaries.compactMap(\.stressScore)
            if let lo = vals.min(), let hi = vals.max(), lo != hi {
                return "\(lo)–\(hi)"
            }
            return nil
        }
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
        let activeZones = HeartRateZone.allCases.compactMap { z -> (HeartRateZone, Int)? in
            let count = samples.filter { HealthMath.heartRateZoneFor(bpm: $0.bpm, maxHrBpm: maxHr) == z }.count
            return count > 0 ? (z, count) : nil
        }
        let colors: [HeartRateZone: Color] = [.warmUp: Color.secondary.opacity(0.45), .easy: .blue, .aerobic: .green, .threshold: .orange, .peak: .pink]

        return VStack(alignment: .leading, spacing: 10) {
            Text("Zones")
                .font(.headline)
            GeometryReader { geo in
                let gapTotal = CGFloat(max(0, activeZones.count - 1)) * 2.0
                let availW = max(1, geo.size.width - gapTotal)
                HStack(spacing: 2) {
                    ForEach(activeZones, id: \.0.rawValue) { z, count in
                        let w = availW * (Double(count) / Double(total))
                        RoundedRectangle(cornerRadius: 4)
                            .fill(colors[z] ?? .gray)
                            .frame(width: max(3, w))
                    }
                }
                .clipShape(Capsule())
            }
            .frame(height: 12)
            HStack(spacing: 8) {
                ForEach(activeZones, id: \.0.rawValue) { z, count in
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
                    if samples.count >= 2 {
                        AreaMark(
                            x: .value("Time", dt),
                            yStart: .value("Base", minY),
                            yEnd: .value("BPM", s.bpm)
                        )
                        .interpolationMethod(.catmullRom)
                        .foregroundStyle(QoreColors.heart.opacity(0.12))
                        LineMark(
                            x: .value("Time", dt),
                            y: .value("BPM", s.bpm)
                        )
                        .foregroundStyle(QoreColors.heart)
                        .lineStyle(StrokeStyle(lineWidth: 2.5, lineCap: .round))
                        .interpolationMethod(.catmullRom)
                    } else {
                        PointMark(
                            x: .value("Time", dt),
                            y: .value("BPM", s.bpm)
                        )
                        .foregroundStyle(QoreColors.heart)
                        .symbolSize(80)
                    }
                }
                .chartYScale(domain: minY...maxY)
                .chartPlotStyle { plot in plot.clipped() }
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
                let minY: Int = metric == .spo2 ? max(70, min(92, (values.min() ?? 95) - 2)) : 0
                let maxY: Int = metric == .spo2 ? 100 : max(10, (values.max() ?? 100) + max(4, (values.max() ?? 100) / 10))
                let barWidth: MarkDimension = points.count == 1 ? .fixed(34) : (points.count <= 3 ? .fixed(24) : .automatic)
                Chart(points, id: \.label) { pt in
                    let clampedVal = min(maxY, max(minY, pt.value))
                    BarMark(
                        x: .value("Day", pt.label),
                        yStart: .value("Base", minY),
                        yEnd: .value(metric.rawValue, clampedVal),
                        width: barWidth
                    )
                    .cornerRadius(6)
                    .foregroundStyle(metricTint)
                }
                .chartYScale(domain: minY...maxY)
                .chartXAxis {
                    if range == .month { AxisMarks(values: .stride(by: 5)) }
                    else { AxisMarks() }
                }
                .chartPlotStyle { plot in plot.clipped() }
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
