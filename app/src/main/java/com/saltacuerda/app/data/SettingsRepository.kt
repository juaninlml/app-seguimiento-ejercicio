package com.saltacuerda.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.saltacuerda.app.domain.Intensity
import com.saltacuerda.app.domain.Sex
import com.saltacuerda.app.domain.UserProfile
import com.saltacuerda.app.domain.VoiceStyle
import com.saltacuerda.app.domain.WorkoutConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "ajustes")

enum class ThemeMode(val label: String) { SYSTEM("Sistema"), LIGHT("Claro"), DARK("Oscuro") }

/** Preferencias de apariencia y voz. */
data class AppPrefs(
    val voice: VoiceStyle = VoiceStyle.JAPANESE_ENGLISH,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Usar los colores del fondo de pantalla (Material You, Android 12+). */
    val dynamicColor: Boolean = true,
    /** Aviso con el resumen de la semana los domingos a las 20:00. */
    val weeklySummary: Boolean = true,
)

/** Guarda el perfil y la última configuración de entrenamiento en el teléfono. */
class SettingsRepository(private val context: Context) {

    val profile: Flow<UserProfile?> = context.dataStore.data.map { it.toProfile() }

    val lastConfig: Flow<WorkoutConfig> = context.dataStore.data.map { p ->
        val d = WorkoutConfig()
        WorkoutConfig(
            jumpMinutes = p[JUMP_MIN] ?: d.jumpMinutes,
            blockMinutes = p[BLOCK_MIN] ?: d.blockMinutes,
            restSeconds = p[REST_SEC] ?: d.restSeconds,
            intensity = p[INTENSITY]?.let { runCatching { Intensity.valueOf(it) }.getOrNull() } ?: d.intensity,
        )
    }

    val prefs: Flow<AppPrefs> = context.dataStore.data.map { p ->
        val d = AppPrefs()
        AppPrefs(
            voice = p[VOICE]?.let { runCatching { VoiceStyle.valueOf(it) }.getOrNull() } ?: d.voice,
            theme = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.theme,
            dynamicColor = p[DYNAMIC] ?: d.dynamicColor,
            weeklySummary = p[WEEKLY] ?: d.weeklySummary,
        )
    }

    suspend fun savePrefs(prefs: AppPrefs) {
        context.dataStore.edit {
            it[VOICE] = prefs.voice.name
            it[THEME] = prefs.theme.name
            it[DYNAMIC] = prefs.dynamicColor
            it[WEEKLY] = prefs.weeklySummary
        }
    }

    suspend fun saveProfile(profile: UserProfile) {
        context.dataStore.edit {
            it[AGE] = profile.ageYears
            it[SEX] = profile.sex.name
            it[WEIGHT] = profile.weightKg
            it[HEIGHT] = profile.heightCm
        }
    }

    suspend fun saveConfig(config: WorkoutConfig) {
        context.dataStore.edit {
            it[JUMP_MIN] = config.jumpMinutes
            it[BLOCK_MIN] = config.blockMinutes
            it[REST_SEC] = config.restSeconds
            it[INTENSITY] = config.intensity.name
        }
    }

    private fun Preferences.toProfile(): UserProfile? {
        val age = this[AGE] ?: return null
        val weight = this[WEIGHT] ?: return null
        val height = this[HEIGHT] ?: return null
        val sex = this[SEX]?.let { runCatching { Sex.valueOf(it) }.getOrNull() } ?: return null
        return UserProfile(age, sex, weight, height)
    }

    private companion object {
        val AGE = intPreferencesKey("edad")
        val SEX = stringPreferencesKey("sexo")
        val WEIGHT = doublePreferencesKey("peso_kg")
        val HEIGHT = doublePreferencesKey("altura_cm")
        val JUMP_MIN = intPreferencesKey("salto_min")
        val BLOCK_MIN = intPreferencesKey("bloque_min")
        val REST_SEC = intPreferencesKey("descanso_s")
        val INTENSITY = stringPreferencesKey("intensidad")
        val VOICE = stringPreferencesKey("voz")
        val THEME = stringPreferencesKey("tema")
        val DYNAMIC = booleanPreferencesKey("colores_dinamicos")
        val WEEKLY = booleanPreferencesKey("resumen_semanal")
    }
}
