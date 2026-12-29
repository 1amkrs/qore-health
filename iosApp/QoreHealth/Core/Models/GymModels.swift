import Foundation

enum WeightUnit: String, CaseIterable, Identifiable, Codable, Sendable {
    case kg = "KG"
    case lb = "LB"

    var id: String { rawValue }
    var label: String { self == .kg ? "kg" : "lb" }
    var barDefault: Double { self == .kg ? 20.0 : 45.0 }
    var step: Double { self == .kg ? 2.5 : 5.0 }
}

enum TrainingScheduleMode: String, CaseIterable, Identifiable, Codable, Sendable {
    case fixedWeek = "FIXED_WEEK"
    case rotation = "ROTATION"

    var id: String { rawValue }
    var label: String { self == .fixedWeek ? "Fixed Week" : "Rotation" }
}

enum Weekday: Int, CaseIterable, Identifiable, Codable, Comparable, Sendable {
    case monday = 1
    case tuesday = 2
    case wednesday = 3
    case thursday = 4
    case friday = 5
    case saturday = 6
    case sunday = 7

    var id: Int { rawValue }

    var shortLabel: String {
        switch self {
        case .monday: return "Mon"
        case .tuesday: return "Tue"
        case .wednesday: return "Wed"
        case .thursday: return "Thu"
        case .friday: return "Fri"
        case .saturday: return "Sat"
        case .sunday: return "Sun"
        }
    }

    var singleLetter: String { String(shortLabel.prefix(1)) }

    static func < (lhs: Weekday, rhs: Weekday) -> Bool {
        lhs.rawValue < rhs.rawValue
    }

    /// Maps Apple Calendar weekday (1=Sunday .. 7=Saturday) to Monday-first Weekday.
    static func from(date: Date, calendar: Calendar = .current) -> Weekday {
        let appleWeekday = calendar.component(.weekday, from: date)
        switch appleWeekday {
        case 2: return .monday
        case 3: return .tuesday
        case 4: return .wednesday
        case 5: return .thursday
        case 6: return .friday
        case 7: return .saturday
        default: return .sunday
        }
    }
}

enum EquipmentType: String, CaseIterable, Identifiable, Codable, Sendable {
    case barbell = "BARBELL"
    case dumbbell = "DUMBBELL"
    case machine = "MACHINE"
    case cable = "CABLE"
    case bodyweight = "BODYWEIGHT"
    case kettlebell = "KETTLEBELL"
    case band = "BAND"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .barbell: return "Barbell"
        case .dumbbell: return "Dumbbell"
        case .machine: return "Machine"
        case .cable: return "Cable"
        case .bodyweight: return "Bodyweight"
        case .kettlebell: return "Kettlebell"
        case .band: return "Band"
        }
    }

    var sfSymbol: String {
        switch self {
        case .bodyweight: return "figure.strengthtraining.functional"
        case .cable, .band: return "figure.flexibility"
        case .barbell, .dumbbell, .kettlebell, .machine: return "dumbbell.fill"
        }
    }
}

enum EquipmentPlace: String, CaseIterable, Identifiable, Codable, Sendable {
    case all = "ALL"
    case commercialGym = "COMMERCIAL_GYM"
    case homeDumbbells = "HOME_DUMBBELLS"
    case bodyweight = "BODYWEIGHT"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .all: return "All Kit"
        case .commercialGym: return "Gym"
        case .homeDumbbells: return "Home DB"
        case .bodyweight: return "Bodyweight"
        }
    }

    var allowed: Set<EquipmentType> {
        switch self {
        case .all: return Set(EquipmentType.allCases)
        case .commercialGym: return Set(EquipmentType.allCases)
        case .homeDumbbells: return [.dumbbell, .bodyweight]
        case .bodyweight: return [.bodyweight]
        }
    }
}

enum MuscleGroup: String, CaseIterable, Identifiable, Codable, Sendable {
    case chest = "CHEST"
    case back = "BACK"
    case shoulders = "SHOULDERS"
    case biceps = "BICEPS"
    case triceps = "TRICEPS"
    case forearms = "FOREARMS"
    case core = "CORE"
    case quads = "QUADS"
    case hamstrings = "HAMSTRINGS"
    case glutes = "GLUTES"
    case calves = "CALVES"

    var id: String { rawValue }

    var displayName: String {
        rawValue.prefix(1) + rawValue.dropFirst().lowercased()
    }

    var isFront: Bool {
        switch self {
        case .chest, .shoulders, .biceps, .forearms, .core, .quads: return true
        default: return false
        }
    }

    var isBack: Bool {
        switch self {
        case .back, .shoulders, .triceps, .forearms, .hamstrings, .glutes, .calves: return true
        default: return false
        }
    }
}

enum SetType: String, CaseIterable, Identifiable, Codable, Sendable {
    case working = "WORKING"
    case warmup = "WARMUP"
    case drop = "DROP"
    case failure = "FAILURE"
    case restPause = "REST_PAUSE"
    case cluster = "CLUSTER"

    var id: String { rawValue }

    var shortLabel: String {
        switch self {
        case .working: return "W"
        case .warmup: return "WU"
        case .drop: return "D"
        case .failure: return "F"
        case .restPause: return "RP"
        case .cluster: return "CL"
        }
    }

    var displayName: String {
        switch self {
        case .working: return "Working"
        case .warmup: return "Warm-up"
        case .drop: return "Drop"
        case .failure: return "Failure"
        case .restPause: return "Rest-Pause"
        case .cluster: return "Cluster"
        }
    }
}

