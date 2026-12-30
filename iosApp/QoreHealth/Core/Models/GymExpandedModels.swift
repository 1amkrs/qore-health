import Foundation

enum EffortScale: String, CaseIterable, Identifiable, Codable, Sendable {
    case rpe = "RPE"
    case rir = "RIR"

    var id: String { rawValue }
    var label: String { rawValue }
}

struct CustomPlace: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var name: String
    var allowedEquipment: Set<EquipmentType> = Set(EquipmentType.allCases)
    var barWeightKg: Double = 20.0
    /// Plate weight in kg -> total count owned across both sides (pairs = count / 2).
    var plateCountsKg: [String: Int] = CustomPlace.defaultMetricPlates()
    var dumbbellsKg: [Double] = []

    static func defaultMetricPlates() -> [String: Int] {
        [
            "25": 2, "20": 4, "15": 2,
            "10": 4, "5": 4, "2.5": 4, "1.25": 2
        ]
    }

    var numericPlateCounts: [Double: Int] {
        var out: [Double: Int] = [:]
        for (k, v) in plateCountsKg {
            if let d = Double(k) { out[d] = v }
        }
        return out
    }
}

struct ProgramExercisePlan: Codable, Equatable, Sendable {
    var exerciseId: String
    var sets: Int = 3
    var reps: Int = 10
    var restSeconds: Int = 90
}

struct ProgramDayPlan: Codable, Equatable, Sendable {
    var name: String
    var exercises: [ProgramExercisePlan]
}

struct ProgramTemplate: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var name: String
    var focus: String
    var daysPerWeek: Int
    var level: String
    var equipmentLabel: String
    var days: [ProgramDayPlan]
}

struct CircuitStep: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var label: String
    var workSeconds: Int = 40
    var restSeconds: Int = 20
}

struct CircuitDef: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var name: String
    var rounds: Int = 3
    var steps: [CircuitStep] = []
    var isStarter: Bool = false
}

enum RecoveryKind: String, CaseIterable, Identifiable, Codable, Sendable {
    case sauna = "SAUNA"
    case coldPlunge = "COLD_PLUNGE"
    case contrast = "CONTRAST"
    case breathwork = "BREATHWORK"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .sauna: return "Sauna"
        case .coldPlunge: return "Cold Plunge"
        case .contrast: return "Contrast"
        case .breathwork: return "Breathwork"
        }
    }

    var sfSymbol: String {
        switch self {
        case .sauna: return "flame.fill"
        case .coldPlunge: return "snowflake"
        case .contrast: return "arrow.left.arrow.right"
        case .breathwork: return "wind"
        }
    }
}

struct RecoveryPhase: Codable, Equatable, Sendable {
    var label: String
    var seconds: Int
    var isHeat: Bool = false
    var isCold: Bool = false
}

struct RecoveryProtocol: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var kind: RecoveryKind
    var name: String
    var summary: String
    var phases: [RecoveryPhase]
}

struct RecoverySessionRecord: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var kind: RecoveryKind
    var title: String
    var startedAtEpochMs: Int64
    var durationSeconds: Int
    var notes: String = ""
}

enum BodyMeasureKey: String, CaseIterable, Identifiable, Codable, Sendable {
    case weight = "WEIGHT"
    case bodyFat = "BODY_FAT"
    case neck = "NECK"
    case shoulders = "SHOULDERS"
    case chest = "CHEST"
    case arm = "ARM"
    case forearm = "FOREARM"
    case waist = "WAIST"
    case abdomen = "ABDOMEN"
    case hips = "HIPS"
    case thigh = "THIGH"
    case calf = "CALF"
    case bloodPressure = "BLOOD_PRESSURE"

    var id: String { rawValue }

    var displayName: String {
        switch self {
        case .weight: return "Weight"
        case .bodyFat: return "Body Fat"
        case .neck: return "Neck"
        case .shoulders: return "Shoulders"
        case .chest: return "Chest"
        case .arm: return "Arm"
        case .forearm: return "Forearm"
        case .waist: return "Waist"
        case .abdomen: return "Abdomen"
        case .hips: return "Hips"
        case .thigh: return "Thigh"
        case .calf: return "Calf"
        case .bloodPressure: return "Blood Pressure"
        }
    }

    var unit: String {
        switch self {
        case .weight: return "kg"
        case .bodyFat: return "%"
        case .bloodPressure: return "mmHg"
        default: return "cm"
        }
    }

    var supportsSides: Bool {
        switch self {
        case .arm, .forearm, .thigh, .calf: return true
        default: return false
        }
    }
}

struct BodyMeasureEntry: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var dateEpochMs: Int64
    var key: BodyMeasureKey
    var value: Double
    var leftValue: Double?
    var rightValue: Double?
    var diastolicMmHg: Double?
    var pulseBpm: Int?
    var note: String = ""
}

struct ProgressPhotoEntry: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var epochMs: Int64
    var fileName: String
    var poseLabel: String = "Front"
    var weightKg: Double?
    var note: String = ""
}

struct JournalEntry: Codable, Equatable, Identifiable, Sendable {
    var id: String
    var epochMs: Int64
    var title: String
    var body: String
    var tags: [String] = []
    var linkedSessionId: String?
}

enum AwardCategory: String, CaseIterable, Codable, Sendable {
    case sessions
    case volume
    case consistency
    case records
    case explore

    var displayName: String {
        rawValue.prefix(1).uppercased() + rawValue.dropFirst()
    }
}

struct AwardBadge: Identifiable, Equatable, Sendable {
    var id: String
    var title: String
    var description: String
    var category: AwardCategory
    var current: Int
    var target: Int
    var unlocked: Bool
}

struct LevelProgress: Equatable, Sendable {
    var level: Int
    var totalXp: Int
    var xpIntoLevel: Int
    var xpForNextLevel: Int
}

struct RepRangePr: Identifiable, Equatable, Sendable {
    var id: Int { repTarget }
    var repTarget: Int
    var label: String
    var weightKg: Double
    var reps: Int
    var achievedEpochMs: Int64
}

struct MonthlyRecapStats: Equatable, Sendable {
    var monthLabel: String
    var sessions: Int
    var totalSets: Int
    var totalVolumeKg: Double
    var prCount: Int
    var topMuscle: MuscleGroup?
    var longestStreakDays: Int
    var activeDays: Int
}
