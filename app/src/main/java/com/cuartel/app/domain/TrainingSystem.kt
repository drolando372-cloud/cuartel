package com.cuartel.app.domain

/** Datos de rendimiento autoinformados; no equivalen a medición biomecánica. */
enum class TechniqueStatus { CLEAN, COMPENSATION, INVALID }
enum class ProgressionAction { REVIEW, REST, REGRESS, HOLD, PROGRESS }

data class TrainingSetRecord(
    val plannedReps: Int,
    val actualReps: Int,
    val technique: TechniqueStatus,
    val rir: Int?,
    val pain: Boolean = false
)

data class TrainingSessionRecord(
    val sessionId: String,
    val date: String,
    val sets: List<TrainingSetRecord>
)

data class ExercisePlanState(
    val variationIndex: Int = 0,
    val sets: Int = 2,
    val targetReps: Int = 8,
    val restSeconds: Int = 120
) {
    init {
        require(variationIndex >= 0)
        require(sets in 1..5)
        require(targetReps in 1..30)
        require(restSeconds in 30..300)
    }
}

data class RecoveryStatus(
    val readiness: Int = 3, // 1 = muy baja; 5 = muy buena
    val soreness: Int = 2,   // 0 = ninguna; 5 = intensa
    val fatigue: Int = 2,    // 0 = ninguna; 5 = intensa
    val pain: Boolean = false
) {
    init {
        require(readiness in 1..5)
        require(soreness in 0..5)
        require(fatigue in 0..5)
    }
}

data class ProgressionDecision(
    val action: ProgressionAction,
    val nextPlan: ExercisePlanState,
    val reason: String
)

/**
 * Progresión conservadora por ejercicio. Exige dos sesiones consecutivas sólidas;
 * no premia volumen defectuoso ni recorta descansos para forzar dificultad.
 */
object TrainingProgressionEngine {
    fun evaluate(
        current: ExercisePlanState,
        recentSessions: List<TrainingSessionRecord>,
        recovery: RecoveryStatus,
        maxVariationIndex: Int
    ): ProgressionDecision {
        require(maxVariationIndex >= 0)
        require(recentSessions.all { session ->
            session.sessionId.isNotBlank() && session.sets.all {
                it.plannedReps > 0 && it.actualReps in 0..1000 && (it.rir == null || it.rir in 0..5)
            }
        })

        if (recovery.pain || recentSessions.lastOrNull()?.sets?.any { it.pain } == true) {
            return ProgressionDecision(ProgressionAction.REVIEW, current, "Hay dolor registrado. Suspender la progresión y revisar antes de retomar.")
        }
        if (recovery.readiness <= 1 || recovery.soreness >= 5 || recovery.fatigue >= 5) {
            return ProgressionDecision(ProgressionAction.REST, current, "La recuperación es insuficiente hoy. Reprogramar o descansar; no compensar aumentando esfuerzo.")
        }
        if (recentSessions.isEmpty()) {
            return ProgressionDecision(ProgressionAction.HOLD, current, "Aún no hay historial suficiente. Mantener la prescripción y reunir datos reales.")
        }

        fun successful(session: TrainingSessionRecord): Boolean = session.sets.isNotEmpty() &&
            session.sets.all { it.actualReps == it.plannedReps && it.technique == TechniqueStatus.CLEAN && it.rir != null && it.rir >= 3 }
        fun difficult(session: TrainingSessionRecord): Boolean = session.sets.isNotEmpty() &&
            session.sets.any { it.technique == TechniqueStatus.INVALID || it.rir == 0 || (it.actualReps < it.plannedReps && it.rir != null && it.rir <= 1) }

        val lastTwo = recentSessions.takeLast(2)
        if (lastTwo.size == 2 && lastTwo.all(::successful) && recovery.readiness >= 3 && recovery.soreness <= 2 && recovery.fatigue <= 2) {
            val next = when {
                current.targetReps < 12 -> current.copy(targetReps = current.targetReps + 1)
                current.sets < 3 -> current.copy(sets = current.sets + 1, targetReps = 8)
                current.variationIndex < maxVariationIndex -> current.copy(variationIndex = current.variationIndex + 1, sets = 2, targetReps = 6)
                else -> current
            }
            return if (next == current) {
                ProgressionDecision(ProgressionAction.HOLD, current, "Esta variante ya está en el máximo configurado. Mantener y consolidar.")
            } else {
                ProgressionDecision(ProgressionAction.PROGRESS, next, "Dos sesiones consecutivas cumplieron el objetivo con técnica limpia y margen. Se propone un único ajuste pequeño.")
            }
        }

        if (lastTwo.size == 2 && lastTwo.all(::difficult)) {
            val next = if (current.variationIndex > 0) {
                current.copy(variationIndex = current.variationIndex - 1, sets = 2, targetReps = 6)
            } else {
                current.copy(targetReps = (current.targetReps - 2).coerceAtLeast(4), sets = minOf(current.sets, 2))
            }
            return ProgressionDecision(ProgressionAction.REGRESS, next, "Dos sesiones muestran dificultad repetida. Reducir una variable para recuperar técnica y continuidad.")
        }

        return ProgressionDecision(ProgressionAction.HOLD, current, "Mantener. Falta una segunda sesión sólida o la técnica, el esfuerzo o la recuperación aún no justifican cambios.")
    }
}

