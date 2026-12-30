import SwiftUI

struct GymSessionView: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveGymController.self) private var gym
    @Environment(\.dismiss) private var dismiss

    @State private var showAddExercise = false
    @State private var swapIndex: Int?
    @State private var showPlateCalcWeight: Double?
    @State private var showFinishConfirm = false
    @State private var sessionNotes = ""

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                if let pr = gym.lastPrMessage {
                    HStack(spacing: 8) {
                        Image(systemName: "trophy.fill").foregroundStyle(.yellow)
                        Text(pr).font(.subheadline.weight(.bold))
                    }
                    .padding(.vertical, 8)
                    .frame(maxWidth: .infinity)
                    .background(QoreColors.strength.opacity(0.18))
                }

                ScrollView {
                    LazyVStack(spacing: 14) {
                        // Summary timer bar
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(HealthMath.formatTimer(gym.session.elapsedMs))
                                    .font(.system(size: 32, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                Text("\(GymMath.completedWorkingSets(gym.session.entries)) sets · \(GymMath.formatVolumeShort(GymMath.sessionVolumeKg(gym.session.entries), unit: store.state.weightUnit))")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                            Button {
                                showAddExercise = true
                            } label: {
                                Label("Add", systemImage: "plus")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(QoreColors.onLime)
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(QoreColors.lime)
                            .controlSize(.small)
                        }
                        .qoreCard(padding: 14, cornerRadius: 18)

                        if gym.session.entries.isEmpty {
                            EmptyStateCard(
                                systemImage: "dumbbell.fill",
                                title: "No Exercises Added",
                                message: "Tap Add to choose your exercises.",
                                actionTitle: "Add Exercise"
                            ) {
                                showAddExercise = true
                            }
                        } else {
                            ForEach(Array(gym.session.entries.enumerated()), id: \.element.id) { eIdx, entry in
                                exerciseCard(entryIndex: eIdx, entry: entry)
                            }
                        }
                    }
                    .padding(16)
                    .padding(.bottom, gym.session.restRunning ? 108 : 24)
                }

                if gym.session.restRunning {
                    restTimerDock
                }
            }
            .background(QoreColors.groupedBackground)
            .qoreNumericDoneToolbar()
            .navigationTitle(gym.session.title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Minimize") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Finish") { showFinishConfirm = true }
                        .fontWeight(.semibold)
                }
            }
            .sheet(isPresented: $showAddExercise) {
                ExercisePickerSheet { ex in
                    gym.addExercise(ex)
                }
            }
            .sheet(item: Binding(
                get: { swapIndex.map { IntWrapper(id: $0) } },
                set: { if $0 == nil { swapIndex = nil } }
            )) { w in
                if gym.session.entries.indices.contains(w.id) {
                    let muscle = gym.session.entries[w.id].primaryMuscle
                    ExercisePickerSheet(preferredMuscle: muscle) { replacement in
                        gym.swapExercise(at: w.id, with: replacement)
                    }
                } else {
                    Text("Exercise unavailable")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                        .padding()
                }
            }
            .sheet(item: Binding(
                get: { showPlateCalcWeight.map { DoubleWrapper(id: $0) } },
                set: { if $0 == nil { showPlateCalcWeight = nil } }
            )) { w in
                PlateCalculatorSheet(targetWeightKg: w.id)
                    .presentationDetents([.medium])
            }
            .alert("Finish Strength Session?", isPresented: $showFinishConfirm) {
                TextField("Notes (optional)", text: $sessionNotes)
                Button("Save Session") {
                    gym.finishSession(notes: sessionNotes)
                }
                Button("Discard", role: .destructive) {
                    gym.discardSession()
                }
                Button("Cancel", role: .cancel) {}
            }
        }
    }

    private func exerciseCard(entryIndex: Int, entry: ExerciseLogEntry) -> some View {
        let unit = store.state.weightUnit
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    HStack(spacing: 6) {
                        Text(entry.exerciseName).font(.headline)
                        if entry.supersetGroupId != nil {
                            MetricPillBadge(text: "Superset", color: QoreColors.distance)
                        }
                    }
                    Text(entry.primaryMuscle.displayName).font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                Menu {
                    Button("Swap Exercise", systemImage: "arrow.triangle.2.circlepath") { swapIndex = entryIndex }
                    if entryIndex + 1 < gym.session.entries.count {
                        Button("Toggle Superset w/ Next", systemImage: "link") { gym.toggleSupersetWithNext(at: entryIndex) }
                    }
                    Button("Plate Calculator", systemImage: "circle.grid.2x2") {
                        let w = entry.sets.first?.weightKg ?? 60
                        showPlateCalcWeight = w > 0 ? w : 60
                    }
                    Button("Remove", systemImage: "trash", role: .destructive) { gym.removeExercise(at: entryIndex) }
                } label: {
                    Image(systemName: "ellipsis.circle")
                        .font(.title3)
                        .foregroundStyle(.secondary)
                }
            }

            // Column Headers
            HStack {
                Text("SET").frame(width: 44, alignment: .leading)
                Text(unit.rawValue).frame(maxWidth: .infinity)
                Text("REPS").frame(maxWidth: .infinity)
                Text(store.state.effortScale.label).frame(width: 42)
                Image(systemName: "checkmark").frame(width: 36)
            }
            .font(.caption2.weight(.bold))
            .foregroundStyle(.tertiary)

            ForEach(Array(entry.sets.enumerated()), id: \.element.id) { sIdx, set in
                HStack(spacing: 8) {
                    Button {
                        gym.cycleSetType(entryIndex: entryIndex, setIndex: sIdx)
                    } label: {
                        Text(set.type == .working ? "\(sIdx + 1)" : set.type.shortLabel)
                            .font(.caption.weight(.bold).monospacedDigit())
                            .frame(width: 38, height: 32)
                            .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(set.type == .warmup ? Color.orange.opacity(0.18) : Color(.tertiarySystemFill)))
                            .foregroundStyle(set.type == .warmup ? .orange : .primary)
                    }
                    .buttonStyle(.plain)

                    // Weight stepper/entry
                    TextField("0", value: Binding(
                        get: { (GymMath.kgToDisplay(set.weightKg, unit: unit) * 10).rounded() / 10 },
                        set: { gym.session.entries[entryIndex].sets[sIdx].weightKg = GymMath.displayToKg(max(0, $0), unit: unit) }
                    ), format: .number)
                    .keyboardType(.decimalPad)
                    .multilineTextAlignment(.center)
                    .font(.subheadline.weight(.semibold).monospacedDigit())
                    .padding(.vertical, 6)
                    .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(Color(.tertiarySystemFill)))
                    .frame(maxWidth: .infinity)

                    // Reps entry
                    TextField("0", value: Binding(
                        get: { set.reps },
                        set: { gym.session.entries[entryIndex].sets[sIdx].reps = max(0, $0) }
                    ), format: .number)
                    .keyboardType(.numberPad)
                    .multilineTextAlignment(.center)
                    .font(.subheadline.weight(.semibold).monospacedDigit())
                    .padding(.vertical, 6)
                    .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(Color(.tertiarySystemFill)))
                    .frame(maxWidth: .infinity)

                    // RPE / RIR chip
                    Button {
                        gym.cycleRpe(entryIndex: entryIndex, setIndex: sIdx)
                    } label: {
                        let label: String = {
                            guard let r = set.rpe else { return "—" }
                            let val = store.state.effortScale == .rpe ? r : GymCalculators.rpeToRir(r)
                            return "\(Int(val))"
                        }()
                        Text(label)
                            .font(.caption.weight(.bold).monospacedDigit())
                            .frame(width: 40, height: 32)
                            .background(RoundedRectangle(cornerRadius: 8, style: .continuous).fill(Color(.tertiarySystemFill)))
                    }
                    .buttonStyle(.plain)

                    Button {
                        gym.toggleSetCompletion(entryIndex: entryIndex, setIndex: sIdx)
                    } label: {
                        Image(systemName: set.completed ? "checkmark.circle.fill" : "circle")
                            .font(.title3)
                            .foregroundStyle(set.completed ? (set.isPr ? .yellow : QoreColors.steps) : .secondary)
                            .frame(width: 36, height: 32)
                    }
                    .buttonStyle(.plain)
                }
            }

            Button {
                gym.addSet(to: entryIndex)
            } label: {
                Label("Add Set", systemImage: "plus")
                    .font(.caption.weight(.semibold))
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .controlSize(.small)
        }
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private var restTimerDock: some View {
        let total = max(1, gym.session.restTotalSeconds)
        let frac = Double(gym.session.restRemainingSeconds) / Double(total)
        return VStack(spacing: 10) {
            ProgressView(value: min(1, max(0, frac)))
                .tint(QoreColors.strength)
            HStack {
                Text("Rest \(HealthMath.formatTimer(Int64(gym.session.restRemainingSeconds * 1000)))")
                    .font(.headline.monospacedDigit())
                Spacer()
                Button("-15s") { gym.adjustRestTimer(by: -15) }.buttonStyle(.bordered).controlSize(.small)
                Button("+15s") { gym.adjustRestTimer(by: 15) }.buttonStyle(.bordered).controlSize(.small)
                Button {
                    gym.skipRestTimer()
                } label: {
                    Text("Skip")
                        .foregroundStyle(QoreColors.onLime)
                }
                .buttonStyle(.borderedProminent)
                .tint(QoreColors.lime)
                .controlSize(.small)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(.regularMaterial)
        .overlay(Divider(), alignment: .top)
    }
}

private struct IntWrapper: Identifiable { let id: Int }
private struct DoubleWrapper: Identifiable { let id: Double }

struct ExercisePickerSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    var preferredMuscle: MuscleGroup?
    var onPick: (ExerciseDef) -> Void
    @State private var search = ""
    @State private var showAllMuscles = false

    var body: some View {
        NavigationStack {
            List {
                if let pm = preferredMuscle, search.isEmpty {
                    Toggle("Show all muscles (not just \(pm.displayName))", isOn: $showAllMuscles)
                }
                let items = store.allExercises.filter { ex in
                    if let pm = preferredMuscle, !showAllMuscles, search.isEmpty && ex.primaryMuscle != pm { return false }
                    return search.isEmpty || ex.name.localizedCaseInsensitiveContains(search)
                }.prefix(60)
                ForEach(Array(items)) { ex in
                    Button {
                        onPick(ex)
                        dismiss()
                    } label: {
                        HStack {
                            VStack(alignment: .leading) {
                                Text(ex.name).foregroundStyle(.primary)
                                Text("\(ex.primaryMuscle.displayName) · \(ex.equipment.displayName)").font(.caption).foregroundStyle(.secondary)
                            }
                            Spacer()
                            Image(systemName: "plus.circle.fill").foregroundStyle(QoreColors.strength)
                        }
                    }
                }
            }
            .searchable(text: $search, prompt: "Search exercises")
            .navigationTitle(preferredMuscle.map { showAllMuscles ? "Swap Exercise" : "Swap (\($0.displayName))" } ?? "Add Exercise")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
            }
        }
    }
}

