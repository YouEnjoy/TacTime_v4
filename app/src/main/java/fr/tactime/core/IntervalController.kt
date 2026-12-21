package fr.tactime.core

import android.content.Context
import android.os.SystemClock
import androidx.core.content.ContextCompat
import fr.tactime.data.ActivityType
import fr.tactime.data.HistoryEntity
import fr.tactime.data.SavedInterval
import fr.tactime.domain.IntervalRestore
import fr.tactime.domain.IntervalConfig
import fr.tactime.domain.IntervalPlanner
import fr.tactime.domain.IntervalProgress
import fr.tactime.domain.Phase
import fr.tactime.domain.Segment
import fr.tactime.domain.TimeFormat
import fr.tactime.interval.IntervalService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class IvStatus { RUNNING, PAUSED, FINISHED }

/** Séance en cours. Le temps écoulé est calculé depuis startNanos (horloge monotone), jamais cumulé. */
data class IntervalSession(
    val config: IntervalConfig,
    val plan: List<Segment>,
    val status: IvStatus,
    val startNanos: Long,
    val pausedElapsedMs: Long,
    val startWallMs: Long,
    /** Temps écoulé au début du segment en cours et heure murale de ce début (reprise après redémarrage). */
    val baseElapsedMs: Long = 0L,
    val segmentWallMs: Long = 0L
) {
    val totalMs: Long get() = plan.lastOrNull()?.endMs ?: 0L

    fun elapsedMs(nowNanos: Long): Long = when (status) {
        IvStatus.RUNNING -> ((nowNanos - startNanos) / 1_000_000L).coerceIn(0L, totalMs)
        IvStatus.PAUSED -> pausedElapsedMs
        IvStatus.FINISHED -> totalMs
    }

    fun progress(nowNanos: Long): IntervalProgress = IntervalPlanner.locate(plan, config, elapsedMs(nowNanos))
}

class IntervalController(private val c: AppContainer) {
    /** Configuration éditée sur l'écran de réglage (persistée par DataStore). */
    val config: StateFlow<IntervalConfig> get() = c.settings.intervalConfig

    private val _session = MutableStateFlow<IntervalSession?>(null)
    val session: StateFlow<IntervalSession?> = _session.asStateFlow()

    private fun now() = SystemClock.elapsedRealtimeNanos()

    init { restore() }

    /** Met à jour l'état ET le persiste : la séance survit à la mort du processus. */
    private fun set(s: IntervalSession?) {
        _session.value = s
        c.runStore.saveInterval(
            s?.let {
                SavedInterval(
                    it.config, it.status.name, it.startNanos, it.pausedElapsedMs, it.startWallMs,
                    it.baseElapsedMs, it.segmentWallMs, c.runStore.currentBootCount()
                )
            }
        )
    }

    /** Reprend une séance interrompue par la mort du processus (ou un redémarrage du téléphone). */
    private fun restore() {
        val saved = c.runStore.loadInterval() ?: return
        if (saved.status == IvStatus.FINISHED.name) { c.runStore.saveInterval(null); return }
        val plan = IntervalPlanner.build(saved.config)
        if (plan.isEmpty()) { c.runStore.saveInterval(null); return }
        val nowN = now()
        val nowW = System.currentTimeMillis()
        if (saved.status == IvStatus.PAUSED.name) {
            _session.value = IntervalSession(
                saved.config, plan, IvStatus.PAUSED, 0L, saved.pausedElapsedMs, saved.startWallMs,
                saved.baseElapsedMs, saved.segmentWallMs
            )
            return
        }
        val sameBoot = c.runStore.currentBootCount() == saved.bootCount
        val elapsed = IntervalRestore.elapsedMs(
            sameBoot, nowN, saved.startNanos, nowW, saved.baseElapsedMs, saved.segmentWallMs
        )
        val total = plan.lastOrNull()?.endMs ?: 0L
        if (elapsed >= total) {
            // La séance est arrivée à son terme pendant que l'appli était morte : on l'enregistre telle quelle.
            val ghost = IntervalSession(saved.config, plan, IvStatus.FINISHED, 0L, 0L, saved.startWallMs)
            save(ghost, total, "Terminée (${saved.config.rounds}/${saved.config.rounds} tours)")
            c.runStore.saveInterval(null)
            return
        }
        _session.value = IntervalSession(
            saved.config, plan, IvStatus.RUNNING, nowN - elapsed * 1_000_000L, 0L, saved.startWallMs,
            elapsed, nowW
        )
        c.runStore.saveInterval(
            SavedInterval(
                saved.config, IvStatus.RUNNING.name, nowN - elapsed * 1_000_000L, 0L, saved.startWallMs,
                elapsed, nowW, c.runStore.currentBootCount()
            )
        )
    }

