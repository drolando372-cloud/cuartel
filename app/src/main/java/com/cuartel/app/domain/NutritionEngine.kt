package com.cuartel.app.domain

import kotlin.math.roundToInt

enum class ActivityBand(val factor: Double) {
    LOW(1.2), LIGHT(1.375), MODERATE(1.55)
}

enum class NutritionGoal { FAT_LOSS, MUSCLE_GAIN, MAINTENANCE }

data class NutritionInput(
    val weightKg: Double,
    val heightCm: Double,
    val ageYears: Int,
    val male: Boolean,
    val activity: ActivityBand,
    val goal: NutritionGoal
)

data class NutritionTargets(
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatGrams: Int,
    val proteinLowGrams: Int,
    val proteinHighGrams: Int,
    val estimatedMaintenanceCalories: Int
)

object NutritionEngine {
    /** Estimación inicial, no medición de metabolismo ni prescripción clínica. */
    fun calculate(input: NutritionInput): NutritionTargets {
        require(input.weightKg in 30.0..300.0)
        require(input.heightCm in 120.0..230.0)
        require(input.ageYears in 18..100)
        val bmr = 10.0 * input.weightKg + 6.25 * input.heightCm - 5.0 * input.ageYears + if (input.male) 5.0 else -161.0
        val maintenance = (bmr * input.activity.factor).roundToInt()
        val adjustment = when (input.goal) {
            NutritionGoal.FAT_LOSS -> -250
            NutritionGoal.MUSCLE_GAIN -> 150
            NutritionGoal.MAINTENANCE -> 0
        }
        val calories = (maintenance + adjustment).coerceAtLeast(1200)
        val proteinLow = (1.4 * input.weightKg).roundToInt()
        val proteinHigh = (2.0 * input.weightKg).roundToInt()
        val protein = (1.6 * input.weightKg).roundToInt().coerceIn(proteinLow, proteinHigh)
        val fat = (0.8 * input.weightKg).roundToInt().coerceAtLeast((calories * 0.2 / 9.0).roundToInt())
        val carbs = ((calories - protein * 4 - fat * 9) / 4.0).roundToInt().coerceAtLeast(0)
        return NutritionTargets(calories, protein, carbs, fat, proteinLow, proteinHigh, maintenance)
    }
}
