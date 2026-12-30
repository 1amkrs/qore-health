import Charts
import PhotosUI
import SwiftUI
import UIKit

// MARK: - Programs (Visual Plan Cards)

struct ProgramsListView: View {
    @Environment(QoreStore.self) private var store

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 14) {
                ForEach(GymProgramsCatalog.templates) { tpl in
                    VStack(alignment: .leading, spacing: 12) {
                        HStack(alignment: .top, spacing: 12) {
                            QoreIconBadge(systemImage: "dumbbell.fill", tint: QoreColors.strength, size: 40, iconSize: 16, cornerRadius: 12)
                            VStack(alignment: .leading, spacing: 3) {
                                Text(tpl.name)
                                    .font(.headline)
                                    .foregroundStyle(.primary)
                                Text("\(tpl.level) · \(tpl.equipmentLabel)")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button("Add") {
                                store.importProgramTemplate(tpl)
                                Haptics.success()
                            }
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(QoreColors.onLime)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 6)
                            .background(Capsule().fill(QoreColors.lime))
                            .buttonStyle(QorePressButtonStyle())
                        }

                        // Visual weekly frequency bar (lit dots out of 7)
                        HStack(spacing: 6) {
                            ForEach(0..<7, id: \.self) { idx in
                                Capsule()
                                    .fill(idx < tpl.daysPerWeek ? QoreColors.strength : Color.secondary.opacity(0.20))
                                    .frame(height: 5)
                            }
                            Text("\(tpl.daysPerWeek)d / wk")
                                .font(.caption2.weight(.semibold).monospacedDigit())
                                .foregroundStyle(QoreColors.strength)
                                .lineLimit(1)
                                .fixedSize()
                                .padding(.leading, 4)
                        }

                        // Split-day pills
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 6) {
                                ForEach(tpl.days, id: \.name) { day in
                                    Text(day.name)
                                        .font(.caption2.weight(.medium))
                                        .foregroundStyle(.secondary)
                                        .padding(.horizontal, 9)
                                        .padding(.vertical, 4)
                                        .background(Capsule().fill(Color.primary.opacity(0.06)))
                                }
                            }
                        }
                    }
                    .qoreCard(padding: 16, cornerRadius: 20)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: QoreColors.strength))
        .navigationTitle("Programs")
    }
}

// MARK: - Circuits (Interval Timers with Work/Rest Ratio Bars)

