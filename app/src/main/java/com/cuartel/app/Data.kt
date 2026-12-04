package com.cuartel.app

import android.content.Context
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

val BG = Color(0xFF1E1E1E)
val CARD = Color(0xFF2B2B2B)
val OLIVE = Color(0xFF556B2F)
val ORANGE = Color(0xFFFF8C00)

val LEVELS = listOf("Recluta", "Guerrero", "Comando")

class Store(ctx: Context) {
    private val sp = ctx.getSharedPreferences("cuartel", Context.MODE_PRIVATE)
    fun get(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun put(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun getSet(k: String): Set<String> = sp.getStringSet(k, emptySet())?.toSet() ?: emptySet()
    fun putSet(k: String, v: Set<String>) { sp.edit().putStringSet(k, v).apply() }
}

fun fmtDate(c: Calendar): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.time)
fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun todayRoutine(): String = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
    Calendar.MONDAY, Calendar.THURSDAY -> "A"
    Calendar.TUESDAY, Calendar.FRIDAY -> "B"
    Calendar.WEDNESDAY, Calendar.SATURDAY -> "C"
    else -> "A"
}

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

/** Orden: reps 8->12, series 3->4, tempo 3-1-1, menos descanso 90->60, subir de nivel. */
fun progress(p: Prog): Pair<Prog, String> = when {
    p.reps < 12 -> p.copy(reps = minOf(12, p.reps + 2)) to "más repeticiones"
    p.sets < 4 -> p.copy(sets = 4, reps = 8) to "ahora 4 series"
    p.tempo < 1 -> p.copy(tempo = 1) to "tempo 3-1-1 (baja 3 s, sube 1 s)"
    p.rest > 60 -> p.copy(rest = maxOf(60, p.rest - 15)) to "menos descanso"
    p.level < 2 -> Prog(level = p.level + 1) to "¡sube a nivel ${LEVELS[p.level + 1]}!"
    else -> p to "nivel máximo alcanzado"
}

// ---------- Ejercicios ----------
data class Ex(val name: String, val equip: String, val levels: List<String>, val how: String, val mistake: String)

private fun e(n: String, eq: String, a: String, b: String, c: String, how: String, err: String) =
    Ex(n, eq, listOf(a, b, c), how, err)

val EXS = listOf(
    e("Flexiones", "Tabla de flexiones", "Inclinadas, manos en la pared o la cama", "Flexiones normales en el suelo", "Pies elevados y tempo lento",
        "Cuerpo recto como una tabla. Baja hasta rozar el pecho con el suelo y sube.", "No dejes caer la cadera."),
    e("Fondos de tríceps", "Silla", "Pies en el suelo", "Pies sobre otra silla", "Una pierna levantada",
        "Manos en el borde de la silla, baja doblando los codos hacia atrás.", "No abras los codos ni te encojas de hombros."),
    e("Flexiones pike", "Pared", "Cadera alta, pies en el suelo", "Pies sobre la silla", "Pies en la pared (casi vertical)",
        "Forma una V invertida y baja la cabeza entre las manos.", "No apoyes la cabeza en el suelo."),
    e("Flexiones declinadas", "Silla", "Pies sobre la cama", "Pies sobre la silla", "Pies en la silla y bajada de 3 s",
        "Pies arriba, manos en el suelo al ancho de los hombros.", "No arquees la espalda baja."),
    e("Sentadilla búlgara", "Silla", "Sin peso", "Con una mancuerna", "Mancuerna pesada y bajada lenta",
        "Pie trasero sobre la silla; baja con el torso recto.", "No dejes que la rodilla se vaya hacia adentro."),
    e("Goblet squat", "Mancuernas", "Sin peso, brazos al frente", "Mancuerna al pecho", "Mancuerna pesada y pausa abajo",
        "Mancuerna al pecho, pies al ancho de hombros, baja profundo.", "No levantes los talones."),
    e("Peso muerto rumano", "Mancuernas", "Sin peso", "Dos mancuernas ligeras", "Dos mancuernas pesadas, bajada 3 s",
        "Rodillas semiflexionadas, lleva la cadera atrás y baja las mancuernas por las piernas.", "No encorves la espalda."),
    e("Step-ups", "Silla", "Silla baja, sin peso", "Con mancuerna", "Con mancuerna y sin impulso",
        "Sube a la silla con una pierna, baja controlado.", "No te impulses con la pierna de abajo."),
    e("Remo unilateral", "Mancuernas", "Mancuerna ligera o botella", "Mancuerna media", "Mancuerna pesada y pausa arriba",
        "Una mano en la silla, jala la mancuerna hacia la cadera.", "No encorves la espalda ni gires el torso."),
    e("Remo invertido", "Cama", "Rodillas flexionadas", "Piernas estiradas", "Pies elevados",
        "Acostado bajo el borde firme de la cama, jala el pecho hacia arriba.", "No dobles la cadera."),
    e("Curl de bíceps", "Mancuernas", "Botellas ligeras", "Mancuernas medias", "Mancuernas pesadas, bajada 3 s",
        "Codos pegados al cuerpo, sube y baja sin balancear.", "No uses impulso de la espalda."),
    e("Press militar", "Mancuernas", "Botellas ligeras", "Mancuernas medias", "Mancuernas pesadas, una a la vez",
        "De pie, empuja las mancuernas sobre la cabeza.", "No arquees la espalda baja.")
)

