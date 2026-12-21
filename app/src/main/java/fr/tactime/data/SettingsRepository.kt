package fr.tactime.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import fr.tactime.domain.IntervalConfig
import fr.tactime.domain.IntervalFormat
import fr.tactime.domain.TimerPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "tactime_settings")

/** Tous les réglages de l'écran Paramètres (noms = libellés des maquettes). */
data class AppSettings(
    val theme: Int = 1,                       // 1..8
    // CHRONOMÈTRE
    val showCentis: Boolean = true,
    val vibrateLap: Boolean = true,
    val clickSound: Boolean = true,
    val volumeKeys: Boolean = true,
    val keepScreenOn: Boolean = true,
    val flashLap: Boolean = true,
    /** Chrono / minuteur visibles en direct dans la barre de notifications (et sur l'écran verrouillé). */
    val liveNotification: Boolean = true,
    // ALARME DU MINUTEUR
    val timerVibrate: Boolean = true,
    val timerRamp: Boolean = false,
    // PARAMÈTRE DES TOURS
    val showPrevLap: Boolean = true,
    val showBest: Boolean = true,
    val showSlowest: Boolean = true,
    val showGap: Boolean = true,
    val showMillis: Boolean = true,
    val showStats: Boolean = true,
    val vibrateNewLap: Boolean = true,
    val compareLaps: Boolean = true
) {
    companion object {
        /** Nombre d'apparences : 2 couleurs + 10 fonds d'écran. */
        const val THEME_COUNT = 12
    }
}

class SettingsRepository(context: Context, private val scope: CoroutineScope) {
    private val store = context.applicationContext.settingsStore

