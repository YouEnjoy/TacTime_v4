package fr.tactime.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.math.PI
import kotlin.math.sin

/** Vibrations. Utilise l'usage « alarme » pour continuer à vibrer écran éteint / en arrière-plan. */
class Haptics(context: Context) {
    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") (context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
    } catch (_: Exception) { null }

    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun run(effect: VibrationEffect) {
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            @Suppress("DEPRECATION")
            v.vibrate(effect, attrs)
        } catch (_: Exception) { /* appareil sans vibreur / refus système : sans gravité */ }
    }

    fun pulse(ms: Long) = run(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))

    fun pattern(timings: LongArray, repeatIndex: Int = -1) = run(VibrationEffect.createWaveform(timings, repeatIndex))

    fun cancel() { try { vibrator?.cancel() } catch (_: Exception) { } }
}

/** « Son de clic » : petit clic synthétisé (indépendant du réglage système « sons tactiles »). */
class ClickPlayer {
    private val track: AudioTrack? = try {
        val sr = 22050
        val n = sr * 25 / 1000
        val pcm = ShortArray(n) { i ->
            val env = 1.0 - i / n.toDouble()
            (sin(2.0 * PI * 1800.0 * i / sr) * env * 0.5 * Short.MAX_VALUE).toInt().toShort()
        }
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
            )
            .setBufferSizeInBytes(n * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        t.write(pcm, 0, n)
        t
    } catch (_: Exception) { null }

    fun play() {
        val t = track ?: return
        try {
            t.stop()
            t.setPlaybackHeadPosition(0)
            t.play()
        } catch (_: Exception) { }
    }
}
