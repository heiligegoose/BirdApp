@file:OptIn(ExperimentalTextApi::class)

package app.voelgids.ui

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.voelgids.R

object Ink {
    val ground = Color(0xFF111C27)
    val nav = Color(0xFF0B141D)
    val card = Color(0xFF1D2C39)
    val cardDim = Color(0xFF17232F)
    val control = Color(0xFF22323F)
    val text = Color(0xFFF3F1EA)
    val soft = Color(0xFFDBE1E6)
    val muted = Color(0xFFB7C3CC)
    val amber = Color(0xFFF5AE3D)
    val onAmber = Color(0xFF231703)
    val green = Color(0xFF8FD15F)
    val seen = Color(0xFF2F6B3A)
    val present = Color(0xFF3F7F3A)
    val callout = Color(0xFFFFD48A)
    val step = Color(0xFF33475A)
    val outline = Color(0xFF4A5D6E)
    val sea = Color(0xFF14283A)
    val land = Color(0xFF33495A)
    val border = Color(0xFF7D95A5)
    val range = Color(0xFF69AD4B)
}

private val weights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold)
private fun at(weight: FontWeight) = FontVariation.Settings(FontVariation.weight(weight.weight))

val Figtree = FontFamily(
    weights.map { Font(R.font.figtree, it, variationSettings = at(it)) } +
        Font(R.font.figtree_italic, FontWeight.Normal, FontStyle.Italic, variationSettings = at(FontWeight.Normal)),
)
val Bricolage = FontFamily(listOf(FontWeight.Bold, FontWeight.ExtraBold).map { Font(R.font.bricolage_grotesque, it, variationSettings = at(it)) })

object Type {
    val body = TextStyle(fontFamily = Figtree, fontSize = 16.sp, lineHeight = 23.sp, color = Ink.text)
    val small = body.copy(fontSize = 15.sp, lineHeight = 19.sp)
    val tiny = body.copy(fontSize = 14.sp, lineHeight = 18.sp)
    val strong = body.copy(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold)
    val button = body.copy(fontWeight = FontWeight.Bold)
    val title = body.copy(fontFamily = Bricolage, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold)
    val page = title.copy(fontSize = 28.sp, lineHeight = 34.sp)
    val section = title.copy(fontSize = 18.sp, lineHeight = 24.sp)
}

@Composable
fun VoelgidsTheme(content: @Composable () -> Unit) {
    val colours = darkColorScheme(
        primary = Ink.amber, onPrimary = Ink.onAmber, background = Ink.ground, onBackground = Ink.text,
        surface = Ink.ground, onSurface = Ink.text, surfaceVariant = Ink.card, onSurfaceVariant = Ink.muted, outline = Ink.outline,
    )
    MaterialTheme(colorScheme = colours) {
        CompositionLocalProvider(
            LocalContentColor provides Ink.text,
            LocalTextStyle provides Type.body,
            LocalTextSelectionColors provides TextSelectionColors(Ink.amber, Ink.amber.copy(alpha = 0.4f)),
            content = content,
        )
    }
}

/** A colour from the data, such as #566b88. */
fun colour(hex: String) = Color(android.graphics.Color.parseColor(hex))
