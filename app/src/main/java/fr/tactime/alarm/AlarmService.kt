package fr.tactime.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import fr.tactime.MainActivity
import fr.tactime.R
import fr.tactime.TacTimeApp
import fr.tactime.core.Notifications

/**
 * Sonnerie de fin de minuteur : service au premier plan (reste actif écran verrouillé / autre appli ouverte).
 * Son sur le flux ALARME (respecte le volume d'alarme du téléphone), vibrations optionnelles, volume progressif optionnel.
 */
class AlarmService : Service() {
    private var player: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var rampStep = 0
    private var focusRequest: AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRinging()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        // Un service démarré par startForegroundService DOIT appeler startForeground rapidement.
        startAsForeground()

        val container = (application as TacTimeApp).container
        if (!container.timer.onAlarm()) {      // alarme sans objet (annulée) ou reprogrammée
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (player == null) startRinging(container.settings.settings.value.timerVibrate, container.settings.settings.value.timerRamp)
        handler.removeCallbacks(autoStop)
        handler.postDelayed(autoStop, AUTO_STOP_MS)
        return START_NOT_STICKY
    }

    private val autoStop = Runnable {
        stopRinging()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf()
    }

    private fun startAsForeground() {
        val open = PendingIntent.getActivity(
            this, 3,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 4, stopIntent(this), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n: Notification = NotificationCompat.Builder(this, Notifications.CH_ALARM)
            .setSmallIcon(R.drawable.ic_timer)
            .setContentTitle("Minuteur terminé")
            .setContentText("Appuyez pour ouvrir TacTime")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .addAction(0, "Arrêter", stop)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, Notifications.ID_ALARM, n, type)
    }

    private fun startRinging(vibrate: Boolean, ramp: Boolean) {
        val haptics = (application as TacTimeApp).container.haptics
        try {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            requestAudioFocus(attrs)
            val mp = MediaPlayer()
            mp.setAudioAttributes(attrs)
            mp.setDataSource(this, uri)
            mp.isLooping = true
            val start = if (ramp) 0.1f else 1f
            mp.setVolume(start, start)
            // Préparation asynchrone : ne bloque pas le thread principal (sonnerie sur stockage lent).
            mp.setOnPreparedListener { p -> if (player === p) p.start() }
            mp.setOnErrorListener { _, _, _ -> true } // sonnerie illisible : vibration et écran de fin restent actifs
            player = mp
            mp.prepareAsync()
            if (ramp) { rampStep = 0; handler.postDelayed(rampTick, RAMP_STEP_MS) }
        } catch (_: Exception) {
            player = null // pas de sonnerie disponible : la vibration et l'écran de fin restent actifs
        }
        if (vibrate) haptics.pattern(longArrayOf(0, 700, 500), 0)
    }

    /** Met en pause la musique / les podcasts le temps de la sonnerie. */
    private fun requestAudioFocus(attrs: AudioAttributes) {
        try {
            val am = getSystemService(AudioManager::class.java) ?: return
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { }
                .build()
            am.requestAudioFocus(req)
            focusRequest = req
        } catch (_: Exception) { /* sans focus, la sonnerie sonne quand même */ }
    }

    private fun abandonAudioFocus() {
        try {
            val req = focusRequest ?: return
            getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(req)
        } catch (_: Exception) { }
        focusRequest = null
    }

    /** Volume : 10 % -> 100 % en 20 s. */
    private val rampTick = object : Runnable {
        override fun run() {
            rampStep++
            val v = (0.1f + 0.9f * rampStep / RAMP_STEPS).coerceAtMost(1f)
            try { player?.setVolume(v, v) } catch (_: Exception) { }
            if (rampStep < RAMP_STEPS) handler.postDelayed(this, RAMP_STEP_MS)
        }
    }

    private fun stopRinging() {
        handler.removeCallbacksAndMessages(null)
        try { player?.stop() } catch (_: Exception) { }
        try { player?.release() } catch (_: Exception) { }
        player = null
        abandonAudioFocus()
        (application as TacTimeApp).container.haptics.cancel()
    }

    override fun onDestroy() {
        stopRinging()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "fr.tactime.action.ALARM_STOP"
        private const val AUTO_STOP_MS = 2 * 60 * 1000L
        private const val RAMP_STEPS = 40
        private const val RAMP_STEP_MS = 500L

        fun startIntent(ctx: Context) = Intent(ctx, AlarmService::class.java)
        fun stopIntent(ctx: Context) = Intent(ctx, AlarmService::class.java).setAction(ACTION_STOP)
    }
}
