import Charts
import SwiftUI

struct WorkoutsView: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveGymController.self) private var gym

    @State private var tab: WorkoutsTab = .train
    @State private var mapMode: MuscleMapMode = .selectFocus
    @State private var selectedMuscles: Set<MuscleGroup> = []
    @State private var exerciseSearch = ""
    @State private var filterMuscle: MuscleGroup?
    @State private var showFavouritesOnly = false
    @State private var selectedExercise: ExerciseDef?
    @State private var showCreateRoutine = false
    @State private var showCreateExercise = false

    enum WorkoutsTab: String, CaseIterable, Identifiable {
        case train = "Train"
        case routines = "Routines"
        case exercises = "Exercises"
        case history = "History"
        var id: String { rawValue }
    }

    enum MuscleMapMode: String, CaseIterable, Identifiable {
        case selectFocus = "Select Focus"
        case trained7d = "Trained (7d)"
        var id: String { rawValue }
    }

    private var stats: GymProgressStats {
        GymMath.computeGymProgressStats(sessions: store.state.gymSessions)
    }

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("Section", selection: $tab) {
                    ForEach(WorkoutsTab.allCases) { t in Text(t.rawValue).tag(t) }
                }
                .pickerStyle(.segmented)
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
                .background(QoreColors.groupedBackground)

                ScrollView {
                    LazyVStack(spacing: 16) {
                        switch tab {
                        case .train: trainContent
                        case .routines: routinesContent
                        case .exercises: exercisesContent
                        case .history: historyContent
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 4)
                    .padding(.bottom, 96)
                }
            }
            .background(QoreColors.groupedBackground)
            .navigationTitle("Workouts")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    HStack(spacing: 8) {
                        Menu {
                            ForEach(EquipmentPlace.allCases) { place in
                                Button {
                                    store.state.equipmentPlace = place
                                    store.state.activePlaceId = nil
                                    store.save()
                                } label: {
                                    if store.state.equipmentPlace == place && store.state.activePlaceId == nil {
                                        Label(place.label, systemImage: "checkmark")
                                    } else {
                                        Text(place.label)
                                    }
                                }
                            }
                        } label: {
                            Image(systemName: "line.3.horizontal.decrease.circle")
                        }

                        Button(store.state.weightUnit.rawValue) {
                            store.state.weightUnit = (store.state.weightUnit == .kg) ? .lb : .kg
                            store.save()
                            Haptics.selection()
                        }
                        .font(.caption.weight(.bold))
                        .buttonStyle(.bordered)
                        .controlSize(.mini)
                    }
                }
            }
            .sheet(item: $selectedExercise) { ex in
                ExerciseDetailSheet(exercise: ex)
            }
            .sheet(isPresented: $showCreateRoutine) {
                RoutineEditorSheet()
            }
            .sheet(isPresented: $showCreateExercise) {
                CreateExerciseSheet()
            }
        }
    }

    // MARK: - Train Tab

    @ViewBuilder
    private var trainContent: some View {
        // Hero Ready to Train card
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                VStack(alignment: .leading, spacing: 4) {
                    Text(store.todayRoutine != nil ? "UP NEXT" : "READY TO TRAIN")
                        .font(.caption.weight(.bold))
                        .foregroundStyle(QoreColors.strength)
                    Text(store.todayRoutine?.name ?? "Strength Session")
                        .font(.title2.bold())
                    Text(store.todayRoutine.map { "\($0.exercises.count) exercises · \(store.state.trainingScheduleMode.label)" } ?? "Pick muscles below or start fresh")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "dumbbell.fill")
                    .font(.title2)
                    .foregroundStyle(QoreColors.strength)
                    .frame(width: 50, height: 50)
                    .background(Circle().fill(QoreColors.strength.opacity(0.14)))
            }

            HStack(spacing: 10) {
                if let routine = store.todayRoutine {
                    Button {
                        gym.startRoutine(routine)
                    } label: {
                        Label("Start \(routine.name)", systemImage: "play.fill")
                            .font(.headline)
                            .foregroundStyle(QoreColors.onLime)
                            .frame(maxWidth: .infinity)
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(QoreColors.lime)
                    .controlSize(.large)
                }
                Button {
                    gym.startEmptySession()
                } label: {
                    Label(store.todayRoutine == nil ? "Start Empty Session" : "Empty", systemImage: "plus")
                        .font(.subheadline.weight(.semibold))
                        .frame(maxWidth: store.todayRoutine == nil ? .infinity : nil)
                }
                .buttonStyle(.bordered)
                .controlSize(.large)
            }
        }
        .qoreCard(padding: 18, cornerRadius: 20)

        // Weekly Dots Strip
        HStack {
            ForEach(Weekday.allCases) { day in
                let active = stats.activeWeekdaysThisWeek.contains(day)
                let isToday = day == Weekday.from(date: Date())
                VStack(spacing: 6) {
                    Text(day.singleLetter)
                        .font(.caption2.weight(isToday ? .bold : .medium))
                        .foregroundStyle(isToday ? QoreColors.strength : .secondary)
                    Circle()
                        .fill(active ? QoreColors.lime : Color(.tertiarySystemFill))
                        .frame(width: 24, height: 24)
                        .overlay(
                            Circle()
                                .stroke(isToday ? QoreColors.strength : .clear, lineWidth: 2)
                        )
                        .overlay(
                            Image(systemName: "checkmark")
                                .font(.caption2.weight(.bold))
                                .foregroundStyle(QoreColors.onLime)
                                .opacity(active ? 1 : 0)
                        )
                }
                .frame(maxWidth: .infinity)
            }
        }
        .qoreCard(padding: 14, cornerRadius: 18)

        // Goal selector + tailored recommendation (strictly equipment-filtered)
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Training Goal")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(.secondary)
                Spacer()
                if store.state.manualTrainingGoal != nil {
                    Button("Auto") {
                        store.state.manualTrainingGoal = nil
                        store.save()
                        Haptics.selection()
                    }
                    .font(.caption.weight(.semibold))
                }
            }
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(BodyTrainingGoal.allCases) { g in
                        let selected = (store.state.manualTrainingGoal ?? store.workoutRecommendation()?.goal) == g
                        Button {
                            store.state.manualTrainingGoal = g
                            store.save()
                            Haptics.selection()
                        } label: {
                            Text(g.label)
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(selected ? QoreColors.onLime : .primary)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(selected ? QoreColors.lime : Color(.tertiarySystemFill)))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            if let rec = store.workoutRecommendation() {
                VStack(alignment: .leading, spacing: 3) {
                    Text(rec.headline)
                        .font(.subheadline.weight(.semibold))
                    Text(rec.summary)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    if let rName = rec.recommendedRoutineName {
                        Text("Best fit: \(rName)")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(QoreColors.strength)
                    }
                }
            }
        }
        .qoreCard(padding: 14, cornerRadius: 18)

        // Cardio quick launch
        Button {
            store.showWorkoutSetupSheet = true
        } label: {
            HStack(spacing: 12) {
                Image(systemName: "figure.run")
                    .font(.headline)
                    .foregroundStyle(QoreColors.distance)
                    .frame(width: 38, height: 38)
                    .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(QoreColors.distance.opacity(0.14)))
                VStack(alignment: .leading, spacing: 2) {
                    Text("Cardio & GPS Workout")
                        .font(.headline)
                        .foregroundStyle(.primary)
                    Text("Run, walk, hike, ride, or swim")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "chevron.right").foregroundStyle(.tertiary)
            }
            .qoreCard(padding: 14, cornerRadius: 18)
        }
        .buttonStyle(.plain)

        // Interactive Muscle Map
        Picker("Map Mode", selection: $mapMode) {
            ForEach(MuscleMapMode.allCases) { m in Text(m.rawValue).tag(m) }
        }
        .pickerStyle(.segmented)

        MuscleMapView(
            selectedMuscles: selectedMuscles,
            onToggleMuscle: { m in
                if selectedMuscles.contains(m) { selectedMuscles.remove(m) } else { selectedMuscles.insert(m) }
            },
            heatLoad: mapMode == .trained7d ? GymMath.computeMuscleSetLoadLast7Days(sessions: store.state.gymSessions) : nil
        )

        if mapMode == .selectFocus && !selectedMuscles.isEmpty {
            let picks = GymMath.buildMuscleFocusExercises(
                selectedMuscles: selectedMuscles,
                catalog: store.allExercises,
                allowedEquipment: store.activeEquipmentFilter
            )
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text(selectedMuscles.map(\.displayName).sorted().joined(separator: " · "))
                        .font(.subheadline.weight(.semibold))
                    Spacer()
                    Button("Clear") { selectedMuscles.removeAll() }
                        .font(.caption)
                }
                Button {
                    gym.startFocusSession(muscles: selectedMuscles, exercises: picks)
                    selectedMuscles.removeAll()
                } label: {
                    Label("Start \(picks.count)-Exercise Focus Session", systemImage: "play.fill")
                        .foregroundStyle(QoreColors.onLime)
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .tint(QoreColors.lime)
            }
            .qoreCard(padding: 14, cornerRadius: 18)
        }

        // Weekly stats strip
        HStack(spacing: 10) {
            kpiCard("Sessions", value: "\(stats.weeklySessions)", tint: QoreColors.strength)
            kpiCard("Sets", value: "\(stats.weeklySets)", tint: QoreColors.distance)
            kpiCard("Volume", value: GymMath.formatVolumeShort(stats.weeklyVolumeKg, unit: store.state.weightUnit), tint: QoreColors.energy)
            kpiCard("PRs", value: "\(stats.weeklyPrs)", tint: QoreColors.heart)
        }
    }

    // MARK: - Routines Tab

    @ViewBuilder
    private var routinesContent: some View {
        HStack {
            Picker("Schedule", selection: Binding(
                get: { store.state.trainingScheduleMode },
                set: { store.state.trainingScheduleMode = $0; store.save() }
            )) {
                ForEach(TrainingScheduleMode.allCases) { m in Text(m.label).tag(m) }
            }
            .pickerStyle(.segmented)

            Button {
                showCreateRoutine = true
            } label: {
                Image(systemName: "plus.circle.fill")
                    .font(.title2)
            }
        }

        if store.state.trainingScheduleMode == .fixedWeek {
            VStack(alignment: .leading, spacing: 8) {
                Text("Weekly Plan")
                    .sectionHeaderStyle()
                ForEach(Weekday.allCases) { day in
                    HStack {
                        Text(day.shortLabel)
                            .font(.subheadline.weight(.semibold))
                            .frame(width: 44, alignment: .leading)
                        Picker(day.shortLabel, selection: Binding(
                            get: { store.state.weeklyPlan[day] ?? "" },
                            set: { newVal in
                                store.state.weeklyPlan[day] = newVal.isEmpty ? nil : newVal
                                store.save()
                            }
                        )) {
                            Text("Rest day").tag("")
                            ForEach(store.state.routines) { r in
                                Text(r.name).tag(r.id)
                            }
                        }
                        .labelsHidden()
                        Spacer()
                    }
                    .padding(.vertical, 2)
                }
            }
            .qoreCard(padding: 14, cornerRadius: 18)
        }

        ForEach(store.state.routines) { routine in
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(routine.folder.uppercased())
                        .font(.caption2.weight(.bold))
                        .foregroundStyle(.secondary)
                    Text(routine.name)
                        .font(.headline)
                    Text("\(routine.exercises.count) exercises")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Button {
                    gym.startRoutine(routine)
                } label: {
                    Image(systemName: "play.fill")
                        .font(.subheadline)
                        .foregroundStyle(QoreColors.onLime)
                }
                .buttonStyle(.borderedProminent)
                .tint(QoreColors.lime)
                .controlSize(.small)
                .clipShape(Circle())
            }
            .qoreCard(padding: 14, cornerRadius: 16)
            .contextMenu {
                Button("Delete Routine", systemImage: "trash", role: .destructive) {
                    store.deleteRoutine(routine.id)
                }
            }
        }
    }

    // MARK: - Exercises Tab

    @ViewBuilder
    private var exercisesContent: some View {
        HStack(spacing: 8) {
            HStack {
                Image(systemName: "magnifyingglass").foregroundStyle(.secondary)
                TextField("Search \(store.allExercises.count) exercises", text: $exerciseSearch)
                if !exerciseSearch.isEmpty {
                    Button { exerciseSearch = "" } label: {
                        Image(systemName: "xmark.circle.fill").foregroundStyle(.secondary)
                    }
                }
            }
            .padding(10)
            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))

            Button {
                showFavouritesOnly.toggle()
            } label: {
                Image(systemName: showFavouritesOnly ? "star.fill" : "star")
                    .foregroundStyle(showFavouritesOnly ? .yellow : .secondary)
                    .padding(10)
                    .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            }

            Button {
                showCreateExercise = true
            } label: {
                Image(systemName: "plus")
                    .padding(10)
                    .background(QoreColors.strength.opacity(0.14), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
            }
        }

        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                muscleChip("All", isSelected: filterMuscle == nil) { filterMuscle = nil }
                ForEach(MuscleGroup.allCases) { m in
                    muscleChip(m.displayName, isSelected: filterMuscle == m) {
                        filterMuscle = (filterMuscle == m) ? nil : m
                    }
                }
            }
        }

        let filtered = store.allExercises.filter { ex in
            if showFavouritesOnly && !store.state.favouriteExerciseIds.contains(ex.id) { return false }
            if let fm = filterMuscle, ex.primaryMuscle != fm { return false }
            if let eq = store.activeEquipmentFilter, !eq.contains(ex.equipment) { return false }
            if !exerciseSearch.isEmpty && !ex.name.localizedCaseInsensitiveContains(exerciseSearch) { return false }
            return true
        }

        Text("\(filtered.count) exercises offline")
            .font(.caption)
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 4)

        ForEach(filtered.prefix(80)) { ex in
            Button {
                selectedExercise = ex
            } label: {
                HStack(spacing: 12) {
                    ExerciseArtView(exerciseName: ex.name, equipment: ex.equipment, animate: false, cornerRadius: 12)
                        .frame(width: 52, height: 52)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(ex.name)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.primary)
                            .lineLimit(1)
                        Text("\(ex.primaryMuscle.displayName) · \(ex.equipment.displayName)\(ex.level.isEmpty ? "" : " · \(ex.level)")")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    if store.state.favouriteExerciseIds.contains(ex.id) {
                        Image(systemName: "star.fill")
                            .font(.caption)
                            .foregroundStyle(.yellow)
                    }
                    Image(systemName: "chevron.right")
                        .font(.caption)
                        .foregroundStyle(.tertiary)
                }
                .qoreCard(padding: 10, cornerRadius: 16)
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: - History Tab

    @ViewBuilder
    private var historyContent: some View {
        // 12-week Consistency Heatmap (14 × 6 = 84 days)
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("12-Week Consistency")
                    .font(.headline)
                Spacer()
                Text("\(stats.streakDays)d streak")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(QoreColors.strength)
            }
            consistencyHeatmap
            HStack(spacing: 5) {
                Spacer()
                Text("Less").font(.caption2).foregroundStyle(.secondary)
                ForEach([0, 1, 2, 3], id: \.self) { tier in
                    RoundedRectangle(cornerRadius: 2.5, style: .continuous)
                        .fill(tier == 0 ? Color(.tertiarySystemFill) : QoreColors.strength.opacity(tier == 1 ? 0.36 : (tier == 2 ? 0.68 : 1.0)))
                        .frame(width: 10, height: 10)
                }
                Text("More").font(.caption2).foregroundStyle(.secondary)
            }
        }
        .qoreCard(padding: 14, cornerRadius: 18)

        if store.state.gymSessions.isEmpty {
            EmptyStateCard(
                systemImage: "clock.arrow.circlepath",
                title: "No Strength History Yet",
                message: "Completed strength sessions, volume, and PRs will appear here automatically."
            )
        } else {
            ForEach(store.state.gymSessions) { s in
                VStack(alignment: .leading, spacing: 8) {
                    HStack {
                        Text(s.title).font(.headline)
                        Spacer()
                        Text(DateUtils.shortMonthDay(epochMs: s.startedAtEpochMs))
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    HStack(spacing: 12) {
                        Label("\(s.durationMinutes)m", systemImage: "clock")
                        Label("\(s.totalSets) sets", systemImage: "checkmark.circle")
                        Label(GymMath.formatVolumeShort(s.totalVolumeKg, unit: store.state.weightUnit), systemImage: "scalemass")
                        if s.prCount > 0 {
                            Label("\(s.prCount) PR", systemImage: "trophy.fill")
                                .foregroundStyle(QoreColors.energy)
                        }
                    }
                    .font(.caption)
                    .foregroundStyle(.secondary)
                }
                .qoreCard(padding: 14, cornerRadius: 16)
            }
        }
    }

    private var consistencyHeatmap: some View {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let totalDays = 14 * 6 // 12 weeks matching 14 grid columns cleanly
        let days = (0..<totalDays).reversed().compactMap { offset -> String? in
            guard let d = cal.date(byAdding: .day, value: -offset, to: today) else { return nil }
            return DateUtils.isoDateString(from: d)
        }
        return LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 14), spacing: 4) {
            ForEach(days, id: \.self) { iso in
                let tier = stats.dailyIntensityMap[iso] ?? 0
                RoundedRectangle(cornerRadius: 3, style: .continuous)
                    .fill(tier == 0 ? Color(.tertiarySystemFill) : QoreColors.strength.opacity(tier == 1 ? 0.36 : (tier == 2 ? 0.68 : 1.0)))
                    .aspectRatio(1, contentMode: .fit)
            }
        }
    }

    private func muscleChip(_ label: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(label)
                .font(.caption.weight(.semibold))
                .foregroundStyle(isSelected ? QoreColors.onLime : .primary)
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(Capsule().fill(isSelected ? QoreColors.lime : Color(.secondarySystemGroupedBackground)))
        }
        .buttonStyle(.plain)
    }

    private func kpiCard(_ title: String, value: String, tint: Color) -> some View {
        VStack(spacing: 3) {
            Text(value).font(.headline.monospacedDigit()).foregroundStyle(tint)
            Text(title).font(.caption2).foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
        .qoreCard(padding: 10, cornerRadius: 14)
    }
}

