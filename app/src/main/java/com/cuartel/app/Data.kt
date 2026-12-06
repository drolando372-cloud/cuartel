package com.cuartel.app

import android.content.Context
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.cuartel.app.domain.ActivityBand
import com.cuartel.app.domain.AppendOnlyLog
import java.io.File
import com.cuartel.app.domain.NutritionEngine
import com.cuartel.app.domain.NutritionGoal
import com.cuartel.app.domain.NutritionInput
import com.cuartel.app.domain.TrainingCalendarEngine

val BG = Color(0xFF0C100D)
val CARD = Color(0xFF1A211B)
val OLIVE = Color(0xFF71864C)
val ORANGE = Color(0xFFFF9A22)
val TRACK = Color(0xFF394238)

val GOALS = listOf("Perder grasa", "Ganar masa", "Recomposición")
val GOAL_HELP = listOf(
    "Perder grasa: bajar barriga y peso",
    "Ganar masa: más músculo y fuerza",
    "Recomposición: mismo peso, más músculo"
)

class Store(ctx: Context) {
    private val appContext = ctx.applicationContext
    private val sp = appContext.getSharedPreferences("cuartel", Context.MODE_PRIVATE)
    private val trainingLog = AppendOnlyLog(File(appContext.filesDir, "cuartel_training_history_v1.log"))
    private val lifecycleLog = AppendOnlyLog(File(appContext.filesDir, "cuartel_session_lifecycle_v1.log"))

    init {
        migrateLegacyLog("training_history", trainingLog)
        migrateLegacyLog("session_lifecycle", lifecycleLog)
    }

    private fun migrateLegacyLog(key: String, log: AppendOnlyLog) {
        val legacy = sp.getString(key, null)
        if (!legacy.isNullOrBlank()) {
            val legacyContent = legacy.trimEnd()
            val currentContent = log.read()
            val legacyAlreadyPresent = currentContent == legacyContent || currentContent.startsWith(legacyContent + "\n")
            if (!legacyAlreadyPresent) log.replace(legacyContent)
            sp.edit().remove(key).commit()
        }
    }

    fun get(k: String, d: String = ""): String = when (k) {
        "training_history" -> trainingLog.read().ifBlank { d }
        "session_lifecycle" -> lifecycleLog.read().ifBlank { d }
        else -> sp.getString(k, d) ?: d
    }

    fun put(k: String, v: String) {
        when (k) {
            "training_history" -> trainingLog.replace(v)
            "session_lifecycle" -> lifecycleLog.replace(v)
            else -> sp.edit().putString(k, v).apply()
        }
    }

    fun getSet(k: String): Set<String> = sp.getStringSet(k, emptySet())?.toSet() ?: emptySet()
    fun putSet(k: String, v: Set<String>) { sp.edit().putStringSet(k, v).apply() }

    /** training_history y session_lifecycle son append-only; maxLines se ignora deliberadamente. */
    fun appendLine(k: String, line: String, maxLines: Int = 1500) {
        when (k) {
            "training_history" -> trainingLog.append(line)
            "session_lifecycle" -> lifecycleLog.append(line)
            else -> synchronized(sp) {
                val existing = sp.getString(k, "") ?: ""
                val limit = maxLines.coerceAtLeast(1)
                val rows = (existing.lineSequence().filter { it.isNotBlank() } + sequenceOf(line)).toList().takeLast(limit)
                sp.edit().putString(k, rows.joinToString("\n")).apply()
            }
        }
    }

    fun appendUniqueLine(k: String, line: String, identity: String): Boolean = when (k) {
        "training_history" -> trainingLog.appendUnique(line, identity)
        "session_lifecycle" -> lifecycleLog.appendUnique(line, identity)
        else -> throw IllegalArgumentException("La escritura idempotente solo está habilitada para registros de sesión")
    }

    fun clearAll() {
        trainingLog.clear()
        lifecycleLog.clear()
        sp.edit().clear().commit()
    }
}

fun fmtDate(c: Calendar): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

// ---------- Perfil y metas ----------
data class Profile(
    val alias: String, val male: Boolean, val age: Int,
    val w: Double, val h: Double, val goal: Int, val level: Int,
    val activity: Int = 0, val daysPerWeek: Int = 2
)

fun loadProfile(s: Store): Profile {
    val age = s.get("age", "30").toIntOrNull()?.takeIf { it in 18..100 } ?: 30
    val weight = s.get("w", "70").toDoubleOrNull()?.takeIf { it in 30.0..300.0 } ?: 70.0
    val height = s.get("h", "170").toDoubleOrNull()?.takeIf { it in 120.0..230.0 } ?: 170.0
    return Profile(
        s.get("alias").ifBlank { "Recluta" }, s.get("male", "1") == "1",
        age, weight, height, s.get("goal", "2").toIntOrNull()?.coerceIn(0, 2) ?: 2,
        s.get("level", "0").toIntOrNull()?.coerceIn(0, 2) ?: 0,
        s.get("activity", "0").toIntOrNull()?.coerceIn(0, 2) ?: 0,
        s.get("days_per_week", "2").toIntOrNull()?.coerceIn(2, 3) ?: 2
    )
}

