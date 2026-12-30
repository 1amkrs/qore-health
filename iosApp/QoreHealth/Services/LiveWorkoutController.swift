import CoreLocation
import CoreMotion
import Foundation
import Observation

@MainActor
@Observable
final class LiveWorkoutController: NSObject {
    var workout = LiveWorkoutState()
    weak var store: QoreStore?
    weak var bleManager: BLEManager?

    private let locationManager = CLLocationManager()
    private let pedometer = CMPedometer()
    private var timer: Timer?
    private var countdownTask: Task<Void, Never>?

    override init() {
        super.init()
        locationManager.delegate = self
        locationManager.desiredAccuracy = kCLLocationAccuracyBest
        locationManager.distanceFilter = 4
        locationManager.activityType = .fitness
    }

    func restoreDraftIfPresent() {
        if let draft = store?.state.activeWorkoutDraft, draft.isActive {
            workout = draft
            if workout.phase == .running {
                startTickTimer()
                if workout.trackGps { startLocationUpdates() }
                if workout.trackSteps { startPedometerUpdates() }
                LiveActivityManager.shared.startOrUpdateWorkout(workout)
            }
        }
    }

    func startWorkout(category: WorkoutCategory, goal: WorkoutGoal, trackGps: Bool, trackSteps: Bool, useCountdown: Bool) {
        countdownTask?.cancel()
        workout = LiveWorkoutState(
            phase: useCountdown ? .countdown : .running,
            countdownSeconds: useCountdown ? 3 : 0,
            category: category,
            goal: goal,
            trackGps: trackGps && category.isOutdoor,
            trackSteps: trackSteps,
            gpsStatus: (trackGps && category.isOutdoor) ? .searching : .off
        )
        store?.showActiveWorkoutSheet = true

        if useCountdown {
            countdownTask = Task { @MainActor in
                for sec in stride(from: 3, through: 1, by: -1) {
                    self.workout.countdownSeconds = sec
                    Haptics.light()
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                    guard self.workout.phase == .countdown else { return }
                }
                self.beginRunning()
            }
        } else {
            beginRunning()
        }
    }

    private func beginRunning() {
        let nowUptime = ProcessInfo.processInfo.systemUptime
        workout.phase = .running
        workout.countdownSeconds = 0
        workout.startedAtEpochMs = DateUtils.nowEpochMs()
        workout.startedAtUptimeSec = nowUptime
        workout.pausedTotalSec = 0
        workout.pausedAtUptimeSec = nil
        Haptics.success()

        startTickTimer()
        if workout.trackGps { startLocationUpdates() }
        if workout.trackSteps { startPedometerUpdates() }
        LiveActivityManager.shared.startOrUpdateWorkout(workout, force: true)
        persistDraft()
    }

    func togglePause() {
        let now = ProcessInfo.processInfo.systemUptime
        if workout.phase == .running {
            workout.phase = .paused
            workout.pausedAtUptimeSec = now
            locationManager.allowsBackgroundLocationUpdates = false
            locationManager.showsBackgroundLocationIndicator = false
            locationManager.stopUpdatingLocation()
            pedometer.stopUpdates()
            Haptics.medium()
        } else if workout.phase == .paused {
            if let pausedAt = workout.pausedAtUptimeSec {
                workout.pausedTotalSec += max(0, now - pausedAt)
            }
            workout.pausedAtUptimeSec = nil
            workout.phase = .running
            if workout.trackGps { startLocationUpdates() }
            if workout.trackSteps { startPedometerUpdates() }
            Haptics.success()
        }
        LiveActivityManager.shared.startOrUpdateWorkout(workout, force: true)
        persistDraft()
    }

