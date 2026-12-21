package fr.tactime.ui.components

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.tactime.R
import fr.tactime.ui.theme.LocalTacTheme
import fr.tactime.ui.theme.TacColors
import fr.tactime.ui.theme.TacText
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.withFrameNanos

/** Fond de l'application : dégradé (thèmes 1-2) ou fond photo recadré + voile pour garantir la lisibilité. */
@Composable
fun ScreenBackground(scrimAlpha: Float, modifier: Modifier = Modifier) {
    val theme = LocalTacTheme.current
    Box(modifier.fillMaxSize()) {
        if (theme.wallpaper != null) {
            Image(
                painter = painterResource(theme.wallpaper), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
            // Voile dégradé : plus dense en haut (titre, temps) et en bas (navigation) pour une lecture nette.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = (scrimAlpha + 0.18f).coerceAtMost(0.92f)),
                            Color.Black.copy(alpha = scrimAlpha),
                            Color.Black.copy(alpha = (scrimAlpha + 0.22f).coerceAtMost(0.94f))
                        )
                    )
                )
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(theme.top, theme.bottom))))
        }
    }
}

/** Horloge d'affichage : relit la référence monotone à chaque image dessinée (aucun cumul de ticks). */
@Composable
fun rememberFrameNanos(active: Boolean): State<Long> {
    val s = remember { mutableLongStateOf(SystemClock.elapsedRealtimeNanos()) }
    LaunchedEffect(active) {
        s.longValue = SystemClock.elapsedRealtimeNanos()
        if (active) {
            while (true) {
                withFrameNanos { s.longValue = SystemClock.elapsedRealtimeNanos() }
            }
        }
    }
    return s
}

@Composable
fun Glyph(res: Int, size: Dp = 24.dp, tint: Color = Color.White, modifier: Modifier = Modifier) {
    // Description (TalkBack) des icônes qui servent seules de bouton ; les autres sont décoratives.
    val description = when (res) {
        R.drawable.ic_setting -> "Réglages"
        R.drawable.ic_back -> "Retour"
        R.drawable.ic_download -> "Exporter en CSV"
        R.drawable.ic_trash -> "Supprimer"
        R.drawable.ic_delete -> "Effacer le dernier chiffre"
        else -> null
    }
    Image(
        painter = painterResource(res), contentDescription = description,
        colorFilter = ColorFilter.tint(tint), modifier = modifier.size(size)
    )
}

/** Effet d'appui discret (réduction d'échelle) + ripple de clickable. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource, pressed: Float = 0.94f): Modifier {
    val isPressed by source.collectIsPressedAsState()
    return this.scale(if (isPressed) pressed else 1f)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TacClickable(
    modifier: Modifier = Modifier, enabled: Boolean = true, onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit, content: @Composable () -> Unit
) {
    val src = remember { MutableInteractionSource() }
    Box(
        // L'échelle d'appui est appliquée AVANT le fond du bouton pour que tout le bouton (fond compris) réagisse.
        modifier = Modifier.pressScale(src).alpha(if (enabled) 1f else 0.4f).then(modifier)
            .combinedClickable(
                interactionSource = src, indication = androidx.compose.material3.ripple(), enabled = enabled,
                role = Role.Button, onLongClick = onLongClick, onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** Familles de boutons : action principale (couleur du thème), secondaire (verre sombre), danger (rouge sourd). */
enum class BtnKind { PRIMARY, GLASS, DANGER }

/** Bouton unique de l'appli : dégradé + liseré + texte pris dans le style du thème courant. */
@Composable
fun TacButton(
    label: String, kind: BtnKind, onClick: () -> Unit, modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp), enabled: Boolean = true,
    textStyle: TextStyle = TacText.Button, contentPadding: Dp = 0.dp
) {
    val buttons = LocalTacTheme.current.buttons
    val st = when (kind) {
        BtnKind.PRIMARY -> buttons.primary
        BtnKind.GLASS -> buttons.glass
        BtnKind.DANGER -> buttons.danger
    }
    TacClickable(
        modifier = modifier.clip(shape)
            .background(Brush.verticalGradient(listOf(st.fillTop, st.fillBottom)))
            .border(1.dp, st.border, shape)
            .padding(horizontal = contentPadding),
        enabled = enabled, onClick = onClick
    ) { Text(label, style = textStyle.copy(color = st.text), maxLines = 1) }
}

/** Bouton rond du chrono (Laps / Stop / Reset / Restart). Zone tactile 64 dp. */
@Composable
fun RoundButton(label: String, kind: BtnKind, onClick: () -> Unit, enabled: Boolean = true) {
    TacButton(label, kind, onClick, Modifier.size(64.dp), CircleShape, enabled)
}

/** Bouton rectangulaire de l'écran de repos (RESET / START). Zone tactile 46 dp de haut. */
@Composable
fun RectButton(label: String, kind: BtnKind, onClick: () -> Unit, enabled: Boolean = true, minWidth: Dp = 100.dp) {
    TacButton(
        label, kind, onClick, Modifier.height(46.dp).width(minWidth), RoundedCornerShape(12.dp), enabled,
        TacText.Button.copy(letterSpacing = 0.8.sp)
    )
}

