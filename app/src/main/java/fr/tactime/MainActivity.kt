package fr.tactime

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import fr.tactime.core.AppContainer
import fr.tactime.data.CsvExporter
import fr.tactime.data.HistoryEntity
import fr.tactime.ui.AppRoot
import fr.tactime.ui.NavViewModel
import fr.tactime.ui.components.Tab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val nav: NavViewModel by viewModels()
    private lateinit var container: AppContainer
    private var pendingExport: List<HistoryEntity> = emptyList()

    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        val data = pendingExport
        pendingExport = emptyList()
        if (uri == null || data.isEmpty()) return@registerForActivityResult
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    contentResolver.openOutputStream(uri, "wt")?.use { it.write(CsvExporter.build(data).toByteArray(Charsets.UTF_8)) } != null
                } catch (_: Exception) { false }
            }
            Toast.makeText(
                this@MainActivity,
                if (ok) "${data.size} séance(s) exportée(s)." else "Échec de l'exportation.", Toast.LENGTH_LONG
            ).show()
        }
    }

    private val notificationLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* sans effet : le son reste actif */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        container = (application as TacTimeApp).container
        setContent {
            AppRoot(
                activity = this, c = container, nav = nav,
                onExport = { list ->
                    pendingExport = list
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.FRANCE).format(Date())
                    exportLauncher.launch("tactime-historique-$stamp.csv")
                },
                ensureNotificationPermission = { ensureNotificationPermission() }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        // Séance d'intervalles restaurée après la mort du processus : on relance son service (appli visible).
        container.intervals.ensureService(this)
    }

    /** Permission demandée au moment où elle sert (démarrage d'un minuteur ou d'une séance), jamais avant. */
    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** « Touches de volume pour le chrono » : Vol+ = tour, Vol− = démarrer / mettre en pause. Uniquement sur l'onglet Chrono. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val active = container.settings.settings.value.volumeKeys &&
            nav.tab == Tab.CHRONO && !nav.showSettings && nav.detailId == null
        if (active && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            if (event.repeatCount == 0) {
                if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) container.chrono.lap() else container.chrono.toggle()
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        val active = container.settings.settings.value.volumeKeys &&
            nav.tab == Tab.CHRONO && !nav.showSettings && nav.detailId == null
        if (active && (keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) return true
        return super.onKeyUp(keyCode, event)
    }
}
