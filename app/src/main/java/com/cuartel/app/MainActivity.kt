package com.cuartel.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import java.util.Calendar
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
    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
)

@Composable
fun Box2(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CARD),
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
    LinearProgressIndicator(
        progress = if (target > 0) (value.toFloat() / target).coerceIn(0f, 1f) else 0f,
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
        "resultado" -> Resultado(store) { store.put("onboarded", "1"); go("done") }
        else -> Main(store) { go(it) }
    }
}

@Composable
fun Intro(onDone: () -> Unit) {
    var i by remember { mutableIntStateOf(0) }
    val slides = listOf(
        Triple("🪖", "BIENVENIDO AL CUARTEL", "No necesitas gimnasio, ni suplementos, ni mucha plata. Necesitas una silla, una pared, algo pesado y ganas."),
        Triple("🎯", "TU MISIÓN", "Entrenar en casa con lo que tengas y comer bien con lo que hay en el mercado. Todo funciona sin internet."),
        Triple("📋", "PRIMERO, TE EVALUAMOS", "Te haremos unas preguntas y 3 pruebas físicas para saber tu nivel: Recluta, Guerrero o Comando. Desde ahí empezamos a subir.")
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
    var goal by remember { mutableIntStateOf(store.get("goal", "2").toIntOrNull() ?: 2) }
    val ok = alias.isNotBlank() && age.toIntOrNull() != null && w.toDoubleOrNull() != null && h.toDoubleOrNull() != null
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
        Spacer(Modifier.height(16.dp))
        Button(
            enabled = ok, modifier = Modifier.fillMaxWidth().height(56.dp),
            onClick = {
                store.put("alias", alias.trim()); store.put("age", age); store.put("w", w); store.put("h", h)
                store.put("male", if (male) "1" else "0"); store.put("goal", goal.toString())
                onDone()
            }
        ) { Text("CONTINUAR", fontWeight = FontWeight.Black) }
    }
}

@Composable
fun Pruebas(store: Store, onDone: () -> Unit) {
    var push by remember { mutableStateOf("") }
    var squat by remember { mutableStateOf("") }
    var plank by remember { mutableStateOf("") }
    val ok = push.isNotEmpty() && squat.isNotEmpty() && plank.isNotEmpty()
    Page {
        Title("PRUEBAS DE RECLUTAMIENTO")
        Text("Haz cada prueba con buena técnica, descansa 2 minutos entre una y otra. Si no puedes hacer ninguna repetición, escribe 0.", color = Color.Gray)
        Box2 {
            Text("1. Flexiones seguidas", fontWeight = FontWeight.Bold)
            Text("En el suelo, cuerpo recto, el pecho casi toca el piso. Cuenta hasta que no puedas más sin romper la postura.")
            Field("Flexiones", push) { push = it.filter { c -> c.isDigit() } }
        }
        Box2 {
            Text("2. Sentadillas seguidas", fontWeight = FontWeight.Bold)
            Text("Pies al ancho de los hombros, baja hasta que los muslos queden paralelos al piso.")
            Field("Sentadillas", squat) { squat = it.filter { c -> c.isDigit() } }
        }
        Box2 {
            Text("3. Plancha", fontWeight = FontWeight.Bold)
            Text("Apoyado en antebrazos y puntas de los pies, cuerpo recto. Mide con el cronómetro del celular cuánto aguantas.")
            Field("Segundos", plank) { plank = it.filter { c -> c.isDigit() } }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            enabled = ok, modifier = Modifier.fillMaxWidth().height(56.dp),
            onClick = {
                store.put("level", levelFrom(push.toInt(), squat.toInt(), plank.toInt()).toString())
                onDone()
            }
        ) { Text("VER MI NIVEL", fontWeight = FontWeight.Black) }
    }
}

