package com.saltacuerda.app.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Cuenta pasos con el podómetro del teléfono (sensor TYPE_STEP_COUNTER).
 * Con el teléfono en el bolsillo, cada salto suele registrarse como un paso.
 * Requiere el permiso ACTIVITY_RECOGNITION.
 */
class PhoneStepCounter(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(SensorManager::class.java)
    private val sensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)

    val isAvailable: Boolean get() = sensor != null

    private var baseline: Float? = null
    private val _steps = MutableStateFlow<Long?>(null)
    /** Pasos desde [start]; null si no hay sensor, permiso o aún no llega la primera lectura. */
    val steps: StateFlow<Long?> = _steps.asStateFlow()

    /** @return false si el sensor no existe o no se pudo registrar (p. ej. sin permiso). */
    fun start(): Boolean {
        stop()
        baseline = null
        _steps.value = null
        val s = sensor ?: return false
        return runCatching {
            sensorManager?.registerListener(this, s, SensorManager.SENSOR_DELAY_UI) ?: false
        }.getOrDefault(false)
    }

    fun stop() {
        runCatching { sensorManager?.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val total = event.values.firstOrNull() ?: return
        val base = baseline ?: total.also { baseline = it }
        _steps.value = (total - base).toLong().coerceAtLeast(0)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
