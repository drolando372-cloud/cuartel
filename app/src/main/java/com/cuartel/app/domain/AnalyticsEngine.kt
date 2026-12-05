package com.cuartel.app.domain

data class ExerciseSetEvent(
    val date: String,
    val sessionId: String,
    val exercise: String,
    val plannedReps: Int,
    val actualReps: Int,
    val technique: TechniqueStatus,
    val rir: Int?,
    val pain: Boolean
)

data class TrainingAnalytics(
    val sessionCount: Int,
    val setCount: Int,
    val validReps: Int,
    val attemptedReps: Int,
    val cleanSetCount: Int,
    val painFlags: Int,
    val byExercise: Map<String, Int>
)

object AnalyticsEngine {
    /** CSV compacto versionado por delimitadores simples; nombres actuales no contienen '|'. */
    fun decode(lines: String): List<ExerciseSetEvent> = lines.lineSequence().mapNotNull { line ->
        val p = line.split('|')
        if (p.size != 8) return@mapNotNull null
        val planned = p[3].toIntOrNull() ?: return@mapNotNull null
        val actual = p[4].toIntOrNull() ?: return@mapNotNull null
        val technique = runCatching { TechniqueStatus.valueOf(p[5]) }.getOrNull() ?: return@mapNotNull null
        val rir = p[6].toIntOrNull()?.takeIf { it in 0..5 }
        ExerciseSetEvent(p[0], p[1], p[2], planned, actual, technique, rir, p[7].toBooleanStrictOrNull() ?: false)
    }.toList()

    fun encode(event: ExerciseSetEvent): String = listOf(
        event.date, event.sessionId, event.exercise, event.plannedReps.toString(), event.actualReps.toString(),
        event.technique.name, event.rir?.toString() ?: "", event.pain.toString()
    ).joinToString("|")

    fun summarize(events: List<ExerciseSetEvent>, fromDateInclusive: String? = null): TrainingAnalytics {
        val recent = events.filter { fromDateInclusive == null || it.date >= fromDateInclusive }
        return TrainingAnalytics(
            sessionCount = recent.map { it.date to it.sessionId }.distinct().size,
            setCount = recent.size,
            validReps = recent.filter { it.technique == TechniqueStatus.CLEAN && !it.pain }.sumOf { it.actualReps },
            attemptedReps = recent.sumOf { it.actualReps },
            cleanSetCount = recent.count { it.technique == TechniqueStatus.CLEAN && !it.pain },
            painFlags = recent.count { it.pain },
            byExercise = recent.groupBy { it.exercise }.mapValues { (_, rows) ->
                rows.filter { it.technique == TechniqueStatus.CLEAN && !it.pain }.sumOf { it.actualReps }
            }.toSortedMap()
        )
    }
}
