package com.cuartel.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.cuartel.app.domain.AssessmentEngine
import com.cuartel.app.domain.MovementAssessment
import com.cuartel.app.domain.MovementPattern
import com.cuartel.app.domain.Quality
import com.cuartel.app.domain.StopReason
import com.cuartel.app.domain.SessionEngine
import com.cuartel.app.domain.SessionDecision
import com.cuartel.app.domain.SetPerformance
import com.cuartel.app.domain.SetQuality
import com.cuartel.app.domain.AnalyticsEngine
import com.cuartel.app.domain.ExerciseSetEvent
import com.cuartel.app.domain.SessionLifecycleEvent
import com.cuartel.app.domain.SessionStatus
import com.cuartel.app.domain.TechniqueStatus
import com.cuartel.app.domain.TrainingSessionRecord
import com.cuartel.app.domain.TrainingSetRecord
import com.cuartel.app.domain.ExercisePlanState
import com.cuartel.app.domain.RecoveryStatus
import com.cuartel.app.domain.TrainingProgressionEngine
import com.cuartel.app.domain.ProgressionAction
import com.cuartel.app.domain.TrainingCalendarEngine
import com.cuartel.app.domain.GuidedTempoEngine
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.text.SimpleDateFormat
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ORANGE, onPrimary = Color.Black, secondary = OLIVE,
                    background = BG, surface = BG, onSurface = Color(0xFFEEEEEE),
                    onBackground = Color(0xFFEEEEEE)
                )
            ) { Surface(Modifier.fillMaxSize(), color = BG) { App() } }
        }
    }
}

// ---------- Piezas reutilizables ----------
@Composable
fun Title(t: String) = Text(
    t, fontSize = 22.sp, fontWeight = FontWeight.Black, color = ORANGE,
    letterSpacing = 0.5.sp,
    modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)
)

@Composable
fun Box2(content: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, OLIVE.copy(alpha = 0.48f)),
        colors = CardDefaults.cardColors(containerColor = CARD),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), content = content
)

@Composable
fun Opt(label: String, sel: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (sel) Button(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(label) }
    else OutlinedButton(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(label) }
}

