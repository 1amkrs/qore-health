import Foundation
#if os(iOS) && canImport(ActivityKit)
import ActivityKit
#endif

/// Manages Lock Screen & Dynamic Island Live Activities for active cardio workouts
/// and live strength sessions (including rest countdown timers).
@MainActor
final class LiveActivityManager {
    static let shared = LiveActivityManager()

    private var lastCardioUpdateUptime: TimeInterval = 0
    private var lastGymUpdateUptime: TimeInterval = 0

    private init() {}

    func startOrUpdateWorkout(_ workout: LiveWorkoutState, force: Bool = false) {
        #if os(iOS) && canImport(ActivityKit)
        guard workout.phase == .running || workout.phase == .paused else { return }
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }

        let nowUptime = ProcessInfo.processInfo.systemUptime
        if !force && nowUptime - lastCardioUpdateUptime < 5.0 { return }
        lastCardioUpdateUptime = nowUptime

        let elapsedSec = max(0, Int(workout.elapsedMs / 1000))
        let isPaused = workout.phase == .paused
        let state = QoreWorkoutAttributes.ContentState(
            isPaused: isPaused,
            timerStartDate: Date().addingTimeInterval(-Double(elapsedSec)),
            pausedElapsedSeconds: elapsedSec,
            subtitle: isPaused ? "Paused" : workout.category.displayName,
            distanceMeters: workout.category.supportsDistance ? workout.distanceMeters : nil,
            avgPaceSecPerKm: workout.avgPaceSecPerKm,
            heartRateBpm: workout.liveHeartRateBpm,
            completedSets: nil,
            totalSets: nil,
            restEndDate: nil,
            restTotalSeconds: nil
        )
        let content = ActivityContent(state: state, staleDate: Date().addingTimeInterval(300))

        if let existing = Activity<QoreWorkoutAttributes>.activities.first(where: { $0.attributes.mode == .cardio }) {
            Task {
                await existing.update(content)
            }
        } else {
            let attrs = QoreWorkoutAttributes(
                mode: .cardio,
                title: workout.category.displayName,
                sfSymbol: workout.category.sfSymbol
            )
            _ = try? Activity<QoreWorkoutAttributes>.request(attributes: attrs, content: content, pushType: nil)
        }
        #endif
    }

    func endAllWorkoutActivities() {
        #if os(iOS) && canImport(ActivityKit)
        let matching = Activity<QoreWorkoutAttributes>.activities.filter { $0.attributes.mode == .cardio }
        for activity in matching {
            Task {
                await activity.end(nil, dismissalPolicy: .immediate)
            }
        }
        #endif
    }

    func startOrUpdateGym(_ session: LiveGymSessionState, force: Bool = false) {
        #if os(iOS) && canImport(ActivityKit)
        guard session.isActive else { return }
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }

        let nowUptime = ProcessInfo.processInfo.systemUptime
        if !force && nowUptime - lastGymUpdateUptime < 5.0 { return }
        lastGymUpdateUptime = nowUptime

        let elapsedSec = max(0, Int(session.elapsedMs / 1000))
        let completedSets = session.entries.reduce(0) { acc, entry in
            acc + entry.sets.filter(\.completed).count
        }
        let totalSets = session.entries.reduce(0) { acc, entry in
            acc + entry.sets.count
        }
        let currentExercise = session.entries.indices.contains(session.activeExerciseIndex)
            ? session.entries[session.activeExerciseIndex].exerciseName
            : session.title
        let restEndDate: Date? = (session.restRunning && session.restEndsAtWallEpochMs != nil)
            ? DateUtils.date(fromEpochMs: session.restEndsAtWallEpochMs!)
            : nil

        let state = QoreWorkoutAttributes.ContentState(
            isPaused: session.isPaused,
            timerStartDate: Date().addingTimeInterval(-Double(elapsedSec)),
            pausedElapsedSeconds: elapsedSec,
            subtitle: session.restRunning ? "Rest · \(currentExercise)" : currentExercise,
            distanceMeters: nil,
            avgPaceSecPerKm: nil,
            heartRateBpm: nil,
            completedSets: completedSets,
            totalSets: totalSets,
            restEndDate: restEndDate,
            restTotalSeconds: session.restRunning ? session.restTotalSeconds : nil
        )
        let content = ActivityContent(state: state, staleDate: restEndDate?.addingTimeInterval(60) ?? Date().addingTimeInterval(600))

        if let existing = Activity<QoreWorkoutAttributes>.activities.first(where: { $0.attributes.mode == .strength }) {
            Task {
                await existing.update(content)
            }
        } else {
            let attrs = QoreWorkoutAttributes(
                mode: .strength,
                title: session.title,
                sfSymbol: "dumbbell.fill"
            )
            _ = try? Activity<QoreWorkoutAttributes>.request(attributes: attrs, content: content, pushType: nil)
        }
        #endif
    }

    func endAllGymActivities() {
        #if os(iOS) && canImport(ActivityKit)
        let matching = Activity<QoreWorkoutAttributes>.activities.filter { $0.attributes.mode == .strength }
        for activity in matching {
            Task {
                await activity.end(nil, dismissalPolicy: .immediate)
            }
        }
        #endif
    }
}
