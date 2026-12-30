import Charts
import PhotosUI
import SwiftUI
import UIKit

// MARK: - Programs (14 Templates)

struct ProgramsListView: View {
    @Environment(QoreStore.self) private var store

    var body: some View {
        List(GymProgramsCatalog.templates) { tpl in
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    VStack(alignment: .leading, spacing: 3) {
                        Text(tpl.name).font(.headline)
                        Text("\(tpl.focus) · \(tpl.daysPerWeek) days/wk · \(tpl.level) · \(tpl.equipmentLabel)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    Button("Add") {
                        store.importProgramTemplate(tpl)
                        Haptics.success()
                    }
                    .buttonStyle(.bordered)
                    .tint(QoreColors.strength)
                    .controlSize(.small)
                }
                Text(tpl.days.map(\.name).joined(separator: " · "))
                    .font(.caption2)
                    .foregroundStyle(.tertiary)
            }
            .padding(.vertical, 4)
        }
        .navigationTitle("Programs")
    }
}

// MARK: - Circuits (Interval Timers)

struct CircuitsView: View {
    @Environment(QoreStore.self) private var store
    @State private var activeCircuit: CircuitDef?

    var body: some View {
        List(store.state.circuits) { circuit in
            HStack {
                VStack(alignment: .leading, spacing: 3) {
                    Text(circuit.name).font(.headline)
                    let detail: String = {
                        if circuit.steps.count == 1, let s = circuit.steps.first {
                            return "\(circuit.rounds) rounds · \(s.workSeconds)s work · \(s.restSeconds)s rest"
                        }
                        return "\(circuit.rounds) rounds · \(circuit.steps.count) exercises"
                    }()
                    Text(detail)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Button {
                    activeCircuit = circuit
                } label: {
                    Text("Start")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(QoreColors.onLime)
                }
                .buttonStyle(.borderedProminent)
                .tint(QoreColors.lime)
                .controlSize(.small)
            }
        }
        .navigationTitle("Circuits")
        .sheet(item: $activeCircuit) { circuit in
            CircuitRunnerSheet(circuit: circuit)
        }
    }
}

private struct CircuitRunnerSheet: View {
    @Environment(\.dismiss) private var dismiss
    let circuit: CircuitDef

    @State private var round = 1
    @State private var stepIdx = 0
    @State private var isRest = false
    @State private var secondsLeft = 0
    @State private var running = false
    @State private var timer: Timer?

    private var currentStep: CircuitStep { circuit.steps[min(stepIdx, max(0, circuit.steps.count - 1))] }