struct CircuitsView: View {
    @Environment(QoreStore.self) private var store
    @State private var activeCircuit: CircuitDef?

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 14) {
                ForEach(store.state.circuits) { circuit in
                    let totalWork = circuit.steps.reduce(0) { $0 + $1.workSeconds }
                    let totalRest = circuit.steps.reduce(0) { $0 + $1.restSeconds }
                    let sum = max(1, totalWork + totalRest)
                    let totalMin = max(1, Int((Double(sum * circuit.rounds) / 60.0).rounded()))

                    VStack(alignment: .leading, spacing: 12) {
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "timer", tint: QoreColors.distance, size: 42, iconSize: 18, cornerRadius: 12)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(circuit.name).font(.headline)
                                let detail: String = {
                                    if circuit.steps.count == 1, let s = circuit.steps.first {
                                        return "\(circuit.rounds) rounds · \(s.workSeconds)s / \(s.restSeconds)s · ~\(totalMin) min"
                                    }
                                    return "\(circuit.rounds) rounds · \(circuit.steps.count) exercises · ~\(totalMin) min"
                                }()
                                Text(detail)
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button {
                                activeCircuit = circuit
                            } label: {
                                Label("Start", systemImage: "play.fill")
                                    .font(.caption.weight(.bold))
                                    .foregroundStyle(QoreColors.onLime)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 8)
                                    .background(Capsule().fill(QoreColors.lime))
                            }
                            .buttonStyle(QorePressButtonStyle())
                        }

                        // Work vs Rest ratio bar
                        VStack(alignment: .leading, spacing: 5) {
                            GeometryReader { geo in
                                let gap: CGFloat = totalRest > 0 ? 3 : 0
                                let avail = max(1, geo.size.width - gap)
                                HStack(spacing: gap) {
                                    RoundedRectangle(cornerRadius: 4)
                                        .fill(QoreColors.energy)
                                        .frame(width: max(4, avail * (Double(totalWork) / Double(sum))))
                                    if totalRest > 0 {
                                        RoundedRectangle(cornerRadius: 4)
                                            .fill(QoreColors.steps)
                                    }
                                }
                                .clipShape(Capsule())
                            }
                            .frame(height: 8)
                            HStack(spacing: 12) {
                                HStack(spacing: 4) {
                                    Circle().fill(QoreColors.energy).frame(width: 6, height: 6)
                                    Text("Work \(totalWork)s")
                                }
                                if totalRest > 0 {
                                    HStack(spacing: 4) {
                                        Circle().fill(QoreColors.steps).frame(width: 6, height: 6)
                                        Text("Rest \(totalRest)s")
                                    }
                                }
                                Spacer()
                            }
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                        }
                    }
                    .qoreCard(padding: 16, cornerRadius: 20, tint: QoreColors.distance)
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: QoreColors.distance))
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
    private var phaseTotal: Int { max(1, isRest ? currentStep.restSeconds : currentStep.workSeconds) }

    var body: some View {
        let tint: Color = isRest ? QoreColors.steps : QoreColors.energy
        NavigationStack {
            VStack(spacing: 26) {
                MetricPillBadge(
                    text: isRest ? "REST" : "WORK",
                    systemImage: isRest ? "lungs.fill" : "flame.fill",
                    color: tint
                )
                Text(isRest ? "Recover" : currentStep.label)
                    .font(.title2.bold())
                let nextText: String = {
                    if !isRest && currentStep.restSeconds > 0 { return "Next: Rest \(currentStep.restSeconds)s" }
                    let nextStepIdx = stepIdx + 1
                    if nextStepIdx < circuit.steps.count { return "Next: \(circuit.steps[nextStepIdx].label)" }
                    if round < circuit.rounds { return "Next: Round \(round + 1)" }
                    return "Final interval"
                }()
                Text(nextText)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)

                ZStack {
                    ProgressRingView(progress: Double(secondsLeft) / Double(phaseTotal), lineWidth: 16, color: tint, trackOpacity: 0.18)
                        .frame(width: 224, height: 224)
                    VStack(spacing: 4) {
                        Text("\(secondsLeft)")
                            .font(.system(size: 76, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(tint)
                        Text("Round \(round) / \(circuit.rounds)")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.secondary)
                    }
                }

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
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(QoreCanvasBackground(tint: tint))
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
                                    .background(Capsule().fill(selectedCalc == kind ? QoreColors.lime : QoreColors.cardTopSurface))
                                    .overlay(Capsule().strokeBorder(QoreColors.cardStroke, lineWidth: selectedCalc == kind ? 0 : 0.6))
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                }

                calculatorBody
                    .qoreHeroCard(tint: QoreColors.lime, padding: 18, cornerRadius: 24)
                    .padding(.horizontal, 16)
            }
            .padding(.vertical, 12)
        }
        .background(QoreCanvasBackground(tint: .cyan))
        .qoreNumericDoneToolbar()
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
                Divider().opacity(0.45)
                let res = GymCalculators.oneRepMax(weightKg: wKg, reps: r)
                let avgDisplay = GymMath.kgToDisplay(res.averageKg, unit: unit)
                resultBig("Estimated Max", value: String(format: "%.0f %@", avgDisplay.rounded(), uLabel))
                HStack(spacing: 8) {
                    zonePill("90% (3 reps)", String(format: "%.0f %@", avgDisplay * 0.90, uLabel))
                    zonePill("80% (8 reps)", String(format: "%.0f %@", avgDisplay * 0.80, uLabel))
                    zonePill("70% (12 reps)", String(format: "%.0f %@", avgDisplay * 0.70, uLabel))
                }
            case .plates:
                inputRow("Target Weight (\(uLabel))", text: $weightText)
                let bar = store.activePlace.map { (GymMath.kgToDisplay($0.barWeightKg, unit: unit) * 2).rounded() / 2 } ?? unit.barDefault
                let load = GymCalculators.loadPlatesWithInventory(targetTotal: wDisplay, barWeight: bar, unit: unit)
                Divider().opacity(0.45)
                resultBig(
                    "Per Side (\(GymMath.formatWeight(bar)) \(uLabel) bar)",
                    value: load.perSide.isEmpty ? "Empty bar" : load.perSide.map { GymMath.formatWeight($0) }.joined(separator: " + ")
                )
            case .warmup:
                inputRow("Working Weight (\(uLabel))", text: $weightText)
                Divider().opacity(0.45)
                ForEach(GymCalculators.warmupRamp(workingWeightKg: wKg)) { step in
                    HStack {
                        Text(step.label).font(.subheadline.weight(.semibold))
                        Spacer()
                        Text("\(GymMath.formatWeightValueForUnit(step.weightKg, unit: unit)) \(uLabel) × \(step.reps)").monospacedDigit()
                    }
                    .padding(.vertical, 4)
                }
            case .rpe:
                inputRow("Reps", text: $repsText)
                let left = Int(GymCalculators.rpeToRir(rpeVal))
                Text("Effort \(Int(rpeVal)) / 10  ·  \(left) rep\(left == 1 ? "" : "s") left")
                    .font(.subheadline.weight(.medium))
                Slider(value: $rpeVal, in: 6...10, step: 1)
                    .tint(QoreColors.strength)
                Divider().opacity(0.45)
                let pct = GymCalculators.rpePercentOf1Rm(reps: r, rpe: rpeVal)
                resultBig("Share of Max", value: String(format: "%.0f%%", pct))
            case .bmi:
                inputRow("Weight (\(uLabel))", text: $weightText)
                inputRow("Height (cm)", text: $heightText)
                Divider().opacity(0.45)
                let res = GymCalculators.bmi(weightKg: wKg, heightCm: h)
                resultBig(res.label, value: String(format: "%.1f", res.value))
            case .navyBf:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Height (cm)", text: $heightText)
                inputRow("Waist (cm)", text: $waistText)
                inputRow("Neck (cm)", text: $neckText)
                if !isMale { inputRow("Hip (cm)", text: $hipText) }
                Divider().opacity(0.45)
                let pct = GymCalculators.bodyFatNavy(isMale: isMale, heightCm: h, waistCm: Double(waistText) ?? 0, neckCm: Double(neckText) ?? 0, hipCm: Double(hipText) ?? 0)
                resultBig("Estimated Body Fat", value: pct.map { String(format: "%.1f%%", $0) } ?? "—")
            case .tdee:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Weight (\(uLabel))", text: $weightText)
                inputRow("Height (cm)", text: $heightText)
                inputRow("Age", text: $ageText)
                Divider().opacity(0.45)
                let t = GymCalculators.tdee(isMale: isMale, weightKg: wKg, heightCm: h, ageYears: age)
                resultBig("Daily Calories", value: "\(t.maintenanceKcal) kcal")
                HStack(spacing: 8) {
                    zonePill("At Rest", "\(t.bmrKcal)")
                    zonePill("Lose", "\(t.cutKcal)")
                    zonePill("Gain", "\(t.bulkKcal)")
                }
            case .dots:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                inputRow("Total Lift (\(uLabel))", text: $totalLiftText)
                Divider().opacity(0.45)
                resultBig("Relative Strength Score", value: String(format: "%.1f", GymCalculators.dotsScore(isMale: isMale, bodyWeightKg: wKg, totalKg: totalKg)))
            case .wilks:
                Picker("Sex", selection: $isMale) { Text("Male").tag(true); Text("Female").tag(false) }.pickerStyle(.segmented)
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                inputRow("Total Lift (\(uLabel))", text: $totalLiftText)
                Divider().opacity(0.45)
                resultBig("Classic Strength Score", value: String(format: "%.1f", GymCalculators.wilksScore(isMale: isMale, bodyWeightKg: wKg, totalKg: totalKg)))
            case .ffmi:
                inputRow("Weight (\(uLabel))", text: $weightText)
                inputRow("Height (cm)", text: $heightText)
                inputRow("Body Fat (%)", text: $bodyFatText)
                Divider().opacity(0.45)
                let res = GymCalculators.ffmi(weightKg: wKg, heightCm: h, bodyFatPercent: bf)
                resultBig("Lean Mass Index", value: String(format: "%.1f", res.normalized))
                Text(String(format: "Unadjusted: %.1f", res.raw)).font(.caption).foregroundStyle(.secondary)
            case .protein:
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                Divider().opacity(0.45)
                let range = GymCalculators.proteinRangeGrams(weightKg: wKg)
                resultBig("Daily Protein Target", value: "\(range.lowerBound)–\(range.upperBound) g")
            case .water:
                inputRow("Bodyweight (\(uLabel))", text: $weightText)
                Divider().opacity(0.45)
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
                .font(.body.weight(.semibold).monospacedDigit())
                .frame(width: 96)
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(Color.primary.opacity(0.06), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
    }

    private func resultBig(_ label: String, value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.system(size: 36, weight: .bold, design: .rounded)).monospacedDigit().foregroundStyle(QoreColors.strength)
        }
        .padding(.top, 2)
    }

    private func zonePill(_ label: String, _ value: String) -> some View {
        VStack(spacing: 2) {
            Text(value).font(.subheadline.weight(.bold).monospacedDigit())
            Text(label).font(.caption2).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 9)
        .background(Color.primary.opacity(0.05), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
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
        ScrollView {
            LazyVStack(spacing: 12) {
                if store.state.customPlaces.isEmpty {
                    EmptyStateCard(
                        systemImage: "mappin.and.ellipse",
                        title: "No Places",
                        message: "Save bar weight & gear.",
                        actionTitle: "Add Place"
                    ) {
                        showAdd = true
                    }
                    .padding(.top, 24)
                } else {
                    ForEach(store.state.customPlaces) { place in
                        let barDisplay = (GymMath.kgToDisplay(place.barWeightKg, unit: unit) * 2).rounded() / 2
                        let isActive = store.state.activePlaceId == place.id
                        Button {
                            store.state.activePlaceId = isActive ? nil : place.id
                            store.save()
                            Haptics.selection()
                        } label: {
                            HStack(spacing: 12) {
                                QoreIconBadge(systemImage: "mappin.and.ellipse", tint: isActive ? QoreColors.strength : QoreColors.steps, size: 40, iconSize: 17, cornerRadius: 12)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(place.name).font(.headline).foregroundStyle(.primary)
                                    Text("Bar \(GymMath.formatWeight(barDisplay)) \(unit.label) · \(place.allowedEquipment.count) equipment types")
                                        .font(.caption).foregroundStyle(.secondary)
                                }
                                Spacer()
                                Image(systemName: isActive ? "checkmark.circle.fill" : "circle")
                                    .font(.title3)
                                    .foregroundStyle(isActive ? QoreColors.strength : .secondary)
                            }
                            .qoreCard(padding: 15, cornerRadius: 18, tint: isActive ? QoreColors.strength : nil)
                        }
                        .buttonStyle(QorePressButtonStyle())
                        .contextMenu {
                            Button("Delete", systemImage: "trash", role: .destructive) {
                                store.state.customPlaces.removeAll { $0.id == place.id }
                                if store.state.activePlaceId == place.id { store.state.activePlaceId = nil }
                                store.save()
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: QoreColors.steps))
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
        ScrollView {
            LazyVStack(spacing: 14) {
                ForEach(GymProgramsCatalog.recoveryProtocols) { proto in
                    let totalSec = max(1, proto.phases.reduce(0) { $0 + $1.seconds })
                    let tint: Color = {
                        if proto.kind == .sauna { return .orange }
                        if proto.kind == .coldPlunge { return .blue }
                        if proto.kind == .contrast { return .purple }
                        return .teal
                    }()

                    VStack(alignment: .leading, spacing: 12) {
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: proto.kind.sfSymbol, tint: tint, size: 42, iconSize: 18, cornerRadius: 12)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(proto.name).font(.headline)
                                Text(proto.summary).font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button("Run") {
                                activeProtocol = proto
                            }
                            .font(.caption.weight(.bold))
                            .foregroundStyle(.white)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(tint))
                            .buttonStyle(QorePressButtonStyle())
                        }

                        // Phase timeline color ribbon
                        GeometryReader { geo in
                            let gaps = CGFloat(max(0, proto.phases.count - 1)) * 2.0
                            let avail = max(1, geo.size.width - gaps)
                            HStack(spacing: 2) {
                                ForEach(Array(proto.phases.enumerated()), id: \.offset) { _, p in
                                    let pColor: Color = p.isHeat ? .orange : (p.isCold ? .blue : .teal)
                                    RoundedRectangle(cornerRadius: 4)
                                        .fill(pColor)
                                        .frame(width: max(4, avail * (Double(p.seconds) / Double(totalSec))))
                                }
                            }
                            .clipShape(Capsule())
                        }
                        .frame(height: 8)
                    }
                    .qoreCard(padding: 16, cornerRadius: 20, tint: tint)
                }

                if !store.state.recoverySessions.isEmpty {
                    Text("Recent Logs")
                        .font(.title3.bold())
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.horizontal, 4)
                        .padding(.top, 6)

                    ForEach(store.state.recoverySessions.prefix(15)) { log in
                        let logTint: Color = log.kind == .sauna ? .orange : (log.kind == .coldPlunge ? .blue : (log.kind == .contrast ? .purple : .teal))
                        HStack {
                            QoreIconBadge(systemImage: log.kind.sfSymbol, tint: logTint, size: 32, iconSize: 14, cornerRadius: 9)
                            Text(log.title).font(.subheadline.weight(.semibold))
                            Spacer()
                            MetricPillBadge(text: "\(max(1, log.durationSeconds / 60))m", color: logTint)
                        }
                        .qoreCard(padding: 12, cornerRadius: 16)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: .teal))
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
    @State private var showFinishConfirm = false
    @State private var timer: Timer?

    var body: some View {
        let phase = proto.phases[min(phaseIdx, proto.phases.count - 1)]
        let tint: Color = phase.isHeat ? .orange : (phase.isCold ? .blue : .teal)

        NavigationStack {
            VStack(spacing: 24) {
                MetricPillBadge(text: phase.label, color: tint)

                ZStack {
                    ProgressRingView(
                        progress: Double(remaining) / Double(max(1, phase.seconds)),
                        lineWidth: 16,
                        color: tint,
                        trackOpacity: 0.18
                    )
                    .frame(width: 224, height: 224)

                    VStack(spacing: 4) {
                        Text(HealthMath.formatTimer(Int64(remaining * 1000)))
                            .font(.system(size: 56, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(tint)
                        Text("Step \(phaseIdx + 1) of \(proto.phases.count)")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                }

                HStack(spacing: 12) {
                    Button {
                        timer?.invalidate()
                        timer = nil
                        phaseIdx = 0
                        remaining = proto.phases[0].seconds
                        isPaused = true
                        Haptics.light()
                    } label: {
                        Image(systemName: "arrow.counterclockwise")
                    }
                    .buttonStyle(.bordered)
                    .controlSize(.large)
                    .accessibilityLabel("Reset timer")

                    Button {
                        isPaused.toggle()
                        if isPaused { timer?.invalidate(); timer = nil }
                        else { startTimer() }
                    } label: {
                        Label(isPaused ? "Resume" : "Pause", systemImage: isPaused ? "play.fill" : "pause.fill")
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.bordered)
                    .controlSize(.large)

                    Button("Finish & Log") {
                        showFinishConfirm = true
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(tint)
                    .controlSize(.large)
                }
                .padding(.horizontal)
                .confirmationDialog("Finish this recovery session?", isPresented: $showFinishConfirm, titleVisibility: .visible) {
                    Button("Log Session") {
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
                    Button("Keep Going", role: .cancel) {}
                }
            }
            .padding()
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(QoreCanvasBackground(tint: tint))
            .navigationTitle(proto.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Close") { timer?.invalidate(); timer = nil; dismiss() }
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

        ScrollView {
            LazyVStack(spacing: 16) {
                VStack(alignment: .leading, spacing: 14) {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(selectedKey.displayName.uppercased())
                                .font(.caption2.weight(.bold))
                                .tracking(0.5)
                                .foregroundStyle(.secondary)
                            if let last = filtered.last {
                                let dv = toDisplay(last.value, key: selectedKey)
                                let formatted = selectedKey == .weight ? String(format: "%.1f", dv) : GymMath.formatWeight(dv)
                                Text("\(formatted) \(unitLabel)")
                                    .font(.system(size: 34, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                            } else {
                                Text("—")
                                    .font(.system(size: 34, weight: .bold, design: .rounded))
                            }
                        }
                        Spacer()
                        Picker("Measure", selection: $selectedKey) {
                            ForEach(BodyMeasureKey.allCases) { k in Text(k.displayName).tag(k) }
                        }
                        .labelsHidden()
                    }

                    if filtered.count >= 2 {
                        let vals = filtered.map { toDisplay($0.value, key: selectedKey) }
                        let pad = max(0.5, ((vals.max() ?? 1) - (vals.min() ?? 0)) * 0.25)
                        let minY = max(0, (vals.min() ?? 0) - pad)
                        let maxY = (vals.max() ?? 1) + pad
                        Chart(filtered) { item in
                            let dt = DateUtils.date(fromEpochMs: item.dateEpochMs)
                            let yv = toDisplay(item.value, key: selectedKey)
                            AreaMark(x: .value("Date", dt), yStart: .value("Base", minY), yEnd: .value(unitLabel, yv))
                                .interpolationMethod(.catmullRom)
                                .foregroundStyle(QoreColors.energy.opacity(0.12))
                            LineMark(x: .value("Date", dt), y: .value(unitLabel, yv))
                                .interpolationMethod(.catmullRom)
                                .foregroundStyle(QoreColors.energy)
                                .lineStyle(StrokeStyle(lineWidth: 2.5, lineCap: .round))
                                .symbol(Circle())
                        }
                        .chartYScale(domain: minY...maxY)
                        .chartXScale(range: .plotDimension(padding: 12))
                        .chartPlotStyle { plot in plot.clipped() }
                        .frame(height: 165)
                    }
                }
                .qoreHeroCard(tint: QoreColors.energy, padding: 18, cornerRadius: 24)

                VStack(alignment: .leading, spacing: 10) {
                    Text("History")
                        .font(.title3.bold())
                        .padding(.horizontal, 4)

                    if filtered.isEmpty {
                        EmptyStateCard(
                            systemImage: "ruler.fill",
                            title: "No \(selectedKey.displayName) Logs",
                            message: "Tap + to record your first measurement."
                        )
                    } else {
                        VStack(spacing: 0) {
                            ForEach(Array(filtered.reversed().enumerated()), id: \.element.id) { idx, entry in
                                if idx > 0 { Divider().padding(.horizontal, 14) }
                                let displayVal = toDisplay(entry.value, key: selectedKey)
                                let formatted = selectedKey == .weight ? String(format: "%.1f", displayVal) : GymMath.formatWeight(displayVal)
                                let rev = Array(filtered.reversed())
                                let delta: Double? = (idx + 1 < rev.count) ? (displayVal - toDisplay(rev[idx + 1].value, key: selectedKey)) : nil
                                HStack {
                                    Text(DateUtils.shortMonthDay(epochMs: entry.dateEpochMs))
                                        .font(.body)
                                    Spacer()
                                    if let d = delta, abs(d) >= 0.05 {
                                        Text(String(format: "%+.1f", d))
                                            .font(.caption.weight(.semibold).monospacedDigit())
                                            .foregroundStyle(d < 0 ? QoreColors.steps : QoreColors.energy)
                                    }
                                    Text("\(formatted) \(unitLabel)")
                                        .font(.headline.monospacedDigit())
                                }
                                .padding(.horizontal, 16)
                                .padding(.vertical, 13)
                                .contextMenu {
                                    Button("Delete", systemImage: "trash", role: .destructive) {
                                        store.state.bodyMeasures.removeAll { $0.id == entry.id }
                                        store.save()
                                    }
                                }
                            }
                        }
                        .qoreCard(padding: 0, cornerRadius: 20)
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: QoreColors.energy))
        .navigationTitle("Measurements")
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
                VStack(spacing: 16) {
                    EmptyStateCard(
                        systemImage: "photo.on.rectangle.angled",
                        title: "No Progress Photos",
                        message: "Photos stay strictly on your iPhone in private app storage."
                    )
                    PhotosPicker(selection: $pickerItem, matching: .images) {
                        Label("Add Photo", systemImage: "plus")
                            .font(.headline)
                            .foregroundStyle(QoreColors.onLime)
                            .padding(.horizontal, 22)
                            .padding(.vertical, 12)
                            .background(Capsule().fill(QoreColors.lime))
                    }
                    .buttonStyle(QorePressButtonStyle())
                }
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
                                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            }
                            Text(DateUtils.shortMonthDay(epochMs: entry.epochMs))
                                .font(.caption.weight(.semibold))
                        }
                        .qoreCard(padding: 8, cornerRadius: 18)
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
        .background(QoreCanvasBackground(tint: QoreColors.heart))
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
        ScrollView {
            LazyVStack(spacing: 12) {
                if store.state.journalEntries.isEmpty {
                    EmptyStateCard(
                        systemImage: "note.text",
                        title: "No Notes",
                        message: "Log workout thoughts.",
                        actionTitle: "New Note"
                    ) {
                        showAdd = true
                    }
                    .padding(.top, 24)
                } else {
                    ForEach(store.state.journalEntries) { entry in
                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text(entry.title).font(.headline)
                                Spacer()
                                MetricPillBadge(text: DateUtils.shortMonthDay(epochMs: entry.epochMs), color: .pink)
                            }
                            if !entry.body.isEmpty {
                                Text(entry.body)
                                    .font(.subheadline)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .qoreCard(padding: 16, cornerRadius: 20, tint: .pink)
                        .contextMenu {
                            Button("Delete Note", systemImage: "trash", role: .destructive) {
                                store.state.journalEntries.removeAll { $0.id == entry.id }
                                store.save()
                            }
                        }
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: .pink))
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
        let unlocked = awards.filter(\.unlocked).count

        ScrollView {
            VStack(spacing: 16) {
                // Level & Progress Hero Card
                HStack(spacing: 16) {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Level \(level.level)")
                            .font(.system(size: 32, weight: .bold, design: .rounded))
                        Text("\(unlocked)/\(awards.count) · \(level.totalXp) XP")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        ProgressView(value: Double(min(max(0, level.xpIntoLevel), max(1, level.xpForNextLevel))), total: Double(max(1, level.xpForNextLevel)))
                            .tint(QoreColors.gold)
                            .padding(.top, 2)
                        Text("\(recap.monthLabel) · \(recap.sessions) sessions")
                            .font(.caption2)
                            .foregroundStyle(.tertiary)
                    }
                    ScoreArcGauge(
                        score: level.xpIntoLevel,
                        maxScore: max(1, level.xpForNextLevel),
                        subtitle: "to Lvl \(level.level + 1)",
                        tint: QoreColors.gold,
                        size: 86,
                        lineWidth: 7,
                        displayText: "\(level.xpForNextLevel - level.xpIntoLevel)"
                    )
                }
                .qoreHeroCard(tint: QoreColors.gold, padding: 18, cornerRadius: 24)

                // 3D Medal Grid inside subtle cards
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                    ForEach(awards) { badge in
                        Button {
                            selectedBadge = badge
                            Haptics.selection()
                        } label: {
                            VStack(spacing: 8) {
                                Medal3DView(badge: badge, size: 74)
                                Text(badge.title)
                                    .font(.caption2.weight(.semibold))
                                    .foregroundStyle(badge.unlocked ? .primary : .secondary)
                                    .lineLimit(1)
                            }
                            .frame(maxWidth: .infinity)
                            .qoreCard(padding: 10, cornerRadius: 18, tint: badge.unlocked ? .yellow : nil)
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }
                }
            }
            .padding(.horizontal, 16)
            .padding(.top, 4)
            .padding(.bottom, 96)
        }
        .background(QoreCanvasBackground(tint: .yellow))
        .navigationTitle("Awards")
        .sheet(item: $selectedBadge) { badge in
            NavigationStack {
                VStack(spacing: 20) {
                    Medal3DView(badge: badge, size: 230, interactive: true)
                    VStack(spacing: 6) {
                        Text(badge.title).font(.title.bold())
                        Text(badge.description).font(.body).foregroundStyle(.secondary).multilineTextAlignment(.center)
                    }
                    ProgressView(value: Double(min(max(0, badge.current), max(1, badge.target))), total: Double(max(1, badge.target)))
                        .tint(badge.unlocked ? .green : QoreColors.strength)
                        .padding(.horizontal, 36)
                    Text("\(badge.current) / \(badge.target)")
                        .font(.subheadline.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.secondary)
                    Text("Drag · Double-tap")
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
