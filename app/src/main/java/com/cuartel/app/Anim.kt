package com.cuartel.app

import android.content.Context
import android.graphics.Movie
import android.os.SystemClock
import android.view.View
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

data class Pose(
    val head: Offset, val sh: Offset, val hip: Offset, val el: Offset, val hand: Offset,
    val kn: Offset, val ft: Offset, val kn2: Offset, val ft2: Offset
)

private fun o(x: Number, y: Number) = Offset(x.toFloat(), y.toFloat())
private fun pose(h: Offset, s: Offset, hp: Offset, e: Offset, w: Offset, k: Offset, f: Offset,
                 k2: Offset = k, f2: Offset = f) = Pose(h, s, hp, e, w, k, f, k2, f2)

data class Anim(val a: Pose, val b: Pose, val props: List<List<Int>> = emptyList(), val weight: Boolean = false)

// Coordenadas: ancho 0..100, suelo en y=54. Figura de perfil. Pose A -> Pose B en bucle.
val ANIMS: Map<String, Anim> = mapOf(
    "Plancha" to Anim(
        pose(o(83, 23), o(76, 27), o(44, 29), o(73, 37), o(68, 49), o(22, 31), o(8, 31)),
        pose(o(83, 23), o(76, 27), o(44, 29), o(73, 37), o(68, 49), o(22, 31), o(8, 31))
    ),
    "Flexiones" to Anim(
        pose(o(75, 33), o(66, 36), o(38, 44.7), o(67, 45), o(68, 54), o(22, 49.7), o(8, 54)),
        pose(o(75, 46), o(66, 48), o(38, 51), o(59, 50.5), o(68, 54), o(22, 52.5), o(8, 54))
    ),
    "Fondos de tríceps" to Anim(
        pose(o(32, 19), o(31, 26), o(37, 42), o(30, 32), o(29, 38), o(51, 46), o(62, 54)),
        pose(o(34, 29), o(33, 36), o(39, 50), o(24, 33), o(29, 38), o(52, 48), o(62, 54)),
        listOf(listOf(6, 38, 30, 38), listOf(8, 38, 8, 54), listOf(28, 38, 28, 54))
    ),
    "Flexiones pike" to Anim(
        pose(o(38, 40), o(41, 36), o(58, 24), o(38, 45), o(36, 54), o(66, 39), o(74, 54)),
        pose(o(40, 50), o(45, 46), o(58, 26), o(46, 52), o(36, 54), o(66, 40), o(74, 54))
    ),
    "Flexiones declinadas" to Anim(
        pose(o(18, 33), o(26, 36), o(46, 39), o(25, 45), o(24, 54), o(56, 41), o(66, 43)),
        pose(o(18, 45), o(26, 47), o(46, 45), o(17, 49), o(24, 54), o(56, 44), o(66, 43)),
        listOf(listOf(58, 44, 86, 44), listOf(60, 44, 60, 54), listOf(84, 44, 84, 54))
    ),
    "Sentadilla búlgara" to Anim(
        pose(o(56, 10), o(55, 17), o(54, 30), o(55, 24), o(56, 31), o(58, 42), o(58, 54), o(44, 38), o(36, 43)),
        pose(o(55, 20), o(54, 27), o(54, 40), o(55, 33), o(56, 39), o(64, 43), o(58, 54), o(44, 48), o(36, 43)),
        listOf(listOf(28, 44, 44, 44), listOf(30, 44, 30, 54), listOf(42, 44, 42, 54))
    ),
    "Goblet squat" to Anim(
        pose(o(50, 10), o(50, 17), o(50, 30), o(54, 25), o(55, 19), o(50, 42), o(50, 54)),
        pose(o(50, 22), o(48, 29), o(44, 43), o(54, 36), o(56, 30), o(56, 43), o(54, 54)),
        weight = true
    ),
    "Peso muerto rumano" to Anim(
        pose(o(50, 10), o(50, 17), o(50, 30), o(50, 24), o(51, 32), o(50, 42), o(50, 54)),
        pose(o(55, 25), o(48, 26), o(36, 32), o(49, 34), o(49, 44), o(44, 42), o(46, 54)),
        weight = true
    ),
    "Step-ups" to Anim(
        pose(o(46, 10), o(46, 17), o(46, 30), o(46, 24), o(47, 31), o(56, 37), o(60, 46), o(45, 42), o(44, 54)),
        pose(o(60, 4), o(60, 11), o(60, 24), o(61, 18), o(61, 26), o(60, 35), o(60, 46), o(68, 29), o(64, 38)),
        listOf(listOf(50, 46, 78, 46), listOf(52, 46, 52, 54), listOf(76, 46, 76, 54))
    ),
    "Remo unilateral" to Anim(
        pose(o(38, 25), o(45, 28), o(58, 30), o(46, 38), o(46, 47), o(60, 42), o(62, 54)),
        pose(o(38, 25), o(45, 28), o(58, 30), o(55, 31), o(52, 38), o(60, 42), o(62, 54)),
        listOf(listOf(14, 38, 34, 38), listOf(16, 38, 16, 54), listOf(32, 38, 32, 54), listOf(45, 28, 31, 38)),
        weight = true
    ),
    "Remo con mochila" to Anim(
        pose(o(38, 25), o(45, 28), o(58, 30), o(46, 38), o(46, 47), o(60, 42), o(62, 54)),
        pose(o(38, 25), o(45, 28), o(58, 30), o(55, 31), o(52, 38), o(60, 42), o(62, 54)),
        listOf(listOf(14, 38, 34, 38), listOf(16, 38, 16, 54), listOf(32, 38, 32, 54), listOf(45, 28, 31, 38)),
        weight = true
    ),
    "Zancada atrás asistida" to Anim(
        pose(o(50, 8), o(50, 16), o(50, 30), o(42, 24), o(41, 20), o(44, 42), o(43, 54), o(61, 42), o(68, 54)),
        pose(o(50, 18), o(50, 26), o(50, 39), o(42, 33), o(41, 29), o(42, 48), o(43, 54), o(65, 43), o(68, 54)),
        listOf(listOf(86, 5, 86, 54), listOf(83, 40, 86, 40))
    ),
    "Dead bug" to Anim(
        // En decúbito supino: cabeza a la izquierda, columna estable y piernas elevadas.
        pose(o(18, 35), o(25, 36), o(43, 39), o(21, 25), o(18, 13), o(54, 25), o(54, 13), o(58, 40), o(58, 28)),
        // Brazo contrario y pierna se extienden sin mover el tronco ni la pierna de apoyo.
        pose(o(18, 35), o(25, 36), o(43, 39), o(13, 25), o(5, 13), o(54, 25), o(82, 42), o(58, 40), o(58, 28)),
        listOf(listOf(4, 54, 96, 54), listOf(12, 54, 12, 58), listOf(96, 54, 96, 58))
    ),
    "Remo invertido" to Anim(
        pose(o(64, 48), o(57, 49.5), o(44, 51), o(60, 41), o(62, 34), o(33, 52.5), o(22, 54)),
        pose(o(65, 39), o(58, 40), o(44, 47), o(55, 38), o(62, 34), o(33, 51), o(22, 54)),
        listOf(listOf(58, 32, 98, 32), listOf(58, 33, 98, 33), listOf(58, 34, 98, 34),
            listOf(60, 34, 60, 54), listOf(96, 34, 96, 54))
    ),
    "Curl de bíceps" to Anim(
        pose(o(50, 10), o(50, 17), o(50, 30), o(50, 25), o(50, 34), o(50, 42), o(50, 54)),
        pose(o(50, 10), o(50, 17), o(50, 30), o(50, 25), o(57, 19), o(50, 42), o(50, 54)),
        weight = true
    ),
    "Pájaros inclinados" to Anim(
        pose(o(27, 18), o(34, 25), o(61, 44), o(42, 31), o(45, 43), o(65, 44), o(72, 54)),
        pose(o(27, 18), o(34, 25), o(61, 44), o(27, 11), o(18, 8), o(65, 44), o(72, 54)),
        listOf(listOf(12, 47, 84, 47), listOf(18, 47, 18, 54), listOf(84, 47, 84, 54)),
        weight = true
    ),
    "Press militar" to Anim(
        pose(o(50, 10), o(50, 17), o(50, 30), o(57, 22), o(55, 13), o(50, 42), o(50, 54)),
        pose(o(50, 10), o(50, 17), o(50, 30), o(55, 7), o(54, -3), o(50, 42), o(50, 54)),
        weight = true
    )
)

