package com.saltacuerda.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Etapas de Kon, el zorro espíritu, según los días seguidos entrenando. */
enum class MascotStage(val minDays: Int, val tails: Int, val title: String, val message: String) {
    SLEEPING(0, 1, "Kon dormido", "Salta hoy para despertarlo"),
    AWAKE(1, 1, "Kon cachorro", "¡Despertó! Entrena mañana para que crezca"),
    JUMPER(3, 3, "Kon saltarín", "Ya tiene 3 colas y salta contigo"),
    HACHIMAKI(7, 5, "Kon de 5 colas", "Una semana entera. Se ganó su cascabel"),
    ON_FIRE(14, 7, "Kon de 7 colas", "¡Dos semanas! Ya invoca fuegos de zorro"),
    LEGEND(30, 9, "Kon de 9 colas", "Un mes de racha. Es un zorro legendario");

    val next: MascotStage? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun forStreak(days: Int): MascotStage = entries.last { days >= it.minDays }
    }
}

private class FoxColors(val fur: Color, val shade: Color, val tip: Color)

private val Amber = FoxColors(Color(0xFFF59B4C), Color(0xFFDD7A2E), Color(0xFFFFF7EC))
private val Celestial = FoxColors(Color(0xFFFFF3DC), Color(0xFFE6D3AE), Color(0xFFFFC93C))
private val Cream = Color(0xFFFFF7EC)
private val Ink = Color(0xFF4A2E22)
private val EarInner = Color(0xFFFFB4A8)
private val Blush = Color(0xFFFF8FA3)
private val Rope = Color(0xFFE8452C)
private val Collar = Color(0xFFD7263D)
private val Gold = Color(0xFFFFC93C)
private val WispOuter = Color(0xFF6FD3FF)
private val WispInner = Color(0xFFE9FAFF)
private val Sweat = Color(0xFF7CC6FF)

/**
 * Kon, la mascota de la racha: un zorro espíritu (kitsune) original dibujado con Canvas.
 * Gana colas con la racha; respira cuando duerme, mueve la cola, salta la cuerda desde "saltarín"
 * y desde las 7 colas lo rodean fuegos de zorro (kitsunebi).
 * @param worried hoy aún no entrenas y la racha está en riesgo.
 */
