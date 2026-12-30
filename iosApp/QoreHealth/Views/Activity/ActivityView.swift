import Charts
import SwiftUI

struct ActivityView: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveGymController.self) private var gym
    @Environment(LiveWorkoutController.self) private var workout
    @State private var range: TimeRange = .day
    @State private var selectedBarLabel: String?
    @State private var showQuickStepSheet = false
    @State private var showManualWorkoutSheet = false
    @State private var selectedWorkoutDetail: (session: WorkoutSession, detail: WorkoutDetail?)?

    private var windowRecords: [(dateIso: String, record: ActivityRecord?)] {
        HealthMath.activityCalendarWindow(activities: store.state.activities, endDateIso: store.todayIso, days: range.days)
    }

    private var last7: [(dateIso: String, record: ActivityRecord?)] {
        HealthMath.activityCalendarWindow(activities: store.state.activities, endDateIso: store.todayIso, days: 7)
    }

    private var sleepWeekMap: [String: SleepSession] {
        var map: [String: SleepSession] = [:]
        for s in store.state.sleepSessions { map[s.dateIso] = s }
        return map
    }

    private var totalSteps: Int {
        range == .day ? (store.todayActivity?.steps ?? 0) : windowRecords.reduce(0) { $0 + ($1.record?.steps ?? 0) }
    }

    private var totalDistance: Double {
        range == .day ? (store.todayActivity?.distanceMeters ?? 0) : windowRecords.reduce(0) { $0 + ($1.record?.distanceMeters ?? 0) }
    }

    private var totalCalories: Int {
        range == .day ? (store.todayActivity?.caloriesKcal ?? 0) : windowRecords.reduce(0) { $0 + ($1.record?.caloriesKcal ?? 0) }
    }

    private var totalActiveMin: Int {
        range == .day ? (store.todayActivity?.activeMinutes ?? 0) : windowRecords.reduce(0) { $0 + ($1.record?.activeMinutes ?? 0) }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 14) {
                    Picker("Range", selection: $range) {
                        ForEach(TimeRange.allCases) { r in Text(r.rawValue).tag(r) }
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: range) { _, _ in selectedBarLabel = nil }

                    // 1. Apple Fitness 7-Day Mini Rings Header
                    let stepGoal = max(1, store.state.goals.dailySteps)
                    let kcalGoal = max(1, store.state.goals.dailyCaloriesKcal)
                    let sleepGoal = max(1, store.state.goals.dailySleepMinutes)
                    MiniDayRingsRow(
                        days: last7.map { item in
                            MiniDayRingsRow.DayRing(
                                id: item.dateIso,
                                label: String(DateUtils.weekdayShort(iso: item.dateIso).prefix(1)),
                                stepsProgress: Double(item.record?.steps ?? 0) / Double(stepGoal),
                                energyProgress: Double(item.record?.caloriesKcal ?? 0) / Double(kcalGoal),
                                sleepProgress: Double(sleepWeekMap[item.dateIso]?.totalDurationMinutes ?? 0) / Double(sleepGoal),
                                isToday: item.dateIso == store.todayIso
                            )
                        }
                    )
                    .qoreCard(padding: 14, cornerRadius: 18)

                    // 2. Centered Signature Big Activity Ring
                    let days = Double(range == .day ? 1 : range.days)
                    VStack(spacing: 18) {
                        TripleActivityRingsView(
                            stepsProgress: Double(totalSteps) / max(1, Double(stepGoal) * days),
                            energyProgress: Double(totalCalories) / max(1, Double(kcalGoal) * days),
                            sleepProgress: Double(totalActiveMin) / max(1, Double(max(1, store.state.goals.dailyActiveMinutes)) * days),
                            lineWidth: 20,
                            gap: 24
                        )
                        .frame(width: 184, height: 184)

                        HStack(spacing: 0) {
                            metricColumn("Steps", value: DateUtils.formatSteps(totalSteps), color: QoreColors.steps)
                            Divider().frame(height: 28)
                            metricColumn("Energy", value: "\(DateUtils.formatSteps(totalCalories)) kcal", color: QoreColors.energy)
                            Divider().frame(height: 28)
                            metricColumn("Distance", value: GymMath.formatDistance(totalDistance, weightUnit: store.state.weightUnit), color: QoreColors.distance)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .qoreCard(padding: 20, cornerRadius: 20)

                    // 3. Steps Histogram Card (Apple Fitness colored header + clean chart)
                    VStack(alignment: .leading, spacing: 10) {
                        HStack(alignment: .firstTextBaseline) {
                            VStack(alignment: .leading, spacing: 1) {
                                Text("Steps")
                                    .font(.subheadline.weight(.semibold))
                                Text(DateUtils.formatSteps(selectedStepValue ?? totalSteps))
                                    .font(.system(size: 30, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                    .foregroundStyle(QoreColors.steps)
                            }
                            Spacer()
                            if let lbl = selectedBarLabel {
                                Button {
                                    selectedBarLabel = nil
                                } label: {
                                    Label(lbl, systemImage: "xmark")
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(QoreColors.steps)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(Capsule().fill(QoreColors.steps.opacity(0.14)))
                                }
                                .buttonStyle(.plain)
                            } else if store.personalBestSteps > 0 {
                                MetricPillBadge(text: "PB \(DateUtils.formatSteps(store.personalBestSteps))", systemImage: "trophy.fill", color: QoreColors.energy)
                            }
                        }
                        chartView
                            .frame(height: 175)
                    }
                    .qoreCard(padding: 16, cornerRadius: 18)

                    // 4. Workouts / Sessions Card
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Sessions")
                            .font(.title3.bold())
                            .padding(.horizontal, 2)

                        if store.state.workouts.isEmpty {
                            EmptyStateCard(
                                systemImage: "figure.run",
                                title: "No Sessions",
                                message: "Start a live workout or log one.",
                                actionTitle: "Start"
                            ) {
                                store.showWorkoutSetupSheet = true
                            }
                        } else {
                            VStack(spacing: 0) {
                                ForEach(Array(store.state.workouts.enumerated()), id: \.element.id) { idx, session in
                                    if idx > 0 { Divider().padding(.leading, 68) }
                                    let detail = store.state.workoutDetails[session.id]
                                    Button {
                                        selectedWorkoutDetail = (session, detail)
                                    } label: {
                                        sessionRow(session, detail: detail)
                                    }
                                    .buttonStyle(.plain)
                                }
                            }
                            .qoreCard(padding: 0, cornerRadius: 18)
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, (gym.session.isActive || workout.workout.isActive) ? QoreLayout.activeBannerBottomPadding : QoreLayout.tabBottomPadding)
            }
            .background(QoreColors.groupedBackground)
            .navigationTitle("Activity")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Menu {
                        Button("Start Live Workout", systemImage: "figure.run") { store.showWorkoutSetupSheet = true }
                        Button("Quick Add Steps", systemImage: "plus.forwardslash.minus") { showQuickStepSheet = true }
                        Button("Log Past Workout", systemImage: "square.and.pencil") { showManualWorkoutSheet = true }
                    } label: {
                        Image(systemName: "plus")
                    }
                    .accessibilityLabel("Log activity")
                }
            }
            .sheet(isPresented: $showQuickStepSheet) {
                QuickStepLogSheet().presentationDetents([.medium])
            }
            .sheet(isPresented: $showManualWorkoutSheet) {
                ManualWorkoutLogSheet()
            }
            .sheet(item: Binding(
                get: { selectedWorkoutDetail.map { WorkoutDetailWrapper(id: $0.session.id, session: $0.session, detail: $0.detail) } },
                set: { if $0 == nil { selectedWorkoutDetail = nil } }
            )) { wrapper in
                WorkoutSummarySheet(session: wrapper.session, detail: wrapper.detail)
            }
        }
    }

    private func metricColumn(_ label: String, value: String, color: Color) -> some View {
        VStack(spacing: 2) {
            Text(label)
                .font(.caption.weight(.medium))
                .foregroundStyle(.secondary)
            Text(value)
                .font(.headline.weight(.bold).monospacedDigit())
                .foregroundStyle(color)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
        }
        .frame(maxWidth: .infinity)
    }

    private var selectedStepValue: Int? {
        guard let label = selectedBarLabel else { return nil }
        if range == .day {
            return HealthMath.twoHourStepBuckets(store.todayActivity?.hourlyBreakdown ?? [])
                .first { "\($0.startHour)h" == label }?.steps
        }
        return windowRecords.first { DateUtils.shortMonthDay(iso: $0.dateIso) == label }?.record?.steps
    }

    @ViewBuilder
    private var chartView: some View {
        if range == .day {
            let buckets = HealthMath.twoHourStepBuckets(store.todayActivity?.hourlyBreakdown ?? [])
            if buckets.allSatisfy({ $0.steps == 0 }) {
                Text("No activity logged today.")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            } else {
                Chart(buckets, id: \.startHour) { b in
                    let lbl = "\(b.startHour)h"
                    let isSelected = selectedBarLabel == lbl
                    BarMark(x: .value("Hour", lbl), yStart: .value("Base", 0), yEnd: .value("Steps", max(0, b.steps)))
                        .cornerRadius(4)
                        .foregroundStyle(selectedBarLabel == nil || isSelected ? QoreColors.steps : QoreColors.steps.opacity(0.24))
                }
                .chartXSelection(value: $selectedBarLabel)
                .chartYAxis { AxisMarks(position: .leading) }
                .chartPlotStyle { plot in plot.clipped() }
            }
        } else {
            let goal = max(1, store.state.goals.dailySteps)
            Chart {
                RuleMark(y: .value("Goal", goal))
                    .foregroundStyle(QoreColors.steps.opacity(0.4))
                    .lineStyle(StrokeStyle(lineWidth: 1, dash: [4, 4]))
                ForEach(windowRecords, id: \.dateIso) { item in
                    let lbl = DateUtils.shortMonthDay(iso: item.dateIso)
                    let isSelected = selectedBarLabel == lbl
                    BarMark(x: .value("Day", lbl), yStart: .value("Base", 0), yEnd: .value("Steps", max(0, item.record?.steps ?? 0)))
                        .cornerRadius(4)
                        .foregroundStyle(
                            (selectedBarLabel != nil && !isSelected)
                                ? QoreColors.steps.opacity(0.24)
                                : (item.dateIso == store.todayIso ? QoreColors.lime : QoreColors.steps)
                        )
                }
            }
            .chartXSelection(value: $selectedBarLabel)
            .chartXAxis {
                if range == .month { AxisMarks(values: .stride(by: 5)) }
                else { AxisMarks() }
            }
            .chartYAxis { AxisMarks(position: .leading) }
            .chartPlotStyle { plot in plot.clipped() }
        }
    }

    private func sessionRow(_ session: WorkoutSession, detail: WorkoutDetail?) -> some View {
        let cat = WorkoutCategory(rawValue: session.category) ?? .other
        let pts = detail?.routePoints ?? []
        let tint: Color = cat.isOutdoor ? QoreColors.distance : QoreColors.strength

        return HStack(spacing: 12) {
            if pts.count >= 2 {
                RouteThumbnailView(points: pts, strokeColor: tint)
                    .frame(width: 44, height: 44)
            } else {
                QoreIconBadge(systemImage: cat.sfSymbol, tint: tint, size: 44, iconSize: 18, cornerRadius: 22)
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(session.title)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                Text(session.distanceMeters.map { GymMath.formatDistance($0, weightUnit: store.state.weightUnit) } ?? "\(session.durationMinutes) min")
                    .font(.title3.weight(.semibold).monospacedDigit())
                    .foregroundStyle(tint)
            }
            Spacer()
            VStack(alignment: .trailing, spacing: 2) {
                Text(DateUtils.shortMonthDay(epochMs: session.startEpochMs))
                    .font(.caption)
                    .foregroundStyle(.secondary)
                if let pace = detail?.avgPaceSecPerKm, pace > 0 {
                    Text(GymMath.formatPace(secPerKm: pace, weightUnit: store.state.weightUnit))
                        .font(.caption2.monospacedDigit())
                        .foregroundStyle(.tertiary)
                }
            }
            Image(systemName: "chevron.right")
                .font(.caption2.weight(.bold))
                .foregroundStyle(.tertiary)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .contentShape(Rectangle())
    }
}