struct ExerciseDetailSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    let exercise: ExerciseDef

    var body: some View {
        let stats = GymMath.computeExerciseStats(exerciseId: exercise.id, sessions: store.state.gymSessions, unit: store.state.weightUnit)
        let points = GymMath.computeExerciseHistoryPoints(exerciseId: exercise.id, sessions: store.state.gymSessions, unit: store.state.weightUnit)
        let hint = GymMath.suggestNextProgression(exerciseId: exercise.id, sessions: store.state.gymSessions, unit: store.state.weightUnit)
        let isFav = store.state.favouriteExerciseIds.contains(exercise.id)

        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    ExerciseArtView(exerciseName: exercise.name, equipment: exercise.equipment, animate: true, cornerRadius: 20)
                        .frame(height: 210)

                    HStack {
                        MetricPillBadge(text: exercise.primaryMuscle.displayName, color: QoreColors.strength)
                        MetricPillBadge(text: exercise.equipment.displayName, color: QoreColors.distance)
                        if !exercise.level.isEmpty {
                            MetricPillBadge(text: exercise.level, color: .secondary)
                        }
                    }

                    if let hint {
                        VStack(alignment: .leading, spacing: 4) {
                            Label("Next Target", systemImage: "arrow.up.right.circle.fill")
                                .font(.caption.weight(.bold))
                                .foregroundStyle(QoreColors.steps)
                            Text(hint.headline).font(.headline)
                            Text(hint.detail).font(.footnote).foregroundStyle(.secondary)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .qoreCard(padding: 14, cornerRadius: 16)
                    }

                    if points.count >= 2 {
                        let vals = points.map { GymMath.kgToDisplay($0.bestEstimated1RmKg, unit: store.state.weightUnit) }
                        let minY = max(0, (vals.min() ?? 0) - 5)
                        let maxY = (vals.max() ?? 100) + 5
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Estimated 1RM Curve").font(.headline)
                            Chart(points) { pt in
                                let val = GymMath.kgToDisplay(pt.bestEstimated1RmKg, unit: store.state.weightUnit)
                                let dt = DateUtils.date(fromEpochMs: pt.epochMs)
                                AreaMark(
                                    x: .value("Date", dt),
                                    yStart: .value("Base", minY),
                                    yEnd: .value("1RM", val)
                                )
                                .foregroundStyle(LinearGradient(colors: [QoreColors.strength.opacity(0.28), .clear], startPoint: .top, endPoint: .bottom))
                                LineMark(
                                    x: .value("Date", dt),
                                    y: .value("1RM", val)
                                )
                                .foregroundStyle(QoreColors.strength)
                                .symbol(Circle())
                            }
                            .chartYScale(domain: minY...maxY)
                            .frame(height: 160)
                        }
                        .qoreCard(padding: 14, cornerRadius: 16)
                    } else if let best = stats.bestEstimated1RmKg {
                        HStack {
                            Text("Best Est. 1RM").foregroundStyle(.secondary)
                            Spacer()
                            Text(GymMath.formatWeightWithUnit(best, unit: store.state.weightUnit)).bold().monospacedDigit()
                        }
                        .qoreCard(padding: 14, cornerRadius: 16)
                    }

                    if !exercise.instructions.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Instructions").font(.headline)
                            ForEach(Array(exercise.instructions.enumerated()), id: \.offset) { idx, step in
                                HStack(alignment: .top, spacing: 10) {
                                    Text("\(idx + 1)")
                                        .font(.caption.weight(.bold))
                                        .foregroundStyle(QoreColors.onLime)
                                        .frame(width: 22, height: 22)
                                        .background(Circle().fill(QoreColors.lime))
                                    Text(step).font(.subheadline)
                                }
                            }
                        }
                        .qoreCard(padding: 14, cornerRadius: 16)
                    } else if !exercise.cue.isEmpty {
                        VStack(alignment: .leading, spacing: 6) {
                            Text("Form Cue").font(.headline)
                            Text(exercise.cue).font(.subheadline).foregroundStyle(.secondary)
                        }
                        .qoreCard(padding: 14, cornerRadius: 16)
                    }
                }
                .padding(16)
            }
            .background(QoreColors.groupedBackground)
            .navigationTitle(exercise.name)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        store.toggleFavouriteExercise(exercise.id)
                        Haptics.selection()
                    } label: {
                        Image(systemName: isFav ? "star.fill" : "star")
                            .foregroundStyle(isFav ? .yellow : .primary)
                    }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
    }
}

