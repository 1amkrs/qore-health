import Foundation
import HealthKit

@MainActor
final class HealthKitManager {
    static let shared = HealthKitManager()
    private let store = HKHealthStore()
    private init() {}

    var isAvailable: Bool {
        HKHealthStore.isHealthDataAvailable()
    }

    func requestReadAuthorization() async -> Bool {
        guard isAvailable else { return false }
        let readTypes: Set<HKObjectType> = Set([
            HKQuantityType.quantityType(forIdentifier: .stepCount),
            HKQuantityType.quantityType(forIdentifier: .distanceWalkingRunning),
            HKQuantityType.quantityType(forIdentifier: .activeEnergyBurned),
            HKQuantityType.quantityType(forIdentifier: .heartRate),
            HKQuantityType.quantityType(forIdentifier: .oxygenSaturation),
            HKQuantityType.quantityType(forIdentifier: .heartRateVariabilitySDNN),
            HKCategoryType.categoryType(forIdentifier: .sleepAnalysis),
            HKObjectType.workoutType()
        ].compactMap { $0 })

        do {
            try await store.requestAuthorization(toShare: [], read: readTypes)
            return true
        } catch {
            return false
        }
    }

    func syncTodaySteps(into qoreStore: QoreStore) async {
        guard isAvailable, let stepType = HKQuantityType.quantityType(forIdentifier: .stepCount) else { return }
        let start = Calendar.current.startOfDay(for: Date())
        let predicate = HKQuery.predicateForSamples(withStart: start, end: Date(), options: .strictStartDate)

        let totalSteps: Int? = await withCheckedContinuation { continuation in
            let query = HKStatisticsQuery(quantityType: stepType, quantitySamplePredicate: predicate, options: .cumulativeSum) { _, result, _ in
                let val = result?.sumQuantity()?.doubleValue(for: .count())
                continuation.resume(returning: val.map { Int($0.rounded()) })
            }
            store.execute(query)
        }

        if let steps = totalSteps, steps > 0 {
            let todayIso = qoreStore.todayIso
            let rec = ActivityRecord(
                id: "hk-act-\(todayIso)",
                timestampEpochMs: DateUtils.nowEpochMs(),
                timeZoneId: TimeZone.current.identifier,
                dateIso: todayIso,
                steps: steps,
                distanceMeters: Double(steps) * 0.74,
                caloriesKcal: Int((Double(steps) * 0.04).rounded()),
                activeMinutes: max(0, steps / 110),
                hourlyBreakdown: [],
                source: .appleHealth
            )
            qoreStore.state.activities.removeAll { $0.dateIso == todayIso && $0.source == .appleHealth }
            qoreStore.state.activities.append(rec)
            qoreStore.save()
            qoreStore.showToast("Synced \(DateUtils.formatSteps(steps)) steps from Apple Health")
        }
    }
}
