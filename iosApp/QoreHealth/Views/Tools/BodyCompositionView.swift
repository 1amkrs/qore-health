import Charts
import SwiftUI

struct BodyCompositionView: View {
    @Environment(QoreStore.self) private var store
    @Environment(SmartScaleManager.self) private var scale

    @State private var showManualWeighIn = false
    @State private var showTargetWeightSheet = false
    @State private var selectedMetric: CompMetricDetail?

    private var weightHistory: [BodyMeasureEntry] {
        store.state.bodyMeasures
            .filter { $0.key == .weight }
            .sorted { $0.dateEpochMs < $1.dateEpochMs }
    }

    var body: some View {
        let report = store.latestBodyCompositionReport()

        ScrollView {
            LazyVStack(spacing: 16) {
                scaleStatusCard

                if !scale.discoveredScales.isEmpty && scale.status != .connected {
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Nearby Scales")
                            .sectionHeaderStyle()
                            .padding(.horizontal, 4)
                        ForEach(scale.discoveredScales) { item in
                            Button {
                                scale.connect(to: item)
                                Haptics.selection()
                            } label: {
                                HStack {
                                    Image(systemName: "scalemass.fill")
                                        .foregroundStyle(QoreColors.strength)
                                    VStack(alignment: .leading, spacing: 1) {
                                        Text(item.name ?? "Smart Scale")
                                            .font(.subheadline.weight(.semibold))
                                            .foregroundStyle(.primary)
                                        Text(rssiLabel(item.rssi))
                                            .font(.caption)
                                            .foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    Text("Connect")
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(QoreColors.strength)
                                }
                                .qoreCard(padding: 12, cornerRadius: 14)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                }

                if let report {
                    heroCard(report)
                    targetCard(report)
                    if weightHistory.count >= 2 {
                        trendChartCard
                    }
                    compositionGrid(report)
                    tipsSection(report)
                } else {
                    EmptyStateCard(
                        systemImage: "scalemass.fill",
                        title: "No Weight Yet",
                        message: "Step on your smart scale or add a weight.",
                        actionTitle: "Add Weight"
                    ) {
                        showManualWeighIn = true
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 108)
        }
        .background(QoreCanvasBackground(tint: QoreColors.strength))
        .navigationTitle("Body Composition")
        .navigationBarTitleDisplayMode(.large)
        .onAppear {
            scale.configureAutoListen(enabled: true)
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    showManualWeighIn = true
                } label: {
                    Image(systemName: "plus")
                }
                .accessibilityLabel("Log weigh-in")
            }
        }
        .sheet(isPresented: $showManualWeighIn) {
            ManualWeighInSheet()
                .presentationDetents([.medium])
        }
        .sheet(isPresented: $showTargetWeightSheet) {
            TargetWeightSheet()
                .presentationDetents([.medium])
        }
        .sheet(item: $selectedMetric) { item in
            metricDetailSheet(item)
                .presentationDetents([.medium])
        }
    }

    private var scaleStatusCard: some View {
        HStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(scale.status == .connected ? QoreColors.lime : Color(.tertiarySystemFill))
                    .frame(width: 42, height: 42)
                Image(systemName: "scalemass.fill")
                    .foregroundStyle(scale.status == .connected ? QoreColors.onLime : QoreColors.strength)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(store.state.pairedScaleName ?? "Smart Scale")
                    .font(.subheadline.weight(.semibold))
                Text(
                    !scale.isBluetoothPoweredOn
                        ? "Bluetooth off"
                        : (scale.statusMessage ?? (scale.status == .connected ? "Connected" : "Ready"))
                )
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
            Spacer()
            Button {
                if scale.status == .scanning || scale.status == .connecting {
                    scale.stopWeighIn()
                } else {
                    scale.startScanAndWeighIn()
                }
                Haptics.light()
            } label: {
                Text(scale.status == .scanning || scale.status == .connecting ? "Stop" : "Weigh In")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(QoreColors.onLime)
            }
            .buttonStyle(.borderedProminent)
            .tint(QoreColors.lime)
            .controlSize(.small)
            .disabled(!scale.isBluetoothPoweredOn && scale.status != .scanning && scale.status != .connecting)
        }
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private func heroCard(_ r: BodyCompositionReport) -> some View {
        HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 6) {
                Text(r.isImpedanceDerived ? "Body Scan" : (r.isDirectBodyFatInput ? "Measured" : "Estimate"))
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(QoreColors.strength)
                HStack(alignment: .firstTextBaseline, spacing: 4) {
                    Text(String(format: "%.1f", GymMath.kgToDisplay(r.weightKg, unit: store.state.weightUnit)))
                        .font(.system(size: 40, weight: .bold, design: .rounded))
                        .monospacedDigit()
                    Text(store.state.weightUnit.label)
                        .font(.headline)
                        .foregroundStyle(.secondary)
                }
                HStack(spacing: 12) {
                    Label(String(format: "%.1f%% fat", r.bodyFatPercent), systemImage: "drop.fill")
                    Label("Body Age \(r.bodyAge)", systemImage: "person.fill")
                }
                .font(.caption)
                .foregroundStyle(.secondary)
            }
            Spacer()
            ScoreArcGauge(score: r.bodyScore, subtitle: r.bodyScoreLabel, tint: QoreColors.strength, size: 92, lineWidth: 7.5)
        }
        .qoreHeroCard(tint: QoreColors.strength, padding: 18, cornerRadius: 24)
    }

    private func targetCard(_ r: BodyCompositionReport) -> some View {
        let delta = GymMath.kgToDisplay(r.weightControlKg, unit: store.state.weightUnit)
        let targetDisplay = GymMath.kgToDisplay(r.recommendedTargetWeightKg, unit: store.state.weightUnit)
        let unitLabel = store.state.weightUnit.label
        return HStack {
            VStack(alignment: .leading, spacing: 3) {
                Text("Target")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
                HStack(spacing: 8) {
                    Text(
                        abs(delta) < 0.05
                            ? String(format: "%.1f %@", targetDisplay, unitLabel)
                            : String(format: "%.1f %@ (%+.1f %@)", targetDisplay, unitLabel, delta, unitLabel)
                    )
                    .font(.headline.monospacedDigit())
                    if abs(delta) < 0.05 {
                        MetricPillBadge(text: "At goal", color: QoreColors.steps)
                    }
                }
            }
            Spacer()
            Button("Edit") {
                showTargetWeightSheet = true
            }
            .buttonStyle(.bordered)
            .controlSize(.small)
        }
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private var trendChartCard: some View {
        let recent = Array(weightHistory.suffix(20))
        let displayValues = recent.map { GymMath.kgToDisplay($0.value, unit: store.state.weightUnit) }
        let minY = max(0, (displayValues.min() ?? 50) - 1.5)
        let maxY = (displayValues.max() ?? 80) + 1.5
        return VStack(alignment: .leading, spacing: 10) {
            Text("Weight Trend")
                .font(.headline)
            Chart(recent) { entry in
                let val = GymMath.kgToDisplay(entry.value, unit: store.state.weightUnit)
                let date = DateUtils.date(fromEpochMs: entry.dateEpochMs)
                AreaMark(
                    x: .value("Date", date),
                    yStart: .value("Base", minY),
                    yEnd: .value("Weight", val)
                )
                .interpolationMethod(.catmullRom)
                .foregroundStyle(QoreColors.strength.opacity(0.12))
                LineMark(
                    x: .value("Date", date),
                    y: .value("Weight", val)
                )
                .interpolationMethod(.catmullRom)
                .foregroundStyle(QoreColors.strength)
                .symbol(Circle())
            }
            .chartYScale(domain: minY...maxY)
            .chartXScale(range: .plotDimension(padding: 10))
            .chartPlotStyle { plot in plot.clipped() }
            .frame(height: 160)
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    private func compositionGrid(_ r: BodyCompositionReport) -> some View {
        let u = store.state.weightUnit
        func fmtMass(_ kg: Double, decimals: Int = 1) -> String {
            String(format: "%.\(decimals)f %@", GymMath.kgToDisplay(kg, unit: u), u.label)
        }
        let items: [CompMetricDetail] = [
            CompMetricDetail(title: "Body Fat", value: String(format: "%.1f%%", r.bodyFatPercent), subtitle: "\(fmtMass(r.fatMassKg))", rating: r.bodyFatRating, symbol: "drop.fill", tint: r.bodyFatRating == .high ? QoreColors.energy : QoreColors.steps, progress: r.bodyFatPercent / 40.0, note: "Estimated from your smart scale and body profile."),
            CompMetricDetail(title: "Muscle", value: fmtMass(r.muscleMassKg), subtitle: String(format: "%.1f%% of weight", r.muscleRatePercent), rating: r.muscleMassRating, symbol: "dumbbell.fill", tint: QoreColors.strength, progress: r.muscleRatePercent / 90.0, note: "Lean tissue supporting strength and movement."),
            CompMetricDetail(title: "Belly Fat", value: String(format: "%.1f", r.visceralFat), subtitle: r.visceralFat <= 9 ? "Healthy range" : "Prioritize walks & sleep", rating: r.visceralFatRating, symbol: "figure.core.training", tint: r.visceralFat <= 9 ? QoreColors.steps : QoreColors.heart, progress: r.visceralFat / 20.0, note: "Estimated abdominal fat score. Under 9 is healthy."),
            CompMetricDetail(title: "Water", value: String(format: "%.1f%%", r.bodyWaterPercent), subtitle: "\(fmtMass(r.waterWeightKg))", rating: r.bodyWaterRating, symbol: "water.waves", tint: QoreColors.distance, progress: r.bodyWaterPercent / 75.0, note: "Estimated hydration level."),
            CompMetricDetail(title: "Lean Mass", value: String(format: "%.1f%%", r.skeletalMusclePercent), subtitle: fmtMass(r.skeletalMuscleMassKg), rating: r.skeletalMuscleRating, symbol: "figure.strengthtraining.traditional", tint: QoreColors.steps, progress: r.skeletalMusclePercent / 65.0, note: "Muscle powering everyday movement."),
            CompMetricDetail(title: "Bone", value: fmtMass(r.boneMassKg, decimals: 2), subtitle: r.boneMassRating.label, rating: r.boneMassRating, symbol: "figure.stand", tint: .secondary, progress: r.boneMassKg / 5.0, note: "Estimated bone mineral mass."),
            CompMetricDetail(title: "Protein", value: String(format: "%.1f%%", r.proteinPercent), subtitle: fmtMass(r.proteinMassKg), rating: r.proteinRating, symbol: "leaf.fill", tint: .teal, progress: r.proteinPercent / 25.0, note: "Estimated structural protein."),
            CompMetricDetail(title: "Resting Burn", value: "\(r.bmrKcal) kcal", subtitle: "Per day", rating: r.bmrRating, symbol: "flame.fill", tint: QoreColors.energy, progress: Double(r.bmrKcal) / 2400.0, note: "Calories your body burns at rest each day.")
        ]

        return LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
            ForEach(items) { item in
                Button {
                    selectedMetric = item
                    Haptics.selection()
                } label: {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack {
                            Image(systemName: item.symbol)
                                .foregroundStyle(item.tint)
                                .font(.subheadline)
                            Spacer()
                            Text(item.rating.label)
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(ratingColor(item.rating))
                        }
                        Text(item.value)
                            .font(.title3.bold().monospacedDigit())
                            .foregroundStyle(.primary)
                        Text(item.title)
                            .font(.caption.weight(.medium))
                            .foregroundStyle(.secondary)
                        ProgressView(value: min(1.0, max(0.05, item.progress)))
                            .tint(item.tint)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .qoreCard(padding: 14, cornerRadius: 20, tint: item.tint)
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func tipsSection(_ r: BodyCompositionReport) -> some View {
        let tips = BodyCompositionMath.buildImprovementTips(r)
        return VStack(alignment: .leading, spacing: 10) {
            Text("Tips")
                .sectionHeaderStyle()
                .padding(.horizontal, 4)
            ForEach(tips) { tip in
                let tint: Color = tip.tone == .good ? .green : (tip.tone == .focus ? QoreColors.energy : QoreColors.strength)
                HStack(alignment: .top, spacing: 10) {
                    Image(systemName: tip.tone == .good ? "checkmark.circle.fill" : "lightbulb.fill")
                        .foregroundStyle(tint)
                        .font(.title3)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(tip.title).font(.subheadline.weight(.semibold))
                        Text(tip.message).font(.footnote).foregroundStyle(.secondary)
                    }
                    Spacer()
                }
                .qoreCard(padding: 14, cornerRadius: 16)
            }
        }
    }

    private func metricDetailSheet(_ item: CompMetricDetail) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack {
                Image(systemName: item.symbol).font(.title).foregroundStyle(item.tint)
                VStack(alignment: .leading) {
                    Text(item.title).font(.title2.bold())
                    Text(item.subtitle).font(.subheadline).foregroundStyle(.secondary)
                }
                Spacer()
                MetricPillBadge(text: item.rating.label, color: ratingColor(item.rating))
            }
            Text(item.value)
                .font(.system(size: 44, weight: .bold, design: .rounded))
                .monospacedDigit()
            ProgressView(value: min(1.0, max(0.05, item.progress)))
                .tint(item.tint)
            Text(item.note)
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Spacer()
        }
        .padding(24)
    }

    private func ratingColor(_ r: CompositionRating) -> Color {
        switch r {
        case .optimal, .excellent: return .green
        case .standard: return .blue
        case .low: return .orange
        case .high: return .red
        }
    }

    private func rssiLabel(_ rssi: Int) -> String {
        if rssi >= -62 { return "Strong signal" }
        if rssi >= -78 { return "Good signal" }
        return "Weak signal"
    }
}

private struct CompMetricDetail: Identifiable {
    let id = UUID()
    let title: String
    let value: String
    let subtitle: String
    let rating: CompositionRating
    let symbol: String
    let tint: Color
    let progress: Double
    let note: String
}

private struct ManualWeighInSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var weightText = ""
    @State private var heightText = "175"
    @State private var ageText = "26"
    @State private var isMale = true

    var body: some View {
        let unit = store.state.weightUnit
        let parsedDisplay = Double(weightText.replacingOccurrences(of: ",", with: "."))
        let parsedKg = parsedDisplay.map { GymMath.displayToKg($0, unit: unit) }
        let isValidWeight = parsedKg.map { (20...300).contains($0) } ?? false

        NavigationStack {
            Form {
                Section("Weigh-In") {
                    LabeledContent("Weight (\(unit.label))") {
                        TextField("0.0", text: $weightText)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.trailing)
                            .monospacedDigit()
                    }
                }
                Section("Profile") {
                    LabeledContent("Height (cm)") {
                        TextField("175", text: $heightText)
                            .keyboardType(.numberPad)
                            .multilineTextAlignment(.trailing)
                            .monospacedDigit()
                    }
                    LabeledContent("Age") {
                        TextField("26", text: $ageText)
                            .keyboardType(.numberPad)
                            .multilineTextAlignment(.trailing)
                            .monospacedDigit()
                    }
                    Picker("Sex", selection: $isMale) {
                        Text("Male").tag(true)
                        Text("Female").tag(false)
                    }
                    .pickerStyle(.segmented)
                }
            }
            .qoreNumericDoneToolbar()
            .navigationTitle("Log Weigh-in")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        if let wKg = parsedKg, (20...300).contains(wKg) {
                            if let h = Int(heightText), (100...240).contains(h) { store.state.calcHeightCm = h }
                            if let a = Int(ageText), (10...100).contains(a) { store.state.calcAge = a }
                            store.state.calcIsMale = isMale
                            store.state.bodyMeasures.insert(
                                BodyMeasureEntry(id: "bm-\(DateUtils.nowEpochMs())", dateEpochMs: DateUtils.nowEpochMs(), key: .weight, value: wKg, note: "Logged via Body Composition"),
                                at: 0
                            )
                            store.save()
                            Haptics.success()
                            dismiss()
                        }
                    }
                    .disabled(!isValidWeight)
                }
            }
            .onAppear {
                if let latest = store.latestWeightEntry {
                    weightText = String(format: "%.1f", GymMath.kgToDisplay(latest.value, unit: unit))
                }
                heightText = "\(store.state.calcHeightCm)"
                ageText = "\(store.state.calcAge)"
                isMale = store.state.calcIsMale
            }
        }
    }
}

