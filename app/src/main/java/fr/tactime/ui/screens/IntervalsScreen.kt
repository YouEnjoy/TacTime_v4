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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.tactime.R
import fr.tactime.core.AppContainer
import fr.tactime.core.IvStatus
import fr.tactime.domain.IntervalConfig
import fr.tactime.domain.IntervalFormat
import fr.tactime.domain.IntervalPlanner
import fr.tactime.domain.Phase
import fr.tactime.domain.TimeFormat
import fr.tactime.ui.components.BtnKind
import fr.tactime.ui.components.Chip
import fr.tactime.ui.components.DarkCard
import fr.tactime.ui.components.HeaderBar
import fr.tactime.ui.components.ProgressRing
import fr.tactime.ui.components.RepeatCircleButton
import fr.tactime.ui.components.RoundButton
import fr.tactime.ui.components.TacButton
import fr.tactime.ui.components.TacClickable
import fr.tactime.ui.components.TacSwitch
import fr.tactime.ui.components.Glyph
import fr.tactime.ui.components.rememberFrameNanos
import fr.tactime.ui.theme.TacColors
import fr.tactime.ui.theme.TacText

private fun phaseColor(p: Phase): Color = when (p) {
    Phase.PREPARE -> TacColors.Prepare
    Phase.EFFORT -> TacColors.Effort
    Phase.REST -> TacColors.Rest
    Phase.DONE -> TacColors.Better
}

private fun phaseLabel(p: Phase): String = when (p) {
    Phase.PREPARE -> "PRÉPAREZ-VOUS"
    Phase.EFFORT -> "EFFORT"
    Phase.REST -> "REPOS"
    Phase.DONE -> "TERMINÉ"
}

@Composable
fun IntervalsScreen(
    c: AppContainer, onBack: () -> Unit, onOpenSettings: () -> Unit, ensureNotificationPermission: () -> Unit
) {
    val session by c.intervals.session.collectAsStateWithLifecycle()
    val s = session
    if (s == null) {
        SetupView(c, onBack, onOpenSettings, ensureNotificationPermission)
    } else {
        RunningView(c, s)
    }
}

