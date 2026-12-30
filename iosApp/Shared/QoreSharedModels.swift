import Foundation
#if canImport(WidgetKit)
import WidgetKit
#endif
#if os(iOS) && canImport(ActivityKit)
import ActivityKit
#endif

enum QoreAppConstants {
    static let appGroupId = "group.com.qorehealth.ios"
    static let snapshotDefaultsKey = "qore_shared_snapshot_v1"
    static let bgSyncTaskId = "com.qorehealth.ios.bgsync"
    static let widgetKindToday = "QoreTodayWidget"
    static let urlScheme = "qorehealth"
}

/// Real local summary snapshot shared between iOS app, WidgetKit extension, and Apple Watch app.
/// Never contains fabricated defaults; unavailable metrics stay `nil`.
struct QoreSharedSnapshot: Codable, Equatable, Sendable {
    var updatedAtEpochMs: Int64
    var dateIso: String
    var steps: Int
    var stepGoal: Int
    var caloriesKcal: Int
    var calorieGoal: Int
    var sleepMinutes: Int?
    var sleepGoalMinutes: Int
    var avgHeartRateBpm: Int?
    var restingHeartRateBpm: Int?
    var spo2Percent: Int?
    var hrvMs: Int?
    var batteryPercent: Int?
    var isCharging: Bool
    var deviceName: String?
    var streakDays: Int
}

enum QoreSharedSnapshotStore {
    static func save(_ snapshot: QoreSharedSnapshot, reloadWidgets: Bool = true) {
        guard let defaults = UserDefaults(suiteName: QoreAppConstants.appGroupId),
              let data = try? JSONEncoder().encode(snapshot) else {
            return
        }
        defaults.set(data, forKey: QoreAppConstants.snapshotDefaultsKey)
        #if canImport(WidgetKit)
        if reloadWidgets {
            WidgetCenter.shared.reloadTimelines(ofKind: QoreAppConstants.widgetKindToday)
        }
        #endif
    }

    static func load() -> QoreSharedSnapshot? {
        guard let defaults = UserDefaults(suiteName: QoreAppConstants.appGroupId),
              let data = defaults.data(forKey: QoreAppConstants.snapshotDefaultsKey),
              let decoded = try? JSONDecoder().decode(QoreSharedSnapshot.self, from: data) else {
            return nil
        }
        return decoded
    }

    static func clear() {
        UserDefaults(suiteName: QoreAppConstants.appGroupId)?.removeObject(forKey: QoreAppConstants.snapshotDefaultsKey)
        #if canImport(WidgetKit)
        WidgetCenter.shared.reloadTimelines(ofKind: QoreAppConstants.widgetKindToday)
        #endif
    }
}

#if os(iOS) && canImport(ActivityKit)
struct QoreWorkoutAttributes: ActivityAttributes {
    enum Mode: String, Codable, Hashable {
        case cardio
        case strength
    }

    struct ContentState: Codable, Hashable {
        var isPaused: Bool
        var timerStartDate: Date
        var pausedElapsedSeconds: Int
        var subtitle: String
        var distanceMeters: Double?
        var avgPaceSecPerKm: Int?
        var heartRateBpm: Int?
        var completedSets: Int?
        var totalSets: Int?
        var restEndDate: Date?
        var restTotalSeconds: Int?
    }

    var mode: Mode
    var title: String
    var sfSymbol: String
}
#endif