    var body: some View {
        NavigationStack {
            VStack(spacing: 24) {
                MetricPillBadge(
                    text: isRest ? "REST" : "WORK",
                    color: isRest ? .green : QoreColors.energy
                )
                Text(isRest ? "Recover" : currentStep.label)
                    .font(.title2.bold())
                Text("\(secondsLeft)")
                    .font(.system(size: 88, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(isRest ? .green : QoreColors.energy)
                Text("Round \(round) of \(circuit.rounds)")
                    .font(.headline)
                    .foregroundStyle(.secondary)

                HStack(spacing: 12) {
                    Button {
                        resetTimer()
                    } label: {
                        Label("Reset", systemImage: "arrow.counterclockwise")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .controlSize(.large)

                    Button {
                        running.toggle()
                        if running { startTick() } else { timer?.invalidate(); timer = nil }
                    } label: {
                        Label(running ? "Pause" : "Start", systemImage: running ? "pause.fill" : "play.fill")
                            .foregroundStyle(QoreColors.onLime)
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(QoreColors.lime)
                    .controlSize(.large)
                }
                .padding(.horizontal)
            }
            .padding()
            .navigationTitle(circuit.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { timer?.invalidate(); timer = nil; dismiss() }
                }
            }
            .onAppear { secondsLeft = currentStep.workSeconds }
            .onDisappear { timer?.invalidate(); timer = nil }
        }
    }

    private func resetTimer() {
        timer?.invalidate()
        timer = nil
        running = false
        round = 1
        stepIdx = 0
        isRest = false
        secondsLeft = currentStep.workSeconds
        Haptics.light()
    }

    private func startTick() {
        timer?.invalidate()
        let t = Timer(timeInterval: 1, repeats: true) { _ in
            Task { @MainActor in
                if secondsLeft > 1 {
                    secondsLeft -= 1
                } else {
                    Haptics.warning()
                    if !isRest && currentStep.restSeconds > 0 {
                        isRest = true
                        secondsLeft = currentStep.restSeconds
                    } else {
                        isRest = false
                        if stepIdx + 1 < circuit.steps.count {
                            stepIdx += 1
                        } else if round < circuit.rounds {
                            stepIdx = 0
                            round += 1
                        } else {
                            running = false
                            timer?.invalidate()
                            timer = nil
                            Haptics.success()
                            return
                        }
                        secondsLeft = currentStep.workSeconds
                    }
                }
            }
        }
        RunLoop.main.add(t, forMode: .common)
        timer = t
    }
}

// MARK: - 12 Calculators Suite

struct CalculatorsView: View {
    @Environment(QoreStore.self) private var store
    @State private var selectedCalc: CalcKind = .oneRm
    @State private var weightText = "80"
    @State private var repsText = "8"
    @State private var rpeVal = 8.0
    @State private var heightText = "175"
    @State private var waistText = "82"
    @State private var neckText = "38"
    @State private var hipText = "96"
    @State private var ageText = "26"
    @State private var isMale = true
    @State private var totalLiftText = "400"
    @State private var bodyFatText = "16"
    @State private var didSeedUnits = false

    enum CalcKind: String, CaseIterable, Identifiable {
        case oneRm = "Max Lift"
        case plates = "Plates"
        case warmup = "Warm-up"
        case rpe = "Effort"
        case bmi = "BMI"
        case navyBf = "Body Fat"
        case tdee = "Calories"
        case dots = "Strength"
        case wilks = "Classic"
        case ffmi = "Lean Index"
        case protein = "Protein"
        case water = "Water"
        var id: String { rawValue }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(CalcKind.allCases) { kind in
                            Button {
                                selectedCalc = kind
                                Haptics.selection()
                            } label: {
                                Text(kind.rawValue)
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(selectedCalc == kind ? QoreColors.onLime : .primary)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 8)
                                    .background(Capsule().fill(selectedCalc == kind ? QoreColors.lime : Color(.secondarySystemGroupedBackground)))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                }

                calculatorBody
                    .qoreCard(padding: 16, cornerRadius: 20)
                    .padding(.horizontal, 16)
            }
            .padding(.vertical, 16)
        }
        .background(QoreColors.groupedBackground)
        .navigationTitle("Calculators")
        .onAppear {
            if !didSeedUnits {
                let unit = store.state.weightUnit
                let defaultKg = store.latestWeightEntry?.value ?? 75.0
                let displayW = GymMath.kgToDisplay(defaultKg, unit: unit)
                weightText = String(format: "%.0f", displayW.rounded())
                totalLiftText = String(format: "%.0f", GymMath.kgToDisplay(400, unit: unit).rounded())
                heightText = "\(store.state.calcHeightCm)"
                ageText = "\(store.state.calcAge)"
                isMale = store.state.calcIsMale
                didSeedUnits = true
            }
        }
    }

    @ViewBuilder
    private var calculatorBody: some View {
        let unit = store.state.weightUnit
        let uLabel = unit.label
        let wDisplay = Double(weightText.replacingOccurrences(of: ",", with: ".")) ?? 0
        let wKg = GymMath.displayToKg(wDisplay, unit: unit)
        let r = Int(repsText) ?? 1
        let h = Double(heightText) ?? 175
        let age = Int(ageText) ?? 26
        let totalDisplay = Double(totalLiftText.replacingOccurrences(of: ",", with: ".")) ?? 0
        let totalKg = GymMath.displayToKg(totalDisplay, unit: unit)
        let bf = Double(bodyFatText.replacingOccurrences(of: ",", with: ".")) ?? 16

        VStack(alignment: .leading, spacing: 14) {
            switch selectedCalc {
            case .oneRm:
                inputRow("Weight (\(uLabel))", text: $weightText)
                inputRow("Reps", text: $repsText)
                let res = GymCalculators.oneRepMax(weightKg: wKg, reps: r)
                let avgDisplay = GymMath.kgToDisplay(res.averageKg, unit: unit)
                resultBig("Estimated Max", value: String(format: "%.1f %@", avgDisplay, uLabel))
                HStack {
                    smallStat("90% (3 reps)", String(format: "%.0f %@", avgDisplay * 0.90, uLabel))
                    smallStat("80% (8 reps)", String(format: "%.0f %@", avgDisplay * 0.80, uLabel))
                    smallStat("70% (12 reps)", String(format: "%.0f %@", avgDisplay * 0.70, uLabel))
                }
            case .plates:
                inputRow("Target Weight (\(uLabel))", text: $weightText)
                let bar = store.activePlace.map { (GymMath.kgToDisplay($0.barWeightKg, unit: unit) * 2).rounded() / 2 } ?? unit.barDefault
                let load = GymCalculators.loadPlatesWithInventory(targetTotal: wDisplay, barWeight: bar, unit: unit)
                resultBig(
                    "Per Side (\(GymMath.formatWeight(bar)) \(uLabel) bar)",
                    value: load.perSide.isEmpty ? "Empty bar" : load.perSide.map { GymMath.formatWeight($0) }.joined(separator: " + ")
                )
            case .warmup:
                inputRow("Working Weight (\(uLabel))", text: $weightText)
                ForEach(GymCalculators.warmupRamp(workingWeightKg: wKg)) { step in
                    HStack {
                        Text(step.label).font(.subheadline.weight(.semibold))
                        Spacer()
                        Text("\(GymMath.formatWeightValueForUnit(step.weightKg, unit: unit)) \(uLabel) × \(step.reps)").monospacedDigit()
                    }
                }
            case .rpe:
                inputRow("Reps", text: $repsText)
                let left = Int(GymCalculators.rpeToRir(rpeVal))
                Text("Effort \(Int(rpeVal)) / 10  ·  \(left) rep\(left == 1 ? "" : "s") left")
                    .font(.subheadline.weight(.medium))
                Slider(value: $rpeVal, in: 6...10, step: 1)
                    .tint(QoreColors.strength)
                let pct = GymCalculators.rpePercentOf1Rm(reps: r, rpe: rpeVal)
                resultBig("Share of Max", value: String(format: "%.0f%%", pct))
            case .bmi:
                inputRow("Weight (\(uLabel))", text: $weightText)
                inputRow("Height (cm)", text: $heightText)
                let res = GymCalculators.bmi(weightKg: wKg, heightCm: h)
                resultBig(res.label, value: String(format: "%.1f", res.value))
            case .navyBf:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Height (cm)", text: $heightText)
                inputRow("Waist (cm)", text: $waistText)
                inputRow("Neck (cm)", text: $neckText)
                if !isMale { inputRow("Hip (cm)", text: $hipText) }
                let pct = GymCalculators.bodyFatNavy(isMale: isMale, heightCm: h, waistCm: Double(waistText) ?? 0, neckCm: Double(neckText) ?? 0, hipCm: Double(hipText) ?? 0)
                resultBig("Estimated Body Fat", value: pct.map { String(format: "%.1f%%", $0) } ?? "—")
            case .tdee:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Weight (\(uLabel))", text: $weightText)
                inputRow("Height (cm)", text: $heightText)
                inputRow("Age", text: $ageText)
                let t = GymCalculators.tdee(isMale: isMale, weightKg: wKg, heightCm: h, ageYears: age)
                resultBig("Daily Calories", value: "\(t.maintenanceKcal) kcal")
                HStack {
                    smallStat("At Rest", "\(t.bmrKcal)")
                    smallStat("Lose", "\(t.cutKcal)")
                    smallStat("Gain", "\(t.bulkKcal)")
                }
            case .dots:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                inputRow("Total Lift (\(uLabel))", text: $totalLiftText)
                resultBig("Relative Strength Score", value: String(format: "%.1f", GymCalculators.dotsScore(isMale: isMale, bodyWeightKg: wKg, totalKg: totalKg)))
            case .wilks:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                inputRow("Total Lift (\(uLabel))", text: $totalLiftText)
                resultBig("Classic Strength Score", value: String(format: "%.1f", GymCalculators.wilksScore(isMale: isMale, bodyWeightKg: wKg, totalKg: totalKg)))
            case .ffmi:
                inputRow("Weight (\(uLabel))", text: $weightText)
                inputRow("Height (cm)", text: $heightText)
                inputRow("Body Fat (%)", text: $bodyFatText)
                let res = GymCalculators.ffmi(weightKg: wKg, heightCm: h, bodyFatPercent: bf)
                resultBig("Lean Mass Index", value: String(format: "%.1f", res.normalized))
                Text(String(format: "Unadjusted: %.1f", res.raw)).font(.caption).foregroundStyle(.secondary)
            case .protein:
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                let range = GymCalculators.proteinRangeGrams(weightKg: wKg)
                resultBig("Daily Protein Target", value: "\(range.lowerBound)–\(range.upperBound) g")
            case .water:
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                let ml = GymCalculators.waterTargetMl(weightKg: wKg)
                resultBig("Daily Water Target", value: String(format: "%.1f L", Double(ml) / 1000.0))
            }
        }
    }

    private func inputRow(_ label: String, text: Binding<String>) -> some View {
        HStack {
            Text(label).font(.subheadline)
            Spacer()
            TextField("0", text: text)
                .keyboardType(.decimalPad)
                .multilineTextAlignment(.trailing)
                .frame(width: 96)
                .padding(8)
                .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 8, style: .continuous))
        }
    }