/**
 * Devuelve la escena que corresponde a la variante real. Las variantes que solo
 * cambian la carga reutilizan el mismo movimiento; las que cambian apoyo/postura
 * cambian también la geometría y los apoyos dibujados.
 */
internal fun variantAnimation(name: String, variation: Int): Anim? {
    val base = ANIMS[name] ?: return null
    val level = variation.coerceIn(0, 2)
    return when (name) {
        "Flexiones" -> when (level) {
            0 -> base // apoyo alto/inclinado: GIF didáctico local
            1 -> Anim(
                a = pose(o(78, 34), o(70, 37), o(43, 39), o(69, 44), o(70, 54), o(23, 42), o(8, 54)),
                b = pose(o(78, 45), o(70, 47), o(43, 45), o(65, 51), o(70, 54), o(23, 48), o(8, 54))
            ) // manos y pies en el suelo
            else -> Anim(
                a = pose(o(78, 32), o(70, 35), o(43, 37), o(69, 43), o(70, 54), o(23, 31), o(8, 31)),
                b = pose(o(78, 43), o(70, 45), o(43, 43), o(65, 50), o(70, 54), o(23, 31), o(8, 31)),
                props = listOf(listOf(4, 31, 27, 31), listOf(6, 31, 6, 54), listOf(25, 31, 25, 54))
            ) // pies elevados sobre una superficie estable
        }
        "Flexiones pike" -> when (level) {
            0 -> base
            1 -> base.copy(
                a = base.a.copy(ft = o(82, 45), ft2 = o(87, 45)),
                b = base.b.copy(ft = o(82, 45), ft2 = o(87, 45)),
                props = listOf(listOf(73, 45, 94, 45), listOf(75, 45, 75, 54), listOf(92, 45, 92, 54))
            )
            else -> base.copy(
                a = base.a.copy(hip = o(62, 16), sh = o(43, 32), kn = o(78, 31), ft = o(89, 28), kn2 = o(80, 35), ft2 = o(91, 31)),
                b = base.b.copy(hip = o(62, 19), sh = o(46, 42), el = o(47, 48), hand = o(36, 54), kn = o(78, 31), ft = o(89, 28), kn2 = o(80, 35), ft2 = o(91, 31)),
                props = listOf(listOf(92, 3, 92, 54), listOf(86, 42, 92, 42))
            )
        }
        "Fondos de tríceps" -> when (level) {
            0 -> base
            1 -> base.copy(
                a = base.a.copy(ft = o(73, 45), ft2 = o(80, 45)),
                b = base.b.copy(ft = o(73, 45), ft2 = o(80, 45)),
                props = base.props + listOf(listOf(67, 45, 88, 45), listOf(69, 45, 69, 54), listOf(86, 45, 86, 54))
            )
            else -> base.copy(
                a = base.a.copy(ft2 = o(72, 43), kn2 = o(62, 35)),
                b = base.b.copy(ft2 = o(72, 43), kn2 = o(62, 35)),
                props = base.props
            )
        }
        "Flexiones declinadas" -> {
            // Nivel 1 y 2 usan la misma altura de silla; el nivel 2 solo ralentiza la bajada.
            val platformY = if (level == 0) 48f else 43f
            val platformX = if (level == 0) 68f else 64f
            base.copy(
                a = base.a.copy(kn = o(56, platformY - 3), ft = o(66, platformY), kn2 = o(60, platformY - 3), ft2 = o(70, platformY)),
                b = base.b.copy(kn = o(56, platformY - 3), ft = o(66, platformY), kn2 = o(60, platformY - 3), ft2 = o(70, platformY)),
                props = listOf(
                    listOf(platformX.toInt(), platformY.toInt(), 91, platformY.toInt()),
                    listOf(platformX.toInt() + 2, platformY.toInt(), platformX.toInt() + 2, 54),
                    listOf(89, platformY.toInt(), 89, 54)
                )
            )
        }
        "Zancada atrás asistida" -> {
            val standing = base.a.copy(
                head = o(42, 8), sh = o(46, 16), hip = o(49, 30),
                el = o(66, 17), hand = o(84, 17),
                kn = o(43, 42), ft = o(43, 54), kn2 = o(62, 42), ft2 = o(72, 54)
            )
            val lowered = base.b.copy(
                head = o(42, 18), sh = o(46, 26), hip = o(49, 39),
                el = o(66, 27), hand = o(84, 27),
                kn = o(34, 48), ft = o(43, 54), kn2 = o(68, 44), ft2 = o(72, 54)
            )
            when (level) {
                0 -> base.copy(
                    a = standing, b = lowered,
                    props = listOf(listOf(86, 4, 86, 54), listOf(0, 54, 100, 54))
                ) // mano en contacto claro con pared
                1 -> base.copy(
                    a = standing.copy(el = o(53, 24), hand = o(52, 31)),
                    b = lowered.copy(el = o(53, 33), hand = o(52, 40)),
                    props = emptyList()
                )
                else -> base.copy(
                    a = standing.copy(el = o(55, 24), hand = o(59, 29)),
                    b = lowered.copy(el = o(55, 33), hand = o(59, 39)),
                    props = emptyList(), weight = true
                )
            }
        }
        "Dead bug" -> when (level) {
            0 -> base.copy(
                a = base.a.copy(el = o(21, 25), hand = o(18, 13), kn = o(54, 25), ft = o(54, 13), kn2 = o(58, 40), ft2 = o(58, 28)),
                b = base.a.copy(el = o(21, 25), hand = o(18, 13), kn = o(54, 25), ft = o(80, 43), kn2 = o(58, 40), ft2 = o(58, 28))
            ) // una pierna se extiende; brazo, tronco y pierna contraria permanecen estables
            1 -> base
            else -> base.copy(
                a = base.a.copy(hand = o(18, 13), ft = o(54, 13), kn = o(54, 25), kn2 = o(58, 40), ft2 = o(58, 28)),
                b = base.b.copy(el = o(11, 22), hand = o(1, 8), kn = o(59, 30), ft = o(92, 50), kn2 = o(58, 40), ft2 = o(58, 28))
            ) // mayor palanca de brazo y pierna contrarios
        }
        "Step-ups", "Remo unilateral", "Remo con mochila", "Remo invertido",
        "Curl de bíceps", "Press militar", "Pájaros inclinados" -> base.copy(a = base.b, b = base.a)
        else -> base // misma mecánica; la carga no requiere otra animación
    }
}

