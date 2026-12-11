package com.scrollivo.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Scrollivo design tokens (finalized brand brief).
 *
 * Primary: #8FBF45   Secondary: #A8C96A
 * Background: #000000   Surface: #111111
 * Text: #FFFFFF / #A3A3A3   Border/track: #262626
 *
 * Dark only, by design. No neon lime as the main accent; no purple/blue/orange/red.
 */
object Sc {
    val Black = Color(0xFF000000)
    val Lime = Color(0xFF8FBF45)   // Primary accent (was neon lime #C5FF4A)
    val Lime2 = Color(0xFFA8C96A)  // Secondary accent (was #D6FF75)
    val Surface = Color(0xFF111111)
    val SurfaceHigh = Color(0xFF1A1A1A)
    val Track = Color(0xFF262626)
    val Outline = Color(0xFF262626)
    val Warning = Color(0xFFFFB300)
    val Critical = Color(0xFFFF5252)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA3A3A3)
}

private val Scheme = darkColorScheme(
    primary = Sc.Lime, onPrimary = Sc.Black,
    secondary = Sc.Lime2, onSecondary = Sc.Black,
    background = Sc.Black, onBackground = Sc.TextPrimary,
    surface = Sc.Surface, onSurface = Sc.TextPrimary,
    surfaceVariant = Sc.SurfaceHigh, onSurfaceVariant = Sc.TextSecondary,
    outline = Sc.Track, error = Color(0xFFFF7A7A)
)

/** Dark only, by design. */
@Composable
fun ScrollivoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
