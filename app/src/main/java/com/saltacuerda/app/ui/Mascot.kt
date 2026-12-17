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
import kotlin.math.sin

/** Etapas de Mochi según los días seguidos entrenando. */
enum class MascotStage(val minDays: Int, val title: String, val message: String) {
    SLEEPING(0, "Mochi dormido", "Salta hoy para despertarlo"),
    AWAKE(1, "Mochi despierto", "¡Ya se levantó! Sigue mañana"),
    JUMPER(3, "Mochi saltarín", "Ya salta contigo. ¡Vas muy bien!"),
    HACHIMAKI(7, "Mochi hachimaki", "Una semana entera. Se puso su cinta de concentración"),
    ON_FIRE(14, "Mochi en llamas", "¡Dos semanas! Nadie lo detiene"),
    LEGEND(30, "Mochi leyenda", "Un mes de racha. Eres una leyenda");

    val next: MascotStage? get() = entries.getOrNull(ordinal + 1)

    companion object {
        fun forStreak(days: Int): MascotStage = entries.last { days >= it.minDays }
    }
}

private val Body = Color(0xFFFFF4E6)
private val BodyShade = Color(0xFFF1DCC4)
private val Outline = Color(0xFF6B4E3D)
private val Blush = Color(0xFFFF9EAE)
private val Rope = Color(0xFFE8452C)
private val Headband = Color(0xFFD7263D)
private val Gold = Color(0xFFFFC93C)
private val Flame1 = Color(0xFFFF7A1A)
private val Flame2 = Color(0xFFFFC93C)
private val Sweat = Color(0xFF7CC6FF)

/**
 * Mochi, la mascota de la racha. Dibujado con Canvas y animado en bucle:
 * respira cuando duerme, rebota cuando está despierto y salta la cuerda desde la etapa "saltarín".
 * @param worried hoy aún no entrenas y la racha está en riesgo (gota de sudor y cejas de preocupación).
 */
