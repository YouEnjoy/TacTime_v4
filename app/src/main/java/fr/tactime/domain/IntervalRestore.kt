package fr.tactime.domain

/** Calculs purs de reprise d'une séance d'intervalles après la mort du processus ou un redémarrage du téléphone. */
object IntervalRestore {
    /**
     * Temps écoulé d'une séance qui TOURNAIT au moment de la sauvegarde.
     * - même démarrage du téléphone : l'horloge monotone reste valide (précis) ;
     * - après redémarrage : on se rabat sur l'horloge murale (estimation) à partir du début du segment en cours.
     */
    fun elapsedMs(
        sameBoot: Boolean, nowNanos: Long, startNanos: Long,
        nowWallMs: Long, baseElapsedMs: Long, segmentWallMs: Long
    ): Long {
        val e = if (sameBoot) (nowNanos - startNanos) / 1_000_000L else baseElapsedMs + (nowWallMs - segmentWallMs)
        return e.coerceAtLeast(0L)
    }
}