    private func resultBig(_ label: String, value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.title.bold().monospacedDigit()).foregroundStyle(QoreColors.strength)
        }
        .padding(.top, 4)
    }

    private func smallStat(_ label: String, _ value: String) -> some View {
        VStack(spacing: 2) {
            Text(value).font(.subheadline.weight(.bold).monospacedDigit())
            Text(label).font(.caption2).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
    }
}

// MARK: - Places Manager

struct PlacesView: View {
    @Environment(QoreStore.self) private var store
    @State private var showAdd = false
    @State private var newName = ""
    @State private var selectedBarKg: Double = 20.0

    var body: some View {
        let unit = store.state.weightUnit
        List {
            if store.state.customPlaces.isEmpty {
                ContentUnavailableView(
                    "No Places Saved",
                    systemImage: "mappin.and.ellipse",
                    description: Text("Save your gym or home setup with its bar weight and equipment.")
                )
                .listRowBackground(Color.clear)
            } else {
                Section("Saved Places") {
                    ForEach(store.state.customPlaces) { place in
                        let barDisplay = (GymMath.kgToDisplay(place.barWeightKg, unit: unit) * 2).rounded() / 2
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(place.name).font(.headline)
                                Text("Bar \(GymMath.formatWeight(barDisplay)) \(unit.label) · \(place.allowedEquipment.count) equipment types")
                                    .font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            if store.state.activePlaceId == place.id {
                                Image(systemName: "checkmark.circle.fill").foregroundStyle(QoreColors.strength)
                            }
                        }
                        .contentShape(Rectangle())
                        .onTapGesture {
                            store.state.activePlaceId = (store.state.activePlaceId == place.id) ? nil : place.id
                            store.save()
                        }
                    }
                    .onDelete { idxs in
                        store.state.customPlaces.remove(atOffsets: idxs)
                        store.save()
                    }
                }
            }
        }
        .navigationTitle("Places")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button { showAdd = true } label: { Image(systemName: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) {
            NavigationStack {
                Form {
                    TextField("Name (e.g. Home Gym)", text: $newName)
                    Picker("Standard Bar Weight", selection: $selectedBarKg) {
                        Text(unit == .kg ? "20 kg (Standard)" : "45 lb (Standard)").tag(20.0)
                        Text(unit == .kg ? "15 kg (Light)" : "35 lb (Light)").tag(15.0)
                        Text(unit == .kg ? "10 kg (Compact)" : "25 lb (Compact)").tag(10.0)
                    }
                }
                .navigationTitle("New Place")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button("Cancel") { showAdd = false; newName = "" }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Add") {
                            let trimmed = newName.trimmingCharacters(in: .whitespacesAndNewlines)
                            let p = CustomPlace(
                                id: "place-\(DateUtils.nowEpochMs())",
                                name: trimmed.isEmpty ? "My Gym" : trimmed,
                                barWeightKg: selectedBarKg
                            )
                            store.state.customPlaces.append(p)
                            store.save()
                            newName = ""
                            showAdd = false
                        }
                    }
                }
            }
            .presentationDetents([.medium])
        }
    }
}