data class Targets(val kcal: Int, val prot: Int, val carb: Int, val fat: Int)

fun targets(p: Profile): Targets {
    val activity = when (p.activity) {
        1 -> ActivityBand.LIGHT
        2 -> ActivityBand.MODERATE
        else -> ActivityBand.LOW
    }
    val goal = when (p.goal) {
        0 -> NutritionGoal.FAT_LOSS
        1 -> NutritionGoal.MUSCLE_GAIN
        else -> NutritionGoal.MAINTENANCE
    }
    val result = NutritionEngine.calculate(
        NutritionInput(p.w, p.h, p.age, p.male, activity, goal)
    )
    return Targets(result.calories, result.proteinGrams, result.carbsGrams, result.fatGrams)
}

/** Plan semanal según disponibilidad real. null = día de descanso. */
fun routineFor(daysPerWeek: Int, dow: Int): String? =
    TrainingCalendarEngine.routineFor(daysPerWeek, dow)

// ---------- Motor de progresión ----------
fun defaultRestSeconds(exerciseName: String): Int = when (exerciseName) {
    "Sentadilla búlgara", "Goblet squat", "Peso muerto rumano", "Zancada atrás asistida" -> 120
    "Flexiones", "Fondos de tríceps", "Flexiones pike", "Flexiones declinadas",
    "Remo unilateral", "Remo con mochila", "Press militar" -> 120
    "Curl de bíceps", "Pájaros inclinados", "Dead bug" -> 75
    else -> 90
}

data class Prog(
    val reps: Int = 8, val sets: Int = 3, val rest: Int = 90,
    val tempo: Int = 0, val level: Int = 0
) {
    fun enc() = "$reps,$sets,$rest,$tempo,$level"
    companion object {
        fun dec(s: String): Prog {
            val p = s.split(",").mapNotNull { it.toIntOrNull() }
            return if (p.size == 5) Prog(p[0], p[1], p[2], p[3], p[4]) else Prog()
        }
    }
}

fun progOf(s: Store, name: String, lvl: Int): Prog {
    val v = s.get("p_$name")
    val raw = if (v.isEmpty()) Prog(level = lvl, rest = defaultRestSeconds(name)) else Prog.dec(v)
    // Migra el antiguo valor universal de 90 s a una referencia inicial por ejercicio.
    val migratedRest = if (raw.rest == 90 && defaultRestSeconds(name) != 90) defaultRestSeconds(name) else raw.rest
    return raw.copy(
        reps = raw.reps.coerceIn(4, 30), sets = raw.sets.coerceIn(1, 5),
        rest = migratedRest.coerceIn(30, 300), tempo = raw.tempo.coerceIn(0, 1), level = raw.level.coerceIn(0, 2)
    )
}

/** Prescripción temporal, conservadora y no persistida para la primera sesión de adaptación. */
fun sessionProgOf(s: Store, name: String, lvl: Int): Prog {
    val base = progOf(s, name, lvl)
    if (s.get("initial_adaptation_pending") != "1") return base
    return base.copy(
        reps = minOf(base.reps, 6).coerceAtLeast(4),
        sets = minOf(base.sets, 2).coerceAtLeast(1),
        rest = maxOf(base.rest, 120)
    )
}


// ---------- Ejercicios ----------
data class Ex(val name: String, val equip: String, val levels: List<String>, val steps: List<String>, val mistake: String)

private fun e(n: String, eq: String, a: String, b: String, c: String, err: String, vararg s: String) =
    Ex(n, eq, listOf(a, b, c), s.toList(), err)

