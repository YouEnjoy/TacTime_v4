package fr.tactime.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import fr.tactime.TacTimeApp

/** Reçoit l'alarme AlarmManager et démarre le service de sonnerie (autorisé car déclenché par une alarme exacte). */
class TimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        ContextCompat.startForegroundService(context, AlarmService.startIntent(context))
    }

    companion object { const val ACTION_FIRE = "fr.tactime.action.TIMER_FIRE" }
}

/** Après redémarrage, mise à jour de l'appli ou changement d'heure : reprogramme l'alarme d'un minuteur en cours. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val a = intent.action
        val container = (context.applicationContext as TacTimeApp).container
        when (a) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> container.timer.onBootCompleted(context)
            Intent.ACTION_TIME_CHANGED -> container.timer.onTimeChanged()
        }
    }
}
