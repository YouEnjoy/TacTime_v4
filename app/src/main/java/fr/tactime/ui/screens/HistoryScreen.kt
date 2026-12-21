package fr.tactime.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.tactime.R
import fr.tactime.core.AppContainer
import fr.tactime.data.ActivityType
import fr.tactime.data.AppSettings
import fr.tactime.data.HistoryEntity
import fr.tactime.domain.Lap
import fr.tactime.domain.LapCodec
import fr.tactime.domain.LapMath
import fr.tactime.domain.TimeFormat
import fr.tactime.ui.components.Chip
import fr.tactime.ui.components.Glyph
import fr.tactime.ui.components.TacClickable
import fr.tactime.ui.theme.LocalTacTheme
import fr.tactime.ui.theme.TacColors
import fr.tactime.ui.theme.TacText
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val zone: ZoneId get() = ZoneId.systemDefault()
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)
private val dateFmt = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE)

private fun dayOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

private fun dayLabel(d: LocalDate): String {
    val today = LocalDate.now(zone)
    return when (d) {
        today -> "Aujourd'hui"
        today.minusDays(1) -> "Hier"
        else -> d.format(dateFmt).replaceFirstChar { it.uppercase() }
    }
}

private val filters = listOf("ALL" to "Tout", ActivityType.CHRONO to "Chrono", ActivityType.TIMER to "Minuteur", ActivityType.INTERVALS to "Intervalles")

@Composable
fun HistoryScreen(c: AppContainer, onBack: () -> Unit, onOpen: (Long) -> Unit, onExport: (List<HistoryEntity>) -> Unit) {
    val all by c.history.observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    var filter by rememberSaveable { mutableStateOf("ALL") }
    val list = if (filter == "ALL") all else all.filter { it.type == filter }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmAll by remember { mutableStateOf(false) }
    var confirmOne by remember { mutableStateOf<HistoryEntity?>(null) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
            TacClickable(Modifier.size(48.dp), onClick = onBack) { Glyph(R.drawable.ic_back, 22.dp) }
            Text("Historique", style = TacText.ScreenTitle, modifier = Modifier.weight(1f))
            TacClickable(Modifier.size(48.dp), onClick = {
                if (list.isEmpty()) Toast.makeText(ctx, "Aucune séance à exporter.", Toast.LENGTH_SHORT).show() else onExport(list)
            }) { Glyph(R.drawable.ic_download, 24.dp, LocalTacTheme.current.accentLight) }
            TacClickable(Modifier.size(48.dp), onClick = {
                if (list.isEmpty()) Toast.makeText(ctx, "Aucune séance à supprimer.", Toast.LENGTH_SHORT).show() else confirmAll = true
            }) { Glyph(R.drawable.ic_trash, 24.dp) }
        }
        Text("Historique de vos entraînements.", style = TacText.Section, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = TextAlign.Center)
        // Filtres (2 lignes comme la maquette : Tout / Chrono / Minuteur puis Intervalles)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            filters.take(3).forEach { (k, l) -> Chip(l, selected = filter == k, onClick = { filter = k }, outlined = true, height = 40.dp) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            filters.drop(3).forEach { (k, l) -> Chip(l, selected = filter == k, onClick = { filter = k }, outlined = true, height = 40.dp) }
        }
        Spacer(Modifier.height(8.dp))

        if (list.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    if (all.isEmpty()) "Aucune séance enregistrée pour le moment.\nVos chronos, minuteurs et séances d'intervalles apparaîtront ici."
                    else "Aucune séance dans cette catégorie.",
                    style = TacText.Section, textAlign = TextAlign.Center
                )
            }
        } else {
            val groups = list.groupBy { dayOf(it.startedAt) }.toSortedMap(compareByDescending { it })
            LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                groups.forEach { (day, entries) ->
                    item(key = "h$day") {
                        Text(dayLabel(day), style = TacText.BodySmall.copy(color = LocalTacTheme.current.accentLight, fontSize = 13.sp), modifier = Modifier.padding(top = 10.dp, start = 6.dp))
                    }
                    items(entries, key = { it.id }) { e -> HistoryCard(e, onClick = { onOpen(e.id) }, onLong = { confirmOne = e }) }
                }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
    }

    if (confirmAll) {
        val label = filters.first { it.first == filter }.second
        AlertDialog(
            onDismissRequest = { confirmAll = false }, containerColor = TacColors.CardDark,
            title = { Text("Tout supprimer ?", style = TacText.Title.copy(fontSize = 18.sp)) },
            text = { Text("${list.size} séance${if (list.size > 1) "s" else ""} (${label}) seront supprimées définitivement.", style = TacText.Body) },
            confirmButton = {
                TextButton(onClick = {
                    val ids = list.map { it.id }; confirmAll = false
                    scope.launch { c.history.delete(ids) }
                }) { Text("Supprimer", style = TacText.Button.copy(color = TacColors.Worse)) }
            },
            dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Annuler", style = TacText.Button) } }
        )
    }
    confirmOne?.let { e ->
        AlertDialog(
            onDismissRequest = { confirmOne = null }, containerColor = TacColors.CardDark,
            title = { Text("Supprimer cette séance ?", style = TacText.Title.copy(fontSize = 18.sp)) },
            text = { Text("${e.title} · ${TimeFormat.hms(e.durationMs)}", style = TacText.Body) },
            confirmButton = {
                TextButton(onClick = { confirmOne = null; scope.launch { c.history.delete(e.id) } }) {
                    Text("Supprimer", style = TacText.Button.copy(color = TacColors.Worse))
                }
            },
            dismissButton = { TextButton(onClick = { confirmOne = null }) { Text("Annuler", style = TacText.Button) } }
        )
    }
}

