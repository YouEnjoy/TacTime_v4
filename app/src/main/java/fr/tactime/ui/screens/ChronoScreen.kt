package fr.tactime.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.tactime.R
import fr.tactime.core.AppContainer
import fr.tactime.data.AppSettings
import fr.tactime.domain.Lap
import fr.tactime.domain.LapMath
import fr.tactime.domain.StopwatchState
import fr.tactime.domain.StopwatchStatus
import fr.tactime.domain.TimeFormat
import fr.tactime.ui.components.BtnKind
import fr.tactime.ui.components.Glyph
import fr.tactime.ui.components.RectButton
import fr.tactime.ui.components.RoundButton
import fr.tactime.ui.components.TacClickable
import fr.tactime.ui.components.rememberFrameNanos
import fr.tactime.ui.theme.LocalTacTheme
import fr.tactime.ui.theme.TacColors
import fr.tactime.ui.theme.TacText

@Composable
fun ChronoScreen(
    c: AppContainer, settings: AppSettings, ensureNotificationPermission: () -> Unit, onOpenSettings: () -> Unit
) {
    val sw by c.stopwatch.state.collectAsStateWithLifecycle()
    val now = rememberFrameNanos(active = sw.status == StopwatchStatus.RUNNING)
    val theme = LocalTacTheme.current

    // Flash discret du fond à chaque nouveau tour (retour visuel quand le doigt cache le bouton). Réglable.
    val flash = remember { Animatable(0f) }
    var lastLapCount by remember { mutableIntStateOf(sw.laps.size) }
    LaunchedEffect(sw.laps.size) {
        if (settings.flashLap && sw.laps.size > lastLapCount) {
            flash.snapTo(0.28f)
            flash.animateTo(0f, tween(450))
        }
        lastLapCount = sw.laps.size
    }

    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            TacClickable(Modifier.size(48.dp), onClick = onOpenSettings) { Glyph(R.drawable.ic_setting, 22.dp) }
        }
        Text("Chronomètre :", style = TacText.ScreenTitle, textAlign = TextAlign.Center)
        MainTime(sw, now, settings.showCentis)
        LapLine(sw, now, settings)
        if (settings.showPrevLap && sw.laps.isNotEmpty()) {
            val prev = sw.laps.last()
            Text("Tour précédent : ${TimeFormat.lap(prev.lapMs, settings.showMillis)}", style = TacText.BodySmall)
        }
        Spacer(Modifier.height(12.dp))
        Buttons(c, sw, ensureNotificationPermission)
        if (sw.estimatedAfterReboot) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Temps estimé : le téléphone a redémarré pendant le chronométrage.",
                style = TacText.BodySmall.copy(color = TacColors.Warn), textAlign = TextAlign.Center
            )
        }
        if (sw.status != StopwatchStatus.IDLE) {
            Spacer(Modifier.height(12.dp))
            LapsSection(sw, now, settings)
        }
    }
    // Calque de flash : lu uniquement à l'étape de dessin, ne capte aucun toucher.
    Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.White.copy(alpha = flash.value)) })
    }
}

@Composable
private fun MainTime(sw: StopwatchState, now: State<Long>, showCentis: Boolean) {
    // La lecture de now.value reste confinée à ce composable : seule cette zone est redessinée à chaque image.
    val ms = sw.elapsedMs(now.value)
    Text(
        buildAnnotatedString {
            if (showCentis) {
                append(TimeFormat.main(ms) + ".")
                withStyle(SpanStyle(fontSize = TacText.Centis.fontSize, color = TacColors.CentisGrey)) { append(TimeFormat.centis(ms)) }
            } else append(TimeFormat.main(ms))
        },
        style = TacText.BigTime, maxLines = 1
    )
}

@Composable
private fun LapLine(sw: StopwatchState, now: State<Long>, s: AppSettings) {
    val lapMs = sw.currentLapMs(now.value)
    val n = if (sw.currentLapNumber < 10) "0${sw.currentLapNumber}" else "${sw.currentLapNumber}"
    // « Comparer chaque tour au précédent » : vert tant que le tour en cours est plus rapide que le précédent, rouge ensuite.
    val ahead = if (s.compareLaps) LapMath.isAheadOfPrevious(sw.laps, lapMs) else null
    val tint = when (ahead) {
        true -> TacColors.Better
        false -> TacColors.Worse
        null -> Color.White
    }
    Text("Tour $n : ${TimeFormat.lap(lapMs, s.showMillis)}", style = TacText.LapLine.copy(color = tint))
}

@Composable
private fun Buttons(c: AppContainer, sw: StopwatchState, onFirstStart: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
        when (sw.status) {
            StopwatchStatus.IDLE -> {
                // Maquette : RESET grisé (rien à réinitialiser) + START.
                RectButton("RESET", BtnKind.GLASS, {}, enabled = false)
                RectButton("START", BtnKind.PRIMARY, { onFirstStart(); c.chrono.start() })
            }
            StopwatchStatus.RUNNING -> {
                RoundButton("Laps", BtnKind.GLASS, { c.chrono.lap() })
                RoundButton("Stop", BtnKind.DANGER, { c.chrono.pause() })
            }
            StopwatchStatus.PAUSED -> {
                RoundButton("Reset", BtnKind.GLASS, { c.chrono.reset() })
                RoundButton("Restart", BtnKind.PRIMARY, { c.chrono.start() })
            }
        }
    }
}

