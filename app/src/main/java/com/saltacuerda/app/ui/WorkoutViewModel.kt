package com.saltacuerda.app.ui

import android.app.Application
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saltacuerda.app.audio.VoiceCoach
import com.saltacuerda.app.data.HistoryRepository
import com.saltacuerda.app.data.SessionRecord
import com.saltacuerda.app.data.AppPrefs
import com.saltacuerda.app.data.SettingsRepository
import com.saltacuerda.app.domain.Calories
import com.saltacuerda.app.domain.Lang
import com.saltacuerda.app.domain.VoiceStyle
import com.saltacuerda.app.domain.Cue
import com.saltacuerda.app.domain.Segment
import com.saltacuerda.app.domain.SegmentType
import com.saltacuerda.app.domain.SessionMeter
import com.saltacuerda.app.domain.UserProfile
import com.saltacuerda.app.domain.WorkoutConfig
import com.saltacuerda.app.domain.WorkoutPlan
import com.saltacuerda.app.domain.lines
import com.saltacuerda.app.domain.pauseLines
import com.saltacuerda.app.domain.resumeLines
import com.saltacuerda.app.domain.stoppedLines
import com.saltacuerda.app.sensors.PhoneStepCounter
import com.saltacuerda.app.watch.WatchLink
import com.saltacuerda.app.watch.WatchState
import com.saltacuerda.app.watch.WearProtocol
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class Session(
    val plan: WorkoutPlan,
    val profile: UserProfile,
    val startedAtMs: Long,
    val elapsedSec: Double = 0.0,
    val paused: Boolean = false,
    val finished: Boolean = false,
    val kcal: Double = 0.0,
    val heartRate: Int? = null,
    val avgHeartRate: Int? = null,
    val maxHeartRate: Int? = null,
    val heartRateShare: Double = 0.0,
    val steps: Long? = null,
    /** De dónde vienen los pasos: "reloj" o "teléfono". */
    val stepsSource: String? = null,
    val jumps: Long? = null,
) {
    val segment: Segment? get() = plan.segmentAt(elapsedSec)
    val nextSegment: Segment?
        get() = segment?.let { cur -> plan.segments.getOrNull(plan.segments.indexOf(cur) + 1) }
    val segmentProgress: Float
        get() = segment?.let { ((elapsedSec - it.startSec) / it.durationSec).toFloat().coerceIn(0f, 1f) } ?: 1f
    val segmentRemainingSec: Double get() = segment?.let { it.endSec - elapsedSec } ?: 0.0
    val totalRemainingSec: Double get() = (plan.totalSec - elapsedSec).coerceAtLeast(0.0)
    val activeSec: Double get() = (elapsedSec - WorkoutPlan.PREP_SEC).coerceAtLeast(0.0)
    val jumpSec: Double get() = plan.secondsOf(SegmentType.JUMP, elapsedSec)
    val blocksCompleted: Int
        get() = plan.segments.count { it.type == SegmentType.JUMP && it.endSec <= elapsedSec }
}

sealed interface ProfileState {
    data object Loading : ProfileState
    data class Loaded(val profile: UserProfile?) : ProfileState
}

class WorkoutViewModel(app: Application) : AndroidViewModel(app) {

    private val settings = SettingsRepository(app)
    private val history = HistoryRepository(app, viewModelScope)
    private val voice = VoiceCoach(app)
    private val watch = WatchLink(app, viewModelScope)
    private val phoneSteps = PhoneStepCounter(app)
    private var phoneStepsAtPause = 0L
    private var phoneStepsPausedOffset = 0L

    val profile: StateFlow<ProfileState> = settings.profile
        .map<UserProfile?, ProfileState> { ProfileState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfileState.Loading)

    val sessions: StateFlow<List<SessionRecord>> = history.sessions
    val watchState: StateFlow<WatchState> = watch.state

    private val _config = MutableStateFlow(WorkoutConfig())
    val config: StateFlow<WorkoutConfig> = _config.asStateFlow()

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    private var ticker: Job? = null
    private var accumulatedSec = 0.0
    private var runningSince = 0L
    private var nextCue = 0
    private var meter: SessionMeter? = null
    private var lastSegmentStart = -1
    /** Pulso cada 5 s de tiempo activo y segundos por zona, para el detalle del entrenamiento. */
    private val hrSamples = mutableListOf<Int>()
    private val zoneSec = DoubleArray(6)

