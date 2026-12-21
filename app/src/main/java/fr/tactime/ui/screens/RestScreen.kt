package fr.tactime.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.tactime.R
import fr.tactime.core.AppContainer
import fr.tactime.domain.TimeFormat
import fr.tactime.ui.components.*
import fr.tactime.ui.theme.LocalTacTheme
import fr.tactime.ui.theme.TacText
import java.text.DateFormat
import java.util.Date

@Composable
fun RestScreen(c: AppContainer, onBack: () -> Unit, onSettings: () -> Unit, onStart: (Int) -> Unit) {
    val s by c.rest.state.collectAsStateWithLifecycle()
    val theme = LocalTacTheme.current
    LaunchedEffect(Unit) { c.rest.sync() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        HeaderBar("Repos", onBack, onSettings)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_launcher_logo), null, Modifier.size(46.dp))
            Text(
                s.error ?: if (s.syncedAt == 0L) "Pas encore synchronisé"
                else "Mis à jour le " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(s.syncedAt)),
                Modifier.weight(1f).padding(horizontal = 10.dp), style = TacText.BodySmall
            )
            RectButton(if (s.loading) "Sync…" else "Actualiser", BtnKind.GLASS, { c.rest.sync() }, enabled = !s.loading)
        }
        if (s.items.isEmpty() && !s.loading) {
            Text("Aucun temps de repos. Remplis l'onglet « Repos » de ton Google Sheet, puis actualise.", style = TacText.Body)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(s.items) { item ->
                DarkCard(Modifier.fillMaxWidth()) {
                    TacClickable(Modifier.fillMaxWidth(), onClick = { onStart(item.seconds) }) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.name, Modifier.weight(1f).padding(end = 12.dp), style = TacText.Body)
                            Text(TimeFormat.hms(item.seconds * 1000L), style = TacText.Title.copy(color = theme.accentLight))
                        }
                    }
                }
            }
        }
    }
}
