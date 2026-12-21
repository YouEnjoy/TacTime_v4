package fr.tactime.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.tactime.R
import fr.tactime.core.AppContainer
import fr.tactime.ui.components.HeaderBar
import fr.tactime.ui.components.TacClickable
import fr.tactime.ui.components.ToggleRow
import fr.tactime.ui.theme.LocalTacTheme
import fr.tactime.ui.theme.TacColors
import fr.tactime.ui.theme.TacText
import fr.tactime.ui.theme.TacThemes

@Composable
fun SettingsScreen(c: AppContainer, onBack: () -> Unit) {
    val s by c.settings.settings.collectAsStateWithLifecycle()
    val theme = LocalTacTheme.current
    val upd = c.settings::update

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
        // L'engrenage de la maquette est conservé comme simple ornement (non cliquable : on est déjà dans les paramètres).
        HeaderBar("Paramètres", onBack, onSettings = null, showGearDecoration = true)

        Section("APPARENCE")
        // 12 apparences (2 couleurs + 10 fonds) : deux rangées de 6 cases.
        Column(
            Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp)).background(TacColors.CardSettings).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TacThemes.all.chunked(6).forEach { rowThemes ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowThemes.forEach { t ->
                        val selected = t.id == s.theme
                        TacClickable(
                            modifier = Modifier.size(36.dp).clip(RoundedCornerShape(4.dp)).background(t.square)
                                .border(if (selected) 2.dp else 0.dp, if (selected) Color.White else Color.Transparent, RoundedCornerShape(4.dp)),
                            onClick = { upd { it.copy(theme = t.id) } }
                        ) { Text("${t.id}", style = TacText.Body.copy(fontSize = 13.sp, color = if (selected) Color.White else Color(0xFFD0D6D6))) }
                    }
                }
            }
        }

        Section("CHRONOMÈTRE")
        Card {
            ToggleRow(R.drawable.ic_quicktime, "Afficher les centièmes de seconde (.cc)", s.showCentis) { v -> upd { it.copy(showCentis = v) } }
            ToggleRow(R.drawable.ic_vibrator, "Vibrer à chaque tour", s.vibrateLap) { v -> upd { it.copy(vibrateLap = v) } }
            ToggleRow(R.drawable.ic_sounds, "Son de clic", s.clickSound) { v -> upd { it.copy(clickSound = v) } }
            ToggleRow(R.drawable.ic_volume, "Touches de volume pour le chrono", s.volumeKeys) { v -> upd { it.copy(volumeKeys = v) } }
            ToggleRow(R.drawable.ic_screen_on, "Garder l'écran allumé pendant l'usage", s.keepScreenOn) { v -> upd { it.copy(keepScreenOn = v) } }
            ToggleRow(R.drawable.ic_laps, "Flash à chaque tour", s.flashLap) { v -> upd { it.copy(flashLap = v) } }
            ToggleRow(R.drawable.ic_stopwatch, "Chrono et minuteur dans les notifications", s.liveNotification) { v -> upd { it.copy(liveNotification = v) } }
        }

        Section("ALARME DU MINUTEUR")
        Card {
            ToggleRow(R.drawable.ic_vibrator, "Vibrer à l'alarme", s.timerVibrate) { v -> upd { it.copy(timerVibrate = v) } }
            ToggleRow(R.drawable.ic_volume, "Augmenter le volume peu à peu", s.timerRamp) { v -> upd { it.copy(timerRamp = v) } }
        }

        Section("PARAMÈTRE DES TOURS")
        Card {
            ToggleRow(R.drawable.ic_vibrator, "Afficher le temps du tour précédent.", s.showPrevLap) { v -> upd { it.copy(showPrevLap = v) } }
            ToggleRow(R.drawable.ic_volume, "Afficher le meilleur tour.", s.showBest) { v -> upd { it.copy(showBest = v) } }
            ToggleRow(R.drawable.ic_slow, "Afficher le tour le plus lent.", s.showSlowest) { v -> upd { it.copy(showSlowest = v) } }
            ToggleRow(R.drawable.ic_gap, "Afficher l'écart de temps.", s.showGap) { v -> upd { it.copy(showGap = v) } }
            ToggleRow(R.drawable.ic_ms, "Afficher les millisecondes.", s.showMillis) { v -> upd { it.copy(showMillis = v) } }
            ToggleRow(R.drawable.ic_stat, "Afficher les statistiques.", s.showStats) { v -> upd { it.copy(showStats = v) } }
            ToggleRow(R.drawable.ic_laps, "Vibrer à chaque nouveau tour.", s.vibrateNewLap) { v -> upd { it.copy(vibrateNewLap = v) } }
            ToggleRow(R.drawable.ic_compare, "Comparer chaque tour au précédent.", s.compareLaps) { v -> upd { it.copy(compareLaps = v) } }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title, style = TacText.Section.copy(fontSize = 15.sp, letterSpacing = 0.6.sp, color = Color(0xFFD4DBDA)),
        modifier = Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 8.dp), textAlign = TextAlign.Center
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TacColors.CardSettings).padding(vertical = 4.dp)) { content() }
}
