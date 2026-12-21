package fr.tactime.core

import android.app.Application
import androidx.room.Room
import fr.tactime.alarm.AlarmScheduler
import fr.tactime.data.AppDatabase
import fr.tactime.data.HistoryRepository
import fr.tactime.data.Migrations
import fr.tactime.data.RunStateStore
import fr.tactime.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Conteneur de dépendances manuel (pas de framework d'injection : inutile pour cette taille). */
class AppContainer(val app: Application) {
    /** Portée du processus : écritures d'historique, DataStore. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val db = Room.databaseBuilder(app, AppDatabase::class.java, "tactime.db")
        .addMigrations(*Migrations.ALL)
        .build()
    val history = HistoryRepository(db.historyDao())
    val settings = SettingsRepository(app, scope)
    val runStore = RunStateStore(app)
    val haptics = Haptics(app)
    val clickPlayer = ClickPlayer()
    val alarmScheduler = AlarmScheduler(app)

    val stopwatch = StopwatchController(this)
    val timer = TimerController(this)
    val intervals = IntervalController(this)
    val chrono = ChronoActions(this)
    val rest = RestSync(app, scope)

    init {
        rest.sync() // synchro automatique au lancement
        // Republie (ou retire) les notifications en direct au démarrage du processus et à chaque changement du réglage.
        scope.launch {
            settings.settings.map { it.liveNotification }.distinctUntilChanged().collect {
                stopwatch.refreshNotification()
                timer.refreshNotification()
            }
        }
    }
}
