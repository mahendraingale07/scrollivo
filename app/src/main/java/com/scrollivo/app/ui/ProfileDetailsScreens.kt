package com.scrollivo.app.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyDetailsScreen(onBack: () -> Unit) {
    ScreenScaffold {
        DetailsToolbar("Privacy", onBack)
        ScrollivoCard {
            DetailSection(
                "Data collected",
                "When Usage Access is enabled, Scrollivo reads supported app foreground usage to record app sessions and their durations."
            )
            DetailSection(
                "Stored on this device",
                "Scrollivo stores recorded app sessions, estimated short-video counts, and your app preferences on this device. Delete My Data removes Scrollivo's records and does not remove Android's own usage history."
            )
            DetailSection(
                "Short-video counts",
                "If you enable the optional Short-video Counter, its Accessibility service checks view IDs and class names in supported apps to recognize feed and page changes. It does not read visible text or descriptions, and raw accessibility events are not retained or transmitted. Counts are estimates."
            )
            DetailSection(
                "Data sharing",
                "Scrollivo does not upload these records. The app does not request Internet permission and does not include advertising or analytics SDKs."
            )
        }
    }
}

@Composable
fun AboutDetailsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember(context) { context.scrollivoVersionName() }
    ScreenScaffold {
        DetailsToolbar("About Scrollivo", onBack)
        ScrollivoCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LogoMark(56.dp)
                Spacer(Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Scrollivo",
                        color = Sc.TextPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Version $version", color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Track app usage and understand estimated short-video counts, with your records stored on this device.",
                color = Sc.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun DetailsToolbar(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Sc.TextPrimary)
        }
        Text(
            title,
            color = Sc.TextPrimary,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun DetailSection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            title,
            color = Sc.TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(body, color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun Context.scrollivoVersionName(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }
        .getOrNull()
        ?: "Unknown"