private struct TargetWeightSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var targetText = ""

    var body: some View {
        let unit = store.state.weightUnit
        let parsedDisplay = Double(targetText.replacingOccurrences(of: ",", with: "."))
        let parsedKg = parsedDisplay.map { GymMath.displayToKg($0, unit: unit) }
        let isValidTarget = parsedKg.map { (25...250).contains($0) } ?? false

        NavigationStack {
            Form {
                Section("Custom Target Weight") {
                    LabeledContent("Target (\(unit.label))") {
                        TextField("0.0", text: $targetText)
                            .keyboardType(.decimalPad)
                            .multilineTextAlignment(.trailing)
                            .monospacedDigit()
                    }
                    Button("Use Automatic Suggestion") {
                        store.state.targetWeightKg = nil
                        store.save()
                        dismiss()
                    }
                    .foregroundStyle(QoreColors.strength)
                }
            }
            .qoreNumericDoneToolbar()
            .navigationTitle("Target Weight")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        if let tKg = parsedKg, (25...250).contains(tKg) {
                            store.state.targetWeightKg = tKg
                            store.save()
                            Haptics.success()
                            dismiss()
                        }
                    }
                    .disabled(!isValidTarget)
                }
            }
            .onAppear {
                if let t = store.state.targetWeightKg ?? store.latestBodyCompositionReport()?.recommendedTargetWeightKg {
                    targetText = String(format: "%.1f", GymMath.kgToDisplay(t, unit: unit))
                }
            }
        }
    }
}
