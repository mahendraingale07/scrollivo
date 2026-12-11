package com.scrollivo.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Scrollivo design tokens — permanent muted base (no neon, no purple).
 *
 * Background: #000000   Card: #111111   Elevated card: #191919
 * Brand olive: #8FBF45   Soft olive: #A8C96A
 * Border: #292929   Progress track: #303030
 * Primary text: #FFFFFF   Secondary text: #A0A0A0
 * Dark only, by design. No purple.
 *
 * Usage accent states (Phase 3 — accent elements only; cards stay black):
 *   Normal 0–79%: #8FBF45   Approaching 80–99%: #E6B83F
 *   Target achieved 100–149%: #F59B36   Overuse 150–199%: #FF777D
 *   Heavy overuse 200%+: #FF4658
 */
object Sc {
    val Black = Color(0xFF000000)
    val Lime = Color(0xFF8FBF45)      // Brand olive (replaces neon #C5FF4A)
    val Lime2 = Color(0xFFA8C96A)     // Soft olive (replaces #D6FF75)
    val Surface = Color(0xFF111111)
    val SurfaceHigh = Color(0xFF191919)
    val Track = Color(0xFF303030)
    val Outline = Color(0xFF292929)
    val Warning = Color(0xFFFFB300)
    val Critical = Color(0xFFFF5252)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA0A0A0)

    // Usage accent states (see ui/theme/usage/UsageTheme.kt for the resolver)
    val AccentNormal = Lime                    // #8FBF45  0–79%
    val AccentApproaching = Color(0xFFE6B83F)  // 80–99%
    val AccentTargetAchieved = Color(0xFFF59B36) // 100–149%
    val AccentOveruse = Color(0xFFFF777D)      // 150–199%
    val AccentHeavyOveruse = Color(0xFFFF4658) // 200%+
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
