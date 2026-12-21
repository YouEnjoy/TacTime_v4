package fr.tactime.domain

/** Formatage de durées. Pur Kotlin, sans dépendance Android. Les centièmes sont tronqués (jamais arrondis). */
object TimeFormat {
    private fun two(n: Long): String = if (n < 10) "0$n" else n.toString()

    /** "MM:SS", ou "HH:MM:SS" dès qu'une heure est atteinte. */
    fun main(ms: Long): String {
        val t = ms.coerceAtLeast(0L) / 1000L
        val h = t / 3600L
        val m = (t % 3600L) / 60L
        val s = t % 60L
        return if (h > 0) "${two(h)}:${two(m)}:${two(s)}" else "${two(m)}:${two(s)}"
    }

    fun centis(ms: Long): String = two((ms.coerceAtLeast(0L) % 1000L) / 10L)

    fun millis(ms: Long): String = (ms.coerceAtLeast(0L) % 1000L).toString().padStart(3, '0')

    /** "MM:SS.cc" ou "MM:SS.mmm". */
    fun lap(ms: Long, showMillis: Boolean = false): String =
        main(ms) + "." + (if (showMillis) millis(ms) else centis(ms))

    /** "HH:MM:SS" toujours (historique). */
    fun hms(ms: Long): String {
        val t = ms.coerceAtLeast(0L) / 1000L
        return "${two(t / 3600L)}:${two((t % 3600L) / 60L)}:${two(t % 60L)}"
    }

    /** Écart signé : "+00:01.23" (plus lent) / "-00:00.50" (plus rapide). */
    fun signed(deltaMs: Long, showMillis: Boolean = false): String {
        val sign = if (deltaMs < 0) "-" else "+"
        val abs = if (deltaMs < 0) -deltaMs else deltaMs
        return sign + lap(abs, showMillis)
    }

    /** "m:ss" (intervalles) ; ex. 465 s -> "7:45". */
    fun minSec(totalSec: Int): String {
        val t = totalSec.coerceAtLeast(0)
        return "${t / 60}:${if (t % 60 < 10) "0" else ""}${t % 60}"
    }
}