val EXS = listOf(
    e("Flexiones", "Pared o superficie fija y estable", "Inclinadas: manos en pared o apoyo firme", "Normales en el suelo", "Pies elevados y bajada lenta",
        "No dejes caer la cadera ni adelantes la cabeza para alcanzar el apoyo.",
        "Nivel 1: coloca las manos en una pared o superficie fija, firme y que no se deslice.",
        "Da pasos atrás hasta formar una línea recta de cabeza a talones; abdomen firme.",
        "Flexiona los codos acercando el pecho al apoyo y empuja para volver. Mantén los codos a unos 30–45° del torso."),
    e("Fondos de tríceps", "Silla", "Pies en el suelo", "Pies sobre otra silla", "Una pierna levantada",
        "No abras los codos ni te encojas de hombros.",
        "Siéntate en el borde de la silla y apoya las manos a los lados de la cadera.",
        "Saca la cadera hacia delante y baja doblando los codos hacia atrás.",
        "Sube estirando los brazos."),
    e("Flexiones pike", "Pared", "Cadera alta, pies en el suelo", "Pies sobre la silla", "Pies en la pared (casi vertical)",
        "No apoyes la cabeza en el suelo.",
        "Forma una V invertida: cadera arriba, brazos y piernas rectos.",
        "Baja la cabeza entre las manos doblando los codos.",
        "Empuja y vuelve a la V."),
    e("Flexiones declinadas", "Silla", "Pies sobre la cama", "Pies sobre la silla", "Pies en la silla y bajada de 3 s",
        "No arquees la espalda baja.",
        "Pies sobre la silla, manos en el suelo al ancho de los hombros.",
        "Baja el pecho hacia el suelo con el cuerpo recto.",
        "Empuja hasta estirar los brazos."),
    e("Sentadilla búlgara", "Silla", "Sin peso", "Con una mancuerna", "Mancuerna pesada y bajada lenta",
        "No dejes que la rodilla se vaya hacia adentro.",
        "Apoya el empeine del pie de atrás sobre la silla.",
        "Baja doblando la pierna de adelante, torso recto.",
        "Sube empujando con el talón de adelante. Luego cambia de pierna."),
    e("Goblet squat", "Mochila cerrada o garrafa segura", "Sin peso, brazos al frente", "Mochila ligera abrazada al pecho", "Más carga en mochila, sin perder postura",
        "No levantes los talones.",
        "Abraza una mochila cerrada o usa solo tu peso; pies al ancho de los hombros.",
        "Baja como si te sentaras, con la espalda recta.",
        "Sube empujando el suelo con todo el pie."),
    e("Peso muerto rumano", "Mochila cerrada o botellas", "Sin peso", "Mochila ligera", "Mochila más cargada, bajada controlada",
        "No encorves la espalda.",
        "De pie, rodillas apenas dobladas, mochila o botellas frente a los muslos.",
        "Lleva la cadera hacia atrás y baja la carga pegada a las piernas.",
        "Siente el estiramiento atrás del muslo y sube apretando los glúteos."),
    e("Remo unilateral", "Botella o mochila y silla firme", "Botella ligera", "Mochila con carga moderada", "Más carga, con pausa arriba",
        "No encorves la espalda ni gires el torso.",
        "Apoya una mano en la silla y inclina el torso, espalda recta.",
        "Jala la botella o mochila hacia la cadera llevando el codo atrás.",
        "Baja lento. Termina las repeticiones y cambia de lado."),
    e("Remo con mochila", "Mochila ligera y silla firme", "Mochila ligera", "Mochila con carga moderada", "Mochila más cargada, sin perder postura",
        "No gires el tronco ni redondees la espalda.",
        "Apoya una mano en una silla estable y separa los pies para tener base firme.",
        "Con la otra mano, lleva la mochila hacia la cadera manteniendo el codo cerca del cuerpo.",
        "Baja despacio y cambia de lado. Asegura los objetos dentro de la mochila."),
    e("Zancada atrás asistida", "Pared o apoyo firme", "Recorrido corto con apoyo", "Recorrido cómodo sin apoyo", "Botellas ligeras si controlas la técnica",
        "No pierdas el equilibrio ni dejes que la rodilla colapse hacia dentro.",
        "De pie junto a una pared o apoyo estable, separa los pies al ancho de caderas.",
        "Lleva un pie hacia atrás y baja solo hasta donde mantengas estabilidad.",
        "Empuja el suelo para volver y alterna lados."),
    e("Curl de bíceps", "Botellas o mochila pequeña", "Botellas ligeras", "Botellas más cargadas", "Más carga, bajada 3 s",
        "No uses impulso de la espalda.",
        "De pie, codos pegados al cuerpo.",
        "Sube las botellas o la carga doblando solo los codos.",
        "Baja despacio sin balancearte."),
    e("Press militar", "Botellas o mochila ligera", "Botellas ligeras", "Botellas más cargadas", "Más carga, una mano a la vez",
        "No arquees la espalda baja.",
        "De pie, botellas o mochila ligera a la altura de los hombros.",
        "Empuja hacia arriba sin arquear la zona lumbar.",
        "Baja controlado a los hombros. Abdomen apretado."),
    e("Pájaros inclinados", "Botellas pequeñas", "Sin peso, recorrido corto", "Botellas ligeras", "Botellas con pausa arriba",
        "No impulses el tronco ni eleves los hombros hacia las orejas.",
        "Inclina el torso desde la cadera y mantén la espalda estable.",
        "Con codos ligeramente flexionados, abre los brazos hacia los lados.",
        "Baja con control y evita girar el tronco."),
    e("Dead bug", "Suelo o toalla doblada", "Brazos o piernas por separado", "Brazo y pierna contrarios", "Extensión larga con pausa",
        "No arquees la zona lumbar ni contengas la respiración.",
        "Acuéstate boca arriba; caderas y rodillas a 90 grados, brazos hacia arriba.",
        "Extiende lentamente brazo y pierna contrarios sin despegar la espalda baja.",
        "Regresa al centro y alterna lados con control.")
)

