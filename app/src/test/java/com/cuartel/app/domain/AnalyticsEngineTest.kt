package com.cuartel.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsEngineTest {
    @Test fun roundTripKeepsOnlyCleanRepsAsValidVolume() {
        val rows = listOf(
            ExerciseSetEvent("2026-12-05", "100", "Flexiones", 8, 8, TechniqueStatus.CLEAN, 3, false),
            ExerciseSetEvent("2026-12-05", "100", "Flexiones", 8, 6, TechniqueStatus.COMPENSATION, 1, false),
            ExerciseSetEvent("2026-12-05", "100", "Remo unilateral", 8, 8, TechniqueStatus.CLEAN, 3, false)
        )
        val stored = rows.joinToString("\n") { AnalyticsEngine.encode(it) }
        val decoded = AnalyticsEngine.decode(stored)
        val summary = AnalyticsEngine.summarize(decoded)
        assertEquals(1, summary.sessionCount)
        assertEquals(3, summary.setCount)
        assertEquals(16, summary.validReps)
        assertEquals(22, summary.attemptedReps)
        assertEquals(8, summary.byExercise["Flexiones"])
        assertTrue(summary.painFlags == 0)
    }

    @Test fun sessionCountStillIncludesASessionWithPainFlags() {
        val event = ExerciseSetEvent("2026-12-05", "pain-session", "Flexiones", 8, 3, TechniqueStatus.INVALID, 0, true)
        val summary = AnalyticsEngine.summarize(listOf(event))
        assertEquals(1, summary.sessionCount)
        assertEquals(1, summary.painFlags)
        assertEquals(0, summary.validReps)
    }

    @Test fun malformedLinesAreIgnored() {
        assertTrue(AnalyticsEngine.decode("no-es-un-evento").isEmpty())
    }
}
