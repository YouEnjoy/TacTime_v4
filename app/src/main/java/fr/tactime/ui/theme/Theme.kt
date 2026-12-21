package fr.tactime.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import fr.tactime.R

/** Couleurs échantillonnées sur les maquettes. */
object TacColors {
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB9C3C2)
    val TextDim = Color(0xFF8E9A99)
    val CentisGrey = Color(0xFFBDBDBD)
    val CardDark = Color(0xFF1F1F1F)
    val CardSettings = Color(0xFF0E1010)
    val ChipDark = Color(0xFF2D2D2D)
    val GreenLabel = Color(0xFF6B8863)
    val SwitchThumb = Color(0xFFBFC7C9)
    val Blue = Color(0xFF4C8DF6)

    // Code couleur intervalles (pastilles de la maquette)
    val Prepare = Color(0xFFD3A947)
    val Effort = Color(0xFF47A0D3)
    val Rest = Color(0xFF47D34C)

    val Better = Color(0xFF7CDC6A)
    val Worse = Color(0xFFE06C6C)
    val Warn = Color(0xFFE0B04A)
}

/** Style d'un bouton : dégradé vertical + liseré + couleur du texte. */
data class TacButtonStyle(val fillTop: Color, val fillBottom: Color, val border: Color, val text: Color)

/** Les trois familles de boutons de l'appli, toutes dérivées de la couleur d'accent du thème. */
data class TacButtons(val primary: TacButtonStyle, val glass: TacButtonStyle, val danger: TacButtonStyle)

/** Mélange linéaire de deux couleurs (t = 0 -> a, t = 1 -> b). */
fun mixColors(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t
)

/** Un thème d'apparence (cases 1 à 12 de l'écran Paramètres). 1-2 : couleurs des maquettes ; 3-12 : fonds d'écran fournis. */
data class TacTheme(
    val id: Int,
    val top: Color,
    val bottom: Color,
    val nav: Color,
    val accent: Color,          // couleur « signature » du thème : bouton principal, interrupteurs, sélections
    val wallpaper: Int?,        // ressource drawable ou null
    /** Opacité du voile sombre sur les fonds photo selon l'écran. */
    val scrimChrono: Float = 0.25f,
    val scrimOther: Float = 0.72f
) {
    val accentLight: Color = mixColors(accent, Color.White, 0.42f)
    val accentDark: Color = mixColors(accent, Color.Black, 0.50f)

    /** Couleur de la case de ce thème dans l'écran Apparence (aperçu de son accent). */
    val square: Color = mixColors(accent, Color.Black, 0.55f)

    /**
     * Boutons : « primary » = accent du thème (action principale : START, Restart, Démarrer) ;
     * « glass » = verre sombre translucide (actions secondaires : Reset, Laps, Pause) ;
     * « danger » = rouge sourd sur fond sombre (Stop, Arrêter). Aucun vert ou rouge saturé : tout suit le thème.
     */
    val buttons: TacButtons = TacButtons(
        primary = TacButtonStyle(mixColors(accent, Color.Black, 0.06f), mixColors(accent, Color.Black, 0.26f), accentLight, Color.White),
        glass = TacButtonStyle(Color(0x8C14181A), Color(0x8C080A0B), Color(0x38FFFFFF), Color(0xFFEBF0F0)),
        danger = TacButtonStyle(Color(0xCC4A2424), Color(0xCC381A1A), Color(0xB3C96B6B), Color(0xFFFFB4AE))
    )
}

object TacThemes {
    private val tealTop = Color(0xFF163239)
    private val tealBottom = Color(0xFF385860)
    private val greyTop = Color(0xFF454E4B)
    private val greyBottom = Color(0xFF535957)