// MARK: - Recovery Protocols

struct RecoveryView: View {
    @Environment(QoreStore.self) private var store
    @State private var activeProtocol: RecoveryProtocol?

    var body: some View {
        List {
            Section("Guided Timers") {
                ForEach(GymProgramsCatalog.recoveryProtocols) { proto in
                    HStack {
                        Image(systemName: proto.kind.sfSymbol)
                            .foregroundStyle(.teal)
                            .frame(width: 28)
                        VStack(alignment: .leading, spacing: 2) {
                            Text(proto.name).font(.headline)
                            Text(proto.summary).font(.caption).foregroundStyle(.secondary)
                        }
                        Spacer()
                        Button("Run") { activeProtocol = proto }
                            .buttonStyle(.borderedProminent)
                            .tint(.teal)
                            .controlSize(.small)
                    }
                }
            }
            if !store.state.recoverySessions.isEmpty {
                Section("Recent Logs") {
                    ForEach(store.state.recoverySessions.prefix(15)) { log in
                        HStack {
                            Text(log.title)
                            Spacer()
                            Text("\(log.durationSeconds / 60)m").foregroundStyle(.secondary).monospacedDigit()
                        }
                    }
                }
            }
        }
        .navigationTitle("Recovery")
        .sheet(item: $activeProtocol) { proto in
            RecoveryRunnerSheet(proto: proto)
        }
    }
}

