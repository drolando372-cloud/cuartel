package com.cuartel.app.domain

data class TempoPhase(val cue: String, val seconds: Int)

data class GuidedStep(
    val phaseIndex: Int,
    val repetitionsCompleted: Int,
    val seriesTargetReached: Boolean
)

/** Ritmo didáctico 2-1-2. El motor guía el tiempo; no detecta el movimiento corporal. */
object GuidedTempoEngine {
    val standardPhases = listOf(
        TempoPhase("BAJA", 2),
        TempoPhase("PAUSA", 1),
        TempoPhase("SUBE", 2)
    )

    fun cycleProgress(phaseIndex: Int, phaseProgress: Float): Float {
        val p = phaseProgress.coerceIn(0f, 1f)
        return when (phaseIndex.coerceIn(0, standardPhases.lastIndex)) {
            0 -> p * 0.5f
            1 -> 0.5f
            else -> 0.5f + p * 0.5f
        }
    }

    /** Completa una fase; al cerrar la subida suma un ciclo sin pedir confirmación manual. */
    fun advance(phaseIndex: Int, completedReps: Int, targetReps: Int): GuidedStep {
        require(targetReps > 0)
        val phase = phaseIndex.coerceIn(0, standardPhases.lastIndex)
        val reps = completedReps.coerceIn(0, 1000)
        if (phase < standardPhases.lastIndex) {
            return GuidedStep(phase + 1, reps, false)
        }
        val nextReps = (reps + 1).coerceAtMost(1000)
        return GuidedStep(0, nextReps, nextReps >= targetReps)
    }
}