@Composable
private fun SetupView(c: AppContainer, onBack: () -> Unit, onOpenSettings: () -> Unit, ensureNotificationPermission: () -> Unit) {
    val cfg by c.intervals.config.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val upd = c.settings::updateIntervalConfig

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        HeaderBar("Intervalles", onBack, onOpenSettings)
        Text(
            "Effort et repos par tours : HIIT, Tabata ou tout entraînement.",
            style = TacText.Section, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
        Spacer(Modifier.height(12.dp))
        DarkCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ValueRow(TacColors.Prepare, "Préparez-vous", TimeFormat.minSec(cfg.prepSec),
                    canMinus = cfg.prepSec > 0, canPlus = cfg.prepSec < 60,
                    onMinus = { upd { it.withPrep(it.prepSec - 5) } }, onPlus = { upd { it.withPrep(it.prepSec + 5) } })
                ValueRow(TacColors.Effort,
                    when { cfg.format == IntervalFormat.PYRAMID -> "Effort (unité)"; cfg.isEmom -> "Travail"; else -> "Effort" },
                    TimeFormat.minSec(cfg.effortSec),
                    canMinus = cfg.effortSec > IntervalConfig.STEP_SEC, canPlus = cfg.effortSec < cfg.effortMax,
                    onMinus = { upd { it.withEffort(it.effortSec - 5) } }, onPlus = { upd { it.withEffort(it.effortSec + 5) } })
                ValueRow(TacColors.Rest, "Repos", TimeFormat.minSec(cfg.restSec),
                    canMinus = cfg.restSec > 0 && !cfg.restLocked, canPlus = cfg.restSec < IntervalConfig.MAX_SEC && !cfg.restLocked,
                    onMinus = { upd { it.withRest(it.restSec - 5) } }, onPlus = { upd { it.withRest(it.restSec + 5) } })
                ValueRow(Color(0xFFD6DDD5), if (cfg.isEmom) "Intervalles" else "Tours", cfg.rounds.toString(),
                    canMinus = cfg.rounds > 1 && !cfg.roundsLocked, canPlus = cfg.rounds < IntervalConfig.MAX_ROUNDS && !cfg.roundsLocked,
                    onMinus = { upd { it.withRounds(it.rounds - 1) } }, onPlus = { upd { it.withRounds(it.rounds + 1) } })
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Format", style = TacText.Title.copy(fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Light))
        Spacer(Modifier.height(10.dp))
        IntervalFormat.chips.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { f ->
                    Chip(
                        f.label, selected = cfg.format == f,
                        onClick = { upd { IntervalConfig.forFormat(f, it) } },
                        modifier = Modifier.weight(1f), outlined = false,
                        textStyle = TacText.Tiny.copy(fontSize = 10.sp, color = Color.White, textAlign = TextAlign.Center), height = 40.dp
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        if (cfg.isEmom) {
            EmomSetup(cfg, upd)
            Spacer(Modifier.height(12.dp))
        }
        DarkCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                SwitchRow(R.drawable.ic_vibrator, "Vibrer à l'alarme", cfg.vibrate) { v -> upd { it.copy(vibrate = v) } }
                SwitchRow(R.drawable.ic_volume, "Augmenter le volume peu à peu", cfg.rampVolume) { v -> upd { it.copy(rampVolume = v) } }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("Total ${TimeFormat.minSec((IntervalPlanner.totalMs(cfg) / 1000L).toInt())}", style = TacText.Body)
        Spacer(Modifier.height(8.dp))
        TacButton(
            "Démarrer", BtnKind.PRIMARY, { ensureNotificationPermission(); c.intervals.start(ctx) },
            Modifier.height(54.dp).fillMaxWidth(0.6f), RoundedCornerShape(14.dp),
            textStyle = TacText.Title.copy(fontSize = 22.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal)
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Continue écran éteint. Les bips suivent le volume multimédia.",
            style = TacText.Tiny, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ValueRow(dot: Color, label: String, value: String, canMinus: Boolean, canPlus: Boolean, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(58.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(12.dp))
        Text(label, style = TacText.Row, modifier = Modifier.weight(1f), maxLines = 1)
        RepeatCircleButton(plus = false, enabled = canMinus, onStep = onMinus)
        Text(value, style = TacText.Row.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
        RepeatCircleButton(plus = true, enabled = canPlus, onStep = onPlus)
    }
}

@Composable
private fun SwitchRow(icon: Int, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().height(50.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(icon, 16.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, style = TacText.Body, modifier = Modifier.weight(1f))
        TacSwitch(checked, onChange)
    }
}

@Composable
private fun RunningView(c: AppContainer, s: fr.tactime.core.IntervalSession) {
    val ctx = LocalContext.current
    val now = rememberFrameNanos(active = s.status == IvStatus.RUNNING)
    val p = s.progress(now.value)
    val finished = s.status == IvStatus.FINISHED || p.finished
    val phase = if (finished) Phase.DONE else p.phase
    val color = phaseColor(phase)
    val remainingSec = (p.remainingMs + 999L) / 1000L

    Box(Modifier.fillMaxSize().background(color.copy(alpha = 0.18f))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Text("Intervalles · ${s.config.sessionTitle()}", style = TacText.BodySmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            Text(phaseLabel(phase), style = TacText.Title.copy(fontSize = 34.sp, color = color))
            Spacer(Modifier.height(4.dp))
            Text(
                if (phase == Phase.PREPARE) "La séance commence"
                else "${if (s.config.isEmom) s.config.emomUnitLabel() else "Tour"} ${p.round} / ${s.config.rounds}",
                style = TacText.LapLine
            )
            // EMOM : nom de l'exercice du moment (alterné à chaque intervalle)
            val exerciseNow = if (phase == Phase.EFFORT) IntervalPlanner.exerciseFor(s.config, p.round) else null
            if (exerciseNow != null) {
                Spacer(Modifier.height(6.dp))
                Text(exerciseNow, style = TacText.Title.copy(fontSize = 26.sp), textAlign = TextAlign.Center, maxLines = 2)
            }
            Spacer(Modifier.height(20.dp))
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                ProgressRing(if (finished) 1f else p.phaseFraction, color, Modifier.fillMaxSize())
                Text(
                    if (finished) "0:00" else TimeFormat.minSec(remainingSec.toInt()),
                    style = TacText.BigTime.copy(fontSize = 72.sp)
                )
            }
            Spacer(Modifier.height(24.dp))
            LinearProgressIndicator(
                progress = { p.sessionFraction },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = color, trackColor = Color.White.copy(alpha = 0.15f)
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Séance : ${TimeFormat.minSec((p.elapsedMs / 1000L).toInt())} / ${TimeFormat.minSec((p.totalMs / 1000L).toInt())}",
                style = TacText.Body
            )
            if (!finished) {
                val nxt = IntervalPlanner.next(s.plan, p.segmentIndex)
                val nxtExercise = if (nxt != null && nxt.phase == Phase.EFFORT) IntervalPlanner.exerciseFor(s.config, nxt.round) else null
                Spacer(Modifier.height(6.dp))
                Text(
                    if (nxt == null) "Dernière phase"
                    else "Suivant : ${phaseLabel(nxt.phase).lowercase()} ${TimeFormat.minSec((nxt.durationMs / 1000L).toInt())}" +
                        (if (nxtExercise != null) " · $nxtExercise" else ""),
                    style = TacText.BodySmall
                )
            }
            Spacer(Modifier.weight(1f))
            if (finished) {
                TacButton(
                    "Terminer", BtnKind.PRIMARY, { c.intervals.dismissFinished(ctx) },
                    Modifier.height(56.dp).fillMaxWidth(0.6f), RoundedCornerShape(14.dp),
                    textStyle = TacText.Title.copy(fontSize = 22.sp)
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (s.status == IvStatus.RUNNING)
                        RoundButton("Pause", BtnKind.GLASS, { c.intervals.pause() })
                    else
                        RoundButton("Restart", BtnKind.PRIMARY, { c.intervals.resume() })
                    RoundButton("Stop", BtnKind.DANGER, { c.intervals.stop(ctx) })
                }
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

/** Setup EMOM (« Every Minute On the Minute ») : intervalle, durée totale, travail continu, exercices alternés. */
@Composable
private fun EmomSetup(cfg: IntervalConfig, upd: ((IntervalConfig) -> IntervalConfig) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    DarkCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Setup EMOM", style = TacText.Title.copy(fontSize = 20.sp))
            Text(
                "Un exercice démarre au début de chaque intervalle ; le temps restant de l'intervalle sert de repos.",
                style = TacText.BodySmall
            )
            ValueRow(
                TacColors.Effort, "Intervalle", TimeFormat.minSec(cfg.emomIntervalSec),
                canMinus = cfg.emomIntervalSec > IntervalConfig.EMOM_MIN_INTERVAL,
                canPlus = cfg.emomIntervalSec < IntervalConfig.EMOM_MAX_INTERVAL,
                onMinus = { upd { it.withEmomInterval(it.emomIntervalSec - IntervalConfig.STEP_SEC) } },
                onPlus = { upd { it.withEmomInterval(it.emomIntervalSec + IntervalConfig.STEP_SEC) } }
            )
            // Raccourcis d'intervalle : 30 s, chaque minute, E2MOM, E3MOM, E5MOM
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(30 to "30 s", 60 to "1 min", 120 to "2 min", 180 to "3 min", 300 to "5 min").forEach { (sec, label) ->
                    Chip(
                        label, selected = cfg.emomIntervalSec == sec, onClick = { upd { it.withEmomInterval(sec) } },
                        modifier = Modifier.weight(1f), height = 36.dp,
                        textStyle = TacText.Tiny.copy(fontSize = 11.sp, color = Color.White, textAlign = TextAlign.Center)
                    )
                }
            }
            Text("Durée totale : ${cfg.rounds} × ${TimeFormat.minSec(cfg.emomIntervalSec)} = ${TimeFormat.minSec(cfg.rounds * cfg.emomIntervalSec)}", style = TacText.Body)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(10, 12, 15, 20, 30).forEach { min ->
                    Chip(
                        "$min min", selected = cfg.rounds * cfg.emomIntervalSec == min * 60,
                        onClick = { upd { it.withEmomTotalMinutes(min) } },
                        modifier = Modifier.weight(1f), height = 36.dp,
                        textStyle = TacText.Tiny.copy(fontSize = 11.sp, color = Color.White, textAlign = TextAlign.Center)
                    )
                }
            }
            SwitchRow(R.drawable.ic_laps, "Travail jusqu'à la fin de l'intervalle (sans repos)", cfg.emomContinuous) { on ->
                upd { it.withEmomContinuous(on) }
            }
            Text("Exercices alternés", style = TacText.Body)
            if (cfg.exercises.isEmpty()) {
                Text("Aucun exercice : seul le compte à rebours de chaque intervalle est affiché.", style = TacText.BodySmall)
            } else {
                cfg.exercises.forEachIndexed { i, name ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}. $name", style = TacText.Body, modifier = Modifier.weight(1f), maxLines = 1)
                        TacClickable(
                            Modifier.size(44.dp),
                            onClick = { upd { it.withExercises(it.exercises.filterIndexed { idx, _ -> idx != i }) } }
                        ) { Text("×", style = TacText.Title.copy(fontSize = 24.sp, color = TacColors.Worse)) }
                    }
                }
                Text("Ils s'enchaînent dans cet ordre, en boucle, un par intervalle.", style = TacText.BodySmall)
            }
            if (cfg.exercises.size < IntervalConfig.MAX_EXERCISES) {
                Chip("+ Ajouter un exercice", onClick = { showAdd = true }, height = 40.dp)
            }
        }
    }
    if (showAdd) {
        AddExerciseDialog(
            onDismiss = { showAdd = false },
            onSave = { name -> upd { it.withExercises(it.exercises + name) }; showAdd = false }
        )
    }
}

@Composable
private fun AddExerciseDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
        focusedBorderColor = Color(0xFFB0B8B6), unfocusedBorderColor = Color(0xFF8A9291),
        focusedPlaceholderColor = Color(0xFF8A9291), unfocusedPlaceholderColor = Color(0xFF8A9291), cursorColor = Color.White
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TacColors.CardDark,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Nouvel exercice", style = TacText.Title.copy(fontSize = 20.sp)) },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it.take(IntervalConfig.MAX_EXERCISE_NAME) },
                placeholder = { Text("Nom (ex. Pompes, Squats)", style = TacText.Body) },
                singleLine = true, colors = fieldColors, shape = RoundedCornerShape(2.dp), textStyle = TacText.Body
            )
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onSave(name.trim()) }, enabled = name.isNotBlank()) {
                Text("Ajouter", style = TacText.Button)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler", style = TacText.Button) } }
    )
}