@Composable
fun Chip(
    label: String, selected: Boolean = false, onClick: () -> Unit, modifier: Modifier = Modifier,
    outlined: Boolean = false, textStyle: androidx.compose.ui.text.TextStyle = TacText.Button, height: Dp = 44.dp,
    onLongClick: (() -> Unit)? = null
) {
    val theme = LocalTacTheme.current
    val shape = RoundedCornerShape(if (outlined) 8.dp else 20.dp)
    val fill = if (outlined) (if (selected) theme.accentDark else Color.Transparent) else TacColors.CardDark
    val border = when {
        outlined -> if (selected) theme.accentLight else Color(0x8CFFFFFF)
        selected -> theme.accentLight
        else -> Color.Transparent
    }
    TacClickable(
        modifier = modifier.height(height).clip(shape).background(fill).border(1.5.dp, border, shape).padding(horizontal = 14.dp),
        onLongClick = onLongClick, onClick = onClick
    ) { Text(label, style = textStyle.copy(color = Color.White), maxLines = 1) }
}

/** −/+ avec répétition à l'appui prolongé (de plus en plus rapide). Zone tactile 44 dp. */
@Composable
fun RepeatCircleButton(plus: Boolean, enabled: Boolean, onStep: () -> Unit) {
    val current by rememberUpdatedState(onStep)
    Box(
        modifier = Modifier.size(44.dp).alpha(if (enabled) 1f else 0.35f).pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                awaitFirstDown()
                current()
                var wait = 450L
                while (true) {
                    var released = false
                    withTimeoutOrNull(wait) {
                        waitForUpOrCancellation()
                        released = true
                    }
                    if (released) break   // doigt relevé ou geste annulé
                    current()             // délai écoulé, doigt toujours posé : on répète
                    wait = 90L
                }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(TacColors.ChipDark), contentAlignment = Alignment.Center) {
            Text(if (plus) "+" else "−", style = TacText.Row.copy(color = TacColors.Blue))
        }
    }
}

@Composable
fun TacSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val theme = LocalTacTheme.current
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = TacColors.SwitchThumb, checkedTrackColor = theme.accent, checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color(0xFF9AA5A8), uncheckedTrackColor = Color(0xFF263033), uncheckedBorderColor = Color(0xFF3A4548)
        )
    )
}

@Composable
fun ToggleRow(icon: Int, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onChange(!checked) }.padding(horizontal = 12.dp).height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Glyph(icon, 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, style = TacText.Body, modifier = Modifier.weight(1f))
        TacSwitch(checked, onChange)
    }
}

/** En-tête des écrans secondaires : flèche retour, titre, engrenage (optionnel). */
@Composable
fun HeaderBar(title: String, onBack: () -> Unit, onSettings: (() -> Unit)?, showGearDecoration: Boolean = false) {
    Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TacClickable(Modifier.size(48.dp), onClick = onBack) { Glyph(R.drawable.ic_back, 22.dp) }
        Text(title, style = TacText.ScreenTitle, modifier = Modifier.weight(1f))
        if (onSettings != null) {
            TacClickable(Modifier.size(48.dp), onClick = onSettings) { Glyph(R.drawable.ic_setting, 22.dp) }
        } else if (showGearDecoration) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Glyph(R.drawable.ic_setting, 22.dp) }
        }
    }
}

enum class Tab(val label: String, val icon: Int) {
    CHRONO("Chrono", R.drawable.ic_stopwatch),
    TIMER("Minuteur", R.drawable.ic_timer),
    INTERVALS("Intervalles", R.drawable.ic_intervals),
    REST("Repos", R.drawable.ic_rest),
    HISTORY("Historiques", R.drawable.ic_history)
}

/** Navigation inférieure permanente (5 rubriques, icônes originales, rubrique active soulignée comme sur la maquette). */
@Composable
fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val theme = LocalTacTheme.current
    Row(
        Modifier.fillMaxWidth().background(theme.nav).windowInsetsPadding(WindowInsets.navigationBars).height(58.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Tab.entries.forEach { tab ->
            val active = tab == selected
            TacClickable(Modifier.weight(1f).fillMaxSize(), onClick = { onSelect(tab) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Glyph(tab.icon, 24.dp, if (active) Color.White else Color(0xFFD0D6D6))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        tab.label,
                        style = TacText.Tiny.copy(
                            color = if (active) Color.White else Color(0xFFD0D6D6),
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                            textDecoration = if (active) androidx.compose.ui.text.style.TextDecoration.Underline else null
                        ),
                        textAlign = TextAlign.Center, maxLines = 1
                    )
                }
            }
        }
    }
}

/** Anneau de progression (intervalles). */
@Composable
fun ProgressRing(fraction: Float, color: Color, modifier: Modifier = Modifier, stroke: Dp = 10.dp) {
    Canvas(modifier) {
        val sw = stroke.toPx()
        val d = size.minDimension - sw
        val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
        drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
        drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, tl, Size(d, d), style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
fun DarkCard(modifier: Modifier = Modifier, color: Color = TacColors.CardDark, content: @Composable () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(color)) { content() }
}