@Composable
private fun LapsSection(sw: StopwatchState, now: State<Long>, s: AppSettings) {
    val laps = sw.laps
    val stats = LapMath.stats(laps)
    val photo = LocalTacTheme.current.wallpaper != null
    Column(
        Modifier.fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(if (photo) Color.Black.copy(alpha = 0.40f) else Color.Transparent)
            .padding(horizontal = if (photo) 12.dp else 0.dp, vertical = if (photo) 8.dp else 0.dp)
    ) {
        if (s.showStats && laps.isNotEmpty()) {
            StatsCard(stats.count, stats.totalMs, stats.averageMs, s.showMillis)
            Spacer(Modifier.height(8.dp))
        }
        if (laps.size >= 2) {
            if (s.showBest && stats.best != null) {
                Text("Meilleur tour : n°${stats.best.number} · ${TimeFormat.lap(stats.best.lapMs, s.showMillis)}",
                    style = TacText.BodySmall.copy(color = TacColors.Better))
            }
            if (s.showSlowest && stats.slowest != null) {
                Text("Tour le plus lent : n°${stats.slowest.number} · ${TimeFormat.lap(stats.slowest.lapMs, s.showMillis)}",
                    style = TacText.BodySmall.copy(color = TacColors.Worse))
            }
            Spacer(Modifier.height(6.dp))
        }
        // En-tête du tableau (maquette : # / Temps du tour / Total)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text("#", style = TacText.Section, modifier = Modifier.weight(0.14f))
            Text("Temps du tour", style = TacText.Section, modifier = Modifier.weight(0.46f), textAlign = TextAlign.Center)
            Text("Total", style = TacText.Section, modifier = Modifier.weight(0.40f), textAlign = TextAlign.End)
        }
        HorizontalDivider(color = Color(0xFF9FB1B5).copy(alpha = 0.6f), thickness = 1.dp)
        LazyColumn(Modifier.fillMaxSize()) {
            item(key = "live") { LiveLapRow(sw, now, s) }
            items(laps.reversed(), key = { it.number }) { lap ->
                val idx = lap.number - 1
                LapRow(
                    lap = lap, s = s,
                    deltaPrev = LapMath.deltaVsPrevious(laps, idx),
                    gapBest = LapMath.gapVsBest(laps, idx),
                    isBest = laps.size >= 2 && lap.number == stats.best?.number,
                    isSlowest = laps.size >= 2 && lap.number == stats.slowest?.number
                )
            }
        }
    }
}

@Composable
private fun StatsCard(count: Int, totalMs: Long, avgMs: Long, millis: Boolean) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(TacColors.CardDark).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Stat("Tours", count.toString())
        Stat("Total", TimeFormat.lap(totalMs, millis))
        Stat("Moyenne", TimeFormat.lap(avgMs, millis))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = TacText.Tiny)
        Text(value, style = TacText.Body)
    }
}

@Composable
private fun LiveLapRow(sw: StopwatchState, now: State<Long>, s: AppSettings) {
    val total = sw.elapsedMs(now.value)
    val lap = sw.currentLapMs(now.value)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.07f)).padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("${sw.currentLapNumber}", style = TacText.Body, modifier = Modifier.weight(0.14f))
        Text(TimeFormat.lap(lap, s.showMillis), style = TacText.Body, modifier = Modifier.weight(0.46f), textAlign = TextAlign.Center)
        Text(TimeFormat.lap(total, s.showMillis), style = TacText.Body, modifier = Modifier.weight(0.40f), textAlign = TextAlign.End)
    }
}

@Composable
private fun LapRow(lap: Lap, s: AppSettings, deltaPrev: Long?, gapBest: Long?, isBest: Boolean, isSlowest: Boolean) {
    val tint = when {
        s.showBest && isBest -> TacColors.Better
        s.showSlowest && isSlowest -> TacColors.Worse
        else -> Color.White
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${lap.number}", style = TacText.Body.copy(color = tint), modifier = Modifier.weight(0.14f))
        Column(Modifier.weight(0.46f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(TimeFormat.lap(lap.lapMs, s.showMillis), style = TacText.Body.copy(color = tint))
            if (s.showBest && isBest) Pill("MEILLEUR", TacColors.Better)
            if (s.showSlowest && isSlowest) Pill("PLUS LENT", TacColors.Worse)
            if (s.compareLaps && deltaPrev != null) {
                Pill(
                    "préc. ${TimeFormat.signed(deltaPrev, s.showMillis)}",
                    if (deltaPrev > 0) TacColors.Worse else if (deltaPrev < 0) TacColors.Better else TacColors.TextSecondary
                )
            }
            if (s.showGap && gapBest != null && gapBest > 0L) {
                Text("écart meilleur ${TimeFormat.signed(gapBest, s.showMillis)}", style = TacText.Tiny)
            }
        }
        Text(TimeFormat.lap(lap.totalMs, s.showMillis), style = TacText.Body.copy(color = tint), modifier = Modifier.weight(0.40f), textAlign = TextAlign.End)
    }
}

/** Petite pastille colorée (meilleur / plus lent / écart au tour précédent). */
@Composable
private fun Pill(text: String, color: Color) {
    Text(
        text, style = TacText.Tiny.copy(color = color, fontSize = 10.sp), maxLines = 1,
        modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.18f)).padding(horizontal = 6.dp, vertical = 1.dp)
    )
}
