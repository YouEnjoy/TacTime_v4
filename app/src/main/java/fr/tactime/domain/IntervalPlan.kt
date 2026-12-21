package fr.tactime.domain

enum class Phase { PREPARE, EFFORT, REST, DONE }

/** Formats de la maquette. CUSTOM = valeurs modifiées à la main (« Entraînement personnalisé »). */
enum class IntervalFormat(
    val id: String, val label: String,
    val effortSec: Int, val restSec: Int, val rounds: Int
) {
    TABATA("tabata", "Tabata 0:20 / 10x8", 20, 10, 8),
    HIIT("hiit", "HITT 0:40 / 0:20x10", 40, 20, 10),
    THIRTY_THIRTY("30_30", "30/30 0:30 / 0:30x10", 30, 30, 10),
    BOXING("boxing", "BOXING 3:00/1:00x12", 180, 60, 12),
    /** Pyramide 1-10-1 : l'effort du tour n vaut n × (champ « Effort » = unité), n = 1..10..1 (19 tours). */
    PYRAMID("pyramid", "PYRAMIDE 1-10-1", 10, 20, 19),
    /** EMOM : un intervalle (60 s par défaut) par tour ; repos = intervalle − effort ; la séance dure tours × intervalle. */
    EMOM("emom", "EMOM 12 min", 40, 20, 12),
    CUSTOM("custom", "Personnalisé", 40, 20, 8);

    companion object {
        fun fromId(id: String?): IntervalFormat = entries.firstOrNull { it.id == id } ?: CUSTOM
        /** Formats proposés comme pastilles (dans l'ordre de la maquette). */
        val chips: List<IntervalFormat> = listOf(TABATA, HIIT, THIRTY_THIRTY, BOXING, PYRAMID, EMOM)
    }
}