@Composable
fun Mascot(stage: MascotStage, worried: Boolean, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "kon")
    val periodMs = when (stage) {
        MascotStage.SLEEPING -> 2800
        MascotStage.AWAKE -> 1300
        else -> 760
    }
    val t by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "ciclo")
    val wag by loop.animateFloat(-1f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "cola")
    val orbit by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "fuegos")
    val blink by loop.animateFloat(
        0f, 0f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 3800
                0f at 0
                0f at 3500
                1f at 3620
                0f at 3760
            },
        ),
        label = "parpadeo",
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val colors = if (stage == MascotStage.LEGEND) Celestial else Amber
        val sleeping = stage == MascotStage.SLEEPING
        val jumping = stage.ordinal >= MascotStage.JUMPER.ordinal

        val hop = when (stage) {
            MascotStage.SLEEPING -> 0f
            MascotStage.AWAKE -> abs(sin(t * PI)).toFloat() * 0.04f
            else -> abs(sin(t * PI)).toFloat() * 0.12f
        }
        val breath = if (sleeping) sin(t * 2 * PI).toFloat() * 0.015f else 0f
        val lift = hop * h

        val ground = h * 0.93f
        val bottom = ground - lift
        val bodyW = w * 0.40f
        val bodyH = h * (0.27f + breath)
        val bodyTop = bottom - bodyH
        val cx = w / 2
        val headW = w * 0.52f
        val headH = h * 0.36f
        val hy = bodyTop - h * (if (sleeping) 0.08f else 0.11f)

        // Aura dorada (leyenda).
        if (stage == MascotStage.LEGEND) {
            drawCircle(
                Brush.radialGradient(listOf(Gold.copy(alpha = 0.55f), Color.Transparent), Offset(cx, hy + h * 0.12f), w * 0.5f),
                radius = w * 0.5f,
                center = Offset(cx, hy + h * 0.12f),
            )
        }

        // Sombra.
        val shadowW = bodyW * (1.3f - hop * 2f)
        drawOval(Color.Black.copy(alpha = 0.18f), Offset(cx - shadowW / 2, ground - h * 0.015f), Size(shadowW, h * 0.04f))

        // Fuegos de zorro por detrás.
        val wisps = stage.ordinal >= MascotStage.ON_FIRE.ordinal
        if (wisps) drawWisps(cx, hy + h * 0.15f, w, h, orbit, front = false)

        // Colas (detrás del cuerpo), en abanico.
        if (!sleeping) {
            val n = stage.tails
            val base = Offset(cx, bottom - bodyH * 0.45f)
            val length = h * (0.36f + 0.008f * n)
            val spread = if (n == 1) 0f else 190f
            for (i in 0 until n) {
                val angle = if (n == 1) 50f else -spread / 2 + spread * i / (n - 1)
                drawTail(base, angle + wag * (if (n == 1) 14f else 5f), length, w * 0.13f, colors)
            }
        }

        // Cuerda por detrás en la mitad del giro.
        val ropeBehind = jumping && t in 0.25f..0.75f
        if (ropeBehind) drawRope(cx, bodyW, bodyTop, bodyH, bottom, hy - headH * 0.9f, t, h)

        // Cuerpo y pecho.
        drawOval(colors.fur, Offset(cx - bodyW / 2, bodyTop), Size(bodyW, bodyH * 1.05f))
        drawOval(Cream, Offset(cx - bodyW * 0.26f, bodyTop + bodyH * 0.12f), Size(bodyW * 0.52f, bodyH * 0.7f))
        // Patas delanteras.
        for (side in listOf(-1f, 1f)) {
            drawOval(Cream, Offset(cx + side * bodyW * 0.2f - w * 0.06f, bottom - h * 0.045f), Size(w * 0.12f, h * 0.06f))
        }

        // Cola enroscada al frente cuando duerme.
        if (sleeping) {
            drawTail(Offset(cx + bodyW * 0.5f, bottom - h * 0.07f), -96f, w * 0.40f, w * 0.11f, colors)
        }

        // Collar rojo con cascabel.
        if (stage.ordinal >= MascotStage.HACHIMAKI.ordinal) {
            val cy = bodyTop + bodyH * 0.1f
            val collar = Path().apply {
                moveTo(cx - bodyW * 0.38f, cy - h * 0.01f)
                quadraticTo(cx, cy + h * 0.05f, cx + bodyW * 0.38f, cy - h * 0.01f)
            }
            drawPath(collar, Collar, style = Stroke(width = h * 0.03f, cap = StrokeCap.Round))
            drawCircle(Gold, radius = h * 0.028f, center = Offset(cx, cy + h * 0.045f))
            drawLine(Ink, Offset(cx - h * 0.012f, cy + h * 0.05f), Offset(cx + h * 0.012f, cy + h * 0.05f), strokeWidth = h * 0.006f)
        }

        // Cabeza: orejas, cara y mejillas esponjosas.
        drawHead(cx, hy, headW, headH, colors, worried, sleeping || blink > 0.5f, sleeping, h)

        // Fuegos por delante.
        if (wisps) drawWisps(cx, hy + h * 0.15f, w, h, orbit, front = true)

        // Cuerda por delante y patas sujetándola.
        if (jumping) {
            if (!ropeBehind) drawRope(cx, bodyW, bodyTop, bodyH, bottom, hy - headH * 0.9f, t, h)
            for (side in listOf(-1f, 1f)) {
                val p = Offset(cx + side * bodyW * 0.56f, bodyTop + bodyH * 0.5f)
                drawCircle(colors.fur, radius = h * 0.035f, center = p)
                drawCircle(Cream, radius = h * 0.022f, center = p)
            }
        }

        // Gota de sudor.
        if (worried) {
            val sx = cx + headW * 0.42f
            val sy = hy - headH * 0.1f + sin(t * 2 * PI).toFloat() * h * 0.01f
            val drop = Path().apply {
                moveTo(sx, sy - h * 0.05f)
                quadraticTo(sx + h * 0.035f, sy, sx, sy + h * 0.025f)
                quadraticTo(sx - h * 0.035f, sy, sx, sy - h * 0.05f)
            }
            drawPath(drop, Sweat)
        }

        // Zzz.
        if (sleeping) {
            for (i in 0..2) {
                val p = (t + i / 3f) % 1f
                val zx = cx + headW * 0.45f + p * w * 0.1f
                val zy = hy - headH * 0.5f - p * h * 0.2f
                val s = h * (0.03f + i * 0.01f)
                val z = Path().apply {
                    moveTo(zx, zy); lineTo(zx + s, zy); lineTo(zx, zy + s); lineTo(zx + s, zy + s)
                }
                drawPath(z, Ink.copy(alpha = 1f - p), style = Stroke(width = w * 0.012f, cap = StrokeCap.Round))
            }
        }
    }
}

