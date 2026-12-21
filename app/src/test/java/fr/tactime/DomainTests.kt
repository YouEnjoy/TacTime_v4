package fr.tactime

import fr.tactime.domain.*
import org.junit.Assert.*
import org.junit.Test

private const val MS = 1_000_000L // 1 ms en nanosecondes

class StopwatchTests {
    @Test fun startPauseResumeUsesMonotonicReference() {
        var s = StopwatchEngine.start(StopwatchState(), 1_000 * MS, 5000)
        // L'écran s'éteint 10 min : aucun tick, mais l'horloge monotone avance quand même.
        assertEquals(600_000L, s.elapsedMs(1_000 * MS + 600_000 * MS))
        s = StopwatchEngine.pause(s, 1_000 * MS + 600_000 * MS)
        assertEquals(StopwatchStatus.PAUSED, s.status)
        // En pause, le temps est figé.
        assertEquals(600_000L, s.elapsedMs(9_999_999 * MS))
        s = StopwatchEngine.start(s, 20_000_000 * MS, 7000)
        assertEquals(600_000L + 2_500L, s.elapsedMs(20_000_000 * MS + 2_500 * MS))
    }

    @Test fun lapsAreExactAndCumulative() {
        var s = StopwatchEngine.start(StopwatchState(), 0, 0)
        s = StopwatchEngine.lap(s, 12_340 * MS)
        s = StopwatchEngine.lap(s, 30_000 * MS)
        s = StopwatchEngine.lap(s, 41_005 * MS)
        assertEquals(listOf(12_340L, 17_660L, 11_005L), s.laps.map { it.lapMs })
        assertEquals(listOf(12_340L, 30_000L, 41_005L), s.laps.map { it.totalMs })
        assertEquals(4, s.currentLapNumber)
        assertEquals(995L, s.currentLapMs(42_000 * MS))
    }

    @Test fun lapIgnoredWhenNotRunning() {
        val s = StopwatchEngine.lap(StopwatchState(), 5 * MS)
        assertTrue(s.laps.isEmpty())
        val p = StopwatchEngine.pause(StopwatchEngine.start(StopwatchState(), 0, 0), 100 * MS)
        assertTrue(StopwatchEngine.lap(p, 200 * MS).laps.isEmpty())
    }

    @Test fun finalLapsIncludeCurrentLap() {
        var s = StopwatchEngine.start(StopwatchState(), 0, 0)
        s = StopwatchEngine.lap(s, 10_000 * MS)
        val f = StopwatchEngine.finalLaps(s, 25_000 * MS)
        assertEquals(2, f.size)
        assertEquals(15_000L, f[1].lapMs)
        assertEquals(25_000L, f[1].totalMs)
    }

    @Test fun rebootRebaseUsesWallClock() {
        val s = StopwatchEngine.start(StopwatchState(), 500_000 * MS, 1_000_000)
        val r = StopwatchEngine.rebaseAfterReboot(s, 3_000 * MS, 1_060_000) // 60 s plus tard (murale)
        assertTrue(r.estimatedAfterReboot)
        assertEquals(60_000L, r.elapsedMs(3_000 * MS))
    }

    @Test fun nanoPrecisionNoDrift() {
        val s = StopwatchEngine.start(StopwatchState(), 123_456_789L, 0)
        assertEquals(3_600_000L, s.elapsedMs(123_456_789L + 3_600_000L * MS))
    }
}

class LapMathTests {
    private fun laps(vararg ms: Long): List<Lap> {
        var tot = 0L
        return ms.mapIndexed { i, l -> tot += l; Lap(i + 1, l, tot) }
    }

    @Test fun deltaWorksWhenTimesIncreaseAndDecrease() {
        val l = laps(10_000, 12_500, 9_000)
        assertNull(LapMath.deltaVsPrevious(l, 0))
        assertEquals(2_500L, LapMath.deltaVsPrevious(l, 1))   // plus lent
        assertEquals(-3_500L, LapMath.deltaVsPrevious(l, 2))  // plus rapide
        assertEquals(0L, LapMath.deltaVsPrevious(laps(5000, 5000), 1))
    }

