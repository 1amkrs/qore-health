import Foundation

enum WorkoutCategory: String, CaseIterable, Identifiable, Codable, Sendable {
    case walk = "WALK"
    case run = "RUN"
    case cycle = "CYCLE"
    case hike = "HIKE"
    case strength = "STRENGTH"
    case yoga = "YOGA"
    case hiit = "HIIT"
    case swim = "SWIM"
    case other = "OTHER"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .walk: return "Walk"
        case .run: return "Run"
        case .cycle: return "Cycle"
        case .hike: return "Hike"
        case .strength: return "Strength"
        case .yoga: return "Yoga"
        case .hiit: return "HIIT"
        case .swim: return "Swim"
        case .other: return "Workout"
        }
    }

    var completedTitle: String {
        switch self {
        case .walk: return "Walk complete"
        case .run: return "Run complete"
        case .cycle: return "Ride complete"
        case .hike: return "Hike complete"
        case .strength: return "Strength complete"
        case .yoga: return "Yoga complete"
        case .hiit: return "HIIT complete"
        case .swim: return "Swim complete"
        case .other: return "Workout complete"
        }
    }

    var sfSymbol: String {
        switch self {
        case .walk: return "figure.walk"
        case .run: return "figure.run"
        case .cycle: return "figure.outdoor.cycle"
        case .hike: return "figure.hiking"
        case .strength: return "dumbbell.fill"
        case .yoga: return "figure.mind.and.body"
        case .hiit: return "figure.highintensity.intervaltraining"
        case .swim: return "figure.pool.swim"
        case .other: return "figure.mixed.cardio"
        }
    }

    var isOutdoor: Bool {
        switch self {
        case .walk, .run, .cycle, .hike: return true
        default: return false
        }
    }

    var supportsDistance: Bool {
        switch self {
        case .walk, .run, .cycle, .hike, .swim: return true
        default: return false
        }
    }

    var maxSpeedMps: Double {
        switch self {
        case .walk, .hike: return 6.0
        case .run: return 12.0
        case .cycle: return 25.0
        case .swim: return 4.0
        case .strength, .yoga, .hiit: return 0.0
        case .other: return 15.0
        }
    }
}

enum WorkoutGoal: Codable, Equatable, Sendable {
    case none
    case time(minutes: Int)
    case distance(meters: Double)

    var label: String {
        switch self {
        case .none: return "Open Goal"
        case .time(let m): return "\(m) min"
        case .distance(let d):
            let km = d / 1000.0
            return km.truncatingRemainder(dividingBy: 1) == 0 ? "\(Int(km)) km" : String(format: "%.1f km", km)
        }
    }
}

enum GpsStatus: String, Codable, Sendable {
    case off
    case searching
    case locked
    case unavailable
    case denied

    var label: String {
        switch self {
        case .off: return "GPS Off"
        case .searching: return "Finding GPS…"
        case .locked: return "GPS Ready"
        case .unavailable: return "No GPS"
        case .denied: return "Location Denied"
        }
    }
}

enum LiveWorkoutPhase: String, Codable, Sendable {
    case idle
    case countdown
    case running
    case paused
    case summary
}

struct RoutePoint: Codable, Equatable, Sendable {
    var latitude: Double
    var longitude: Double
    var epochMs: Int64
    var accuracyMeters: Double
}

struct WorkoutSplit: Codable, Equatable, Identifiable, Sendable {
    var index: Int
    var durationMs: Int64
    var distanceMeters: Double?
    var avgPaceSecPerKm: Int?
    var isAutoKm: Bool = false

    var id: Int { index }
}

struct WorkoutDetail: Codable, Equatable, Sendable {
    var workoutId: String
    var steps: Int?
    var avgPaceSecPerKm: Int?
    var splits: [WorkoutSplit] = []
    var routePoints: [RoutePoint] = []
}

enum HeartRateZone: Int, CaseIterable, Codable, Sendable {
    case warmUp = 1
    case easy = 2
    case aerobic = 3
    case threshold = 4
    case peak = 5

    var label: String {
        switch self {
        case .warmUp: return "Warm-up"
        case .easy: return "Easy"
        case .aerobic: return "Aerobic"
        case .threshold: return "Threshold"
        case .peak: return "Peak"
        }
    }
}

struct LiveWorkoutState: Codable, Equatable, Sendable {
    var phase: LiveWorkoutPhase = .idle
    var countdownSeconds: Int = 0
    var category: WorkoutCategory = .run
    var goal: WorkoutGoal = .none
    var trackGps: Bool = false
    var trackSteps: Bool = false
    var gpsStatus: GpsStatus = .off
    var startedAtEpochMs: Int64 = 0
    var startedAtUptimeSec: TimeInterval = 0
    var pausedTotalSec: TimeInterval = 0
    var pausedAtUptimeSec: TimeInterval?
    var elapsedMs: Int64 = 0
    var distanceMeters: Double = 0
    var currentPaceSecPerKm: Int?
    var avgPaceSecPerKm: Int?
    var steps: Int = 0
    var liveHeartRateBpm: Int?
    var avgHeartRateBpm: Int?
    var maxHeartRateBpm: Int?
    var heartRateSamplesBpm: [Int] = []
    var splits: [WorkoutSplit] = []
    var routePoints: [RoutePoint] = []
    var lastLapElapsedMs: Int64 = 0
    var lastLapDistanceMeters: Double = 0
    var autoKmCount: Int = 0
    var screenLocked: Bool = false

    var isActive: Bool {
        phase == .countdown || phase == .running || phase == .paused
    }
}