val ROUTINES: Map<String, Pair<String, List<String>>> = mapOf(
    "A" to ("Empuje" to listOf("Flexiones", "Fondos de tríceps", "Flexiones pike", "Flexiones declinadas")),
    "B" to ("Piernas" to listOf("Sentadilla búlgara", "Goblet squat", "Peso muerto rumano", "Step-ups")),
    "C" to ("Tirón" to listOf("Remo unilateral", "Remo invertido", "Curl de bíceps", "Press militar"))
)

val TIPS = listOf(
    "Respira profundo: inhala 2 s, exhala 2 s.",
    "¡No aflojes, guerrillero!",
    "Controla la bajada: ahí se construye el músculo.",
    "Aprieta el abdomen en cada repetición.",
    "Hidrátate un poco durante el descanso.",
    "La constancia le gana al talento."
)

// ---------- Nutrición ----------
val SHOP = listOf(
    "Huevos (2 docenas)", "Arroz (1 kg)", "Lentejas o frijoles (1 kg)", "Plátano (2 kg)",
    "Pollo: muslo o cadera (1 kg)", "Avena", "Maní natural", "Atún en lata (en agua)",
    "Tortillas o arepas", "Repollo y zanahoria", "Cebolla y tomate", "Papa", "Pan", "Fruta de temporada"
)

val MENUS: List<Triple<String, String, List<Pair<String, String>>>> = listOf(
    Triple("Día de entrenamiento", "Alta energía y recuperación", listOf(
        "Desayuno" to "Avena con agua o leche, 3 huevos revueltos con cebolla y tomate, 1 plátano maduro. (O arepas con queso fresco y huevo perico.)",
        "Snack medio día" to "Un puñado de maní, o una fruta de temporada.",
        "Almuerzo" to "Puño y medio de arroz, 1 taza de lentejas o frijoles, 1 presa de pollo (muslo), ensalada de repollo con zanahoria.",
        "Pre-entreno (45 min antes)" to "1 rebanada de pan con miel o mermelada.",
        "Cena" to "Tortillas o yuca/papa cocida con atún, tomate y cebolla. O 4 huevos cocidos."
    )),
    Triple("Día de descanso", "Menos carbohidratos, misma proteína", listOf(
        "Desayuno" to "2 huevos cocidos + 1 taza de avena con canela, sin azúcar.",
        "Almuerzo" to "Sopa de verduras con pollo, o sopa de lentejas con plátano.",
        "Cena" to "Ensalada grande de lechuga, tomate y pepino con huevo duro o atún."
    )),
    Triple("Subsistencia de emergencia", "Me quedé sin presupuesto (menos de 2 USD)", listOf(
        "Desayuno" to "Plátano + huevo.",
        "Almuerzo" to "Arroz + frijoles.",
        "Cena" to "Papa + huevo. No es lo ideal, pero cumple lo básico. Mañana vuelve a la carga."
    ))
)

val SWAPS = listOf(
    "150 g de pechuga → 3 huevos enteros + 1 lata pequeña de atún. Misma proteína, menor costo.",
    "Pechuga → muslo o cadera: más barato y con más grasa buena.",
    "Carne → lentejas o frijoles con arroz: proteína barata y completa.",
    "Arroz → papa, yuca o plátano cocido.",
    "Leche → agua + 1 huevo extra.",
    "Mancuernas → botellas con arena en una bolsa bien amarrada."
)