struct PlateCalculatorSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    let targetWeightKg: Double
    @State private var targetDisplay: Double = 0
    @State private var initialized = false

    var body: some View {
        let unit = store.state.weightUnit
        let barWeight = store.activePlace.map { (GymMath.kgToDisplay($0.barWeightKg, unit: unit) * 2).rounded() / 2 } ?? unit.barDefault
        let activeDisplay = initialized ? targetDisplay : snapped(GymMath.kgToDisplay(targetWeightKg, unit: unit), barWeight: barWeight, unit: unit)
        let load = GymCalculators.loadPlatesWithInventory(
            targetTotal: activeDisplay,
            barWeight: barWeight,
            unit: unit,
            ownedPlateCounts: unit == .kg ? store.activePlace?.numericPlateCounts : nil
        )
        let maxDisplay = barWeight + (unit == .kg ? 240 : 495)

        NavigationStack {
            VStack(spacing: 22) {
                HStack(spacing: 20) {
                    Button {
                        targetDisplay = max(barWeight, activeDisplay - unit.step)
                        Haptics.selection()
                    } label: {
                        Image(systemName: "minus")
                            .font(.headline.weight(.bold))
                            .frame(width: 40, height: 40)
                            .background(Circle().fill(Color(.tertiarySystemFill)))
                    }
                    .buttonStyle(.plain)

                    VStack(spacing: 4) {
                        Text("\(GymMath.formatWeight(load.achievedTotal)) \(unit.label)")
                            .font(.system(size: 40, weight: .bold, design: .rounded))
                            .monospacedDigit()
                        Text("Bar \(GymMath.formatWeight(barWeight)) \(unit.label) · Each side")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                    }
                    .frame(minWidth: 150)

                    Button {
                        targetDisplay = min(maxDisplay, activeDisplay + unit.step)
                        Haptics.selection()
                    } label: {
                        Image(systemName: "plus")
                            .font(.headline.weight(.bold))
                            .frame(width: 40, height: 40)
                            .background(Circle().fill(Color(.tertiarySystemFill)))
                    }
                    .buttonStyle(.plain)
                }

                // Visual barbell sleeve & loaded plates per side
                ZStack(alignment: .leading) {
                    // Continuous steel bar sleeve
                    Capsule()
                        .fill(Color.secondary.opacity(0.45))
                        .frame(maxWidth: .infinity)
                        .frame(height: 16)
                    HStack(spacing: 5) {
                        // Inner collar ring
                        RoundedRectangle(cornerRadius: 3, style: .continuous)
                            .fill(Color.secondary.opacity(0.85))
                            .frame(width: 10, height: 34)
                            .padding(.leading, 18)

                        if load.perSide.isEmpty {
                            Text("Empty bar")
                                .font(.subheadline)
                                .foregroundStyle(.secondary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(Color(.tertiarySystemFill)))
                        } else {
                            ForEach(Array(load.perSide.enumerated()), id: \.offset) { _, p in
                                RoundedRectangle(cornerRadius: 6, style: .continuous)
                                    .fill(plateColor(p, unit: unit))
                                    .frame(width: 28, height: plateHeight(p, unit: unit))
                                    .overlay(
                                        Text(GymMath.formatWeight(p))
                                            .font(.caption2.weight(.bold))
                                            .foregroundStyle(.white)
                                            .rotationEffect(.degrees(-90))
                                    )
                            }
                        }
                        Spacer(minLength: 16)
                    }
                }
                .frame(height: 126)
                .padding(.horizontal, 4)

                VStack(spacing: 4) {
                    Slider(
                        value: Binding(
                            get: { activeDisplay },
                            set: { targetDisplay = $0 }
                        ),
                        in: barWeight...maxDisplay,
                        step: unit.step
                    )
                    .tint(QoreColors.strength)
                    HStack {
                        Text("\(GymMath.formatWeight(barWeight)) \(unit.label)")
                        Spacer()
                        Text("\(GymMath.formatWeight(maxDisplay)) \(unit.label)")
                    }
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(.secondary)
                }
                .padding(.horizontal)

                if load.remainder > 0.25 {
                    Text("Closest match is \(GymMath.formatWeight(load.achievedTotal)) \(unit.label) (\(GymMath.formatWeight(load.remainder)) \(unit.label) short).")
                        .font(.caption)
                        .foregroundStyle(.orange)
                        .multilineTextAlignment(.center)
                }
                Spacer()
            }
            .padding()
            .navigationTitle("Plate Calculator")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } }
            }
            .onAppear {
                if !initialized {
                    targetDisplay = snapped(GymMath.kgToDisplay(targetWeightKg, unit: unit), barWeight: barWeight, unit: unit)
                    initialized = true
                }
            }
        }
    }

    private func snapped(_ value: Double, barWeight: Double, unit: WeightUnit) -> Double {
        let clamped = max(barWeight, value)
        let steps = ((clamped - barWeight) / unit.step).rounded()
        return barWeight + steps * unit.step
    }

    private func plateHeight(_ w: Double, unit: WeightUnit) -> CGFloat {
        if unit == .kg {
            if w >= 20 { return 112 }
            if w >= 15 { return 96 }
            if w >= 10 { return 82 }
            if w >= 5 { return 66 }
            return 54
        } else {
            if w >= 45 { return 112 }
            if w >= 35 { return 98 }
            if w >= 25 { return 86 }
            if w >= 10 { return 70 }
            return 54
        }
    }

    private func plateColor(_ w: Double, unit: WeightUnit) -> Color {
        if w >= (unit == .kg ? 25 : 45) { return .red }
        if w >= (unit == .kg ? 20 : 35) { return .blue }
        if w >= (unit == .kg ? 15 : 25) { return .yellow }
        if w >= 10 { return .green }
        return .gray
    }
}
