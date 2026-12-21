package fr.tactime.data

import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import fr.tactime.domain.IntervalConfig
import fr.tactime.domain.IntervalFormat
import fr.tactime.domain.Lap
import fr.tactime.domain.LapCodec
import fr.tactime.domain.StopwatchState
import fr.tactime.domain.StopwatchStatus
import fr.tactime.domain.TimerState
import fr.tactime.domain.TimerStatus

/** Séance d'intervalles sauvegardée (status : RUNNING / PAUSED / FINISHED). */
data class SavedInterval(
    val config: IntervalConfig,
    val status: String,
    val startNanos: Long,
    val pausedElapsedMs: Long,
    val startWallMs: Long,
    val baseElapsedMs: Long,
    val segmentWallMs: Long,
    val bootCount: Int
)

/**
 * Persistance SYNCHRONE de l'état en cours (chrono, minuteur) pour survivre à la recréation de l'activité
 * et à la mort du processus. Écrit uniquement lors des transitions (start/pause/tour/reset), jamais à chaque tick.
 * Le compteur de démarrages du téléphone permet de savoir si elapsedRealtime a été remis à zéro (redémarrage).
 */
class RunStateStore(private val context: Context) {
    private val sp: SharedPreferences = context.getSharedPreferences("tactime_run_state", Context.MODE_PRIVATE)

    fun currentBootCount(): Int =
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)

    fun bootCountAtSave(): Int = sp.getInt("boot_count", Int.MIN_VALUE)

    // ---- Chronomètre ----
    fun saveStopwatch(s: StopwatchState) {
        sp.edit()
            .putString("sw_status", s.status.name)
            .putLong("sw_acc", s.accumulatedNanos)
            .putLong("sw_seg", s.segmentStartNanos)
            .putLong("sw_segwall", s.segmentStartWallMs)
            .putLong("sw_sess", s.sessionStartWallMs)
            .putString("sw_laps", LapCodec.encode(s.laps))
            .putBoolean("sw_est", s.estimatedAfterReboot)
            .putInt("boot_count", currentBootCount())
            .apply()
    }

    fun loadStopwatch(): StopwatchState {
        val status = runCatching { StopwatchStatus.valueOf(sp.getString("sw_status", "IDLE") ?: "IDLE") }
            .getOrDefault(StopwatchStatus.IDLE)
        return StopwatchState(
            status = status,
            accumulatedNanos = sp.getLong("sw_acc", 0L),
            segmentStartNanos = sp.getLong("sw_seg", 0L),
            segmentStartWallMs = sp.getLong("sw_segwall", 0L),
            sessionStartWallMs = sp.getLong("sw_sess", 0L),
            laps = LapCodec.decode(sp.getString("sw_laps", "")),
            estimatedAfterReboot = sp.getBoolean("sw_est", false)
        )
    }

    // ---- Minuteur ----
    fun saveTimer(t: TimerState, digits: String) {
        sp.edit()
            .putString("tm_status", t.status.name)
            .putLong("tm_total", t.totalMs)
            .putLong("tm_remaining", t.remainingAtPauseMs)
            .putLong("tm_end", t.endNanos)
            .putLong("tm_endwall", t.endWallMs)
            .putLong("tm_startwall", t.startWallMs)
            .putString("tm_digits", digits)
            .putInt("boot_count_tm", currentBootCount())
            .apply()
    }

    fun timerBootCountAtSave(): Int = sp.getInt("boot_count_tm", Int.MIN_VALUE)

    fun loadTimer(): TimerState {
        val status = runCatching { TimerStatus.valueOf(sp.getString("tm_status", "IDLE") ?: "IDLE") }
            .getOrDefault(TimerStatus.IDLE)
        return TimerState(
            status = status,
            totalMs = sp.getLong("tm_total", 0L),
            remainingAtPauseMs = sp.getLong("tm_remaining", 0L),
            endNanos = sp.getLong("tm_end", 0L),
            endWallMs = sp.getLong("tm_endwall", 0L),
            startWallMs = sp.getLong("tm_startwall", 0L)
        )
    }

    fun loadTimerDigits(): String = sp.getString("tm_digits", "") ?: ""

    // ---- Séance d'intervalles ----
    fun saveInterval(s: SavedInterval?) {
        val e = sp.edit()
        if (s == null) {
            e.putString("iv_status", "NONE")
        } else {
            val c = s.config
            e.putString("iv_status", s.status)
                .putLong("iv_startnanos", s.startNanos)
                .putLong("iv_paused", s.pausedElapsedMs)
                .putLong("iv_startwall", s.startWallMs)
                .putLong("iv_base", s.baseElapsedMs)
                .putLong("iv_segwall", s.segmentWallMs)
                .putInt("iv_boot", s.bootCount)
                .putString("iv_format", c.format.id)
                .putInt("iv_prep", c.prepSec).putInt("iv_effort", c.effortSec)
                .putInt("iv_rest", c.restSec).putInt("iv_rounds", c.rounds)
                .putBoolean("iv_vibrate", c.vibrate).putBoolean("iv_ramp", c.rampVolume)
                .putInt("iv_emom", c.emomIntervalSec)
                .putString("iv_ex", IntervalConfig.encodeExercises(c.exercises))
        }
        e.apply()
    }

    fun loadInterval(): SavedInterval? {
        val status = sp.getString("iv_status", "NONE") ?: "NONE"
        if (status != "RUNNING" && status != "PAUSED" && status != "FINISHED") return null
        val d = IntervalConfig()
        val cfg = IntervalConfig(
            format = IntervalFormat.fromId(sp.getString("iv_format", null)),
            prepSec = sp.getInt("iv_prep", d.prepSec), effortSec = sp.getInt("iv_effort", d.effortSec),
            restSec = sp.getInt("iv_rest", d.restSec), rounds = sp.getInt("iv_rounds", d.rounds),
            vibrate = sp.getBoolean("iv_vibrate", d.vibrate), rampVolume = sp.getBoolean("iv_ramp", d.rampVolume),
            emomIntervalSec = sp.getInt("iv_emom", d.emomIntervalSec),
            exercises = IntervalConfig.decodeExercises(sp.getString("iv_ex", ""))
        ).normalized()
        return SavedInterval(
            config = cfg, status = status,
            startNanos = sp.getLong("iv_startnanos", 0L), pausedElapsedMs = sp.getLong("iv_paused", 0L),
            startWallMs = sp.getLong("iv_startwall", 0L), baseElapsedMs = sp.getLong("iv_base", 0L),
            segmentWallMs = sp.getLong("iv_segwall", 0L), bootCount = sp.getInt("iv_boot", Int.MIN_VALUE)
        )
    }
}