struct ExerciseDef: Codable, Equatable, Identifiable, Hashable, Sendable {
    var id: String
    var name: String
    var primaryMuscle: MuscleGroup
    var secondaryMuscles: [MuscleGroup] = []
    var equipment: EquipmentType
    var cue: String = ""
    var level: String = ""
    var category: String = "Strength"
    var instructions: [String] = []
    var isCustom: Bool = false
}

struct WorkoutSetLog: Codable, Equatable, Identifiable, Sendable {
    var id: String = UUID().uuidString
    var setNumber: Int
    var type: SetType = .working
    var reps: Int = 8
    var weightKg: Double = 0
    var completed: Bool = false
    var isPr: Bool = false
    var rpe: Double?

    private enum CodingKeys: String, CodingKey {
        case id, setNumber, type, reps, weightKg, completed, isPr, rpe
    }

    init(
        id: String = UUID().uuidString,
        setNumber: Int,
        type: SetType = .working,
        reps: Int = 8,
        weightKg: Double = 0,
        completed: Bool = false,
        isPr: Bool = false,
        rpe: Double? = nil
    ) {
        self.id = id
        self.setNumber = setNumber
        self.type = type
        self.reps = reps
        self.weightKg = weightKg
        self.completed = completed
        self.isPr = isPr
        self.rpe = rpe
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        setNumber = try c.decode(Int.self, forKey: .setNumber)
        type = try c.decodeIfPresent(SetType.self, forKey: .type) ?? .working
        reps = try c.decodeIfPresent(Int.self, forKey: .reps) ?? 8
        weightKg = try c.decodeIfPresent(Double.self, forKey: .weightKg) ?? 0
        completed = try c.decodeIfPresent(Bool.self, forKey: .completed) ?? false
        isPr = try c.decodeIfPresent(Bool.self, forKey: .isPr) ?? false
        rpe = try c.decodeIfPresent(Double.self, forKey: .rpe)
    }
}

struct ExerciseLogEntry: Codable, Equatable, Identifiable, Sendable {
    var id: String = UUID().uuidString
    var exerciseId: String
    var exerciseName: String
    var primaryMuscle: MuscleGroup
    var sets: [WorkoutSetLog] = []
    var restSeconds: Int = 90
    var supersetGroupId: Int?
}

struct GymSessionRecord: Codable, Equatable, Identifiable, Sendable {
    var id: String { workoutId }
    var workoutId: String
    var title: String
    var startedAtEpochMs: Int64
    var durationMinutes: Int
    var entries: [ExerciseLogEntry]
    var totalVolumeKg: Double
    var totalSets: Int
    var prCount: Int
    var notes: String = ""
    var routineId: String?
}

struct RoutineExerciseTarget: Codable, Equatable, Identifiable, Sendable {
    var id: String = UUID().uuidString
    var exerciseId: String
    var targetSets: Int = 3
    var targetReps: Int = 10
    var restSeconds: Int = 90
}

struct RoutineDef: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var name: String
    var folder: String = "General"
    var exercises: [RoutineExerciseTarget] = []
    var isStarter: Bool = false
}

struct WeeklyPlanDay: Codable, Equatable, Identifiable, Sendable {
    var id: Weekday { dayOfWeek }
    var dayOfWeek: Weekday
    var routineId: String?
}

struct LiveGymSessionState: Codable, Equatable, Sendable {
    var isActive: Bool = false
    var isPaused: Bool = false
    var routineId: String?
    var title: String = "Strength Session"
    var startedAtEpochMs: Int64 = 0
    var startedAtUptimeSec: TimeInterval = 0
    var pausedTotalSec: TimeInterval = 0
    var pausedAtUptimeSec: TimeInterval?
    var elapsedMs: Int64 = 0
    var entries: [ExerciseLogEntry] = []
    var activeExerciseIndex: Int = 0
    var defaultRestSeconds: Int = 90
    var restRemainingSeconds: Int = 0
    var restTotalSeconds: Int = 90
    var restEndsAtWallEpochMs: Int64?
    var restRunning: Bool = false
}

struct ExerciseHistoryPoint: Codable, Equatable, Identifiable, Sendable {
    var id: Int64 { epochMs }
    var epochMs: Int64
    var bestWeightKg: Double
    var bestEstimated1RmKg: Double
    var volumeKg: Double
    var summary: String
}

struct ProgressionSuggestion: Codable, Equatable, Sendable {
    var headline: String
    var detail: String
    var suggestedWeightKg: Double?
    var suggestedReps: Int?
}

struct ExerciseStats: Codable, Equatable, Sendable {
    var exerciseId: String
    var sessionCount: Int
    var bestWeightKg: Double?
    var bestEstimated1RmKg: Double?
    var totalVolumeKg: Double
    var lastPerformedSummary: String?
}

struct GymProgressStats: Equatable, Sendable {
    var totalSessions: Int
    var totalSets: Int
    var totalVolumeKg: Double
    var totalPrs: Int
    var weeklySessions: Int
    var weeklySets: Int
    var weeklyVolumeKg: Double
    var weeklyPrs: Int
    var streakDays: Int
    var activeWeekdaysThisWeek: Set<Weekday>
    var dailyIntensityMap: [String: Int] // yyyy-MM-dd -> 1..3
}