    func recordManualLap() {
        guard workout.phase == .running || workout.phase == .paused else { return }
        let lapDur = max(0, workout.elapsedMs - workout.lastLapElapsedMs)
        let lapDist = max(0, workout.distanceMeters - workout.lastLapDistanceMeters)
        let split = WorkoutSplit(
            index: workout.splits.count + 1,
            durationMs: lapDur,
            distanceMeters: workout.category.supportsDistance ? lapDist : nil,
            avgPaceSecPerKm: HealthMath.computePaceSecPerKm(distanceMeters: lapDist, durationMs: lapDur),
            isAutoKm: false
        )
        workout.splits.append(split)
        workout.lastLapElapsedMs = workout.elapsedMs
        workout.lastLapDistanceMeters = workout.distanceMeters
        Haptics.light()
        persistDraft()
    }

    func toggleScreenLock() {
        workout.screenLocked.toggle()
        Haptics.selection()
    }

    func finishWorkout() {
        countdownTask?.cancel()
        stopSensors()
        Haptics.success()

        let durationMin = max(1, Int((Double(workout.elapsedMs) / 60_000.0).rounded()))
        let workoutId = "live-\(workout.startedAtEpochMs)"
        let session = WorkoutSession(
            id: workoutId,
            title: workout.category.completedTitle,
            category: workout.category.rawValue,
            startEpochMs: workout.startedAtEpochMs,
            durationMinutes: durationMin,
            distanceMeters: workout.category.supportsDistance && workout.distanceMeters >= 10 ? workout.distanceMeters : nil,
            caloriesKcal: nil, // Never fabricated — user can optionally enter on summary.
            avgHeartRateBpm: workout.liveHeartRateBpm,
            timeZoneId: TimeZone.current.identifier,
            source: .manual
        )
        let detail = WorkoutDetail(
            workoutId: workoutId,
            steps: workout.steps > 0 ? workout.steps : nil,
            avgPaceSecPerKm: workout.avgPaceSecPerKm,
            splits: workout.splits,
            routePoints: workout.routePoints
        )

        store?.logWorkout(session, detail: detail)
        store?.state.activeWorkoutDraft = nil
        store?.save()
        store?.showActiveWorkoutSheet = false
        store?.pendingWorkoutSummary = (session, detail)
        LiveActivityManager.shared.endAllWorkoutActivities()
        workout = LiveWorkoutState()
    }

    func discardWorkout() {
        countdownTask?.cancel()
        stopSensors()
        store?.state.activeWorkoutDraft = nil
        store?.save()
        store?.showActiveWorkoutSheet = false
        LiveActivityManager.shared.endAllWorkoutActivities()
        workout = LiveWorkoutState()
    }

    private func startTickTimer() {
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
            Task { @MainActor in
                self?.tick()
            }
        }
    }

    private func tick() {
        guard workout.phase == .running else { return }
        let now = ProcessInfo.processInfo.systemUptime
        let activeSec = max(0, now - workout.startedAtUptimeSec - workout.pausedTotalSec)
        workout.elapsedMs = Int64(activeSec * 1000.0)
        workout.avgPaceSecPerKm = HealthMath.computePaceSecPerKm(distanceMeters: workout.distanceMeters, durationMs: workout.elapsedMs)
        workout.currentPaceSecPerKm = HealthMath.computeRecentPaceSecPerKm(points: workout.routePoints)
        if let hr = bleManager?.liveTelemetry.lastHrBpm ?? bleManager?.liveSensorStatus.lastHrBpm {
            workout.liveHeartRateBpm = hr
            workout.heartRateSamplesBpm.append(hr)
            if workout.heartRateSamplesBpm.count > 600 {
                workout.heartRateSamplesBpm.removeFirst(workout.heartRateSamplesBpm.count - 600)
            }
            let sum = workout.heartRateSamplesBpm.reduce(0, +)
            workout.avgHeartRateBpm = Int((Double(sum) / Double(workout.heartRateSamplesBpm.count)).rounded())
            workout.maxHeartRateBpm = max(workout.maxHeartRateBpm ?? hr, hr)
        }
        LiveActivityManager.shared.startOrUpdateWorkout(workout)
    }

    private func startPedometerUpdates() {
        guard CMPedometer.isStepCountingAvailable() else { return }
        let start = workout.startedAtEpochMs > 0
            ? DateUtils.date(fromEpochMs: workout.startedAtEpochMs)
            : Date()
        pedometer.startUpdates(from: start) { [weak self] data, _ in
            guard let steps = data?.numberOfSteps.intValue else { return }
            Task { @MainActor in
                self?.workout.steps = steps
            }
        }
    }

    private func startLocationUpdates() {
        let status = locationManager.authorizationStatus
        switch status {
        case .notDetermined:
            locationManager.requestWhenInUseAuthorization()
        case .authorizedWhenInUse, .authorizedAlways:
            locationManager.allowsBackgroundLocationUpdates = true
            locationManager.pausesLocationUpdatesAutomatically = false
            locationManager.showsBackgroundLocationIndicator = true
            locationManager.startUpdatingLocation()
        case .denied, .restricted:
            locationManager.allowsBackgroundLocationUpdates = false
            locationManager.showsBackgroundLocationIndicator = false
            workout.gpsStatus = .denied
        @unknown default:
            locationManager.allowsBackgroundLocationUpdates = false
            locationManager.showsBackgroundLocationIndicator = false
            workout.gpsStatus = .unavailable
        }
    }

    private func stopSensors() {
        timer?.invalidate()
        timer = nil
        locationManager.allowsBackgroundLocationUpdates = false
        locationManager.showsBackgroundLocationIndicator = false
        locationManager.stopUpdatingLocation()
        pedometer.stopUpdates()
    }

    private func persistDraft() {
        store?.state.activeWorkoutDraft = workout
        store?.save()
    }
}

