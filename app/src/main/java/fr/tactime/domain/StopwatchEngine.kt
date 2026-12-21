package fr.tactime.domain

enum class StopwatchStatus { IDLE, RUNNING, PAUSED }

/**
 * État du chronomètre. Le temps écoulé n'est JAMAIS accumulé tick par tick : il est calculé à la demande
 * à partir d'une référence monotone (SystemClock.elapsedRealtimeNanos) passée en paramètre.
 */
data class StopwatchState(
    val status: StopwatchStatus = StopwatchStatus.IDLE,
    val accumulatedNanos: Long = 0L,      // temps cumulé des segments terminés
    val segmentStartNanos: Long = 0L,     // elapsedRealtimeNanos au début du segment en cours
    val segmentStartWallMs: Long = 0L,    // heure murale au début du segment (secours après redémarrage)
    val sessionStartWallMs: Long = 0L,    // heure murale du premier démarrage (historique)
    val laps: List<Lap> = emptyList(),
    val estimatedAfterReboot: Boolean = false
) {
    fun elapsedNanos(nowNanos: Long): Long =
        if (status == StopwatchStatus.RUNNING) accumulatedNanos + (nowNanos - segmentStartNanos).coerceAtLeast(0L)
        else accumulatedNanos

    fun elapsedMs(nowNanos: Long): Long = elapsedNanos(nowNanos) / 1_000_000L

    fun lastLapTotalMs(): Long = laps.lastOrNull()?.totalMs ?: 0L

    /** Temps du tour en cours. */
    fun currentLapMs(nowNanos: Long): Long = (elapsedMs(nowNanos) - lastLapTotalMs()).coerceAtLeast(0L)

    val currentLapNumber: Int get() = laps.size + 1
}

object StopwatchEngine {
    fun start(s: StopwatchState, nowNanos: Long, wallMs: Long): StopwatchState = when (s.status) {
        StopwatchStatus.RUNNING -> s
        StopwatchStatus.IDLE -> StopwatchState(
            status = StopwatchStatus.RUNNING, accumulatedNanos = 0L,
            segmentStartNanos = nowNanos, segmentStartWallMs = wallMs, sessionStartWallMs = wallMs
        )
        StopwatchStatus.PAUSED -> s.copy(
            status = StopwatchStatus.RUNNING, segmentStartNanos = nowNanos, segmentStartWallMs = wallMs
        )
    }

    fun pause(s: StopwatchState, nowNanos: Long): StopwatchState {
        if (s.status != StopwatchStatus.RUNNING) return s
        return s.copy(status = StopwatchStatus.PAUSED, accumulatedNanos = s.elapsedNanos(nowNanos))
    }

    /** Enregistre un tour (uniquement en marche). */
    fun lap(s: StopwatchState, nowNanos: Long): StopwatchState {
        if (s.status != StopwatchStatus.RUNNING) return s
        val lap = LapMath.nextLap(s.laps, s.elapsedMs(nowNanos))
        return s.copy(laps = s.laps + lap)
    }

    fun reset(): StopwatchState = StopwatchState()

    /** Liste complète pour l'historique : tours enregistrés + tour en cours s'il a une durée. */
    fun finalLaps(s: StopwatchState, nowNanos: Long): List<Lap> {
        val total = s.elapsedMs(nowNanos)
        return if (total > s.lastLapTotalMs()) s.laps + LapMath.nextLap(s.laps, total) else s.laps
    }

    /**
     * Après un redémarrage du téléphone, elapsedRealtime repart de zéro : la référence monotone sauvegardée est
     * invalide. Pour un chrono qui tournait, on réancre sur l'horloge murale (estimation, signalée à l'utilisateur).
     */
    fun rebaseAfterReboot(s: StopwatchState, nowNanos: Long, wallNowMs: Long): StopwatchState {
        if (s.status != StopwatchStatus.RUNNING) return s
        val sinceMs = (wallNowMs - s.segmentStartWallMs).coerceAtLeast(0L)
        return s.copy(segmentStartNanos = nowNanos - sinceMs * 1_000_000L, estimatedAfterReboot = true)
    }
}