data class PlannedDay(val dayOfWeek: Int, val routineCode: String?, val label: String)

/** Calendario inicial de 2 o 3 días; los niveles narrativos no deciden la frecuencia. */
object TrainingCalendarEngine {
    fun plannedDays(daysPerWeek: Int): List<Int> = when (daysPerWeek.coerceIn(2, 3)) {
        2 -> listOf(2, 5) // lunes y jueves
        else -> listOf(2, 4, 6) // lunes, miércoles y viernes
    }

    fun routineFor(daysPerWeek: Int, dayOfWeek: Int): String? {
        val code = when (daysPerWeek.coerceIn(2, 3)) {
            2 -> mapOf(2 to "D", 5 to "D")
            else -> mapOf(2 to "A", 4 to "B", 6 to "C")
        }
        return code[dayOfWeek]
    }

    /** Aplica un desplazamiento semanal sin alterar el orden de las rutinas. */
    fun routineForShifted(
        daysPerWeek: Int,
        actualDayOfWeek: Int,
        shiftDays: Int = 0,
        routineRotation: Int = 0
    ): String? {
        val normalizedShift = ((shiftDays % 7) + 7) % 7
        val baseDay = (((actualDayOfWeek - 1 - normalizedShift) % 7) + 7) % 7 + 1
        val baseRoutine = routineFor(daysPerWeek, baseDay) ?: return null
        if (daysPerWeek.coerceIn(2, 3) == 2) return baseRoutine
        val sequence = listOf("A", "B", "C")
        val currentIndex = sequence.indexOf(baseRoutine)
        if (currentIndex < 0) return baseRoutine
        val rotation = ((routineRotation % sequence.size) + sequence.size) % sequence.size
        return sequence[(currentIndex + rotation) % sequence.size]
    }

    data class NextSession(
        val daysFromToday: Int, val dayOfWeek: Int, val routineCode: String,
        val shiftDays: Int = 0, val routineRotation: Int = 0
    )

    /**
     * Alinea la semana futura con una rutina concreta después de entrenar fuera del calendario.
     * Busca la fecha más próxima que deje el descanso mínimo y el desplazamiento semanal
     * que mantiene el orden A/B/C (o D en el plan de dos días).
     */
    fun nextEligibleRoutine(
        daysPerWeek: Int,
        todayDayOfWeek: Int,
        routineCode: String,
        minimumDaysAhead: Int = 2
    ): NextSession? {
        val validCodes = if (daysPerWeek.coerceIn(2, 3) == 2) setOf("D") else setOf("A", "B", "C")
        if (routineCode !in validCodes) return null
        val firstOffset = minimumDaysAhead.coerceIn(1, 7)
        for (offset in firstOffset..14) {
            val day = ((todayDayOfWeek - 1 + offset) % 7) + 1
            for (shift in 0..6) {
                for (rotation in 0..2) {
                    if (routineForShifted(daysPerWeek, day, shift, rotation) == routineCode) {
                        return NextSession(offset, day, routineCode, shift, rotation)
                    }
                }
            }
        }
        return null
    }

    /**
     * Busca la siguiente sesión elegible respetando el intervalo mínimo entre fechas.
     * minimumDaysAhead=2 significa dejar al menos un día completo de recuperación.
     */
    fun nextEligibleSession(
        daysPerWeek: Int,
        todayDayOfWeek: Int,
        shiftDays: Int = 0,
        minimumDaysAhead: Int = 1,
        routineRotation: Int = 0
    ): NextSession? {
        val firstOffset = minimumDaysAhead.coerceIn(1, 7)
        for (offset in firstOffset..14) {
            val day = ((todayDayOfWeek - 1 + offset) % 7) + 1
            val routine = routineForShifted(daysPerWeek, day, shiftDays, routineRotation)
            if (routine != null) return NextSession(offset, day, routine, shiftDays, routineRotation)
        }
        return null
    }

    /** Devuelve el próximo día de reprogramación, evitando repetir el día actual. */
    fun nextRescheduleDay(todayDayOfWeek: Int, daysPerWeek: Int, completedDays: Set<Int>): Int? {
        val planned = plannedDays(daysPerWeek)
        for (offset in 1..7) {
            val candidate = ((todayDayOfWeek - 1 + offset) % 7) + 1
            if (candidate in planned && candidate !in completedDays) return candidate
        }
        return null
    }

    fun week(startDayOfWeek: Int, daysPerWeek: Int): List<PlannedDay> =
        (0 until 7).map { offset ->
            val day = ((startDayOfWeek - 1 + offset) % 7) + 1
            val code = routineFor(daysPerWeek, day)
            PlannedDay(day, code, if (code == null) "Recuperación" else "Entrenamiento $code")
        }
}