private struct RecoveryRunnerSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    let proto: RecoveryProtocol
    @State private var phaseIdx = 0
    @State private var remaining = 0
    @State private var isPaused = false
    @State private var timer: Timer?

    var body: some View {
        let phase = proto.phases[min(phaseIdx, proto.phases.count - 1)]
        let tint: Color = phase.isHeat ? .orange : (phase.isCold ? .blue : .teal)

        NavigationStack {
            VStack(spacing: 24) {
                MetricPillBadge(text: phase.label, color: tint)
                Text(HealthMath.formatTimer(Int64(remaining * 1000)))
                    .font(.system(size: 72, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(tint)
                Text("Step \(phaseIdx + 1) of \(proto.phases.count)")
                    .foregroundStyle(.secondary)
                HStack(spacing: 12) {
                    Button {
                        isPaused.toggle()
                        if isPaused {
                            timer?.invalidate()
                            timer = nil
                        } else {
                            startTimer()
                        }
                    } label: {
                        Label(isPaused ? "Resume" : "Pause", systemImage: isPaused ? "play.fill" : "pause.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .controlSize(.large)

                    Button("Finish & Log") {
                        timer?.invalidate()
                        timer = nil
                        let totalSec = proto.phases.reduce(0) { $0 + $1.seconds }
                        store.state.recoverySessions.insert(
                            RecoverySessionRecord(id: "rec-\(DateUtils.nowEpochMs())", kind: proto.kind, title: proto.name, startedAtEpochMs: DateUtils.nowEpochMs(), durationSeconds: totalSec),
                            at: 0
                        )
                        store.save()
                        Haptics.success()
                        dismiss()
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(tint)
                    .controlSize(.large)
                }
                .padding(.horizontal)
            }
            .padding()
            .navigationTitle(proto.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") {
                        timer?.invalidate()
                        timer = nil
                        dismiss()
                    }
                }
            }
            .onAppear {
                remaining = phase.seconds
                startTimer()
            }
            .onDisappear { timer?.invalidate(); timer = nil }
        }
    }

    private func startTimer() {
        timer?.invalidate()
        let t = Timer(timeInterval: 1, repeats: true) { _ in
            Task { @MainActor in
                if remaining > 1 { remaining -= 1 }
                else if phaseIdx + 1 < proto.phases.count {
                    phaseIdx += 1
                    remaining = proto.phases[phaseIdx].seconds
                    Haptics.medium()
                } else {
                    timer?.invalidate()
                    timer = nil
                    Haptics.success()
                }
            }
        }
        RunLoop.main.add(t, forMode: .common)
        timer = t
    }
}

// MARK: - Body Measurements

struct BodyMeasuresView: View {
    @Environment(QoreStore.self) private var store
    @State private var selectedKey: BodyMeasureKey = .weight
    @State private var valueText = ""
    @State private var showAdd = false

    private func displayUnit(for key: BodyMeasureKey) -> String {
        key == .weight ? store.state.weightUnit.label : key.unit
    }

    private func toDisplay(_ rawValue: Double, key: BodyMeasureKey) -> Double {
        key == .weight ? GymMath.kgToDisplay(rawValue, unit: store.state.weightUnit) : rawValue
    }

    private func toStored(_ displayValue: Double, key: BodyMeasureKey) -> Double {
        key == .weight ? GymMath.displayToKg(displayValue, unit: store.state.weightUnit) : displayValue
    }

    var body: some View {
        let filtered = store.state.bodyMeasures.filter { $0.key == selectedKey }.sorted { $0.dateEpochMs < $1.dateEpochMs }
        let unitLabel = displayUnit(for: selectedKey)

        List {
            Section {
                Picker("Measure", selection: $selectedKey) {
                    ForEach(BodyMeasureKey.allCases) { k in Text(k.displayName).tag(k) }
                }
                if filtered.count >= 2 {
                    let vals = filtered.map { toDisplay($0.value, key: selectedKey) }
                    let pad = max(0.5, ((vals.max() ?? 1) - (vals.min() ?? 0)) * 0.25)
                    let minY = max(0, (vals.min() ?? 0) - pad)
                    let maxY = (vals.max() ?? 1) + pad
                    Chart(filtered) { item in
                        LineMark(
                            x: .value("Date", DateUtils.date(fromEpochMs: item.dateEpochMs)),
                            y: .value(unitLabel, toDisplay(item.value, key: selectedKey))
                        )
                        .foregroundStyle(QoreColors.energy)
                        .symbol(Circle())
                    }
                    .chartYScale(domain: minY...maxY)
                    .chartXScale(range: .plotDimension(padding: 12))
                    .frame(height: 155)
                }
            }
            Section("History") {
                if filtered.isEmpty {
                    Text("No \(selectedKey.displayName.lowercased()) entries yet.").foregroundStyle(.secondary)
                }
                ForEach(filtered.reversed()) { entry in
                    HStack {
                        Text(DateUtils.shortMonthDay(epochMs: entry.dateEpochMs))
                        Spacer()
                        let displayVal = toDisplay(entry.value, key: selectedKey)
                        let formatted = selectedKey == .weight ? String(format: "%.1f", displayVal) : GymMath.formatWeight(displayVal)
                        Text("\(formatted) \(unitLabel)")
                            .font(.headline.monospacedDigit())
                    }
                }
                .onDelete { offsets in
                    let reversed = Array(filtered.reversed())
                    let idsToDelete = Set(offsets.map { reversed[$0].id })
                    store.state.bodyMeasures.removeAll { idsToDelete.contains($0.id) }
                    store.save()
                }
            }
        }
        .navigationTitle("Body")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button { showAdd = true } label: { Image(systemName: "plus") }
            }
        }
        .alert("Log \(selectedKey.displayName)", isPresented: $showAdd) {
            TextField("Value (\(unitLabel))", text: $valueText)
                .keyboardType(.decimalPad)
            Button("Save") {
                if let v = Double(valueText.replacingOccurrences(of: ",", with: ".")), v > 0 {
                    let stored = toStored(v, key: selectedKey)
                    store.state.bodyMeasures.insert(BodyMeasureEntry(id: "bm-\(DateUtils.nowEpochMs())", dateEpochMs: DateUtils.nowEpochMs(), key: selectedKey, value: stored), at: 0)
                    store.save()
                    Haptics.success()
                }
                valueText = ""
            }
            Button("Cancel", role: .cancel) {}
        }
    }
}

