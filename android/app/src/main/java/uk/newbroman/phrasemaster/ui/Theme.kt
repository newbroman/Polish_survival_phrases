package uk.newbroman.phrasemaster.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import uk.newbroman.phrasemaster.R

/** The colours of Polish road signs: green for the road, blue for services, brown for places, red for emergencies. */
class Signs(val dark: Boolean, val bg: Color, val ink: Color, val soft: Color, val line: Color, val edge: Color, val panel: Color,
            val green: Color, val blue: Color, val brown: Color, val red: Color, val link: Color, val good: Color, val bad: Color) {
    val on = Color(0xFFFFFFFF)
    /** the board held up to someone */
    val yellow = Color(0xFFFFD21F)
    val onYellow = Color(0xFF111111)
    fun board(name: String) = when (name) { "blue" -> blue; "brown" -> brown; "red" -> red; else -> green }
}
private val Light = Signs(false, Color(0xFFFFFFFF), Color(0xFF131A16), Color(0xFF4D5A53), Color(0xFFCFD8D2), Color(0xFF7B8A82), Color(0xFFEEF2EF),
    Color(0xFF00663F), Color(0xFF0A4C9C), Color(0xFF6B3A1E), Color(0xFFB8141C), Color(0xFF00613C), Color(0xFF00663F), Color(0xFFA3121A))
private val Dark = Signs(true, Color(0xFF101512), Color(0xFFEEF3EF), Color(0xFFAEBBB3), Color(0xFF34403A), Color(0xFF708078), Color(0xFF1A221D),
    Color(0xFF0A6B45), Color(0xFF1A58A8), Color(0xFF7A4727), Color(0xFFB41F27), Color(0xFF6FD3A5), Color(0xFF7DDCAE), Color(0xFFFF9C9C))

val LocalSigns = staticCompositionLocalOf { Light }

private val Overpass = FontFamily(Font(R.font.overpass_regular, FontWeight.Normal), Font(R.font.overpass_semibold, FontWeight.SemiBold),
    Font(R.font.overpass_bold, FontWeight.Bold), Font(R.font.overpass_extrabold, FontWeight.ExtraBold))

/** even lines; strict, so that no Japanese or Chinese line starts with a question mark */
private val HEADING = LineBreak(LineBreak.Strategy.Balanced, LineBreak.Strictness.Strict, LineBreak.WordBreak.Default)

object Type {
    val body = TextStyle(fontFamily = Overpass, fontSize = 17.sp, lineHeight = 1.42.em)
    val small = body.copy(fontSize = 16.sp, lineHeight = 1.3.em)
    val h1 = body.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 1.12.em, lineBreak = HEADING)
    val title = h1.copy(fontSize = 22.sp)
    val h2 = body.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 1.2.em, lineBreak = HEADING)
    val row = body.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 1.25.em)
    val label = body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 1.15.em)
    val button = body.copy(fontWeight = FontWeight.Bold, lineHeight = 1.2.em)
    val sign = body.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 1.15.em, lineBreak = HEADING)
    val say = body.copy(fontSize = 19.sp)
    val polish = body.copy(fontWeight = FontWeight.ExtraBold, lineHeight = 1.14.em, lineBreak = HEADING)
}

@Composable
fun AppTheme(choice: String, content: @Composable () -> Unit) {
    val dark = when (choice) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    val s = if (dark) Dark else Light
    val base = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(base.copy(primary = s.link, onPrimary = s.bg, surface = s.bg, onSurface = s.ink, onSurfaceVariant = s.soft, background = s.bg, onBackground = s.ink,
        outline = s.edge, outlineVariant = s.line, error = s.bad, surfaceContainerHighest = s.panel)) {
        CompositionLocalProvider(LocalSigns provides s, LocalTextStyle provides Type.body,
            LocalTextSelectionColors provides TextSelectionColors(s.link, s.link.copy(alpha = 0.35f)), content = content)
    }
}