@Composable
fun ExAnim(
    name: String,
    variation: Int = 0,
    modifier: Modifier = Modifier,
    cycleProgress: Float? = null
) {
    val an = variantAnimation(name, variation) ?: return
    val idleProgress by rememberInfiniteTransition(label = "exercise-motion-$name-$variation").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "motion-progress"
    )
    val normalizedCycle = (cycleProgress ?: idleProgress).coerceIn(0f, 1f)
    // BAJA: posición inicial -> final. PAUSA: final. SUBE: regreso controlado.
    val poseProgress = if (normalizedCycle <= 0.5f) normalizedCycle * 2f else (1f - normalizedCycle) * 2f

    Canvas(modifier.aspectRatio(100f / 66f)) {
        val s = size.width / 100f
        fun m(p: Offset) = Offset(p.x * s, (p.y + 8f) * s)
        fun ln(p: Offset, q: Offset, c: Color, w: Float) =
            drawLine(c, m(p), m(q), strokeWidth = w * s, cap = StrokeCap.Round)
        fun dot(p: Offset, c: Color = Color.White, r: Float = 1.7f) = drawCircle(c, r * s, m(p))
        fun mix(x: Offset, y: Offset) = Offset(
            x.x + (y.x - x.x) * poseProgress,
            x.y + (y.y - x.y) * poseProgress
        )

        val floor = Color(0xFF626B63)
        val support = OLIVE.copy(alpha = 0.95f)
        ln(o(0, 54), o(100, 54), floor, 1.3f)
        an.props.forEach { line -> ln(o(line[0], line[1]), o(line[2], line[3]), support, 2.0f) }

        val a = an.a; val b = an.b
        val head = mix(a.head, b.head); val sh = mix(a.sh, b.sh); val hip = mix(a.hip, b.hip)
        val el = mix(a.el, b.el); val hand = mix(a.hand, b.hand)
        val kn = mix(a.kn, b.kn); val ft = mix(a.ft, b.ft)
        val kn2 = mix(a.kn2, b.kn2); val ft2 = mix(a.ft2, b.ft2)
        val far = Color(0xFF9CA39D)
        // Extremidades lejanas y cercanas para que el apoyo y la postura se distingan.
        ln(hip, kn2, far, 3.0f); ln(kn2, ft2, far, 3.0f)
        ln(hip, kn, Color.White, 3.2f); ln(kn, ft, Color.White, 3.2f)
        ln(sh, hip, Color.White, 4.0f)
        ln(sh, el, ORANGE, 3.0f); ln(el, hand, ORANGE, 3.0f)
        dot(sh, Color.White, 2.1f); dot(el, ORANGE, 1.8f); dot(hip, Color.White, 1.9f)
        dot(kn, Color.White, 1.9f); dot(kn2, far, 1.7f)
        drawCircle(Color.White, 4.3f * s, m(head))
        if (an.weight) {
            drawCircle(ORANGE, 3.0f * s, m(hand))
            drawCircle(Color(0xFFFFD08A), 1.0f * s, m(hand))
        }
    }
}

