import Charts
import SwiftUI

struct SummaryView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble

    private var weekWindow: [(dateIso: String, record: ActivityRecord?)] {
        HealthMath.activityCalendarWindow(activities: store.state.activities, endDateIso: store.todayIso, days: 7)
    }

    private var weeklyAverageSteps: Int {
        let nonZero = weekWindow.compactMap { $0.record?.steps }.filter { $0 > 0 }
        guard !nonZero.isEmpty else { return 0 }
        return Int((Double(nonZero.reduce(0, +)) / Double(nonZero.count)).rounded())
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 24) {
                    header

                    #if DEBUG
                    if !store.isDemoModeEnabled && store.state.activities.isEmpty && ble.connectionState != .connected {
                        demoLoadRow
                    }
                    #endif

                    // Primary Hero: Daily Activity
                    Button {
                        Haptics.selection()
                        store.selectedTab = .activity
                    } label: {
                        activityHero
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // Secondary Row: Heart Rate & Sleep
                    HStack(alignment: .top, spacing: 12) {
                        NavigationLink {
                            HeartHealthView()
                        } label: {
                            heartCard
                        }
                        .buttonStyle(QorePressButtonStyle())

                        NavigationLink {
                            SleepView()
                        } label: {
                            sleepCard
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }

                    // Single Clean Grouped List: At a Glance
                    VStack(alignment: .leading, spacing: 8) {
                        Text("Today")
                            .font(.title3.bold())
                            .padding(.horizontal, 4)

                        VStack(spacing: 0) {
                            listRow(
                                icon: "figure.walk",
                                tint: QoreColors.distance,
                                title: "Distance",
                                value: store.todayActivity.map { DateUtils.formatDistanceKm($0.distanceMeters) } ?? "—"
                            ) {
                                store.selectedTab = .activity
                            }
                            rowDivider
                            listRow(
                                icon: "flame.fill",
                                tint: QoreColors.energy,
                                title: "Active Energy",
                                value: store.todayActivity.map { "\(DateUtils.formatSteps($0.caloriesKcal)) kcal" } ?? "—"
                            ) {
                                store.selectedTab = .activity
                            }
                            rowDivider
                            navRow(
                                icon: "drop.fill",
                                tint: QoreColors.spo2,
                                title: "Blood Oxygen",
                                value: store.todayVitals?.spo2Percent.map { "\($0)%" } ?? "—",
                                destination: HeartHealthView(initialMetric: .spo2)
                            )
                            rowDivider
                            navRow(
                                icon: "waveform.path.ecg",
                                tint: QoreColors.hrv,
                                title: "Heart Variability",
                                value: store.todayVitals?.hrvMs.map { "\($0) ms" } ?? "—",
                                destination: HeartHealthView(initialMetric: .hrv)
                            )
                            rowDivider
                            navRow(
                                icon: "brain.head.profile",
                                tint: QoreColors.stress,
                                title: "Stress",
                                value: stressLabel,
                                destination: HeartHealthView(initialMetric: .stress)
                            )
                            rowDivider
                            navRow(
                                icon: "scalemass.fill",
                                tint: QoreColors.strength,
                                title: "Weight",
                                value: weightLabel,
                                destination: BodyCompositionView()
                            )
                        }
                        .background(QoreColors.cardBackground, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(QoreColors.cardStroke, lineWidth: 0.5))
                    }

                    // Next Workout (single crisp action)
                    if let routine = store.todayRoutine {
                        upNextRow(routine)
                    }

                    // Minimal Weekly Trend
                    weeklyChart

                    // Quiet privacy note
                    HStack(spacing: 5) {
                        Image(systemName: "lock.fill")
                            .font(.caption2)
                        Text("Private on this iPhone")
                            .font(.caption)
                    }
                    .foregroundStyle(.tertiary)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 4)
                }
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .padding(.bottom, 108)
            }
            .background(QoreColors.groupedBackground)
            .navigationTitle("Today")
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    // MARK: - Header

    private var header: some View {
        let now = Date()
        let displayName = store.state.goals.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        let nameText = displayName.isEmpty ? "Friend" : displayName

        return HStack(alignment: .center, spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(DateUtils.greetingDate(now).uppercased())
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    #if DEBUG
                    if store.isDemoModeEnabled {
                        Text("DEMO")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundStyle(QoreColors.onLime)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 1)
                            .background(Capsule().fill(QoreColors.lime))
                    }
                    #endif
                }
                Text("\(DateUtils.timeGreeting(now)), \(nameText)")
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.72)
            }

            Spacer(minLength: 6)

            NavigationLink {
                DeviceView()
            } label: {
                let connected = ble.connectionState == .connected
                Image(systemName: connected ? "applewatch.radiowaves.left.and.right" : "applewatch")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(connected ? .green : .secondary)
                    .frame(width: 36, height: 36)
                    .background(Circle().fill(connected ? Color.green.opacity(0.14) : Color(.tertiarySystemFill)))
            }
            .buttonStyle(QorePressButtonStyle())
            .accessibilityLabel("Device")

            Button {
                Haptics.light()
                store.showWorkoutSetupSheet = true
            } label: {
                Image(systemName: "plus")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(QoreColors.onLime)
                    .frame(width: 36, height: 36)
                    .background(Circle().fill(QoreColors.lime))
            }
            .buttonStyle(QorePressButtonStyle())
            .accessibilityLabel("Start workout")
        }
        .padding(.horizontal, 2)
    }

    #if DEBUG
    private var demoLoadRow: some View {
        Button {
            store.setDemoMode(true)
            Haptics.success()
        } label: {
            HStack {
                Image(systemName: "flask.fill")
                    .foregroundStyle(QoreColors.strength)
                Text("Load sample data")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.primary)
                Spacer()
                Text("Debug")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            .qoreCard(padding: 14, cornerRadius: 14)
        }
        .buttonStyle(QorePressButtonStyle())
    }
    #endif

    // MARK: - Activity Hero

    private var activityHero: some View {
        let steps = store.todayActivity?.steps ?? 0
        let stepGoal = max(1, store.state.goals.dailySteps)
        let stepsProgress = Double(steps) / Double(stepGoal)

        let kcal = store.todayActivity?.caloriesKcal ?? 0
        let energyProgress = Double(kcal) / Double(max(1, store.state.goals.dailyCaloriesKcal))

        let sleepMin = store.todaySleep?.totalDurationMinutes ?? 0
        let sleepProgress = Double(sleepMin) / Double(max(1, store.state.goals.dailySleepMinutes))

        let remaining = max(0, stepGoal - steps)

        return HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 6) {
                Text("Steps")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(QoreColors.steps)
                Text(DateUtils.formatSteps(steps))
                    .font(.system(size: 46, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .contentTransition(.numericText())
                    .foregroundStyle(.primary)
                    .minimumScaleFactor(0.75)
                    .lineLimit(1)
                Text(steps == 0 ? "Goal \(DateUtils.formatSteps(stepGoal))" : (remaining == 0 ? "Goal reached" : "\(DateUtils.formatSteps(remaining)) to go"))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }

            Spacer(minLength: 4)

            TripleActivityRingsView(
                stepsProgress: stepsProgress,
                energyProgress: energyProgress,
                sleepProgress: sleepProgress
            )
            .frame(width: 118, height: 118)
        }
        .qoreCard(padding: 20, cornerRadius: 22)
    }

    // MARK: - Heart & Sleep Row

    private var heartCard: some View {
        let samples = store.todayHeartRateSamples
        let latest = samples.last?.bpm ?? store.todayVitals?.avgHeartRateBpm
        return VStack(alignment: .leading, spacing: 8) {
            Label("Heart", systemImage: "heart.fill")
                .font(.caption.weight(.semibold))
                .foregroundStyle(QoreColors.heart)

            HStack(alignment: .firstTextBaseline, spacing: 3) {
                Text(latest.map { "\($0)" } ?? "—")
                    .font(.system(size: 32, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                if latest != nil {
                    Text("bpm")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }

            Spacer(minLength: 0)

            if samples.count >= 2 {
                let recent = Array(samples.suffix(24))
                let bpms = recent.map(\.bpm)
                let minBpm = max(30, (bpms.min() ?? 50) - 4)
                let maxBpm = (bpms.max() ?? 100) + 4
                Chart(recent) { s in
                    LineMark(
                        x: .value("Time", DateUtils.date(fromEpochMs: s.timestampEpochMs)),
                        y: .value("BPM", s.bpm)
                    )
                    .interpolationMethod(.catmullRom)
                    .lineStyle(StrokeStyle(lineWidth: 2, lineCap: .round))
                    .foregroundStyle(QoreColors.heart)
                }
                .chartXAxis(.hidden)
                .chartYAxis(.hidden)
                .chartYScale(domain: minBpm...maxBpm)
                .frame(height: 28)
            } else {
                Text(store.todayVitals?.restingHeartRateBpm.map { "Resting \($0)" } ?? "No reading")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(height: 28, alignment: .bottomLeading)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 132, alignment: .leading)
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    private var sleepCard: some View {
        let sleep = store.todaySleep
        return VStack(alignment: .leading, spacing: 8) {
            Label("Sleep", systemImage: "moon.fill")
                .font(.caption.weight(.semibold))
                .foregroundStyle(QoreColors.sleep)

            Text(sleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "—")
                .font(.system(size: 32, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(.primary)
                .lineLimit(1)
                .minimumScaleFactor(0.75)

            Spacer(minLength: 0)

            if let sleep, sleep.hasStageBreakdown {
                let total = Double(max(1, (sleep.deepMinutes ?? 0) + (sleep.lightMinutes ?? 0) + (sleep.remMinutes ?? 0) + (sleep.awakeMinutes ?? 0)))
                VStack(alignment: .leading, spacing: 6) {
                    GeometryReader { geo in
                        HStack(spacing: 2) {
                            if let d = sleep.deepMinutes, d > 0 { RoundedRectangle(cornerRadius: 3).fill(Color.indigo).frame(width: max(4, geo.size.width * Double(d) / total)) }
                            if let l = sleep.lightMinutes, l > 0 { RoundedRectangle(cornerRadius: 3).fill(Color.blue).frame(width: max(4, geo.size.width * Double(l) / total)) }
                            if let r = sleep.remMinutes, r > 0 { RoundedRectangle(cornerRadius: 3).fill(Color.cyan).frame(width: max(4, geo.size.width * Double(r) / total)) }
                            if let a = sleep.awakeMinutes, a > 0 { RoundedRectangle(cornerRadius: 3).fill(Color.orange).frame(width: max(4, geo.size.width * Double(a) / total)) }
                        }
                    }
                    .frame(height: 8)
                    Text(sleep.sleepScore.map { "Score \($0)" } ?? "Last night")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            } else {
                Text("No sleep logged")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(height: 28, alignment: .bottomLeading)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 132, alignment: .leading)
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    // MARK: - Grouped List Helpers

    private var rowDivider: some View {
        Divider().padding(.leading, 50)
    }

    private func listRow(icon: String, tint: Color, title: String, value: String, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            rowContent(icon: icon, tint: tint, title: title, value: value)
        }
        .buttonStyle(.plain)
    }

    private func navRow<Dest: View>(icon: String, tint: Color, title: String, value: String, destination: Dest) -> some View {
        NavigationLink(destination: destination) {
            rowContent(icon: icon, tint: tint, title: title, value: value)
        }
        .buttonStyle(.plain)
    }

    private func rowContent(icon: String, tint: Color, title: String, value: String) -> some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .font(.footnote.weight(.semibold))
                .foregroundStyle(tint)
                .frame(width: 26, height: 26)
                .background(RoundedRectangle(cornerRadius: 7, style: .continuous).fill(tint.opacity(0.14)))
            Text(title)
                .font(.body)
                .foregroundStyle(.primary)
            Spacer()
            Text(value)
                .font(.body.monospacedDigit())
                .foregroundStyle(.secondary)
            Image(systemName: "chevron.right")
                .font(.caption.weight(.semibold))
                .foregroundStyle(.tertiary)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .contentShape(Rectangle())
    }

    private var stressLabel: String {
        guard let v = store.todayVitals?.stressScore else { return "—" }
        if v <= 25 { return "\(v) · Calm" }
        if v <= 50 { return "\(v) · Light" }
        if v <= 75 { return "\(v) · Moderate" }
        return "\(v) · High"
    }

    private var weightLabel: String {
        guard let entry = store.latestWeightEntry else { return "—" }
        let unit = store.state.weightUnit
        return String(format: "%.1f %@", GymMath.kgToDisplay(entry.value, unit: unit), unit.label)
    }

    // MARK: - Up Next Workout

    private func upNextRow(_ routine: RoutineDef) -> some View {
        HStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Next Workout")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
                Text(routine.name)
                    .font(.title3.bold())
                    .foregroundStyle(.primary)
            }
            Spacer()
            Button {
                store.selectedTab = .workouts
                Haptics.selection()
            } label: {
                Text("Open")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(QoreColors.onLime)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(Capsule().fill(QoreColors.lime))
            }
            .buttonStyle(QorePressButtonStyle())
        }
        .qoreCard(padding: 16, cornerRadius: 18)
    }

    // MARK: - Weekly Chart

    private var weeklyChart: some View {
        let goal = max(1, store.state.goals.dailySteps)
        return VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline) {
                Text("This Week")
                    .font(.title3.bold())
                Spacer()
                if weeklyAverageSteps > 0 {
                    Text("Avg \(DateUtils.formatSteps(weeklyAverageSteps))")
                        .font(.subheadline.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
            }

            Chart {
                RuleMark(y: .value("Goal", goal))
                    .foregroundStyle(Color.secondary.opacity(0.35))
                    .lineStyle(StrokeStyle(lineWidth: 1, dash: [4, 4]))

                ForEach(weekWindow, id: \.dateIso) { item in
                    let steps = item.record?.steps ?? 0
                    BarMark(
                        x: .value("Day", DateUtils.weekdayShort(iso: item.dateIso)),
                        y: .value("Steps", steps)
                    )
                    .cornerRadius(5)
                    .foregroundStyle(
                        item.dateIso == store.todayIso
                            ? QoreColors.steps
                            : (steps >= goal ? QoreColors.steps.opacity(0.65) : Color(.tertiarySystemFill))
                    )
                }
            }
            .chartYAxis(.hidden)
            .frame(height: 112)
        }
        .qoreCard(padding: 16, cornerRadius: 18)
    }
}
