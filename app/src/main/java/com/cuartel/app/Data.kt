package com.cuartel.app

import android.content.Context
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import com.cuartel.app.domain.ActivityBand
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
    private val sp = ctx.getSharedPreferences("cuartel", Context.MODE_PRIVATE)
    fun get(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun put(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun getSet(k: String): Set<String> = sp.getStringSet(k, emptySet())?.toSet() ?: emptySet()
    fun putSet(k: String, v: Set<String>) { sp.edit().putStringSet(k, v).apply() }
    fun appendLine(k: String, line: String, maxLines: Int = 1500) {
        val existing = sp.getString(k, "") ?: ""
        val rows = (existing.lineSequence().filter { it.isNotBlank() } + sequenceOf(line)).toList().takeLast(maxLines)
        sp.edit().putString(k, rows.joinToString("\n")).apply()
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
    val raw = if (v.isEmpty()) Prog(level = lvl) else Prog.dec(v)
    return raw.copy(
        reps = raw.reps.coerceIn(4, 30), sets = raw.sets.coerceIn(1, 5),
        rest = raw.rest.coerceIn(30, 300), tempo = raw.tempo.coerceIn(0, 1), level = raw.level.coerceIn(0, 2)
    )
}


// ---------- Ejercicios ----------
data class Ex(val name: String, val equip: String, val levels: List<String>, val steps: List<String>, val mistake: String)

private fun e(n: String, eq: String, a: String, b: String, c: String, err: String, vararg s: String) =
    Ex(n, eq, listOf(a, b, c), s.toList(), err)

val EXS = listOf(
    e("Flexiones", "Tabla de flexiones", "Inclinadas: manos en la pared o la cama", "Normales en el suelo", "Pies elevados y bajada lenta",
        "No dejes caer la cadera.",
        "Manos al ancho de los hombros, cuerpo recto como una tabla.",
        "Baja doblando los codos hasta casi tocar el suelo con el pecho.",
        "Empuja el suelo y sube sin arquear la espalda."),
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
    Food("Huevo", "1 unidad", 70, 6, 1, 5, 0, 1),
    Food("Pollo muslo", "1 presa cocida", 210, 22, 0, 13, 0, 2),
    Food("Pechuga de pollo", "1 filete (una palma)", 165, 31, 0, 4, 0, 3),
    Food("Atún en lata", "1 lata pequeña", 110, 24, 0, 1, 0, 3),
    Food("Sardina en lata", "1 lata", 190, 22, 0, 11, 0, 2),
    Food("Carne molida guisada", "½ taza", 230, 20, 3, 15, 0, 3),
    Food("Hígado de res", "1 filete (una palma)", 140, 20, 4, 4, 0, 1),
    Food("Pescado frito", "1 mojarra pequeña", 250, 22, 5, 15, 0, 2),
    Food("Frijoles", "1 taza cocidos", 230, 15, 40, 1, 0, 1),
    Food("Lentejas", "1 taza cocidas", 230, 18, 40, 1, 0, 1),
    Food("Garbanzos", "1 taza cocidos", 270, 14, 45, 4, 0, 1),
    Food("Queso fresco", "1 rebanada gruesa", 100, 7, 1, 8, 0, 2),
    Food("Soya texturizada", "½ taza hidratada", 80, 10, 6, 1, 0, 1),
    Food("Arroz", "½ taza cocido", 100, 2, 22, 0, 1, 1),
    Food("Pasta", "½ taza cocida", 110, 4, 22, 1, 1, 1),
    Food("Papa", "1 mediana cocida", 160, 4, 37, 0, 1, 1),
    Food("Yuca", "½ taza cocida", 165, 1, 39, 0, 1, 1),
    Food("Plátano", "1 unidad", 150, 1, 38, 0, 1, 1),
    Food("Tortilla de maíz", "1 unidad", 60, 2, 12, 1, 1, 1),
    Food("Arepa", "1 mediana", 170, 4, 30, 3, 1, 1),
    Food("Pan", "1 rebanada", 80, 3, 14, 1, 1, 1),
    Food("Avena", "1 taza cocida", 160, 6, 28, 3, 1, 1),
    Food("Maní", "1 puñado", 170, 7, 5, 14, 2, 1),
    Food("Aceite", "1 cucharada", 120, 0, 0, 14, 2, 1),
    Food("Aguacate", "½ unidad", 160, 2, 9, 15, 2, 2),
    Food("Ensalada", "1 plato (repollo, tomate, zanahoria)", 35, 1, 7, 0, 3, 1),
    Food("Fruta", "1 unidad o taza (papaya, naranja, sandía)", 70, 1, 18, 0, 3, 1),
    Food("Agua", "1 vaso", 0, 0, 0, 0, 4, 1),
    Food("Café negro", "1 taza", 5, 0, 1, 0, 4, 1),
    Food("Leche", "1 vaso", 120, 8, 12, 5, 4, 2),
    Food("Avena líquida", "1 vaso (con leche)", 150, 6, 25, 3, 4, 1),
    Food("Aguapanela", "1 vaso", 110, 0, 28, 0, 4, 1),
    Food("Jugo con azúcar", "1 vaso", 120, 0, 30, 0, 4, 1),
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

val MENU_EMERG = Menu("Sin presupuesto (menos de 2 USD)", listOf(
    meal("Desayuno", "Plátano" to 1, "Huevo" to 2),
    meal("Almuerzo", "Arroz" to 3, "Frijoles" to 1),
    meal("Cena", "Papa" to 2, "Huevo" to 2)
))