    @Test fun statsBestSlowestAverage() {
        val st = LapMath.stats(laps(10_000, 12_500, 9_000))
        assertEquals(3, st.count)
        assertEquals(9_000L, st.best!!.lapMs)
        assertEquals(12_500L, st.slowest!!.lapMs)
        assertEquals(31_500L, st.totalMs)
        assertEquals(10_500L, st.averageMs)
        assertEquals(0, LapMath.stats(emptyList()).count)
    }

    @Test fun gapVsBest() {
        val l = laps(10_000, 12_500, 9_000)
        assertEquals(1_000L, LapMath.gapVsBest(l, 0))
        assertEquals(0L, LapMath.gapVsBest(l, 2))
    }

    @Test fun cumulativeNeverRegresses() {
        val l = laps(10_000)
        assertEquals(0L, LapMath.nextLap(l, 4_000).lapMs)
    }

    @Test fun spreadAndAheadOfPrevious() {
        val l = laps(10_000, 12_500, 9_000)
        assertEquals(3_500L, LapMath.spreadMs(l))
        assertEquals(0L, LapMath.spreadMs(laps(5_000)))
        assertEquals(0L, LapMath.spreadMs(emptyList()))
        assertNull(LapMath.isAheadOfPrevious(emptyList(), 1_000))
        assertTrue(LapMath.isAheadOfPrevious(l, 8_999)!!)    // plus rapide que le tour précédent (9,0 s)
        assertTrue(LapMath.isAheadOfPrevious(l, 9_000)!!)    // égalité : pas encore plus lent
        assertFalse(LapMath.isAheadOfPrevious(l, 9_001)!!)   // plus lent
    }

    @Test fun codecRoundTrip() {
        val l = laps(10_000, 12_500)
        assertEquals(l, LapCodec.decode(LapCodec.encode(l)))
        assertTrue(LapCodec.decode("").isEmpty())
        assertTrue(LapCodec.decode("garbage;1,2").isEmpty())
    }
}

class FormatTests {
    @Test fun formats() {
        assertEquals("00:00", TimeFormat.main(0))
        assertEquals("01:05", TimeFormat.main(65_999))
        assertEquals("01:00:00", TimeFormat.main(3_600_000))
        assertEquals("65", TimeFormat.centis(65_659))
        assertEquals("01:05.99", TimeFormat.lap(65_999))
        assertEquals("01:05.999", TimeFormat.lap(65_999, true))
        assertEquals("00:00:05", TimeFormat.hms(5_400))
        assertEquals("+00:01.23", TimeFormat.signed(1_230))
        assertEquals("-00:00.50", TimeFormat.signed(-500))
        assertEquals("7:45", TimeFormat.minSec(465))
    }
}

class TimerTests {
    @Test fun countdownAndPause() {
        var t = TimerEngine.start(180_000, 0, 1_000_000)
        assertEquals(179_000L, t.remainingMs(1_000 * MS))
        t = TimerEngine.pause(t, 60_000 * MS, 1_060_000)
        assertEquals(120_000L, t.remainingMs(999_999 * MS))
        t = TimerEngine.resume(t, 500_000 * MS, 2_000_000)
        assertEquals(2_000_000L + 120_000L, t.endWallMs)
        assertEquals(0L, t.remainingMs(500_000 * MS + 130_000 * MS))
    }

    @Test fun addTimeRunningAndPaused() {
        var t = TimerEngine.start(60_000, 0, 0)
        t = TimerEngine.addTime(t, 60_000)
        assertEquals(120_000L, t.totalMs)
        assertEquals(110_000L, t.remainingMs(10_000 * MS))
        t = TimerEngine.pause(t, 10_000 * MS, 10_000)
        t = TimerEngine.addTime(t, 300_000)
        assertEquals(410_000L, t.remainingMs(0))
    }

