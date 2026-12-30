import Foundation

/// Provenance tag attached to every measurement so real device data,
/// Apple Health data, manual entries, and any future fixtures never mix.
enum DataSource: String, Codable, CaseIterable, Sendable {
    case deviceBLE = "DEVICE_BLE"
    case appleHealth = "APPLE_HEALTH"
    case manual = "MANUAL"
    case demoFixture = "DEMO_FIXTURE"

    var displayLabel: String {
        switch self {
        case .deviceBLE: return "Wearable"
        case .appleHealth: return "Apple Health"
        case .manual: return "Manual"
        case .demoFixture: return "Demo"
        }
    }
}

enum TimeRange: String, CaseIterable, Identifiable, Codable, Sendable {
    case day = "Day"
    case week = "Week"
    case month = "Month"

    var id: String { rawValue }
    var days: Int {
        switch self {
        case .day: return 1
        case .week: return 7
        case .month: return 30
        }
    }
}

enum ThemeMode: String, CaseIterable, Identifiable, Codable, Sendable {
    case system = "System"
    case light = "Light"
    case dark = "Dark"

    var id: String { rawValue }
}

struct UserGoals: Codable, Equatable, Sendable {
    var dailySteps: Int = 10_000
    var dailyCaloriesKcal: Int = 450
    var dailyActiveMinutes: Int = 45
    var dailySleepMinutes: Int = 480
    var userName: String = "Friend"
}

struct ReminderPrefs: Codable, Equatable, Sendable {
    var morningSleepEnabled: Bool = false
    var morningHour: Int = 8
    var morningMinute: Int = 30
    var eveningStepsEnabled: Bool = false
    var eveningHour: Int = 20
    var eveningMinute: Int = 0
}

struct HourlySteps: Codable, Equatable, Identifiable, Sendable {
    var hour: Int // 0..23
    var steps: Int
    var id: Int { hour }
}

struct ActivityRecord: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var timestampEpochMs: Int64
    var timeZoneId: String
    var dateIso: String // yyyy-MM-dd
    var steps: Int
    var distanceMeters: Double
    var caloriesKcal: Int
    var activeMinutes: Int
    var hourlyBreakdown: [HourlySteps] = []
    var source: DataSource
}

struct WorkoutSession: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var title: String
    var category: String
    var startEpochMs: Int64
    var durationMinutes: Int
    var distanceMeters: Double?
    var caloriesKcal: Int?
    var avgHeartRateBpm: Int?
    var timeZoneId: String
    var source: DataSource
}

struct HeartRateSample: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var dateIso: String
    var timestampEpochMs: Int64
    var timeZoneId: String
    var bpm: Int
    var source: DataSource
}

struct VitalsSummary: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var dateIso: String
    var timestampEpochMs: Int64
    var timeZoneId: String
    var avgHeartRateBpm: Int?
    var restingHeartRateBpm: Int?
    var minHeartRateBpm: Int?
    var maxHeartRateBpm: Int?
    var hrvMs: Int?
    var spo2Percent: Int?
    var stressScore: Int?
    var source: DataSource
}

enum SleepStageType: String, Codable, CaseIterable, Sendable {
    case deep = "DEEP"
    case light = "LIGHT"
    case rem = "REM"
    case awake = "AWAKE"

    var displayName: String {
        switch self {
        case .deep: return "Deep"
        case .light: return "Core"
        case .rem: return "REM"
        case .awake: return "Awake"
        }
    }
}

struct SleepStageSegment: Codable, Equatable, Identifiable, Sendable {
    var id: String { "\(stage.rawValue)-\(startEpochMs)" }
    var stage: SleepStageType
    var startEpochMs: Int64
    var endEpochMs: Int64
}

struct SleepSession: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var dateIso: String
    var startEpochMs: Int64
    var endEpochMs: Int64
    var timeZoneId: String
    var totalDurationMinutes: Int
    var deepMinutes: Int?
    var lightMinutes: Int?
    var remMinutes: Int?
    var awakeMinutes: Int?
    var sleepScore: Int?
    var stages: [SleepStageSegment] = []
    var source: DataSource

    /// True only when the source explicitly reported stage durations.
    var hasStageBreakdown: Bool {
        deepMinutes != nil || lightMinutes != nil || remMinutes != nil || awakeMinutes != nil
    }
}

enum InsightTone: String, Codable, Sendable {
    case info
    case positive
    case caution
}

struct HealthInsight: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var title: String
    var message: String
    var tone: InsightTone
    var source: DataSource
}

struct SyncCheckpoint: Codable, Equatable, Identifiable, Sendable {
    var id: String { deviceAddress }
    var deviceAddress: String
    var lastSyncEpochMs: Int64
    var lastSyncTimeZoneId: String
    var recordsSynced: Int
    var statusMessage: String
}

struct PairedDeviceInfo: Codable, Equatable, Sendable {
    var name: String?
    var address: String // CBPeripheral UUID string on iOS
    var model: String?
    var firmwareVersion: String?
    var hardwareVersion: String?
    var batteryPercent: Int?
    var isCharging: Bool = false
    var lastSyncEpochMs: Int64?
    var protocolVerified: Bool = false
}

struct HealthExportBundle: Codable, Sendable {
    var schemaVersion: Int = 1
    var exportedAtEpochMs: Int64
    var appName: String = "Qore Health iOS"
    var activities: [ActivityRecord]
    var workouts: [WorkoutSession]
    var heartRateSamples: [HeartRateSample]
    var vitalsSummaries: [VitalsSummary]
    var sleepSessions: [SleepSession]
    var syncCheckpoints: [SyncCheckpoint]
    var gymSessions: [GymSessionRecord]
}
