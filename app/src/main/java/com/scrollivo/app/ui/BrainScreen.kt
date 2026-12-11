package com.scrollivo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val levels = listOf("Awareness", "Wake Up", "Interrupt", "Balance", "Control", "Mastery")

/** Brain artwork per level, from the supplied illustrations. */
fun brainAssetFor(level: Int) = when (level) {
    1 -> "brain_sleeping"
    2, 3 -> "brain_awake"
    4, 5 -> "brain_meditating"
    else -> "brain_crowned"
}

@Composable
fun BrainScreen() {
    val level = 1 // XP rules aren't implemented yet, so everyone is honestly at level 1.
    ScreenScaffold {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LogoMark(48.dp)
            Text("Brain", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
        }
        ScrollivoCard {
            ScrollivoImage(brainAssetFor(level), Modifier.size(180.dp).align(Alignment.CenterHorizontally), "Scrollivo Brain")
            Text("Level $level", color = Sc.TextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.CenterHorizontally))
            Text(levels[level - 1], color = Sc.Lime, modifier = Modifier.align(Alignment.CenterHorizontally))
            Secondary("XP, rewards and achievements aren't live yet. They'll arrive in an upcoming update, and missing a day will never cost you progress.")
        }
        ScrollivoCard {
            SectionTitle("The six levels")
            levels.forEachIndexed { i, n -> StatRow("${i + 1}  $n", if (i + 1 == level) "You are here" else "", Sc.Lime) }
            Secondary("The Brain is a progress game for building awareness. It says nothing about real brain health.")
        }
    }
}
