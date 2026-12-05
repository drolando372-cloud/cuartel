package com.cuartel.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionEngineTest {
    @Test fun proteinUsesFlexibleRangeInsteadOfAutomaticTwoGramsPerKg() {
        val result = NutritionEngine.calculate(NutritionInput(
            weightKg = 70.0, heightCm = 174.0, ageYears = 30, male = true,
            activity = ActivityBand.LOW, goal = NutritionGoal.MAINTENANCE
        ))
        assertEquals(112, result.proteinGrams)
        assertEquals(98, result.proteinLowGrams)
        assertEquals(140, result.proteinHighGrams)
        assertTrue(result.calories > 0)
    }

    @Test fun activityChangesMaintenanceEstimate() {
        val low = NutritionEngine.calculate(NutritionInput(70.0, 174.0, 30, true, ActivityBand.LOW, NutritionGoal.MAINTENANCE))
        val light = NutritionEngine.calculate(NutritionInput(70.0, 174.0, 30, true, ActivityBand.LIGHT, NutritionGoal.MAINTENANCE))
        assertTrue(light.estimatedMaintenanceCalories > low.estimatedMaintenanceCalories)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedAgeRange() {
        NutritionEngine.calculate(NutritionInput(70.0, 174.0, 16, true, ActivityBand.LOW, NutritionGoal.MAINTENANCE))
    }
}
