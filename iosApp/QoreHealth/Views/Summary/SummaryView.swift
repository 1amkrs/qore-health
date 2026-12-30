import Charts
import SwiftUI

struct SummaryView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble
    @Environment(LiveGymController.self) private var gym

    @State private var heartRouteMetric: HeartHealthView.VitalMetric?
    @State private var showHeartNav = false

    private var weekWindow: [(dateIso: String, record: ActivityRecord?)] {
        HealthMath.activityCalendarWindow(activities: store.state.activities, endDateIso: store.todayIso, days: 7)
    }

    private var weeklyAverageSteps: Int {
        let nonZero = weekWindow.compactMap { $0.record?.steps }.filter { $0 > 0 }
        guard !nonZero.isEmpty else { return 0 }
        return Int((Double(nonZero.reduce(0, +)) / Double(nonZero.count)).rounded())
    }

    private var peakStepsDay: Int {
        weekWindow.compactMap { $0.record?.steps }.max() ?? 0
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 18) {
                    header

                    #if DEBUG
                    if !store.isDemoModeEnabled && store.state.activities.isEmpty && ble.connectionState != .connected {
                        demoLoadRow
                    }
                    #endif

                    // 1. Primary Hero Showcase: Activity Rings & Steps
                    Button {
                        Haptics.selection()
                        store.selectedTab = .activity
                    } label: {
                        activityHero
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // 2. Sleek 3-Column Vitals Strip (SpO₂ | HRV | Stress)
                    VitalsTripleStrip(
                        spo2Text: store.todayVitals?.spo2Percent.map { "\($0)%" } ?? "—",
                        hrvText: store.todayVitals?.hrvMs.map { "\($0) ms" } ?? "—",
                        stressText: store.todayVitals?.stressScore.map { "\($0)" } ?? "—",
                        onTapSpo2: { heartRouteMetric = .spo2; showHeartNav = true },
                        onTapHrv: { heartRouteMetric = .hrv; showHeartNav = true },
                        onTapStress: { heartRouteMetric = .stress; showHeartNav = true }
                    )

                    // 3. Secondary Showcase Row: Heart & Sleep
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

                    // 4. Tertiary Showcase Row: Body Score & Next Workout
                    HStack(alignment: .top, spacing: 12) {
                        NavigationLink {
                            BodyCompositionView()
                        } label: {
                            bodyScoreCard
                        }
                        .buttonStyle(QorePressButtonStyle())

                        nextWorkoutCard
                    }

                    // 5. Weekly Trend & Streak Card
                    weeklyCard

                    // 6. Recent Workouts Horizontal Carousel
                    if !store.state.workouts.isEmpty {
                        recentWorkoutsStrip
                    }

                    // Quiet privacy footer
                    HStack(spacing: 5) {
                        Image(systemName: "lock.fill")
                            .font(.caption2)
                        Text("Stored privately on this iPhone")
                            .font(.caption)
                    }
                    .foregroundStyle(.tertiary)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 2)
                }
                .padding(.horizontal, 16)
                .padding(.top, 8)
                .padding(.bottom, 108)
            }
            .background(QoreCanvasBackground(tint: QoreColors.lime))
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(isPresented: $showHeartNav) {
                HeartHealthView(initialMetric: heartRouteMetric ?? .heartRate)
            }
        }
    }

    // MARK: - Editorial Header

    private var header: some View {
        let now = Date()
        let displayName = store.state.goals.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        let nameText = displayName.isEmpty ? "Friend" : displayName
        let initial = String(nameText.prefix(1)).uppercased()
        let connected = ble.connectionState == .connected

        return HStack(alignment: .center, spacing: 12) {
            ZStack {
                Circle()
                    .strokeBorder(
                        LinearGradient(colors: [QoreColors.lime, QoreColors.steps.opacity(0.6)], startPoint: .topLeading, endPoint: .bottomTrailing),
                        lineWidth: 2
                    )
                    .frame(width: 44, height: 44)
                Circle()
                    .fill(QoreColors.cardTopSurface)
                    .frame(width: 38, height: 38)
                Text(initial)
                    .font(.system(.headline, design: .rounded).weight(.bold))
                    .foregroundStyle(QoreColors.strength)
            }

            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(DateUtils.greetingDate(now).uppercased())
                        .font(.caption2.weight(.bold))
                        .tracking(0.6)
                        .foregroundStyle(.secondary)
                    #if DEBUG
                    if store.isDemoModeEnabled {
                        Text("DEMO")
                            .font(.system(size: 9, weight: .black))
                            .foregroundStyle(QoreColors.onLime)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 1)
                            .background(Capsule().fill(QoreColors.lime))
                    }
                    #endif
                }
                Text("\(DateUtils.timeGreeting(now)), \(nameText)")
                    .font(.system(size: 24, weight: .bold, design: .rounded))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.74)
            }

            Spacer(minLength: 4)

            NavigationLink {
                DeviceView()
            } label: {
                ZStack(alignment: .topTrailing) {
                    Image(systemName: connected ? "applewatch.radiowaves.left.and.right" : "applewatch")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(connected ? QoreColors.steps : .secondary)
                        .frame(width: 38, height: 38)
                        .background(Circle().fill(connected ? QoreColors.steps.opacity(0.16) : QoreColors.cardTopSurface))
                        .overlay(Circle().strokeBorder(QoreColors.cardStroke, lineWidth: 0.6))
                    if connected {
                        Circle()
                            .fill(QoreColors.steps)
                            .frame(width: 8, height: 8)
                            .offset(x: -2, y: 2)
                    }
                }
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
                    .frame(width: 38, height: 38)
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
            HStack(spacing: 12) {
                QoreIconBadge(systemImage: "sparkles", tint: QoreColors.strength, size: 32, iconSize: 14)
                VStack(alignment: .leading, spacing: 1) {
                    Text("Preview with Sample Data")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.primary)
                    Text("Debug builds only · removable anytime")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Text("Load")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(QoreColors.onLime)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(Capsule().fill(QoreColors.lime))
            }
            .qoreCard(padding: 12, cornerRadius: 16, tint: QoreColors.strength)
        }
        .buttonStyle(QorePressButtonStyle())
    }
    #endif

    // MARK: - Activity Hero Card

    private var activityHero: some View {
        let steps = store.todayActivity?.steps ?? 0
        let stepGoal = max(1, store.state.goals.dailySteps)
        let stepsFrac = Double(steps) / Double(stepGoal)

        let kcal = store.todayActivity?.caloriesKcal ?? 0
        let energyFrac = Double(kcal) / Double(max(1, store.state.goals.dailyCaloriesKcal))

        let sleepMin = store.todaySleep?.totalDurationMinutes ?? 0
        let sleepFrac = Double(sleepMin) / Double(max(1, store.state.goals.dailySleepMinutes))

        let distKm = store.todayActivity.map { DateUtils.formatDistanceKm($0.distanceMeters) } ?? "—"
        let remaining = max(0, stepGoal - steps)

        return VStack(spacing: 16) {
            HStack(spacing: 16) {
                VStack(alignment: .leading, spacing: 6) {
                    HStack(spacing: 6) {
                        Image(systemName: "figure.walk")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(QoreColors.steps)
                        Text("TODAY'S ACTIVITY")
                            .font(.caption2.weight(.bold))
                            .tracking(0.6)
                            .foregroundStyle(.secondary)
                    }
                    Text(DateUtils.formatSteps(steps))
                        .font(.system(size: 46, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .contentTransition(.numericText())
                        .foregroundStyle(.primary)
                        .minimumScaleFactor(0.72)
                        .lineLimit(1)

                    Text(steps == 0 ? "Goal \(DateUtils.formatSteps(stepGoal)) steps" : (remaining == 0 ? "Daily step goal reached" : "\(DateUtils.formatSteps(remaining)) steps remaining"))
                        .font(.subheadline)
                        .foregroundStyle(.secondary)

                    // Compact 3-pill goal percentages
                    HStack(spacing: 10) {
                        RingLegendItem(color: QoreColors.steps, label: "", value: "\(Int((min(9.99, stepsFrac) * 100).rounded()))%")
                        RingLegendItem(color: QoreColors.energy, label: "", value: "\(Int((min(9.99, energyFrac) * 100).rounded()))%")
                        RingLegendItem(color: QoreColors.sleep, label: "", value: "\(Int((min(9.99, sleepFrac) * 100).rounded()))%")
                    }
                    .padding(.top, 2)
                }

                Spacer(minLength: 4)

                TripleActivityRingsView(
                    stepsProgress: stepsFrac,
                    energyProgress: energyFrac,
                    sleepProgress: sleepFrac,
                    lineWidth: 12,
                    gap: 15
                )
                .frame(width: 124, height: 124)
            }

            // Sleek inline Distance / Energy / Active bar
            HStack(spacing: 0) {
                miniHeroStat(icon: "location.fill", tint: QoreColors.distance, value: distKm, label: "Distance")
                Rectangle().fill(Color.secondary.opacity(0.2)).frame(width: 0.75, height: 24)
                miniHeroStat(icon: "flame.fill", tint: QoreColors.energy, value: "\(DateUtils.formatSteps(kcal))", label: "kcal")
                Rectangle().fill(Color.secondary.opacity(0.2)).frame(width: 0.75, height: 24)
                miniHeroStat(icon: "bolt.fill", tint: QoreColors.strength, value: "\(store.todayActivity?.activeMinutes ?? 0)m", label: "Active")
            }
            .padding(.top, 4)
            .padding(.vertical, 8)
            .background(Color.primary.opacity(0.035), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .qoreHeroCard(tint: QoreColors.steps, padding: 20, cornerRadius: 24)
    }

    private func miniHeroStat(icon: String, tint: Color, value: String, label: String) -> some View {
        VStack(spacing: 2) {
            HStack(spacing: 4) {
                Image(systemName: icon)
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(tint)
                Text(value)
                    .font(.subheadline.weight(.bold).monospacedDigit())
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            Text(label)
                .font(.caption2)
                .foregroundStyle(.secondary)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity)
    }

    // MARK: - Heart & Sleep Cards

    private var heartCard: some View {
        let samples = store.todayHeartRateSamples
        let latest = samples.last?.bpm ?? store.todayVitals?.avgHeartRateBpm
        let vals = samples.suffix(28).map { Double($0.bpm) }
        let lo = samples.map(\.bpm).min()
        let hi = samples.map(\.bpm).max()

        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                QoreIconBadge(systemImage: "heart.fill", tint: QoreColors.heart, size: 28, iconSize: 13, cornerRadius: 8)
                Text("Heart")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Spacer()
                if let lo, let hi {
                    Text("\(lo)–\(hi)")
                        .font(.caption2.weight(.semibold).monospacedDigit())
                        .foregroundStyle(.secondary)
                }
            }

            HStack(alignment: .firstTextBaseline, spacing: 3) {
                Text(latest.map { "\($0)" } ?? "—")
                    .font(.system(size: 32, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(.primary)
                if latest != nil {
                    Text("bpm")
                        .font(.caption.weight(.medium))
                        .foregroundStyle(.secondary)
                }
            }

            Spacer(minLength: 0)

            if vals.count >= 2 {
                MiniSparkline(values: vals, tint: QoreColors.heart, lineWidth: 2.2)
                    .frame(height: 38)
            } else {
                Text(store.todayVitals?.restingHeartRateBpm.map { "Resting \($0) bpm" } ?? "Sync to view trend")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(height: 38, alignment: .bottomLeading)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 152, alignment: .leading)
        .qoreCard(padding: 15, cornerRadius: 22, tint: QoreColors.heart)
    }

    private var sleepCard: some View {
        let sleep = store.todaySleep
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                QoreIconBadge(systemImage: "moon.stars.fill", tint: QoreColors.sleep, size: 28, iconSize: 13, cornerRadius: 8)
                Text("Sleep")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Spacer()
                if let score = sleep?.sleepScore {
                    Text("\(score)")
                        .font(.caption2.weight(.bold).monospacedDigit())
                        .foregroundStyle(QoreColors.sleep)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(QoreColors.sleep.opacity(0.16)))
                }
            }

            Text(sleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "—")
                .font(.system(size: 32, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(.primary)
                .lineLimit(1)
                .minimumScaleFactor(0.75)

            Spacer(minLength: 0)

            if let sleep, sleep.hasStageBreakdown {
                VStack(alignment: .leading, spacing: 7) {
                    SleepStageStrip(session: sleep, height: 11)
                    HStack {
                        Text(DateUtils.timeString(epochMs: sleep.startEpochMs))
                        Spacer()
                        Text(DateUtils.timeString(epochMs: sleep.endEpochMs))
                    }
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(.secondary)
                }
            } else {
                Text("No sleep logged")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(height: 38, alignment: .bottomLeading)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 152, alignment: .leading)
        .qoreCard(padding: 15, cornerRadius: 22, tint: QoreColors.sleep)
    }

    // MARK: - Body Score & Next Workout Row

    private var bodyScoreCard: some View {
        let report = store.latestBodyCompositionReport()
        let unit = store.state.weightUnit
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                QoreIconBadge(systemImage: "scalemass.fill", tint: QoreColors.strength, size: 28, iconSize: 13, cornerRadius: 8)
                Text("Body")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Spacer()
            }

            if let r = report {
                HStack(alignment: .center, spacing: 6) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(String(format: "%.1f", GymMath.kgToDisplay(r.weightKg, unit: unit)))
                            .font(.system(size: 22, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(.primary)
                            .lineLimit(1)
                            .minimumScaleFactor(0.72)
                        Text("\(unit.label) · \(String(format: "%.0f%%", r.bodyFatPercent)) fat")
                            .font(.caption2.weight(.medium))
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                    Spacer(minLength: 2)
                    ScoreArcGauge(score: r.bodyScore, tint: QoreColors.strength, size: 50, lineWidth: 4.5)
                }
            } else {
                Text("—")
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(.primary)
                Text("Step on scale")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 118, alignment: .leading)
        .qoreCard(padding: 15, cornerRadius: 22)
    }

    private var nextWorkoutCard: some View {
        let routine = store.todayRoutine
        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                QoreIconBadge(systemImage: "dumbbell.fill", tint: QoreColors.strength, size: 28, iconSize: 12, cornerRadius: 8)
                Text("Up Next")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Spacer()
            }

            Text(routine?.name ?? "Strength")
                .font(.title3.bold())
                .foregroundStyle(.primary)
                .lineLimit(1)

            Spacer(minLength: 0)

            Button {
                Haptics.light()
                if let routine {
                    gym.startRoutine(routine)
                } else {
                    store.selectedTab = .workouts
                }
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "play.fill")
                        .font(.caption2.weight(.bold))
                    Text(routine == nil ? "Open" : "Start")
                        .font(.caption.weight(.bold))
                }
                .foregroundStyle(QoreColors.onLime)
                .frame(maxWidth: .infinity)
                .padding(.vertical, 8)
                .background(Capsule().fill(QoreColors.lime))
            }
            .buttonStyle(QorePressButtonStyle())
        }
        .frame(maxWidth: .infinity, minHeight: 118, alignment: .leading)
        .qoreHeroCard(tint: QoreColors.lime, padding: 15, cornerRadius: 22)
    }

    // MARK: - Weekly Chart & Streak Card

    private var weeklyCard: some View {
        let goal = max(1, store.state.goals.dailySteps)
        let streakItems = weekWindow.map { item -> (label: String, isActive: Bool, isToday: Bool) in
            let steps = item.record?.steps ?? 0
            return (String(DateUtils.weekdayShort(iso: item.dateIso).prefix(1)), steps >= goal, item.dateIso == store.todayIso)
        }

        return VStack(alignment: .leading, spacing: 14) {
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
                if peakStepsDay > 0 {
                    MetricPillBadge(
                        text: "Peak \(DateUtils.formatSteps(peakStepsDay))",
                        systemImage: "trophy.fill",
                        color: QoreColors.energy
                    )
                }
            }

            Chart {
                RuleMark(y: .value("Goal", goal))
                    .foregroundStyle(QoreColors.steps.opacity(0.35))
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
                            ? AnyShapeStyle(LinearGradient(colors: [QoreColors.lime, QoreColors.steps], startPoint: .top, endPoint: .bottom))
                            : AnyShapeStyle(steps >= goal ? QoreColors.steps.opacity(0.75) : Color.secondary.opacity(0.24))
                    )
                }
            }
            .chartYAxis(.hidden)
            .frame(height: 112)

            WeeklyStreakStrip(days: streakItems, activeTint: QoreColors.steps, activeInk: .white)
        }
        .qoreCard(padding: 18, cornerRadius: 22)
    }

    // MARK: - Recent Workouts Carousel

    private var recentWorkoutsStrip: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Recent Workouts")
                    .font(.headline)
                Spacer()
                Button("See All") {
                    store.selectedTab = .activity
                }
                .font(.caption.weight(.semibold))
                .foregroundStyle(QoreColors.strength)
            }
            .padding(.horizontal, 2)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(store.state.workouts.prefix(5)) { session in
                        let cat = WorkoutCategory(rawValue: session.category) ?? .other
                        let detail = store.state.workoutDetails[session.id]
                        Button {
                            store.pendingWorkoutSummary = (session, detail ?? WorkoutDetail(workoutId: session.id))
                        } label: {
                            HStack(spacing: 12) {
                                if let pts = detail?.routePoints, pts.count >= 2 {
                                    RouteThumbnailView(points: pts, strokeColor: QoreColors.distance)
                                        .frame(width: 56, height: 56)
                                } else {
                                    QoreIconBadge(systemImage: cat.sfSymbol, tint: QoreColors.distance, size: 52, iconSize: 22, cornerRadius: 14)
                                }
                                VStack(alignment: .leading, spacing: 3) {
                                    Text(session.title)
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(.primary)
                                        .lineLimit(1)
                                    Text("\(session.durationMinutes) min" + (session.distanceMeters.map { " · \(DateUtils.formatDistanceKm($0))" } ?? ""))
                                        .font(.caption.monospacedDigit())
                                        .foregroundStyle(.secondary)
                                    Text(DateUtils.shortMonthDay(epochMs: session.startEpochMs))
                                        .font(.caption2)
                                        .foregroundStyle(.tertiary)
                                }
                            }
                            .frame(width: 210, alignment: .leading)
                            .qoreCard(padding: 12, cornerRadius: 18)
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }
                }
            }
        }
    }
}
