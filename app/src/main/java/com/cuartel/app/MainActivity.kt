package com.cuartel.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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

@Composable
fun Title(t: String) = Text(
    t, fontSize = 22.sp, fontWeight = FontWeight.Black, color = ORANGE,
    modifier = Modifier.padding(vertical = 8.dp)
)

@Composable
fun Box2(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CARD),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    ) { Column(Modifier.padding(14.dp), content = content) }
}

@Composable
fun Opt(label: String, sel: Boolean, onClick: () -> Unit) {
    if (sel) Button(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(label) }
    else OutlinedButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(label) }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val store = remember { Store(ctx) }
    var tab by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf("home") }
    var rk by remember { mutableStateOf(todayRoutine()) }
    var total by remember { mutableIntStateOf(0) }
    var msgs by remember { mutableStateOf(listOf<String>()) }

    Scaffold(
        containerColor = BG,
        bottomBar = {
            if (screen != "exec") NavigationBar(containerColor = Color(0xFF151515)) {
                listOf("🎯" to "Misión", "🍽" to "Ración", "🛒" to "Mercado", "📋" to "Menús")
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
                    "home" -> Home(store, rk, { rk = it }) { screen = "brief" }
                    "brief" -> Brief(rk, store, { screen = "home" }) { screen = "exec" }
                    "exec" -> Exec(ROUTINES.getValue(rk).second, store) { t, m ->
                        total = t; msgs = m; screen = "debrief"
                    }
                    else -> Debrief(total, msgs) { feel ->
                        store.putSet("days", store.getSet("days") + today())
                        store.put("feel_" + today(), feel.toString())
                        screen = "home"
                    }
                }
                1 -> Racion()
                2 -> Mercado(store)
                else -> Menus(store)
            }
        }
    }
}

