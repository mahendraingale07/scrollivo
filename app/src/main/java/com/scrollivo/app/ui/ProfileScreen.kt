package com.scrollivo.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.domain.Platform

fun openSettings(context: Context, action: String) {
    try {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun PermissionsCard(vm: MainViewModel) {
    val ctx = LocalContext.current
    val usage by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val counter by vm.counterEnabled.collectAsStateWithLifecycle()
    ScrollivoCard {
        SectionTitle("Permissions")
        StatRow("Usage Access (required)", if (usage) "On" else "Off", if (usage) Sc.Lime else Sc.TextSecondary)
        Secondary("Lets Scrollivo see which app is open and for how long, so it can measure your time.")
        if (!usage) SecondaryButton("Open Usage Access settings") { openSettings(ctx, Settings.ACTION_USAGE_ACCESS_SETTINGS) }

        HorizontalDivider(color = Sc.Outline)
        StatRow("Short-video counter (optional)", if (counter) "On" else "Off", if (counter) Sc.Lime else Sc.TextSecondary)
        Secondary(
            "Uses Android Accessibility to detect supported short-video feeds and show the floating counter. While a supported app is open, it reads bounded view IDs and class names only; " +
                "it does not read visible text or descriptions, capture images or audio, or transmit accessibility events. Counts are estimates; the feature is experimental."
        )
        if (!counter) SecondaryButton("Open Accessibility settings") { openSettings(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
    }
}

@Composable
fun ProfileScreen(vm: MainViewModel, onOpenLab: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    ScreenScaffold {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LogoMark(48.dp)
            Column {
                Text("Scrollivo User", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                Secondary("Guest mode · data stays on this device")
            }
        }

        PermissionsCard(vm)

        ScrollivoCard {
            SectionTitle("Supported apps")
            Platform.entries.forEach { p ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconContainer(size = 48.dp) {
                        Text(p.displayName.take(1), style = MaterialTheme.typography.titleMedium, color = Sc.Lime)
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(p.displayName, style = MaterialTheme.typography.bodyLarge, color = Sc.TextPrimary)
                        Secondary("Data stays local. Optional Premium backup available. Scrollivo has free advertisements.")
                    }
                }
            }
        }

        ScrollivoCard {
            SectionTitle("Tracking")
            Platform.entries.forEach { p ->
                ToggleRow("Track ${p.displayName}", checked = settings.isTracked(p)) { v ->
                    vm.update {
                        when (p) {
                            Platform.INSTAGRAM -> it.copy(trackInstagram = v)
                            Platform.YOUTUBE -> it.copy(trackYoutube = v)
                            Platform.TIKTOK -> it.copy(trackTiktok = v)
                            Platform.SNAPCHAT -> it.copy(trackSnapchat = v)
                            Platform.FACEBOOK -> it.copy(trackFacebook = v)
                        }
                    }
                }
            }
            ToggleRow("Floating counter", "Small draggable bubble while a tracked app is open", settings.overlayEnabled) { v -> vm.update { it.copy(overlayEnabled = v) } }
        }

        ScrollivoCard {
            SectionTitle("Privacy")
            Secondary("Stored on this device: app usage sessions, estimated short-video counts and your settings. Optional Premium Gmail backup available. Scrollivo has free advertisements to support development.")
        }

        ScrollivoCard {
            SectionTitle("Detection lab")
            Secondary("For testing the counter. Shows a live, in-memory log of which scroll events matched, using view ids and class names only. Never saved or uploaded.")
            ToggleRow("Enable detection lab", checked = settings.detectionLab) { v -> vm.update { it.copy(detectionLab = v) } }
            if (settings.detectionLab) SecondaryButton("Open detection log", onClick = onOpenLab)
        }

        ScrollivoCard {
            SectionTitle("Your data")
            Secondary("Deletes Scrollivo's recorded sessions and counts. Android's own usage history isn't affected.")
            SecondaryButton("Delete all my data") { confirmDelete = true }
        }

        Secondary("Scrollivo 0.2.0")
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete all data?") },
        text = { Text("This removes all sessions and counts Scrollivo has recorded. It can't be undone.") },
        confirmButton = { TextButton(onClick = { vm.deleteAllData(); confirmDelete = false }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
}