/** Cola esponjosa con punta clara. [angle] en grados: 0 = hacia arriba, positivo = hacia la derecha. */
private fun DrawScope.drawTail(base: Offset, angle: Float, length: Float, width: Float, colors: FoxColors) {
    val a = Math.toRadians(angle.toDouble())
    val d = Offset(sin(a).toFloat(), -cos(a).toFloat())
    val p = Offset(-d.y, d.x)
    fun at(along: Float, across: Float) =
        Offset(base.x + d.x * along * length + p.x * across * width, base.y + d.y * along * length + p.y * across * width)
    val tip = at(1f, 0f)
    val tail = Path().apply {
        moveTo(at(0f, 0.25f).x, at(0f, 0.25f).y)
        cubicTo(at(0.3f, 0.75f).x, at(0.3f, 0.75f).y, at(0.85f, 0.65f).x, at(0.85f, 0.65f).y, tip.x, tip.y)
        cubicTo(at(0.85f, -0.65f).x, at(0.85f, -0.65f).y, at(0.3f, -0.75f).x, at(0.3f, -0.75f).y, at(0f, -0.25f).x, at(0f, -0.25f).y)
        close()
    }
    drawPath(tail, Brush.linearGradient(listOf(colors.shade, colors.fur), base, tip))
    val tipPath = Path().apply {
        moveTo(at(0.7f, 0.5f).x, at(0.7f, 0.5f).y)
        cubicTo(at(0.85f, 0.55f).x, at(0.85f, 0.55f).y, at(0.97f, 0.25f).x, at(0.97f, 0.25f).y, tip.x, tip.y)
        cubicTo(at(0.97f, -0.25f).x, at(0.97f, -0.25f).y, at(0.85f, -0.55f).x, at(0.85f, -0.55f).y, at(0.7f, -0.5f).x, at(0.7f, -0.5f).y)
        quadraticTo(at(0.74f, 0f).x, at(0.74f, 0f).y, at(0.7f, 0.5f).x, at(0.7f, 0.5f).y)
        close()
    }
    drawPath(tipPath, colors.tip)
}