private struct WorkoutDetailWrapper: Identifiable {
    let id: String
    let session: WorkoutSession
    let detail: WorkoutDetail?
}

struct QuickStepLogSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveGymController.self) private var gym
    @Environment(LiveWorkoutController.self) private var workout
    @Environment(\.dismiss) private var dismiss
    @State private var stepsText = "2500"

    var body: some View {
        NavigationStack {
            Form {
                Section("Step Count") {
                    LabeledContent("Steps") {
                        TextField("e.g. 2500", text: $stepsText)
                            .keyboardType(.numberPad)
                            .multilineTextAlignment(.trailing)
                            .monospacedDigit()
                    }
                    HStack {
                        ForEach([1_000, 2_500, 5_000], id: \.self) { preset in
                            Button("+\(DateUtils.formatSteps(preset))") { stepsText = "\(preset)" }
                                .buttonStyle(.bordered)
                                .controlSize(.small)
                        }
                    }
                }
            }
            .qoreNumericDoneToolbar()
            .navigationTitle("Quick Steps")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        if let val = Int(stepsText), val > 0 {
                            store.logManualSteps(steps: val)
                            Haptics.success()
                            dismiss()
                        }
                    }
                }
            }
        }
    }
}

struct ManualWorkoutLogSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveGymController.self) private var gym
    @Environment(LiveWorkoutController.self) private var workout
    @Environment(\.dismiss) private var dismiss
    @State private var category: WorkoutCategory = .run
    @State private var title = ""
    @State private var durationMin = 30
    @State private var distanceKmText = ""
    @State private var caloriesText = ""

    var body: some View {
        NavigationStack {
            Form {
                Section("Workout") {
                    Picker("Type", selection: $category) {
                        ForEach(WorkoutCategory.allCases) { c in
                            Label(c.displayName, systemImage: c.sfSymbol).tag(c)
                        }
                    }
                    TextField(category.displayName, text: $title)
                    Stepper("Duration: \(durationMin) min", value: $durationMin, in: 1...360, step: 5)
                }
                Section("Optional") {
                    if category.supportsDistance {
                        let dUnit = GymMath.distanceUnit(for: store.state.weightUnit).label
                        LabeledContent("Distance (\(dUnit))") {
                            TextField("0.0", text: $distanceKmText)
                                .keyboardType(.decimalPad)
                                .multilineTextAlignment(.trailing)
                                .monospacedDigit()
                        }
                    }
                    LabeledContent("Calories (kcal)") {
                        TextField("Optional", text: $caloriesText)
                            .keyboardType(.numberPad)
                            .multilineTextAlignment(.trailing)
                            .monospacedDigit()
                    }
                }
            }
            .qoreNumericDoneToolbar()
            .navigationTitle("Log Workout")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let distM = Double(distanceKmText.replacingOccurrences(of: ",", with: ".")).flatMap {
                            $0 > 0 ? GymMath.displayToMeters($0, weightUnit: store.state.weightUnit) : nil
                        }
                        let kcal = Int(caloriesText).flatMap { $0 > 0 ? $0 : nil }
                        let session = WorkoutSession(
                            id: "manual-\(DateUtils.nowEpochMs())",
                            title: title.trimmingCharacters(in: .whitespaces).isEmpty ? category.displayName : title,
                            category: category.rawValue,
                            startEpochMs: DateUtils.nowEpochMs(),
                            durationMinutes: durationMin,
                            distanceMeters: distM,
                            caloriesKcal: kcal,
                            timeZoneId: TimeZone.current.identifier,
                            source: .manual
                        )
                        store.logWorkout(session)
                        store.showToast("Workout logged")
                        Haptics.success()
                        dismiss()
                    }
                }
            }
        }
    }
}
