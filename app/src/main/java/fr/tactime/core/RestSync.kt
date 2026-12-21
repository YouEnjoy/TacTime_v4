package fr.tactime.core

import android.content.Context
import fr.tactime.domain.RestItem
import fr.tactime.domain.RestSheet
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RestState(val items: List<RestItem> = emptyList(), val syncedAt: Long = 0, val loading: Boolean = false, val error: String? = null)

/** Synchronisation en lecture seule du Google Sheet ; la dernière liste reste disponible hors ligne. */
class RestSync(context: Context, private val scope: CoroutineScope) {
    private val url = "https://docs.google.com/spreadsheets/d/1Hweym7l03JM2gU8lawdoN1vOwpvBCmr0fGeFHjXIzE0/export?format=xlsx"
    private val prefs = context.getSharedPreferences("rest_sync", Context.MODE_PRIVATE)
    val state = MutableStateFlow(load())

    private fun load() = RestState(
        prefs.getString("items", "").orEmpty().lines().mapNotNull { line ->
            val p = line.split('\t')
            p.getOrNull(1)?.toIntOrNull()?.let { RestItem(p[0], it) }
        },
        prefs.getLong("at", 0)
    )

    fun sync() {
        if (state.value.loading) return
        state.value = state.value.copy(loading = true, error = null)
        scope.launch {
            try {
                val items = withContext(Dispatchers.IO) { RestSheet.parse(download()) }
                val at = System.currentTimeMillis()
                prefs.edit().putString("items", items.joinToString("\n") {
                    it.name.replace('\t', ' ').replace('\n', ' ') + "\t" + it.seconds
                }).putLong("at", at).apply()
                state.value = RestState(items, at)
            } catch (e: IllegalArgumentException) {
                state.value = state.value.copy(loading = false, error = e.message)
            } catch (_: Exception) {
                state.value = state.value.copy(loading = false, error = "Synchronisation impossible. Vérifie ta connexion.")
            }
        }
    }

    private fun download(): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        return try { c.inputStream.use { it.readBytes() } } finally { c.disconnect() }
    }
}