@Composable
fun Mascot(stage: MascotStage, worried: Boolean, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "mochi")
    val periodMs = when (stage) {
        MascotStage.SLEEPING -> 2600
        MascotStage.AWAKE -> 1400
        else -> 760
    }
    // Fase 0..1 del ciclo (rebote o respiración).
    val t by loop.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing)),
        label = "ciclo",
    )
    // Parpadeo ocasional.
    val blink by loop.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 3600
                0f at 0
                0f at 3300
                1f at 3420
                0f at 3560
            },
            RepeatMode.Restart,
        ),
        label = "parpadeo",
    )
    // Parpadeo de las llamas.
    val flicker by loop.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "llamas",
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val ground = h * 0.92f
        val jumping = stage.ordinal >= MascotStage.JUMPER.ordinal

        // Altura del salto (0 en el suelo) y aplastamiento al caer.
        val hop = when (stage) {
            MascotStage.SLEEPING -> 0f
            MascotStage.AWAKE -> abs(sin(t * PI)).toFloat() * 0.06f
            else -> abs(sin(t * PI)).toFloat() * 0.16f
        }
        val squash = when (stage) {
            MascotStage.SLEEPING -> sin(t * 2 * PI).toFloat() * 0.03f // respiración
            else -> (1f - abs(sin(t * PI)).toFloat()).let { if (it > 0.8f) (it - 0.8f) * 0.5f else 0f }
        }

        val bodyW = w * 0.60f * (1f + squash)
        val bodyH = h * 0.54f * (1f - squash)
        val cx = w / 2
        val bottom = ground - hop * h
        val top = bottom - bodyH
        val cy = top + bodyH * 0.55f

        // Sombra en el suelo (se encoge al subir).
        val shadowW = bodyW * (0.9f - hop * 1.5f)
        drawOval(
            Color.Black.copy(alpha = 0.18f),
            topLeft = Offset(cx - shadowW / 2, ground - h * 0.02f),
            size = Size(shadowW, h * 0.05f),
        )

        // Aura de fuego (detrás del cuerpo).
        if (stage.ordinal >= MascotStage.ON_FIRE.ordinal) {
            drawFlames(cx, bottom, bodyW, bodyH, flicker)
        }

        // Cuerda por detrás en la mitad del ciclo en que pasa por encima de la cabeza.
        val ropePhase = t // 0 = bajo los pies (salto en el punto alto), 0.5 = sobre la cabeza
        val ropeBehind = jumping && ropePhase in 0.25f..0.75f
        if (ropeBehind) drawRope(cx, top, bottom, bodyW, ropePhase, h)

        // Cuerpo: mochi con forma de gota achatada.
        val body = Path().apply {
            moveTo(cx - bodyW / 2, bottom - bodyH * 0.18f)
            cubicTo(cx - bodyW / 2, top - bodyH * 0.25f, cx + bodyW / 2, top - bodyH * 0.25f, cx + bodyW / 2, bottom - bodyH * 0.18f)
            cubicTo(cx + bodyW / 2, bottom + bodyH * 0.02f, cx - bodyW / 2, bottom + bodyH * 0.02f, cx - bodyW / 2, bottom - bodyH * 0.18f)
            close()
        }
        drawPath(body, Brush.verticalGradient(listOf(Body, BodyShade), startY = top, endY = bottom))
        drawPath(body, Outline, style = Stroke(width = w * 0.018f))

        // Cinta (hachimaki).
        if (stage.ordinal >= MascotStage.HACHIMAKI.ordinal) {
            val bandY = top + bodyH * 0.24f
            drawLine(Headband, Offset(cx - bodyW * 0.40f, bandY + bodyH * 0.03f), Offset(cx + bodyW * 0.40f, bandY), strokeWidth = bodyH * 0.11f, cap = StrokeCap.Round)
            val tail = Path().apply {
                moveTo(cx + bodyW * 0.40f, bandY)
                quadraticTo(cx + bodyW * 0.62f, bandY - bodyH * 0.08f + sin(t * 2 * PI).toFloat() * bodyH * 0.05f, cx + bodyW * 0.70f, bandY + bodyH * 0.10f)
            }
            drawPath(tail, Headband, style = Stroke(width = bodyH * 0.07f, cap = StrokeCap.Round))
            drawCircle(Color.White, radius = bodyH * 0.035f, center = Offset(cx, bandY + bodyH * 0.015f))
        }

        // Corona.
        if (stage == MascotStage.LEGEND) {
            val cw = bodyW * 0.42f
            val base = top + bodyH * 0.06f
            val crown = Path().apply {
                moveTo(cx - cw / 2, base)
                lineTo(cx - cw / 2, base - cw * 0.45f)
                lineTo(cx - cw / 4, base - cw * 0.2f)
                lineTo(cx, base - cw * 0.55f)
                lineTo(cx + cw / 4, base - cw * 0.2f)
                lineTo(cx + cw / 2, base - cw * 0.45f)
                lineTo(cx + cw / 2, base)
                close()
            }
            drawPath(crown, Gold)
            drawPath(crown, Outline, style = Stroke(width = w * 0.012f))
        }

        // Cara.
        val eyeY = cy - bodyH * 0.02f
        val eyeDx = bodyW * 0.17f
        val eyeR = bodyH * 0.055f
        val ink = Outline
        val closed = stage == MascotStage.SLEEPING || blink > 0.5f
        for (side in listOf(-1f, 1f)) {
            val ex = cx + side * eyeDx
            if (closed) {
                // Ojos cerrados: arco hacia abajo (dormido) o línea (parpadeo).
                val arc = Path().apply {
                    moveTo(ex - eyeR, eyeY)
                    quadraticTo(ex, eyeY + eyeR * (if (stage == MascotStage.SLEEPING) 0.9f else 0.2f), ex + eyeR, eyeY)
                }
                drawPath(arc, ink, style = Stroke(width = w * 0.016f, cap = StrokeCap.Round))
            } else {
                drawCircle(ink, radius = eyeR, center = Offset(ex, eyeY))
                drawCircle(Color.White, radius = eyeR * 0.35f, center = Offset(ex + eyeR * 0.3f, eyeY - eyeR * 0.35f))
            }
            if (worried) {
                // Cejas de preocupación.
                drawLine(
                    ink,
                    Offset(ex - side * eyeR * 1.1f, eyeY - eyeR * 2.0f),
                    Offset(ex + side * eyeR * 0.9f, eyeY - eyeR * 2.6f),
                    strokeWidth = w * 0.014f,
                    cap = StrokeCap.Round,
                )
            }
            // Mejillas.
            drawOval(
                Blush.copy(alpha = if (stage == MascotStage.SLEEPING) 0.45f else 0.8f),
                topLeft = Offset(ex + side * eyeR * 0.6f - eyeR * 1.1f, eyeY + eyeR * 1.4f),
                size = Size(eyeR * 2.2f, eyeR * 1.2f),
            )
        }
        // Boca.
        val mouthY = eyeY + eyeR * 2.0f
        val mouth = Path()
        when {
            stage == MascotStage.SLEEPING -> {
                mouth.addOval(androidx.compose.ui.geometry.Rect(Offset(cx, mouthY + eyeR * 0.3f), eyeR * 0.45f))
                drawPath(mouth, ink, style = Stroke(width = w * 0.013f))
            }
            worried -> {
                mouth.moveTo(cx - eyeR * 0.9f, mouthY + eyeR * 0.5f)
                mouth.quadraticTo(cx, mouthY - eyeR * 0.1f, cx + eyeR * 0.9f, mouthY + eyeR * 0.5f)
                drawPath(mouth, ink, style = Stroke(width = w * 0.015f, cap = StrokeCap.Round))
            }
            else -> {
                mouth.moveTo(cx - eyeR * 1.0f, mouthY)
                mouth.quadraticTo(cx, mouthY + eyeR * 1.4f, cx + eyeR * 1.0f, mouthY)
                drawPath(mouth, ink, style = Stroke(width = w * 0.015f, cap = StrokeCap.Round))
            }
        }

        // Gota de sudor.
        if (worried) {
            val sx = cx + bodyW * 0.36f
            val sy = top + bodyH * 0.30f + sin(t * 2 * PI).toFloat() * bodyH * 0.02f
            val drop = Path().apply {
                moveTo(sx, sy - bodyH * 0.10f)
                quadraticTo(sx + bodyH * 0.07f, sy, sx, sy + bodyH * 0.05f)
                quadraticTo(sx - bodyH * 0.07f, sy, sx, sy - bodyH * 0.10f)
            }
            drawPath(drop, Sweat)
        }

        // Zzz cuando duerme.
        if (stage == MascotStage.SLEEPING) {
            for (i in 0..2) {
                val p = ((t + i / 3f) % 1f)
                val zx = cx + bodyW * 0.40f + p * w * 0.12f
                val zy = top - p * h * 0.22f
                val s = h * (0.035f + i * 0.012f)
                val z = Path().apply {
                    moveTo(zx, zy)
                    lineTo(zx + s, zy)
                    lineTo(zx, zy + s)
                    lineTo(zx + s, zy + s)
                }
                drawPath(z, ink.copy(alpha = 1f - p), style = Stroke(width = w * 0.012f, cap = StrokeCap.Round))
            }
        }

        // Manos con los mangos de la cuerda y la cuerda por delante.
        if (jumping) {
            if (!ropeBehind) drawRope(cx, top, bottom, bodyW, ropePhase, h)
            for (side in listOf(-1f, 1f)) {
                drawCircle(Body, radius = bodyH * 0.075f, center = Offset(cx + side * bodyW * 0.52f, cy + bodyH * 0.12f))
                drawCircle(Outline, radius = bodyH * 0.075f, center = Offset(cx + side * bodyW * 0.52f, cy + bodyH * 0.12f), style = Stroke(width = w * 0.012f))
            }
        }
    }
}