    /** Les 10 fonds photo, dans l'ordre : 1-6 d'origine, 7-10 recadrés et centrés sur leur sujet. */
    private val wallpapers = listOf(
        R.drawable.bg_wallpaper_1, R.drawable.bg_wallpaper_2, R.drawable.bg_wallpaper_3, R.drawable.bg_wallpaper_4,
        R.drawable.bg_wallpaper_5, R.drawable.bg_wallpaper_6, R.drawable.bg_wallpaper_7, R.drawable.bg_wallpaper_8,
        R.drawable.bg_wallpaper_9, R.drawable.bg_wallpaper_10
    )

    /**
     * Accent de chaque fond, tiré automatiquement de ses teintes dominantes puis atténué et assombri
     * pour qu'un texte blanc reste lisible dessus (contraste >= 4,5:1 sur tout le dégradé du bouton, vérifié par calcul).
     */
    private val wallpaperAccents = listOf(
        Color(0xFF517885), Color(0xFF547985), Color(0xFF7F715C), Color(0xFF577985), Color(0xFF457B7F),
        Color(0xFF4B7B7F), Color(0xFF7F715C), Color(0xFF7F725E), Color(0xFF5F7585), Color(0xFF8A6D59)
    )

    val all: List<TacTheme> = listOf(
        TacTheme(1, tealTop, tealBottom, Color(0xFF394A50), Color(0xFF5D7780), null),
        TacTheme(2, greyTop, greyBottom, Color(0xFF454E4B), Color(0xFF5D806A), null)
    ) + wallpapers.mapIndexed { index, res ->
        val accent = wallpaperAccents[index]
        // Barre de navigation : version très sombre de l'accent, presque opaque, pour rester lisible sur la photo.
        TacTheme(3 + index, Color(0xFF0B1210), Color(0xFF1B2421), mixColors(accent, Color.Black, 0.72f).copy(alpha = 0.94f), accent, res)
    }

    fun byId(id: Int): TacTheme = all.firstOrNull { it.id == id } ?: all[0]
}

val LocalTacTheme = staticCompositionLocalOf { TacThemes.all[0] }

@OptIn(ExperimentalTextApi::class)
private val Lexend = FontFamily(
    Font(R.font.lexend, FontWeight.Light, variationSettings = FontVariation.Settings(FontVariation.weight(300))),
    Font(R.font.lexend, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.lexend, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.lexend, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.lexend, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700)))
)

object TacText {
    val family = Lexend
    private val textShadow = Shadow(color = Color(0x99000000), offset = Offset(0f, 3f), blurRadius = 10f)
    private fun s(size: Int, w: FontWeight = FontWeight.Normal, c: Color = TacColors.TextPrimary) =
        TextStyle(fontFamily = Lexend, fontSize = size.sp, fontWeight = w, color = c)

    val Title = s(26, FontWeight.SemiBold)
    val ScreenTitle = s(28, FontWeight.SemiBold).copy(shadow = textShadow)
    val BigTime = s(64, FontWeight.Normal).copy(shadow = textShadow)
    val Centis = s(34, FontWeight.Normal, TacColors.CentisGrey)
    val LapLine = s(18).copy(shadow = textShadow)
    val Body = s(14)
    val BodySmall = s(12, FontWeight.Normal, TacColors.TextSecondary)
    val Tiny = s(11, FontWeight.Normal, TacColors.TextSecondary)
    val Button = s(14, FontWeight.Medium)
    val Section = s(16, FontWeight.Normal, TacColors.TextSecondary)
    val Key = s(42, FontWeight.Light)
    val Row = s(20, FontWeight.Medium)
}

@Composable
fun TacTimeTheme(theme: TacTheme, content: @Composable () -> Unit) {
    // L'interface est toujours sombre (direction artistique des maquettes), quel que soit le mode du téléphone.
    val scheme = darkColorScheme(
        primary = theme.accent, onPrimary = Color.White,
        background = theme.top, onBackground = Color.White,
        surface = TacColors.CardDark, onSurface = Color.White,
        surfaceVariant = TacColors.CardDark, onSurfaceVariant = TacColors.TextSecondary
    )
    CompositionLocalProvider(LocalTacTheme provides theme) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
