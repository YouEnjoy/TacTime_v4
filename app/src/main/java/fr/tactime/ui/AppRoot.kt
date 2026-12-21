package fr.tactime.ui

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.tactime.core.AppContainer
import fr.tactime.data.HistoryEntity
import fr.tactime.domain.TimerStatus
import fr.tactime.ui.components.BottomBar
import fr.tactime.ui.components.ScreenBackground
import fr.tactime.ui.components.Tab
import fr.tactime.ui.screens.ChronoScreen
import fr.tactime.ui.screens.HistoryDetailScreen
import fr.tactime.ui.screens.HistoryScreen
import fr.tactime.ui.screens.IntervalsScreen
import fr.tactime.ui.screens.SettingsScreen
import fr.tactime.ui.screens.RestScreen
import fr.tactime.domain.TimerInput
import fr.tactime.ui.screens.TimerScreen
import fr.tactime.ui.theme.TacThemes
import fr.tactime.ui.theme.TacTimeTheme

/** État de navigation (survit à la recréation de l'activité). Lu aussi par MainActivity pour les touches de volume. */
class NavViewModel : ViewModel() {
    var tab by mutableStateOf(Tab.CHRONO)
    var showSettings by mutableStateOf(false)
    var detailId by mutableStateOf<Long?>(null)
}

@Composable
fun AppRoot(
    activity: ComponentActivity, c: AppContainer, nav: NavViewModel,
    onExport: (List<HistoryEntity>) -> Unit, ensureNotificationPermission: () -> Unit
) {
    val settings by c.settings.settings.collectAsStateWithLifecycle()
    val timer by c.timer.state.collectAsStateWithLifecycle()
    val theme = TacThemes.byId(settings.theme)

    // « Garder l'écran allumé pendant l'usage » : actif uniquement quand l'appli est au premier plan.
    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Fin du minuteur (alarme) : on affiche l'écran de fin, même si l'appli est ouverte par l'écran verrouillé.
    LaunchedEffect(timer.status) {
        if (timer.status == TimerStatus.FINISHED) {
            nav.tab = Tab.TIMER; nav.showSettings = false; nav.detailId = null
        }
    }

    BackHandler(enabled = nav.detailId != null || nav.showSettings || nav.tab != Tab.CHRONO) {
        when {
            nav.detailId != null -> nav.detailId = null
            nav.showSettings -> nav.showSettings = false
            else -> nav.tab = Tab.CHRONO
        }
    }

    TacTimeTheme(theme) {
        Box(Modifier.fillMaxSize()) {
            val onChronoPlain = nav.tab == Tab.CHRONO && !nav.showSettings && nav.detailId == null
            ScreenBackground(if (onChronoPlain) theme.scrimChrono else theme.scrimOther)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).statusBarsPadding()) {
                    val detail = nav.detailId
                    when {
                        detail != null -> HistoryDetailScreen(c, detail, settings) { nav.detailId = null }
                        nav.showSettings -> SettingsScreen(c) { nav.showSettings = false }
                        else -> when (nav.tab) {
                            Tab.CHRONO -> ChronoScreen(c, settings, ensureNotificationPermission) { nav.showSettings = true }
                            Tab.TIMER -> TimerScreen(c, { nav.tab = Tab.CHRONO }, { nav.showSettings = true }, ensureNotificationPermission)
                            Tab.INTERVALS -> IntervalsScreen(c, { nav.tab = Tab.CHRONO }, { nav.showSettings = true }, ensureNotificationPermission)
                            Tab.REST -> RestScreen(c, { nav.tab = Tab.CHRONO }, { nav.showSettings = true }) { seconds ->
                                // Un toucher sur un exercice : le minuteur de repos remplace celui en cours.
                                ensureNotificationPermission()
                                if (timer.status == TimerStatus.FINISHED) c.timer.dismissFinished(activity)
                                else if (timer.status != TimerStatus.IDLE) c.timer.reset()
                                c.timer.setDigits(TimerInput.fromMs(seconds * 1000L))
                                if (c.timer.start()) nav.tab = Tab.TIMER
                            }
                            Tab.HISTORY -> HistoryScreen(c, { nav.tab = Tab.CHRONO }, { id -> nav.detailId = id }, onExport)
                        }
                    }
                }
                BottomBar(nav.tab) { t -> nav.tab = t; nav.showSettings = false; nav.detailId = null }
            }
        }
    }
}