fun stepsFor(ex: Ex, level: Int): List<String> = when (ex.name) {
    "Flexiones" -> when (level.coerceIn(0, 2)) {
        0 -> listOf(
            "Coloca las manos sobre una mesa robusta o encimera que no se mueva, aproximadamente a la altura del pecho. No uses una silla suelta.",
            "Aléjate hasta formar una línea recta desde la cabeza hasta los talones; apoya el peso en las manos y en las puntas de los pies.",
            "Flexiona los codos y acerca el pecho al borde del apoyo. Mantén abdomen y glúteos activos.",
            "Empuja el apoyo para volver. No hundas la cadera ni adelantes la cabeza."
        )
        1 -> listOf(
            "Coloca las manos en el suelo, un poco más abiertas que los hombros.",
            "Extiende las piernas y mantén cabeza, espalda y cadera alineadas.",
            "Baja el pecho hacia el suelo doblando los codos, sin hundir la zona lumbar.",
            "Empuja el suelo hasta volver a la posición inicial."
        )
        else -> listOf(
            "Apoya los pies en una superficie firme que no se mueva y coloca las manos en el suelo.",
            "Mantén el cuerpo alineado y el abdomen activo; evita arquear la espalda.",
            "Baja el pecho entre las manos con un recorrido que puedas controlar.",
            "Empuja el suelo y vuelve arriba sin perder la alineación."
        )
    }
    "Fondos de tríceps" -> when (level.coerceIn(0, 2)) {
        0 -> listOf(
            "Usa una silla pesada, estable y apoyada contra una pared. Si se mueve, no hagas el ejercicio.",
            "Siéntate en el borde y coloca las manos junto a las caderas, con los dedos hacia delante.",
            "Lleva la cadera apenas delante del asiento. Flexiona los codos hacia atrás y baja solo un recorrido cómodo.",
            "Empuja el asiento para volver. Mantén los hombros lejos de las orejas y no fuerces profundidad."
        )
        1 -> listOf(
            "Coloca las manos en una silla estable y los talones sobre un segundo apoyo firme y bajo.",
            "Mantén la cadera cerca del borde de la silla; no te alejes demasiado del apoyo.",
            "Flexiona los codos hacia atrás y baja solo hasta donde los hombros estén cómodos.",
            "Empuja con las manos para regresar. Detente si aparece molestia en hombros o codos."
        )
        else -> listOf(
            "Usa la posición de fondos con pies en el suelo; levanta una pierna solo si ya controlas esa variante sin dolor.",
            "Mantén la cadera cerca de la silla y el tronco estable.",
            "Baja con un recorrido corto, sin dejar que los hombros se desplacen hacia delante.",
            "Empuja para volver y alterna la pierna elevada. Si pierdes control, vuelve a apoyar ambos pies."
        )
    }
    "Flexiones declinadas" -> when (level.coerceIn(0, 2)) {
        0 -> listOf(
            "Apoya los pies sobre una cama firme y estable; coloca las manos en el suelo algo más abiertas que los hombros.",
            "Alinea cabeza, espalda y cadera. Mantén el abdomen activo.",
            "Baja el pecho hacia el suelo doblando los codos, sin arquear la espalda.",
            "Empuja el suelo para volver. Si el apoyo se mueve, no uses esta variante."
        )
        1 -> listOf(
            "Apoya los pies sobre una silla robusta, inmóvil y contra una pared; manos en el suelo.",
            "Mantén el cuerpo alineado y los pies centrados sobre el asiento.",
            "Baja el pecho con control y sin hundir la cadera.",
            "Empuja el suelo para volver. No uses una silla ligera ni inestable."
        )
        else -> listOf(
            "Usa el apoyo alto únicamente si ya dominas la variante anterior; manos firmes en el suelo y pies sobre la silla estable.",
            "Mantén el abdomen y los glúteos activos para evitar arquear la zona lumbar.",
            "Baja contando aproximadamente 3 segundos, sin buscar más recorrido del que controles.",
            "Empuja el suelo para volver. Detente si la postura se deteriora."
        )
    }
    "Flexiones pike" -> when (level.coerceIn(0, 2)) {
        0 -> listOf("Coloca manos y pies en el suelo y eleva la cadera formando una V invertida.", "Mantén las rodillas ligeramente flexionadas si lo necesitas.", "Lleva la cabeza hacia el espacio entre las manos doblando los codos.", "Empuja el suelo y vuelve a la V sin hundir la zona lumbar.")
        1 -> listOf("Eleva los pies sobre una superficie baja y estable.", "Mantén la cadera alta y las manos firmes en el suelo.", "Baja la cabeza entre las manos sin dejar que los codos se abran demasiado.", "Empuja el suelo para regresar a la posición inicial.")
        else -> listOf("Coloca los pies en un apoyo firme junto a una pared, solo si ya dominas la variante anterior.", "Mantén el tronco estable y la cadera elevada.", "Flexiona los codos y baja la cabeza de forma controlada.", "Empuja para volver; detente si pierdes el equilibrio.")
    }
    "Zancada atrás asistida" -> when (level.coerceIn(0, 2)) {
        0 -> listOf("Ponte junto a una pared o apoyo que no se mueva y úsalo para equilibrarte.", "Da un paso corto hacia atrás y apoya la punta del pie.", "Flexiona ambas rodillas solo hasta donde mantengas equilibrio y control.", "Empuja con el pie delantero para volver y alterna lados.")
        1 -> listOf("Ponte de pie con los pies al ancho de las caderas.", "Da un paso atrás y baja manteniendo el tronco estable.", "La rodilla delantera sigue la dirección de los dedos del pie.", "Empuja el suelo para volver y alterna lados.")
        else -> listOf("Sujeta dos botellas ligeras solo si la variante libre es estable.", "Da un paso atrás sin perder el apoyo del pie delantero.", "Baja lentamente manteniendo la rodilla alineada.", "Vuelve arriba con control y alterna lados.")
    }
    "Goblet squat" -> when (level.coerceIn(0, 2)) {
        0 -> listOf("Pies aproximadamente al ancho de los hombros; brazos al frente para equilibrarte.", "Lleva la cadera atrás y abajo, sin levantar los talones.", "Baja solo hasta donde la espalda y las rodillas se mantengan controladas.", "Empuja el suelo con todo el pie para levantarte.")
        1 -> listOf("Abraza una mochila ligera y bien cerrada contra el pecho.", "Pies firmes y abdomen activo; inicia llevando cadera atrás y abajo.", "Deja que las rodillas sigan la dirección de los pies.", "Sube empujando el suelo sin redondear la espalda.")
        else -> listOf("Aumenta un poco la carga de la mochila, sin objetos sueltos.", "Mantén la carga pegada al pecho y el torso estable.", "Baja con control y sin despegar los talones.", "Sube con el mismo control. Detente si cambia la postura.")
    }
    "Dead bug" -> when (level.coerceIn(0, 2)) {
        0 -> listOf(
            "Acuéstate boca arriba sobre una superficie cómoda. Mantén la zona lumbar apoyada sin forzarla.",
            "Mantén caderas y rodillas flexionadas; mueve solo un brazo o una pierna cada vez.",
            "Aleja esa extremidad lentamente hasta donde puedas mantener el tronco quieto.",
            "Regresa al centro y alterna. No arquees la espalda ni contengas la respiración."
        )
        1 -> listOf(
            "Acuéstate boca arriba; coloca caderas y rodillas aproximadamente a 90 grados y brazos apuntando al techo.",
            "Extiende lentamente el brazo derecho y la pierna izquierda en direcciones opuestas.",
            "Detente antes de que la zona lumbar se despegue del suelo.",
            "Regresa al centro y alterna los lados con control."
        )
        else -> listOf(
            "Adopta la posición inicial del dead bug con abdomen activo y espalda baja estable.",
            "Extiende brazo y pierna contrarios con un recorrido más largo, solo si mantienes la espalda apoyada.",
            "Haz una pausa breve en el punto más lejano sin contener la respiración.",
            "Regresa lentamente y cambia de lado. Reduce el recorrido si la espalda se arquea."
        )
    }
    else -> ex.steps
}