/** Cuerda: curva entre las manos que gira de los pies (fase 0) a sobre la cabeza (fase 0.5). */
private fun DrawScope.drawRope(cx: Float, top: Float, bottom: Float, bodyW: Float, phase: Float, h: Float) {
    val handY = top + (bottom - top) * 0.67f
    val left = Offset(cx - bodyW * 0.52f, handY)
    val right = Offset(cx + bodyW * 0.52f, handY)
    // Altura del punto de control: abajo de los pies ↔ arriba de la cabeza.
    val lowY = bottom + h * 0.14f
    val highY = top - h * 0.30f
    val k = (1f - kotlin.math.cos(phase * 2 * PI).toFloat()) / 2f // 0 abajo, 1 arriba
    val ctrlY = lowY + (highY - lowY) * k
    val path = Path().apply {
        moveTo(left.x, left.y)
        quadraticTo(cx, ctrlY, right.x, right.y)
    }
    drawPath(path, Rope, style = Stroke(width = h * 0.022f, cap = StrokeCap.Round))
}

/** Tres llamas que parpadean detrás de Mochi. */
private fun DrawScope.drawFlames(cx: Float, bottom: Float, bodyW: Float, bodyH: Float, flicker: Float) {
    listOf(-0.42f to 0.75f, 0f to 1.0f, 0.42f to 0.75f).forEachIndexed { i, (dx, scale) ->
        val f = if (i % 2 == 0) flicker else 1f - flicker
        val fh = bodyH * (0.95f + f * 0.15f) * scale
        val fw = bodyW * 0.38f * scale
        val x = cx + dx * bodyW
        val outer = Path().apply {
            moveTo(x - fw / 2, bottom - bodyH * 0.1f)
            quadraticTo(x - fw * 0.6f, bottom - fh * 0.6f, x, bottom - fh * 1.15f)
            quadraticTo(x + fw * 0.6f, bottom - fh * 0.6f, x + fw / 2, bottom - bodyH * 0.1f)
            close()
        }
        drawPath(outer, Flame1.copy(alpha = 0.85f))
        val inner = Path().apply {
            moveTo(x - fw / 4, bottom - bodyH * 0.1f)
            quadraticTo(x - fw * 0.3f, bottom - fh * 0.5f, x, bottom - fh * 0.85f)
            quadraticTo(x + fw * 0.3f, bottom - fh * 0.5f, x + fw / 4, bottom - bodyH * 0.1f)
            close()
        }
        drawPath(inner, Flame2.copy(alpha = 0.9f))
    }
}
