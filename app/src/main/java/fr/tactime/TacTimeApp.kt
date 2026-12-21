package fr.tactime

import android.app.Application
import fr.tactime.core.AppContainer
import fr.tactime.core.Notifications

class TacTimeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        container = AppContainer(this)
    }
}
