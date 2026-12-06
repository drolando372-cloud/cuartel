package com.cuartel.app.domain

enum class SetQuality { CLEAN, COMPENSATION, INVALID }
enum class SessionDecision { HOLD, READY_TO_PROGRESS, REVIEW }

data class SetPerformance(
    val plannedReps: Int,
    val completedReps: Int,
    val quality: SetQuality,
    val rir: Int?,
    val painReported: Boolean = false
)

data class SessionResult(
    val decision: SessionDecision,
    val completedSets: Int,
    val totalReps: Int,
    val explanation: String
)

/** Extra repetitions are retained, but a progression suggestion requires an exact, clean target match on every set. */
object SessionEngine {
    fun evaluate(sets: List<SetPerformance>): SessionResult {
        require(sets.isNotEmpty()) { "La sesión debe contener al menos una serie" }
        sets.forEach {
            require(it.plannedReps > 0) { "Las repeticiones previstas deben ser positivas" }
            require(it.completedReps in 0..1000) { "Las repeticiones reales deben estar entre 0 y 1000" }
            require(it.rir == null || it.rir in 0..5) { "RIR debe estar entre 0 y 5" }
        }
        val completedSets = sets.count { it.completedReps >= it.plannedReps }
        val totalReps = sets.sumOf { it.completedReps }
        val result = when {
            sets.any { it.painReported } -> SessionDecision.REVIEW
            sets.all { it.completedReps == it.plannedReps && it.quality == SetQuality.CLEAN && it.rir != null && it.rir >= 3 } -> SessionDecision.READY_TO_PROGRESS
            else -> SessionDecision.HOLD
        }
        val explanation = when (result) {
            SessionDecision.REVIEW -> "Se registró dolor. Detener el ejercicio y revisar antes de retomarlo."
            SessionDecision.READY_TO_PROGRESS -> "Todas las series alcanzaron el objetivo con técnica limpia y al menos 3 repeticiones en reserva. Se puede considerar un ajuste gradual en la próxima planificación."
            SessionDecision.HOLD -> if (sets.any { it.completedReps > it.plannedReps }) {
                "Se registraron repeticiones adicionales. Se conservan como rendimiento real, pero no generan progresión automática; mantener la prescripción hasta reunir sesiones comparables."
            } else "Mantener la prescripción. Faltan datos o alguna serie no cumplió todos los criterios para progresar."
        }
        return SessionResult(result, completedSets, totalReps, explanation)
    }
}
