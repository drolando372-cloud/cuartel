package com.cuartel.app.domain

data class ExerciseSetEvent(
    val date: String,
    val sessionId: String,
    val exercise: String,
    val plannedReps: Int,
    val actualReps: Int,
    val technique: TechniqueStatus,
    val rir: Int?,
    val pain: Boolean,
    /** 0 identifica un registro antiguo que no guardaba número de serie. */
    val setIndex: Int = 0,
    /** Clave idempotente para impedir que una doble pulsación duplique la serie. */
    val eventId: String = ""
)

enum class SessionStatus { COMPLETED, PARTIAL, STOPPED_PAIN, STOPPED_TIMEOUT, CANCELLED }

data class SessionLifecycleEvent(
    val date: String,
    val status: SessionStatus,
    val sessionId: String
)

data class TrainingAnalytics(
    val sessionCount: Int,
    val setCount: Int,
    val validReps: Int,
    val attemptedReps: Int,
    val cleanSetCount: Int,
    val painFlags: Int,
    val byExercise: Map<String, Int>,
    val completedSessionCount: Int = 0,
    val partialSessionCount: Int = 0,
    val stoppedSessionCount: Int = 0,
    val unclassifiedSessionCount: Int = 0
)

object AnalyticsEngine {
    /** Acepta el formato histórico de 8 campos y el nuevo formato de 10 campos. */
    fun decode(lines: String): List<ExerciseSetEvent> = lines.lineSequence().mapNotNull { line ->
        val p = line.split('|')
        if (p.size != 8 && p.size != 10) return@mapNotNull null
        val planned = p[3].toIntOrNull() ?: return@mapNotNull null
        val actual = p[4].toIntOrNull()?.takeIf { it in 0..1000 } ?: return@mapNotNull null
        val technique = runCatching { TechniqueStatus.valueOf(p[5]) }.getOrNull() ?: return@mapNotNull null
        val rir = p[6].toIntOrNull()?.takeIf { it in 0..5 }
        val setIndex = if (p.size == 10) p[8].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null else 0
        val eventId = if (p.size == 10) p[9].takeIf { it.isNotBlank() } ?: return@mapNotNull null else ""
        ExerciseSetEvent(p[0], p[1], p[2], planned, actual, technique, rir, p[7].toBooleanStrictOrNull() ?: false, setIndex, eventId)
    }.toList()

    fun encode(event: ExerciseSetEvent): String {
        val legacyFields = listOf(
            event.date, event.sessionId, event.exercise, event.plannedReps.toString(), event.actualReps.toString(),
            event.technique.name, event.rir?.toString() ?: "", event.pain.toString()
        )
        // Las llamadas antiguas siguen generando el formato anterior; la app nueva pasa ID e índice explícitos.
        if (event.eventId.isBlank() || event.setIndex <= 0) return legacyFields.joinToString("|")
        return (legacyFields + listOf(event.setIndex.toString(), event.eventId)).joinToString("|")
    }

    fun decodeLifecycle(lines: String): List<SessionLifecycleEvent> = lines.lineSequence().mapNotNull { line ->
        val p = line.split('|')
        if (p.size != 3) return@mapNotNull null
        val status = runCatching { SessionStatus.valueOf(p[1]) }.getOrNull() ?: return@mapNotNull null
        if (p[0].isBlank() || p[2].isBlank()) return@mapNotNull null
        SessionLifecycleEvent(p[0], status, p[2])
    }.toList()

    /** El ID queda al final para permitir escritura idempotente desde AppendOnlyLog. */
    fun encodeLifecycle(event: SessionLifecycleEvent): String =
        "${event.date}|${event.status.name}|${event.sessionId}"

    fun summarize(
        events: List<ExerciseSetEvent>,
        fromDateInclusive: String? = null,
        lifecycle: List<SessionLifecycleEvent> = emptyList()
    ): TrainingAnalytics {
        val recent = events.filter { fromDateInclusive == null || it.date >= fromDateInclusive }
        val sessionKeys = recent.map { it.date to it.sessionId }.distinct().toSet()
        val statusBySession = lifecycle
            .filter { fromDateInclusive == null || it.date >= fromDateInclusive }
            .associateBy { it.date to it.sessionId }
        val completed = sessionKeys.count { statusBySession[it]?.status == SessionStatus.COMPLETED }
        val stopped = sessionKeys.count {
            statusBySession[it]?.status in setOf(SessionStatus.STOPPED_PAIN, SessionStatus.STOPPED_TIMEOUT)
        }
        // Una sesión detenida también es una sesión parcial; stopped es un subconjunto de partial.
        val partial = sessionKeys.count {
            statusBySession[it]?.status in setOf(SessionStatus.PARTIAL, SessionStatus.STOPPED_PAIN, SessionStatus.STOPPED_TIMEOUT)
        }
        val unclassified = sessionKeys.size - completed - partial -
            sessionKeys.count { statusBySession[it]?.status == SessionStatus.CANCELLED }
        return TrainingAnalytics(
            sessionCount = sessionKeys.size,
            setCount = recent.size,
            validReps = recent.filter { it.technique == TechniqueStatus.CLEAN && !it.pain }.sumOf { it.actualReps },
            attemptedReps = recent.sumOf { it.actualReps },
            cleanSetCount = recent.count { it.technique == TechniqueStatus.CLEAN && !it.pain },
            painFlags = recent.count { it.pain },
            byExercise = recent.groupBy { it.exercise }.mapValues { (_, rows) ->
                rows.filter { it.technique == TechniqueStatus.CLEAN && !it.pain }.sumOf { it.actualReps }
            }.toSortedMap(),
            completedSessionCount = completed,
            partialSessionCount = partial,
            stoppedSessionCount = stopped,
            unclassifiedSessionCount = unclassified
        )
    }
}
