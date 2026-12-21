package fr.tactime.core

import android.content.Context
import android.os.SystemClock
import androidx.core.content.ContextCompat
import fr.tactime.alarm.AlarmService
import fr.tactime.data.ActivityType
import fr.tactime.data.HistoryEntity
import fr.tactime.domain.TimeFormat
import fr.tactime.domain.TimerEngine
import fr.tactime.domain.TimerInput
import fr.tactime.domain.TimerState
import fr.tactime.domain.TimerStatus
import fr.tactime.domain.rebaseWallAfterTimeChange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Minuteur. L'échéance est portée par AlarmManager (setAlarmClock) : le déclenchement ne dépend ni de l'interface
 * ni d'une coroutine. L'écran se contente d'afficher endNanos - maintenant.
 */
class TimerController(private val c: AppContainer) {
    private val _state = MutableStateFlow(c.runStore.loadTimer())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    private val _digits = MutableStateFlow(c.runStore.loadTimerDigits())
    val digits: StateFlow<String> = _digits.asStateFlow()

    /** Vrai si la dernière programmation d'alarme exacte a été refusée par le système. */
    private val _exactDenied = MutableStateFlow(false)
    val exactDenied: StateFlow<Boolean> = _exactDenied.asStateFlow()

    init {
        val s = _state.value
        if (s.status == TimerStatus.RUNNING && c.runStore.currentBootCount() != c.runStore.timerBootCountAtSave()) {
            commit(TimerEngine.rebaseAfterReboot(s, now(), System.currentTimeMillis()))
        }
    }

    private fun now() = SystemClock.elapsedRealtimeNanos()

    private fun commit(n: TimerState) {
        _state.value = n
        c.runStore.saveTimer(n, _digits.value)
        refreshNotification()
    }

    /** (Re)publie ou retire la notification en direct selon l'état courant et le réglage. */
    fun refreshNotification() {
        LiveNotifications.timer(
            c.app, c.settings.settings.value.liveNotification, _state.value, now(), System.currentTimeMillis()
        )
    }

    // ---- Saisie ----
    fun setDigits(d: String) { _digits.value = d; c.runStore.saveTimer(_state.value, d) }
    fun pushDigit(ch: Char) = setDigits(TimerInput.push(_digits.value, ch))
    fun pushDoubleZero() = setDigits(TimerInput.pushDoubleZero(_digits.value))
    fun backspace() = setDigits(TimerInput.backspace(_digits.value))
    fun setMinutes(min: Int) = setDigits(TimerInput.fromMs(min * 60_000L))
    val inputMs: Long get() = TimerInput.toMs(_digits.value)

    // ---- Commandes ----
    fun start(): Boolean {
        val ms = inputMs
        if (ms <= 0L) return false
        val n = TimerEngine.start(ms, now(), System.currentTimeMillis())
        commit(n)
        schedule(n)
        return true
    }

    fun pause() {
        val n = TimerEngine.pause(_state.value, now(), System.currentTimeMillis())
        c.alarmScheduler.cancel()
        commit(n)
    }

    fun resume() {
        val n = TimerEngine.resume(_state.value, now(), System.currentTimeMillis())
        commit(n)
        schedule(n)
    }

    fun addMinutes(min: Int) {
        val n = TimerEngine.addTime(_state.value, min * 60_000L)
        commit(n)
        if (n.status == TimerStatus.RUNNING) schedule(n)
    }

    /** Arrête et réinitialise. Un minuteur interrompu en cours de route est enregistré avec sa durée réelle. */
    fun reset() {
        val s = _state.value
        val elapsed = s.elapsedMs(now())
        if ((s.status == TimerStatus.RUNNING || s.status == TimerStatus.PAUSED) && elapsed > 0L) {
            save(s, elapsed, "Interrompu (${TimeFormat.hms(elapsed)} écoulées sur ${TimeFormat.hms(s.totalMs)})")
        }
        c.alarmScheduler.cancel()
        commit(TimerEngine.reset())
    }

    /** Fermeture de l'écran de fin / arrêt de l'alarme. */
    fun dismissFinished(context: Context) {
        context.startService(AlarmService.stopIntent(context))
        commit(TimerEngine.reset())
    }

    /**
     * Appelé quand l'alarme se déclenche (AlarmService). Retourne vrai si le minuteur est bien terminé et doit sonner.
     * Si l'horloge murale a été modifiée et que l'alarme arrive trop tôt, on reprogramme sur l'échéance monotone.
     */
    fun onAlarm(): Boolean {
        val s = _state.value
        when (s.status) {
            TimerStatus.RUNNING -> {
                val remaining = s.remainingMs(now())
                if (remaining > 1_500L) {
                    commit(s.copy(endWallMs = System.currentTimeMillis() + remaining))
                    schedule(_state.value)
                    return false
                }
                commit(TimerEngine.finish(s))
                save(s, s.totalMs, "Terminé")
                return true
            }
            TimerStatus.FINISHED -> return true
            else -> return false
        }
    }

    /** Après redémarrage : reprogramme l'alarme d'un minuteur en cours, ou signale un minuteur échu. */
    fun onBootCompleted(context: Context) {
        val s = _state.value
        if (s.status != TimerStatus.RUNNING) return
        if (s.endWallMs > System.currentTimeMillis()) {
            schedule(s)
        } else if (onAlarm()) {
            // Android 15 interdit de lancer un service « mediaPlayback » depuis BOOT_COMPLETED : on notifie.
            Notifications.postMissedTimer(context)
        }
    }

    /** L'heure du téléphone a été changée à la main : on recale l'échéance murale et on reprogramme l'alarme. */
    fun onTimeChanged() {
        val s = _state.value
        if (s.status != TimerStatus.RUNNING) return
        val n = TimerEngine.rebaseWallAfterTimeChange(s, now(), System.currentTimeMillis())
        commit(n)
        schedule(n)
    }

    private fun schedule(s: TimerState) {
        _exactDenied.value = !c.alarmScheduler.schedule(s.endWallMs)
    }

    private fun save(s: TimerState, durationMs: Long, result: String) {
        val total = s.totalMs
        val title = if (total % 60_000L == 0L && total >= 60_000L) "Minuteur ${total / 60_000L} min" else "Minuteur ${TimeFormat.hms(total)}"
        val entry = HistoryEntity(
            type = ActivityType.TIMER, title = title,
            startedAt = if (s.startWallMs > 0) s.startWallMs else System.currentTimeMillis(),
            durationMs = durationMs,
            params = "Durée réglée : ${TimeFormat.hms(total)}",
            result = result
        )
        c.scope.launch(Dispatchers.IO) { c.history.add(entry) }
    }

    fun ringIntent(context: Context) = ContextCompat.startForegroundService(context, AlarmService.startIntent(context))
}