    @Test fun zeroDurationDoesNotStart() {
        assertEquals(TimerStatus.IDLE, TimerEngine.start(0, 0, 0).status)
    }

    @Test fun rebaseAfterRebootUsesWallDeadline() {
        val t = TimerEngine.start(600_000, 100_000 * MS, 5_000_000)
        val r = TimerEngine.rebaseAfterReboot(t, 2_000 * MS, 5_000_000 + 200_000)
        assertEquals(400_000L, r.remainingMs(2_000 * MS))
    }

    @Test fun elapsedForHistory() {
        var t = TimerEngine.start(60_000, 0, 0)
        assertEquals(15_000L, t.elapsedMs(15_000 * MS))
        t = TimerEngine.finish(t)
        assertEquals(60_000L, t.elapsedMs(0))
    }
}

class TimerInputTests {
    @Test fun digitsFillFromRight() {
        var d = ""
        d = TimerInput.push(d, '1'); d = TimerInput.push(d, '3'); d = TimerInput.push(d, '0')
        assertEquals("130", d)
        assertEquals(90_000L, TimerInput.toMs(d)) // 1 min 30 s
    }

    @Test fun rejectsInconsistentValues() {
        assertEquals("59", TimerInput.push("5", '9'))     // 59 s : valide
        assertEquals("59", TimerInput.push("59", '9'))    // 5 min 99 s : refusé, la saisie reste inchangée
        assertFalse(TimerInput.isValid("60"))
        assertFalse(TimerInput.isValid("6000"))
        assertTrue(TimerInput.isValid("5959"))
    }

    @Test fun maxSixDigitsAndLeadingZeros() {
        assertEquals("", TimerInput.push("", '0'))
        assertEquals("", TimerInput.pushDoubleZero(""))
        assertEquals("100", TimerInput.pushDoubleZero("1"))
        assertEquals("123456", TimerInput.push("12345", '6'))
        assertEquals("123456", TimerInput.push("123456", '7')) // 7e chiffre refusé
    }

    @Test fun backspaceAndPresets() {
        assertEquals("13", TimerInput.backspace("130"))
        assertEquals("", TimerInput.backspace(""))
        assertEquals("500", TimerInput.fromMs(300_000L))   // 5 min
        assertEquals("300", TimerInput.fromMs(180_000L)) // 3 min = 03:00 -> "300"
        assertEquals("1000", TimerInput.fromMs(600_000L)) // 10 min
        assertEquals("", TimerInput.fromMs(0))
        assertEquals("400", TimerInput.addMinutes("300", 1))
    }
}

class IntervalTests {
    @Test fun maquetteTotalIs745() {
        val cfg = IntervalConfig(IntervalFormat.HIIT, 5, 40, 20, 8)
        assertEquals(465_000L, IntervalPlanner.totalMs(cfg)) // 7:45 comme la maquette
        assertEquals("7:45", TimeFormat.minSec((IntervalPlanner.totalMs(cfg) / 1000).toInt()))
    }

    @Test fun planStructure() {
        val cfg = IntervalConfig(IntervalFormat.CUSTOM, 5, 40, 20, 3)
        val p = IntervalPlanner.build(cfg)
        assertEquals(listOf(Phase.PREPARE, Phase.EFFORT, Phase.REST, Phase.EFFORT, Phase.REST, Phase.EFFORT), p.map { it.phase })
        assertEquals(listOf(0, 1, 1, 2, 2, 3), p.map { it.round })
        assertEquals(p.last().endMs, IntervalPlanner.totalMs(cfg))
        for (i in 1 until p.size) assertEquals(p[i - 1].endMs, p[i].startMs) // aucun trou
    }