data class IntervalConfig(
    val format: IntervalFormat = IntervalFormat.HIIT,
    val prepSec: Int = 5,
    val effortSec: Int = 40,
    val restSec: Int = 20,
    val rounds: Int = 8,
    val vibrate: Boolean = true,
    val rampVolume: Boolean = false,
    /** EMOM : durée d'un intervalle (60 s = « chaque minute », 120 s = E2MOM…). */
    val emomIntervalSec: Int = 60,
    /** EMOM : exercices alternés, un par intervalle, repris en boucle. */
    val exercises: List<String> = emptyList()
) {
    companion object {
        const val MAX_ROUNDS = 99
        const val MAX_SEC = 59 * 60 + 55
        const val STEP_SEC = 5
        const val EMOM_MIN_INTERVAL = 10
        const val EMOM_MAX_INTERVAL = 600
        const val EMOM_DEFAULT_INTERVAL = 60
        const val MAX_EXERCISES = 8
        const val MAX_EXERCISE_NAME = 24

        fun forFormat(f: IntervalFormat, base: IntervalConfig): IntervalConfig {
            val c = base.copy(format = f, effortSec = f.effortSec, restSec = f.restSec, rounds = f.rounds)
            return if (f == IntervalFormat.EMOM) c.copy(emomIntervalSec = EMOM_DEFAULT_INTERVAL) else c
        }

        /** Noms d'exercices : espaces retirés, vides supprimés, longueur et nombre bornés. */
        fun cleanExercises(list: List<String>): List<String> =
            list.map { it.replace('\n', ' ').trim().take(MAX_EXERCISE_NAME) }.filter { it.isNotEmpty() }.take(MAX_EXERCISES)

        fun encodeExercises(list: List<String>): String = cleanExercises(list).joinToString("\n")

        fun decodeExercises(text: String?): List<String> =
            if (text.isNullOrBlank()) emptyList() else cleanExercises(text.split('\n'))
    }

    val isEmom: Boolean get() = format == IntervalFormat.EMOM

    /** Valeur maximale du champ « Effort » : tout l'intervalle en EMOM, sinon la borne générale. */
    val effortMax: Int get() = if (isEmom) emomIntervalSec else MAX_SEC

    /** EMOM « travail continu » : l'effort occupe tout l'intervalle (aucun repos, un signal à chaque intervalle). */
    val emomContinuous: Boolean get() = isEmom && effortSec >= emomIntervalSec

    /** Rétablit les invariants (valeurs lues sur disque, anciennes versions…). EMOM : repos = intervalle − effort. */
    fun normalized(): IntervalConfig {
        if (!isEmom) return copy(exercises = cleanExercises(exercises))
        val i = emomIntervalSec.coerceIn(EMOM_MIN_INTERVAL, EMOM_MAX_INTERVAL)
        val e = effortSec.coerceIn(STEP_SEC, i)
        return copy(emomIntervalSec = i, effortSec = e, restSec = i - e, exercises = cleanExercises(exercises))
    }

    /** Toute modification manuelle bascule en « personnalisé » ; EMOM garde repos = intervalle − effort ; Pyramide fige les tours. */
    fun withEffort(sec: Int): IntervalConfig {
        if (isEmom) {
            val e = sec.coerceIn(STEP_SEC, emomIntervalSec)
            return copy(effortSec = e, restSec = emomIntervalSec - e)
        }
        return copy(format = keepIfPyramid(), effortSec = sec.coerceIn(STEP_SEC, MAX_SEC))
    }

    fun withRest(sec: Int): IntervalConfig {
        if (isEmom) return this // repos dérivé de l'effort
        return copy(format = keepIfPyramid(), restSec = sec.coerceIn(0, MAX_SEC))
    }

    fun withRounds(n: Int): IntervalConfig {
        if (format == IntervalFormat.PYRAMID) return this // 19 tours imposés par le format
        if (isEmom) return copy(rounds = n.coerceIn(1, MAX_ROUNDS)) // reste en EMOM
        return copy(format = IntervalFormat.CUSTOM, rounds = n.coerceIn(1, MAX_ROUNDS))
    }

    fun withPrep(sec: Int): IntervalConfig = copy(prepSec = sec.coerceIn(0, 60))

    /** EMOM : change la durée de l'intervalle. Un travail continu le reste ; sinon l'effort est borné à l'intervalle. */
    fun withEmomInterval(sec: Int): IntervalConfig {
        if (!isEmom) return this
        val i = sec.coerceIn(EMOM_MIN_INTERVAL, EMOM_MAX_INTERVAL)
        val e = if (emomContinuous) i else effortSec.coerceAtMost(i)
        return copy(emomIntervalSec = i, effortSec = e, restSec = i - e)
    }

    /** EMOM : bascule « travail jusqu'à la fin de l'intervalle » (vrai) ou travail ≈ 2/3 + repos (faux). */
    fun withEmomContinuous(on: Boolean): IntervalConfig {
        if (!isEmom) return this
        val e = if (on) emomIntervalSec else maxOf(STEP_SEC, (emomIntervalSec * 2 / 3 / STEP_SEC) * STEP_SEC)
        return copy(effortSec = e, restSec = emomIntervalSec - e)
    }

    /** EMOM : règle le nombre d'intervalles pour approcher une durée totale en minutes (au moins 1 intervalle). */
    fun withEmomTotalMinutes(minutes: Int): IntervalConfig {
        if (!isEmom) return this
        return copy(rounds = (minutes * 60 / emomIntervalSec).coerceIn(1, MAX_ROUNDS))
    }

    fun withExercises(list: List<String>): IntervalConfig = copy(exercises = cleanExercises(list))

    /** Nom de la séance pour l'historique. */
    fun sessionTitle(): String =
        if (isEmom) (if (emomIntervalSec == 60) "EMOM $rounds min" else "EMOM $rounds×${TimeFormat.minSec(emomIntervalSec)}")
        else format.label

    /** « Minute » pour un EMOM classique (60 s), sinon « Intervalle ». */
    fun emomUnitLabel(): String = if (emomIntervalSec == 60) "Minute" else "Intervalle"

    private fun keepIfPyramid(): IntervalFormat =
        if (format == IntervalFormat.PYRAMID) IntervalFormat.PYRAMID else IntervalFormat.CUSTOM

    val roundsLocked: Boolean get() = format == IntervalFormat.PYRAMID
    val restLocked: Boolean get() = isEmom
}

data class Segment(
    val phase: Phase,
    val round: Int,          // 0 pour la préparation, 1..N sinon
    val durationMs: Long,
    val startMs: Long        // offset depuis le début de la séance
) {
    val endMs: Long get() = startMs + durationMs
}

data class IntervalProgress(
    val segmentIndex: Int,
    val phase: Phase,
    val round: Int,
    val totalRounds: Int,
    val remainingMs: Long,         // restant dans la phase
    val segmentDurationMs: Long,
    val elapsedMs: Long,
    val totalMs: Long,
    val finished: Boolean
) {
    val sessionFraction: Float get() = if (totalMs <= 0) 1f else (elapsedMs.toFloat() / totalMs).coerceIn(0f, 1f)
    val phaseFraction: Float get() = if (segmentDurationMs <= 0) 1f else (1f - remainingMs.toFloat() / segmentDurationMs).coerceIn(0f, 1f)
}

