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

                    // Primary chart card
                    VStack(alignment: .leading, spacing: 12) {
                        HStack(alignment: .firstTextBaseline) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(DateUtils.formatSteps(selectedStepValue ?? totalSteps))
                                    .font(.system(size: 36, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                    .contentTransition(.numericText())
                                Text(selectedBarLabel.map { "\($0) selection" } ?? (range == .day ? "steps today" : "steps over \(range.days) days"))
                                    .font(.subheadline)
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
                            .frame(height: 185)
                    }
                    .qoreCard(padding: 16, cornerRadius: 20)

                    // Metrics strip
                    HStack(spacing: 10) {
                        metricColumn(title: "Distance", value: DateUtils.formatDistanceKm(totalDistance), tint: QoreColors.distance)
                        metricColumn(title: "Energy", value: "\(DateUtils.formatSteps(totalCalories)) kcal", tint: QoreColors.energy)
                        metricColumn(title: "Active", value: "\(totalActiveMin) min", tint: QoreColors.steps)
                    }

                    // Workout History
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Workouts")
                            .sectionHeaderStyle()
                            .padding(.horizontal, 4)

                        if store.state.workouts.isEmpty {
                            EmptyStateCard(
                                systemImage: "figure.run",
                                title: "No Workouts Yet",
                                message: "Start a live Cardio & GPS workout or log a past session manually.",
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
                                    workoutRow(session, hasRoute: (detail?.routePoints.count ?? 0) >= 2)
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 90)
            }
            .background(QoreColors.groupedBackground)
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
                        Image(systemName: "plus.circle.fill")
                            .font(.title3)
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
                .cornerRadius(5)
                .foregroundStyle((selectedBarLabel == nil || isSelected ? QoreColors.steps : QoreColors.steps.opacity(0.32)).gradient)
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
                            ? QoreColors.steps.opacity(0.28).gradient
                            : (item.dateIso == store.todayIso ? QoreColors.steps.gradient : QoreColors.steps.opacity(0.68).gradient)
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

    private func metricColumn(title: String, value: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title)
                .font(.caption)
                .foregroundStyle(.secondary)
            Text(value)
                .font(.subheadline.weight(.bold).monospacedDigit())
                .foregroundStyle(tint)
                .lineLimit(1)
                .minimumScaleFactor(0.8)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 12, cornerRadius: 16)
    }

    private func workoutRow(_ session: WorkoutSession, hasRoute: Bool) -> some View {
        let cat = WorkoutCategory(rawValue: session.category) ?? .other
        return HStack(spacing: 12) {
            Image(systemName: cat.sfSymbol)
                .font(.headline)
                .foregroundStyle(QoreColors.distance)
                .frame(width: 40, height: 40)
                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(QoreColors.distance.opacity(0.14)))
            VStack(alignment: .leading, spacing: 2) {
                Text(session.title)
                    .font(.headline)
                    .foregroundStyle(.primary)
                HStack(spacing: 6) {
                    Text(DateUtils.shortMonthDay(epochMs: session.startEpochMs))
                    Text("·")
                    Text("\(session.durationMinutes) min")
                    if let d = session.distanceMeters, d > 0 {
                        Text("·")
                        Text(DateUtils.formatDistanceKm(d))
                    }
                    if hasRoute {
                        Image(systemName: "map.fill")
                            .font(.caption2)
                            .foregroundStyle(QoreColors.distance)
                    }
                }
                .font(.caption)
                .foregroundStyle(.secondary)
            }
            Spacer()
            Image(systemName: "chevron.right")
                .font(.caption.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
        .qoreCard(padding: 14, cornerRadius: 16)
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
