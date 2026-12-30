import Charts
import SwiftUI

struct ActivityView: View {
    @Environment(QoreStore.self) private var store
    @State private var range: TimeRange = .day
    @State private var selectedBarLabel: String?
    @State private var showQuickStepSheet = false
    @State private var showManualWorkoutSheet = false
    @State private var selectedWorkoutDetail: (session: WorkoutSession, detail: WorkoutDetail?)?

    private var windowRecords: [(dateIso: String, record: ActivityRecord?)] {
        HealthMath.activityCalendarWindow(activities: store.state.activities, endDateIso: store.todayIso, days: range.days)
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
                LazyVStack(spacing: 16) {
                    Picker("Range", selection: $range) {
                        ForEach(TimeRange.allCases) { r in
                            Text(r.rawValue).tag(r)
                        }
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: range) { _, _ in selectedBarLabel = nil }

                    // 1. Hero Ring & Daily Breakdown Showcase
                    activitySummaryHero

                    // 2. Interactive Gradient Chart Card
                    VStack(alignment: .leading, spacing: 12) {
                        HStack(alignment: .firstTextBaseline) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(DateUtils.formatSteps(selectedStepValue ?? totalSteps))
                                    .font(.system(size: 32, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                    .contentTransition(.numericText())
                                Text(selectedBarLabel.map { "\($0) selection" } ?? (range == .day ? "steps today" : "steps over \(range.days) days"))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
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
                                MetricPillBadge(
                                    text: "PB \(DateUtils.formatSteps(store.personalBestSteps))",
                                    systemImage: "trophy.fill",
                                    color: QoreColors.energy
                                )
                            }
                        }

                        chartView
                            .frame(height: 190)
                    }
                    .qoreCard(padding: 18, cornerRadius: 22)

                    // 3. 7-Day Goal Streak Strip
                    let last7 = HealthMath.activityCalendarWindow(activities: store.state.activities, endDateIso: store.todayIso, days: 7)
                    let goal = max(1, store.state.goals.dailySteps)
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Label("7-Day Consistency", systemImage: "flame.fill")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(.primary)
                            Spacer()
                            let hitCount = last7.filter { ($0.record?.steps ?? 0) >= goal }.count
                            Text("\(hitCount) / 7 goals")
                                .font(.caption.weight(.semibold).monospacedDigit())
                                .foregroundStyle(QoreColors.steps)
                        }
                        WeeklyStreakStrip(
                            days: last7.map { (String(DateUtils.weekdayShort(iso: $0.dateIso).prefix(1)), ($0.record?.steps ?? 0) >= goal, $0.dateIso == store.todayIso) },
                            activeTint: QoreColors.steps,
                            activeInk: .white
                        )
                    }
                    .qoreCard(padding: 16, cornerRadius: 20)

