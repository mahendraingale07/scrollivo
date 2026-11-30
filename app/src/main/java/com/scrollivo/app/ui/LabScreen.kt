package com.scrollivo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.service.DetectionLab

@Composable
fun LabScreen(onBack: () -> Unit) {
    val lines by DetectionLab.lines.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(Sc.Black).statusBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Detection log", style = MaterialTheme.typography.headlineMedium, color = Sc.TextPrimary)
        Secondary("Open Instagram Reels or YouTube Shorts to see feed detection, candidate stabilization, confirmed sessions, duplicate suppression and feed exit. Candidate labels and identities are never shown in this log. TikTok continues to show its estimated swipe matches.")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("Back", Modifier.weight(1f), onBack)
            SecondaryButton("Clear", Modifier.weight(1f)) { DetectionLab.clear() }
        }
        if (lines.isEmpty()) Secondary("No events yet. The counter service must be on, and the lab enabled in Profile.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(lines) { _, l -> Text(l, color = Sc.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp) }
        }
    }
}