@Composable
fun Resultado(store: Store, onDone: () -> Unit) {
    val p = loadProfile(store)
    val t = targets(p)
    val days = listOf(3, 4, 5)[p.level]
    val story = listOf(
        "Todos empezamos aquí. Tu misión: construir base y buena técnica. Si eres constante, subirás de nivel muy rápido.",
        "Ya tienes una base sólida. Vamos a subirte el volumen y a pulir la técnica.",
        "Estás por encima del promedio. Prepárate para variantes difíciles y descansos cortos."
    )[p.level]
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("TU NIVEL", color = Color.Gray)
        Text(LEVELS[p.level].uppercase(), fontSize = 44.sp, fontWeight = FontWeight.Black, color = ORANGE)
        Spacer(Modifier.height(12.dp))
        Text(story, textAlign = TextAlign.Center, fontSize = 17.sp)
        Spacer(Modifier.height(16.dp))
        Box2 {
            Text("Tu plan: $days días de entrenamiento por semana.")
            Text("Tu meta de comida: ${t.kcal} kcal y ${t.prot} g de proteína al día.")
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
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    val planned = routineFor(prof.level, dow)
    var tab by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf("home") }
    var rk by remember { mutableStateOf(planned ?: "A") }
    var total by remember { mutableIntStateOf(0) }
    var msgs by remember { mutableStateOf(listOf<String>()) }

    Scaffold(
        containerColor = BG,
        bottomBar = {
            if (screen != "exec") NavigationBar(containerColor = Color(0xFF111311)) {
                listOf("🎯" to "Misión", "🍽" to "Hoy", "📖" to "Guía", "👤" to "Perfil")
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
                    "home" -> Home(store, prof, rk, planned, { rk = it }) { screen = "brief" }
                    "brief" -> Brief(rk, store, prof, { screen = "home" }) { screen = "exec" }
                    "exec" -> Exec(ROUTINES.getValue(rk).second, store, prof) { t, m ->
                        total = t; msgs = m; screen = "debrief"
                    }
                    else -> Debrief(total, msgs) { feel ->
                        store.putSet("days", store.getSet("days") + today())
                        store.put("feel_" + today(), feel.toString())
                        screen = "home"
                    }
                }
                1 -> Hoy(store, prof, planned != null)
                2 -> Guia(prof)
                else -> Perfil(prof, go)
            }
        }
    }
}