/** Reproduce GIFs locales sin librerías externas ni conexión a internet. */
private class LocalGifView(context: Context, assetPath: String) : View(context) {
    private val movie: Movie? = runCatching {
        context.assets.open(assetPath).use { Movie.decodeStream(it) }
    }.getOrNull()
    private val startedAt = SystemClock.uptimeMillis()
    var normalizedProgress: Float? = null
        set(value) { field = value?.coerceIn(0f, 1f); invalidate() }

    override fun onDraw(canvas: android.graphics.Canvas) {
        super.onDraw(canvas)
        val clip = movie ?: return
        val duration = clip.duration().takeIf { it > 0 } ?: 1600
        val time = normalizedProgress?.let { (it * duration).toInt() }
            ?: ((SystemClock.uptimeMillis() - startedAt) % duration).toInt()
        clip.setTime(time)
        val frameW = clip.width().coerceAtLeast(1)
        val frameH = clip.height().coerceAtLeast(1)
        val scale = minOf(width.toFloat() / frameW, height.toFloat() / frameH)
        if (scale <= 0f) return
        val dx = (width - frameW * scale) / 2f
        val dy = (height - frameH * scale) / 2f
        canvas.save()
        canvas.scale(scale, scale)
        canvas.translate(dx / scale, dy / scale)
        clip.draw(canvas, 0f, 0f)
        canvas.restore()
        if (normalizedProgress == null) postInvalidateDelayed(16L)
    }
}

@Composable
fun AnimatedExerciseDemo(
    name: String,
    variation: Int,
    modifier: Modifier = Modifier,
    cycleProgress: Float? = null
) {
    if (name == "Flexiones" && variation == 0) {
        AndroidView(
            factory = { context -> LocalGifView(context, "animations/flexiones_inclinadas.gif") },
            update = { it.normalizedProgress = cycleProgress },
            modifier = modifier.aspectRatio(355f / 267f)
        )
    } else {
        ExAnim(name, variation, modifier, cycleProgress)
    }
}