val ROUTINES: Map<String, Pair<String, List<String>>> = mapOf(
    "A" to ("Cuerpo completo A" to listOf("Flexiones", "Zancada atrás asistida", "Remo unilateral", "Dead bug")),
    "B" to ("Cuerpo completo B" to listOf("Goblet squat", "Press militar", "Remo con mochila", "Peso muerto rumano", "Dead bug")),
    "C" to ("Cuerpo completo C" to listOf("Goblet squat", "Flexiones pike", "Curl de bíceps", "Pájaros inclinados", "Dead bug")),
    "D" to ("Cuerpo completo · 2 días" to listOf("Flexiones", "Zancada atrás asistida", "Remo unilateral", "Peso muerto rumano", "Dead bug"))
)

val TIPS = listOf(
    "Respira profundo: inhala 2 s, exhala 2 s.",
    "¡No aflojes, guerrillero!",
    "Controla la bajada: ahí se construye el músculo.",
    "Aprieta el abdomen en cada repetición.",
    "Toma un poco de agua.",
    "La constancia le gana al talento."
)

// ---------- Alimentos (porciones caseras, presupuesto bajo) ----------
data class Food(
    val name: String, val unit: String, val kcal: Int, val prot: Int,
    val carb: Int, val fat: Int, val cat: Int, val cost: Int
)

val CATS = listOf("Proteínas", "Carbos", "Grasas", "Verduras y frutas", "Bebidas")

