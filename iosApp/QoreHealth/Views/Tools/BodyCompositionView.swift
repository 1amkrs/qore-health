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
                                        Text("Signal \(item.rssi) dBm")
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
                        title: "No Weigh-in Yet",
                        message: "Step on a compatible Bluetooth smart scale (Dr Trust SSW526 or SIG 0x181D) or log your weight manually to unlock Segal (1988) body composition analysis.",
                        actionTitle: "Log Weight"
                    ) {
                        showManualWeighIn = true
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 108)
        }
        .background(QoreColors.groupedBackground)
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
                    Image(systemName: "plus.circle.fill")
                }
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
                Text(scale.statusMessage ?? (scale.status == .connected ? "Connected · step barefoot" : "Ready for auto weigh-in"))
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
        }
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private func heroCard(_ r: BodyCompositionReport) -> some View {
        HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 6) {
                Text(r.isImpedanceDerived ? "BIA · \(r.impedanceOhm ?? 0) Ω" : (r.isDirectBodyFatInput ? "Direct BF%" : "BMI Estimate"))
                    .font(.caption.weight(.bold))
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
                    Label("Age \(r.bodyAge)", systemImage: "person.fill")
                }
                .font(.caption)
                .foregroundStyle(.secondary)
            }
            Spacer()
            ZStack {
                ProgressRingView(progress: Double(r.bodyScore) / 100.0, lineWidth: 10, color: QoreColors.strength)
                    .frame(width: 84, height: 84)
                VStack(spacing: 0) {
                    Text("\(r.bodyScore)")
                        .font(.title2.bold().monospacedDigit())
                    Text(r.bodyScoreLabel)
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
            }
        }
        .qoreCard(padding: 18, cornerRadius: 20)
    }

    private func targetCard(_ r: BodyCompositionReport) -> some View {
        let delta = GymMath.kgToDisplay(r.weightControlKg, unit: store.state.weightUnit)
        let targetDisplay = GymMath.kgToDisplay(r.recommendedTargetWeightKg, unit: store.state.weightUnit)
        let unitLabel = store.state.weightUnit.label
        return HStack {
            VStack(alignment: .leading, spacing: 3) {
                Text(r.isCustomTargetWeight ? "Target Weight" : "Suggested Target")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
                Text(String(format: "%.1f %@  (%+.1f %@)", targetDisplay, unitLabel, delta, unitLabel))
                    .font(.headline.monospacedDigit())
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
                .foregroundStyle(
                    LinearGradient(colors: [QoreColors.strength.opacity(0.28), .clear], startPoint: .top, endPoint: .bottom)
                )
                LineMark(
                    x: .value("Date", date),
                    y: .value("Weight", val)
                )
                .interpolationMethod(.catmullRom)
                .foregroundStyle(QoreColors.strength)
                .symbol(Circle())
            }
            .chartYScale(domain: minY...maxY)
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
            CompMetricDetail(title: "Body Fat", value: String(format: "%.1f%%", r.bodyFatPercent), subtitle: "\(fmtMass(r.fatMassKg)) mass", rating: r.bodyFatRating, symbol: "drop.fill", tint: QoreColors.energy, progress: r.bodyFatPercent / 40.0, note: "Segal et al. (1988) BIA model when impedance is available, Deurenberg BMI fallback otherwise."),
            CompMetricDetail(title: "Muscle Mass", value: fmtMass(r.muscleMassKg), subtitle: String(format: "%.1f%% of weight", r.muscleRatePercent), rating: r.muscleMassRating, symbol: "dumbbell.fill", tint: QoreColors.strength, progress: r.muscleRatePercent / 90.0, note: "Lean tissue excluding estimated bone mineral content."),
            CompMetricDetail(title: "Visceral Fat", value: String(format: "%.1f", r.visceralFat), subtitle: r.visceralFat <= 9 ? "Healthy core range" : "Focus on walks & sleep", rating: r.visceralFatRating, symbol: "figure.core.training", tint: QoreColors.heart, progress: r.visceralFat / 20.0, note: "Estimated abdominal fat level (1–30 scale). Values 9 and under are standard."),
            CompMetricDetail(title: "Body Water", value: String(format: "%.1f%%", r.bodyWaterPercent), subtitle: "\(fmtMass(r.waterWeightKg)) water", rating: r.bodyWaterRating, symbol: "water.waves", tint: QoreColors.distance, progress: r.bodyWaterPercent / 75.0, note: "Hydration fraction derived from fat-free mass."),
            CompMetricDetail(title: "Skeletal Muscle", value: String(format: "%.1f%%", r.skeletalMusclePercent), subtitle: fmtMass(r.skeletalMuscleMassKg), rating: r.skeletalMuscleRating, symbol: "figure.strengthtraining.traditional", tint: QoreColors.steps, progress: r.skeletalMusclePercent / 65.0, note: "Voluntary muscle tissue powering strength and movement."),
            CompMetricDetail(title: "Bone Mass", value: fmtMass(r.boneMassKg, decimals: 2), subtitle: r.boneMassRating.label, rating: r.boneMassRating, symbol: "figure.stand", tint: .secondary, progress: r.boneMassKg / 5.0, note: "Estimated bone mineral mass anchored to lean body mass."),
            CompMetricDetail(title: "Protein", value: String(format: "%.1f%%", r.proteinPercent), subtitle: fmtMass(r.proteinMassKg), rating: r.proteinRating, symbol: "leaf.fill", tint: .teal, progress: r.proteinPercent / 25.0, note: "Remaining structural protein within fat-free mass."),
            CompMetricDetail(title: "BMR", value: "\(r.bmrKcal) kcal", subtitle: "Resting burn", rating: r.bmrRating, symbol: "flame.fill", tint: QoreColors.energy, progress: Double(r.bmrKcal) / 2400.0, note: "Mifflin-St Jeor daily resting energy expenditure.")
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
                    .qoreCard(padding: 14, cornerRadius: 18)
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func tipsSection(_ r: BodyCompositionReport) -> some View {
        let tips = BodyCompositionMath.buildImprovementTips(r)
        return VStack(alignment: .leading, spacing: 10) {
            Text("Coaching Tips")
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
    @State private var impedanceText = ""
    @State private var heightText = "175"
    @State private var ageText = "26"
    @State private var isMale = true

    var body: some View {
        NavigationStack {
            Form {
                Section("Weigh-In") {
                    TextField("Weight (kg)", text: $weightText).keyboardType(.decimalPad)
                    TextField("Impedance Ω (optional)", text: $impedanceText).keyboardType(.numberPad)
                }
                Section("Profile") {
                    TextField("Height (cm)", text: $heightText).keyboardType(.numberPad)
                    TextField("Age", text: $ageText).keyboardType(.numberPad)
                    Picker("Sex", selection: $isMale) {
                        Text("Male").tag(true)
                        Text("Female").tag(false)
                    }
                    .pickerStyle(.segmented)
                }
            }
            .navigationTitle("Log Weigh-in")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    let parsedWeight = Double(weightText.replacingOccurrences(of: ",", with: "."))
                    let isValidWeight = parsedWeight.map { (20...300).contains($0) } ?? false
                    Button("Save") {
                        if let w = parsedWeight, (20...300).contains(w) {
                            if let h = Int(heightText), (100...240).contains(h) { store.state.calcHeightCm = h }
                            if let a = Int(ageText), (10...100).contains(a) { store.state.calcAge = a }
                            store.state.calcIsMale = isMale
                            let imp = Int(impedanceText).flatMap { (100...1500).contains($0) ? $0 : nil }
                            let note = imp.map { "Manual · \($0) Ω" } ?? "Logged via Body Composition"
                            store.state.bodyMeasures.insert(
                                BodyMeasureEntry(id: "bm-\(DateUtils.nowEpochMs())", dateEpochMs: DateUtils.nowEpochMs(), key: .weight, value: w, note: note),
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
                if let latest = store.latestWeightEntry { weightText = String(format: "%.1f", latest.value) }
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
        NavigationStack {
            Form {
                Section("Custom Target Weight") {
                    TextField("Target (kg)", text: $targetText).keyboardType(.decimalPad)
                    Button("Use Automatic Suggestion", role: .destructive) {
                        store.state.targetWeightKg = nil
                        store.save()
                        dismiss()
                    }
                }
            }
            .navigationTitle("Target Weight")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    let parsedTarget = Double(targetText.replacingOccurrences(of: ",", with: "."))
                    let isValidTarget = parsedTarget.map { (25...250).contains($0) } ?? false
                    Button("Save") {
                        if let t = parsedTarget, (25...250).contains(t) {
                            store.state.targetWeightKg = t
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
                    targetText = String(format: "%.1f", t)
                }
            }
        }
    }
}
