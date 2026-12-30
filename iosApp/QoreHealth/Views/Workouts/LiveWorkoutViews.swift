import SwiftUI

struct WorkoutSetupSheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveWorkoutController.self) private var controller
    @Environment(\.dismiss) private var dismiss

    @State private var category: WorkoutCategory = .run
    @State private var trackGps = true
    @State private var trackSteps = true
    @State private var useCountdown = true
    @State private var goalType = 0 // 0 none, 1 time, 2 distance
    @State private var targetMinutes = 30
    @State private var targetKm = 5.0

    var body: some View {
        NavigationStack {
            Form {
                Section("Activity Type") {
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 84), spacing: 8)], spacing: 8) {
                        ForEach(WorkoutCategory.allCases) { cat in
                            Button {
                                category = cat
                                trackGps = cat.isOutdoor
                                if !cat.supportsDistance && goalType == 2 { goalType = 0 }
                                Haptics.selection()
                            } label: {
                                VStack(spacing: 6) {
                                    Image(systemName: cat.sfSymbol).font(.title3).frame(height: 24)
                                    Text(cat.displayName).font(.caption.weight(.medium))
                                }
                                .frame(maxWidth: .infinity, minHeight: 62)
                                .padding(.vertical, 8)
                                .background(RoundedRectangle(cornerRadius: 12, style: .continuous).fill(category == cat ? QoreColors.distance.opacity(0.18) : Color(.tertiarySystemFill)))
                                .foregroundStyle(category == cat ? QoreColors.distance : .primary)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.vertical, 4)
                }

                Section("Goal") {
                    Picker("Target", selection: $goalType) {
                        Text("Open").tag(0)
                        Text("Time").tag(1)
                        if category.supportsDistance { Text("Distance").tag(2) }
                    }
                    .pickerStyle(.segmented)
                    if goalType == 1 {
                        Stepper("\(targetMinutes) minutes", value: $targetMinutes, in: 5...240, step: 5)
                    } else if goalType == 2 {
                        let dUnit = GymMath.distanceUnit(for: store.state.weightUnit).label
                        Stepper(String(format: "%.1f %@", targetKm, dUnit), value: $targetKm, in: 1...50, step: 0.5)
                    }
                }

                Section("Sensors") {
                    if category.isOutdoor {
                        Toggle("Record GPS Route", isOn: $trackGps)
                    }
                    Toggle("Track Steps", isOn: $trackSteps)
                    Toggle("3-2-1 Countdown", isOn: $useCountdown)
                }
            }
            .navigationTitle("Start Workout")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Start") {
                        let meters = GymMath.displayToMeters(targetKm, weightUnit: store.state.weightUnit)
                        let goal: WorkoutGoal = goalType == 1 ? .time(minutes: targetMinutes) : (goalType == 2 ? .distance(meters: meters) : .none)
                        dismiss()
                        controller.startWorkout(category: category, goal: goal, trackGps: trackGps, trackSteps: trackSteps, useCountdown: useCountdown)
                    }
                    .fontWeight(.bold)
                }
            }
        }
    }
}

struct ActiveWorkoutView: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveWorkoutController.self) private var controller
    @Environment(\.dismiss) private var dismiss
    @State private var showFinishConfirm = false

    var body: some View {
        let w = controller.workout
        NavigationStack {
            VStack(spacing: 20) {
                if w.phase == .countdown {
                    Spacer()
                    Text("\(max(1, w.countdownSeconds))")
                        .font(.system(size: 120, weight: .bold, design: .rounded))
                        .foregroundStyle(QoreColors.distance)
                        .contentTransition(.numericText())
                    Text("Get ready for your \(w.category.displayName.lowercased())")
                        .font(.headline)
                        .foregroundStyle(.secondary)
                    Spacer()
                } else {
                    HStack {
                        MetricPillBadge(text: w.category.displayName, systemImage: w.category.sfSymbol, color: QoreColors.distance)
                        Spacer()
                        if w.trackGps {
                            MetricPillBadge(
                                text: w.gpsStatus.label,
                                systemImage: w.gpsStatus == .locked ? "location.fill" : "location",
                                color: w.gpsStatus == .locked ? .green : .orange
                            )
                        }
                    }

                    Text(HealthMath.formatTimer(w.elapsedMs))
                        .font(.system(size: 64, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .padding(.top, 12)

                    if let prog = HealthMath.workoutGoalProgress(goal: w.goal, elapsedMs: w.elapsedMs, distanceMeters: w.distanceMeters) {
                        ProgressView(value: min(1, max(0, prog)))
                            .tint(QoreColors.distance)
                    }

                    LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                        if w.category.supportsDistance {
                            liveMetric("Distance", value: GymMath.formatDistance(w.distanceMeters, weightUnit: store.state.weightUnit), tint: QoreColors.distance)
                            liveMetric("Avg Pace", value: GymMath.formatPace(secPerKm: w.avgPaceSecPerKm ?? 0, weightUnit: store.state.weightUnit), tint: .primary)
                        }
                        if w.trackSteps {
                            liveMetric("Steps", value: DateUtils.formatSteps(w.steps), tint: QoreColors.steps)
                        }
                        if let hr = w.liveHeartRateBpm {
                            let maxHr = HealthMath.estimateMaxHeartRate(ageYears: store.state.calcAge)
                            let zone = HealthMath.heartRateZoneFor(bpm: hr, maxHrBpm: maxHr)
                            liveMetric("Heart Rate · Z\(zone.rawValue) \(zone.label)", value: "\(hr) bpm", tint: QoreColors.heart)
                        }
                    }

                    if w.routePoints.count >= 2 {
                        RouteMapCanvas(points: w.routePoints)
                            .frame(height: 150)
                    }

                    Spacer()

                    if w.screenLocked {
                        Button {
                            controller.toggleScreenLock()
                        } label: {
                            Label("Unlock Controls", systemImage: "lock.open.fill")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.borderedProminent)
                        .controlSize(.large)
                    } else {
                        HStack(spacing: 16) {
                            Button {
                                controller.toggleScreenLock()
                            } label: {
                                Image(systemName: "lock.fill")
                                    .frame(width: 52, height: 52)
                            }
                            .buttonStyle(.bordered)
                            .clipShape(Circle())
                            .accessibilityLabel("Lock controls")

                            Button {
                                controller.togglePause()
                            } label: {
                                Image(systemName: w.phase == .paused ? "play.fill" : "pause.fill")
                                    .font(.title2)
                                    .frame(width: 72, height: 72)
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(w.phase == .paused ? .green : .orange)
                            .clipShape(Circle())
                            .accessibilityLabel(w.phase == .paused ? "Resume workout" : "Pause workout")

                            Button {
                                controller.recordManualLap()
                            } label: {
                                Image(systemName: "flag.fill")
                                    .frame(width: 52, height: 52)
                            }
                            .buttonStyle(.bordered)
                            .clipShape(Circle())
                            .accessibilityLabel("Record lap")
                        }

                        Button(role: .destructive) {
                            showFinishConfirm = true
                        } label: {
                            Label("Finish Workout", systemImage: "stop.fill")
                                .font(.headline)
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.bordered)
                        .controlSize(.large)
                        .confirmationDialog("Finish this workout?", isPresented: $showFinishConfirm, titleVisibility: .visible) {
                            Button("Finish & Save") {
                                controller.finishWorkout()
                            }
                            Button("Keep Going", role: .cancel) {}
                        }
                    }
                }
            }
            .padding(20)
            .background(QoreColors.groupedBackground)
            .navigationTitle(w.category.displayName)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Minimize") { dismiss() }
                }
            }
        }
    }

    private func liveMetric(_ title: String, value: String, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(title).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.title2.bold().monospacedDigit()).foregroundStyle(tint)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .qoreCard(padding: 14, cornerRadius: 16)
    }
}

