package fr.tactime.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.tactime.R
import fr.tactime.core.AppContainer
import fr.tactime.domain.TimerInput
import fr.tactime.domain.TimerPreset
import fr.tactime.domain.TimerStatus
import fr.tactime.ui.components.BtnKind
import fr.tactime.ui.components.Chip
import fr.tactime.ui.components.Glyph
import fr.tactime.ui.components.HeaderBar
import fr.tactime.ui.components.RoundButton
import fr.tactime.ui.components.TacButton
import fr.tactime.ui.components.TacClickable
import fr.tactime.ui.components.rememberFrameNanos
import fr.tactime.ui.theme.LocalTacTheme
import fr.tactime.ui.theme.TacColors
import fr.tactime.ui.theme.TacText
import kotlinx.coroutines.delay

private fun two(n: Long) = if (n < 10) "0$n" else "$n"

/** "00h 00m 00s" (maquette). */
private fun hmsLabel(totalSec: Long): String =
    "${two(totalSec / 3600)}h ${two((totalSec % 3600) / 60)}m ${two(totalSec % 60)}s"

@Composable
fun TimerScreen(
    c: AppContainer, onBack: () -> Unit, onOpenSettings: () -> Unit, ensureNotificationPermission: () -> Unit
) {
    val ctx = LocalContext.current
    val st by c.timer.state.collectAsStateWithLifecycle()
    val digits by c.timer.digits.collectAsStateWithLifecycle()
    val presets by c.settings.presets.collectAsStateWithLifecycle()
    val exactDenied by c.timer.exactDenied.collectAsStateWithLifecycle()
    val now = rememberFrameNanos(active = st.status == TimerStatus.RUNNING)

    var showPresetDialog by remember { mutableStateOf(false) }
    var presetToDelete by remember { mutableStateOf<TimerPreset?>(null) }

    // Filet de sécurité : si l'échéance est passée depuis 1,5 s et que l'alarme n'a pas encore sonné, on la déclenche.
    val remainingMs = st.remainingMs(now.value)
    LaunchedEffect(st.status, st.endNanos) {
        if (st.status == TimerStatus.RUNNING) {
            while (true) {
                delay(500)
                val rem = c.timer.state.value.remainingMs(android.os.SystemClock.elapsedRealtimeNanos())
                if (c.timer.state.value.status != TimerStatus.RUNNING) break
                if (rem <= 0L) {
                    delay(1_500)
                    if (c.timer.state.value.status == TimerStatus.RUNNING) c.timer.ringIntent(ctx)
                    break
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        HeaderBar("Minuteur", onBack, onOpenSettings)

        when (st.status) {
            TimerStatus.IDLE -> {
                val ms = TimerInput.toMs(digits)
                val (h, m, s) = TimerInput.hms(digits)
                Text(
                    "${two(h.toLong())}h ${two(m.toLong())}m ${two(s.toLong())}s",
                    style = TacText.BigTime.copy(fontSize = 52.sp, color = if (ms == 0L) Color(0xFFA7AFAD) else Color.White),
                    maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
                PresetRow(
                    presets = presets,
                    onPick = { c.timer.setMinutes(it) },
                    onLongPress = { presetToDelete = it },
                    onAdd = { showPresetDialog = true }
                )
                Spacer(Modifier.height(10.dp))
                TacButton(
                    "Démarrer", BtnKind.PRIMARY, { ensureNotificationPermission(); c.timer.start() },
                    Modifier.height(52.dp).fillMaxWidth(0.6f), RoundedCornerShape(14.dp), enabled = ms > 0L,
                    textStyle = TacText.Title.copy(fontSize = 20.sp)
                )
                Spacer(Modifier.weight(1f))
                Keypad(c)
                Spacer(Modifier.height(8.dp))
            }

            else -> {
                val secs = (remainingMs + 999L) / 1000L
                val finished = st.status == TimerStatus.FINISHED
                Spacer(Modifier.height(16.dp))
                Text(
                    if (finished) "Terminé !" else hmsLabel(secs),
                    style = TacText.BigTime.copy(fontSize = if (finished) 56.sp else 52.sp, color = if (finished) TacColors.Warn else Color.White),
                    maxLines = 1
                )
                Spacer(Modifier.height(12.dp))
                val frac = if (st.totalMs <= 0) 0f else (1f - remainingMs.toFloat() / st.totalMs).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { if (finished) 1f else frac },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = if (finished) TacColors.Warn else LocalTacTheme.current.accentLight, trackColor = Color.White.copy(alpha = 0.15f)
                )
                Spacer(Modifier.height(6.dp))
                Text("Durée : ${hmsLabel(st.totalMs / 1000L)}", style = TacText.BodySmall)
                Spacer(Modifier.height(24.dp))

                if (finished) {
                    TacButton(
                        "Arrêter l'alarme", BtnKind.DANGER, { c.timer.dismissFinished(ctx) },
                        Modifier.height(64.dp).fillMaxWidth(0.8f), RoundedCornerShape(16.dp),
                        textStyle = TacText.Title.copy(fontSize = 22.sp)
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundButton("Reset", BtnKind.GLASS, { c.timer.reset() })
                        if (st.status == TimerStatus.RUNNING)
                            RoundButton("Pause", BtnKind.GLASS, { c.timer.pause() })
                        else
                            RoundButton("Restart", BtnKind.PRIMARY, { c.timer.resume() })
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("Ajouter du temps", style = TacText.BodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(1, 5, 10).forEach { Chip("+${it}m", onClick = { c.timer.addMinutes(it) }) }
                    }
                    if (exactDenied) {
                        Spacer(Modifier.height(16.dp))
                        Text(
                            "Android a refusé l'alarme exacte : le minuteur peut sonner avec un léger retard. Autorisez les alarmes et rappels dans les réglages du téléphone.",
                            style = TacText.BodySmall.copy(color = TacColors.Warn), textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }

    if (showPresetDialog) {
        PresetDialog(
            existing = presets,
            onDismiss = { showPresetDialog = false },
            onSave = { p -> c.settings.updatePresets { it + p }; showPresetDialog = false }
        )
    }
    presetToDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { presetToDelete = null },
            containerColor = TacColors.CardDark,
            title = { Text("Supprimer le préréglage ?", style = TacText.Title.copy(fontSize = 18.sp)) },
            text = { Text("« ${p.name} » (${p.minutes} min) sera supprimé.", style = TacText.Body) },
            confirmButton = {
                TextButton(onClick = { c.settings.updatePresets { l -> l.filterNot { it == p } }; presetToDelete = null }) {
                    Text("Supprimer", style = TacText.Button.copy(color = TacColors.Worse))
                }
            },
            dismissButton = { TextButton(onClick = { presetToDelete = null }) { Text("Annuler", style = TacText.Button) } }
        )
    }
}

@Composable
private fun PresetRow(presets: List<TimerPreset>, onPick: (Int) -> Unit, onLongPress: (TimerPreset) -> Unit, onAdd: () -> Unit) {
    val defaults = listOf(1, 3, 5, 10)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            defaults.forEach { Chip("${it}m", onClick = { onPick(it) }) }
        }
        presets.chunked(3).forEach { rowItems ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { p ->
                    Chip(
                        "${p.name} ${p.minutes}m", onClick = { onPick(p.minutes) },
                        textStyle = TacText.Button.copy(fontSize = 13.sp), onLongClick = { onLongPress(p) }
                    )
                }
            }
        }
        TacButton(
            "+ AJOUTER", BtnKind.GLASS, onAdd, Modifier.height(40.dp), RoundedCornerShape(10.dp),
            textStyle = TacText.Tiny.copy(letterSpacing = 0.8.sp), contentPadding = 16.dp
        )
        if (presets.isNotEmpty()) Text("Appui long sur un préréglage : le supprimer", style = TacText.Tiny)
    }
}

@Composable
private fun Keypad(c: AppContainer) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("00", "0", "⌫"))
    Column(Modifier.fillMaxWidth()) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                row.forEach { key ->
                    TacClickable(
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        onClick = {
                            when (key) {
                                "⌫" -> c.timer.backspace()
                                "00" -> c.timer.pushDoubleZero()
                                else -> c.timer.pushDigit(key[0])
                            }
                        }
                    ) {
                        when (key) {
                            "⌫" -> Glyph(R.drawable.ic_delete, 36.dp)
                            "00" -> Text("00", style = TacText.Key.copy(letterSpacing = (-6).sp))
                            else -> Text(key, style = TacText.Key)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetDialog(existing: List<TimerPreset>, onDismiss: () -> Unit, onSave: (TimerPreset) -> Unit) {
    var name by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
        focusedBorderColor = Color(0xFFB0B8B6), unfocusedBorderColor = Color(0xFF8A9291),
        focusedPlaceholderColor = Color(0xFF8A9291), unfocusedPlaceholderColor = Color(0xFF8A9291), cursorColor = Color.White
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TacColors.CardDark,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Nouveau préréglage", style = TacText.Title.copy(fontSize = 20.sp)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(TimerPreset.MAX_NAME); error = null },
                    placeholder = { Text("Nom (ex. Thé, Pause)", style = TacText.Body) },
                    singleLine = true, colors = fieldColors, shape = RoundedCornerShape(2.dp),
                    textStyle = TacText.Body
                )
                OutlinedTextField(
                    value = minutes, onValueChange = { minutes = it.filter(Char::isDigit).take(4); error = null },
                    placeholder = { Text("Minutes (${TimerPreset.MIN_MINUTES}-${TimerPreset.MAX_MINUTES})", style = TacText.Body) },
                    singleLine = true, colors = fieldColors, shape = RoundedCornerShape(2.dp),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TacText.Body
                )
                error?.let { Text(it, style = TacText.BodySmall.copy(color = TacColors.Worse)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val err = TimerPreset.validate(name, minutes, existing)
                if (err != null) error = err else onSave(TimerPreset(name.trim(), minutes.trim().toInt()))
            }) { Text("Enregistrer", style = TacText.Button) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler", style = TacText.Button) } }
    )
}