@Composable
fun Home(store: Store, rk: String, onPick: (String) -> Unit, onStart: () -> Unit) {
    val days = store.getSet("days")
    val week = remember {
        (6 downTo 0).map { i ->
            val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -i)
            fmtDate(c) to "DLMMJVS"[c.get(Calendar.DAY_OF_WEEK) - 1].toString()
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("TABLERO DE OPERACIONES", fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text("Hoy es buen día para entrenar adentro.", color = Color.Gray)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth().height(130.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Text(
                "INICIAR MISIÓN\n${ROUTINES.getValue(rk).first}",
                fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    Box(
                        Modifier.width(26.dp).height(if (on) 50.dp else 8.dp)
                            .background(if (on) ORANGE else Color(0xFF444444))
                    )
                    Text(l, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Misiones cumplidas: ${days.size}", fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Brief(rk: String, store: Store, onBack: () -> Unit, onGo: () -> Unit) {
    val (title, names) = ROUTINES.getValue(rk)
    val exs = names.map { n -> EXS.first { it.name == n } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Title("BRIEFING: $title")
        exs.forEach { ex ->
            val p = Prog.dec(store.get("p_" + ex.name))
            Box2 {
                Text(ex.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${p.sets} series x ${p.reps} reps · descanso ${p.rest} s · ${LEVELS[p.level]}", color = ORANGE)
                Text(ex.levels[p.level])
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Necesitas: " + exs.map { it.equip }.distinct().joinToString(", "), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onGo, modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Text("¡A COMBATE!", fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Volver") }
    }
}

@Composable
fun Exec(names: List<String>, store: Store, onFinish: (Int, List<String>) -> Unit) {
    var ei by remember { mutableIntStateOf(0) }
    var si by remember { mutableIntStateOf(1) }
    var rest by remember { mutableIntStateOf(0) }
    var restTotal by remember { mutableIntStateOf(1) }
    var failed by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var total by remember { mutableIntStateOf(0) }
    val msgs = remember { mutableStateListOf<String>() }

    val ex = EXS.first { it.name == names[ei] }
    val prog = Prog.dec(store.get("p_" + ex.name))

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

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Ejercicio ${ei + 1}/${names.size}", color = Color.Gray)
        Text(ex.name.uppercase(), fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
        Text("${LEVELS[prog.level]}: ${ex.levels[prog.level]}", color = ORANGE, textAlign = TextAlign.Center)
        Text(ex.how, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        Text("⚠ ${ex.mistake}", fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center)
        Text(
            if (prog.tempo == 1) "Tempo 3-1-1" else "Tempo normal",
            fontSize = 13.sp, color = Color.Gray
        )

        Spacer(Modifier.height(16.dp))
        Box(Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = if (rest > 0) rest.toFloat() / restTotal else 1f,
                modifier = Modifier.fillMaxSize(), strokeWidth = 14.dp,
                color = if (rest > 0) ORANGE else Color(0xFF6B8E23),
                trackColor = Color(0xFF333333)
            )
            if (rest > 0) Text("$rest s", fontSize = 56.sp, fontWeight = FontWeight.Black)
            else Text(
                "SERIE $si/${prog.sets}\n${prog.reps} reps",
                fontSize = 28.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(10.dp))
        if (rest > 0) {
            Text(TIPS[(ei * 3 + si) % TIPS.size], textAlign = TextAlign.Center, color = ORANGE)
            TextButton(onClick = { rest = 0 }) { Text("Saltar descanso") }
        } else Spacer(Modifier.height(48.dp))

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
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Title("DEBRIEFING")
        Text("Hoy completaste $total repeticiones.", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (msgs.any { !it.contains("mantén") }) Text("🏅 ¡Progresión desbloqueada!", fontSize = 18.sp, color = ORANGE)
        Spacer(Modifier.height(8.dp))
        msgs.forEach { Text("• $it") }
        Spacer(Modifier.height(16.dp))
        Text("¿Cómo te sentiste hoy?", fontSize = 18.sp)
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            listOf("😫", "😕", "😐", "🙂", "💪").forEachIndexed { i, em ->
                TextButton(onClick = { feel = i + 1 }) {
                    Text(em, fontSize = if (feel == i + 1) 40.sp else 28.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = { onDone(feel) }, modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Text("FINALIZAR MISIÓN", fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun Racion() {
    var w by remember { mutableStateOf("") }
    var h by remember { mutableStateOf("") }
    var a by remember { mutableStateOf("") }
    var male by remember { mutableStateOf(true) }
    var lvl by remember { mutableIntStateOf(1) }
    var goal by remember { mutableIntStateOf(2) }
    val numKb = KeyboardOptions(keyboardType = KeyboardType.Number)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Title("LA CARTILLA DE RACIONES")
        Box2 {
            Text("🖐 1 PALMA de proteína: carne, huevo, pollo, atún.")
            Text("✊ 1 PUÑO de carbohidratos: arroz, papa, plátano.")
            Text("👍 1 PULGAR de grasas: aceite, maní.")
            Text("🥦 Verduras: todas las que quieras.", color = Color.Gray)
        }
        Title("CALCULA TU META")
        OutlinedTextField(w, { w = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Peso (kg)") },
            singleLine = true, keyboardOptions = numKb, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(h, { h = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Altura (cm)") },
            singleLine = true, keyboardOptions = numKb, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(a, { a = it.filter { c -> c.isDigit() } }, label = { Text("Edad") },
            singleLine = true, keyboardOptions = numKb, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Opt("Hombre", male) { male = true }; Opt("Mujer", !male) { male = false }
        }
        Text("Actividad", modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LEVELS.forEachIndexed { i, l -> Opt(l, lvl == i) { lvl = i } }
        }
        Text("Objetivo", modifier = Modifier.padding(top = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Perder grasa", "Ganar masa", "Recomp.").forEachIndexed { i, l -> Opt(l, goal == i) { goal = i } }
        }
        val wk = w.toDoubleOrNull(); val hc = h.toDoubleOrNull(); val ag = a.toIntOrNull()
        if (wk != null && hc != null && ag != null) {
            val bmr = 10 * wk + 6.25 * hc - 5 * ag + (if (male) 5 else -161)
            val tdee = bmr * listOf(1.4, 1.55, 1.725)[lvl]
            val kcal = (tdee + listOf(-400.0, 350.0, 0.0)[goal]).roundToInt()
            val prot = (2 * wk).roundToInt()
            val fat = (kcal * 0.25 / 9).roundToInt()
            val carb = ((kcal - prot * 4 - fat * 9) / 4).coerceAtLeast(0)
            Spacer(Modifier.height(12.dp))
            Box2 {
                Text("$kcal kcal al día", fontSize = 24.sp, fontWeight = FontWeight.Black, color = ORANGE)
                Text("Proteína ${prot} g · Carbos ${carb} g · Grasas ${fat} g")
                Text(
                    "≈ ${(prot / 25.0).roundToInt()} palmas · ${(carb / 30.0).roundToInt()} puños · ${(fat / 10.0).roundToInt()} pulgares al día (aproximado)",
                    color = Color.Gray
                )
            }
        }
    }
}

@Composable
fun Mercado(store: Store) {
    var checked by remember { mutableStateOf(store.getSet("shop")) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Title("EL MERCADO")
        Text("Lista de la semana. Marca lo que ya compraste.", color = Color.Gray)
        SHOP.forEach { item ->
            val on = item in checked
            Row(
                Modifier.fillMaxWidth().clickable {
                    checked = if (on) checked - item else checked + item
                    store.putSet("shop", checked)
                }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = on, onCheckedChange = null)
                Spacer(Modifier.width(10.dp))
                Text(item, fontSize = 17.sp, color = if (on) Color.Gray else Color.White)
            }
        }
        TextButton(onClick = { checked = emptySet(); store.putSet("shop", checked) }) { Text("Reiniciar lista") }
    }
}

@Composable
fun Menus(store: Store) {
    var mi by remember { mutableIntStateOf(0) }
    var done by remember { mutableStateOf(store.getSet("d:" + today())) }
    val (title, sub, meals) = MENUS[mi]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Title("DIARIO DE COMBATE")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Opt("Entreno", mi == 0) { mi = 0 }
            Opt("Descanso", mi == 1) { mi = 1 }
            Opt("Emergencia", mi == 2) { mi = 2 }
        }
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
        Text(sub, color = Color.Gray)
        meals.forEach { (m, desc) ->
            val key = "m$mi:$m"
            Box2 {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = key in done, onCheckedChange = {
                        done = if (key in done) done - key else done + key
                        store.putSet("d:" + today(), done)
                    })
                    Text(m, fontWeight = FontWeight.Bold, color = ORANGE)
                }
                Text(desc)
            }
        }
        Title("EL TRUEQUE")
        Box2 { SWAPS.forEach { Text("• $it", modifier = Modifier.padding(vertical = 3.dp)) } }
    }
}