private fun DrawScope.drawHead(
    cx: Float, hy: Float, headW: Float, headH: Float,
    colors: FoxColors, worried: Boolean, eyesClosed: Boolean, sleeping: Boolean, h: Float,
) {
    // Orejas (caídas si está preocupado o dormido).
    val droop = worried || sleeping
    for (side in listOf(-1f, 1f)) {
        val outer = Offset(cx + side * headW * 0.44f, hy - headH * 0.05f)
        val inner = Offset(cx + side * headW * 0.08f, hy - headH * 0.40f)
        val tip = if (droop) Offset(cx + side * headW * 0.62f, hy - headH * 0.55f) else Offset(cx + side * headW * 0.40f, hy - headH * 0.92f)
        val ear = Path().apply { moveTo(outer.x, outer.y); lineTo(tip.x, tip.y); lineTo(inner.x, inner.y); close() }
        drawPath(ear, colors.fur)
        val mid = Offset((outer.x + inner.x) / 2, (outer.y + inner.y) / 2)
        val innerEar = Path().apply {
            moveTo(mid.x + (outer.x - mid.x) * 0.55f, mid.y + (outer.y - mid.y) * 0.55f)
            lineTo(tip.x + (mid.x - tip.x) * 0.22f, tip.y + (mid.y - tip.y) * 0.22f)
            lineTo(mid.x + (inner.x - mid.x) * 0.55f, mid.y + (inner.y - mid.y) * 0.55f)
            close()
        }
        drawPath(innerEar, EarInner)
    }
    // Cabeza con mejillas esponjosas.
    drawOval(colors.fur, Offset(cx - headW / 2, hy - headH / 2), Size(headW, headH))
    for (side in listOf(-1f, 1f)) {
        val fluff = Path().apply {
            moveTo(cx + side * headW * 0.30f, hy + headH * 0.05f)
            lineTo(cx + side * headW * 0.60f, hy + headH * 0.22f)
            lineTo(cx + side * headW * 0.32f, hy + headH * 0.42f)
            close()
        }
        drawPath(fluff, Cream)
    }
    // Máscara clara de la cara.
    drawOval(Cream, Offset(cx - headW * 0.36f, hy - headH * 0.02f), Size(headW * 0.72f, headH * 0.5f))

    // Ojos.
    val eyeY = hy + headH * 0.02f
    val eyeDx = headW * 0.2f
    val r = h * 0.03f
    for (side in listOf(-1f, 1f)) {
        val ex = cx + side * eyeDx
        if (eyesClosed) {
            val arc = Path().apply {
                moveTo(ex - r, eyeY)
                quadraticTo(ex, eyeY + r * (if (sleeping) 0.9f else 0.2f), ex + r, eyeY)
            }
            drawPath(arc, Ink, style = Stroke(width = h * 0.014f, cap = StrokeCap.Round))
        } else {
            drawOval(Ink, Offset(ex - r * 0.9f, eyeY - r * 1.15f), Size(r * 1.8f, r * 2.3f))
            drawCircle(Color.White, radius = r * 0.35f, center = Offset(ex + r * 0.3f, eyeY - r * 0.45f))
        }
        if (worried) {
            drawLine(
                Ink,
                Offset(ex - side * r * 1.2f, eyeY - r * 2.0f),
                Offset(ex + side * r * 0.9f, eyeY - r * 2.7f),
                strokeWidth = h * 0.012f,
                cap = StrokeCap.Round,
            )
        }
        drawOval(
            Blush.copy(alpha = if (sleeping) 0.4f else 0.75f),
            Offset(cx + side * headW * 0.3f - r * 1.1f, eyeY + r * 1.5f),
            Size(r * 2.2f, r * 1.1f),
        )
    }
    // Nariz y boca en forma de "w".
    val noseY = hy + headH * 0.16f
    drawOval(Ink, Offset(cx - h * 0.018f, noseY - h * 0.011f), Size(h * 0.036f, h * 0.022f))
    val mouth = Path().apply {
        if (worried) {
            moveTo(cx - r * 0.9f, noseY + r * 1.4f)
            quadraticTo(cx, noseY + r * 0.6f, cx + r * 0.9f, noseY + r * 1.4f)
        } else {
            moveTo(cx - r * 1.1f, noseY + r * 0.6f)
            quadraticTo(cx - r * 0.55f, noseY + r * 1.4f, cx, noseY + r * 0.5f)
            quadraticTo(cx + r * 0.55f, noseY + r * 1.4f, cx + r * 1.1f, noseY + r * 0.6f)
        }
    }
    drawPath(mouth, Ink, style = Stroke(width = h * 0.011f, cap = StrokeCap.Round))
}

/** Cuerda entre las patas que gira de los pies (fase 0) a sobre la cabeza (fase 0.5). */
private fun DrawScope.drawRope(cx: Float, bodyW: Float, bodyTop: Float, bodyH: Float, bottom: Float, topY: Float, phase: Float, h: Float) {
    val handY = bodyTop + bodyH * 0.5f
    val lowY = bottom + h * 0.1f
    val highY = topY - h * 0.05f
    val k = (1f - cos(phase * 2 * PI).toFloat()) / 2f
    val ctrlY = lowY + (highY - lowY) * k
    val path = Path().apply {
        moveTo(cx - bodyW * 0.56f, handY)
        quadraticTo(cx, ctrlY, cx + bodyW * 0.56f, handY)
    }
    drawPath(path, Rope, style = Stroke(width = h * 0.02f, cap = StrokeCap.Round))
}

/** Tres fuegos de zorro azules que orbitan; se dibujan en dos pasadas (detrás y delante). */
private fun DrawScope.drawWisps(cx: Float, cy: Float, w: Float, h: Float, orbit: Float, front: Boolean) {
    for (i in 0..2) {
        val a = (orbit + i / 3f) * 2 * PI
        val inFront = sin(a) > 0
        if (inFront != front) continue
        val x = cx + cos(a).toFloat() * w * 0.42f
        val y = cy + sin(a).toFloat() * h * 0.08f
        val s = h * (if (inFront) 0.075f else 0.06f)
        val flame = Path().apply {
            moveTo(x, y - s * 1.6f)
            quadraticTo(x + s * 0.9f, y - s * 0.2f, x, y + s * 0.6f)
            quadraticTo(x - s * 0.9f, y - s * 0.2f, x, y - s * 1.6f)
        }
        drawPath(flame, WispOuter.copy(alpha = if (inFront) 0.95f else 0.6f))
        drawCircle(WispInner, radius = s * 0.3f, center = Offset(x, y + s * 0.05f))
    }
}