struct WorkoutSummarySheet: View {
    @Environment(QoreStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    let session: WorkoutSession
    let detail: WorkoutDetail?

    var body: some View {
        let isKm = GymMath.distanceUnit(for: store.state.weightUnit) == .km
        let splitPrefix = isKm ? "KM" : "Split"
        return NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if let pts = detail?.routePoints, pts.count >= 2 {
                        RouteMapCanvas(points: pts)
                            .frame(height: 220)
                    }

                    VStack(alignment: .leading, spacing: 10) {
                        Text(session.title).font(.title2.bold())
                        Text(DateUtils.shortMonthDay(epochMs: session.startEpochMs) + " · " + DateUtils.timeString(epochMs: session.startEpochMs))
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                        Divider()
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], alignment: .leading, spacing: 12) {
                            summaryMetric("Duration", "\(session.durationMinutes) min")
                            if let d = session.distanceMeters {
                                summaryMetric("Distance", GymMath.formatDistance(d, weightUnit: store.state.weightUnit))
                            }
                            if let kcal = session.caloriesKcal {
                                summaryMetric("Energy", "\(kcal) kcal")
                            }
                            if let hr = session.avgHeartRateBpm {
                                summaryMetric("Avg Heart Rate", "\(hr) bpm")
                            }
                            if let pace = detail?.avgPaceSecPerKm {
                                summaryMetric("Avg Pace", GymMath.formatPace(secPerKm: pace, weightUnit: store.state.weightUnit))
                            }
                            if let steps = detail?.steps {
                                summaryMetric("Steps", DateUtils.formatSteps(steps))
                            }
                        }
                    }
                    .qoreCard(padding: 16, cornerRadius: 20)

                    if let splits = detail?.splits, !splits.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Splits").font(.headline)
                            ForEach(splits) { sp in
                                HStack {
                                    Text(sp.isAutoKm ? "\(splitPrefix) \(sp.index)" : "Lap \(sp.index)")
                                        .font(.subheadline.weight(.semibold))
                                    Spacer()
                                    if sp.isAutoKm, let p = sp.avgPaceSecPerKm,
                                       (sp.distanceMeters == nil || abs((sp.distanceMeters ?? 1000) - 1000) < 20) {
                                        Text(GymMath.formatPace(secPerKm: p, weightUnit: store.state.weightUnit))
                                            .foregroundStyle(.secondary)
                                            .monospacedDigit()
                                    } else {
                                        Text(HealthMath.formatTimer(sp.durationMs)).monospacedDigit()
                                        if let p = sp.avgPaceSecPerKm {
                                            Text(GymMath.formatPace(secPerKm: p, weightUnit: store.state.weightUnit))
                                                .foregroundStyle(.secondary)
                                                .monospacedDigit()
                                        }
                                    }
                                }
                                .font(.subheadline)
                            }
                        }
                        .qoreCard(padding: 16, cornerRadius: 20)
                    }
                }
                .padding(16)
            }
            .background(QoreColors.groupedBackground)
            .navigationTitle("Summary")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } }
            }
        }
    }

    private func summaryMetric(_ label: String, _ value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(label).font(.caption).foregroundStyle(.secondary)
            Text(value).font(.headline.monospacedDigit())
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}
