package com.scrollivo.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.data.PlatformRegistry
import com.scrollivo.app.domain.Platform

fun openSettings(context: Context, action: String) {
    try {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ProfileScreen(vm: MainViewModel, onOpenLab: () -> Unit, onOpenPrivacy: () -> Unit, onOpenAbout: () -> Unit) {
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsStateWithLifecycle()
    val usage by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val counter by vm.counterEnabled.collectAsStateWithLifecycle()
    val registry = remember(ctx) { PlatformRegistry(ctx) }
    val availability by registry.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }
    var showDeveloperAccess by remember { mutableStateOf(false) }
    val version = remember(ctx) {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "Unknown"
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { registry.refresh() }

    ScreenScaffold {
        ProfileHeader()

        ScrollivoCard {
            SectionTitle("Permissions")
            PermissionRow(Icons.Filled.BarChart, "Usage Access", null,
                "Lets Scrollivo see which app is open and for how long, so it can measure your time.", usage)
            if (!usage) SecondaryButton("Open Usage Access settings") {
                openSettings(ctx, Settings.ACTION_USAGE_ACCESS_SETTINGS)
            }
            HorizontalDivider(color = Sc.Outline)
            PermissionRow(Icons.Filled.Accessibility, "Short-video Counter", null,
                "Uses Android Accessibility to detect short-video feeds and count them.", counter)
            if (!counter) SecondaryButton("Open Accessibility settings") {
                openSettings(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            }
        }

        ScrollivoCard {
            SectionTitle("Supported Apps")
            SettingsSecondary("Track your short-video usage on supported apps.")
            val platformsInDisplayOrder = Platform.entries
                .withIndex()
                .sortedWith(
                    compareByDescending<IndexedValue<Platform>> { availability.isInstalled(it.value) }
                        .thenBy { it.index }
                )
                .map { it.value }
            platformsInDisplayOrder.forEachIndexed { index, platform ->
                if (index > 0) HorizontalDivider(color = Sc.Outline)
                SupportedAppRow(platform, availability.isInstalled(platform))
            }
        }

        FloatingCounterCard(settings.overlayEnabled) { enabled ->
            vm.update { it.copy(overlayEnabled = enabled) }
        }

        InfoCard(
            icon = Icons.Filled.Shield,
            title = "Privacy",
            description = "Your data stays on this device. We only record app usage sessions and estimated short-video counts.",
            onClick = onOpenPrivacy
        )
        InfoCard(
            icon = Icons.Filled.DeleteOutline,
            title = "Delete My Data",
            description = "Deletes Scrollivo's recorded sessions and counts. Android's own usage history isn't affected.",
            destructive = true,
            onClick = { confirmDelete = true }
        )
        AboutCard(version, onClick = onOpenAbout) { showDeveloperAccess = true }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        containerColor = Sc.Surface,
        titleContentColor = Sc.TextPrimary,
        textContentColor = Sc.TextSecondary,
        title = { Text("Delete Scrollivo data?") },
        text = { Text("This permanently deletes Scrollivo's recorded app sessions and estimated short-video counts. Android's own usage history is not affected. This action can't be undone.") },
        confirmButton = {
            TextButton(onClick = { vm.deleteAllData(); confirmDelete = false }, colors = ButtonDefaults.textButtonColors(contentColor = Sc.Critical)) {
                Text("Delete data")
            }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )

    if (showDeveloperAccess) AlertDialog(
        onDismissRequest = { showDeveloperAccess = false },
        containerColor = Sc.Surface,
        titleContentColor = Sc.TextPrimary,
        textContentColor = Sc.TextSecondary,
        title = { Text("Detection Lab", color = Sc.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsSecondary("Developer diagnostics use an in-memory log of view IDs and class names. No visible text or raw accessibility events are saved or transmitted.")
                ToggleRow("Enable detection lab", checked = settings.detectionLab) { enabled ->
                    vm.update { it.copy(detectionLab = enabled) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = settings.detectionLab, onClick = { showDeveloperAccess = false; onOpenLab() }) {
                Text("Open log")
            }
        },
        dismissButton = { TextButton(onClick = { showDeveloperAccess = false }) { Text("Close") } }
    )
}

@Composable
private fun ProfileHeader() {
    ScrollivoCard(verticalPadding = 14.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LogoMark(44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Scrollivo User", color = Sc.TextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Guest mode · Data stays on this device",
                    color = Sc.TextSecondary,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    maxLines = 1
                )
            }
            Tag("Guest")
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    badge: String?,
    description: String,
    enabled: Boolean
) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 80.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ProfileIconContainer(54.dp) { Icon(icon, null, tint = Sc.Lime, modifier = Modifier.size(26.dp)) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                if (badge != null) Tag(badge)
            }
            SettingsSecondary(description)
        }
        Text(
            if (enabled) "Enabled" else "Disabled",
            color = if (enabled) Sc.Lime else Sc.TextSecondary,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun SupportedAppRow(platform: Platform, installed: Boolean) {
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 52.dp).padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Image(
            painter = painterResource(platformIconResource(platform)),
            contentDescription = "${platform.displayName} app icon",
            modifier = Modifier.size(28.dp)
        )
        Text(platform.displayName, modifier = Modifier.weight(1f), color = Sc.TextPrimary,
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge("Supported", positive = true)
            StatusBadge(if (installed) "Installed" else "Not installed", positive = installed)
        }
    }
}

@Composable
private fun StatusBadge(text: String, positive: Boolean) {
    val tint = if (positive) Sc.Lime else Sc.TextSecondary
    Row(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(if (positive) Sc.Lime.copy(alpha = 0.14f) else Sc.SurfaceHigh)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (positive) Icon(Icons.Filled.Check, null, tint = tint, modifier = Modifier.size(14.dp))
        Text(text, color = tint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun FloatingCounterCard(enabled: Boolean, onChange: (Boolean) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Sc.Lime.copy(alpha = 0.07f)),
        border = BorderStroke(1.dp, Sc.Lime)
    ) {
        Row(
            Modifier.fillMaxWidth().minimumInteractiveComponentSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ProfileIconContainer(48.dp) {
                Icon(Icons.Filled.RadioButtonUnchecked, null, tint = Sc.Lime, modifier = Modifier.size(25.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Floating Counter", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                SettingsSecondary("Show a small, draggable counter bubble while a tracked app is open.")
            }
            Switch(checked = enabled, onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = Sc.Lime, checkedThumbColor = Sc.Black))
        }
    }
}

@Composable
private fun InfoCard(icon: ImageVector, title: String, description: String, destructive: Boolean = false, onClick: (() -> Unit)? = null) {
    val tint = if (destructive) Sc.Critical else Sc.Lime
    ScrollivoCard(
        modifier = Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalPadding = 14.dp
    ) {
        Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ProfileIconContainer(50.dp) { Icon(icon, null, tint = tint, modifier = Modifier.size(28.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Sc.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                SettingsSecondary(description)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = if (onClick != null) "Open $title" else null, tint = Sc.TextSecondary)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AboutCard(version: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    ScrollivoCard(
        verticalPadding = 12.dp,
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 54.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ProfileIconContainer(48.dp) { Icon(Icons.Filled.Info, null, tint = Sc.Lime, modifier = Modifier.size(27.dp)) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("About Scrollivo", color = Sc.TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                SettingsSecondary("Version $version")
            }
            Icon(Icons.Filled.ChevronRight, null, tint = Sc.TextSecondary)
        }
    }
}

@Composable
private fun SettingsSecondary(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ProfileIconContainer(size: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    Box(Modifier.size(size).clip(RoundedCornerShape(16.dp)).background(Sc.SurfaceHigh), contentAlignment = Alignment.Center) {
        content()
    }
}