struct RoutineEditorSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var folder = "Custom"
    @State private var selectedIds: [String] = []
    @State private var search = ""

    var body: some View {
        NavigationStack {
            Form {
                Section("Routine Info") {
                    TextField("Name (e.g. Upper A)", text: $name)
                    TextField("Folder", text: $folder)
                }
                Section("Selected (\(selectedIds.count))") {
                    ForEach(selectedIds, id: \.self) { id in
                        if let ex = store.allExercises.first(where: { $0.id == id }) {
                            HStack {
                                Text(ex.name)
                                Spacer()
                                Button {
                                    selectedIds.removeAll { $0 == id }
                                } label: {
                                    Image(systemName: "minus.circle.fill").foregroundStyle(.red)
                                }
                            }
                        }
                    }
                }
                Section("Add Exercises") {
                    TextField("Search exercises", text: $search)
                    let matches = store.allExercises.filter {
                        search.isEmpty || $0.name.localizedCaseInsensitiveContains(search)
                    }.prefix(25)
                    ForEach(Array(matches)) { ex in
                        Button {
                            if !selectedIds.contains(ex.id) { selectedIds.append(ex.id) }
                        } label: {
                            HStack {
                                VStack(alignment: .leading) {
                                    Text(ex.name).foregroundStyle(.primary)
                                    Text(ex.primaryMuscle.displayName).font(.caption).foregroundStyle(.secondary)
                                }
                                Spacer()
                                Image(systemName: selectedIds.contains(ex.id) ? "checkmark.circle.fill" : "plus.circle")
                            }
                        }
                    }
                }
            }
            .navigationTitle("New Routine")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let routine = RoutineDef(
                            id: "routine-\(DateUtils.nowEpochMs())",
                            name: name.trimmingCharacters(in: .whitespaces).isEmpty ? "Custom Routine" : name,
                            folder: folder.isEmpty ? "Custom" : folder,
                            exercises: selectedIds.map { RoutineExerciseTarget(exerciseId: $0) }
                        )
                        store.saveRoutine(routine)
                        Haptics.success()
                        dismiss()
                    }
                    .disabled(selectedIds.isEmpty)
                }
            }
        }
    }
}

struct CreateExerciseSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var muscle: MuscleGroup = .chest
    @State private var equipment: EquipmentType = .dumbbell
    @State private var cue = ""

    var body: some View {
        NavigationStack {
            Form {
                Section("Exercise") {
                    TextField("Name", text: $name)
                    Picker("Primary Muscle", selection: $muscle) {
                        ForEach(MuscleGroup.allCases) { m in Text(m.displayName).tag(m) }
                    }
                    Picker("Equipment", selection: $equipment) {
                        ForEach(EquipmentType.allCases) { e in Text(e.displayName).tag(e) }
                    }
                    TextField("Form cue (optional)", text: $cue)
                }
            }
            .navigationTitle("New Exercise")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Create") {
                        let ex = ExerciseDef(
                            id: "custom-\(DateUtils.nowEpochMs())",
                            name: name.trimmingCharacters(in: .whitespaces),
                            primaryMuscle: muscle,
                            equipment: equipment,
                            cue: cue,
                            isCustom: true
                        )
                        store.addCustomExercise(ex)
                        dismiss()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespaces).isEmpty)
                }
            }
        }
    }
}