    @Test fun zeroPrepAndZeroRestAreSkipped() {
        val p = IntervalPlanner.build(IntervalConfig(IntervalFormat.CUSTOM, 0, 30, 0, 2))
        assertEquals(listOf(Phase.EFFORT, Phase.EFFORT), p.map { it.phase })
    }

    @Test fun locateIsClockBased() {
        val cfg = IntervalConfig(IntervalFormat.CUSTOM, 5, 40, 20, 8)
        val p = IntervalPlanner.build(cfg)
        var g = IntervalPlanner.locate(p, cfg, 0)
        assertEquals(Phase.PREPARE, g.phase); assertEquals(5_000L, g.remainingMs)
        g = IntervalPlanner.locate(p, cfg, 5_000)
        assertEquals(Phase.EFFORT, g.phase); assertEquals(1, g.round); assertEquals(40_000L, g.remainingMs)
        g = IntervalPlanner.locate(p, cfg, 45_000)
        assertEquals(Phase.REST, g.phase); assertEquals(20_000L, g.remainingMs)
        g = IntervalPlanner.locate(p, cfg, 65_000 + 39_999)
        assertEquals(Phase.EFFORT, g.phase); assertEquals(2, g.round); assertEquals(1L, g.remainingMs)
        // saut de 10 minutes (écran éteint) : on retombe exactement au bon endroit / fin de séance
        g = IntervalPlanner.locate(p, cfg, 465_000)
        assertTrue(g.finished); assertEquals(Phase.DONE, g.phase)
        g = IntervalPlanner.locate(p, cfg, 99_999_999)
        assertTrue(g.finished)
        assertEquals(1f, g.sessionFraction, 0.0001f)
    }

    @Test fun pyramidEfforts() {
        val cfg = IntervalConfig.forFormat(IntervalFormat.PYRAMID, IntervalConfig())
        assertEquals(19, cfg.rounds)
        val efforts = IntervalPlanner.build(cfg).filter { it.phase == Phase.EFFORT }.map { it.durationMs / 10_000L }
        assertEquals(listOf(1L,2L,3L,4L,5L,6L,7L,8L,9L,10L,9L,8L,7L,6L,5L,4L,3L,2L,1L), efforts)
        assertTrue(cfg.roundsLocked)
        assertEquals(19, cfg.withRounds(3).rounds)
    }

    @Test fun emomKeepsMinuteCadence() {
        val cfg = IntervalConfig.forFormat(IntervalFormat.EMOM, IntervalConfig()).withEffort(45)
        assertEquals(45, cfg.effortSec); assertEquals(15, cfg.restSec)
        assertEquals(cfg, cfg.withRest(5)) // repos verrouillé
        val p = IntervalPlanner.build(cfg.copy(prepSec = 0))
        // EMOM : chaque tour occupe un intervalle COMPLET (repos de fin inclus) => exactement 12 × 1:00
        assertEquals(12 * 60_000L, p.last().endMs)
    }

    @Test fun emomIntervalAndTotalDuration() {
        // E2MOM : intervalle 2:00, effort 1:30 (repos 0:30 déduit), 5 intervalles = 10:00
        var cfg = IntervalConfig.forFormat(IntervalFormat.EMOM, IntervalConfig()).copy(prepSec = 0)
        cfg = cfg.withEmomInterval(120).withEffort(90).withRounds(5)
        assertEquals(IntervalFormat.EMOM, cfg.format)           // changer les tours ne quitte plus l'EMOM
        assertEquals(30, cfg.restSec)
        assertEquals(10 * 60_000L, IntervalPlanner.totalMs(cfg))
        val p = IntervalPlanner.build(cfg)
        assertEquals(10, p.size)                                // 5 × (effort + repos)
        assertEquals(listOf(Phase.EFFORT, Phase.REST), p.take(2).map { it.phase })
        // chaque tour démarre exactement à un multiple de l'intervalle
        assertEquals(listOf(0L, 120_000L, 240_000L, 360_000L, 480_000L), p.filter { it.phase == Phase.EFFORT }.map { it.startMs })
    }

