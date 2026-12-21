package fr.tactime.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import fr.tactime.MainActivity

class AlarmScheduler(private val ctx: Context) {
    private val am: AlarmManager = ctx.getSystemService(AlarmManager::class.java)

    private fun firePending(): PendingIntent = PendingIntent.getBroadcast(
        ctx, 1, Intent(ctx, TimerAlarmReceiver::class.java).setAction(TimerAlarmReceiver.ACTION_FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /**
     * Programme l'alarme à l'heure exacte via setAlarmClock (traitée comme une vraie alarme : traverse Doze,
     * non différée). Retourne faux si le système refuse l'alarme exacte ; un repli moins précis est alors posé.
     */
    fun schedule(triggerWallMs: Long): Boolean {
        val show = PendingIntent.getActivity(
            ctx, 2, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerWallMs, show), firePending())
            true
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerWallMs, firePending())
            false
        }
    }

    fun cancel() {
        am.cancel(firePending())
    }
}
