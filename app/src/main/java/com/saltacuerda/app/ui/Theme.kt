package com.saltacuerda.app.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.data.AppPrefs
import com.saltacuerda.app.data.ThemeMode

/** Estado del tema activo; lo leen los colores de acento (también desde los Canvas). */
private object ThemeState {
    var dark by mutableStateOf(true)
    var dynamic by mutableStateOf(false)
    var scheme by mutableStateOf<ColorScheme>(darkColorScheme())
}

private fun pick(dark: Color, light: Color) = if (ThemeState.dark) dark else light
private fun pickF(dark: Float, light: Float) = if (ThemeState.dark) dark else light

/** Colores por métrica (fijos para que cada dato se reconozca), con variante para tema claro. */
object Accent {
    val Jump get() = pick(Color(0xFF7BE15A), Color(0xFF2E9E4A))
    val JumpDeep get() = pick(Color(0xFF34C759), Color(0xFF248A3D))
    val Rest get() = pick(Color(0xFF4DA3FF), Color(0xFF1F6FD1))
    val Heart get() = pick(Color(0xFFFF4D6D), Color(0xFFD7263D))
    val Calories get() = pick(Color(0xFFFF9F43), Color(0xFFD96C00))
    val Steps get() = pick(Color(0xFF2ED3C6), Color(0xFF0E9488))
    val Violet get() = pick(Color(0xFFA78BFA), Color(0xFF7356E0))
    val Yellow get() = pick(Color(0xFFFFD43B), Color(0xFFB98900))
    val Muted get() = pick(Color(0xFF8E93A6), Color(0xFF7A7F90))
}

/** Fondo con degradado y brillo, y tarjetas translúcidas; siguen el color del teléfono si está activo. */
object Backdrop {
    private val s get() = ThemeState.scheme
    val Top: Color
        get() = when {
            ThemeState.dynamic && ThemeState.dark -> lerp(s.primaryContainer, Color.Black, 0.55f)
            ThemeState.dynamic -> lerp(s.primaryContainer, Color.White, 0.35f)
            ThemeState.dark -> Color(0xFF14254A)
            else -> Color(0xFFDDE6F7)
        }
    val Bottom: Color get() = if (ThemeState.dynamic) s.background else pick(Color(0xFF0B1020), Color(0xFFF6F7FB))
    val Glow: Color get() = if (ThemeState.dynamic) s.tertiary else pick(Color(0xFFB8641A), Color(0xFFFFB37A))
    val GlowAlpha get() = pickF(0.45f, 0.35f)
    val Card: Color
        get() = if (ThemeState.dynamic) s.surfaceContainer.copy(alpha = 0.92f)
        else pick(Color(0xFF1F2233).copy(alpha = 0.92f), Color.White.copy(alpha = 0.88f))
    val CardBorder get() = pick(Color.White.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.05f))
    /** Fondo de la barra flotante. */
    val Pill: Color
        get() = if (ThemeState.dynamic) s.surfaceContainerHighest.copy(alpha = 0.97f)
        else pick(Color(0xFF2A2D3E).copy(alpha = 0.96f), Color.White.copy(alpha = 0.97f))
    /** Relleno sutil para botones secundarios y elementos seleccionados. */
    val Subtle get() = pick(Color.White.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.07f))
}

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF34C759),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A25),
    onPrimaryContainer = Color(0xFFCFF5D8),
    secondary = Color(0xFF4DA3FF),
    tertiary = Color(0xFFFF9F43),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFF3F4F8),
    surface = Color(0xFF0B1020),
    onSurface = Color(0xFFF3F4F8),
    surfaceContainer = Color(0xFF1F2233),
    surfaceContainerHigh = Color(0xFF2B2F42),
    surfaceContainerHighest = Color(0xFF34384D),
    surfaceVariant = Color(0xFF2B2F42),
    onSurfaceVariant = Color(0xFFA4A9BC),
    outline = Color(0xFF3A3F55),
    error = Color(0xFFFF4D6D),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF248A3D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFD6),
    onPrimaryContainer = Color(0xFF0B3B18),
    secondary = Color(0xFF1F6FD1),
    tertiary = Color(0xFFD96C00),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF14161F),
    surface = Color(0xFFF6F7FB),
    onSurface = Color(0xFF14161F),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEDEFF5),
    surfaceContainerHighest = Color(0xFFE3E6EE),
    surfaceVariant = Color(0xFFE3E6EE),
    onSurfaceVariant = Color(0xFF5B6072),
    outline = Color(0xFFC9CDD8),
    error = Color(0xFFD7263D),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun isAppInDarkTheme(prefs: AppPrefs): Boolean = when (prefs.theme) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun AppTheme(prefs: AppPrefs = AppPrefs(), content: @Composable () -> Unit) {
    val dark = isAppInDarkTheme(prefs)
    val dynamic = prefs.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current
    val scheme = when {
        dynamic && dark -> dynamicDarkColorScheme(context)
        dynamic -> dynamicLightColorScheme(context)
        dark -> DarkScheme
        else -> LightScheme
    }
    // Se asigna durante la composición para que el primer cuadro ya use los colores correctos.
    ThemeState.dark = dark
    ThemeState.dynamic = dynamic
    ThemeState.scheme = scheme
    MaterialTheme(colorScheme = scheme, shapes = AppShapes, content = content)
}

@Composable
fun GradientBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val top = Backdrop.Top
    val bottom = Backdrop.Bottom
    val glow = Backdrop.Glow.copy(alpha = Backdrop.GlowAlpha)
    Box(
        modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .drawBehind {
                val center = Offset(size.width / 2, size.height * 0.55f)
                val radius = size.width * 0.9f
                drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), center, radius), radius, center)
            },
    ) {
        // Color de texto por defecto acorde al tema (también dentro de las tarjetas translúcidas).
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) { content() }
    }
}