    @Test fun emomEffortNeverExceedsInterval() {
        val cfg = IntervalConfig.forFormat(IntervalFormat.EMOM, IntervalConfig())
        assertEquals(60, cfg.withEffort(500).effortSec)
        assertEquals(0, cfg.withEffort(500).restSec)
        assertEquals(5, cfg.withEffort(0).effortSec)
        // réduire l'intervalle en dessous de l'effort ramène l'effort à l'intervalle
        val shorter = cfg.withEmomInterval(30)
        assertEquals(30, shorter.emomIntervalSec); assertEquals(30, shorter.effortSec); assertEquals(0, shorter.restSec)
        // bornes de l'intervalle
        assertEquals(IntervalConfig.EMOM_MIN_INTERVAL, cfg.withEmomInterval(1).emomIntervalSec)
        assertEquals(IntervalConfig.EMOM_MAX_INTERVAL, cfg.withEmomInterval(99_999).emomIntervalSec)
    }

    @Test fun emomContinuousWork() {
        var cfg = IntervalConfig.forFormat(IntervalFormat.EMOM, IntervalConfig()).copy(prepSec = 0, rounds = 3)
        assertFalse(cfg.emomContinuous)
        cfg = cfg.withEmomContinuous(true)
        assertTrue(cfg.emomContinuous); assertEquals(0, cfg.restSec)
        val p = IntervalPlanner.build(cfg)
        assertEquals(listOf(Phase.EFFORT, Phase.EFFORT, Phase.EFFORT), p.map { it.phase })   // aucun repos
        assertEquals(180_000L, p.last().endMs)
        // l'intervalle change : le travail continu le reste
        val c2 = cfg.withEmomInterval(90)
        assertTrue(c2.emomContinuous); assertEquals(90, c2.effortSec)
        // retour au mode effort + repos : 2/3 de l'intervalle arrondi à 5 s (60 s -> 40 s)
        val c3 = cfg.withEmomContinuous(false)
        assertEquals(40, c3.effortSec); assertEquals(20, c3.restSec); assertFalse(c3.emomContinuous)
    }

    @Test fun emomTotalMinutesPresets() {
        val cfg = IntervalConfig.forFormat(IntervalFormat.EMOM, IntervalConfig())
        assertEquals(20, cfg.withEmomTotalMinutes(20).rounds)                       // 20 min / 1:00
        assertEquals(10, cfg.withEmomInterval(120).withEmomTotalMinutes(20).rounds)  // 20 min / 2:00
        assertEquals(1, cfg.withEmomInterval(600).withEmomTotalMinutes(1).rounds)    // au moins 1 intervalle
        assertEquals(IntervalConfig.MAX_ROUNDS, cfg.withEmomInterval(10).withEmomTotalMinutes(600).rounds)
        // hors EMOM : sans effet
        val hiit = IntervalConfig.forFormat(IntervalFormat.HIIT, IntervalConfig())
        assertEquals(hiit, hiit.withEmomTotalMinutes(20))
    }

    @Test fun emomExercisesAlternate() {
        val cfg = IntervalConfig.forFormat(IntervalFormat.EMOM, IntervalConfig())
            .withExercises(listOf("  Pompes ", "", "Squats", "Burpees"))
        assertEquals(listOf("Pompes", "Squats", "Burpees"), cfg.exercises)          // nettoyés
        assertEquals("Pompes", IntervalPlanner.exerciseFor(cfg, 1))
        assertEquals("Squats", IntervalPlanner.exerciseFor(cfg, 2))
        assertEquals("Burpees", IntervalPlanner.exerciseFor(cfg, 3))
        assertEquals("Pompes", IntervalPlanner.exerciseFor(cfg, 4))                 // boucle
        assertNull(IntervalPlanner.exerciseFor(cfg, 0))
        assertNull(IntervalPlanner.exerciseFor(IntervalConfig(), 1))                // hors EMOM
        assertNull(IntervalPlanner.exerciseFor(cfg.copy(exercises = emptyList()), 1))
        // bornes : 8 exercices max, 24 caractères max
        val many = cfg.withExercises((1..12).map { "Ex$it" })
        assertEquals(IntervalConfig.MAX_EXERCISES, many.exercises.size)
        assertEquals(IntervalConfig.MAX_EXERCISE_NAME, cfg.withExercises(listOf("x".repeat(60))).exercises[0].length)
    }

