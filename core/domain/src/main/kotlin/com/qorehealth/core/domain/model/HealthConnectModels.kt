package com.qorehealth.core.domain.model

import kotlinx.serialization.Serializable

/**
 * Controls which Health Connect calorie metric drives daily activity kcal values.
 */
@Serializable
enum class CalorieMode {
    /** Automatically choose Active kcal when widely recorded, otherwise Total kcal. */
    AUTO,
    /** Prefer Active Calories Burned (movement & exercise only, excludes BMR). */
    ACTIVE,
    /** Use Total Calories Burned (includes resting BMR + active burn). */
    TOTAL
}

/**
 * Per-app snapshot discovered in Health Connect so users can inspect discrepancies
 * and optionally pin a single trusted source app.
 */
@Serializable
data class HealthConnectSourceSummary(
    val packageName: String,
    val displayName: String,
    val todaySteps: Int = 0,
    val todayDistanceMeters: Double = 0.0,
    val todayActiveCaloriesKcal: Double = 0.0,
    val todayTotalCaloriesKcal: Double = 0.0,
    val todaySleepMinutes: Int = 0,
    val hasUnitWarning: Boolean = false,
    val warningNote: String? = null
)

@Serializable
data class HealthConnectMetricPermission(
    val permissionKey: String,
    val label: String,
    val granted: Boolean
)

@Serializable
data class HealthConnectSyncPrefs(
    val preferredSourcePackage: String? = null,
    val calorieMode: CalorieMode = CalorieMode.AUTO,
    val syncWindowDays: Int = 30
)