@Composable
private fun HistoryCard(e: HistoryEntity, onClick: () -> Unit, onLong: () -> Unit) {
    val time = Instant.ofEpochMilli(e.startedAt).atZone(zone).format(timeFmt)
    TacClickable(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF212222)),
        onClick = onClick, onLongClick = onLong
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(e.title.uppercase(Locale.FRANCE), style = TacText.Body.copy(fontSize = 13.sp), maxLines = 1)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("● ", style = TacText.Tiny.copy(color = typeColor(e.type)))
                    Text("$time - ${ActivityType.label(e.type)}", style = TacText.Tiny.copy(color = Color(0xFFD0D6D6)))
                }
            }
            Text(TimeFormat.hms(e.durationMs), style = TacText.Title.copy(fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Light))
        }
    }
}

/** Détail d'une séance : informations, paramètres, résultats, tours ; suppression avec confirmation. */
@Composable
fun HistoryDetailScreen(c: AppContainer, id: Long, settings: AppSettings, onClose: () -> Unit) {
    val e by c.history.observe(id).collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    val entry = e

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically) {
            TacClickable(Modifier.size(48.dp), onClick = onClose) { Glyph(R.drawable.ic_back, 22.dp) }
            Text("Détail", style = TacText.ScreenTitle, modifier = Modifier.weight(1f))
            if (entry != null) TacClickable(Modifier.size(48.dp), onClick = { confirm = true }) { Glyph(R.drawable.ic_trash, 24.dp) }
        }
        if (entry == null) {
            Text("Séance introuvable (déjà supprimée ?).", style = TacText.Section, modifier = Modifier.padding(16.dp))
            return@Column
        }
        val at = Instant.ofEpochMilli(entry.startedAt).atZone(zone)
        val laps = LapCodec.decode(entry.laps)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TacColors.CardDark).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(entry.title, style = TacText.Title)
                Text("${ActivityType.label(entry.type)} · ${at.format(dateFmt)} à ${at.format(timeFmt)}", style = TacText.BodySmall)
                Text(TimeFormat.hms(entry.durationMs), style = TacText.BigTime.copy(fontSize = 44.sp))
                if (entry.result.isNotBlank()) { Text("Résultat", style = TacText.Tiny); Text(entry.result, style = TacText.Body) }
                if (entry.params.isNotBlank()) { Text("Paramètres", style = TacText.Tiny); Text(entry.params, style = TacText.Body) }
            }
            if (laps.isNotEmpty()) {
                val st = LapMath.stats(laps)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TacColors.CardDark).padding(16.dp)) {
                    Text("Tours (${st.count})", style = TacText.Title.copy(fontSize = 18.sp))
                    Spacer(Modifier.height(8.dp))
                    if (laps.size >= 2) {
                        LapBars(laps, st.best?.number, st.slowest?.number)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Meilleur ${TimeFormat.lap(st.best!!.lapMs, settings.showMillis)} · Plus lent ${TimeFormat.lap(st.slowest!!.lapMs, settings.showMillis)} · Amplitude ${TimeFormat.lap(LapMath.spreadMs(laps), settings.showMillis)}",
                            style = TacText.Tiny
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Text("#", style = TacText.Section, modifier = Modifier.weight(0.14f))
                        Text("Temps du tour", style = TacText.Section, modifier = Modifier.weight(0.46f), textAlign = TextAlign.Center)
                        Text("Total", style = TacText.Section, modifier = Modifier.weight(0.40f), textAlign = TextAlign.End)
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.3f))
                    laps.forEach { lap ->
                        val tint = when {
                            laps.size >= 2 && lap.number == st.best?.number -> TacColors.Better
                            laps.size >= 2 && lap.number == st.slowest?.number -> TacColors.Worse
                            else -> Color.White
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Text("${lap.number}", style = TacText.Body.copy(color = tint), modifier = Modifier.weight(0.14f))
                            Text(TimeFormat.lap(lap.lapMs, settings.showMillis), style = TacText.Body.copy(color = tint), modifier = Modifier.weight(0.46f), textAlign = TextAlign.Center)
                            Text(TimeFormat.lap(lap.totalMs, settings.showMillis), style = TacText.Body.copy(color = tint), modifier = Modifier.weight(0.40f), textAlign = TextAlign.End)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Moyenne : ${TimeFormat.lap(st.averageMs, settings.showMillis)}", style = TacText.BodySmall)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false }, containerColor = TacColors.CardDark,
            title = { Text("Supprimer cette séance ?", style = TacText.Title.copy(fontSize = 18.sp)) },
            text = { Text("Cette action est définitive.", style = TacText.Body) },
            confirmButton = {
                TextButton(onClick = { confirm = false; scope.launch { c.history.delete(id); onClose() } }) {
                    Text("Supprimer", style = TacText.Button.copy(color = TacColors.Worse))
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Annuler", style = TacText.Button) } }
        )
    }
}

private fun typeColor(type: String): Color = when (type) {
    ActivityType.CHRONO -> TacColors.Effort
    ActivityType.TIMER -> TacColors.Prepare
    else -> TacColors.Rest
}

/** Histogramme des temps de tour (vert = meilleur, rouge = plus lent). Au plus les 60 derniers tours. */
@Composable
private fun LapBars(laps: List<Lap>, bestNumber: Int?, slowestNumber: Int?) {
    val shown = laps.takeLast(60)
    Canvas(Modifier.fillMaxWidth().height(80.dp)) {
        val maxMs = shown.maxOf { it.lapMs }.coerceAtLeast(1L).toFloat()
        val n = shown.size
        val gap = if (n > 30) 1.dp.toPx() else 4.dp.toPx()
        val barW = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
        shown.forEachIndexed { i, lap ->
            val h = (lap.lapMs / maxMs * size.height).coerceAtLeast(2f)
            val color = when (lap.number) {
                bestNumber -> TacColors.Better
                slowestNumber -> TacColors.Worse
                else -> Color(0xFF8FB3BA)
            }
            drawRect(color, topLeft = Offset(i * (barW + gap), size.height - h), size = Size(barW, h))
        }
    }
}
