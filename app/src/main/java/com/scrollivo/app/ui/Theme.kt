package com.scrollivo.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Scrollivo design tokens — permanent muted base (no neon, no purple).
 *
 * Background: #000000   Card: #111111   Elevated card: #191919
 * Brand accent: #8FBF45   Soft lime: #D6FF75
 * Border: #292929   Progress track: #303030
 * Primary text: #FFFFFF   Secondary text: #9A9A9A
 * Dark only, by design. No purple.
 */
object Sc {
    val Black = Color(0xFF000000)
    val Lime = Color(0xFF8FBF45)      // Muted olive-green per user override
    val Lime2 = Color(0xFFD6FF75)     // Soft lime per design spec
    val Surface = Color(0xFF111111)
    val SurfaceHigh = Color(0xFF191919)
    val Track = Color(0xFF303030)
    val Outline = Color(0xFF292929)
    val Warning = Color(0xFFFFB300)
    val Critical = Color(0xFFFF5252)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9A9A9A)     // #9A9A9A

    // Usage accent states (see ui/theme/usage/UsageTheme.kt for the resolver)
    val AccentNormal = Lime                    // #8FBF45  0–79%
    val AccentApproaching = Color(0xFFC5B078)  // 80–99%
    val AccentTargetReached = Color(0xFFC58F68) // 100–124%
    val AccentOveruse = Color(0xFFBC7D7D)      // 125–199%
    val AccentHeavyOveruse = Color(0xFFA95F68) // 200%+
}

private val Scheme = darkColorScheme(
    primary = Sc.Lime, onPrimary = Sc.Black,
    secondary = Sc.Lime2, onSecondary = Sc.Black,
    background = Sc.Black, onBackground = Sc.TextPrimary,
    surface = Sc.Surface, onSurface = Sc.TextPrimary,
    surfaceVariant = Sc.SurfaceHigh, onSurfaceVariant = Sc.TextSecondary,
    outline = Sc.Outline, error = Color(0xFFFF7A7A)
)

/** Dark only, by design. */
@Composable
fun ScrollivoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
