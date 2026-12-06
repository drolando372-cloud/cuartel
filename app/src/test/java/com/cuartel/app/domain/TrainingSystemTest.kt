package com.cuartel.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingSystemTest {
    private val base = ExercisePlanState(variationIndex = 0, sets = 2, targetReps = 8, restSeconds = 120)
    private val ready = RecoveryStatus(readiness = 4, soreness = 1, fatigue = 1)

    private fun solid(id: String) = TrainingSessionRecord(id, "2026-12-01", listOf(
        TrainingSetRecord(8, 8, TechniqueStatus.CLEAN, 3),
        TrainingSetRecord(8, 8, TechniqueStatus.CLEAN, 3)
    ))

    @Test fun progressionNeedsTwoConsecutiveSolidSessions() {
        val one = TrainingProgressionEngine.evaluate(base, listOf(solid("1")), ready, 2)
        val two = TrainingProgressionEngine.evaluate(base, listOf(solid("1"), solid("2")), ready, 2)
        assertEquals(ProgressionAction.HOLD, one.action)
        assertEquals(ProgressionAction.PROGRESS, two.action)
        assertEquals(9, two.nextPlan.targetReps)
    }

    @Test fun painAlwaysRequiresReview() {
        val painful = solid("2").copy(sets = listOf(TrainingSetRecord(8, 4, TechniqueStatus.INVALID, 0, true)))
        val result = TrainingProgressionEngine.evaluate(base, listOf(solid("1"), painful), ready, 2)
        assertEquals(ProgressionAction.REVIEW, result.action)
        assertEquals(base, result.nextPlan)
    }

    @Test fun insufficientRecoveryBlocksProgression() {
        val tired = RecoveryStatus(readiness = 1, soreness = 5, fatigue = 4)
        val result = TrainingProgressionEngine.evaluate(base, listOf(solid("1"), solid("2")), tired, 2)
        assertEquals(ProgressionAction.REST, result.action)
    }

    @Test fun repeatedDifficultSessionsRecommendRegression() {
        fun difficult(id: String) = TrainingSessionRecord(id, "2026-12-01", listOf(
            TrainingSetRecord(8, 5, TechniqueStatus.COMPENSATION, 1),
            TrainingSetRecord(8, 4, TechniqueStatus.INVALID, 0)
        ))
        val result = TrainingProgressionEngine.evaluate(base, listOf(difficult("1"), difficult("2")), ready, 2)
        assertEquals(ProgressionAction.REGRESS, result.action)
        assertTrue(result.nextPlan.targetReps <= base.targetReps)
    }

    @Test fun missingRirDoesNotTriggerAutomaticRegression() {
        fun incomplete(id: String) = TrainingSessionRecord(id, "2026-12-01", listOf(
            TrainingSetRecord(8, 6, TechniqueStatus.CLEAN, null)
        ))
        val result = TrainingProgressionEngine.evaluate(base, listOf(incomplete("1"), incomplete("2")), ready, 2)
        assertEquals(ProgressionAction.HOLD, result.action)
    }

    @Test fun calendarUsesTwoOrThreeDaysWithoutStrengthLevel() {
        assertEquals(listOf(2, 5), TrainingCalendarEngine.plannedDays(2))
        assertEquals("D", TrainingCalendarEngine.routineFor(2, 2))
        assertEquals("B", TrainingCalendarEngine.routineFor(3, 4))
        assertEquals(5, TrainingCalendarEngine.nextRescheduleDay(2, 2, emptySet()))
    }

    @Test fun extraRepsAreAcceptedButNeverTriggerAutomaticProgression() {
        val extra = TrainingSessionRecord("extra", "2026-12-04", listOf(
            TrainingSetRecord(8, 10, TechniqueStatus.CLEAN, 3),
            TrainingSetRecord(8, 8, TechniqueStatus.CLEAN, 3)
        ))
        val result = TrainingProgressionEngine.evaluate(base, listOf(solid("previous"), extra), ready, 2)
        assertEquals(ProgressionAction.HOLD, result.action)
        assertEquals(base, result.nextPlan)
    }

}