                    // 4. Workout History with Route Thumbnails
                    VStack(alignment: .leading, spacing: 10) {
                        HStack {
                            Text("Workouts")
                                .font(.title3.bold())
                            Spacer()
                            if !store.state.workouts.isEmpty {
                                Text("\(store.state.workouts.count)")
                                    .font(.caption.weight(.bold).monospacedDigit())
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .padding(.horizontal, 4)

                        if store.state.workouts.isEmpty {
                            EmptyStateCard(
                                systemImage: "figure.run",
                                title: "No Workouts Yet",
                                message: "Start a live Cardio & GPS workout or log a past session.",
                                actionTitle: "Start Workout"
                            ) {
                                store.showWorkoutSetupSheet = true
                            }
                        } else {
                            ForEach(store.state.workouts) { session in
                                let detail = store.state.workoutDetails[session.id]
                                Button {
                                    selectedWorkoutDetail = (session, detail)
                                } label: {
                                    workoutCard(session, detail: detail)
                                }
                                .buttonStyle(QorePressButtonStyle())
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 108)
            }
            .background(QoreCanvasBackground(tint: QoreColors.steps))
            .navigationTitle("Activity")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Menu {
                        Button("Start Live Workout", systemImage: "figure.run") {
                            store.showWorkoutSetupSheet = true
                        }
                        Button("Quick Add Steps", systemImage: "plus.forwardslash.minus") {
                            showQuickStepSheet = true
                        }
                        Button("Log Past Workout", systemImage: "square.and.pencil") {
                            showManualWorkoutSheet = true
                        }
                    } label: {
                        Image(systemName: "plus")
                    }
                }
            }
            .sheet(isPresented: $showQuickStepSheet) {
                QuickStepLogSheet()
                    .presentationDetents([.medium])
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

    private var activitySummaryHero: some View {
        let days = Double(range == .day ? 1 : range.days)
        let stepsFrac = Double(totalSteps) / max(1, Double(store.state.goals.dailySteps) * days)
        let energyFrac = Double(totalCalories) / max(1, Double(store.state.goals.dailyCaloriesKcal) * days)
        let activeFrac = Double(totalActiveMin) / max(1, Double(max(1, store.state.goals.dailyActiveMinutes)) * days)

        return HStack(spacing: 18) {
            TripleActivityRingsView(
                stepsProgress: stepsFrac,
                energyProgress: energyFrac,
                sleepProgress: activeFrac,
                lineWidth: 10.5,
                gap: 13
            )
            .frame(width: 104, height: 104)

            VStack(spacing: 10) {
                breakdownBar(label: "Distance", value: DateUtils.formatDistanceKm(totalDistance), frac: min(1.0, totalDistance / (6000.0 * days)), color: QoreColors.distance)
                breakdownBar(label: "Energy", value: "\(DateUtils.formatSteps(totalCalories)) kcal", frac: min(1.0, energyFrac), color: QoreColors.energy)
                breakdownBar(label: "Active", value: "\(totalActiveMin) min", frac: min(1.0, activeFrac), color: QoreColors.steps)
            }
        }
        .qoreHeroCard(tint: QoreColors.steps, padding: 18, cornerRadius: 24)
    }

    private func breakdownBar(label: String, value: String, frac: Double, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(label)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
                Spacer()
                Text(value)
                    .font(.caption.weight(.bold).monospacedDigit())
                    .foregroundStyle(.primary)
            }
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(color.opacity(0.16))
                    Capsule().fill(LinearGradient(colors: [color.opacity(0.75), color], startPoint: .leading, endPoint: .trailing))
                        .frame(width: max(6, geo.size.width * min(1, max(0, frac))))
                }
            }
            .frame(height: 6)
        }
    }

    private var selectedStepValue: Int? {
        guard let label = selectedBarLabel else { return nil }
        if range == .day {
            return HealthMath.twoHourStepBuckets(store.todayActivity?.hourlyBreakdown ?? [])
                .first { "\($0.startHour)h" == label }?.steps
        }
        return windowRecords
            .first { DateUtils.shortMonthDay(iso: $0.dateIso) == label }?.record?.steps
    }

    @ViewBuilder
    private var chartView: some View {
        if range == .day {
            let buckets = HealthMath.twoHourStepBuckets(store.todayActivity?.hourlyBreakdown ?? [])
            Chart(buckets, id: \.startHour) { b in
                let lbl = "\(b.startHour)h"
                let isSelected = selectedBarLabel == lbl
                BarMark(
                    x: .value("Hour", lbl),
                    y: .value("Steps", b.steps)
                )
                .cornerRadius(6)
                .foregroundStyle(
                    selectedBarLabel == nil || isSelected
                        ? AnyShapeStyle(LinearGradient(colors: [QoreColors.lime, QoreColors.steps], startPoint: .top, endPoint: .bottom))
                        : AnyShapeStyle(QoreColors.steps.opacity(0.24))
                )
            }
            .chartXSelection(value: $selectedBarLabel)
            .chartYAxis { AxisMarks(position: .leading) }
        } else {
            let goal = max(1, store.state.goals.dailySteps)
            Chart {
                RuleMark(y: .value("Goal", goal))
                    .foregroundStyle(QoreColors.steps.opacity(0.45))
                    .lineStyle(StrokeStyle(lineWidth: 1, dash: [4, 4]))

                ForEach(windowRecords, id: \.dateIso) { item in
                    let lbl = DateUtils.shortMonthDay(iso: item.dateIso)
                    let isSelected = selectedBarLabel == lbl
                    BarMark(
                        x: .value("Day", lbl),
                        y: .value("Steps", item.record?.steps ?? 0)
                    )
                    .cornerRadius(5)
                    .foregroundStyle(
                        (selectedBarLabel != nil && !isSelected)
                            ? AnyShapeStyle(QoreColors.steps.opacity(0.24))
                            : (item.dateIso == store.todayIso
                               ? AnyShapeStyle(LinearGradient(colors: [QoreColors.lime, QoreColors.steps], startPoint: .top, endPoint: .bottom))
                               : AnyShapeStyle(QoreColors.steps.opacity(0.68)))
                    )
                }
            }
            .chartXSelection(value: $selectedBarLabel)
            .chartXAxis {
                if range == .month {
                    AxisMarks(values: .stride(by: 5))
                } else {
                    AxisMarks()
                }
            }
            .chartYAxis { AxisMarks(position: .leading) }
        }
    }

    private func workoutCard(_ session: WorkoutSession, detail: WorkoutDetail?) -> some View {
        let cat = WorkoutCategory(rawValue: session.category) ?? .other
        let pts = detail?.routePoints ?? []
        let tint: Color = cat.isOutdoor ? QoreColors.distance : QoreColors.strength

        return HStack(spacing: 13) {
            if pts.count >= 2 {
                RouteThumbnailView(points: pts, strokeColor: tint)
                    .frame(width: 58, height: 58)
            } else {
                QoreIconBadge(systemImage: cat.sfSymbol, tint: tint, size: 52, iconSize: 21, cornerRadius: 14)
            }

            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(session.title)
                        .font(.headline)
                        .foregroundStyle(.primary)
                        .lineLimit(1)
                    Spacer()
                    Text(DateUtils.shortMonthDay(epochMs: session.startEpochMs))
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                HStack(spacing: 8) {
                    MetricPillBadge(text: "\(session.durationMinutes) min", color: tint)
                    if let d = session.distanceMeters, d > 0 {
                        Text(DateUtils.formatDistanceKm(d))
                            .font(.caption.weight(.semibold).monospacedDigit())
                            .foregroundStyle(.secondary)
                    }
                    if let pace = detail?.avgPaceSecPerKm, pace > 0 {
                        Text("\(HealthMath.formatPace(pace))/km")
                            .font(.caption.monospacedDigit())
                            .foregroundStyle(.tertiary)
                    }
                }
            }
            Image(systemName: "chevron.right")
                .font(.caption.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
        .qoreCard(padding: 13, cornerRadius: 18)
    }
}

