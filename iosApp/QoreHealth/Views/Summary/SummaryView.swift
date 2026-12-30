import Charts
import SwiftUI

struct SummaryView: View {
    @Environment(QoreStore.self) private var store
    @Environment(BLEManager.self) private var ble
    @Environment(LiveGymController.self) private var gym
    @Environment(LiveWorkoutController.self) private var workout

    @State private var heartRouteMetric: HeartHealthView.VitalMetric?
    @State private var showHeartNav = false

    private var weekWindow: [(dateIso: String, record: ActivityRecord?)] {
        HealthMath.activityCalendarWindow(activities: store.state.activities, endDateIso: store.todayIso, days: 7)
    }

    private var sleepWeekMap: [String: SleepSession] {
        var map: [String: SleepSession] = [:]
        for s in store.state.sleepSessions {
            map[s.dateIso] = s
        }
        return map
    }

    private var stepBuckets: [Double] {
        let raw = HealthMath.twoHourStepBuckets(store.todayActivity?.hourlyBreakdown ?? []).map { Double($0.steps) }
        return raw.isEmpty ? Array(repeating: 0, count: 12) : raw
    }

    var body: some View {
        let streak = GymAwardsEngine.computeRestDayAwareStreak(sessions: store.state.gymSessions, plannedRestDays: store.plannedRestDays)
        let awards = GymAwardsEngine.computeAwards(
            sessions: store.state.gymSessions,
            streakDays: streak,
            bodyLogCount: store.state.bodyMeasures.count,
            recoveryCount: store.state.recoverySessions.count,
            journalCount: store.state.journalEntries.count
        )

        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) {
                    header

                    #if DEBUG
                    if !store.isDemoModeEnabled && store.state.activities.isEmpty && ble.connectionState != .connected {
                        demoLoadRow
                    }
                    #endif

                    // 1. Signature Apple Fitness Activity Ring Card (Rings left + stacked fractions right)
                    Button {
                        Haptics.selection()
                        store.selectedTab = .activity
                    } label: {
                        activityRingCard
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // 2. Apple Fitness 2×2 Summary Tiles (neutral #1C1C1E, color strictly in data!)
                    LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                        Button {
                            store.selectedTab = .activity
                        } label: {
                            stepCountTile
                        }
                        .buttonStyle(QorePressButtonStyle())

                        NavigationLink {
                            HeartHealthView()
                        } label: {
                            heartTile
                        }
                        .buttonStyle(QorePressButtonStyle())

                        NavigationLink {
                            SleepView()
                        } label: {
                            sleepTile
                        }
                        .buttonStyle(QorePressButtonStyle())

                        NavigationLink {
                            BodyCompositionView()
                        } label: {
                            bodyTile
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }

                    // 3. Sleek 3-Column Vitals Strip
                    VitalsTripleStrip(
                        spo2Text: store.todayVitals?.spo2Percent.map { "\($0)%" } ?? "—",
                        hrvText: store.todayVitals?.hrvMs.map { "\($0) ms" } ?? "—",
                        stressText: store.todayVitals?.stressScore.map { "\($0)" } ?? "—",
                        onTapSpo2: { heartRouteMetric = .spo2; showHeartNav = true },
                        onTapHrv: { heartRouteMetric = .hrv; showHeartNav = true },
                        onTapStress: { heartRouteMetric = .stress; showHeartNav = true }
                    )

                    // 4. Apple Fitness Sessions Card (stacked rows with sport icons & bold colored numbers)
                    sessionsCard

                    // 5. Trends (Apple Fitness signature colored arrow circles!)
                    trendsSection

                    // 6. Awards Shelf (horizontal row of scalloped metallic medals)
                    awardsShelf(awards)
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, (gym.session.isActive || workout.workout.isActive) ? QoreLayout.activeBannerBottomPadding : QoreLayout.tabBottomPadding)
            }
            .background(QoreColors.groupedBackground)
            .toolbar(.hidden, for: .navigationBar)
            .navigationDestination(isPresented: $showHeartNav) {
                HeartHealthView(initialMetric: heartRouteMetric ?? .heartRate)
            }
        }
    }

    // MARK: - Header (Apple Fitness style)

    private var header: some View {
        let now = Date()
        let name = store.state.goals.userName.trimmingCharacters(in: .whitespacesAndNewlines)
        let displayName = name.isEmpty ? "Friend" : name
        let initial = String(displayName.prefix(1)).uppercased()
        let connected = ble.connectionState == .connected

        return HStack(alignment: .bottom, spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                HStack(spacing: 6) {
                    Text(DateUtils.greetingDate(now).uppercased())
                        .font(.caption.weight(.semibold))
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
                Text("Summary")
                    .font(.system(size: 34, weight: .bold))
                    .foregroundStyle(.primary)
            }

            Spacer()

            Button {
                Haptics.light()
                store.showWorkoutSetupSheet = true
            } label: {
                Image(systemName: "plus")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(QoreColors.onLime)
                    .frame(width: 34, height: 34)
                    .background(Circle().fill(QoreColors.lime))
            }
            .buttonStyle(QorePressButtonStyle())
            .accessibilityLabel("Start workout")

            NavigationLink {
                DeviceView()
            } label: {
                Image(systemName: connected ? "applewatch.radiowaves.left.and.right" : "applewatch")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(connected ? QoreColors.steps : .primary)
                    .frame(width: 34, height: 34)
                    .background(Circle().fill(QoreColors.cardBackground))
                    .overlay(Circle().strokeBorder(QoreColors.cardStroke, lineWidth: 0.5))
            }
            .buttonStyle(QorePressButtonStyle())
            .accessibilityLabel("Device")

            Button {
                store.selectedTab = .settings
            } label: {
                Text(initial)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundStyle(.primary)
                    .frame(width: 34, height: 34)
                    .background(Circle().fill(QoreColors.cardBackground))
                    .overlay(Circle().strokeBorder(QoreColors.cardStroke, lineWidth: 0.5))
            }
            .buttonStyle(QorePressButtonStyle())
            .accessibilityLabel("Profile")
        }
        .padding(.horizontal, 2)
        .padding(.bottom, 4)
    }

    #if DEBUG
    private var demoLoadRow: some View {
        Button {
            store.setDemoMode(true)
            Haptics.success()
        } label: {
            HStack(spacing: 10) {
                QoreIconBadge(systemImage: "sparkles", tint: QoreColors.strength, size: 30, iconSize: 13)
                Text("Sample Data")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                Spacer()
                Text("Load")
                    .font(.caption.weight(.bold))
                    .foregroundStyle(QoreColors.onLime)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 5)
                    .background(Capsule().fill(QoreColors.lime))
            }
            .qoreCard(padding: 12, cornerRadius: 16)
        }
        .buttonStyle(QorePressButtonStyle())
    }
    #endif

    // MARK: - Activity Ring Hero Card (Apple Fitness flagship layout)

    private var activityRingCard: some View {
        let steps = store.todayActivity?.steps ?? 0
        let stepGoal = max(1, store.state.goals.dailySteps)
        let kcal = store.todayActivity?.caloriesKcal ?? 0
        let kcalGoal = max(1, store.state.goals.dailyCaloriesKcal)
        let sleepMin = store.todaySleep?.totalDurationMinutes ?? 0
        let sleepGoal = max(1, store.state.goals.dailySleepMinutes)

        return VStack(spacing: 16) {
            HStack(alignment: .center, spacing: 20) {
                TripleActivityRingsView(
                    stepsProgress: Double(steps) / Double(stepGoal),
                    energyProgress: Double(kcal) / Double(kcalGoal),
                    sleepProgress: Double(sleepMin) / Double(sleepGoal),
                    lineWidth: 13,
                    gap: 16
                )
                .frame(width: 128, height: 128)

                VStack(alignment: .leading, spacing: 11) {
                    ringStat(
                        label: "Steps",
                        value: DateUtils.formatSteps(steps),
                        goal: DateUtils.formatSteps(stepGoal),
                        color: QoreColors.steps
                    )
                    ringStat(
                        label: "Energy",
                        value: "\(DateUtils.formatSteps(kcal))",
                        goal: "\(DateUtils.formatSteps(kcalGoal)) kcal",
                        color: QoreColors.energy
                    )
                    ringStat(
                        label: "Sleep",
                        value: DateUtils.formatDurationMinutes(sleepMin),
                        goal: DateUtils.formatDurationMinutes(sleepGoal),
                        color: QoreColors.sleep
                    )
                }
                Spacer(minLength: 0)
            }

            Divider().opacity(0.35)

            // Signature Apple Fitness 7-day miniature rings strip
            MiniDayRingsRow(
                days: weekWindow.map { item in
                    let st = Double(item.record?.steps ?? 0) / Double(stepGoal)
                    let en = Double(item.record?.caloriesKcal ?? 0) / Double(kcalGoal)
                    let sl = Double(sleepWeekMap[item.dateIso]?.totalDurationMinutes ?? 0) / Double(sleepGoal)
                    return MiniDayRingsRow.DayRing(
                        id: item.dateIso,
                        label: String(DateUtils.weekdayShort(iso: item.dateIso).prefix(1)),
                        stepsProgress: st,
                        energyProgress: en,
                        sleepProgress: sl,
                        isToday: item.dateIso == store.todayIso
                    )
                }
            )
        }
        .qoreCard(padding: 18, cornerRadius: 20)
    }

    private func ringStat(label: String, value: String, goal: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(label)
                .font(.caption.weight(.medium))
                .foregroundStyle(.secondary)
            HStack(alignment: .firstTextBaseline, spacing: 2) {
                Text(value)
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(color)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                Text("/\(goal)")
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(color.opacity(0.62))
                    .lineLimit(1)
            }
        }
    }

    // MARK: - 2×2 Summary Grid Tiles

    private var stepCountTile: some View {
        let distText = store.todayActivity.map { GymMath.formatDistance($0.distanceMeters, weightUnit: store.state.weightUnit) } ?? "—"
        return VStack(alignment: .leading, spacing: 8) {
            tileHeader("Distance", tint: QoreColors.distance)
            Text(distText)
                .font(.system(size: 26, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(QoreColors.distance)
                .lineLimit(1)
                .minimumScaleFactor(0.78)
            Spacer(minLength: 0)
            MiniBarHistogram(values: stepBuckets, tint: QoreColors.distance)
        }
        .frame(maxWidth: .infinity, minHeight: 128, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private var heartTile: some View {
        let samples = store.todayHeartRateSamples
        let latest = samples.last?.bpm ?? store.todayVitals?.avgHeartRateBpm
        let vals = samples.suffix(24).map { Double($0.bpm) }
        return VStack(alignment: .leading, spacing: 8) {
            tileHeader("Heart Rate", tint: QoreColors.heart)
            HStack(alignment: .firstTextBaseline, spacing: 3) {
                Text(latest.map { "\($0)" } ?? "—")
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(QoreColors.heart)
                if latest != nil {
                    Text("bpm")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(QoreColors.heart.opacity(0.7))
                }
            }
            Spacer(minLength: 0)
            if vals.count >= 2 {
                MiniSparkline(values: vals, tint: QoreColors.heart, lineWidth: 2, showEndDot: true)
                    .frame(height: 30)
            } else {
                Text(store.todayVitals?.restingHeartRateBpm.map { "Rest \($0)" } ?? "No data")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(height: 30, alignment: .bottomLeading)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 128, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private var sleepTile: some View {
        let sleep = store.todaySleep
        return VStack(alignment: .leading, spacing: 8) {
            tileHeader("Sleep", tint: QoreColors.sleep)
            Text(sleep.map { DateUtils.formatDurationMinutes($0.totalDurationMinutes) } ?? "—")
                .font(.system(size: 26, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(QoreColors.sleep)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
            Spacer(minLength: 0)
            if let sleep, sleep.hasStageBreakdown {
                VStack(alignment: .leading, spacing: 6) {
                    SleepStageStrip(session: sleep, height: 10)
                    Text(sleep.sleepScore.map { "Score \($0)" } ?? DateUtils.timeString(epochMs: sleep.startEpochMs))
                        .font(.caption2.weight(.medium))
                        .foregroundStyle(.secondary)
                }
            } else {
                Text("No data")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .frame(height: 30, alignment: .bottomLeading)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 128, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private var bodyTile: some View {
        let report = store.latestBodyCompositionReport()
        let unit = store.state.weightUnit
        return VStack(alignment: .leading, spacing: 8) {
            tileHeader("Body", tint: QoreColors.strength)
            if let r = report {
                HStack(alignment: .center, spacing: 4) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(String(format: "%.1f", GymMath.kgToDisplay(r.weightKg, unit: unit)))
                            .font(.system(size: 24, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(QoreColors.strength)
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)
                        Text("\(unit.label) · \(String(format: "%.0f%% fat", r.bodyFatPercent))")
                            .font(.caption2.weight(.medium))
                            .foregroundStyle(.secondary)
                    }
                    Spacer(minLength: 2)
                    ScoreArcGauge(score: r.bodyScore, tint: QoreColors.strength, size: 46, lineWidth: 4.5)
                }
            } else {
                Text("—")
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .foregroundStyle(QoreColors.strength)
                Spacer(minLength: 0)
                Text("Log weight")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 128, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 18)
    }

    private func tileHeader(_ title: String, tint: Color) -> some View {
        HStack {
            Text(title)
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(.primary)
            Spacer()
            Image(systemName: "chevron.right")
                .font(.caption2.weight(.bold))
                .foregroundStyle(.tertiary)
        }
    }

    // MARK: - Sessions (Apple Fitness Workouts Stacked Card)

    private var sessionsCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Sessions")
                    .font(.title3.bold())
                Spacer()
                Button("Show More") {
                    store.selectedTab = .activity
                }
                .font(.subheadline)
                .foregroundStyle(QoreColors.strength)
            }
            .padding(.horizontal, 2)

            VStack(spacing: 0) {
                if let routine = store.todayRoutine {
                    Button {
                        gym.startRoutine(routine)
                    } label: {
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "dumbbell.fill", tint: QoreColors.strength, size: 40, iconSize: 16, cornerRadius: 20)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(routine.name)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(.primary)
                                Text("\(routine.exercises.count) exercises")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(QoreColors.strength)
                            }
                            Spacer()
                            Text("Start")
                                .font(.caption.weight(.bold))
                                .foregroundStyle(QoreColors.onLime)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 6)
                                .background(Capsule().fill(QoreColors.lime))
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 12)
                    }
                    .buttonStyle(.plain)

                    if !store.state.workouts.isEmpty {
                        Divider().padding(.leading, 66)
                    }
                }

                ForEach(Array(store.state.workouts.prefix(3).enumerated()), id: \.element.id) { idx, session in
                    if idx > 0 { Divider().padding(.leading, 66) }
                    let cat = WorkoutCategory(rawValue: session.category) ?? .other
                    let detail = store.state.workoutDetails[session.id]
                    let tint: Color = cat.isOutdoor ? QoreColors.distance : QoreColors.strength
                    Button {
                        store.pendingWorkoutSummary = (session, detail ?? WorkoutDetail(workoutId: session.id))
                    } label: {
                        HStack(spacing: 12) {
                            if let pts = detail?.routePoints, pts.count >= 2 {
                                RouteThumbnailView(points: pts, strokeColor: tint)
                                    .frame(width: 40, height: 40)
                            } else {
                                QoreIconBadge(systemImage: cat.sfSymbol, tint: tint, size: 40, iconSize: 16, cornerRadius: 20)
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
                            Text(DateUtils.shortMonthDay(epochMs: session.startEpochMs))
                                .font(.caption)
                                .foregroundStyle(.secondary)
                            Image(systemName: "chevron.right")
                                .font(.caption2.weight(.bold))
                                .foregroundStyle(.tertiary)
                        }
                        .padding(.horizontal, 14)
                        .padding(.vertical, 12)
                    }
                    .buttonStyle(.plain)
                }

                if store.todayRoutine == nil && store.state.workouts.isEmpty {
                    Button {
                        store.showWorkoutSetupSheet = true
                    } label: {
                        HStack(spacing: 12) {
                            QoreIconBadge(systemImage: "figure.run", tint: QoreColors.distance, size: 40, iconSize: 16, cornerRadius: 20)
                            Text("Start a Workout")
                                .font(.subheadline.weight(.semibold))
                                .foregroundStyle(.primary)
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.caption2.weight(.bold))
                                .foregroundStyle(.tertiary)
                        }
                        .padding(14)
                    }
                    .buttonStyle(.plain)
                }
            }
            .qoreCard(padding: 0, cornerRadius: 18)
        }
        .padding(.top, 4)
    }

    // MARK: - Trends (Apple Fitness Arrow Badges)

    private var trendsSection: some View {
        let nonZeroSteps = weekWindow.compactMap { $0.record?.steps }.filter { $0 > 0 }
        let avgSteps = nonZeroSteps.isEmpty ? 0 : nonZeroSteps.reduce(0, +) / nonZeroSteps.count
        let todaySteps = store.todayActivity?.steps ?? 0
        let avgSleep = HealthMath.averageSleepMinutes(store.state.sleepSessions.suffix(7).map { $0 })
        let unit = store.state.weightUnit
        let weightStr = store.latestWeightEntry.map {
            String(format: "%.1f %@", GymMath.kgToDisplay($0.value, unit: unit), unit.label)
        } ?? "—"
        let gymCount = store.state.gymSessions.count

        return VStack(alignment: .leading, spacing: 10) {
            Text("Trends")
                .font(.title3.bold())
                .padding(.horizontal, 2)

            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                TrendArrowTile(title: "Steps", value: DateUtils.formatSteps(avgSteps), isUp: todaySteps >= avgSteps && avgSteps > 0 ? true : (avgSteps == 0 ? nil : false), tint: QoreColors.steps)
                TrendArrowTile(title: "Sleep", value: avgSleep.map { DateUtils.formatDurationMinutes($0) } ?? "—", isUp: avgSleep != nil ? (avgSleep! >= store.state.goals.dailySleepMinutes) : nil, tint: QoreColors.sleep)
                TrendArrowTile(title: "Strength", value: "\(gymCount) lifts", isUp: gymCount > 0 ? true : nil, tint: QoreColors.strength)
                TrendArrowTile(title: "Weight", value: weightStr, isUp: nil, tint: QoreColors.energy)
            }
        }
        .padding(.top, 4)
    }

    // MARK: - Awards Shelf

    private func awardsShelf(_ awards: [AwardBadge]) -> some View {
        let ordered = awards.sorted { $0.unlocked && !$1.unlocked }
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text("Awards")
                    .font(.title3.bold())
                Spacer()
                NavigationLink("Show More") {
                    AwardsView()
                }
                .font(.subheadline)
                .foregroundStyle(QoreColors.strength)
            }
            .padding(.horizontal, 2)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(ordered.prefix(6)) { badge in
                        NavigationLink {
                            AwardsView()
                        } label: {
                            VStack(spacing: 6) {
                                Medal3DView(badge: badge, size: 64)
                                Text(badge.title)
                                    .font(.caption2.weight(.medium))
                                    .foregroundStyle(badge.unlocked ? .primary : .secondary)
                                    .lineLimit(1)
                            }
                            .frame(width: 82)
                            .qoreCard(padding: 10, cornerRadius: 16)
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }
                }
            }
        }
        .padding(.top, 4)
    }
}