extension LiveWorkoutController: CLLocationManagerDelegate {
    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        Task { @MainActor in
            if self.workout.trackGps && self.workout.phase == .running {
                self.startLocationUpdates()
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        Task { @MainActor in
            guard self.workout.phase == .running else { return }
            for loc in locations {
                let pt = RoutePoint(
                    latitude: loc.coordinate.latitude,
                    longitude: loc.coordinate.longitude,
                    epochMs: Int64(loc.timestamp.timeIntervalSince1970 * 1000.0),
                    accuracyMeters: loc.horizontalAccuracy
                )
                let prev = self.workout.routePoints.last
                if HealthMath.isPlausibleRouteStep(prev: prev, next: pt, maxSpeedMps: max(6.0, self.workout.category.maxSpeedMps)) {
                    if let prev {
                        let d = HealthMath.haversineMeters(lat1: prev.latitude, lon1: prev.longitude, lat2: pt.latitude, lon2: pt.longitude)
                        self.workout.distanceMeters += d
                    }
                    self.workout.routePoints.append(pt)
                    self.workout.gpsStatus = .locked

                    let nextAutoKm = self.workout.autoKmCount + 1
                    if self.workout.distanceMeters >= Double(nextAutoKm * 1000) {
                        self.workout.autoKmCount = nextAutoKm
                        let lapDur = max(0, self.workout.elapsedMs - self.workout.lastLapElapsedMs)
                        let split = WorkoutSplit(
                            index: self.workout.splits.count + 1,
                            durationMs: lapDur,
                            distanceMeters: 1000,
                            avgPaceSecPerKm: HealthMath.computePaceSecPerKm(distanceMeters: 1000, durationMs: lapDur),
                            isAutoKm: true
                        )
                        self.workout.splits.append(split)
                        self.workout.lastLapElapsedMs = self.workout.elapsedMs
                        self.workout.lastLapDistanceMeters = self.workout.distanceMeters
                        Haptics.success()
                        LiveActivityManager.shared.startOrUpdateWorkout(self.workout, force: true)
                    }
                }
            }
            if self.workout.phase == .running {
                let now = ProcessInfo.processInfo.systemUptime
                let activeSec = max(0, now - self.workout.startedAtUptimeSec - self.workout.pausedTotalSec)
                self.workout.elapsedMs = Int64(activeSec * 1000.0)
                self.workout.avgPaceSecPerKm = HealthMath.computePaceSecPerKm(
                    distanceMeters: self.workout.distanceMeters,
                    durationMs: self.workout.elapsedMs
                )
                LiveActivityManager.shared.startOrUpdateWorkout(self.workout)
            }
        }
    }
}