    private object K {
        val theme = intPreferencesKey("theme")
        val showCentis = booleanPreferencesKey("showCentis")
        val vibrateLap = booleanPreferencesKey("vibrateLap")
        val clickSound = booleanPreferencesKey("clickSound")
        val volumeKeys = booleanPreferencesKey("volumeKeys")
        val keepScreenOn = booleanPreferencesKey("keepScreenOn")
        val flashLap = booleanPreferencesKey("flashLap")
        val liveNotification = booleanPreferencesKey("liveNotification")
        val timerVibrate = booleanPreferencesKey("timerVibrate")
        val timerRamp = booleanPreferencesKey("timerRamp")
        val showPrevLap = booleanPreferencesKey("showPrevLap")
        val showBest = booleanPreferencesKey("showBest")
        val showSlowest = booleanPreferencesKey("showSlowest")
        val showGap = booleanPreferencesKey("showGap")
        val showMillis = booleanPreferencesKey("showMillis")
        val showStats = booleanPreferencesKey("showStats")
        val vibrateNewLap = booleanPreferencesKey("vibrateNewLap")
        val compareLaps = booleanPreferencesKey("compareLaps")
        // Intervalles
        val ivFormat = stringPreferencesKey("iv_format")
        val ivPrep = intPreferencesKey("iv_prep")
        val ivEffort = intPreferencesKey("iv_effort")
        val ivRest = intPreferencesKey("iv_rest")
        val ivRounds = intPreferencesKey("iv_rounds")
        val ivVibrate = booleanPreferencesKey("iv_vibrate")
        val ivRamp = booleanPreferencesKey("iv_ramp")
        val ivEmomInterval = intPreferencesKey("iv_emom_interval")
        val ivExercises = stringPreferencesKey("iv_exercises")
        // Préréglages du minuteur
        val presets = stringPreferencesKey("timer_presets")
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            theme = (this[K.theme] ?: d.theme).coerceIn(1, AppSettings.THEME_COUNT),
            showCentis = this[K.showCentis] ?: d.showCentis,
            vibrateLap = this[K.vibrateLap] ?: d.vibrateLap,
            clickSound = this[K.clickSound] ?: d.clickSound,
            volumeKeys = this[K.volumeKeys] ?: d.volumeKeys,
            keepScreenOn = this[K.keepScreenOn] ?: d.keepScreenOn,
            flashLap = this[K.flashLap] ?: d.flashLap,
            liveNotification = this[K.liveNotification] ?: d.liveNotification,
            timerVibrate = this[K.timerVibrate] ?: d.timerVibrate,
            timerRamp = this[K.timerRamp] ?: d.timerRamp,
            showPrevLap = this[K.showPrevLap] ?: d.showPrevLap,
            showBest = this[K.showBest] ?: d.showBest,
            showSlowest = this[K.showSlowest] ?: d.showSlowest,
            showGap = this[K.showGap] ?: d.showGap,
            showMillis = this[K.showMillis] ?: d.showMillis,
            showStats = this[K.showStats] ?: d.showStats,
            vibrateNewLap = this[K.vibrateNewLap] ?: d.vibrateNewLap,
            compareLaps = this[K.compareLaps] ?: d.compareLaps
        )
    }

    private fun Preferences.toIntervalConfig(): IntervalConfig {
        val d = IntervalConfig()
        return IntervalConfig(
            format = IntervalFormat.fromId(this[K.ivFormat] ?: d.format.id),
            prepSec = (this[K.ivPrep] ?: d.prepSec).coerceIn(0, 60),
            effortSec = (this[K.ivEffort] ?: d.effortSec).coerceIn(IntervalConfig.STEP_SEC, IntervalConfig.MAX_SEC),
            restSec = (this[K.ivRest] ?: d.restSec).coerceIn(0, IntervalConfig.MAX_SEC),
            rounds = (this[K.ivRounds] ?: d.rounds).coerceIn(1, IntervalConfig.MAX_ROUNDS),
            vibrate = this[K.ivVibrate] ?: d.vibrate,
            rampVolume = this[K.ivRamp] ?: d.rampVolume,
            emomIntervalSec = this[K.ivEmomInterval] ?: d.emomIntervalSec,
            exercises = IntervalConfig.decodeExercises(this[K.ivExercises])
        ).normalized()
    }

    /** Lecture bloquante unique au démarrage (quelques ms) pour éviter tout flash de thème/réglages par défaut. */
    private val initial: Preferences = runBlocking { store.data.first() }

    val settings: StateFlow<AppSettings> =
        store.data.map { it.toSettings() }.stateIn(scope, SharingStarted.Eagerly, initial.toSettings())

    val intervalConfig: StateFlow<IntervalConfig> =
        store.data.map { it.toIntervalConfig() }.stateIn(scope, SharingStarted.Eagerly, initial.toIntervalConfig())

    val presets: StateFlow<List<TimerPreset>> =
        store.data.map { TimerPreset.decode(it[K.presets]) }
            .stateIn(scope, SharingStarted.Eagerly, TimerPreset.decode(initial[K.presets]))

    fun update(transform: (AppSettings) -> AppSettings) {
        scope.launch {
            store.edit { p ->
                val n = transform(p.toSettings())
                p[K.theme] = n.theme
                p[K.showCentis] = n.showCentis; p[K.vibrateLap] = n.vibrateLap; p[K.clickSound] = n.clickSound
                p[K.volumeKeys] = n.volumeKeys; p[K.keepScreenOn] = n.keepScreenOn
                p[K.flashLap] = n.flashLap; p[K.liveNotification] = n.liveNotification
                p[K.timerVibrate] = n.timerVibrate; p[K.timerRamp] = n.timerRamp
                p[K.showPrevLap] = n.showPrevLap; p[K.showBest] = n.showBest; p[K.showSlowest] = n.showSlowest
                p[K.showGap] = n.showGap; p[K.showMillis] = n.showMillis; p[K.showStats] = n.showStats
                p[K.vibrateNewLap] = n.vibrateNewLap; p[K.compareLaps] = n.compareLaps
            }
        }
    }

    fun updateIntervalConfig(transform: (IntervalConfig) -> IntervalConfig) {
        scope.launch {
            store.edit { p ->
                val n = transform(p.toIntervalConfig())
                p[K.ivFormat] = n.format.id; p[K.ivPrep] = n.prepSec; p[K.ivEffort] = n.effortSec
                p[K.ivRest] = n.restSec; p[K.ivRounds] = n.rounds
                p[K.ivVibrate] = n.vibrate; p[K.ivRamp] = n.rampVolume
                p[K.ivEmomInterval] = n.emomIntervalSec
                p[K.ivExercises] = IntervalConfig.encodeExercises(n.exercises)
            }
        }
    }

    fun updatePresets(transform: (List<TimerPreset>) -> List<TimerPreset>) {
        scope.launch {
            store.edit { p -> p[K.presets] = TimerPreset.encode(transform(TimerPreset.decode(p[K.presets]))) }
        }
    }
}
