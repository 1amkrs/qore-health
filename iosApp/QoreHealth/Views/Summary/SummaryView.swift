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
        let glowColor = QoreColors.greetingGlowColor()

        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 14) {
                    greetingHeader

                    if !store.isDemoModeEnabled && store.state.activities.isEmpty && ble.connectionState != .connected {
                        demoPreviewBanner
                    }

                    // Hero Concentric Rings Card
                    Button {
                        Haptics.selection()
                        store.selectedTab = .activity
                    } label: {
                        activityRingsHeroCard
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // Vitals Bento Grid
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

                    // SpO2 / HRV / Stress Vitals Cards (deep-link into exact metric)
                    vitalsTrioStrip

                    // Sleep Summary Card with stage distribution bar
                    NavigationLink {
                        SleepView()
                    } label: {
                        sleepSummaryCard
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // Training & Body Composition Snapshot Row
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

                    // This Week Bar Chart with Goal Reference Line
                    weeklyStepsCard

                    // Honest Health Insights
                    let insights = HealthMath.generateInsights(
                        todayActivity: store.todayActivity,
                        todaySleep: store.todaySleep,
                        todayVitals: store.todayVitals,
                        goals: store.state.goals,
                        stepStreak: store.stepStreakDays
                    )
                    if !insights.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Highlights")
                                .sectionHeaderStyle()
                                .padding(.horizontal, 4)
                            ForEach(insights) { insight in
                                insightRow(insight)
                            }
                        }
                    }

                    // Privacy footer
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
                .padding(.top, 10)
                .padding(.bottom, 108)
            }
            .background {
                ZStack(alignment: .top) {
                    QoreColors.groupedBackground
                    RadialGradient(
                        colors: [glowColor.opacity(0.22), glowColor.opacity(0.06), .clear],
                        center: .topLeading,
                        startRadius: 20,
                        endRadius: 340
                    )
                    .frame(height: 360)
                    .ignoresSafeArea(edges: .top)
                }
                .ignoresSafeArea()
            }
            .navigationTitle("Summary")
            .toolbar(.hidden, for: .navigationBar)
        }
    }

    private var demoPreviewBanner: some View {
        Button {
            store.setDemoMode(true)
            Haptics.success()
        } label: {
            HStack(spacing: 12) {
                Image(systemName: "sparkles")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(QoreColors.onLime)
                    .frame(width: 34, height: 34)
                    .background(Circle().fill(QoreColors.lime))
                VStack(alignment: .leading, spacing: 1) {
                    Text("Preview Demo Mode")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.primary)
                    Text("Explore rings, vitals, GPS routes & 3D medals")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.tertiary)
            }
            .qoreCard(padding: 12, cornerRadius: 18, glow: QoreColors.lime)
        }
        .buttonStyle(QorePressButtonStyle())
    }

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
                    ? "Daily step goal reached — nice work."
                    : "\(DateUtils.formatSteps(remaining)) steps left to reach your goal."
            }
            return DateUtils.timeGreetingSubtitle(now)
        }()

        return VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .center, spacing: 8) {
                HStack(spacing: 6) {
                    Image(systemName: DateUtils.timeGreetingSymbol(now))
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(symbolTint)
                    Text(DateUtils.greetingDate(now).uppercased())
                        .font(.caption.weight(.semibold))
                        .tracking(0.6)
                        .foregroundStyle(.secondary)
                    if store.isDemoModeEnabled {
                        Text("DEMO")
                            .font(.system(size: 10, weight: .bold))
                            .foregroundStyle(QoreColors.onLime)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 2)
                            .background(Capsule().fill(QoreColors.lime))
                    }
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
                        .shadow(color: QoreColors.lime.opacity(0.28), radius: 8, y: 2)
                }
                .buttonStyle(QorePressButtonStyle())
                .accessibilityLabel("Start workout or log activity")
            }

            VStack(alignment: .leading, spacing: 2) {
                Text("\(DateUtils.timeGreeting(now)),")
                    .font(.title3.weight(.medium))
                    .foregroundStyle(.secondary)
                Text(nameText)
                    .font(.system(size: 36, weight: .bold, design: .rounded))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                Text(contextLine)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .padding(.top, 2)
            }
        }
        .padding(.horizontal, 4)
        .padding(.bottom, 4)
    }

    private var deviceStatusPill: some View {
        let isConnected = ble.connectionState == .connected
        let tint: Color = isConnected ? .green : .secondary
        return HStack(spacing: 6) {
            Circle()
                .fill(tint)
                .frame(width: 6, height: 6)
            Image(systemName: isConnected ? "applewatch" : "applewatch.slash")
                .font(.caption.weight(.semibold))
            Text(isConnected ? (ble.batteryReading.map { "\($0.percent)%" } ?? "Online") : "Device")
                .font(.caption.weight(.semibold))
                .monospacedDigit()
        }
        .foregroundStyle(tint)
        .padding(.horizontal, 12)
        .frame(height: 34)
        .background(Capsule().fill(isConnected ? Color.green.opacity(0.14) : QoreColors.cardBackground.opacity(0.85)))
        .overlay(Capsule().strokeBorder(isConnected ? Color.green.opacity(0.25) : QoreColors.cardStroke, lineWidth: 0.8))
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

        return HStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 6) {
                    MetricPillBadge(
                        text: store.todayActivity != nil ? "\(pct)% of goal" : "Ready to move",
                        color: QoreColors.steps
                    )
                    if store.stepStreakDays >= 2 {
                        MetricPillBadge(text: "\(store.stepStreakDays)d", systemImage: "flame.fill", color: QoreColors.energy)
                    }
                }

                VStack(alignment: .leading, spacing: 1) {
                    Text(DateUtils.formatSteps(steps))
                        .font(.system(size: 38, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .contentTransition(.numericText())
                        .foregroundStyle(.primary)
                    Text("steps today · Goal \(DateUtils.formatSteps(stepGoal))")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }

                // Compact 3-ring legend
                HStack(spacing: 10) {
                    ringLegendDot(label: "\(kcal) kcal", color: QoreColors.energy)
                    ringLegendDot(label: store.todaySleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "—", color: QoreColors.sleep)
                }
            }

            Spacer(minLength: 4)

            TripleActivityRingsView(
                stepsProgress: stepsProgress,
                energyProgress: energyProgress,
                sleepProgress: sleepProgress
            )
            .frame(width: 112, height: 112)
        }
        .qoreCard(padding: 18, cornerRadius: 22, glow: QoreColors.steps)
    }

    private func ringLegendDot(label: String, color: Color) -> some View {
        HStack(spacing: 5) {
            Circle()
                .fill(color)
                .frame(width: 7, height: 7)
            Text(label)
                .font(.caption2.weight(.semibold).monospacedDigit())
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
    }

    private var heartRateTile: some View {
        let samples = store.todayHeartRateSamples
        let latest = samples.last?.bpm ?? store.todayVitals?.avgHeartRateBpm
        let rhr = store.todayVitals?.restingHeartRateBpm

        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Image(systemName: "heart.fill")
                    .foregroundStyle(QoreColors.heart)
                    .symbolEffect(.pulse, options: .repeating, isActive: ble.liveSensorStatus.activeType == .heartRate)
                Spacer()
                if let rhr {
                    Text("RHR \(rhr)")
                        .font(.caption2.weight(.semibold).monospacedDigit())
                        .foregroundStyle(QoreColors.heart)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(QoreColors.heart.opacity(0.16)))
                }
            }
            Spacer(minLength: 0)
            HStack(alignment: .firstTextBaseline, spacing: 4) {
                Text(latest.map { "\($0)" } ?? "—")
                    .font(.system(size: 34, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                Text("bpm")
                    .font(.subheadline.weight(.medium))
                    .foregroundStyle(.secondary)
            }
            VStack(alignment: .leading, spacing: 1) {
                Text("Heart Rate")
                    .font(.caption.weight(.medium))
                    .foregroundStyle(.secondary)
                if let lo = store.todayVitals?.minHeartRateBpm, let hi = store.todayVitals?.maxHeartRateBpm {
                    Text("\(lo)–\(hi) bpm range")
                        .font(.caption2.monospacedDigit())
                        .foregroundStyle(.tertiary)
                }
            }

            if samples.count >= 2 {
                let recent = Array(samples.suffix(24))
                let bpms = recent.map(\.bpm)
                let minBpm = max(30, (bpms.min() ?? 50) - 4)
                let maxBpm = (bpms.max() ?? 100) + 4
                Chart(recent) { sample in
                    let date = DateUtils.date(fromEpochMs: sample.timestampEpochMs)
                    AreaMark(
                        x: .value("Time", date),
                        yStart: .value("Base", minBpm),
                        yEnd: .value("BPM", sample.bpm)
                    )
                    .interpolationMethod(.catmullRom)
                    .foregroundStyle(
                        LinearGradient(
                            colors: [QoreColors.heart.opacity(0.32), QoreColors.heart.opacity(0.0)],
                            startPoint: .top,
                            endPoint: .bottom
                        )
                    )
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
        .qoreCard(padding: 16, cornerRadius: 20, glow: QoreColors.heart)
    }

    private func compactMetricTile(title: String, value: String, symbol: String, tint: Color) -> some View {
        HStack(spacing: 10) {
            Image(systemName: symbol)
                .font(.headline)
                .foregroundStyle(tint)
                .frame(width: 36, height: 36)
                .background(RoundedRectangle(cornerRadius: 11, style: .continuous).fill(tint.opacity(0.16)))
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
        .qoreCard(padding: 14, cornerRadius: 18, glow: tint)
    }

    private var vitalsTrioStrip: some View {
        let vitals = store.todayVitals
        let spo2 = vitals?.spo2Percent
        let hrv = vitals?.hrvMs
        let stress = vitals?.stressScore

        let spo2Status: String = {
            guard let v = spo2 else { return "No reading" }
            if v >= 95 { return "Normal" }
            if v >= 90 { return "Low" }
            return "Check"
        }()

        let hrvStatus: String = {
            guard let v = hrv else { return "No reading" }
            if v >= 60 { return "Strong" }
            if v >= 35 { return "Normal" }
            return "Low"
        }()

        let stressStatus: String = {
            guard let v = stress else { return "No reading" }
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
                    .frame(width: 22, height: 22)
                    .background(RoundedRectangle(cornerRadius: 7, style: .continuous).fill(tint.opacity(0.18)))
                Text(label)
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
            }

            HStack(alignment: .firstTextBaseline, spacing: 2) {
                Text(value ?? "—")
                    .font(.system(size: 24, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                if let unit, value != nil {
                    Text(unit)
                        .font(.caption.weight(.medium))
                        .foregroundStyle(.secondary)
                }
            }

            VStack(alignment: .leading, spacing: 5) {
                GeometryReader { geo in
                    let trackW = max(8, geo.size.width)
                    let clamped = min(1.0, max(0.0, fraction ?? 0))
                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(tint.opacity(0.18))
                        if fraction != nil {
                            Capsule()
                                .fill(
                                    LinearGradient(
                                        colors: [tint.opacity(0.55), tint],
                                        startPoint: .leading,
                                        endPoint: .trailing
                                    )
                                )
                                .frame(width: max(6, trackW * clamped))
                            Circle()
                                .fill(Color.white)
                                .overlay(Circle().stroke(tint.opacity(0.7), lineWidth: 1))
                                .frame(width: 8, height: 8)
                                .shadow(color: tint.opacity(0.65), radius: 2)
                                .offset(x: max(0, min(trackW - 8, trackW * clamped - 4)))
                        }
                    }
                }
                .frame(height: 5)

                Text(status)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(value != nil ? tint : .secondary)
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 12, cornerRadius: 18, glow: tint)
    }

    private var sleepSummaryCard: some View {
        let sleep = store.todaySleep
        return VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: "moon.stars.fill")
                    .font(.title3)
                    .foregroundStyle(QoreColors.sleep)
                    .frame(width: 42, height: 42)
                    .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(QoreColors.sleep.opacity(0.16)))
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
                    MetricPillBadge(text: "Score \(score)", color: QoreColors.sleep)
                } else if store.sleepStreakDays >= 2 {
                    MetricPillBadge(text: "\(store.sleepStreakDays)d", systemImage: "flame.fill", color: QoreColors.sleep)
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
                            Capsule().fill(Color.indigo).frame(width: max(4, geo.size.width * Double(d) / total))
                        }
                        if let l = sleep.lightMinutes, l > 0 {
                            Capsule().fill(Color.blue).frame(width: max(4, geo.size.width * Double(l) / total))
                        }
                        if let r = sleep.remMinutes, r > 0 {
                            Capsule().fill(Color.cyan).frame(width: max(4, geo.size.width * Double(r) / total))
                        }
                        if let a = sleep.awakeMinutes, a > 0 {
                            Capsule().fill(Color.orange).frame(width: max(4, geo.size.width * Double(a) / total))
                        }
                    }
                }
                .frame(height: 7)

                HStack(spacing: 12) {
                    stageDot("Deep", minutes: sleep.deepMinutes, color: .indigo)
                    stageDot("Core", minutes: sleep.lightMinutes, color: .blue)
                    stageDot("REM", minutes: sleep.remMinutes, color: .cyan)
                    stageDot("Awake", minutes: sleep.awakeMinutes, color: .orange)
                }
            }
        }
        .qoreCard(padding: 16, cornerRadius: 20, glow: QoreColors.sleep)
    }

    @ViewBuilder
    private func stageDot(_ title: String, minutes: Int?, color: Color) -> some View {
        if let mins = minutes, mins > 0 {
            HStack(spacing: 4) {
                Circle().fill(color).frame(width: 6, height: 6)
                Text("\(title) \(DateUtils.formatDurationMinutes(mins))")
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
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
                    .background(RoundedRectangle(cornerRadius: 9, style: .continuous).fill(QoreColors.strength.opacity(0.16)))
                Spacer()
                if stats.streakDays > 0 {
                    Text("\(stats.streakDays)d")
                        .font(.caption2.weight(.bold).monospacedDigit())
                        .foregroundStyle(QoreColors.strength)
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
        .qoreCard(padding: 14, cornerRadius: 18, glow: QoreColors.strength)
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
                    .background(RoundedRectangle(cornerRadius: 9, style: .continuous).fill(Color.teal.opacity(0.16)))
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
        .qoreCard(padding: 14, cornerRadius: 18, glow: .teal)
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
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(QoreColors.strength)
            }

            Chart {
                RuleMark(y: .value("Goal", goal))
                    .foregroundStyle(QoreColors.steps.opacity(0.45))
                    .lineStyle(StrokeStyle(lineWidth: 1, dash: [4, 4]))

                ForEach(weekWindow, id: \.dateIso) { item in
                    let steps = item.record?.steps ?? 0
                    BarMark(
                        x: .value("Day", DateUtils.weekdayShort(iso: item.dateIso)),
                        y: .value("Steps", steps)
                    )
                    .cornerRadius(6)
                    .foregroundStyle(
                        item.dateIso == store.todayIso
                            ? QoreColors.steps.gradient
                            : (steps >= goal ? QoreColors.steps.opacity(0.75).gradient : QoreColors.steps.opacity(0.38).gradient)
                    )
                }
            }
            .chartYAxis(.hidden)
            .frame(height: 132)
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    private func insightRow(_ insight: HealthInsight) -> some View {
        let tint: Color = insight.tone == .positive ? QoreColors.success : (insight.tone == .caution ? QoreColors.caution : QoreColors.distance)
        let icon = insight.tone == .positive ? "checkmark.seal.fill" : (insight.tone == .caution ? "exclamationmark.triangle.fill" : "sparkles")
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
        .qoreCard(padding: 14, cornerRadius: 16, glow: tint)
    }
}
