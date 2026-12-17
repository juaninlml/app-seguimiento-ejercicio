package com.saltacuerda.app

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import com.saltacuerda.app.ui.AppSettingsSection
import com.saltacuerda.app.ui.AppTheme
import com.saltacuerda.app.ui.FloatingNavBar
import com.saltacuerda.app.ui.GradientBackground
import com.saltacuerda.app.ui.HistoryScreen
import com.saltacuerda.app.ui.HomeScreen
import com.saltacuerda.app.ui.ProfileScreen
import com.saltacuerda.app.ui.ProfileState
import com.saltacuerda.app.ui.SessionDetailScreen
import com.saltacuerda.app.ui.SetupScreen
import com.saltacuerda.app.ui.WeeklySummaryScreen
import com.saltacuerda.app.weekly.WeeklyReport
import com.saltacuerda.app.ui.SummaryScreen
import com.saltacuerda.app.ui.Tab
import com.saltacuerda.app.ui.WorkoutScreen
import com.saltacuerda.app.ui.WorkoutViewModel

/** Pantalla pedida desde fuera (p. ej. al tocar el aviso del resumen semanal). */
private object LaunchRequest {
    var weekly by mutableStateOf(false)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val vm: WorkoutViewModel = viewModel()
            val prefs by vm.prefs.collectAsStateWithLifecycle()
            AppTheme(prefs) {
                GradientBackground { App(vm) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.getStringExtra(WeeklyReport.EXTRA_OPEN) == WeeklyReport.OPEN_WEEKLY) LaunchRequest.weekly = true
    }
}

private enum class Screen { LOADING, WELCOME, TABS, SETUP, WORKOUT, SUMMARY, DETAIL, WEEKLY }

@Composable
private fun App(vm: WorkoutViewModel) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val profileState by vm.profile.collectAsStateWithLifecycle()
    val config by vm.config.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val watch by vm.watchState.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var inSetup by rememberSaveable { mutableStateOf(false) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    val detail = detailId?.let { id -> sessions.firstOrNull { it.startedAtMs == id } }

    // Resumen semanal: programa el aviso del domingo y pide permiso de notificaciones una vez.
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var askedNotifications by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(prefs.weeklySummary, profileState) {
        if (prefs.weeklySummary) WeeklyReport.schedule(context) else WeeklyReport.cancel(context)
        val granted = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (prefs.weeklySummary && !granted && !askedNotifications && (profileState as? ProfileState.Loaded)?.profile != null) {
            askedNotifications = true
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Pide el permiso de actividad física (podómetro) justo antes de empezar; empieza igual si se niega.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.start() }
    val start = {
        inSetup = false
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) vm.start() else permission.launch(Manifest.permission.ACTIVITY_RECOGNITION)
    }

    val profile = (profileState as? ProfileState.Loaded)?.profile
    val current = session
    val screen = when {
        profileState is ProfileState.Loading -> Screen.LOADING
        current != null && current.finished -> Screen.SUMMARY
        current != null -> Screen.WORKOUT
        profile == null -> Screen.WELCOME
        LaunchRequest.weekly -> Screen.WEEKLY
        detail != null -> Screen.DETAIL
        inSetup -> Screen.SETUP
        else -> Screen.TABS
    }

    // Atrás: en entrenamiento pausa; en pantallas secundarias vuelve al inicio.
    BackHandler(enabled = screen == Screen.WORKOUT) { vm.pause() }
    BackHandler(enabled = screen == Screen.SETUP) { inSetup = false }
    BackHandler(enabled = screen == Screen.DETAIL) { detailId = null }
    BackHandler(enabled = screen == Screen.WEEKLY) { LaunchRequest.weekly = false }
    BackHandler(enabled = screen == Screen.TABS && tab != Tab.HOME) { tab = Tab.HOME }

    val padded = Modifier.safeDrawingPadding()
    AnimatedContent(
        targetState = screen,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "pantalla",
    ) { target ->
        when (target) {
            Screen.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

            Screen.WELCOME -> ProfileScreen(initial = null, onSave = vm::saveProfile, onCancel = null, modifier = padded)

            Screen.TABS -> if (profile != null) Box(padded.fillMaxSize()) {
                when (tab) {
                    Tab.HOME -> HomeScreen(
                        profile = profile,
                        config = config,
                        sessions = sessions,
                        watch = watch,
                        onStart = start,
                        onConfigure = { inSetup = true },
                        onProfile = { tab = Tab.PROFILE },
                        onHistory = { tab = Tab.HISTORY },
                        onRefreshWatch = vm::refreshWatch,
                        onOpenSession = { detailId = it.startedAtMs },
                    )
                    Tab.HISTORY -> HistoryScreen(
                        sessions,
                        onProfile = { tab = Tab.PROFILE },
                        onOpen = { detailId = it.startedAtMs },
                        onWeekly = { LaunchRequest.weekly = true },
                    )
                    Tab.PROFILE -> ProfileScreen(
                        initial = profile,
                        onSave = { vm.saveProfile(it); tab = Tab.HOME },
                        onCancel = null,
                        modifier = Modifier.padding(bottom = 88.dp),
                    ) {
                        // Comprueba las voces instaladas un momento después (el motor de voz tarda en iniciar).
                        val missing by produceState(emptyList<String>(), prefs.voice) {
                            delay(700)
                            value = vm.missingVoices(prefs.voice)
                        }
                        AppSettingsSection(
                            prefs = prefs,
                            onChange = vm::savePrefs,
                            onPreviewVoice = vm::previewVoice,
                            missingVoices = missing,
                            onTestWeekly = { WeeklyReport.notifyNow(context) },
                        )
                    }
                }
                FloatingNavBar(
                    selected = tab,
                    onSelect = { tab = it },
                    onStart = start,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            Screen.SETUP -> if (profile != null) SetupScreen(
                profile = profile,
                config = config,
                onConfigChange = vm::updateConfig,
                onStart = start,
                onBack = { inSetup = false },
                modifier = padded,
            )

            Screen.WORKOUT -> session?.let {
                WorkoutScreen(
                    session = it,
                    watchOnline = watch.isOnline(SystemClock.elapsedRealtime()),
                    onPause = vm::pause,
                    onResume = vm::resume,
                    onStop = vm::stop,
                )
            }

            Screen.SUMMARY -> session?.let { SummaryScreen(it, onDone = vm::closeSummary, modifier = padded) }

            Screen.DETAIL -> if (detail != null && profile != null) SessionDetailScreen(
                record = detail,
                profile = profile,
                allSessions = sessions,
                onBack = { detailId = null },
                onDelete = { vm.deleteSession(detail.startedAtMs); detailId = null },
                modifier = padded,
            )

            Screen.WEEKLY -> WeeklySummaryScreen(sessions, onBack = { LaunchRequest.weekly = false }, modifier = padded)
        }
    }
}
