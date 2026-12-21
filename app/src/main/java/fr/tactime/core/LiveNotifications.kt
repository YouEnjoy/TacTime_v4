package fr.tactime.core

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import fr.tactime.R
import fr.tactime.domain.StopwatchState
import fr.tactime.domain.StopwatchStatus
import fr.tactime.domain.TimeFormat
import fr.tactime.domain.TimerState
import fr.tactime.domain.TimerStatus

/**
 * Notifications « en direct » : le temps du chronomètre / du minuteur reste visible dans la barre d'état, le volet
 * de notifications et l'écran verrouillé, sans ouvrir TacTime. Le défilement est assuré par le SYSTÈME
 * (Chronometer de notification) : aucun processus, service ni minuterie n'a besoin de tourner pour qu'il avance.
 * La notification n'est republiée qu'aux transitions (démarrage, pause, tour, reset...).
 * Les boutons d'action passent par [LiveActionReceiver].
 */
object LiveNotifications {
    const val ACTION_SW_LAP = "fr.tactime.action.SW_LAP"
    const val ACTION_SW_TOGGLE = "fr.tactime.action.SW_TOGGLE"
    const val ACTION_SW_RESET = "fr.tactime.action.SW_RESET"
    const val ACTION_TM_TOGGLE = "fr.tactime.action.TM_TOGGLE"
    const val ACTION_TM_ADD = "fr.tactime.action.TM_ADD"
    const val ACTION_TM_STOP = "fr.tactime.action.TM_STOP"

    private fun two(n: Int) = if (n < 10) "0$n" else "$n"

    private fun action(ctx: Context, requestCode: Int, action: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, requestCode, Intent(ctx, LiveActionReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun post(ctx: Context, id: Int, n: android.app.Notification) {
        try { NotificationManagerCompat.from(ctx).notify(id, n) }
        catch (_: SecurityException) { /* permission de notification refusée : l'appli fonctionne sans */ }
    }

    private fun cancel(ctx: Context, id: Int) {
        try { NotificationManagerCompat.from(ctx).cancel(id) } catch (_: Exception) { }
    }

    /** Chronomètre : affiché dès qu'il tourne ou qu'il est en pause ; retiré à zéro ou si le réglage est désactivé. */
    fun stopwatch(ctx: Context, enabled: Boolean, s: StopwatchState, nowNanos: Long, wallNowMs: Long) {
        if (!enabled || s.status == StopwatchStatus.IDLE) { cancel(ctx, Notifications.ID_CHRONO); return }
        val elapsedMs = s.elapsedMs(nowNanos)
        val running = s.status == StopwatchStatus.RUNNING
        val last = s.laps.lastOrNull()
        val text = buildString {
            append("Tour ${two(s.currentLapNumber)}")
            if (last != null) append(" · dernier ${TimeFormat.lap(last.lapMs)}")
        }
        val b = NotificationCompat.Builder(ctx, Notifications.CH_LIVE)
            .setSmallIcon(R.drawable.ic_stopwatch)
            .setContentTitle(if (running) "Chronomètre" else "En pause · ${TimeFormat.lap(elapsedMs)}")
            .setContentText(text)
            .setCategory("stopwatch")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(Notifications.openAppIntent(ctx))
        if (running) {
            // Chronometer système : base = instant (horloge murale) où le chrono aurait valu zéro.
            b.setWhen(wallNowMs - elapsedMs).setShowWhen(true).setUsesChronometer(true)
            b.addAction(0, "Tour", action(ctx, 21, ACTION_SW_LAP))
            b.addAction(0, "Pause", action(ctx, 22, ACTION_SW_TOGGLE))
        } else {
            b.setShowWhen(false).setUsesChronometer(false)
            b.addAction(0, "Reprendre", action(ctx, 22, ACTION_SW_TOGGLE))
            b.addAction(0, "Reset", action(ctx, 23, ACTION_SW_RESET))
        }
        post(ctx, Notifications.ID_CHRONO, b.build())
    }

    /** Minuteur : compte à rebours système tant qu'il tourne ; retiré à la fin (la sonnerie prend le relais). */
    fun timer(ctx: Context, enabled: Boolean, s: TimerState, nowNanos: Long, wallNowMs: Long) {
        val active = s.status == TimerStatus.RUNNING || s.status == TimerStatus.PAUSED
        if (!enabled || !active) { cancel(ctx, Notifications.ID_TIMER); return }
        val remaining = s.remainingMs(nowNanos)
        val running = s.status == TimerStatus.RUNNING
        val b = NotificationCompat.Builder(ctx, Notifications.CH_LIVE)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle(if (running) "Minuteur" else "En pause · ${TimeFormat.main(remaining)}")
            .setContentText("Durée ${TimeFormat.hms(s.totalMs)}")
            .setCategory("stopwatch")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(Notifications.openAppIntent(ctx))
        if (running) {
            b.setWhen(wallNowMs + remaining).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
            b.addAction(0, "Pause", action(ctx, 31, ACTION_TM_TOGGLE))
            b.addAction(0, "+1 min", action(ctx, 32, ACTION_TM_ADD))
            b.addAction(0, "Arrêter", action(ctx, 33, ACTION_TM_STOP))
        } else {
            b.setShowWhen(false).setUsesChronometer(false)
            b.addAction(0, "Reprendre", action(ctx, 31, ACTION_TM_TOGGLE))
            b.addAction(0, "Arrêter", action(ctx, 33, ACTION_TM_STOP))
        }
        post(ctx, Notifications.ID_TIMER, b.build())
    }
}
