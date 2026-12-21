package fr.tactime.domain

enum class TimerStatus { IDLE, RUNNING, PAUSED, FINISHED }

/** Compte à rebours. La fin est une échéance monotone (endNanos) + une échéance murale (endWallMs) pour AlarmManager. */
data class TimerState(
    val status: TimerStatus = TimerStatus.IDLE,
    val totalMs: Long = 0L,               // durée totale (durée initiale + temps ajouté)
    val remainingAtPauseMs: Long = 0L,
    val endNanos: Long = 0L,
    val endWallMs: Long = 0L,
    val startWallMs: Long = 0L
) {
    fun remainingMs(nowNanos: Long): Long = when (status) {
        TimerStatus.RUNNING -> ((endNanos - nowNanos) / 1_000_000L).coerceIn(0L, totalMs)
        TimerStatus.PAUSED -> remainingAtPauseMs
        TimerStatus.FINISHED -> 0L
        TimerStatus.IDLE -> 0L
    }

    fun elapsedMs(nowNanos: Long): Long = when (status) {
        TimerStatus.IDLE -> 0L
        TimerStatus.FINISHED -> totalMs
        else -> (totalMs - remainingMs(nowNanos)).coerceAtLeast(0L)
    }
}

object TimerEngine {
    const val MAX_MS = (99L * 3600L + 59L * 60L + 59L) * 1000L

    fun start(durationMs: Long, nowNanos: Long, wallMs: Long): TimerState {
        val d = durationMs.coerceIn(0L, MAX_MS)
        if (d <= 0L) return TimerState()
        return TimerState(TimerStatus.RUNNING, d, d, nowNanos + d * 1_000_000L, wallMs + d, wallMs)
    }

    fun pause(s: TimerState, nowNanos: Long, wallMs: Long): TimerState {
        if (s.status != TimerStatus.RUNNING) return s
        return s.copy(status = TimerStatus.PAUSED, remainingAtPauseMs = s.remainingMs(nowNanos))
    }

    fun resume(s: TimerState, nowNanos: Long, wallMs: Long): TimerState {
        if (s.status != TimerStatus.PAUSED) return s
        val r = s.remainingAtPauseMs
        return s.copy(status = TimerStatus.RUNNING, endNanos = nowNanos + r * 1_000_000L, endWallMs = wallMs + r)
    }

    /** Ajoute du temps (en marche ou en pause). Plafonné à [MAX_MS]. */
    fun addTime(s: TimerState, addMs: Long): TimerState = when (s.status) {
        TimerStatus.RUNNING -> {
            val add = addMs.coerceAtMost((MAX_MS - s.totalMs).coerceAtLeast(0L))
            s.copy(totalMs = s.totalMs + add, endNanos = s.endNanos + add * 1_000_000L, endWallMs = s.endWallMs + add)
        }
        TimerStatus.PAUSED -> {
            val add = addMs.coerceAtMost((MAX_MS - s.totalMs).coerceAtLeast(0L))
            s.copy(totalMs = s.totalMs + add, remainingAtPauseMs = s.remainingAtPauseMs + add)
        }
        else -> s
    }

    fun finish(s: TimerState): TimerState =
        if (s.status == TimerStatus.RUNNING || s.status == TimerStatus.PAUSED) s.copy(status = TimerStatus.FINISHED, remainingAtPauseMs = 0L) else s

    fun reset(): TimerState = TimerState()

    /** Réancrage après redémarrage du téléphone, à partir de l'échéance murale (qui, elle, reste valide). */
    fun rebaseAfterReboot(s: TimerState, nowNanos: Long, wallNowMs: Long): TimerState {
        if (s.status != TimerStatus.RUNNING) return s
        val remaining = (s.endWallMs - wallNowMs).coerceAtLeast(0L)
        return s.copy(endNanos = nowNanos + remaining * 1_000_000L)
    }
}

/**
 * Changement manuel de l'heure du téléphone : l'échéance monotone (endNanos) reste juste, c'est l'échéance murale
 * qu'il faut recalculer pour reprogrammer l'alarme.
 */
fun TimerEngine.rebaseWallAfterTimeChange(s: TimerState, nowNanos: Long, wallNowMs: Long): TimerState {
    if (s.status != TimerStatus.RUNNING) return s
    return s.copy(endWallMs = wallNowMs + s.remainingMs(nowNanos))
}

/** Saisie au clavier : chiffres remplis de droite à gauche (HHMMSS). Interdit les valeurs incohérentes. */
object TimerInput {
    const val MAX_DIGITS = 6

    fun push(digits: String, d: Char): String {
        if (d !in '0'..'9') return digits
        val next = (digits + d).trimStart('0')
        if (next.length > MAX_DIGITS) return digits
        if (!isValid(next)) return digits
        return next
    }

    fun pushDoubleZero(digits: String): String = push(push(digits, '0'), '0')

    fun backspace(digits: String): String = digits.dropLast(1)

    private fun parts(digits: String): Triple<Int, Int, Int> {
        val p = digits.padStart(MAX_DIGITS, '0')
        return Triple(p.substring(0, 2).toInt(), p.substring(2, 4).toInt(), p.substring(4, 6).toInt())
    }

    fun isValid(digits: String): Boolean {
        val (_, m, s) = parts(digits)
        return m <= 59 && s <= 59
    }

    fun hms(digits: String): Triple<Int, Int, Int> = parts(digits)

    fun toMs(digits: String): Long {
        val (h, m, s) = parts(digits)
        return (h * 3600L + m * 60L + s) * 1000L
    }

    fun fromMs(ms: Long): String {
        val t = (ms / 1000L).coerceAtLeast(0L)
        val h = t / 3600L
        val m = (t % 3600L) / 60L
        val s = t % 60L
        return (h * 10000L + m * 100L + s).toString().let { if (it == "0") "" else it }
    }

    /** Ajoute des minutes à la saisie (pastilles 1m/3m/5m/10m) ; plafonne à 99:59:59. */
    fun addMinutes(digits: String, minutes: Int): String {
        val total = (toMs(digits) + minutes * 60_000L).coerceAtMost(TimerEngine.MAX_MS)
        return fromMs(total)
    }
}
