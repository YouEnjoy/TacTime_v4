package fr.tactime.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import fr.tactime.MainActivity
import fr.tactime.R

object Notifications {
    const val CH_ALARM = "timer_alarm"
    const val CH_INTERVALS = "intervals"
    const val CH_MISSED = "timer_missed_v2"
    private const val CH_MISSED_OLD = "timer_missed"
    const val CH_LIVE = "live_timers"
    const val ID_ALARM = 1001
    const val ID_INTERVALS = 1002
    const val ID_MISSED = 1003
    const val ID_CHRONO = 1004
    const val ID_TIMER = 1005

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "Alarme du minuteur", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Fin du minuteur (le son est géré par l'application)"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INTERVALS, "Séance d'intervalles", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Séance d'intervalles en cours"
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_LIVE, "Chrono et minuteur en cours", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Temps du chronomètre ou du minuteur affiché en direct, sans ouvrir l'application"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
        // Un canal existant ne peut plus changer de son : nouveau canal (v2) avec sonnerie d'alarme et vibration.
        nm.deleteNotificationChannel(CH_MISSED_OLD)
        nm.createNotificationChannel(
            NotificationChannel(CH_MISSED, "Minuteur terminé", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Minuteur arrivé à échéance pendant que le téléphone était éteint"
                setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM),
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 700, 500, 700)
            }
        )
    }

    fun openAppIntent(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 10,
        Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun postMissedTimer(ctx: Context) {
        val n = NotificationCompat.Builder(ctx, CH_MISSED)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("Minuteur terminé")
            .setContentText("Le minuteur est arrivé à échéance pendant que le téléphone était éteint.")
            .setContentIntent(openAppIntent(ctx))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(ID_MISSED, n) } catch (_: SecurityException) { }
    }
}