// MARK: - Progress Photos

struct ProgressPhotosView: View {
    @Environment(QoreStore.self) private var store
    @State private var pickerItem: PhotosPickerItem?

    var body: some View {
        ScrollView {
            if store.state.progressPhotos.isEmpty {
                EmptyStateCard(
                    systemImage: "photo.on.rectangle.angled",
                    title: "No Progress Photos",
                    message: "Photos stay strictly on your iPhone in private app storage."
                )
                .padding(16)
            } else {
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                    ForEach(store.state.progressPhotos) { entry in
                        let url = store.progressPhotoURL(for: entry)
                        VStack(alignment: .leading, spacing: 6) {
                            if let data = try? Data(contentsOf: url), let img = UIImage(data: data) {
                                Image(uiImage: img)
                                    .resizable()
                                    .scaledToFill()
                                    .frame(height: 180)
                                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            }
                            Text(DateUtils.shortMonthDay(epochMs: entry.epochMs))
                                .font(.caption.weight(.semibold))
                        }
                        .contextMenu {
                            Button("Delete Photo", systemImage: "trash", role: .destructive) {
                                store.deleteProgressPhoto(entry.id)
                            }
                        }
                    }
                }
                .padding(16)
            }
        }
        .background(QoreColors.groupedBackground)
        .navigationTitle("Photos")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                PhotosPicker(selection: $pickerItem, matching: .images) {
                    Image(systemName: "plus")
                }
            }
        }
        .onChange(of: pickerItem) { _, newItem in
            Task {
                if let data = try? await newItem?.loadTransferable(type: Data.self) {
                    store.saveProgressPhoto(imageData: data, poseLabel: "Front", weightKg: nil, note: "")
                }
                pickerItem = nil
            }
        }
    }
}