@Composable
fun Field(label: String, value: String, number: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
fun Bar(label: String, value: Int, target: Int, unit: String) {
    Text("$label: $value / $target $unit", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
    val targetProgress = if (target > 0) (value.toFloat() / target).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(targetValue = targetProgress, animationSpec = tween(550), label = "progress-$label")
    LinearProgressIndicator(
        progress = animatedProgress,
        modifier = Modifier.fillMaxWidth().height(10.dp).padding(top = 3.dp),
        color = if (value > target * 1.1) Color(0xFFD9534F) else ORANGE, trackColor = TRACK
    )
}

// ---------- Flujo principal ----------
@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var stage by remember { mutableStateOf(store.get("stage", "intro")) }
    fun go(s: String) { stage = s; store.put("stage", s) }
    when (stage) {
        "intro" -> Intro { go("ficha") }
        "ficha" -> Ficha(store) { go(if (store.get("onboarded") == "1") "done" else "pruebas") }
        "pruebas" -> Pruebas(store) { go("resultado") }
        "resultado" -> Resultado(store) {
            if (store.get("onboarded") != "1") {
                store.put("initial_adaptation_pending", "1")
                store.put("initial_adaptation_created", today())
                store.put("onboarded", "1")
            }
            go("done")
        }
        else -> Main(store) { go(it) }
    }
}

/** Diferencia entre fechas locales yyyy-MM-dd; null cuando alguna fecha no es válida. */
fun daysBetweenDateStrings(fromDate: String, toDate: String): Int? {
    if (fromDate.isBlank() || toDate.isBlank()) return null
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val from = runCatching { format.parse(fromDate) }.getOrNull() ?: return null
    val to = runCatching { format.parse(toDate) }.getOrNull() ?: return null
    return ((to.time - from.time) / 86_400_000L).toInt()
}

fun nextRoutineAfter(currentRoutine: String, daysPerWeek: Int): String = when (daysPerWeek.coerceIn(2, 3)) {
    2 -> "D"
    else -> when (currentRoutine) {
        "A" -> "B"
        "B" -> "C"
        "C" -> "A"
        else -> "A"
    }
}

@Composable
fun Intro(onDone: () -> Unit) {
    var i by remember { mutableIntStateOf(0) }
    val slides = listOf(
        Triple("🪖", "BIENVENIDO AL CUARTEL", "No necesitas gimnasio, ni suplementos, ni mucha plata. Necesitas una silla, una pared, algo pesado y ganas."),
        Triple("🎯", "TU MISIÓN", "Entrenar en casa con lo que tengas y comer bien con lo que hay en el mercado. Todo funciona sin internet."),
        Triple("📋", "PRIMERO, TE EVALUAMOS", "Harás cinco pruebas guiadas, una por patrón de movimiento. No recibirás una etiqueta global: estableceremos un punto de partida para cada movimiento y ajustaremos el entrenamiento con tus sesiones reales.")
    )
    val (em, t, d) = slides[i]
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(em, fontSize = 80.sp)
        Spacer(Modifier.height(16.dp))
        Text(t, fontSize = 28.sp, fontWeight = FontWeight.Black, color = ORANGE, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Text(d, fontSize = 18.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Row {
            slides.indices.forEach {
                Box(Modifier.padding(4.dp).size(10.dp).background(if (it == i) ORANGE else Color.DarkGray, CircleShape))
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { if (i < slides.size - 1) i++ else onDone() },
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text(if (i < slides.size - 1) "SIGUIENTE" else "COMENZAR", fontWeight = FontWeight.Black) }
    }
}

@Composable
fun Ficha(store: Store, onDone: () -> Unit) {
    var alias by remember { mutableStateOf(store.get("alias")) }
    var age by remember { mutableStateOf(store.get("age")) }
    var w by remember { mutableStateOf(store.get("w")) }
    var h by remember { mutableStateOf(store.get("h")) }
    var male by remember { mutableStateOf(store.get("male", "1") == "1") }
    var goal by remember { mutableIntStateOf(store.get("goal", "2").toIntOrNull()?.coerceIn(0, 2) ?: 2) }
    var activity by remember { mutableIntStateOf(store.get("activity", "0").toIntOrNull()?.coerceIn(0, 2) ?: 0) }
    var daysPerWeek by remember { mutableIntStateOf(store.get("days_per_week", "2").toIntOrNull()?.coerceIn(2, 3) ?: 2) }
    val ageValue = age.toIntOrNull()
    val weightValue = w.toDoubleOrNull()
    val heightValue = h.toDoubleOrNull()
    val ok = alias.isNotBlank() && ageValue != null && ageValue in 18..100 &&
        weightValue != null && weightValue in 30.0..300.0 && heightValue != null && heightValue in 120.0..230.0
    Page {
        Title("FICHA DE RECLUTAMIENTO")
        Text("Con esto calculamos tus metas de comida.", color = Color.Gray)
        Field("¿Cómo te llamamos?", alias, false) { alias = it }
        Field("Edad", age) { age = it.filter { c -> c.isDigit() } }
        Field("Peso (kg)", w) { w = it.filter { c -> c.isDigit() || c == '.' } }
        Field("Altura (cm)", h) { h = it.filter { c -> c.isDigit() || c == '.' } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            Opt("Hombre", male, Modifier.weight(1f)) { male = true }
            Opt("Mujer", !male, Modifier.weight(1f)) { male = false }
        }
        Text("¿Cuál es tu objetivo?", fontWeight = FontWeight.Bold)
        GOAL_HELP.forEachIndexed { i, l -> Opt(l, goal == i, Modifier.fillMaxWidth()) { goal = i } }
        Title("ACTIVIDAD FUERA DEL ENTRENAMIENTO")
        Text("No confundimos tu nivel de fuerza con cuánto te mueves durante el día.", color = Color.Gray)
        Opt("Baja · muchas horas sentado", activity == 0, Modifier.fillMaxWidth()) { activity = 0 }
        Opt("Ligera · caminatas y movimiento habitual", activity == 1, Modifier.fillMaxWidth()) { activity = 1 }
        Opt("Moderada · trabajo activo o caminatas frecuentes", activity == 2, Modifier.fillMaxWidth()) { activity = 2 }
        Title("DÍAS DISPONIBLES PARA ENTRENAR")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Opt("2 días", daysPerWeek == 2, Modifier.weight(1f)) { daysPerWeek = 2 }
            Opt("3 días", daysPerWeek == 3, Modifier.weight(1f)) { daysPerWeek = 3 }
        }
        Text("Empezaremos con esta frecuencia y la ajustaremos según recuperación y sesiones reales.", color = Color.Gray)
        if (!ok && (age.isNotBlank() || w.isNotBlank() || h.isNotBlank())) {
            Text("Usa edad de 18–100 años, peso de 30–300 kg y altura de 120–230 cm para esta estimación general.", color = ORANGE)
        }
        Spacer(Modifier.height(16.dp))
        Button(
            enabled = ok, modifier = Modifier.fillMaxWidth().height(56.dp),
            onClick = {
                store.put("alias", alias.trim()); store.put("age", age); store.put("w", w); store.put("h", h)
                store.put("male", if (male) "1" else "0"); store.put("goal", goal.toString())
                store.put("activity", activity.toString()); store.put("days_per_week", daysPerWeek.toString())
                onDone()
            }
        ) { Text("CONTINUAR", fontWeight = FontWeight.Black) }
    }
}

private data class AssessmentStep(
    val title: String,
    val pattern: MovementPattern,
    val animation: String?,
    val instructions: List<String>,
    val error: String,
    val isTimed: Boolean = false
)

private val ASSESSMENT_STEPS = listOf(
    AssessmentStep("EMPUJE", MovementPattern.HORIZONTAL_PUSH, "Flexiones", listOf(
        "Usa una variante que puedas controlar: pared, apoyo alto o suelo.",
        "Manos algo más abiertas que los hombros; cabeza, tronco y cadera alineados.",
        "Baja en unos 2 segundos y empuja sin perder la línea corporal.",
        "Haz hasta 12 repeticiones limpias. Detente dejando 2–3 repeticiones posibles; no llegues al fallo."
    ), "No hundas la cadera ni acortes el recorrido para sumar repeticiones."),
    AssessmentStep("SENTADILLA", MovementPattern.SQUAT, "Goblet squat", listOf(
        "Pies aproximadamente al ancho de hombros y apoyo completo del pie.",
        "Lleva la cadera abajo y atrás hasta el rango que controles sin dolor.",
        "Rodillas acompañan la dirección de los pies; sube sin rebotar.",
        "Haz hasta 12 repeticiones limpias y deja 2–3 en reserva; no llegues al fallo."
    ), "No colapses las rodillas hacia dentro ni fuerces profundidad."),
    AssessmentStep("ESTABILIDAD DEL TRONCO", MovementPattern.TRUNK_STABILITY, "Plancha", listOf(
        "Apoya antebrazos y puntas de los pies; separa los codos al ancho de hombros.",
        "Aprieta suavemente abdomen y glúteos; mantén cabeza, espalda y cadera alineadas.",
        "Inicia el cronómetro y mantén solo mientras conserves la postura.",
        "Límite de prueba: 30 segundos. No es una competición de aguante."
    ), "Detente si cae la cadera, se arquea la espalda o aparece dolor.", isTimed = true),
    AssessmentStep("BISAGRA DE CADERA", MovementPattern.HIP_HINGE, "Peso muerto rumano", listOf(
        "Practica primero sin peso, con manos sobre los muslos.",
        "Flexiona ligeramente las rodillas y lleva la cadera hacia atrás.",
        "Mantén la espalda neutra; vuelve llevando la cadera al frente.",
        "Haz hasta 12 repeticiones lentas y cómodas; no llegues al fallo."
    ), "No redondees la espalda ni busques bajar más allá de tu movilidad."),
    AssessmentStep("TRACCIÓN", MovementPattern.HORIZONTAL_PULL, "Remo unilateral", listOf(
        "Usa una botella o mochila ligera y apoya la mano libre en una silla firme.",
        "Inclina el torso desde la cadera y mantén la espalda estable.",
        "Lleva el codo hacia la cadera; baja el peso con control.",
        "Haz hasta 12 por lado y registra el número del lado más débil; no llegues al fallo."
    ), "No gires el torso ni tires con impulso. Si no tienes carga segura, omite esta prueba."),
)

private fun assessmentVariations(pattern: MovementPattern): List<Pair<String, String>> = when (pattern) {
    MovementPattern.HORIZONTAL_PUSH -> listOf("pared" to "Pared", "inclinada" to "Apoyo alto", "suelo" to "Suelo", "declinada" to "Pies elevados")
    MovementPattern.SQUAT -> listOf("asistida" to "Asistida", "libre" to "Libre", "pausa" to "Con pausa", "cargada" to "Con carga")
    MovementPattern.HIP_HINGE -> listOf("bisagra_pared" to "A pared", "bisagra_libre" to "Sin peso", "rumano_ligero" to "Carga ligera", "rumano_cargado" to "Carga moderada")
    MovementPattern.HORIZONTAL_PULL -> listOf("remo_sin_carga" to "Sin carga", "remo_botella" to "Botella", "remo_mochila" to "Mochila", "remo_mancuerna" to "Mancuerna")
    MovementPattern.TRUNK_STABILITY -> listOf("plancha_inclinada" to "Inclinada", "plancha_rodillas" to "Rodillas", "plancha_estandar" to "Estándar", "plancha_larga" to "Palanca larga")
    else -> listOf("base" to "Base", "medio" to "Media", "alto" to "Alta", "avanzado" to "Avanzada")
}

@Composable
fun Pruebas(store: Store, onDone: () -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    var selectedVariation by remember(index) {
        val currentStep = ASSESSMENT_STEPS[index]
        val catalog = assessmentVariations(currentStep.pattern).map { it.first }
        val saved = store.get("assessment_${currentStep.pattern.name}").split("|")
        val priorDecision = saved.getOrNull(0)
        val priorTested = saved.getOrNull(1)
        val isCurrentSchema = saved.size >= 10
        val priorRecommended = if (isCurrentSchema) saved.getOrNull(2) else saved.getOrNull(1)
        val requiresReview = if (isCurrentSchema) saved.getOrNull(8) == "true" else saved.getOrNull(3) == "true"
        val candidate = if (!requiresReview && priorDecision != null && priorDecision != "REVIEW") priorRecommended
            else if (requiresReview) null else priorTested
        mutableIntStateOf(catalog.indexOf(candidate).takeIf { it >= 0 } ?: 0)
    }
    var reps by remember { mutableStateOf("") }
    var quality by remember { mutableIntStateOf(-1) }
    var painReported by remember { mutableStateOf(false) }
    var symptom by remember { mutableStateOf<StopReason?>(null) }
    var rir by remember { mutableIntStateOf(-1) }
    var timerRunning by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(0) }
    var completedSeconds by remember { mutableIntStateOf(0) }
    val step = ASSESSMENT_STEPS[index]

    LaunchedEffect(timerRunning) {
        while (timerRunning && seconds < 30) {
            delay(1000)
            seconds++
            if (seconds >= 30) timerRunning = false
        }
    }

    fun saveCurrent() {
        val count = if (step.isTimed) completedSeconds.coerceAtLeast(seconds) else (reps.toIntOrNull() ?: 0)
        val q = when (quality) { 0 -> Quality.CLEAN; 1 -> Quality.COMPENSATION; else -> Quality.INVALID }
        val rirValue = if (step.isTimed || rir < 0) null else rir
        val stop = when {
            painReported -> StopReason.PAIN
            symptom != null -> symptom!!
            quality == 2 -> StopReason.FORM_BREAKDOWN
            else -> StopReason.TARGET_REACHED
        }
        val variations = assessmentVariations(step.pattern).map { it.first }
        val testedVariation = variations[selectedVariation.coerceIn(variations.indices)]
        val result = AssessmentEngine.evaluate(
            MovementAssessment(
                step.pattern, testedVariation, selectedVariation, count,
                if (step.isTimed) com.cuartel.app.domain.AssessmentMetric.SECONDS else com.cuartel.app.domain.AssessmentMetric.REPETITIONS,
                q, rirValue, stop, painReported, System.currentTimeMillis()
            ),
            variations, if (step.isTimed) listOf(10, 20, 30) else listOf(5, 8, 12)
        )
        // v2 schema: decision|tested|recommended|score|metric|quality|rir|stop|requiresReview|date
        val record = listOf(
            result.decision.name, testedVariation, result.recommendedVariationId, count.toString(),
            if (step.isTimed) "SECONDS" else "REPETITIONS", q.name, rirValue?.toString() ?: "", stop.name,
            result.requiresReview.toString(), today()
        ).joinToString("|")
        store.put("assessment_${step.pattern.name}", record)
        store.put("assessment_date", today())
    }

    Page {
        Text("EVALUACIÓN POR MOVIMIENTO · ${index + 1}/${ASSESSMENT_STEPS.size}", color = Color.Gray)
        LinearProgressIndicator(
            progress = (index + 1).toFloat() / ASSESSMENT_STEPS.size,
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), color = ORANGE, trackColor = TRACK
        )
        Title(step.title)
        Text("Una prueba a la vez. Calidad primero; no buscamos récords.", color = Color.Gray)
        Text("VARIANTE QUE VAS A EVALUAR", color = ORANGE, fontWeight = FontWeight.Black)
        val previousRecord = store.get("assessment_${step.pattern.name}").split("|")
        val previousReview = if (previousRecord.size >= 10) previousRecord.getOrNull(8) == "true" else previousRecord.getOrNull(3) == "true"
        if (previousReview) Text("ATENCIÓN: la evaluación anterior pidió revisión por dolor o síntomas. No repitas esta prueba hasta aclarar esa situación.", color = ORANGE, fontWeight = FontWeight.Bold)
        else Text("La recomendación anterior se propone como punto de partida. Puedes cambiarla si no tienes el equipo o no te sientes seguro.", color = Color.Gray)
        val options = assessmentVariations(step.pattern)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { i, option -> Opt(option.second, selectedVariation == i) { selectedVariation = i } }
        }
        Box2 {
            if (step.animation != null) ExAnim(step.animation, modifier = Modifier.fillMaxWidth())
            else {
                Text("POSICIÓN DE PLANCHA", color = ORANGE, fontWeight = FontWeight.Black)
                Text("Cabeza ─ hombros ─ cadera ─ talones en una línea. Codos debajo de hombros.")
            }
            step.instructions.forEachIndexed { i, line ->
                Text("${i + 1}. $line", modifier = Modifier.padding(top = 5.dp))
            }
            Text("⚠ ${step.error}", color = ORANGE, modifier = Modifier.padding(top = 8.dp))
        }
        if (step.isTimed) {
            Box2 {
                Text("CRONÓMETRO INTEGRADO", color = ORANGE, fontWeight = FontWeight.Black)
                Text("$seconds / 30 s", fontSize = 34.sp, fontWeight = FontWeight.Black)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { if (timerRunning) { timerRunning = false; completedSeconds = seconds } else { seconds = 0; completedSeconds = 0; timerRunning = true } }, enabled = !timerRunning && seconds < 30) {
                        Text("INICIAR")
                    }
                    OutlinedButton(onClick = { timerRunning = false; completedSeconds = seconds }) { Text("DETENER") }
                    OutlinedButton(onClick = { timerRunning = false; seconds = 0; completedSeconds = 0 }) { Text("REINICIAR") }
                }
                if (completedSeconds > 0 || seconds == 30) Text("Tiempo registrado: ${completedSeconds.coerceAtLeast(seconds)} s")
            }
        } else {
            Field("Repeticiones limpias (0–12)", reps) { reps = it.filter(Char::isDigit).take(2).let { v -> if ((v.toIntOrNull() ?: 0) > 12) "12" else v } }
            Text("¿Cuántas repeticiones más crees que podías hacer?", fontWeight = FontWeight.Bold)
            Text("Si no puedes estimarlo, déjalo sin seleccionar.", color = Color.Gray)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 2, 3).forEach { n -> Opt(if (n == 3) "3+" else "$n", rir == n) { rir = n } }
            }
        }
        Text("CONTROL DE SEGURIDAD", color = ORANGE, fontWeight = FontWeight.Black)
        Text("¿Cómo se mantuvo la técnica?", fontWeight = FontWeight.Bold)
        Text("Si no estás seguro, no marques técnica limpia por defecto.", color = Color.Gray)
        Opt("Limpia y controlada", quality == 0, Modifier.fillMaxWidth()) { quality = 0 }
        Opt("Hubo compensaciones", quality == 1, Modifier.fillMaxWidth()) { quality = 1 }
        Opt("Perdí la postura", quality == 2, Modifier.fillMaxWidth()) { quality = 2 }
        Opt("Sentí dolor", painReported, Modifier.fillMaxWidth()) { painReported = !painReported; if (painReported) symptom = null }
        Text("¿Apareció algún síntoma inusual?", fontWeight = FontWeight.Bold)
        Opt("No", symptom == null, Modifier.fillMaxWidth()) { symptom = null }
        Opt("Mareo", symptom == StopReason.DIZZINESS, Modifier.fillMaxWidth()) { symptom = StopReason.DIZZINESS; painReported = false }
        Opt("Falta de aire inusual", symptom == StopReason.BREATHLESSNESS, Modifier.fillMaxWidth()) { symptom = StopReason.BREATHLESSNESS; painReported = false }
        Opt("Detuve la prueba por decisión propia", symptom == StopReason.USER_STOP, Modifier.fillMaxWidth()) { symptom = StopReason.USER_STOP; painReported = false }
        if (step.pattern == MovementPattern.HORIZONTAL_PULL) {
            Opt("No tengo equipo seguro; omitir esta prueba", symptom == StopReason.NOT_AVAILABLE, Modifier.fillMaxWidth()) { symptom = StopReason.NOT_AVAILABLE; painReported = false }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                saveCurrent()
                if (painReported || symptom == StopReason.DIZZINESS || symptom == StopReason.BREATHLESSNESS || index == ASSESSMENT_STEPS.lastIndex) {
                    store.put("level", "0") // frecuencia inicial conservadora; dificultad se ajustará por patrón en M2/M3
                    onDone()
                } else {
                    index++; selectedVariation = 0; reps = ""; quality = -1; painReported = false; symptom = null; rir = -1
                    timerRunning = false; seconds = 0; completedSeconds = 0
                }
            },
            enabled = painReported || symptom == StopReason.DIZZINESS || symptom == StopReason.BREATHLESSNESS || symptom == StopReason.USER_STOP || symptom == StopReason.NOT_AVAILABLE ||
                (if (step.isTimed) completedSeconds > 0 || seconds == 30 else reps.toIntOrNull() != null),
            modifier = Modifier.fillMaxWidth().height(58.dp)
        ) { Text(if (painReported || symptom == StopReason.DIZZINESS || symptom == StopReason.BREATHLESSNESS || index == ASSESSMENT_STEPS.lastIndex) "FINALIZAR EVALUACIÓN" else "GUARDAR Y CONTINUAR", fontWeight = FontWeight.Black) }
        Text("Si aparece dolor, mareo o falta de aire inusual, detén la prueba. Si solo decides parar, registraremos la prueba como incompleta sin penalizarte.", color = Color.Gray)
    }
}