val FOODS = listOf(
    // Proteínas y platos de origen animal / legumbres
    Food("Huevo", "1 unidad", 70, 6, 1, 5, 0, 1),
    Food("Huevo revuelto", "2 unidades con poco aceite", 180, 12, 1, 14, 0, 1),
    Food("Pollo muslo", "1 presa cocida", 210, 22, 0, 13, 0, 2),
    Food("Pechuga de pollo", "1 filete (una palma)", 165, 31, 0, 4, 0, 3),
    Food("Pechuga desmechada", "½ taza", 135, 26, 0, 3, 0, 3),
    Food("Pollo cadera sin piel", "1 porción cocida (150 g)", 250, 33, 0, 12, 0, 2),
    Food("Atún en lata", "1 lata pequeña", 110, 24, 0, 1, 0, 3),
    Food("Atún en agua", "1 lata escurrida", 100, 23, 0, 1, 0, 3),
    Food("Sardina en lata", "1 lata", 190, 22, 0, 11, 0, 2),
    Food("Sardina en salsa de tomate", "1 lata", 170, 20, 5, 9, 0, 2),
    Food("Carne de res asada", "1 porción (120 g)", 250, 32, 0, 13, 0, 3),
    Food("Carne de res guisada", "1 porción (120 g)", 270, 29, 3, 15, 0, 3),
    Food("Carne molida guisada", "½ taza", 230, 20, 3, 15, 0, 3),
    Food("Carne molida asada", "½ taza (100 g)", 250, 26, 0, 16, 0, 3),
    Food("Lomo de cerdo", "1 porción a la plancha (120 g)", 230, 32, 0, 10, 0, 3),
    Food("Chuleta de cerdo", "1 porción cocida", 300, 29, 0, 19, 0, 3),
    Food("Hígado de res", "1 filete (una palma)", 140, 20, 4, 4, 0, 1),
    Food("Pescado a la plancha", "1 filete mediano", 180, 24, 0, 8, 0, 3),
    Food("Pescado frito", "1 mojarra pequeña", 250, 22, 5, 15, 0, 2),
    Food("Frijoles", "1 taza cocidos", 230, 15, 40, 1, 0, 1),
    Food("Lentejas", "1 taza cocidas", 230, 18, 40, 1, 0, 1),
    Food("Garbanzos", "1 taza cocidos", 270, 14, 45, 4, 0, 1),
    Food("Soya texturizada", "½ taza hidratada", 80, 10, 6, 1, 0, 1),
    Food("Queso fresco", "1 rebanada gruesa", 100, 7, 1, 8, 0, 2),
    Food("Queso campesino", "1 porción (50 g)", 150, 10, 1, 12, 0, 2),
    Food("Yogur natural", "1 vaso (200 ml)", 130, 7, 12, 5, 0, 2),
    // Cereales, tubérculos y preparaciones comunes
    Food("Arroz", "½ taza cocido", 100, 2, 22, 0, 1, 1),
    Food("Arroz integral", "½ taza cocido", 110, 2, 23, 1, 1, 1),
    Food("Pasta", "½ taza cocida", 110, 4, 22, 1, 1, 1),
    Food("Papa", "1 mediana cocida", 160, 4, 37, 0, 1, 1),
    Food("Papa criolla", "1 taza cocida", 170, 4, 38, 0, 1, 1),
    Food("Yuca", "½ taza cocida", 165, 1, 39, 0, 1, 1),
    Food("Plátano", "1 unidad", 150, 1, 38, 0, 1, 1),
    Food("Tajadas de plátano maduro", "1 porción", 200, 2, 35, 8, 1, 1),
    Food("Patacón", "1 unidad mediana", 180, 2, 30, 6, 1, 1),
    Food("Tortilla de maíz", "1 unidad", 60, 2, 12, 1, 1, 1),
    Food("Arepa", "1 mediana", 170, 4, 30, 3, 1, 1),
    Food("Pan", "1 rebanada", 80, 3, 14, 1, 1, 1),
    Food("Avena", "1 taza cocida", 160, 6, 28, 3, 1, 1),
    Food("Avena en hojuelas", "½ taza seca", 150, 5, 27, 3, 1, 1),
    Food("Mazorca desgranada", "1 taza cocida", 130, 4, 28, 2, 1, 1),
    Food("Tamal", "1 unidad mediana", 450, 18, 50, 20, 1, 2),
    Food("Empanada de carne", "1 unidad mediana", 250, 8, 30, 11, 1, 1),
    Food("Pan de bono", "1 unidad", 180, 4, 24, 8, 1, 1),
    Food("Buñuelo", "1 unidad mediana", 220, 5, 25, 11, 1, 1),
    // Grasas y acompañamientos
    Food("Maní", "1 puñado", 170, 7, 5, 14, 2, 1),
    Food("Nueces", "1 puñado pequeño (30 g)", 180, 4, 4, 18, 2, 3),
    Food("Aceite", "1 cucharada", 120, 0, 0, 14, 2, 1),
    Food("Aguacate", "½ unidad", 160, 2, 9, 15, 2, 2),
    Food("Mantequilla", "1 cucharadita", 35, 0, 0, 4, 2, 1),
    Food("Mayonesa", "1 cucharada", 90, 0, 0, 10, 2, 1),
    // Verduras y frutas
    Food("Ensalada", "1 plato (repollo, tomate, zanahoria)", 35, 1, 7, 0, 3, 1),
    Food("Tomate", "1 unidad mediana", 22, 1, 5, 0, 3, 1),
    Food("Zanahoria", "1 unidad mediana", 25, 1, 6, 0, 3, 1),
    Food("Pepino", "1 taza", 16, 1, 4, 0, 3, 1),
    Food("Lechuga", "1 taza", 5, 0, 1, 0, 3, 1),
    Food("Repollo", "1 taza", 22, 1, 5, 0, 3, 1),
    Food("Espinaca", "1 taza", 7, 1, 1, 0, 3, 1),
    Food("Brócoli", "1 taza cocida", 55, 4, 11, 1, 3, 2),
    Food("Fruta", "1 unidad o taza (papaya, naranja, sandía)", 70, 1, 18, 0, 3, 1),
    Food("Banano", "1 unidad mediana", 105, 1, 27, 0, 3, 1),
    Food("Manzana", "1 unidad mediana", 95, 0, 25, 0, 3, 2),
    Food("Papaya", "1 taza", 55, 1, 14, 0, 3, 1),
    Food("Mango", "½ unidad", 70, 1, 18, 0, 3, 2),
    Food("Naranja", "1 unidad mediana", 60, 1, 15, 0, 3, 1),
    Food("Piña", "1 taza", 80, 1, 21, 0, 3, 2),
    Food("Guayaba", "1 unidad", 40, 1, 9, 0, 3, 1),
    Food("Sandía", "1 taza", 45, 1, 11, 0, 3, 1),
    // Bebidas
    Food("Agua", "1 vaso", 0, 0, 0, 0, 4, 1),
    Food("Café negro", "1 taza", 5, 0, 1, 0, 4, 1),
    Food("Té sin azúcar", "1 taza", 0, 0, 0, 0, 4, 1),
    Food("Leche", "1 vaso", 120, 8, 12, 5, 4, 2),
    Food("Avena líquida", "1 vaso (con leche)", 150, 6, 25, 3, 4, 1),
    Food("Chocolate con leche", "1 taza", 190, 8, 27, 6, 4, 2),
    Food("Aguapanela", "1 vaso", 110, 0, 28, 0, 4, 1),
    Food("Jugo natural sin azúcar", "1 vaso", 90, 1, 22, 0, 4, 2),
    Food("Jugo con azúcar", "1 vaso", 120, 0, 30, 0, 4, 1),
    Food("Tinto con azúcar", "1 taza", 20, 0, 5, 0, 4, 1),
    Food("Yogur bebible", "1 botella pequeña", 170, 7, 28, 3, 4, 2),
    Food("Kumis", "1 vaso", 180, 6, 26, 5, 4, 2),
    Food("Agua de coco", "1 vaso", 45, 0, 9, 0, 4, 2),
    Food("Gaseosa", "1 vaso (mejor evitarla)", 100, 0, 26, 0, 4, 1)
)

