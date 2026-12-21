package fr.tactime.core

import fr.tactime.domain.StopwatchStatus

/**
 * Actions du chrono + retours (son de clic, vibrations) selon les réglages COURANTS.
 * Partagé par les boutons à l'écran et les touches de volume pour garantir un comportement identique.
 */
class ChronoActions(private val c: AppContainer) {
    private fun click() { if (c.settings.settings.value.clickSound) c.clickPlayer.play() }

    fun start() { click(); c.stopwatch.start() }

    fun pause() { click(); c.stopwatch.pause() }

    fun toggle() { click(); c.stopwatch.toggle() }

    fun reset() { click(); c.stopwatch.reset() }

    fun lap() {
        if (c.stopwatch.state.value.status != StopwatchStatus.RUNNING) return
        click()
        c.stopwatch.lap() ?: return
        val s = c.settings.settings.value
        // « Vibrer à chaque nouveau tour » : double impulsion ; « Vibrer à chaque tour » : impulsion courte.
        if (s.vibrateNewLap) c.haptics.pattern(longArrayOf(0, 35, 70, 35))
        else if (s.vibrateLap) c.haptics.pulse(40)
    }
}
