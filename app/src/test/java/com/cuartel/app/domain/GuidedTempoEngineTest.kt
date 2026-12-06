package com.cuartel.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidedTempoEngineTest {
    @Test fun tempoHasTwoOneTwoPhases() {
        assertEquals(listOf(2, 1, 2), GuidedTempoEngine.standardPhases.map { it.seconds })
    }

    @Test fun animationProgressHoldsAtBottomDuringPause() {
        assertEquals(0f, GuidedTempoEngine.cycleProgress(0, 0f), 0.0001f)
        assertEquals(0.5f, GuidedTempoEngine.cycleProgress(0, 1f), 0.0001f)
        assertEquals(0.5f, GuidedTempoEngine.cycleProgress(1, 0.8f), 0.0001f)
        assertEquals(1f, GuidedTempoEngine.cycleProgress(2, 1f), 0.0001f)
    }

    @Test fun oneCompleteRepDoesNotRequirePerRepConfirmation() {
        val lower = GuidedTempoEngine.advance(0, 0, 8)
        val pause = GuidedTempoEngine.advance(lower.phaseIndex, lower.repetitionsCompleted, 8)
        val rise = GuidedTempoEngine.advance(pause.phaseIndex, pause.repetitionsCompleted, 8)
        assertEquals(0, rise.phaseIndex)
        assertEquals(1, rise.repetitionsCompleted)
        assertFalse(rise.seriesTargetReached)
    }

    @Test fun seriesTargetIsDetectedAtEndOfFinalRise() {
        val step = GuidedTempoEngine.advance(2, 7, 8)
        assertEquals(8, step.repetitionsCompleted)
        assertTrue(step.seriesTargetReached)
    }

    @Test fun tempoCounterCanContinuePastTheInitialTarget() {
        val step = GuidedTempoEngine.advance(2, 8, 8)
        assertEquals(9, step.repetitionsCompleted)
        assertTrue(step.seriesTargetReached)
    }

}