// MARK: - Training Journal

struct JournalView: View {
    @Environment(QoreStore.self) private var store
    @State private var showAdd = false
    @State private var title = ""
    @State private var bodyText = ""

    var body: some View {
        List {
            if store.state.journalEntries.isEmpty {
                ContentUnavailableView(
                    "No Notes Yet",
                    systemImage: "note.text",
                    description: Text("Write post-workout notes, sleep observations, or recovery reflections.")
                )
                .listRowBackground(Color.clear)
            }
            ForEach(store.state.journalEntries) { entry in
                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(entry.title).font(.headline)
                        Spacer()
                        Text(DateUtils.shortMonthDay(epochMs: entry.epochMs)).font(.caption).foregroundStyle(.secondary)
                    }
                    Text(entry.body).font(.subheadline).foregroundStyle(.secondary)
                }
                .padding(.vertical, 4)
            }
            .onDelete { idxs in
                store.state.journalEntries.remove(atOffsets: idxs)
                store.save()
            }
        }
        .navigationTitle("Journal")
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button { showAdd = true } label: { Image(systemName: "plus") }
            }
        }
        .sheet(isPresented: $showAdd) {
            let trimmedTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
            let trimmedBody = bodyText.trimmingCharacters(in: .whitespacesAndNewlines)
            let canSave = !trimmedTitle.isEmpty || !trimmedBody.isEmpty

            NavigationStack {
                Form {
                    TextField("Title", text: $title)
                    TextEditor(text: $bodyText).frame(minHeight: 140)
                }
                .navigationTitle("New Entry")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) { Button("Cancel") { showAdd = false } }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Save") {
                            let entry = JournalEntry(
                                id: "j-\(DateUtils.nowEpochMs())",
                                epochMs: DateUtils.nowEpochMs(),
                                title: trimmedTitle.isEmpty ? "Training Note" : trimmedTitle,
                                body: trimmedBody
                            )
                            store.state.journalEntries.insert(entry, at: 0)
                            store.save()
                            title = ""; bodyText = ""; showAdd = false
                        }
                        .disabled(!canSave)
                    }
                }
            }
        }
    }
}

