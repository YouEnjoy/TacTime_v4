package fr.tactime.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.tactime.TacTimeApp
import fr.tactime.domain.TimerStatus

/**
 * Boutons des notifications en direct (Tour / Pause / Reset ; Pause / +1 min / Arrêter).
 * Exécuté sur le thread principal ; si le processus était mort, il est recréé et l'état restauré depuis le disque.
 */
class LiveActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = (context.applicationContext as TacTimeApp).container
        when (intent.action) {
            LiveNotifications.ACTION_SW_LAP -> c.chrono.lap()
            LiveNotifications.ACTION_SW_TOGGLE -> c.stopwatch.toggle()
            LiveNotifications.ACTION_SW_RESET -> c.stopwatch.reset()
            LiveNotifications.ACTION_TM_TOGGLE -> when (c.timer.state.value.status) {
                TimerStatus.RUNNING -> c.timer.pause()
                TimerStatus.PAUSED -> c.timer.resume()
                else -> Unit
            }
            LiveNotifications.ACTION_TM_ADD -> c.timer.addMinutes(1)
            LiveNotifications.ACTION_TM_STOP -> c.timer.reset()
        }
    }
}