private struct WorkoutDetailWrapper: Identifiable {
    let id: String
    let session: WorkoutSession
    let detail: WorkoutDetail?
}

struct QuickStepLogSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @State private var stepsText = "2500"

    var body: some View {
        NavigationStack {
            Form {
                Section("Add Steps") {
                    TextField("Steps", text: $stepsText)
                        .keyboardType(.numberPad)
                    HStack {
                        ForEach([1_000, 2_500, 5_000], id: \.self) { preset in
                            Button("+\(DateUtils.formatSteps(preset))") {
                                stepsText = "\(preset)"
                            }
                            .buttonStyle(.bordered)
                            .controlSize(.small)
                        }
                    }
                }
                Section {
                    Text("Manual steps are stored separately and combined cleanly with wearable or Apple Health totals.")
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
            }
            .navigationTitle("Quick Add Steps")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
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
                Section("Optional Metrics") {
                    if category.supportsDistance {
                        TextField("Distance (km)", text: $distanceKmText)
                            .keyboardType(.decimalPad)
                    }
                    TextField("Calories (kcal)", text: $caloriesText)
                        .keyboardType(.numberPad)
                }
            }
            .navigationTitle("Log Workout")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        let normalizedDist = distanceKmText.replacingOccurrences(of: ",", with: ".")
                        let distM = Double(normalizedDist).flatMap { $0 > 0 ? $0 * 1000 : nil }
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
