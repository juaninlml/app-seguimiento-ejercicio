package com.saltacuerda.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saltacuerda.app.domain.Calories
import com.saltacuerda.app.domain.Sex
import com.saltacuerda.app.domain.UserProfile

@Composable
fun ProfileScreen(
    initial: UserProfile?,
    onSave: (UserProfile) -> Unit,
    onCancel: (() -> Unit)?,
    modifier: Modifier = Modifier,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    var age by rememberSaveable { mutableStateOf(initial?.ageYears?.toString() ?: "") }
    var weight by rememberSaveable { mutableStateOf(initial?.weightKg?.let(::plain) ?: "") }
    var height by rememberSaveable { mutableStateOf(initial?.heightCm?.let(::plain) ?: "") }
    var sex by rememberSaveable { mutableStateOf(initial?.sex ?: Sex.MALE) }

    val ageN = age.toIntOrNull()?.takeIf { it in 10..100 }
    val weightN = weight.replace(',', '.').toDoubleOrNull()?.takeIf { it in 25.0..300.0 }
    val heightN = height.replace(',', '.').toDoubleOrNull()?.takeIf { it in 100.0..250.0 }
    val valid = ageN != null && weightN != null && heightN != null

    Column(modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LargeHeader(
                title = if (initial == null) "Bienvenido" else "Tu perfil",
                subtitle = "Lo usamos para calcular tus calorías. Se guarda solo en tu teléfono.",
            ) {
                if (onCancel != null) {
                    IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Atrás") }
                    Spacer(Modifier.weight(1f))
                }
            }

            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Sexo", style = MaterialTheme.typography.bodyLarge)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(Sex.MALE to "Hombre", Sex.FEMALE to "Mujer").forEachIndexed { i, (value, label) ->
                            SegmentedButton(
                                selected = sex == value,
                                onClick = { sex = value },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                                colors = SegmentedButtonDefaults.colors(activeContainerColor = Accent.Jump.copy(alpha = 0.2f)),
                            ) { Text(label) }
                        }
                    }
                    NumberField(age, { age = it.filter(Char::isDigit).take(3) }, "Edad", "años", age.isNotEmpty() && ageN == null, decimal = false)
                    NumberField(weight, { weight = it.take(6) }, "Peso", "kg", weight.isNotEmpty() && weightN == null)
                    NumberField(height, { height = it.take(6) }, "Altura", "cm", height.isNotEmpty() && heightN == null, last = true)
                }
            }

            if (ageN != null) {
                Text(
                    "Tu frecuencia cardiaca máxima estimada: ${Calories.maxHeartRate(UserProfile(ageN, sex, 70.0, 170.0))} lpm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            extra()
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = { onSave(UserProfile(ageN!!, sex, weightN!!, heightN!!)) },
            enabled = valid,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) { Text("Guardar", style = MaterialTheme.typography.titleMedium) }
    }
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    unit: String,
    isError: Boolean,
    decimal: Boolean = true,
    last: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        suffix = { Text(unit) },
        isError = isError,
        supportingText = if (isError) ({ Text("Revisa este valor") }) else null,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
        ),
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
}

private fun plain(d: Double): String = if (d % 1.0 == 0.0) d.toInt().toString() else d.toString()