    /**
     * À appeler quand l'appli passe au premier plan : si une séance est en cours mais que son service a disparu
     * (processus tué), on le relance (autorisé : l'appli est visible).
     */
    fun ensureService(context: Context) {
        val s = _session.value ?: return
        if (s.status == IvStatus.FINISHED || IntervalService.running) return
        ContextCompat.startForegroundService(context, IntervalService.startIntent(context))
    }

    fun start(context: Context) {
        val cfg = config.value
        val plan = IntervalPlanner.build(cfg)
        if (plan.isEmpty()) return
        val wall = System.currentTimeMillis()
        set(IntervalSession(cfg, plan, IvStatus.RUNNING, now(), 0L, wall, 0L, wall))
        ContextCompat.startForegroundService(context, IntervalService.startIntent(context))
    }

    fun pause() {
        val s = _session.value ?: return
        if (s.status != IvStatus.RUNNING) return
        set(s.copy(status = IvStatus.PAUSED, pausedElapsedMs = s.elapsedMs(now())))
    }

    fun resume() {
        val s = _session.value ?: return
        if (s.status != IvStatus.PAUSED) return
        set(s.copy(
            status = IvStatus.RUNNING, startNanos = now() - s.pausedElapsedMs * 1_000_000L,
            baseElapsedMs = s.pausedElapsedMs, segmentWallMs = System.currentTimeMillis()
        ))
    }

    /** Arrêt volontaire : la séance partielle est enregistrée. */
    fun stop(context: Context) {
        val s = _session.value ?: return
        if (s.status != IvStatus.FINISHED) {
            val e = s.elapsedMs(now())
            val p = IntervalPlanner.locate(s.plan, s.config, e)
            val where = when (p.phase) {
                Phase.PREPARE -> "pendant la préparation"
                Phase.EFFORT -> "pendant l'effort du tour ${p.round}/${s.config.rounds}"
                Phase.REST -> "pendant le repos du tour ${p.round}/${s.config.rounds}"
                Phase.DONE -> "à la fin"
            }
            save(s, e, "Arrêtée $where")
        }
        set(null)
        context.startService(IntervalService.stopIntent(context))
    }

    /** Appelé par le service quand le planning est épuisé. */
    fun finishFromService() {
        val s = _session.value ?: return
        if (s.status == IvStatus.FINISHED) return
        set(s.copy(status = IvStatus.FINISHED))
        save(s, s.totalMs, "Terminée (${s.config.rounds}/${s.config.rounds} tours)")
    }

    /** Fermeture de l'écran de fin. */
    fun dismissFinished(context: Context) {
        set(null)
        context.startService(IntervalService.stopIntent(context))
    }

    private fun save(s: IntervalSession, durationMs: Long, result: String) {
        val cfg = s.config
        val params = buildString {
            append("Préparation ${TimeFormat.minSec(cfg.prepSec)} · Effort ${TimeFormat.minSec(cfg.effortSec)}")
            append(" · Repos ${TimeFormat.minSec(cfg.restSec)} · ${cfg.rounds} tours")
            append(" · Vibrations ${if (cfg.vibrate) "oui" else "non"}")
            append(" · Volume progressif ${if (cfg.rampVolume) "oui" else "non"}")
            if (cfg.isEmom) {
                append(" · Intervalle ${TimeFormat.minSec(cfg.emomIntervalSec)}")
                if (cfg.exercises.isNotEmpty()) append(" · Exercices : ${cfg.exercises.joinToString(", ")}")
            }
        }
        val entry = HistoryEntity(
            type = ActivityType.INTERVALS, title = cfg.sessionTitle(), startedAt = s.startWallMs,
            durationMs = durationMs, params = params, result = result
        )
        c.scope.launch(Dispatchers.IO) { c.history.add(entry) }
    }
}
