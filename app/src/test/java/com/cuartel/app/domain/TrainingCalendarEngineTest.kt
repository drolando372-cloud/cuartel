package com.cuartel.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrainingCalendarEngineTest {
    @Test fun offDayDoesNotBecomeARegularTrainingDayInTheBaseCalendar() {
        // Sunday is a recovery day in the unshifted 2- or 3-day pattern.
        assertNull(TrainingCalendarEngine.routineFor(2, 1))
        assertNull(TrainingCalendarEngine.routineFor(3, 1))
    }

    @Test fun nextEligibleThreeDaySessionSkipsTheFollowingDay() {
        val next = TrainingCalendarEngine.nextEligibleSession(
            daysPerWeek = 3, todayDayOfWeek = 1, minimumDaysAhead = 2
        )
        assertEquals(3, next?.daysFromToday)
        assertEquals(4, next?.dayOfWeek) // Wednesday
        assertEquals("B", next?.routineCode)
    }

    @Test fun nextEligibleTwoDaySessionPreservesTheLongerGap() {
        val next = TrainingCalendarEngine.nextEligibleSession(
            daysPerWeek = 2, todayDayOfWeek = 1, minimumDaysAhead = 2
        )
        assertEquals(4, next?.daysFromToday)
        assertEquals(5, next?.dayOfWeek) // Thursday
        assertEquals("D", next?.routineCode)
    }

    @Test fun shiftedCalendarKeepsRoutineOrder() {
        assertEquals("A", TrainingCalendarEngine.routineForShifted(3, 4, 2)) // Wed maps to Mon
        assertEquals("B", TrainingCalendarEngine.routineForShifted(3, 6, 2)) // Fri maps to Wed
        assertEquals("C", TrainingCalendarEngine.routineForShifted(3, 1, 2)) // Sun maps to Fri
    }

    @Test fun offDayReplanAlignsTheNextRoutineAndKeepsTheWeeklySequence() {
        val next = TrainingCalendarEngine.nextEligibleRoutine(
            daysPerWeek = 3, todayDayOfWeek = 1, routineCode = "B", minimumDaysAhead = 2
        )
        assertEquals(2, next?.daysFromToday)
        assertEquals(3, next?.dayOfWeek) // Tuesday, after Monday recovery
        assertEquals("B", next?.routineCode)
        assertEquals("B", TrainingCalendarEngine.routineForShifted(3, 3, next?.shiftDays ?: 0, next?.routineRotation ?: 0))
        assertEquals("C", TrainingCalendarEngine.routineForShifted(3, 5, next?.shiftDays ?: 0, next?.routineRotation ?: 0))
        assertEquals("A", TrainingCalendarEngine.routineForShifted(3, 7, next?.shiftDays ?: 0, next?.routineRotation ?: 0))
    }

    @Test fun twoDayReplanKeepsTheSingleRoutine() {
        val next = TrainingCalendarEngine.nextEligibleRoutine(
            daysPerWeek = 2, todayDayOfWeek = 1, routineCode = "D", minimumDaysAhead = 2
        )
        assertEquals(2, next?.daysFromToday)
        assertEquals("D", next?.routineCode)
        assertEquals("D", TrainingCalendarEngine.routineForShifted(2, 3, next?.shiftDays ?: 0, next?.routineRotation ?: 0))
    }

    @Test fun nextEligibleFindsNextScheduledDayAfterRecoveryWindow() {
        val next = TrainingCalendarEngine.nextEligibleSession(
            daysPerWeek = 3, todayDayOfWeek = 2, minimumDaysAhead = 1
        )
        assertEquals(2, next?.daysFromToday)
        assertEquals("B", next?.routineCode)
    }
}