@Composable
fun Home(store: Store, prof: Profile, rk: String, planned: String?, onPick: (String) -> Unit, onStart: () -> Unit) {
    val days = store.getSet("days")
    val doneToday = today() in days
    val week = remember {
        (6 downTo 0).map { i ->
            val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -i)
            fmtDate(c) to "DLMMJVS"[c.get(Calendar.DAY_OF_WEEK) - 1].toString()
        }
    }
    Page {
        Text("Buenas, ${prof.alias}", fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text("NIVEL ${LEVELS[prof.level].uppercase()}", color = ORANGE, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        Box2 {
            Text(
                when {
                    doneToday -> "✅ Misión de hoy cumplida. ¡Buen trabajo!"
                    planned != null -> "💪 Hoy es día de entrenamiento: ${ROUTINES.getValue(planned).first}"
                    else -> "😴 Hoy toca descanso. Tu cuerpo crece mientras descansas."
                },
                fontSize = 17.sp
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onStart, modifier = Modifier.fillMaxWidth().height(110.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Text(
                (if (planned == null) "ENTRENAR IGUAL\n" else "INICIAR MISIÓN\n") + ROUTINES.getValue(rk).first,
                fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
            )
        }
        Row(
            Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Rutina:")
            ROUTINES.forEach { (k, v) -> Opt(v.first, rk == k) { onPick(k) } }
        }
        Title("ESTA SEMANA")
        Row(
            Modifier.fillMaxWidth().height(80.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom
        ) {
            week.forEach { (d, l) ->
                val on = d in days
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(26.dp).height(if (on) 50.dp else 8.dp).background(if (on) ORANGE else TRACK))
                    Text(l, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Misiones cumplidas: ${days.size}", fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Brief(rk: String, store: Store, prof: Profile, onBack: () -> Unit, onGo: () -> Unit) {
    val (title, names) = ROUTINES.getValue(rk)
    val exs = names.map { n -> EXS.first { it.name == n } }
    Page {
        Title("BRIEFING: $title")
        exs.forEach { ex ->
            val p = progOf(store, ex.name, prof.level)
            Box2 {
                Text(ex.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${p.sets} series x ${p.reps} reps · descanso ${p.rest} s · ${LEVELS[p.level]}", color = ORANGE)
                Text(ex.levels[p.level])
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
fun Exec(names: List<String>, store: Store, prof: Profile, onFinish: (Int, List<String>) -> Unit) {
    var ei by remember { mutableIntStateOf(0) }
    var si by remember { mutableIntStateOf(1) }
    var rest by remember { mutableIntStateOf(0) }
    var restTotal by remember { mutableIntStateOf(1) }
    var failed by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var total by remember { mutableIntStateOf(0) }
    val msgs = remember { mutableStateListOf<String>() }

    val ex = EXS.first { it.name == names[ei] }
    val prog = progOf(store, ex.name, prof.level)

    LaunchedEffect(rest > 0) {
        while (rest > 0) { delay(1000); rest-- }
    }

    fun finishSet(fail: Boolean) {
        if (fail) failed = true else total += prog.reps
        if (si >= prog.sets) asking = true
        else { si++; rest = prog.rest; restTotal = prog.rest }
    }

    fun answerRir(rir: Int) {
        asking = false
        if (!failed && rir >= 3) {
            val (np, m) = progress(prog)
            store.put("p_" + ex.name, np.enc())
            msgs.add("${ex.name}: $m")
        } else msgs.add("${ex.name}: mantén la carga")
        failed = false
        if (ei + 1 >= names.size) onFinish(total, msgs.toList())
        else { ei++; si = 1; rest = 0 }
    }

    Page {
        Text("Ejercicio ${ei + 1} de ${names.size}", color = Color.Gray, modifier = Modifier.align(Alignment.CenterHorizontally))
        Text(
            ex.name.uppercase(), fontSize = 26.sp, fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        Text(
            "${LEVELS[prog.level]}: ${ex.levels[prog.level]}", color = ORANGE,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
        Box2 {
            ExAnim(ex.name, Modifier.fillMaxWidth(0.85f).align(Alignment.CenterHorizontally))
            ex.steps.forEachIndexed { i, s -> Text("${i + 1}. $s", modifier = Modifier.padding(top = 4.dp)) }
            Text("⚠ ${ex.mistake}", color = Color.Gray, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            Text(if (prog.tempo == 1) "Tempo 3-1-1" else "Tempo normal", color = Color.Gray, fontSize = 13.sp)
        }

        Box(Modifier.size(190.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = if (rest > 0) rest.toFloat() / restTotal else 1f,
                modifier = Modifier.fillMaxSize(), strokeWidth = 12.dp,
                color = if (rest > 0) ORANGE else OLIVE, trackColor = TRACK
            )
            if (rest > 0) Text("$rest s", fontSize = 48.sp, fontWeight = FontWeight.Black)
            else Text(
                "SERIE $si/${prog.sets}\n${prog.reps} reps",
                fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
            )
        }
        if (rest > 0) {
            Text(
                TIPS[(ei * 3 + si) % TIPS.size], textAlign = TextAlign.Center, color = ORANGE,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            TextButton(onClick = { rest = 0 }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Saltar descanso") }
        } else Spacer(Modifier.height(24.dp))

        Button(
            onClick = { finishSet(false) }, enabled = rest == 0,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            colors = ButtonDefaults.buttonColors(containerColor = OLIVE, contentColor = Color.White)
        ) { Text("COMPLETAR SERIE", fontSize = 20.sp, fontWeight = FontWeight.Black) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = { finishSet(true) }, enabled = rest == 0,
            modifier = Modifier.fillMaxWidth().height(56.dp)
        ) { Text("FALLÉ / NO PUEDO", fontSize = 18.sp) }
    }

    if (asking) AlertDialog(
        onDismissRequest = {},
        title = { Text("¿Cuántas repeticiones te sobraban?") },
        text = { Text("Sé honesto, guerrillero. Con 3 o más, subes de nivel.") },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { answerRir(0) }, modifier = Modifier.fillMaxWidth()) { Text("0-1 (al límite)") }
                Button(onClick = { answerRir(2) }, modifier = Modifier.fillMaxWidth()) { Text("2") }
                Button(onClick = { answerRir(3) }, modifier = Modifier.fillMaxWidth()) { Text("3 o más (me sobró)") }
            }
        }
    )
}

@Composable
fun Debrief(total: Int, msgs: List<String>, onDone: (Int) -> Unit) {
    var feel by remember { mutableIntStateOf(0) }
    Page {
        Title("DEBRIEFING")
        Text("Hoy completaste $total repeticiones.", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (msgs.any { !it.contains("mantén") }) Text("🏅 ¡Progresión desbloqueada!", fontSize = 18.sp, color = ORANGE)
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
            Text("FINALIZAR MISIÓN", fontSize = 18.sp, fontWeight = FontWeight.Black)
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
    val t = if (training) base else base.copy(kcal = (base.kcal * 0.92).roundToInt())
    var log by remember { mutableStateOf(parseLog(store.get("log:" + today()))) }
    var eaten by remember { mutableStateOf(store.getSet("meals:" + today())) }
    var shift by remember { mutableIntStateOf(0) }
    var emergency by remember { mutableStateOf(false) }
    var cat by remember { mutableIntStateOf(0) }

    fun bump(name: String, d: Int) {
        val n = ((log[name] ?: 0) + d).coerceAtLeast(0)
        log = log + (name to n)
        store.put("log:" + today(), encLog(log))
    }

    val doy = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val menu = when {
        emergency -> MENU_EMERG
        training -> MENUS_TRAIN[(doy + shift) % MENUS_TRAIN.size]
        else -> MENUS_REST[(doy + shift) % MENUS_REST.size]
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
            if (training) "Come bien para rendir y recuperarte. Tu meta es la de siempre."
            else "Mismo nivel de proteína, un poco menos de energía.",
            color = Color.Gray
        )
        Box2 {
            Text("LO QUE LLEVAS HOY", fontWeight = FontWeight.Black)
            Bar("Energía", kcal, t.kcal, "kcal")
            Bar("Proteína", prot, t.prot, "g")
            Bar("Agua", water, 8, "vasos")
        }

        Title("MENÚ SUGERIDO: ${menu.title}")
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
                }) { Text("Lo comí") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { shift++ }) { Text("Otro menú") }
            Opt("Sin presupuesto", emergency) { emergency = !emergency }
        }

        Title("¿COMISTE OTRA COSA?")
        Text("Toca + por cada porción. Los $ indican el costo.", color = Color.Gray)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CATS.forEachIndexed { i, c -> Opt(c, cat == i) { cat = i } }
        }
        FOODS.filter { it.cat == cat }.forEach { f ->
            val q = log[f.name] ?: 0
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.name + "  " + cost(f.cost), fontWeight = FontWeight.Bold)
                    Text("${f.unit} · ${f.kcal} kcal · ${f.prot} g prot", fontSize = 12.sp, color = Color.Gray)
                }
                OutlinedButton(
                    onClick = { bump(f.name, -1) }, enabled = q > 0,
                    contentPadding = PaddingValues(0.dp), modifier = Modifier.size(42.dp)
                ) { Text("−", fontSize = 20.sp) }
                Text("$q", fontSize = 18.sp, textAlign = TextAlign.Center, modifier = Modifier.width(34.dp))
                Button(
                    onClick = { bump(f.name, 1) },
                    contentPadding = PaddingValues(0.dp), modifier = Modifier.size(42.dp)
                ) { Text("+", fontSize = 20.sp) }
            }
        }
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
                "Es la energía que necesitas hoy con tu peso, tu nivel (${LEVELS[prof.level]}) y tu objetivo (${GOALS[prof.goal].lowercase()}). " +
                    "Aquí no pesas nada: usas tu mano y tazas."
            )
        }
        Title("LAS TRES MEDIDAS")
        Box2 {
            Text("🖐 PROTEÍNA: $palmas palmas al día (${t.prot} g)", fontWeight = FontWeight.Black)
            Text("1 palma ≈ 3 huevos, o 1 presa de pollo, o 1 filete del tamaño de tu mano, o 1 lata de atún.")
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
        Title("BEBIDAS")
        Box2 {
            Text("Toma 8 vasos de agua al día. El café negro y el agua son gratis en calorías.")
            Text("La gaseosa y el jugo con azúcar suman 100 a 120 kcal por vaso sin darte proteína: mejor evitarlos.", color = Color.Gray)
        }
    }
}

@Composable
fun Perfil(prof: Profile, go: (String) -> Unit) {
    Page {
        Title("PERFIL")
        Box2 {
            Text(prof.alias, fontSize = 24.sp, fontWeight = FontWeight.Black)
            Text("Nivel: ${LEVELS[prof.level]}", color = ORANGE, fontWeight = FontWeight.Bold)
            Text("${prof.age} años · ${prof.w} kg · ${prof.h} cm · ${if (prof.male) "hombre" else "mujer"}")
            Text("Objetivo: ${GOALS[prof.goal].lowercase()}")
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { go("ficha") }, modifier = Modifier.fillMaxWidth()) { Text("Actualizar mis datos") }
        OutlinedButton(onClick = { go("pruebas") }, modifier = Modifier.fillMaxWidth()) { Text("Repetir las pruebas de nivel") }
        Text(
            "Todo se guarda en tu teléfono. La app no usa internet.",
            color = Color.Gray, modifier = Modifier.padding(top = 16.dp)
        )
    }
}
