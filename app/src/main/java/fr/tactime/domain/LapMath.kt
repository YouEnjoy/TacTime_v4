package fr.tactime.domain

/** Un tour : temps individuel et temps cumulé, en millisecondes. */
data class Lap(val number: Int, val lapMs: Long, val totalMs: Long)

data class LapStats(
    val count: Int,
    val totalMs: Long,
    val best: Lap?,
    val slowest: Lap?,
    val averageMs: Long
)

object LapMath {
    /** Construit le tour suivant à partir du temps cumulé courant. Le cumul ne peut jamais régresser. */
    fun nextLap(previous: List<Lap>, currentTotalMs: Long): Lap {
        val lastTotal = previous.lastOrNull()?.totalMs ?: 0L
        val total = if (currentTotalMs < lastTotal) lastTotal else currentTotalMs
        return Lap(previous.size + 1, total - lastTotal, total)
    }

    fun stats(laps: List<Lap>): LapStats {
        if (laps.isEmpty()) return LapStats(0, 0L, null, null, 0L)
        val best = laps.minByOrNull { it.lapMs }
        val slowest = laps.maxByOrNull { it.lapMs }
        val total = laps.last().totalMs
        return LapStats(laps.size, total, best, slowest, total / laps.size)
    }

    /** Écart du tour d'index [index] par rapport au précédent (>0 : plus lent, <0 : plus rapide). Null pour le 1er. */
    fun deltaVsPrevious(laps: List<Lap>, index: Int): Long? {
        if (index <= 0 || index >= laps.size) return null
        return laps[index].lapMs - laps[index - 1].lapMs
    }

    /** Amplitude entre le tour le plus lent et le meilleur (0 s'il y a moins de 2 tours). */
    fun spreadMs(laps: List<Lap>): Long {
        if (laps.size < 2) return 0L
        return laps.maxOf { it.lapMs } - laps.minOf { it.lapMs }
    }

    /**
     * Le tour en cours (déjà [currentLapMs]) est-il en avance sur le tour précédent ?
     * Null s'il n'y a pas de tour précédent. Égalité = en avance (pas encore plus lent).
     */
    fun isAheadOfPrevious(laps: List<Lap>, currentLapMs: Long): Boolean? {
        val prev = laps.lastOrNull() ?: return null
        return currentLapMs <= prev.lapMs
    }

    /** Écart par rapport au meilleur tour (toujours >= 0). */
    fun gapVsBest(laps: List<Lap>, index: Int): Long? {
        if (index < 0 || index >= laps.size) return null
        val best = laps.minOf { it.lapMs }
        return laps[index].lapMs - best
    }
}

/** Sérialisation texte simple (sans org.json) : "n,lapMs,totalMs;n,lapMs,totalMs". */
object LapCodec {
    fun encode(laps: List<Lap>): String = laps.joinToString(";") { "${it.number},${it.lapMs},${it.totalMs}" }

    fun decode(text: String?): List<Lap> {
        if (text.isNullOrBlank()) return emptyList()
        return text.split(';').mapNotNull { part ->
            val f = part.split(',')
            if (f.size != 3) return@mapNotNull null
            val n = f[0].toIntOrNull() ?: return@mapNotNull null
            val l = f[1].toLongOrNull() ?: return@mapNotNull null
            val t = f[2].toLongOrNull() ?: return@mapNotNull null
            Lap(n, l, t)
        }
    }
}