    @Test fun exercisesCodecAndNormalization() {
        val l = listOf("Pompes", "Squats sautés")
        assertEquals(l, IntervalConfig.decodeExercises(IntervalConfig.encodeExercises(l)))
        assertTrue(IntervalConfig.decodeExercises(null).isEmpty())
        assertTrue(IntervalConfig.decodeExercises("  \n ").isEmpty())
        // une config EMOM incohérente lue sur disque est remise d'équerre
        val bad = IntervalConfig(IntervalFormat.EMOM, 5, 500, 7, 12, emomIntervalSec = 60)
        val ok = bad.normalized()
        assertEquals(60, ok.effortSec); assertEquals(0, ok.restSec)
        val bad2 = IntervalConfig(IntervalFormat.EMOM, 5, 40, 99, 12, emomIntervalSec = 3)
        assertEquals(IntervalConfig.EMOM_MIN_INTERVAL, bad2.normalized().emomIntervalSec)
    }

    @Test fun emomTitlesAndLabels() {
        val m = IntervalConfig.forFormat(IntervalFormat.EMOM, IntervalConfig())
        assertEquals("EMOM 12 min", m.sessionTitle())
        assertEquals("Minute", m.emomUnitLabel())
        val e2 = m.withEmomInterval(120).withRounds(6)
        assertEquals("EMOM 6×2:00", e2.sessionTitle())
        assertEquals("Intervalle", e2.emomUnitLabel())
        assertEquals(IntervalFormat.TABATA.label, IntervalConfig.forFormat(IntervalFormat.TABATA, IntervalConfig()).sessionTitle())
    }

    @Test fun manualEditSwitchesToCustom() {
        val cfg = IntervalConfig.forFormat(IntervalFormat.TABATA, IntervalConfig())
        assertEquals(IntervalFormat.CUSTOM, cfg.withEffort(25).format)
        assertEquals(IntervalFormat.CUSTOM, cfg.withRounds(9).format)
        assertEquals(IntervalFormat.CUSTOM, cfg.withRest(15).format)
        assertEquals(IntervalFormat.TABATA, cfg.withPrep(10).format) // préparation ne change pas le format
        assertEquals(99, cfg.withRounds(500).rounds)
        assertEquals(1, cfg.withRounds(-3).rounds)
    }

    @Test fun nextSegmentPreview() {
        val cfg = IntervalConfig(IntervalFormat.CUSTOM, 5, 40, 20, 2)
        val p = IntervalPlanner.build(cfg)
        assertEquals(Phase.EFFORT, IntervalPlanner.next(p, 0)!!.phase)   // après la préparation
        assertEquals(Phase.REST, IntervalPlanner.next(p, 1)!!.phase)
        assertNull(IntervalPlanner.next(p, p.size - 1))                   // rien après le dernier
    }