@Composable
fun Resultado(store: Store, onDone: () -> Unit) {
    val patternLabels = listOf(
        MovementPattern.HORIZONTAL_PUSH to "Empuje",
        MovementPattern.SQUAT to "Sentadilla",
        MovementPattern.TRUNK_STABILITY to "Estabilidad del tronco",
        MovementPattern.HIP_HINGE to "Bisagra de cadera",
        MovementPattern.HORIZONTAL_PULL to "Tracción"
    )
    val assessmentSummaries = patternLabels.map { (pattern, label) ->
        val parts = store.get("assessment_${pattern.name}").split("|")
        val decision = when (parts.getOrNull(0)) {
            "REGRESS" -> "Reducir dificultad"
            "HOLD" -> "Mantener punto de partida"
            "PROGRESS" -> "Probar un escalón superior en sesión"
            "REVIEW" -> "Revisión antes de progresar"
            "NOT_ASSESSED" -> "Sin evaluar"
            else -> "Pendiente"
        }
        val currentSchema = parts.size >= 10
        val tested = if (currentSchema) parts.getOrNull(1)?.replace('_', ' ') else "registro anterior"
        val recommended = (if (currentSchema) parts.getOrNull(2) else parts.getOrNull(1))
            ?.takeIf { it.isNotBlank() }?.replace('_', ' ') ?: "sin recomendación"
        val score = if (currentSchema) parts.getOrNull(3) ?: "—" else "—"
        val metric = if (currentSchema && parts.getOrNull(4) == "SECONDS") "s" else "reps"
        val review = if (currentSchema) parts.getOrNull(8) == "true" else parts.getOrNull(3) == "true"
        val detail = when {
            parts.getOrNull(0) == "NOT_ASSESSED" -> "No se asigna dificultad; completar cuando haya equipo seguro"
            review -> "No progresar; revisar seguridad"
            else -> "Siguiente referencia: $recommended"
        }
        if (currentSchema) "$label: $decision · $score $metric · evaluada: $tested. $detail"
        else "$label: $decision · $detail (formato anterior; repetir para completar datos)"
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("PUNTO DE PARTIDA", color = Color.Gray)
        Text("BASE OPERATIVA", fontSize = 34.sp, fontWeight = FontWeight.Black, color = ORANGE)
        Spacer(Modifier.height(12.dp))
        Text("La evaluación registra capacidades por movimiento, no una categoría global. Estas recomendaciones orientan la siguiente sesión; no sustituyen la comprobación de técnica y recuperación.", textAlign = TextAlign.Center, fontSize = 16.sp)
        Spacer(Modifier.height(16.dp))
        Box2 {
            Text("PLAN INICIAL", color = ORANGE, fontWeight = FontWeight.Black)
            Text("La ficha define 2 o 3 días disponibles. La frecuencia se mantiene independiente de los resultados de fuerza y se revisa con la recuperación.")
            Text("RESULTADOS POR PATRÓN", color = ORANGE, fontWeight = FontWeight.Black)
            assessmentSummaries.forEach { Text("• $it", modifier = Modifier.padding(vertical = 4.dp)) }
            Text("La dificultad de cada ejercicio se ajustará por separado con datos de sesiones reales. Una recomendación de evaluación no sube por sí sola toda la rutina.", color = Color.Gray)
            Text("Las metas de comida son estimaciones iniciales según actividad diaria y objetivo; se revisan con la evolución real.", color = Color.Gray)
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Text("ENTRAR AL CUARTEL", fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun Main(store: Store, go: (String) -> Unit) {
    val prof = remember { loadProfile(store) }
    // Migración de perfiles anteriores a R1.2 que ya terminaron la evaluación,
    // pero aún no tienen ninguna sesión registrada.
    val hasAnyTraining = store.get("training_history").isNotBlank() ||
        store.get("last_training_session_date").isNotBlank() || store.getSet("days").isNotEmpty()
    if (store.get("onboarded") == "1" && store.get("initial_adaptation_pending") != "1" &&
        store.get("initial_adaptation_completed").isBlank() && !hasAnyTraining) {
        store.put("initial_adaptation_pending", "1")
        store.put("initial_adaptation_created", today())
    }
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    val lastTrainingDate = store.get("last_training_session_date")
    val daysSinceLastTraining = daysBetweenDateStrings(lastTrainingDate, today())
    val recoveryWindowActive = daysSinceLastTraining != null && daysSinceLastTraining < 2
    val initialAdaptationPending = store.get("initial_adaptation_pending") == "1"
    val scheduleShift = store.get("schedule_shift_days", "0").toIntOrNull() ?: 0
    val scheduleRotation = store.get("schedule_routine_rotation", "0").toIntOrNull() ?: 0
    val savedReplanDate = store.get("replanned_date")
    val savedReplanRoutine = store.get("replanned_routine")
    val planned = when {
        recoveryWindowActive -> null
        initialAdaptationPending -> if (prof.daysPerWeek == 2) "D" else "A"
        savedReplanDate == today() && savedReplanRoutine in ROUTINES.keys -> savedReplanRoutine
        else -> TrainingCalendarEngine.routineForShifted(prof.daysPerWeek, dow, scheduleShift, scheduleRotation)
    }
    val trainingToday = planned != null || initialAdaptationPending || store.get("last_training_session_date") == today()
    var tab by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf("home") }
    val lastRoutine = store.get("last_training_routine")
    val nextSequenceRoutine = nextRoutineAfter(lastRoutine, prof.daysPerWeek)
    var rk by remember(planned, prof.daysPerWeek, lastRoutine) {
        mutableStateOf(planned ?: nextSequenceRoutine)
    }
    var total by remember { mutableIntStateOf(0) }
    var msgs by remember { mutableStateOf(listOf<String>()) }
    var missionCompleted by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BG,
        topBar = {
            Surface(color = Color(0xFF121813), tonalElevation = 2.dp) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("◢", color = ORANGE, fontSize = 21.sp, fontWeight = FontWeight.Black)
                            Text("CUARTEL", color = ORANGE, fontWeight = FontWeight.Black, fontSize = 19.sp, letterSpacing = 0.8.sp)
                        }
                        Text("ENTRENAMIENTO PERSONAL", color = Color.Gray, fontSize = 9.sp, letterSpacing = 1.2.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("OPERACIÓN OFFLINE", color = OLIVE, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                        Text("CUARTEL V3 · R1.2", color = ORANGE, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        bottomBar = {
            if (screen != "exec") NavigationBar(containerColor = Color(0xFF111311)) {
                listOf("🎯" to "Misión", "🍽" to "Hoy", "📈" to "Progreso", "📖" to "Guía", "👤" to "Perfil")
                    .forEachIndexed { i, (em, l) ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Text(em, fontSize = 20.sp) }, label = { Text(l) }
                        )
                    }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> when (screen) {
                    "home" -> Home(store, prof, rk, planned) { offDayOverride ->
                        store.put("active_session_routine", rk)
                        if (offDayOverride) {
                            store.put("active_offday_override", "1")
                            store.put("active_previous_routine", lastRoutine)
                            store.put("active_previous_shift", store.get("schedule_shift_days", "0"))
                            store.put("active_previous_rotation", store.get("schedule_routine_rotation", "0"))
                            store.put("active_previous_replanned_date", store.get("replanned_date"))
                            store.put("active_previous_replanned_routine", store.get("replanned_routine"))
                            store.put("pending_offday_replan", "1")
                            store.put("pending_offday_origin_date", today())
                            store.put("pending_offday_next_routine", nextRoutineAfter(rk, prof.daysPerWeek))
                        } else {
                            store.put("active_offday_override", "0")
                            store.put("pending_offday_replan", "0")
                        }
                        screen = "brief"
                    }
                    "brief" -> Brief(rk, store, prof, { screen = "home" }) { screen = "exec" }
                    "exec" -> Exec(ROUTINES.getValue(rk).second, store, prof) { t, m, completed ->
                        total = t; msgs = m; missionCompleted = completed; screen = "debrief"
                    }
                    else -> Debrief(total, msgs, missionCompleted) { feel ->
                        val sessionWasPerformed = missionCompleted || total > 0
                        if (!sessionWasPerformed && store.get("pending_offday_replan") == "1") {
                            store.put("pending_offday_replan", "0")
                            store.put("pending_offday_origin_date", "")
                            store.put("pending_offday_next_routine", "")
                        }
                        if (store.get("active_offday_override") == "1") {
                            store.put("active_offday_override", "0")
                            store.put("active_previous_routine", "")
                            store.put("active_previous_shift", "")
                            store.put("active_previous_rotation", "")
                            store.put("active_previous_replanned_date", "")
                            store.put("active_previous_replanned_routine", "")
                        }
                        if (sessionWasPerformed) store.put("last_training_session_date", today())
                        if (store.get("active_offday_override") == "1" && store.get("pain_stop_${today()}") != "1") {
                            store.put("active_offday_override", "0")
                            store.put("active_previous_routine", "")
                            store.put("active_previous_shift", "")
                            store.put("active_previous_rotation", "")
                            store.put("active_previous_replanned_date", "")
                            store.put("active_previous_replanned_routine", "")
                        }
                        if (missionCompleted) {
                            store.putSet("days", store.getSet("days") + today())
                            if (store.get("initial_adaptation_pending") == "1") {
                                store.put("initial_adaptation_pending", "0")
                                store.put("initial_adaptation_completed", today())
                            }
                        }
                        store.put("feel_" + today(), feel.toString())
                        if (store.get("replanned_date") == today()) {
                            store.put("replanned_date", "")
                            store.put("replanned_routine", "")
                        }
                        screen = "home"
                    }
                }
                1 -> Hoy(store, prof, trainingToday)
                2 -> Progreso(store, prof)
                3 -> Guia(prof)
                else -> Perfil(prof, go) {
                    store.clearAll()
                    go("intro")
                }
            }
        }
    }
}

@Composable
fun Home(store: Store, prof: Profile, rk: String, planned: String?, onStart: (offDayOverride: Boolean) -> Unit) {
    val days = store.getSet("days")
    val doneToday = today() in days
    val lastTrainingDate = store.get("last_training_session_date")
    val daysSinceLastTraining = daysBetweenDateStrings(lastTrainingDate, today())
    val cooldownActive = daysSinceLastTraining != null && daysSinceLastTraining < 2
    val initialAdaptation = store.get("initial_adaptation_pending") == "1"
    val painStopToday = store.get("pain_stop_${today()}") == "1"
    var readiness by remember(today()) { mutableIntStateOf(store.get("readiness_${today()}", "3").toIntOrNull()?.coerceIn(1, 5) ?: 3) }
    var soreness by remember(today()) { mutableIntStateOf(store.get("soreness_${today()}", "2").toIntOrNull()?.coerceIn(0, 5) ?: 2) }
    var fatigue by remember(today()) { mutableIntStateOf(store.get("fatigue_${today()}", "2").toIntOrNull()?.coerceIn(0, 5) ?: 2) }
    var painToday by remember(today()) { mutableStateOf(store.get("pain_${today()}", "0") == "1") }
    var showOffDayDialog by remember { mutableStateOf(false) }
    val readyToTrain = readiness > 1 && soreness < 5 && fatigue < 5 && !painToday && !painStopToday
    val canStart = readyToTrain && !doneToday && !cooldownActive
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    val scheduleShift = store.get("schedule_shift_days", "0").toIntOrNull() ?: 0
    val scheduleRotation = store.get("schedule_routine_rotation", "0").toIntOrNull() ?: 0
    val minimumDaysAhead = when {
        daysSinceLastTraining == null -> 1
        else -> (2 - daysSinceLastTraining).coerceAtLeast(1)
    }
    val nextCandidate = TrainingCalendarEngine.nextEligibleSession(
        prof.daysPerWeek, dow, scheduleShift, minimumDaysAhead, scheduleRotation
    )
    val nextMission = nextCandidate?.let { candidate ->
        val date = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, candidate.daysFromToday) }
        fmtDate(date) to candidate.routineCode
    }
    val nextMissionLabel = nextMission?.let { (date, code) ->
        val parsed = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date) }.getOrNull()
        val dateText = parsed?.let { SimpleDateFormat("EEEE d 'de' MMMM", Locale("es", "CO")).format(it) } ?: date
        "${dateText.replaceFirstChar { ch -> ch.uppercase() }} · ${ROUTINES.getValue(code).first}"
    }
    val displayRoutine = planned ?: rk
    val routine = ROUTINES.getValue(displayRoutine)
    val routineNames = routine.second
    val firstExercise = EXS.firstOrNull { it.name == routineNames.firstOrNull() }
    val firstPlan = firstExercise?.let { sessionProgOf(store, it.name, 0) }
    val week = remember(today()) {
        (6 downTo 0).map { i ->
            val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -i)
            fmtDate(c) to "DLMMJVS"[c.get(Calendar.DAY_OF_WEEK) - 1].toString()
        }
    }
    val completedThisWeek = week.count { it.first in days }

    Page {
        Text("CENTRO DE OPERACIONES", color = OLIVE, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Text("Buenas, ${prof.alias}", fontSize = 30.sp, fontWeight = FontWeight.Black)
        Text("TU PLAN · ${prof.daysPerWeek} DÍAS POR SEMANA", color = ORANGE, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)

        Spacer(Modifier.height(10.dp))
        Box2 {
            Text("ORDEN DEL DÍA", color = OLIVE, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 1.2.sp)
            when {
                doneToday -> {
                    Text("MISIÓN COMPLETADA", color = ORANGE, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("El trabajo de hoy quedó registrado. No necesitas repetirlo.", color = Color.Gray)
                }
                painStopToday -> {
                    Text("SESIÓN DETENIDA POR DOLOR", color = ORANGE, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    Text("El entrenamiento queda bloqueado por hoy. No repitas el movimiento que produjo dolor.", color = Color.Gray)
                }
                cooldownActive -> {
                    Text("RECUPERACIÓN ENTRE SESIONES", color = ORANGE, fontSize = 21.sp, fontWeight = FontWeight.Black)
                    Text("Tu última sesión fue hace ${daysSinceLastTraining ?: 0} día(s). Dejaremos al menos un día completo antes de la siguiente sesión.", color = Color.Gray)
                }
                initialAdaptation -> {
                    Text("PRIMERA MISIÓN · ADAPTACIÓN", color = ORANGE, fontSize = 21.sp, fontWeight = FontWeight.Black)
                    Text("La evaluación ya estableció tu punto de partida. Hoy comienza una sesión inicial de volumen conservador para practicar los movimientos y registrar cómo respondes.")
                }
                planned != null -> {
                    Text("ENTRENAMIENTO DE HOY", color = ORANGE, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text(routine.first, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("${routineNames.size} ejercicios · volumen adaptado a tus registros · sin necesidad de gimnasio", color = Color.Gray)
                }
                else -> {
                    Text("DÍA DE RECUPERACIÓN", color = ORANGE, fontSize = 22.sp, fontWeight = FontWeight.Black)
                    Text("Hoy no hay una sesión programada. Puedes solicitar entrenar hoy si te has recuperado; CUARTEL ajustará la próxima fecha para dejar tiempo de recuperación.", color = Color.Gray)
                    if (nextMissionLabel != null) Text("SIGUIENTE FECHA DEL PLAN · $nextMissionLabel", color = OLIVE, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                }
            }
            if (!doneToday && !painStopToday && !cooldownActive && firstExercise != null && firstPlan != null) {
                Spacer(Modifier.height(8.dp))
                AnimatedExerciseDemo(firstExercise.name, firstPlan.level, Modifier.fillMaxWidth())
                Text("PRIMER MOVIMIENTO · ${firstExercise.name}", color = ORANGE, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(firstExercise.levels[firstPlan.level.coerceIn(firstExercise.levels.indices)], color = Color.Gray, fontSize = 13.sp)
                Text("${routineNames.size} movimientos · aproximadamente ${if (routineNames.size <= 4) "20–30" else "25–35"} min", color = Color.Gray, fontSize = 12.sp)
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { if (planned == null && !initialAdaptation) showOffDayDialog = true else onStart(false) },
                enabled = canStart,
                modifier = Modifier.fillMaxWidth().height(62.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    when {
                        doneToday -> "MISIÓN DE HOY COMPLETADA"
                        painStopToday -> "BLOQUEADO POR DOLOR"
                        cooldownActive -> "RECUPERACIÓN NECESARIA"
                        initialAdaptation -> "INICIAR PRIMERA SESIÓN"
                        planned != null -> "INICIAR ENTRENAMIENTO"
                        !readyToTrain -> "REVISAR PREPARACIÓN"
                        else -> "ENTRENAR HOY Y AJUSTAR CALENDARIO"
                    },
                    fontSize = 15.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
                )
            }
            if (cooldownActive) Text("Próxima sesión elegible: ${nextMissionLabel ?: "fecha por definir"}", color = OLIVE, fontWeight = FontWeight.Bold)
            if (painToday && !painStopToday) Text("Has indicado dolor hoy. No iniciaremos una sesión mientras siga presente.", color = ORANGE, fontWeight = FontWeight.Bold)
        }

        if (!doneToday && !painStopToday && !cooldownActive) {
            Title("PREPARACIÓN DE HOY")
            Box2 {
                Text("Una comprobación rápida antes de entrenar. No sube tu nivel por sí sola.", color = Color.Gray, fontSize = 13.sp)
                Text("¿Cómo llegas hoy?", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (1..5).forEach { v -> Opt("$v", readiness == v) {
                        readiness = v; store.put("readiness_${today()}", v.toString())
                    } }
                }
                Text("1 = muy baja · 5 = muy bien", color = Color.Gray, fontSize = 11.sp)
                Text("Agujetas / molestia muscular", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0..5).forEach { v -> Opt("$v", soreness == v) {
                        soreness = v; store.put("soreness_${today()}", v.toString())
                    } }
                }
                Text("Fatiga general", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0..5).forEach { v -> Opt("$v", fatigue == v) {
                        fatigue = v; store.put("fatigue_${today()}", v.toString())
                    } }
                }
                Opt("Tengo dolor hoy", painToday, Modifier.fillMaxWidth()) {
                    painToday = !painToday; store.put("pain_${today()}", if (painToday) "1" else "0")
                }
                Text("El dolor no es una escala de esfuerzo. Si aparece durante un ejercicio, detén ese movimiento.", color = Color.Gray, fontSize = 12.sp)
            }
        }

        Title("CALENDARIO DE ACTIVIDAD")
        Box2 {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("ÚLTIMOS 7 DÍAS", color = OLIVE, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Text("$completedThisWeek misiones completas", fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                week.forEach { (date, label) ->
                    val completed = date in days
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            Modifier.size(31.dp).background(if (completed) ORANGE else TRACK, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Text(if (completed) "✓" else label, color = if (completed) Color.Black else Color.White, fontWeight = FontWeight.Bold) }
                        Text(date.takeLast(2), color = Color.Gray, fontSize = 10.sp)
                    }
                }
            }
        }

        Title("CÓMO SUBE TU NIVEL")
        Box2 {
            Text("CUARTEL evalúa cada ejercicio por separado. Para proponer un aumento exige sesiones consecutivas con técnica limpia, margen suficiente y recuperación adecuada. Entrenar más días o marcar más repeticiones una sola vez no sube el nivel automáticamente.", color = Color.Gray)
        }
    }

    if (showOffDayDialog) {
        AlertDialog(
            onDismissRequest = { showOffDayDialog = false },
            title = { Text("¿Reprogramar desde hoy?") },
            text = { Text("Hoy es un día libre del calendario. Si estás recuperado y sin dolor, puedes realizar ${routine.first}. Al guardar la sesión, CUARTEL registrará la fecha real y la siguiente sesión se moverá a la primera fecha programada que deje al menos un día completo de recuperación. No se acumularán entrenamientos.") },
            confirmButton = {
                TextButton(onClick = { showOffDayDialog = false; onStart(true) }) { Text("ENTRENAR HOY") }
            },
            dismissButton = {
                TextButton(onClick = { showOffDayDialog = false }) { Text("RESPETAR DESCANSO") }
            }
        )
    }
}

@Composable
fun Brief(rk: String, store: Store, prof: Profile, onBack: () -> Unit, onGo: () -> Unit) {
    val (title, names) = ROUTINES.getValue(rk)
    val exs = names.map { n -> EXS.first { it.name == n } }
    Page {
        Title(if (store.get("initial_adaptation_pending") == "1") "BRIEFING · PRIMERA SESIÓN" else "BRIEFING: $title")
        if (store.get("initial_adaptation_pending") == "1") {
            Box2 {
                Text("SESIÓN DE ADAPTACIÓN", color = ORANGE, fontWeight = FontWeight.Black)
                Text("Hoy usarás como máximo 2 series de 4–6 repeticiones por ejercicio, con al menos 120 segundos de descanso orientativo. Practica el recorrido; no busques agotarte ni llegar al fallo.")
            }
        } else {
            Text("La prescripción se adapta por ejercicio. No se sube la dificultad por un rango global.", color = Color.Gray)
        }
        exs.forEach { ex ->
            val p = sessionProgOf(store, ex.name, 0)
            Box2 {
                Text(ex.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                AnimatedExerciseDemo(ex.name, p.level, Modifier.fillMaxWidth(0.92f).align(Alignment.CenterHorizontally))
                Text("${p.sets} series x ${p.reps} repeticiones · descanso orientativo ${p.rest} s · variante ${p.level + 1}", color = ORANGE)
                Text(ex.levels[p.level.coerceIn(ex.levels.indices)])
                stepsFor(ex, p.level).forEachIndexed { index, instruction -> Text("${index + 1}. $instruction", color = Color.Gray, fontSize = 13.sp) }
            }
        }
        Text("Necesitas: " + exs.map { it.equip }.distinct().joinToString(", "), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onGo, modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Text("¡A COMBATE!", fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
    }
}

@Composable
fun Exec(names: List<String>, store: Store, prof: Profile, onFinish: (Int, List<String>, Boolean) -> Unit) {
    val maxSessionSeconds = 75 * 60
    val phases = GuidedTempoEngine.standardPhases
    var ei by remember { mutableIntStateOf(0) }
    var si by remember { mutableIntStateOf(1) }
    var stage by remember { mutableStateOf("ready") }
    var phaseIndex by remember { mutableIntStateOf(0) }
    var phaseRemaining by remember { mutableIntStateOf(2) }
    var movementProgress by remember { mutableFloatStateOf(0f) }
    var repCount by remember { mutableIntStateOf(0) }
    var restRemaining by remember { mutableIntStateOf(0) }
    var restReason by remember { mutableStateOf("") }
    var stopExplanation by remember { mutableStateOf("La sesión terminó antes de completar todas las tareas.") }
    var sessionSeconds by remember { mutableIntStateOf(0) }
    var quality by remember { mutableStateOf<SetQuality?>(null) }
    var rir by remember { mutableStateOf<Int?>(null) }
    var painReported by remember { mutableStateOf(false) }
    var total by remember { mutableIntStateOf(0) }
    var missionCompleted by remember { mutableStateOf(false) }
    var stopCause by remember { mutableStateOf(SessionStatus.PARTIAL) }
    var sessionFinalized by remember { mutableStateOf(false) }
    var lifecycleRecorded by remember { mutableStateOf(false) }
    var hasSavedSet by remember { mutableStateOf(false) }
    val sessionId = remember { UUID.randomUUID().toString() }
    val sessionDate = remember { today() }
    val msgs = remember { mutableStateListOf<String>() }
    val sessionSets = remember(ei) { mutableStateListOf<SetPerformance>() }

    val ex = EXS.first { it.name == names[ei] }
    val prog = sessionProgOf(store, ex.name, 0)
    val phaseLabels = if (ex.name == "Dead bug") listOf("EXTIENDE", "PAUSA", "REGRESA") else phases.map { it.cue }
    val phaseDescription = if (ex.name == "Dead bug") {
        "Ritmo guiado: EXTIENDE 2 s · PAUSA 1 s · REGRESA 2 s. El contador registra ciclos temporizados; no detecta tu cuerpo ni verifica la técnica."
    } else {
        "Ritmo guiado: BAJA 2 s · PAUSA 1 s · SUBE 2 s. El contador registra ciclos temporizados; no detecta tu cuerpo ni verifica la técnica."
    }

    fun recordSessionLifecycle(status: SessionStatus) {
        if (lifecycleRecorded) return
        try {
            val lifecycle = SessionLifecycleEvent(sessionDate, status, sessionId)
            store.appendUniqueLine("session_lifecycle", AnalyticsEngine.encodeLifecycle(lifecycle), sessionId)
            lifecycleRecorded = true
        } catch (error: Exception) {
            msgs.add("No se pudo guardar el cierre de sesión: ${error.message ?: "error de almacenamiento"}. Se intentará de nuevo al finalizar.")
        }
    }

    LaunchedEffect(sessionSeconds, stage) {
        if (stage != "timeout" && sessionSeconds < maxSessionSeconds) {
            delay(1000)
            sessionSeconds++
            if (sessionSeconds >= maxSessionSeconds) {
                stopExplanation = "Se alcanzó el límite de 75 minutos. Se conserva el registro parcial."
                stopCause = SessionStatus.STOPPED_TIMEOUT
                recordSessionLifecycle(SessionStatus.STOPPED_TIMEOUT)
                stage = "timeout"
            }
        }
    }

    LaunchedEffect(stage, phaseIndex) {
        if (stage == "working") {
            val durationMs = phases[phaseIndex].seconds * 1000
            val tickMs = 50L
            var elapsedMs = 0
            while (elapsedMs < durationMs && stage == "working") {
                movementProgress = elapsedMs.toFloat() / durationMs.toFloat()
                phaseRemaining = ((durationMs - elapsedMs + 999) / 1000).coerceAtLeast(0)
                delay(tickMs)
                elapsedMs += tickMs.toInt()
            }
            if (stage == "working") {
                movementProgress = 0f
                if (phaseIndex < phases.lastIndex) {
                    phaseIndex++
                } else {
                    val next = GuidedTempoEngine.advance(phaseIndex, repCount, prog.reps)
                    repCount = next.repetitionsCompleted
                    phaseIndex = next.phaseIndex
                    phaseRemaining = phases[phaseIndex].seconds
                    // Alcanzar el objetivo no cierra la serie: el usuario puede registrar
                    // repeticiones reales adicionales y terminar cuando corresponda.
                }
            }
        }
    }

    LaunchedEffect(stage) {
        if (stage == "rest") {
            while (restRemaining > 0 && stage == "rest") {
                delay(1000)
                restRemaining--
            }
            if (stage == "rest") stage = "ready"
        }
    }

    fun finishMission(completed: Boolean = missionCompleted) {
        if (sessionFinalized) return
        val status = when {
            completed -> SessionStatus.COMPLETED
            hasSavedSet -> stopCause
            else -> SessionStatus.CANCELLED
        }
        recordSessionLifecycle(status)
        sessionFinalized = true
        onFinish(total, msgs.toList(), completed)
    }

    fun evaluateLongitudinalProgression(): com.cuartel.app.domain.ProgressionDecision {
        val events = AnalyticsEngine.decode(store.get("training_history"))
            .filter { it.exercise == ex.name }
        val sessions = events.groupBy { it.sessionId }.entries
            .toList()
            .takeLast(2)
            .map { (id, rows) ->
                TrainingSessionRecord(id, rows.first().date, rows.map {
                    TrainingSetRecord(it.plannedReps, it.actualReps, it.technique, it.rir, it.pain)
                })
            }
        val recovery = RecoveryStatus(
            readiness = store.get("readiness_${today()}", "3").toIntOrNull()?.coerceIn(1, 5) ?: 3,
            soreness = store.get("soreness_${today()}", "2").toIntOrNull()?.coerceIn(0, 5) ?: 2,
            fatigue = store.get("fatigue_${today()}", "2").toIntOrNull()?.coerceIn(0, 5) ?: 2,
            pain = false
        )
        val current = ExercisePlanState(prog.level, prog.sets, prog.reps, prog.rest.coerceIn(30, 300))
        val decision = TrainingProgressionEngine.evaluate(current, sessions, recovery, ex.levels.lastIndex)
        if (decision.action == ProgressionAction.PROGRESS || decision.action == ProgressionAction.REGRESS) {
            store.put("p_${ex.name}", Prog(
                decision.nextPlan.targetReps, decision.nextPlan.sets, decision.nextPlan.restSeconds,
                prog.tempo, decision.nextPlan.variationIndex
            ).enc())
        }
        store.put("progression_${ex.name}", decision.action.name + "|" + decision.reason)
        return decision
    }

    fun saveSet() {
        if (stage != "review") return
        stage = "saving" // bloquea una segunda pulsación antes de la recomposición
        try {
            val recordedQuality = quality ?: SetQuality.INVALID
            val actualReps = repCount.coerceIn(0, 1000)
            val set = SetPerformance(prog.reps, actualReps, recordedQuality, rir, painReported)
            val technique = when (recordedQuality) {
                SetQuality.CLEAN -> TechniqueStatus.CLEAN
                SetQuality.COMPENSATION -> TechniqueStatus.COMPENSATION
                SetQuality.INVALID -> TechniqueStatus.INVALID
            }
            val eventId = "${sessionId}_${ei}_${si}"
            val event = ExerciseSetEvent(
                sessionDate, sessionId, ex.name, prog.reps, actualReps, technique, rir, painReported,
                setIndex = si, eventId = eventId
            )
            val newlySaved = store.appendUniqueLine("training_history", AnalyticsEngine.encode(event), eventId)
            if (sessionSets.size < si) sessionSets.add(set)
            hasSavedSet = true
            store.put("last_training_session_date", sessionDate)
            val activeRoutine = store.get("active_session_routine")
            if (!painReported && activeRoutine in ROUTINES.keys) {
                store.put("last_training_routine", activeRoutine)
            }
            if (store.get("pending_offday_replan") == "1") {
                val originDate = store.get("pending_offday_origin_date")
                val nextRoutine = store.get("pending_offday_next_routine")
                if (!painReported && originDate == sessionDate && nextRoutine in ROUTINES.keys) {
                    val nextSession = TrainingCalendarEngine.nextEligibleRoutine(
                        prof.daysPerWeek,
                        Calendar.getInstance().get(Calendar.DAY_OF_WEEK),
                        nextRoutine,
                        minimumDaysAhead = 2
                    )
                    if (nextSession != null) {
                        val nextDate = Calendar.getInstance().apply {
                            add(Calendar.DAY_OF_YEAR, nextSession.daysFromToday)
                        }
                        store.put("schedule_shift_days", nextSession.shiftDays.toString())
                        store.put("schedule_routine_rotation", nextSession.routineRotation.toString())
                        store.put("replanned_date", fmtDate(nextDate))
                        store.put("replanned_routine", nextSession.routineCode)
                    }
                }
                store.put("pending_offday_replan", "0")
                store.put("pending_offday_origin_date", "")
                store.put("pending_offday_next_routine", "")
            }
            total = if (newlySaved) total + actualReps else {
                AnalyticsEngine.decode(store.get("training_history"))
                    .filter { it.sessionId == sessionId }
                    .sumOf { it.actualReps }
            }
            store.put(
                "session_${sessionId}_${ei}_${ex.name}",
                sessionSets.joinToString(";") { item ->
                    "${item.plannedReps},${item.completedReps},${item.quality.name},${item.rir ?: ""},${item.painReported}"
                }
            )

            if (painReported) {
                stopCause = SessionStatus.STOPPED_PAIN
                if (store.get("active_offday_override") == "1") {
                    store.put("last_training_routine", store.get("active_previous_routine"))
                    store.put("schedule_shift_days", store.get("active_previous_shift", "0"))
                    store.put("schedule_routine_rotation", store.get("active_previous_rotation", "0"))
                    store.put("replanned_date", store.get("active_previous_replanned_date"))
                    store.put("replanned_routine", store.get("active_previous_replanned_routine"))
                    store.put("active_offday_override", "0")
                }
                store.put("pending_offday_replan", "0")
                store.put("pending_offday_origin_date", "")
                store.put("pending_offday_next_routine", "")
                store.put("pain_${today()}", "1")
                store.put("pain_stop_${today()}", "1")
                recordSessionLifecycle(SessionStatus.STOPPED_PAIN)
                store.put("session_decision_${sessionId}_${ex.name}", SessionDecision.REVIEW.name)
                val decision = evaluateLongitudinalProgression()
                msgs.add("${ex.name}: ${decision.reason}")
                stopExplanation = "Registraste dolor. La sesión se detuvo por seguridad; no repitas ese movimiento con dolor."
                stage = "timeout"
                return
            }

            val extraRest = when {
                recordedQuality == SetQuality.INVALID -> 45
                recordedQuality == SetQuality.COMPENSATION -> 30
                rir == 0 -> 45
                rir == 1 -> 30
                else -> 0
            }
            val suggestedRest = (prog.rest + extraRest).coerceAtMost(240)
            restReason = when {
                extraRest > 0 -> "Descanso base ${prog.rest} s + ${extraRest} s por esfuerzo alto o deterioro de técnica. Es una guía, no una obligación rígida."
                else -> "Descanso orientativo para este ejercicio: ${prog.rest} s. Puedes continuar antes cuando hayas recuperado el control."
            }

            if (si < prog.sets) {
                si++
                repCount = 0
                quality = null
                rir = null
                painReported = false
                phaseIndex = 0
                movementProgress = 0f
                restRemaining = suggestedRest
                stage = if (restRemaining > 0) "rest" else "ready"
                return
            }

            val sessionResult = SessionEngine.evaluate(sessionSets)
            store.put("session_decision_${sessionId}_${ex.name}", sessionResult.decision.name)
            val progression = evaluateLongitudinalProgression()
            msgs.add("${ex.name}: ${progression.reason}")

            if (ei + 1 >= names.size) {
                missionCompleted = true
                finishMission(completed = true)
            } else {
                ei++
                si = 1
                repCount = 0
                quality = null
                rir = null
                painReported = false
                phaseIndex = 0
                phaseRemaining = phases[0].seconds
                movementProgress = 0f
                val nextExercise = EXS.first { it.name == names[ei] }
                restRemaining = maxOf(90, defaultRestSeconds(nextExercise.name))
                restReason = "Recupera entre ejercicios. El siguiente movimiento tiene un descanso inicial orientativo de ${restRemaining} s."
                stage = if (restRemaining > 0) "rest" else "ready"
            }
        } catch (error: Exception) {
            msgs.add("No se pudo completar el guardado de esta serie: ${error.message ?: "error de almacenamiento"}. Revisa el registro antes de volver a intentarlo.")
            stage = "review"
        }
    }

    Page {
        Text("SESIÓN · ${ei + 1}/${names.size} EJERCICIOS · ${sessionSeconds / 60} min", color = Color.Gray)
        LinearProgressIndicator(
            progress = (sessionSeconds.toFloat() / maxSessionSeconds).coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), color = ORANGE, trackColor = TRACK
        )
        Text(ex.name.uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text("VARIANTE ${prog.level + 1}/${ex.levels.size} · ${ex.levels[prog.level.coerceIn(ex.levels.indices)]}", color = ORANGE, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        val cycleProgress = GuidedTempoEngine.cycleProgress(phaseIndex, movementProgress)
        Box2 {
            AnimatedExerciseDemo(
                ex.name, prog.level,
                Modifier.fillMaxWidth(0.96f).align(Alignment.CenterHorizontally),
                cycleProgress = if (stage == "working") cycleProgress else null
            )
            Text("EQUIPO · ${ex.equip}", color = OLIVE, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            stepsFor(ex, prog.level).forEachIndexed { i, line -> Text("${i + 1}. $line", modifier = Modifier.padding(top = 4.dp)) }
            Text("⚠ ${ex.mistake}", color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            Text(phaseDescription, color = Color.Gray, fontSize = 13.sp)
        }
        when (stage) {
            "ready" -> Box2 {
                Text("SERIE $si/${prog.sets}", color = ORANGE, fontWeight = FontWeight.Black)
                Text("Objetivo: ${prog.reps} repeticiones · descanso orientativo ${prog.rest} s")
                Text("¿Estás listo para comenzar? Inicia solo cuando tengas espacio, apoyo y respiración controlados.")
                Button(onClick = { repCount = 0; phaseIndex = 0; phaseRemaining = phases[0].seconds; movementProgress = 0f; stage = "working" }, modifier = Modifier.fillMaxWidth().height(58.dp)) {
                    Text("ESTOY LISTO · INICIAR SERIE", fontWeight = FontWeight.Black)
                }
            }
            "working" -> Box2 {
                Text("SERIE $si/${prog.sets} · REPETICIÓN ${repCount + 1}", color = ORANGE, fontWeight = FontWeight.Black)
                Text(phaseLabels[phaseIndex], fontSize = 34.sp, fontWeight = FontWeight.Black)
                Text("${phaseRemaining} s", fontSize = 48.sp, fontWeight = FontWeight.Black)
                Text("Repeticiones registradas por tempo: $repCount · Objetivo inicial: ${prog.reps}. El objetivo no detiene la serie; termina cuando corresponda sin forzar repeticiones adicionales.")
                if (repCount >= prog.reps) Text("OBJETIVO ALCANZADO · Mantén la técnica. Puedes terminar aquí o continuar solo si aún puedes hacerlo con control.", color = OLIVE, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { movementProgress = 0f; stage = "review" }, modifier = Modifier.fillMaxWidth()) { Text("TERMINAR SERIE") }
            }
            "review" -> Box2 {
                Text("REGISTRO DE SERIE $si", color = ORANGE, fontWeight = FontWeight.Black)
                Text("Repeticiones reales registradas: $repCount · Objetivo inicial: ${prog.reps}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Ajusta el número si no terminaste un ciclo completo:", color = Color.Gray, fontSize = 13.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { repCount = (repCount - 1).coerceAtLeast(0) }, enabled = repCount > 0) { Text("−") }
                    Text("$repCount", fontSize = 24.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 18.dp))
                    OutlinedButton(onClick = { repCount = (repCount + 1).coerceAtMost(1000) }, enabled = repCount < 1000) { Text("+") }
                }
                Text("¿Cómo terminó tu técnica?", fontWeight = FontWeight.Bold)
                Opt("Se mantuvo controlada", quality == SetQuality.CLEAN, Modifier.fillMaxWidth()) { quality = SetQuality.CLEAN }
                Opt("Se deterioró al final", quality == SetQuality.COMPENSATION, Modifier.fillMaxWidth()) { quality = SetQuality.COMPENSATION }
                Opt("Perdí la postura o el recorrido", quality == SetQuality.INVALID, Modifier.fillMaxWidth()) { quality = SetQuality.INVALID }
                Text("¿Cuántas repeticiones más podrías haber hecho sin perder la técnica?", modifier = Modifier.padding(top = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 1, 2, 3).forEach { value -> Opt(if (value == 3) "3+" else "$value", rir == value) { rir = value } }
                }
                Opt("Sentí dolor", painReported, Modifier.fillMaxWidth()) { painReported = !painReported }
                if (painReported) Text("Detén el ejercicio. No continúes con dolor.", color = ORANGE, fontWeight = FontWeight.Bold)
                Button(onClick = { saveSet() }, enabled = quality != null || painReported, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                    Text(if (painReported) "GUARDAR Y DETENER SESIÓN" else "GUARDAR SERIE", fontWeight = FontWeight.Black)
                }
            }
            "saving" -> Box2 {
                CircularProgressIndicator(color = ORANGE)
                Text("GUARDANDO SERIE", color = ORANGE, fontWeight = FontWeight.Black)
                Text("El registro se está escribiendo una sola vez en el historial local.", color = Color.Gray)
            }
            "rest" -> Box2 {
                Text("RECUPERACIÓN", color = ORANGE, fontWeight = FontWeight.Black)
                Text("$restRemaining s", fontSize = 48.sp, fontWeight = FontWeight.Black)
                Text(restReason.ifBlank { "Respira y recupera el control antes de comenzar." })
                Text("El temporizador es una referencia; no estás obligado a esperar si ya recuperaste el control.", color = Color.Gray, fontSize = 12.sp)
                OutlinedButton(onClick = { restRemaining = 0; stage = "ready" }, modifier = Modifier.fillMaxWidth()) { Text("YA ESTOY RECUPERADO") }
            }
            "timeout" -> Box2 {
                Text("SESIÓN DETENIDA", color = ORANGE, fontWeight = FontWeight.Black)
                Text(stopExplanation)
                Button(onClick = { finishMission() }, modifier = Modifier.fillMaxWidth()) { Text("FINALIZAR Y GUARDAR RESUMEN") }
            }
        }
    }
}

@Composable
fun Debrief(total: Int, msgs: List<String>, missionCompleted: Boolean, onDone: (Int) -> Unit) {
    var feel by remember { mutableIntStateOf(0) }
    Page {
        Title("DEBRIEFING")
        Text("Hoy confirmaste $total repeticiones con el tempo guiado.", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (missionCompleted) Text("MISIÓN COMPLETADA", color = ORANGE, fontWeight = FontWeight.Black)
        else Text("REGISTRO PARCIAL · No cuenta como misión semanal completa. Se conservan solo las series que confirmaste.", color = ORANGE, fontWeight = FontWeight.Bold)
        Text("La progresión se evalúa por ejercicio y requiere historial suficiente; completar una sola sesión no aumenta automáticamente la dificultad.", color = Color.Gray)
        Spacer(Modifier.height(8.dp))
        msgs.forEach { Text("• $it") }
        Spacer(Modifier.height(16.dp))
        Text("¿Cómo te sentiste hoy?", fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            listOf("😫", "😕", "😐", "🙂", "💪").forEachIndexed { i, em ->
                TextButton(onClick = { feel = i + 1 }) { Text(em, fontSize = if (feel == i + 1) 40.sp else 28.sp) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onDone(feel) }, modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Text(if (missionCompleted) "FINALIZAR MISIÓN" else "GUARDAR REGISTRO PARCIAL", fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
    }
}

// ---------- Comida: diario guiado ----------
fun parseLog(s: String): Map<String, Int> =
    s.split(";").mapNotNull {
        val p = it.split("=")
        if (p.size == 2) p[0] to (p[1].toIntOrNull() ?: 0) else null
    }.toMap()

fun encLog(m: Map<String, Int>) = m.filter { it.value > 0 }.entries.joinToString(";") { "${it.key}=${it.value}" }

@Composable
fun Hoy(store: Store, prof: Profile, training: Boolean) {
    val base = targets(prof)
    val t = base
    var log by remember { mutableStateOf(parseLog(store.get("log:" + today()))) }
    var eaten by remember { mutableStateOf(store.getSet("meals:" + today())) }
    var shift by remember { mutableIntStateOf(0) }
    var emergency by remember { mutableStateOf(false) }
    var cat by remember { mutableIntStateOf(0) }
    var selectedFoodName by remember { mutableStateOf("") }
    var pendingQuantity by remember { mutableIntStateOf(1) }
    var foodQuery by remember { mutableStateOf("") }

    fun bump(name: String, d: Int) {
        val n = ((log[name] ?: 0) + d).coerceAtLeast(0)
        log = log + (name to n)
        store.put("log:" + today(), encLog(log))
    }

    val doy = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val trainingMenus = MENUS_TRAIN + MENUS_TRAIN_EXTRA
    val recoveryMenus = MENUS_REST + MENUS_REST_EXTRA
    val economicMenus = listOf(MENU_EMERG) + MENUS_ECONOMIC_EXTRA
    val menu = when {
        emergency -> economicMenus[(doy + shift) % economicMenus.size]
        training -> trainingMenus[(doy + shift) % trainingMenus.size]
        else -> recoveryMenus[(doy + shift) % recoveryMenus.size]
    }
    val kcal = FOODS.sumOf { (log[it.name] ?: 0) * it.kcal }
    val prot = FOODS.sumOf { (log[it.name] ?: 0) * it.prot }
    val water = log["Agua"] ?: 0

    Page {
        Text(
            if (training) "HOY ES DÍA DE ENTRENAMIENTO 💪" else "HOY ES DÍA DE DESCANSO 😴",
            fontSize = 22.sp, fontWeight = FontWeight.Black, color = ORANGE
        )
        Text(
            if (training) "Come para rendir y recuperarte. La meta se estima por tu actividad habitual, no por una etiqueta de fuerza."
            else "La recuperación también consume energía. No reducimos calorías automáticamente por ser día de descanso.",
            color = Color.Gray
        )
        Box2 {
            Text("LO QUE LLEVAS HOY", fontWeight = FontWeight.Black)
            Bar("Energía", kcal, t.kcal, "kcal")
            Bar("Proteína", prot, t.prot, "g")
            Bar("Agua", water, 8, "vasos")
        }
        Title("REGISTRO DE CONSUMO · HOY")
        val consumedFoods = FOODS.filter { (log[it.name] ?: 0) > 0 }
        if (consumedFoods.isEmpty()) {
            Box2 { Text("Todavía no has registrado alimentos. Aquí aparecerá cada consumo confirmado.", color = Color.Gray) }
        } else {
            Box2 {
                consumedFoods.forEach { food ->
                    val quantity = log[food.name] ?: 0
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("$quantity × ${food.name}", fontWeight = FontWeight.Bold)
                            Text("${food.unit} · ${quantity * food.kcal} kcal · ${quantity * food.prot} g proteína", color = Color.Gray, fontSize = 12.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { bump(food.name, -1) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("−") }
                                Text("$quantity", fontWeight = FontWeight.Bold)
                                TextButton(onClick = { bump(food.name, 1) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("+") }
                            }
                            TextButton(onClick = { bump(food.name, -quantity) }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("Eliminar", color = ORANGE, fontSize = 11.sp) }
                        }
                    }
                    if (food != consumedFoods.last()) Divider(color = TRACK)
                }
                Text("Puedes corregir cantidades o eliminar un registro si te equivocaste. Los totales se actualizan al instante.", color = Color.Gray, fontSize = 12.sp)
            }
        }

        Title("MENÚ SUGERIDO: ${menu.title}")
        Text("Esto es una propuesta, no un registro. Confirma solo lo que realmente consumiste.", color = Color.Gray)
        menu.meals.forEach { ml ->
            val key = menu.title + ":" + ml.name
            val on = key in eaten
            Box2 {
                Text(ml.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                ml.items.forEach { (n, q) ->
                    val f = foodOf(n)
                    Text("• $q × ${f.name} (${f.unit})", color = if (on) Color.Gray else Color.White)
                }
                Spacer(Modifier.height(6.dp))
                if (on) OutlinedButton(onClick = {
                    ml.items.forEach { (n, q) -> bump(n, -q) }
                    eaten = eaten - key; store.putSet("meals:" + today(), eaten)
                }) { Text("✔ Lo comí (deshacer)") }
                else Button(onClick = {
                    ml.items.forEach { (n, q) -> bump(n, q) }
                    eaten = eaten + key; store.putSet("meals:" + today(), eaten)
                }) { Text("CONFIRMO QUE LO CONSUMÍ") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { shift++ }) { Text("Otro menú") }
            Opt("Menú económico", emergency) { emergency = !emergency; shift = 0 }
        }

        Title("REGISTRAR OTRA COMIDA")
        Text("Selecciona un alimento, ajusta la porción y confirma solo lo que consumiste. Calorías, proteína y costos son referencias aproximadas; cambian con la receta, marca y preparación.", color = Color.Gray)
        OutlinedTextField(
            value = foodQuery,
            onValueChange = { foodQuery = it },
            label = { Text("Buscar alimento") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
        )
        Text("La búsqueda revisa todo el catálogo aunque tengas otra categoría seleccionada. Las categorías filtran cuando el buscador está vacío.", color = Color.Gray, fontSize = 12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Opt("Todas", cat == -1) { cat = -1 }
            CATS.forEachIndexed { i, c -> Opt(c, cat == i) { cat = i } }
        }
        val query = foodQuery.trim()
        val filteredFoods = FOODS.filter { food ->
            if (query.isNotBlank()) {
                food.name.contains(query, ignoreCase = true) || food.unit.contains(query, ignoreCase = true)
            } else {
                cat == -1 || food.cat == cat
            }
        }
        if (filteredFoods.isEmpty()) Text("No hay coincidencias en todo el catálogo.", color = Color.Gray)
        filteredFoods.forEach { f ->
            val q = log[f.name] ?: 0
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.name + "  " + cost(f.cost), fontWeight = FontWeight.Bold)
                    Text("${f.unit} · ${f.kcal} kcal · ${f.prot} g prot · registrado: $q", fontSize = 12.sp, color = Color.Gray)
                    if (q > 0) Text("Ya registraste $q porción(es) hoy. Añade solo lo que consumiste adicionalmente y que no esté incluido en un menú confirmado.", fontSize = 11.sp, color = ORANGE)
                }
                OutlinedButton(onClick = { selectedFoodName = f.name; pendingQuantity = 1 }) { Text(if (selectedFoodName == f.name) "Seleccionado" else "Seleccionar") }
            }
        }
        val pendingFood = FOODS.firstOrNull { it.name == selectedFoodName }
        if (pendingFood != null) Box2 {
            Text("CONFIRMACIÓN DE CONSUMO", color = ORANGE, fontWeight = FontWeight.Black)
            Text("${pendingQuantity} × ${pendingFood.name} (${pendingFood.unit})")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pendingQuantity = (pendingQuantity - 1).coerceAtLeast(1) }, enabled = pendingQuantity > 1) { Text("−") }
                Text("$pendingQuantity", fontSize = 20.sp, fontWeight = FontWeight.Black)
                OutlinedButton(onClick = { pendingQuantity = (pendingQuantity + 1).coerceAtMost(20) }, enabled = pendingQuantity < 20) { Text("+") }
            }
            Button(onClick = {
                bump(pendingFood.name, pendingQuantity)
                selectedFoodName = ""; pendingQuantity = 1
            }, modifier = Modifier.fillMaxWidth()) { Text("CONFIRMO QUE SÍ LO CONSUMÍ") }
            TextButton(onClick = { selectedFoodName = ""; pendingQuantity = 1 }, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
        }
    }
}

// ---------- Historial, analítica y calendario ----------
@Composable
fun Progreso(store: Store, prof: Profile) {
    val historySnapshot = store.get("training_history")
    val lifecycleSnapshot = store.get("session_lifecycle")
    val events = remember(historySnapshot) { AnalyticsEngine.decode(historySnapshot) }
    val lifecycle = remember(lifecycleSnapshot) { AnalyticsEngine.decodeLifecycle(lifecycleSnapshot) }
    val recentStart = remember(today()) {
        val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -6); fmtDate(c)
    }
    val week = AnalyticsEngine.summarize(events, recentStart, lifecycle)
    val all = AnalyticsEngine.summarize(events, lifecycle = lifecycle)
    val todayCalendar = Calendar.getInstance()
    val todayDow = todayCalendar.get(Calendar.DAY_OF_WEEK)
    val dayNames = mapOf(
        Calendar.SUNDAY to "DOM", Calendar.MONDAY to "LUN", Calendar.TUESDAY to "MAR",
        Calendar.WEDNESDAY to "MIÉ", Calendar.THURSDAY to "JUE", Calendar.FRIDAY to "VIE",
        Calendar.SATURDAY to "SÁB"
    )
    var savedReplanDate by remember { mutableStateOf(store.get("replanned_date")) }
    var savedReplanRoutine by remember { mutableStateOf(store.get("replanned_routine")) }
    val nextPlan = remember(today(), prof.daysPerWeek, events.size) {
        val candidate = todayCalendar.clone() as Calendar
        var found: Pair<String, String>? = null
        for (offset in 1..14) {
            candidate.add(Calendar.DAY_OF_YEAR, 1)
            val code = TrainingCalendarEngine.routineFor(prof.daysPerWeek, candidate.get(Calendar.DAY_OF_WEEK))
            val date = fmtDate(candidate)
            if (code != null && date !in store.getSet("days")) {
                found = date to code
                break
            }
        }
        found
    }
    Page {
        Title("CENTRO DE RENDIMIENTO")
        Text("Solo se cuentan registros guardados. Las repeticiones limpias se separan de las que tuvieron compensaciones o dolor.", color = Color.Gray)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = CARD)) {
                Column(Modifier.padding(12.dp)) { Text("SESIONES · 7 DÍAS", color = Color.Gray, fontSize = 12.sp); Text("${week.sessionCount}", fontSize = 30.sp, fontWeight = FontWeight.Black, color = ORANGE) }
            }
            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = CARD)) {
                Column(Modifier.padding(12.dp)) { Text("REPS LIMPIAS", color = Color.Gray, fontSize = 12.sp); Text("${week.validReps}", fontSize = 30.sp, fontWeight = FontWeight.Black, color = ORANGE) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = CARD)) {
                Column(Modifier.padding(12.dp)) { Text("SERIES REGISTRADAS", color = Color.Gray, fontSize = 12.sp); Text("${week.setCount}", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
            }
            Card(modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = CARD)) {
                Column(Modifier.padding(12.dp)) { Text("ALERTAS DE DOLOR", color = Color.Gray, fontSize = 12.sp); Text("${week.painFlags}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = if (week.painFlags > 0) ORANGE else Color.White) }
            }
        }
        Text(
            "ESTADO DE SESIONES · 7 DÍAS", color = ORANGE, fontWeight = FontWeight.Black,
            modifier = Modifier.padding(top = 12.dp, bottom = 5.dp)
        )
        Text(
            "Completas: ${week.completedSessionCount}   ·   Parciales: ${week.partialSessionCount}   ·   Detenidas: ${week.stoppedSessionCount}",
            fontWeight = FontWeight.Bold
        )
        Text("Las sesiones detenidas por dolor o por tiempo también cuentan como parciales; la cifra de detenidas las identifica dentro de ese grupo.", color = Color.Gray, fontSize = 11.sp)
        if (week.unclassifiedSessionCount > 0) Text(
            "${week.unclassifiedSessionCount} sesión(es) antiguas no tienen estado de cierre guardado; se conservan como historial sin clasificarlas retroactivamente.",
            color = Color.Gray, fontSize = 12.sp
        )
        Title("REPETICIONES LIMPIAS · ÚLTIMOS 7 DÍAS")
        Text("Suma las repeticiones que registraste como controladas y sin dolor en cada día. No es peso levantado ni volumen muscular medido.", color = Color.Gray, fontSize = 13.sp)
        val dayTotals = (6 downTo 0).map { offset ->
            val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -offset)
            val date = fmtDate(c)
            val count = events.filter { it.date == date && it.technique == TechniqueStatus.CLEAN && !it.pain }.sumOf { it.actualReps }
            date to count
        }
        val maxReps = (dayTotals.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
        dayTotals.forEach { (date, reps) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(date.takeLast(5), modifier = Modifier.width(54.dp), color = Color.Gray)
                LinearProgressIndicator(
                    progress = reps.toFloat() / maxReps,
                    modifier = Modifier.weight(1f).height(10.dp), color = ORANGE, trackColor = TRACK
                )
                Text("$reps", modifier = Modifier.width(42.dp), textAlign = TextAlign.End, fontWeight = FontWeight.Bold)
            }
        }
        Title("RENDIMIENTO POR EJERCICIO")
        if (all.byExercise.isEmpty()) {
            Box2 { Text("Todavía no hay sesiones registradas. Completa una misión para comenzar tu historial.") }
        } else {
            all.byExercise.forEach { (name, reps) ->
                val decision = store.get("progression_$name").substringBefore('|')
                Box2 {
                    Text(name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("$reps repeticiones técnicamente limpias", color = ORANGE)
                    if (decision.isNotBlank()) Text("Última revisión del motor: $decision", color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
        Title("CALENDARIO OPERATIVO")
        Text("Frecuencia elegida: ${prof.daysPerWeek} días por semana. El rango de fuerza no cambia esta frecuencia.", color = Color.Gray)
        val weekPlan = TrainingCalendarEngine.week(todayDow, prof.daysPerWeek)
        weekPlan.forEach { day ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(dayNames[day.dayOfWeek] ?: "DÍA", color = ORANGE, fontWeight = FontWeight.Black, modifier = Modifier.width(48.dp))
                Text(day.label)
            }
        }
        if (nextPlan != null) {
            Text("SIGUIENTE SESIÓN PROGRAMADA", color = ORANGE, fontWeight = FontWeight.Black)
            Text("${nextPlan.first} · ${ROUTINES.getValue(nextPlan.second).first}", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = {
            nextPlan?.let { (date, code) ->
                store.put("replanned_date", date)
                store.put("replanned_routine", code)
                savedReplanDate = date
                savedReplanRoutine = code
            }
        }, modifier = Modifier.fillMaxWidth(), enabled = nextPlan != null) {
            Text("GUARDAR RECORDATORIO DE LA PRÓXIMA SESIÓN")
        }
        if (savedReplanDate.isNotBlank() && savedReplanRoutine in ROUTINES.keys) {
            Text("Recordatorio guardado: $savedReplanDate · ${ROUTINES.getValue(savedReplanRoutine).first}.", color = ORANGE)
        }
        Text("Esta fecha sale del calendario semanal (por ejemplo, lunes/miércoles/viernes). Guardar el recordatorio no reprograma automáticamente una sesión perdida. La recuperación se revisa antes de entrenar.", color = Color.Gray, fontSize = 12.sp)
        Text("Las barras muestran repeticiones limpias confirmadas manualmente; no son mediciones de cámara.", color = Color.Gray, fontSize = 12.sp)
    }
}

// ---------- Guía de raciones ----------
@Composable
fun Guia(prof: Profile) {
    val t = targets(prof)
    val palmas = (t.prot / 25.0).roundToInt()
    val punos = (t.carb / 40.0).roundToInt()
    val pulgares = (t.fat / 14.0).roundToInt()
    Page {
        Title("TU RACIÓN DIARIA")
        Box2 {
            Text("${t.kcal} kcal al día", fontSize = 28.sp, fontWeight = FontWeight.Black, color = ORANGE)
            Text(
                "Es una estimación inicial según tu peso, edad, actividad diaria y objetivo (${GOALS[prof.goal].lowercase()}). " +
                    "No es una medición exacta: contrástala con la tendencia de peso, energía y rendimiento. Aquí no pesas nada: usas tu mano y tazas."
            )
        }
        Title("LAS TRES MEDIDAS")
        Box2 {
            Text("🖐 PROTEÍNA: $palmas palmas al día (${t.prot} g)", fontWeight = FontWeight.Black)
            Text("1 palma ≈ 3 huevos, o 1 presa de pollo, o 1 filete del tamaño de tu mano, o 1 lata de atún.")
            Text("Rango de referencia: 1,4–2,0 g/kg/día; esta pantalla usa 1,6 g/kg como punto inicial, no como obligación rígida.", color = Color.Gray)
            Text("Sirve para construir y reparar músculo.", color = Color.Gray)
        }
        Box2 {
            Text("✊ CARBOHIDRATOS: $punos puños al día (${t.carb} g)", fontWeight = FontWeight.Black)
            Text("1 puño ≈ 1 taza de arroz o pasta cocida, o 1 papa mediana, o 2 tortillas.")
            Text("Son tu gasolina: te dan fuerza para entrenar.", color = Color.Gray)
        }
        Box2 {
            Text("👍 GRASAS: $pulgares pulgares al día (${t.fat} g)", fontWeight = FontWeight.Black)
            Text("1 pulgar ≈ 1 cucharada de aceite, o 1 puñado de maní, o ½ aguacate.")
            Text("Ayudan a tus hormonas y te dejan satisfecho.", color = Color.Gray)
        }
        Title("CÓMO REPARTIRLO")
        Box2 {
            Text("Si comes 4 veces al día, cada comida lleva más o menos:")
            Text(
                "${(palmas / 4.0).roundToInt().coerceAtLeast(1)} palmas · ${(punos / 4.0).roundToInt().coerceAtLeast(1)} puños · " +
                    "${(pulgares / 4.0).roundToInt().coerceAtLeast(1)} pulgar(es)",
                fontWeight = FontWeight.Bold
            )
            Text("Más verduras y fruta, las que quieras.", color = Color.Gray)
        }
        Title("EL TRUEQUE (PARA AHORRAR)")
        Box2 {
            listOf(
                "Pechuga → muslo o cadera de pollo: más barato y con más sabor.",
                "150 g de pollo → 3 huevos, o 1 lata pequeña de atún.",
                "Carne → lentejas o frijoles con arroz: proteína barata y completa.",
                "Arroz → papa, yuca o plátano cocido.",
                "Gaseosa o jugo con azúcar → agua o café negro.",
                "Mancuernas → botellas con arena en una bolsa bien amarrada."
            ).forEach { Text("• $it", modifier = Modifier.padding(vertical = 3.dp)) }
        }
        Title("CÁMARA ASISTIDA · DESARROLLO PENDIENTE")
        Box2 {
            Text("La cámara será opcional. Esta versión no analiza postura ni cuenta repeticiones automáticamente; usa el registro manual y no atribuyas precisión a una función que aún no está certificada.", color = Color.Gray)
        }
        Title("BEBIDAS")
        Box2 {
            Text("Ajusta el agua al calor, sudor y sed; no necesitas forzar una cifra idéntica todos los días. El café negro y el agua aportan pocas o ninguna caloría.")
            Text("La gaseosa y el jugo con azúcar suman 100 a 120 kcal por vaso sin darte proteína: mejor evitarlos.", color = Color.Gray)
        }
    }
}

@Composable
fun Perfil(prof: Profile, go: (String) -> Unit, onReset: () -> Unit) {
    var showResetDialog by remember { mutableStateOf(false) }
    Page {
        Title("PERFIL")
        Box2 {
            Text(prof.alias, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text("Frecuencia: ${prof.daysPerWeek} días · Actividad diaria: ${listOf("baja", "ligera", "moderada")[prof.activity.coerceIn(0, 2)]}", color = ORANGE, fontWeight = FontWeight.Bold)
            Text("${prof.age} años · ${prof.w} kg · ${prof.h} cm · ${if (prof.male) "hombre" else "mujer"}")
            Text("Objetivo: ${GOALS[prof.goal].lowercase()}")
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { go("ficha") }, modifier = Modifier.fillMaxWidth()) { Text("Actualizar mis datos") }
        OutlinedButton(onClick = { go("pruebas") }, modifier = Modifier.fillMaxWidth()) { Text("Repetir evaluación física") }
        Text("Repetir la evaluación conserva tu perfil y el historial. Usa el reinicio completo solo cuando quieras borrar todos los datos locales y volver a la inducción.", color = Color.Gray, modifier = Modifier.padding(top = 16.dp))
        OutlinedButton(onClick = { showResetDialog = true }, modifier = Modifier.fillMaxWidth()) { Text("REINICIAR CUARTEL DESDE CERO", color = ORANGE) }
    }
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("¿Reiniciar CUARTEL desde cero?") },
            text = { Text("Esta acción elimina perfil, evaluaciones, sesiones, progresión, calendario y registros de alimentación guardados en este teléfono. No se puede deshacer. La aplicación volverá a la inducción inicial.") },
            confirmButton = {
                TextButton(onClick = { showResetDialog = false; onReset() }) { Text("BORRAR Y REINICIAR", color = ORANGE) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("CANCELAR") }
            }
        )
    }
}
