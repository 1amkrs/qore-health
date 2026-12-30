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
                LazyVStack(spacing: 14) {
                    greetingHeader

                    #if DEBUG
                    if !store.isDemoModeEnabled && store.state.activities.isEmpty && ble.connectionState != .connected {
                        demoPreviewBanner
                    }
                    #endif

                    // Daily Activity Rings
                    Button {
                        Haptics.selection()
                        store.selectedTab = .activity
                    } label: {
                        activityRingsHeroCard
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // Heart Rate + Distance / Energy
                    HStack(spacing: 12) {
                        NavigationLink {
                            HeartHealthView()
                        } label: {
                            heartRateTile
                        }
                        .buttonStyle(QorePressButtonStyle())

                        VStack(spacing: 12) {
                            compactMetricTile(
                                title: "Distance",
                                value: store.todayActivity.map { DateUtils.formatDistanceKm($0.distanceMeters) } ?? "—",
                                symbol: "figure.walk.motion",
                                tint: QoreColors.distance
                            )
                            compactMetricTile(
                                title: "Energy",
                                value: store.todayActivity.map { "\(DateUtils.formatSteps($0.caloriesKcal)) kcal" } ?? "—",
                                symbol: "flame.fill",
                                tint: QoreColors.energy
                            )
                        }
                        .frame(maxWidth: .infinity)
                    }

                    // Vitals Trio (deep-links to exact metric tab)
                    vitalsTrioStrip

                    // Sleep Summary
                    NavigationLink {
                        SleepView()
                    } label: {
                        sleepSummaryCard
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // Strength & Body Composition
                    HStack(spacing: 12) {
                        Button {
                            Haptics.selection()
                            store.selectedTab = .workouts
                        } label: {
                            trainingSnapshotTile
                        }
                        .buttonStyle(QorePressButtonStyle())

                        NavigationLink {
                            BodyCompositionView()
                        } label: {
                            bodyCompSnapshotTile
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }

                    // Weekly Steps
                    weeklyStepsCard

                    // Insights (shown only when real insights exist)
                    let insights = HealthMath.generateInsights(
                        todayActivity: store.todayActivity,
                        todaySleep: store.todaySleep,
                        todayVitals: store.todayVitals,
                        goals: store.state.goals,
                        stepStreak: store.stepStreakDays
                    )
                    if !insights.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Highlights")
                                .sectionHeaderStyle()
                                .padding(.horizontal, 4)
                            ForEach(insights) { insight in
                                insightRow(insight)
                            }
                        }
                    }

                    HStack(spacing: 6) {
                        Image(systemName: "lock.fill")
                            .font(.caption2)
                        Text("Stored privately on this iPhone")
                            .font(.caption)
                    }
                    .foregroundStyle(.tertiary)
                    .padding(.vertical, 8)
                }
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .padding(.bottom, 108)
            }
            .background(QoreColors.groupedBackground)
            .navigationTitle("Summary")
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    #if DEBUG
    private var demoPreviewBanner: some View {
        Button {
            store.setDemoMode(true)
            Haptics.success()
        } label: {
            HStack(spacing: 12) {
                Image(systemName: "flask.fill")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(QoreColors.onLime)
                    .frame(width: 32, height: 32)
                    .background(Circle().fill(QoreColors.lime))
                VStack(alignment: .leading, spacing: 1) {
                    Text("Load Demo Data (Debug)")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.primary)
                    Text("Hidden automatically in Release builds")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
            .qoreCard(padding: 12, cornerRadius: 16)
        }
        .buttonStyle(QorePressButtonStyle())
    }
    #endif

    private var greetingHeader: some View {
        let now = Date()
        let hour = Calendar.current.component(.hour, from: now)
        let symbolTint: Color = (5..<22).contains(hour) ? QoreColors.energy : QoreColors.sleep
        let displayName = store.state.goals.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        let nameText = displayName.isEmpty ? "Friend" : displayName

        let contextLine: String = {
            if let act = store.todayActivity, act.steps > 0 {
                let remaining = max(0, store.state.goals.dailySteps - act.steps)
                return remaining == 0
                    ? "Daily step goal reached."
                    : "\(DateUtils.formatSteps(remaining)) steps remaining"
            }
            return DateUtils.timeGreetingSubtitle(now)
        }()

        return VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .center, spacing: 8) {
                HStack(spacing: 5) {
                    Image(systemName: DateUtils.timeGreetingSymbol(now))
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(symbolTint)
                    Text(DateUtils.greetingDate(now).uppercased())
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    #if DEBUG
                    if store.isDemoModeEnabled {
                        Text("DEMO")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundStyle(QoreColors.onLime)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Capsule().fill(QoreColors.lime))
                    }
                    #endif
                }

                Spacer(minLength: 6)

                NavigationLink {
                    DeviceView()
                } label: {
                    deviceStatusPill
                }
                .buttonStyle(QorePressButtonStyle())

                Button {
                    Haptics.light()
                    store.showWorkoutSetupSheet = true
                } label: {
                    Image(systemName: "plus")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(QoreColors.onLime)
                        .frame(width: 34, height: 34)
                        .background(Circle().fill(QoreColors.lime))
                }
                .buttonStyle(QorePressButtonStyle())
                .accessibilityLabel("Start workout or log activity")
            }

            VStack(alignment: .leading, spacing: 1) {
                Text("\(DateUtils.timeGreeting(now)),")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.secondary)
                Text(nameText)
                    .font(.system(size: 34, weight: .bold, design: .rounded))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                Text(contextLine)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .padding(.top, 1)
            }
        }
        .padding(.horizontal, 2)
        .padding(.bottom, 2)
    }

    private var deviceStatusPill: some View {
        let isConnected = ble.connectionState == .connected
        let tint: Color = isConnected ? .green : .secondary
        return HStack(spacing: 5) {
            Image(systemName: isConnected ? "applewatch.radiowaves.left.and.right" : "applewatch.slash")
                .font(.caption.weight(.semibold))
            Text(isConnected ? (ble.batteryReading.map { "\($0.percent)%" } ?? "Connected") : "Device")
                .font(.caption.weight(.semibold))
                .monospacedDigit()
        }
        .foregroundStyle(tint)
        .padding(.horizontal, 12)
        .frame(height: 34)
        .background(Capsule().fill(isConnected ? Color.green.opacity(0.14) : Color(.tertiarySystemFill)))
    }

    private var activityRingsHeroCard: some View {
        let steps = store.todayActivity?.steps ?? 0
        let stepGoal = max(1, store.state.goals.dailySteps)
        let stepsProgress = Double(steps) / Double(stepGoal)

        let kcal = store.todayActivity?.caloriesKcal ?? 0
        let kcalGoal = max(1, store.state.goals.dailyCaloriesKcal)
        let energyProgress = Double(kcal) / Double(kcalGoal)

        let sleepMin = store.todaySleep?.totalDurationMinutes ?? 0
        let sleepGoal = max(1, store.state.goals.dailySleepMinutes)
        let sleepProgress = Double(sleepMin) / Double(sleepGoal)

        let pct = min(999, Int((stepsProgress * 100.0).rounded()))

        return HStack(spacing: 16) {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 6) {
                    Text(store.todayActivity != nil ? "\(pct)% of goal" : "Steps")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(QoreColors.steps)
                    if store.stepStreakDays >= 2 {
                        Text("· \(store.stepStreakDays)d streak")
                            .font(.caption.weight(.semibold))
                            .foregroundStyle(QoreColors.energy)
                    }
                }

                VStack(alignment: .leading, spacing: 2) {
                    Text(DateUtils.formatSteps(steps))
                        .font(.system(size: 38, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .contentTransition(.numericText())
                        .foregroundStyle(.primary)
                    Text("of \(DateUtils.formatSteps(stepGoal)) steps")
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }

                HStack(spacing: 12) {
                    ringLegendDot(label: "\(kcal) kcal", color: QoreColors.energy)
                    ringLegendDot(label: store.todaySleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "—", color: QoreColors.sleep)
                }
                .padding(.top, 2)
            }

            Spacer(minLength: 4)

            TripleActivityRingsView(
                stepsProgress: stepsProgress,
                energyProgress: energyProgress,
                sleepProgress: sleepProgress
            )
            .frame(width: 108, height: 108)
        }
        .qoreCard(padding: 18, cornerRadius: 20)
    }

    private func ringLegendDot(label: String, color: Color) -> some View {
        HStack(spacing: 5) {
            Circle()
                .fill(color)
                .frame(width: 7, height: 7)
            Text(label)
                .font(.caption.weight(.medium).monospacedDigit())
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
    }

    private var heartRateTile: some View {
        let samples = store.todayHeartRateSamples
        let latest = samples.last?.bpm ?? store.todayVitals?.avgHeartRateBpm
        let rhr = store.todayVitals?.restingHeartRateBpm

        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Label("Heart Rate", systemImage: "heart.fill")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(QoreColors.heart)
                Spacer()
                if let rhr {
                    Text("RHR \(rhr)")
                        .font(.caption2.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.secondary)
                }
            }
            Spacer(minLength: 4)
            HStack(alignment: .firstTextBaseline, spacing: 3) {
                Text(latest.map { "\($0)" } ?? "—")
                    .font(.system(size: 34, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                Text("bpm")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            if let lo = store.todayVitals?.minHeartRateBpm, let hi = store.todayVitals?.maxHeartRateBpm {
                Text("\(lo)–\(hi) bpm today")
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(.tertiary)
            }

            if samples.count >= 2 {
                let recent = Array(samples.suffix(24))
                let bpms = recent.map(\.bpm)
                let minBpm = max(30, (bpms.min() ?? 50) - 4)
                let maxBpm = (bpms.max() ?? 100) + 4
                Chart(recent) { sample in
                    let date = DateUtils.date(fromEpochMs: sample.timestampEpochMs)
                    LineMark(
                        x: .value("Time", date),
                        y: .value("BPM", sample.bpm)
                    )
                    .interpolationMethod(.catmullRom)
                    .lineStyle(StrokeStyle(lineWidth: 2, lineCap: .round, lineJoin: .round))
                    .foregroundStyle(QoreColors.heart)
                }
                .chartXAxis(.hidden)
                .chartYAxis(.hidden)
                .chartYScale(domain: minBpm...maxBpm)
                .frame(height: 36)
            } else {
                Text("No samples yet")
                    .font(.caption2)
                    .foregroundStyle(.tertiary)
                    .frame(height: 36, alignment: .bottomLeading)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 164, alignment: .leading)
        .qoreCard(padding: 15, cornerRadius: 18)
    }

    private func compactMetricTile(title: String, value: String, symbol: String, tint: Color) -> some View {
        HStack(spacing: 10) {
            Image(systemName: symbol)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(tint)
                .frame(width: 34, height: 34)
                .background(RoundedRectangle(cornerRadius: 10, style: .continuous).fill(tint.opacity(0.14)))
            VStack(alignment: .leading, spacing: 2) {
                Text(value)
                    .font(.headline.monospacedDigit())
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Text(title)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer(minLength: 0)
        }
        .frame(maxWidth: .infinity, minHeight: 76)
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private var vitalsTrioStrip: some View {
        let vitals = store.todayVitals
        let spo2 = vitals?.spo2Percent
        let hrv = vitals?.hrvMs
        let stress = vitals?.stressScore

        let spo2Status: String = {
            guard let v = spo2 else { return "No data" }
            if v >= 95 { return "Normal" }
            if v >= 90 { return "Low" }
            return "Check"
        }()

        let hrvStatus: String = {
            guard let v = hrv else { return "No data" }
            if v >= 60 { return "Strong" }
            if v >= 35 { return "Normal" }
            return "Low"
        }()

        let stressStatus: String = {
            guard let v = stress else { return "No data" }
            if v <= 25 { return "Calm" }
            if v <= 50 { return "Light" }
            if v <= 75 { return "Moderate" }
            return "High"
        }()

        return HStack(spacing: 10) {
            NavigationLink {
                HeartHealthView(initialMetric: .spo2)
            } label: {
                vitalMetricCard(
                    label: "SpO₂",
                    value: spo2.map { "\($0)" },
                    unit: "%",
                    status: spo2Status,
                    fraction: spo2.map { Double(max(85, min(100, $0)) - 85) / 15.0 },
                    symbol: "drop.fill",
                    tint: QoreColors.spo2
                )
            }
            .buttonStyle(QorePressButtonStyle())

            NavigationLink {
                HeartHealthView(initialMetric: .hrv)
            } label: {
                vitalMetricCard(
                    label: "HRV",
                    value: hrv.map { "\($0)" },
                    unit: "ms",
                    status: hrvStatus,
                    fraction: hrv.map { Double(max(15, min(100, $0)) - 15) / 85.0 },
                    symbol: "waveform.path.ecg",
                    tint: QoreColors.hrv
                )
            }
            .buttonStyle(QorePressButtonStyle())

            NavigationLink {
                HeartHealthView(initialMetric: .stress)
            } label: {
                vitalMetricCard(
                    label: "Stress",
                    value: stress.map { "\($0)" },
                    unit: nil,
                    status: stressStatus,
                    fraction: stress.map { Double(max(0, min(100, $0))) / 100.0 },
                    symbol: "brain.head.profile",
                    tint: QoreColors.stress
                )
            }
            .buttonStyle(QorePressButtonStyle())
        }
    }

    private func vitalMetricCard(
        label: String,
        value: String?,
        unit: String?,
        status: String,
        fraction: Double?,
        symbol: String,
        tint: Color
    ) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 5) {
                Image(systemName: symbol)
                    .font(.system(size: 11, weight: .semibold))
                    .foregroundStyle(tint)
                Text(label)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }

            HStack(alignment: .firstTextBaseline, spacing: 2) {
                Text(value ?? "—")
                    .font(.system(size: 23, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                if let unit, value != nil {
                    Text(unit)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }

            VStack(alignment: .leading, spacing: 4) {
                GeometryReader { geo in
                    let trackW = max(8, geo.size.width)
                    let clamped = min(1.0, max(0.0, fraction ?? 0))
                    ZStack(alignment: .leading) {
                        Capsule().fill(Color(.tertiarySystemFill))
                        if fraction != nil {
                            Capsule()
                                .fill(tint)
                                .frame(width: max(5, trackW * clamped))
                        }
                    }
                }
                .frame(height: 4)

                Text(status)
                    .font(.caption2.weight(.medium))
                    .foregroundStyle(value != nil ? tint : Color(.tertiaryLabel))
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 13, cornerRadius: 16)
    }

    private var sleepSummaryCard: some View {
        let sleep = store.todaySleep
        return VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: "moon.stars.fill")
                    .font(.title3)
                    .foregroundStyle(QoreColors.sleep)
                    .frame(width: 40, height: 40)
                    .background(RoundedRectangle(cornerRadius: 11, style: .continuous).fill(QoreColors.sleep.opacity(0.14)))
                VStack(alignment: .leading, spacing: 2) {
                    Text("Sleep")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Text(sleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "No sleep logged")
                        .font(.title3.weight(.bold).monospacedDigit())
                        .foregroundStyle(.primary)
                }
                Spacer()
                if let score = sleep?.sleepScore {
                    Text("Score \(score)")
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(QoreColors.sleep)
                } else if store.sleepStreakDays >= 2 {
                    Text("\(store.sleepStreakDays)d")
                        .font(.caption.weight(.semibold).monospacedDigit())
                        .foregroundStyle(QoreColors.sleep)
                }
                Image(systemName: "chevron.right")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }

            if let sleep, sleep.hasStageBreakdown {
                let total = Double(max(1, (sleep.deepMinutes ?? 0) + (sleep.lightMinutes ?? 0) + (sleep.remMinutes ?? 0) + (sleep.awakeMinutes ?? 0)))
                GeometryReader { geo in
                    HStack(spacing: 2) {
                        if let d = sleep.deepMinutes, d > 0 {
                            RoundedRectangle(cornerRadius: 3).fill(Color.indigo).frame(width: max(4, geo.size.width * Double(d) / total))
                        }
                        if let l = sleep.lightMinutes, l > 0 {
                            RoundedRectangle(cornerRadius: 3).fill(Color.blue).frame(width: max(4, geo.size.width * Double(l) / total))
                        }
                        if let r = sleep.remMinutes, r > 0 {
                            RoundedRectangle(cornerRadius: 3).fill(Color.cyan).frame(width: max(4, geo.size.width * Double(r) / total))
                        }
                        if let a = sleep.awakeMinutes, a > 0 {
                            RoundedRectangle(cornerRadius: 3).fill(Color.orange).frame(width: max(4, geo.size.width * Double(a) / total))
                        }
                    }
                }
                .frame(height: 6)

                LazyVGrid(columns: [GridItem(.flexible(), alignment: .leading), GridItem(.flexible(), alignment: .leading)], spacing: 6) {
                    stageDot("Deep", minutes: sleep.deepMinutes, color: .indigo)
                    stageDot("Core", minutes: sleep.lightMinutes, color: .blue)
                    stageDot("REM", minutes: sleep.remMinutes, color: .cyan)
                    stageDot("Awake", minutes: sleep.awakeMinutes, color: .orange)
                }
            }
        }
        .qoreCard(padding: 16, cornerRadius: 18)
    }

    @ViewBuilder
    private func stageDot(_ title: String, minutes: Int?, color: Color) -> some View {
        if let mins = minutes, mins > 0 {
            HStack(spacing: 5) {
                Circle().fill(color).frame(width: 6, height: 6)
                Text(title)
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                Spacer(minLength: 4)
                Text(DateUtils.formatDurationMinutes(mins))
                    .font(.caption2.weight(.semibold).monospacedDigit())
                    .foregroundStyle(.primary)
            }
        }
    }

    private var trainingSnapshotTile: some View {
        let stats = GymMath.computeGymProgressStats(sessions: store.state.gymSessions)
        let title = store.todayRoutine?.name ?? "Strength"
        let value = stats.weeklySessions > 0 ? "\(stats.weeklySessions) this wk" : "Ready"
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "dumbbell.fill")
                    .font(.subheadline)
                    .foregroundStyle(QoreColors.strength)
                    .frame(width: 32, height: 32)
                    .background(RoundedRectangle(cornerRadius: 9, style: .continuous).fill(QoreColors.strength.opacity(0.14)))
                Spacer()
                if stats.streakDays > 0 {
                    Text("\(stats.streakDays)d")
                        .font(.caption2.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.secondary)
                }
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(value)
                    .font(.headline.monospacedDigit())
                    .foregroundStyle(.primary)
                Text("Up next: \(title)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 16)
    }

    private var bodyCompSnapshotTile: some View {
        let report = store.latestBodyCompositionReport()
        let unit = store.state.weightUnit
        let weightText = report.map { String(format: "%.1f %@", GymMath.kgToDisplay($0.weightKg, unit: unit), unit.label) } ?? "—"
        let subtitle = report.map { String(format: "%.1f%% fat · Score %d", $0.bodyFatPercent, $0.bodyScore) } ?? "Log weigh-in"
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "scalemass.fill")
                    .font(.subheadline)
                    .foregroundStyle(.teal)
                    .frame(width: 32, height: 32)
                    .background(RoundedRectangle(cornerRadius: 9, style: .continuous).fill(Color.teal.opacity(0.14)))
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(weightText)
                    .font(.headline.monospacedDigit())
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 16)
    }

    private var weeklyStepsCard: some View {
        let goal = max(1, store.state.goals.dailySteps)
        return VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("This Week")
                        .font(.headline)
                    if weeklyAverageSteps > 0 {
                        Text("Avg \(DateUtils.formatSteps(weeklyAverageSteps)) steps/day")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                }
                Spacer()
                Button("Explore") {
                    store.selectedTab = .activity
                }
                .font(.subheadline.weight(.medium))
                .foregroundStyle(QoreColors.strength)
            }

            Chart {
                RuleMark(y: .value("Goal", goal))
                    .foregroundStyle(Color.secondary.opacity(0.4))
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
                            : (steps >= goal ? QoreColors.steps.opacity(0.75) : QoreColors.steps.opacity(0.35))
                    )
                }
            }
            .chartYAxis(.hidden)
            .frame(height: 124)
        }
        .qoreCard(padding: 16, cornerRadius: 18)
    }

    private func insightRow(_ insight: HealthInsight) -> some View {
        let tint: Color = insight.tone == .positive ? QoreColors.success : (insight.tone == .caution ? QoreColors.caution : QoreColors.distance)
        let icon = insight.tone == .positive ? "checkmark.circle.fill" : (insight.tone == .caution ? "exclamationmark.triangle.fill" : "info.circle.fill")
        return HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon)
                .foregroundStyle(tint)
                .font(.title3)
            VStack(alignment: .leading, spacing: 2) {
                Text(insight.title)
                    .font(.subheadline.weight(.semibold))
                Text(insight.message)
                    .font(.footnote)
                    .foregroundStyle(.secondary)
            }
            Spacer()
        }
        .qoreCard(padding: 14, cornerRadius: 16)
    }
}
