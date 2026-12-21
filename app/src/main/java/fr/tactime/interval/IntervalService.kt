package fr.tactime.interval

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import fr.tactime.R
import fr.tactime.TacTimeApp
import fr.tactime.core.IntervalSession
import fr.tactime.core.IvStatus
import fr.tactime.core.Notifications
import fr.tactime.domain.AudioEvent
import fr.tactime.domain.AudioKind
import fr.tactime.domain.IntervalPlanner
import fr.tactime.domain.IntervalProgress
import fr.tactime.domain.Phase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Séance d'intervalles écran éteint : service au premier plan + WakeLock partiel. Il ne pilote que le SON et la
 * VIBRATION ; la position dans la séance est toujours recalculée depuis l'horloge monotone (aucune dérive,
 * même si une itération est retardée). Les bips utilisent le flux multimédia (suivent le volume multimédia).
 */
class IntervalService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val main = Handler(Looper.getMainLooper())
    private var loop: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    /** ToneGenerator réutilisés (un par niveau de volume) : évite d'en allouer un par bip. */
    private val tones = HashMap<Int, ToneGenerator>()

    override fun onCreate() {
        super.onCreate()
        running = true
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as TacTimeApp).container
        if (intent?.action == ACTION_STOP) {
            shutdown(removeNotification = true)
            return START_NOT_STICKY
        }
        val session = container.intervals.session.value
        if (session == null) { // démarrage sans séance (ne devrait pas arriver)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground("Séance d'intervalles", "Préparez-vous")
        acquireWakeLock(session.totalMs + 60_000L)
        if (loop?.isActive != true) loop = scope.launch { runLoop() }
        return START_NOT_STICKY
    }

    private fun startAsForeground(title: String, text: String) {
        val n = buildNotification(title, text)
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, Notifications.ID_INTERVALS, n, type)
    }

    /** [countdownEndWallMs] non nul : le système affiche en direct le temps restant dans la phase (compte à rebours). */
    private fun buildNotification(
        title: String, text: String, ongoing: Boolean = true, countdownEndWallMs: Long? = null
    ): android.app.Notification {
        val b = NotificationCompat.Builder(this, Notifications.CH_INTERVALS)
            .setSmallIcon(R.drawable.ic_intervals)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setContentIntent(Notifications.openAppIntent(this))
            .addAction(
                0, "Arrêter",
                PendingIntent.getService(this, 5, stopIntent(this), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            )
        if (countdownEndWallMs != null) {
            b.setWhen(countdownEndWallMs).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        }
        return b.build()
    }

    private fun updateNotification(
        title: String, text: String, ongoing: Boolean = true, countdownEndWallMs: Long? = null
    ) {
        try {
            NotificationManagerCompat.from(this)
                .notify(Notifications.ID_INTERVALS, buildNotification(title, text, ongoing, countdownEndWallMs))
        } catch (_: SecurityException) { /* permission de notification refusée : le service continue */ }
    }

    private fun phaseTitle(p: Phase): String = when (p) {
        Phase.PREPARE -> "Préparez-vous"
        Phase.EFFORT -> "EFFORT"
        Phase.REST -> "REPOS"
        Phase.DONE -> "Terminé"
    }

    /** Ex. « Tour 3/8 » ou, en EMOM, « Minute 3/12 · Squats ». */
    private fun phaseText(s: IntervalSession, p: IntervalProgress): String {
        if (p.phase == Phase.PREPARE) return "La séance commence"
        val unit = if (s.config.isEmom) s.config.emomUnitLabel() else "Tour"
        val base = "$unit ${p.round}/${s.config.rounds}"
        val ex = if (p.phase == Phase.EFFORT) IntervalPlanner.exerciseFor(s.config, p.round) else null
        return if (ex != null) "$base · $ex" else base
    }

    /** Publie la phase courante avec son compte à rebours système (temps restant visible sans ouvrir l'appli). */
    private fun postPhase(s: IntervalSession, elapsedMs: Long) {
        val p = IntervalPlanner.locate(s.plan, s.config, elapsedMs)
        if (p.finished) return
        updateNotification(phaseTitle(p.phase), phaseText(s, p), countdownEndWallMs = System.currentTimeMillis() + p.remainingMs)
    }

    private fun postPaused(s: IntervalSession) {
        val p = IntervalPlanner.locate(s.plan, s.config, s.pausedElapsedMs)
        updateNotification("Séance en pause", "${phaseTitle(p.phase)} · ${phaseText(s, p)}")
    }

    private fun acquireWakeLock(timeoutMs: Long) {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "TacTime:intervals").apply {
            setReferenceCounted(false); acquire(timeoutMs)
        }
    }

    private suspend fun runLoop() {
        val container = (application as TacTimeApp).container
        val ctrl = container.intervals
        var last: IntervalSession? = null
        var events: List<AudioEvent> = emptyList()
        var idx = 0
        var pausedPosted = false
        while (scope.isActive) {
            val s = ctrl.session.value ?: break
            if (s.status == IvStatus.FINISHED) break
            if (s.status == IvStatus.PAUSED) {
                if (!pausedPosted) { pausedPosted = true; postPaused(s) } // le compte à rebours système est figé
                delay(200); continue
            }
            pausedPosted = false
            val e0 = s.elapsedMs(SystemClock.elapsedRealtimeNanos())
            if (s !== last) { // nouvelle séance ou reprise après pause : on repositionne l'index d'événements
                events = IntervalPlanner.audioEvents(s.plan)
                idx = events.indexOfFirst { it.atMs >= e0 - 100L }.let { if (it < 0) events.size else it }
                last = s
                acquireWakeLock(s.totalMs + 60_000L) // ré-acquis si le verrou a expiré pendant une pause
                postPhase(s, e0)                     // (ré)affiche la phase et son compte à rebours
            }
            val e = s.elapsedMs(SystemClock.elapsedRealtimeNanos())
            while (idx < events.size && events[idx].atMs <= e) {
                val ev = events[idx]
                // Un événement vieux de plus d'une seconde (itération retardée) est sauté, sauf la fin.
                if (ev.kind == AudioKind.END || e - ev.atMs <= 1_000L) fire(ev, s, e)
                else Log.w(TAG, "Événement ${ev.kind} sauté : ${e - ev.atMs} ms de retard")
                idx++
            }
            if (idx >= events.size) {
                container.scope.launch { ctrl.finishFromService() }
                updateNotification("Séance terminée", "Bravo !", ongoing = false)
                delay(4_000L)
                break
            }
            delay((events[idx].atMs - e).coerceIn(1L, 250L))
        }
        main.post { shutdown(removeNotification = ctrl.session.value == null) }
    }

    private fun fire(ev: AudioEvent, s: IntervalSession, elapsedMs: Long) {
        val container = (application as TacTimeApp).container
        val progress = IntervalPlanner.locate(s.plan, s.config, elapsedMs)
        val volume = if (s.config.rampVolume) (40 + (60 * progress.sessionFraction)).toInt().coerceIn(40, 100) else 100
        val h = container.haptics
        when (ev.kind) {
            AudioKind.COUNTDOWN_TICK -> beep(ToneGenerator.TONE_PROP_BEEP, 120, volume)
            AudioKind.START_PREPARE -> {
                beep(ToneGenerator.TONE_PROP_PROMPT, 250, volume)
                postPhase(s, elapsedMs)
            }
            AudioKind.START_EFFORT -> {
                beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600, volume)
                if (s.config.vibrate) h.pulse(500)
                postPhase(s, elapsedMs)
            }
            AudioKind.START_REST -> {
                beep(ToneGenerator.TONE_PROP_BEEP2, 350, volume)
                if (s.config.vibrate) h.pattern(longArrayOf(0, 150, 100, 150))
                postPhase(s, elapsedMs)
            }
            AudioKind.END -> {
                beep(ToneGenerator.TONE_CDMA_ABBR_ALERT, 1000, volume)
                if (s.config.vibrate) h.pattern(longArrayOf(0, 400, 150, 400, 150, 700))
            }
        }
    }

    private fun beep(tone: Int, durationMs: Int, volume: Int) {
        try {
            synchronized(tones) {
                if (tones.size >= MAX_TONE_GENERATORS && !tones.containsKey(volume)) releaseTones()
                val tg = tones.getOrPut(volume) { ToneGenerator(AudioManager.STREAM_MUSIC, volume) }
                tg.startTone(tone, durationMs)
            }
        } catch (_: Exception) { /* flux audio indisponible : la vibration reste active */ }
    }

    private fun releaseTones() {
        synchronized(tones) {
            tones.values.forEach { try { it.release() } catch (_: Exception) { } }
            tones.clear()
        }
    }

    private fun shutdown(removeNotification: Boolean) {
        loop?.cancel()
        releaseTones()
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) { }
        wakeLock = null
        ServiceCompat.stopForeground(
            this, if (removeNotification) ServiceCompat.STOP_FOREGROUND_REMOVE else ServiceCompat.STOP_FOREGROUND_DETACH
        )
        stopSelf()
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        releaseTones()
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) { }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "TacTimeIntervals"
        private const val MAX_TONE_GENERATORS = 4

        /** Vrai tant que le service existe (lu par IntervalController.ensureService). */
        @Volatile var running: Boolean = false

        const val ACTION_STOP = "fr.tactime.action.INTERVALS_STOP"
        fun startIntent(ctx: Context) = Intent(ctx, IntervalService::class.java)
        fun stopIntent(ctx: Context) = Intent(ctx, IntervalService::class.java).setAction(ACTION_STOP)
    }
}