    @Test fun audioEventsOrderedAndComplete() {
        val cfg = IntervalConfig(IntervalFormat.CUSTOM, 5, 10, 5, 2)
        val plan = IntervalPlanner.build(cfg)
        val ev = IntervalPlanner.audioEvents(plan)
        assertEquals(ev.sortedBy { it.atMs }, ev)
        assertEquals(AudioKind.END, ev.last().kind)
        assertEquals(plan.last().endMs, ev.last().atMs)
        assertEquals(plan.size, ev.count { it.kind != AudioKind.COUNTDOWN_TICK && it.kind != AudioKind.END })
        // la préparation de 5 s : tics à 2 s, 3 s, 4 s
        assertEquals(listOf(2_000L, 3_000L, 4_000L), ev.filter { it.kind == AudioKind.COUNTDOWN_TICK && it.atMs < 5_000 }.map { it.atMs })
    }
}

class PresetTests {
    @Test fun validation() {
        assertNotNull(TimerPreset.validate("", "5", emptyList()))
        assertNotNull(TimerPreset.validate("Thé", "0", emptyList()))
        assertNotNull(TimerPreset.validate("Thé", "1141", emptyList()))
        assertNotNull(TimerPreset.validate("Thé", "abc", emptyList()))
        assertNotNull(TimerPreset.validate("thé", "5", listOf(TimerPreset("Thé", 3))))
        assertNull(TimerPreset.validate("Thé", "1140", emptyList()))
        assertNull(TimerPreset.validate("Pause", "1", emptyList()))
    }

    @Test fun codec() {
        val l = listOf(TimerPreset("Thé", 3), TimerPreset("Pause", 15))
        assertEquals(l, TimerPreset.decode(TimerPreset.encode(l)))
        assertTrue(TimerPreset.decode(null).isEmpty())
    }
}

class IntervalRestoreTests {
    @Test fun sameBootUsesMonotonicClock() {
        // Séance démarrée à t=1000 ms (monotone) ; l'appli revient 90 s plus tard : 90 s écoulées.
        val e = IntervalRestore.elapsedMs(true, 91_000 * MS, 1_000 * MS, 9_999_999L, 0L, 0L)
        assertEquals(90_000L, e)
    }

    @Test fun afterRebootFallsBackOnWallClock() {
        // Segment commencé à 20 s de séance, à l'heure murale 1_000_000 ; 45 s murales plus tard -> 65 s.
        val e = IntervalRestore.elapsedMs(false, 5 * MS, 999_999_999 * MS, 1_045_000L, 20_000L, 1_000_000L)
        assertEquals(65_000L, e)
    }

    @Test fun neverNegative() {
        assertEquals(0L, IntervalRestore.elapsedMs(true, 10 * MS, 50 * MS, 0L, 0L, 0L))
        assertEquals(0L, IntervalRestore.elapsedMs(false, 0L, 0L, 100L, 0L, 5_000L))
    }

    @Test fun restoredSessionStaysInsidePlan() {
        val plan = IntervalPlanner.build(IntervalConfig())
        val total = plan.last().endMs
        val e = IntervalRestore.elapsedMs(true, (total / 2) * MS + 7 * MS, 7 * MS, 0L, 0L, 0L)
        assertTrue(e in 1 until total)
    }
}

class TimerTimeChangeTests {
    @Test fun wallDeadlineIsRecomputedFromMonotonicDeadline() {
        // Minuteur de 10 min lancé à t=0 ; à t=4 min l'utilisateur recule l'heure d'une heure.
        val s = TimerEngine.start(600_000L, 0L, 1_000_000L)
        val nowNanos = 240_000 * MS
        val n = TimerEngine.rebaseWallAfterTimeChange(s, nowNanos, 1_240_000L - 3_600_000L)
        assertEquals(360_000L, n.remainingMs(nowNanos))
        assertEquals(1_240_000L - 3_600_000L + 360_000L, n.endWallMs)
    }

    @Test fun ignoredWhenNotRunning() {
        val paused = TimerEngine.pause(TimerEngine.start(60_000L, 0L, 0L), 10_000 * MS, 10_000L)
        assertEquals(paused, TimerEngine.rebaseWallAfterTimeChange(paused, 20_000 * MS, 20_000L))
    }
}
