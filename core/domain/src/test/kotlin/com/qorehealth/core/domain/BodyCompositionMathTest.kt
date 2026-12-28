package com.qorehealth.core.domain

import com.qorehealth.core.domain.usecase.BodyCompositionInput
import com.qorehealth.core.domain.usecase.BodyCompositionMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyCompositionMathTest {

    @Test
    fun massConservationAndReferenceMetricsHold() {
        val report = BodyCompositionMath.calculate(
            BodyCompositionInput(
                weightKg = 73.0,
                heightCm = 171.0,
                ageYears = 25,
                isMale = true
            )
        )
        assertNotNull(report)
        report!!

        assertEquals(24.96, report.bmi, 0.05)
        assertEquals(73.0, report.fatMassKg + report.leanBodyMassKg, 0.05)
        assertEquals(report.leanBodyMassKg, report.muscleMassKg + report.boneMassKg, 0.05)
        assertEquals(report.leanBodyMassKg, report.waterWeightKg + report.proteinMassKg + report.boneMassKg, 0.05)
        assertTrue(report.bmrKcal in 1640..1710)
        assertTrue(report.bodyScore in 40..100)
        assertFalse(report.isImpedanceDerived)
        assertFalse(report.isDirectBodyFatInput)
    }

    @Test
    fun impedanceFlagAndDirectBodyFatAreHonored() {
        val withImp = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 73.0, heightCm = 171.0, ageYears = 25, isMale = true, impedanceOhm = 500)
        )!!
        assertTrue(withImp.isImpedanceDerived)
        assertFalse(withImp.isDirectBodyFatInput)

        val withDirectBf = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 73.0, heightCm = 171.0, ageYears = 25, isMale = true, knownBodyFatPercent = 17.74)
        )!!
        assertTrue(withDirectBf.isDirectBodyFatInput)
        assertEquals(17.74, withDirectBf.bodyFatPercent, 0.01)
    }

    @Test
    fun rejectsInvalidDimensions() {
        assertNull(BodyCompositionMath.calculate(BodyCompositionInput(0.0, 171.0, 25, true)))
        assertNull(BodyCompositionMath.calculate(BodyCompositionInput(73.0, 50.0, 25, true)))
    }

    @Test
    fun generatesConciseActionableImprovementTips() {
        val higherFat = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 88.0, heightCm = 171.0, ageYears = 25, isMale = true, impedanceOhm = 560)
        )!!
        val tips = BodyCompositionMath.buildImprovementTips(higherFat)
        assertTrue(tips.isNotEmpty() && tips.size <= 3)
        assertTrue(tips.any { it.title.contains("fat", ignoreCase = true) || it.title.contains("muscle", ignoreCase = true) })

        val fit = BodyCompositionMath.calculate(
            BodyCompositionInput(weightKg = 68.0, heightCm = 175.0, ageYears = 25, isMale = true, knownBodyFatPercent = 14.0)
        )!!
        val fitTips = BodyCompositionMath.buildImprovementTips(fit)
        assertTrue(fitTips.isNotEmpty() && fitTips.size <= 3)
    }
}