    init {
        viewModelScope.launch { _config.value = settings.lastConfig.first() }
        watch.onTogglePause = {
            val s = _session.value
            if (s != null && !s.finished) if (s.paused) resume() else pause()
        }
        watch.start()
        // Busca el reloj periódicamente para mostrar su estado y el ritmo cardiaco en vivo.
        viewModelScope.launch {
            while (isActive) {
                delay(WATCH_REFRESH_MS)
                watch.refresh()
            }
        }
    }

    fun refreshWatch() = watch.refresh()

    val prefs: StateFlow<AppPrefs> = settings.prefs
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPrefs())

    fun savePrefs(prefs: AppPrefs) {
        viewModelScope.launch { settings.savePrefs(prefs) }
    }

    /** Idiomas de la voz elegida que el teléfono no tiene instalados (nombres para mostrar). */
    fun missingVoices(style: VoiceStyle): List<String> {
        val langs = when (style) {
            VoiceStyle.JAPANESE_ENGLISH -> listOf(Lang.JA to "japonés", Lang.EN_GB to "inglés")
            VoiceStyle.SPANISH -> listOf(Lang.ES to "español")
        }
        return langs.filterNot { voice.supports(it.first) }.map { it.second }
    }

    /** Hace una prueba de la voz elegida. */
    fun previewVoice(style: VoiceStyle) {
        voice.say(Cue.BlockStart(0, 1, 8).lines(style, 0), interrupt = true)
    }

    fun saveProfile(profile: UserProfile) {
        viewModelScope.launch { settings.saveProfile(profile) }
    }

    fun updateConfig(config: WorkoutConfig) {
        _config.value = config
        viewModelScope.launch { settings.saveConfig(config) }
    }

    fun start() {
        val profile = (profile.value as? ProfileState.Loaded)?.profile ?: return
        val config = _config.value

        accumulatedSec = 0.0
        nextCue = 0
        lastSegmentStart = -1
        hrSamples.clear()
        zoneSec.fill(0.0)
        meter = SessionMeter(profile, config.intensity)
        runningSince = SystemClock.elapsedRealtime()
        _session.value = Session(WorkoutPlan(config), profile, startedAtMs = System.currentTimeMillis())

        watch.resetCounts()
        watch.send(WearProtocol.START)
        phoneStepsPausedOffset = 0
        phoneSteps.start()

        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                tick()
                delay(TICK_MS)
            }
        }
    }

    private fun currentElapsed(paused: Boolean): Double =
        accumulatedSec + if (paused) 0.0 else (SystemClock.elapsedRealtime() - runningSince) / 1000.0

    private fun tick() {
        val s = _session.value ?: return
        if (s.paused || s.finished) return
        val elapsed = min(currentElapsed(paused = false), s.plan.totalSec.toDouble())
        val updated = measure(s, elapsed)
        announceCuesUpTo(updated)
        notifyPhaseChange(updated)
        if (elapsed >= s.plan.totalSec) finish(updated) else _session.value = updated
    }

    /** Suma calorías y FC del intervalo transcurrido desde el último tick, fase por fase. */
    private fun measure(s: Session, elapsed: Double): Session {
        val m = meter ?: return s.copy(elapsedSec = elapsed)
        val w = watch.state.value
        val hr = w.freshHeartRate()
        for (seg in s.plan.segments) {
            val overlap = min(elapsed, seg.endSec.toDouble()) - max(s.elapsedSec, seg.startSec.toDouble())
            if (overlap > 0) m.add(seg.type, overlap, hr)
        }
        recordHeartRate(s, elapsed, hr)
        val phone = currentPhoneSteps()
        val steps = w.steps ?: phone
        return s.copy(
            elapsedSec = elapsed,
            kcal = m.kcal,
            heartRate = hr,
            avgHeartRate = m.averageHeartRate,
            maxHeartRate = m.maxHeartRate,
            heartRateShare = m.heartRateShare,
            steps = steps,
            stepsSource = when {
                w.steps != null -> "reloj"
                phone != null -> "teléfono"
                else -> null
            },
            jumps = w.reps,
        )
    }

    private fun recordHeartRate(s: Session, elapsed: Double, hr: Int?) {
        val from = max(s.elapsedSec, WorkoutPlan.PREP_SEC.toDouble())
        if (elapsed <= from) return
        if (hr != null) zoneSec[heartZone(hr, Calories.maxHeartRate(s.profile)).number] += elapsed - from
        val active = elapsed - WorkoutPlan.PREP_SEC
        while (hrSamples.size * SessionRecord.HR_SAMPLE_SEC <= active) hrSamples += hr ?: 0
    }

    private fun currentPhoneSteps(): Long? =
        phoneSteps.steps.value?.let { (it - phoneStepsPausedOffset).coerceAtLeast(0) }

    private fun announceCuesUpTo(s: Session) {
        val cues = s.plan.cues
        while (nextCue < cues.size && cues[nextCue].atSec <= s.elapsedSec) {
            val cue = cues[nextCue++]
            // Si un aviso llega con más de 2 s de retraso (p. ej. la app estuvo congelada), se omite.
            val stale = s.elapsedSec - cue.atSec > 2 && cue !is Cue.Finished
            if (!stale) voice.say(cue.lines(prefs.value.voice, s.kcal.roundToInt()), interrupt = cue is Cue.Countdown)
        }
    }

    /** Al cambiar de fase: vibra el teléfono y avisa al reloj. */
    private fun notifyPhaseChange(s: Session) {
        val seg = s.segment ?: return
        if (seg.startSec == lastSegmentStart) return
        lastSegmentStart = seg.startSec
        sendPhase(s)
        if (seg.type != SegmentType.PREP) vibrate()
    }

    private fun sendPhase(s: Session) {
        val seg = s.segment ?: return
        val remaining = s.segmentRemainingSec.roundToInt()
        watch.send(WearProtocol.PHASE, "${seg.type.name}|${seg.block}|${s.plan.totalBlocks}|$remaining")
    }

    fun pause() {
        val s = _session.value ?: return
        if (s.paused || s.finished) return
        accumulatedSec = currentElapsed(paused = false)
        _session.value = measure(s, min(accumulatedSec, s.plan.totalSec.toDouble())).copy(paused = true)
        voice.say(pauseLines(prefs.value.voice), interrupt = true)
        watch.send(WearProtocol.PAUSE)
        phoneStepsAtPause = phoneSteps.steps.value ?: 0
    }

    fun resume() {
        val s = _session.value ?: return
        if (!s.paused) return
        runningSince = SystemClock.elapsedRealtime()
        _session.value = s.copy(paused = false)
        voice.say(resumeLines(prefs.value.voice), interrupt = true)
        watch.send(WearProtocol.RESUME)
        // Los pasos dados durante la pausa no cuentan.
        phoneStepsPausedOffset += (phoneSteps.steps.value ?: 0) - phoneStepsAtPause
        sendPhase(s)
    }

    /** Termina antes de tiempo. */
    fun stop() {
        val s = _session.value ?: return
        if (s.finished) return
        val elapsed = min(currentElapsed(paused = s.paused), s.plan.totalSec.toDouble())
        val done = if (s.paused) s else measure(s, elapsed)
        voice.say(stoppedLines(prefs.value.voice, done.kcal.roundToInt()), interrupt = true)
        finish(done)
    }

    private fun finish(s: Session) {
        ticker?.cancel()
        ticker = null
        watch.send(WearProtocol.STOP)
        phoneSteps.stop()
        val done = s.copy(finished = true, paused = false)
        _session.value = done
        if (done.jumpSec >= MIN_JUMP_SEC_TO_SAVE) {
            history.add(
                SessionRecord(
                    startedAtMs = done.startedAtMs,
                    activeSec = done.activeSec.roundToInt(),
                    jumpSec = done.jumpSec.roundToInt(),
                    kcal = done.kcal.roundToInt(),
                    intensity = done.plan.config.intensity.label,
                    blocksCompleted = done.blocksCompleted,
                    totalBlocks = done.plan.totalBlocks,
                    avgHeartRate = done.avgHeartRate,
                    maxHeartRate = done.maxHeartRate,
                    steps = done.steps,
                    jumps = done.jumps,
                    heartRateShare = done.heartRateShare,
                    hrSamples = if (hrSamples.any { it > 0 }) hrSamples.toList() else emptyList(),
                    zoneSec = if (zoneSec.any { it > 0 }) zoneSec.map { it.roundToInt() } else emptyList(),
                ),
            )
        }
    }

    fun deleteSession(startedAtMs: Long) = history.delete(startedAtMs)

    fun closeSummary() {
        _session.value = null
    }

    private fun vibrate() {
        val app = getApplication<Application>()
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            app.getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    override fun onCleared() {
        ticker?.cancel()
        phoneSteps.stop()
        watch.close()
        voice.shutdown()
    }

    private companion object {
        const val TICK_MS = 200L
        const val WATCH_REFRESH_MS = 10_000L
        const val MIN_JUMP_SEC_TO_SAVE = 10
    }
}
