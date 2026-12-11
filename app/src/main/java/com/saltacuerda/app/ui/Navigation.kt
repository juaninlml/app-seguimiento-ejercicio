package com.saltacuerda.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Inicio", Icons.Rounded.Home),
    HISTORY("Historial", Icons.Rounded.BarChart),
    PROFILE("Perfil", Icons.Rounded.Person),
}

/** Barra inferior flotante en forma de píldora, con botón redondo para empezar a la derecha. */
@Composable
fun FloatingNavBar(selected: Tab, onSelect: (Tab) -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    val pill = Backdrop.Pill
    val onPill = MaterialTheme.colorScheme.onSurface
    val border = BorderStroke(1.dp, Backdrop.CardBorder)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(shape = RoundedCornerShape(40.dp), color = pill, border = border, shadowElevation = 12.dp) {
            Row(Modifier.padding(6.dp)) {
                Tab.entries.forEach { tab ->
                    val active = tab == selected
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(34.dp))
                            .background(if (active) Backdrop.Subtle else Color.Transparent)
                            .clickable { onSelect(tab) }
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        Icon(tab.icon, contentDescription = null, tint = onPill)
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = onPill,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 12.dp,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .clickable(onClick = onStart),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Empezar", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(34.dp))
            }
        }
    }
}

/** Barra superior: título a la izquierda y avatar a la derecha. */
@Composable
fun TopBar(
    title: String,
    onAvatar: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    logo: Boolean = false,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 4.dp, top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (logo) {
            AppLogo(Modifier.size(46.dp))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box(
            Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(AvatarBrush)
                .clickable(onClick = onAvatar),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Person, contentDescription = "Perfil", tint = Color.White)
        }
    }
}

private val AvatarBrush = Brush.linearGradient(listOf(Accent.Violet, Accent.Rest))

/** Espacio al final de las listas para que la barra flotante no tape contenido. */
@Composable
fun NavBarSpacer() = Spacer(Modifier.height(110.dp))

/** Logo de Hazumi: cuerda en forma de ensō con un sol bermellón, sobre índigo (igual que el ícono). */
@Composable
fun AppLogo(modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .clip(RoundedCornerShape(30))
            .background(Brush.linearGradient(listOf(Color(0xFF2A3C8F), Color(0xFF121A45)))),
    ) {
        // Mismas coordenadas que el ícono (lienzo de 108 con el dibujo centrado); se amplía para llenar.
        val k = size.minDimension / 66f
        fun p(x: Float, y: Float) = Offset((x - 21f) * k, (y - 21f) * k)
        val r = 22f * k
        val c = p(54f, 54f)
        drawArc(
            color = Color(0xFFFFF4E6),
            startAngle = 110f,
            sweepAngle = 320f,
            useCenter = false,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = 6.5f * k, cap = StrokeCap.Round),
        )
        val vermilion = Color(0xFFE8452C)
        drawLine(vermilion, p(46.48f, 74.67f), p(43.6f, 82.4f), 5.5f * k, StrokeCap.Round)
        drawLine(vermilion, p(61.52f, 74.67f), p(64.4f, 82.4f), 5.5f * k, StrokeCap.Round)
        drawCircle(vermilion, 8.5f * k, p(54f, 50.5f))
    }
}