fun foodOf(n: String): Food = FOODS.first { it.name == n }
fun cost(n: Int) = "$".repeat(n)

data class Meal(val name: String, val items: List<Pair<String, Int>>)
data class Menu(val title: String, val meals: List<Meal>)
private fun meal(n: String, vararg i: Pair<String, Int>) = Meal(n, i.toList())

val MENUS_TRAIN = listOf(
    Menu("Huevo y arroz", listOf(
        meal("Desayuno", "Huevo" to 3, "Avena" to 1, "Plátano" to 1, "Café negro" to 1),
        meal("Almuerzo", "Arroz" to 3, "Lentejas" to 1, "Pollo muslo" to 1, "Ensalada" to 1, "Agua" to 1),
        meal("Antes de entrenar", "Pan" to 2, "Maní" to 1),
        meal("Cena", "Tortilla de maíz" to 3, "Atún en lata" to 1, "Ensalada" to 1, "Leche" to 1)
    )),
    Menu("Frijol y pescado", listOf(
        meal("Desayuno", "Arepa" to 2, "Huevo" to 2, "Queso fresco" to 1, "Leche" to 1),
        meal("Almuerzo", "Arroz" to 3, "Frijoles" to 1, "Pescado frito" to 1, "Ensalada" to 1),
        meal("Antes de entrenar", "Plátano" to 1, "Maní" to 1),
        meal("Cena", "Papa" to 2, "Huevo" to 3, "Ensalada" to 1)
    )),
    Menu("Carne y pasta", listOf(
        meal("Desayuno", "Avena líquida" to 1, "Pan" to 2, "Huevo" to 3),
        meal("Almuerzo", "Pasta" to 3, "Carne molida guisada" to 1, "Ensalada" to 1, "Fruta" to 1),
        meal("Antes de entrenar", "Pan" to 1, "Fruta" to 1),
        meal("Cena", "Arroz" to 2, "Garbanzos" to 1, "Sardina en lata" to 1, "Ensalada" to 1)
    ))
)

val MENUS_REST = listOf(
    Menu("Descanso ligero", listOf(
        meal("Desayuno", "Huevo" to 2, "Avena" to 1, "Café negro" to 1),
        meal("Almuerzo", "Lentejas" to 1, "Arroz" to 2, "Pollo muslo" to 1, "Ensalada" to 1),
        meal("Cena", "Ensalada" to 1, "Atún en lata" to 1, "Huevo" to 2)
    )),
    Menu("Descanso criollo", listOf(
        meal("Desayuno", "Huevo" to 2, "Tortilla de maíz" to 2, "Queso fresco" to 1),
        meal("Almuerzo", "Frijoles" to 1, "Yuca" to 2, "Hígado de res" to 1, "Ensalada" to 1),
        meal("Cena", "Soya texturizada" to 2, "Arroz" to 2, "Ensalada" to 1)
    ))
)

