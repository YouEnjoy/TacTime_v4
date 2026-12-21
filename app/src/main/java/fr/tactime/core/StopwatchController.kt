package fr.tactime.core

import android.os.SystemClock
import fr.tactime.data.ActivityType
import fr.tactime.data.HistoryEntity
import fr.tactime.domain.Lap
import fr.tactime.domain.LapCodec
import fr.tactime.domain.LapMath
import fr.tactime.domain.StopwatchEngine
import fr.tactime.domain.StopwatchState
import fr.tactime.domain.StopwatchStatus
import fr.tactime.domain.TimeFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Chronomètre. Vit au niveau du processus (pas lié à l'activité) : naviguer entre les onglets, verrouiller l'écran
 * ou recréer l'activité ne l'affecte pas. Le temps est calculé à partir de SystemClock.elapsedRealtimeNanos().
 * Toutes les méthodes sont appelées depuis le thread principal.
 */
class StopwatchController(private val c: AppContainer) {
    private val _state = MutableStateFlow(c.runStore.loadStopwatch())
    val state: StateFlow<StopwatchState> = _state.asStateFlow()

    init {
        val s = _state.value
        // Redémarrage du téléphone : elapsedRealtime a été remis à zéro -> réancrage sur l'horloge murale (estimation).
        if (s.status == StopwatchStatus.RUNNING && c.runStore.currentBootCount() != c.runStore.bootCountAtSave()) {
            commit(StopwatchEngine.rebaseAfterReboot(s, SystemClock.elapsedRealtimeNanos(), System.currentTimeMillis()))
        }
    }

    private fun now() = SystemClock.elapsedRealtimeNanos()

    private fun commit(n: StopwatchState) {
        _state.value = n
        c.runStore.saveStopwatch(n)
        refreshNotification()
    }

    /** (Re)publie ou retire la notification en direct selon l'état courant et le réglage. */
    fun refreshNotification() {
        LiveNotifications.stopwatch(
            c.app, c.settings.settings.value.liveNotification, _state.value, now(), System.currentTimeMillis()
        )
    }

    fun start() = commit(StopwatchEngine.start(_state.value, now(), System.currentTimeMillis()))

    fun pause() = commit(StopwatchEngine.pause(_state.value, now()))

    /** Retourne le tour créé, ou null si le chrono n'est pas en marche. */
    fun lap(): Lap? {
        val before = _state.value
        if (before.status != StopwatchStatus.RUNNING) return null
        val after = StopwatchEngine.lap(before, now())
        commit(after)
        return after.laps.lastOrNull()
    }

    /** Démarre si arrêté/en pause, met en pause si en marche (touche de volume « − »). */
    fun toggle() {
        if (_state.value.status == StopwatchStatus.RUNNING) pause() else start()
    }

    /** Réinitialise ; une séance de durée non nulle est enregistrée dans l'historique. */
    fun reset() {
        val s = _state.value
        val n = now()
        val elapsed = s.elapsedMs(n)
        if (s.status != StopwatchStatus.IDLE && elapsed > 0L) {
            val laps = StopwatchEngine.finalLaps(s, n)
            val st = LapMath.stats(laps)
            val result = buildString {
                append("${laps.size} tour${if (laps.size > 1) "s" else ""}")
                st.best?.let { append(" · meilleur tour ${it.number} : ${TimeFormat.lap(it.lapMs)}") }
                if (s.estimatedAfterReboot) append(" · durée estimée (redémarrage du téléphone)")
            }
            val entry = HistoryEntity(
                type = ActivityType.CHRONO, title = "Chronomètre",
                startedAt = if (s.sessionStartWallMs > 0) s.sessionStartWallMs else System.currentTimeMillis(),
                durationMs = elapsed, laps = LapCodec.encode(laps), params = "", result = result
            )
            c.scope.launch(Dispatchers.IO) { c.history.add(entry) }
        }
        commit(StopwatchEngine.reset())
    }
}