// MARK: - Awards & 3D Medals

struct AwardsView: View {
    @Environment(QoreStore.self) private var store
    @State private var selectedBadge: AwardBadge?

    var body: some View {
        let streak = GymAwardsEngine.computeRestDayAwareStreak(sessions: store.state.gymSessions, plannedRestDays: store.plannedRestDays)
        let awards = GymAwardsEngine.computeAwards(
            sessions: store.state.gymSessions,
            streakDays: streak,
            bodyLogCount: store.state.bodyMeasures.count,
            recoveryCount: store.state.recoverySessions.count,
            journalCount: store.state.journalEntries.count
        )
        let level = GymAwardsEngine.computeLevel(
            totalSessions: store.state.gymSessions.count,
            totalSets: store.state.gymSessions.reduce(0) { $0 + $1.totalSets },
            totalPrs: store.state.gymSessions.reduce(0) { $0 + $1.prCount },
            streakDays: streak
        )
        let recap = GymAwardsEngine.computeMonthlyRecap(sessions: store.state.gymSessions)

        ScrollView {
            VStack(spacing: 16) {
                // Level Card
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text("Level \(level.level)").font(.title2.bold())
                        Spacer()
                        Text("\(level.totalXp) XP").font(.subheadline.weight(.semibold).monospacedDigit()).foregroundStyle(QoreColors.strength)
                    }
                    ProgressView(value: Double(level.xpIntoLevel), total: Double(level.xpForNextLevel))
                        .tint(QoreColors.strength)
                    Text("\(recap.monthLabel) · \(recap.sessions) sessions · \(recap.totalSets) sets · \(recap.prCount) PRs")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                .qoreCard(padding: 16, cornerRadius: 20)

                // 3D Medal Grid
                LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible()), GridItem(.flexible())], spacing: 16) {
                    ForEach(awards) { badge in
                        Button {
                            selectedBadge = badge
                            Haptics.selection()
                        } label: {
                            VStack(spacing: 6) {
                                Medal3DView(badge: badge, size: 78)
                                Text(badge.title)
                                    .font(.caption2.weight(.semibold))
                                    .foregroundStyle(badge.unlocked ? .primary : .secondary)
                                    .lineLimit(1)
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .padding(16)
        }
        .background(QoreColors.groupedBackground)
        .navigationTitle("Awards")
        .sheet(item: $selectedBadge) { badge in
            NavigationStack {
                VStack(spacing: 20) {
                    Medal3DView(badge: badge, size: 230, interactive: true)
                    VStack(spacing: 6) {
                        Text(badge.title).font(.title.bold())
                        Text(badge.description).font(.body).foregroundStyle(.secondary).multilineTextAlignment(.center)
                    }
                    ProgressView(value: Double(badge.current), total: Double(max(1, badge.target)))
                        .tint(badge.unlocked ? .green : QoreColors.strength)
                        .padding(.horizontal, 36)
                    Text("\(badge.current) / \(badge.target)")
                        .font(.subheadline.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.secondary)
                    Text("Drag to spin 360° · Double-tap to flip")
                        .font(.caption2)
                        .foregroundStyle(.tertiary)
                }
                .padding(24)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(QoreColors.groupedBackground)
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Close") { selectedBadge = nil }
                    }
                }
            }
            .presentationDetents([.fraction(0.70), .large])
        }
    }
}