// Más combinaciones económicas para evitar que el menú se repita siempre.
val MENUS_TRAIN_EXTRA = listOf(
    Menu("Pollo, arroz y lentejas", listOf(
        meal("Desayuno", "Arepa" to 1, "Huevo" to 2, "Leche" to 1, "Banano" to 1),
        meal("Almuerzo", "Arroz" to 2, "Pollo cadera sin piel" to 1, "Lentejas" to 1, "Ensalada" to 1),
        meal("Merienda", "Yogur natural" to 1, "Avena en hojuelas" to 1),
        meal("Cena", "Papa criolla" to 1, "Atún en agua" to 1, "Tomate" to 1)
    )),
    Menu("Carne y papa", listOf(
        meal("Desayuno", "Avena líquida" to 1, "Huevo" to 2, "Pan" to 2),
        meal("Almuerzo", "Papa" to 1, "Carne de res guisada" to 1, "Arroz" to 1, "Repollo" to 1),
        meal("Merienda", "Papaya" to 1, "Maní" to 1),
        meal("Cena", "Frijoles" to 1, "Arroz integral" to 1, "Huevo" to 2)
    )),
    Menu("Cerdo y plátano", listOf(
        meal("Desayuno", "Arepa" to 1, "Queso campesino" to 1, "Huevo" to 2),
        meal("Almuerzo", "Lomo de cerdo" to 1, "Plátano" to 1, "Ensalada" to 1),
        meal("Merienda", "Banano" to 1, "Leche" to 1),
        meal("Cena", "Lentejas" to 1, "Arroz" to 2, "Tomate" to 1)
    )),
    Menu("Pescado y yuca", listOf(
        meal("Desayuno", "Pan" to 2, "Huevo" to 2, "Chocolate con leche" to 1),
        meal("Almuerzo", "Pescado a la plancha" to 1, "Yuca" to 1, "Ensalada" to 1),
        meal("Merienda", "Naranja" to 1, "Yogur natural" to 1),
        meal("Cena", "Arroz" to 2, "Sardina en salsa de tomate" to 1, "Pepino" to 1)
    ))
)

val MENUS_REST_EXTRA = listOf(
    Menu("Huevo, papa y fríjol", listOf(
        meal("Desayuno", "Huevo" to 2, "Arepa" to 1, "Café negro" to 1),
        meal("Almuerzo", "Frijoles" to 1, "Papa criolla" to 1, "Ensalada" to 1),
        meal("Cena", "Atún en agua" to 1, "Yuca" to 1, "Tomate" to 1)
    )),
    Menu("Pollo desmechado", listOf(
        meal("Desayuno", "Avena" to 1, "Banano" to 1, "Huevo" to 2),
        meal("Almuerzo", "Pechuga desmechada" to 1, "Arroz" to 2, "Brócoli" to 1),
        meal("Cena", "Lentejas" to 1, "Arepa" to 1, "Aguacate" to 1)
    )),
    Menu("Sardina y arroz", listOf(
        meal("Desayuno", "Pan" to 2, "Queso fresco" to 1, "Leche" to 1),
        meal("Almuerzo", "Sardina en salsa de tomate" to 1, "Arroz" to 2, "Ensalada" to 1),
        meal("Cena", "Frijoles" to 1, "Huevo" to 2, "Plátano" to 1)
    ))
)

val MENU_EMERG = Menu("Muy económico · básico", listOf(
    meal("Desayuno", "Plátano" to 1, "Huevo" to 2),
    meal("Almuerzo", "Arroz" to 3, "Frijoles" to 1),
    meal("Cena", "Papa" to 2, "Huevo" to 2)
))


val MENUS_ECONOMIC_EXTRA = listOf(
    Menu("Muy económico · lentejas y arepa", listOf(
        meal("Desayuno", "Arepa" to 1, "Huevo" to 2, "Café negro" to 1),
        meal("Almuerzo", "Lentejas" to 1, "Arroz" to 2, "Ensalada" to 1),
        meal("Cena", "Papa" to 1, "Huevo" to 2, "Tomate" to 1)
    )),
    Menu("Muy económico · fríjol y plátano", listOf(
        meal("Desayuno", "Avena" to 1, "Huevo" to 2, "Banano" to 1),
        meal("Almuerzo", "Frijoles" to 1, "Arroz" to 2, "Plátano" to 1),
        meal("Cena", "Tortilla de maíz" to 2, "Queso fresco" to 1, "Tomate" to 1)
    )),
    Menu("Muy económico · huevo y papa", listOf(
        meal("Desayuno", "Pan" to 2, "Huevo" to 2, "Leche" to 1),
        meal("Almuerzo", "Papa" to 2, "Lentejas" to 1, "Ensalada" to 1),
        meal("Cena", "Arroz" to 2, "Huevo" to 2, "Aguacate" to 1)
    ))
)