enum class AudioKind { COUNTDOWN_TICK, START_PREPARE, START_EFFORT, START_REST, END }

data class AudioEvent(val atMs: Long, val kind: AudioKind)

object IntervalPlanner {
    private fun pyramidMultiplier(index0: Int): Int = if (index0 < 10) index0 + 1 else 19 - index0

    fun effortMs(cfg: IntervalConfig, round: Int): Long {
        val base = cfg.effortSec * 1000L
        return if (cfg.format == IntervalFormat.PYRAMID) base * pyramidMultiplier(round - 1) else base
    }

    /** Repos qui suit l'effort : en EMOM, le reste de l'intervalle ; sinon le champ « Repos ». */
    private fun restMs(cfg: IntervalConfig): Long =
        if (cfg.isEmom) (cfg.emomIntervalSec - cfg.effortSec).coerceAtLeast(0) * 1000L else cfg.restSec * 1000L

    /**
     * Séquence : préparation, puis (effort, repos) × tours. Pas de repos après le dernier tour, sauf en EMOM où
     * chaque tour occupe un intervalle complet (séance = tours × intervalle, ex. 12 × 1:00 = 12:00).
     */
    fun build(cfg: IntervalConfig): List<Segment> {
        val out = ArrayList<Segment>()
        var t = 0L
        fun add(p: Phase, round: Int, ms: Long) {
            if (ms <= 0L) return
            out.add(Segment(p, round, ms, t)); t += ms
        }
        add(Phase.PREPARE, 0, cfg.prepSec * 1000L)
        for (r in 1..cfg.rounds) {
            add(Phase.EFFORT, r, effortMs(cfg, r))
            if (r < cfg.rounds || cfg.isEmom) add(Phase.REST, r, restMs(cfg))
        }
        return out
    }

    fun totalMs(cfg: IntervalConfig): Long = build(cfg).sumOf { it.durationMs }

    /** EMOM : exercice du tour [round] (alternance en boucle) ; null hors EMOM ou sans exercice défini. */
    fun exerciseFor(cfg: IntervalConfig, round: Int): String? {
        if (!cfg.isEmom || cfg.exercises.isEmpty() || round < 1) return null
        return cfg.exercises[(round - 1) % cfg.exercises.size]
    }

    /** Segment qui suit celui d'index [index] (null après le dernier) : aperçu « Suivant ». */
    fun next(plan: List<Segment>, index: Int): Segment? = plan.getOrNull(index + 1)

    /** Position dans la séance à un temps écoulé donné (calculée depuis l'horloge, jamais cumulée). */
    fun locate(plan: List<Segment>, cfg: IntervalConfig, elapsedMs: Long): IntervalProgress {
        val total = plan.lastOrNull()?.endMs ?: 0L
        val e = elapsedMs.coerceAtLeast(0L)
        if (plan.isEmpty() || e >= total) {
            return IntervalProgress(plan.size, Phase.DONE, cfg.rounds, cfg.rounds, 0L, 0L, total, total, true)
        }
        var lo = 0
        var hi = plan.size - 1
        while (lo < hi) { // recherche dichotomique du segment contenant e
            val mid = (lo + hi) / 2
            if (e >= plan[mid].endMs) lo = mid + 1 else hi = mid
        }
        val seg = plan[lo]
        return IntervalProgress(lo, seg.phase, seg.round, cfg.rounds, seg.endMs - e, seg.durationMs, e, total, false)
    }

    /** Événements sonores : début de chaque phase, tic aux 3 dernières secondes, fin de séance. */
    fun audioEvents(plan: List<Segment>): List<AudioEvent> {
        val ev = ArrayList<AudioEvent>()
        for (seg in plan) {
            ev.add(AudioEvent(seg.startMs, when (seg.phase) {
                Phase.PREPARE -> AudioKind.START_PREPARE
                Phase.EFFORT -> AudioKind.START_EFFORT
                else -> AudioKind.START_REST
            }))
            for (k in 3 downTo 1) {
                val at = seg.endMs - k * 1000L
                if (at > seg.startMs) ev.add(AudioEvent(at, AudioKind.COUNTDOWN_TICK))
            }
        }
        plan.lastOrNull()?.let { ev.add(AudioEvent(it.endMs, AudioKind.END)) }
        return ev.sortedBy { it.atMs }
    }
}
