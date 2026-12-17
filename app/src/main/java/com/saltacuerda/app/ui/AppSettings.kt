package com.saltacuerda.app.ui

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.data.AppPrefs
import com.saltacuerda.app.data.ThemeMode
import com.saltacuerda.app.domain.VoiceStyle

/** Ajustes de voz del entrenador y apariencia. */
@Composable
fun AppSettingsSection(
    prefs: AppPrefs,
    onChange: (AppPrefs) -> Unit,
    onPreviewVoice: (VoiceStyle) -> Unit,
    missingVoices: List<String>,
    onTestWeekly: () -> Unit = {},
) {
    SectionTitle("Voz del entrenador")
    AppCard {
        VoiceStyle.entries.forEach { style ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onChange(prefs.copy(voice = style)) }
                    .padding(vertical = 6.dp),
            ) {
                RadioButton(
                    selected = prefs.voice == style,
                    onClick = { onChange(prefs.copy(voice = style)) },
                    colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary),
                )
                Column(Modifier.weight(1f)) {
                    Text(style.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(style.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
            FilledTonalButton(onClick = { onPreviewVoice(prefs.voice) }) {
                Icon(Icons.Rounded.VolumeUp, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Probar voz")
            }
        }
        if (missingVoices.isNotEmpty()) {
            val context = LocalContext.current
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 12.dp)) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = Accent.Yellow)
                Spacer(Modifier.width(8.dp))
                Text(
                    "Falta la voz de ${missingVoices.joinToString(" y ")} en tu teléfono; esas frases se omitirán.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
            TextButton(onClick = {
                runCatching {
                    context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }) { Text("Abrir ajustes de voz") }
        }
    }

    SectionTitle("Apariencia")
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Tema", style = MaterialTheme.typography.bodyLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, mode ->
                    SegmentedButton(
                        selected = prefs.theme == mode,
                        onClick = { onChange(prefs.copy(theme = mode)) },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                    ) { Text(mode.label) }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Colores del teléfono", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Usa los colores de tu fondo de pantalla",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = prefs.dynamicColor, onCheckedChange = { onChange(prefs.copy(dynamicColor = it)) })
                }
            }
        }
    }

    SectionTitle("Resumen semanal")
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = Accent.Calories)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Aviso los domingos", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "A las 8 pm, con tus calorías, minutos y días activos de la semana",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = prefs.weeklySummary, onCheckedChange = { onChange(prefs.copy(weeklySummary = it)) })
        }
        if (prefs.weeklySummary) {
            TextButton(onClick = onTestWeekly, modifier = Modifier.padding(top = 4.dp)) { Text("Enviar un aviso de prueba ahora") }
        }
    }
}
