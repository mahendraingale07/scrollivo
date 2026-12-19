package com.scrollivo.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.R

private val timePresets = listOf(60, 120, 180) // 1h, 2h, 3h
private val countPresets = listOf(100, 200, 300)

@Composable
fun GoalsScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val summary by vm.todaySummary.collectAsStateWithLifecycle()
    val counts by vm.todayCounts.collectAsStateWithLifecycle()
    val usedMs = summary?.totalMs ?: 0L

    ScreenScaffold {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LogoMark(40.dp)
                Text(
                    "Goals",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Sc.TextPrimary
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Set your daily limits for short videos and total time.",
                    color = Sc.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Box(
                    Modifier
                        .width(48.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Sc.Lime)
                )
            }
        }

        Spacer(Modifier.height(4.dp))

        // Short-video Limit Card
        val totalCounts = counts.values.sum()
        GoalLimitCard(
            title = "Short-video Limit",
            icon = Icons.Default.PlayArrow,
            currentLimit = settings.countGoal,
            presets = countPresets,
            onLimitSelect = { newVal -> vm.update { it.copy(countGoal = newVal, countGoalEnabled = true) } },
            statusLabel = "Today (estimated)",
            statusValue = "$totalCounts / ${settings.countGoal}",
            progress = if (settings.countGoal > 0) totalCounts.toFloat() / settings.countGoal else 0f,
            formatPreset = { it.toString() },
            isTimeLimit = false
        )

        Spacer(Modifier.height(8.dp))

        // Daily Time Limit Card
        GoalLimitCard(
            title = "Daily Time Limit",
            icon = Icons.Default.DateRange,
            currentLimit = settings.timeLimitMin,
            presets = timePresets,
            onLimitSelect = { newVal -> vm.update { it.copy(timeLimitMin = newVal, timeGoalEnabled = true) } },
            statusLabel = "Today",
            statusValue = "${formatDuration(usedMs)} / ${formatLimit(settings.timeLimitMin)}",
            progress = if (settings.timeLimitMin > 0) usedMs.toFloat() / (settings.timeLimitMin * 60_000f) else 0f,
            formatPreset = { formatLimit(it) },
            isTimeLimit = true
        )

        Spacer(Modifier.height(8.dp))

        // Reminder Card
        ScrollivoCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GoalIconContainer(size = 40.dp) {
                    Icon(Icons.Default.Notifications, null, tint = Sc.Lime, modifier = Modifier.size(24.dp))
                }
                Text("When You Reach a Goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Scrollivo never blocks your apps. You'll see a friendly reminder and stay in control.",
                style = MaterialTheme.typography.bodyMedium,
                color = Sc.TextSecondary
            )
        }

        Spacer(Modifier.height(24.dp))

        // App Coverage Icons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text("Limits apply to: ", color = Sc.TextPrimary, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                AppIcon(R.drawable.ic_instagram)
                AppIcon(R.drawable.ic_youtube)
                AppIcon(R.drawable.ic_tiktok)
                AppIcon(R.drawable.ic_snapchat)
                AppIcon(R.drawable.ic_facebook)
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun AppIcon(resId: Int) {
    Icon(
        painter = painterResource(resId),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = Color.Unspecified
    )
}

@Composable
fun GoalIconContainer(size: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(size)
            .border(1.dp, Sc.Outline, RoundedCornerShape(12.dp))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun GoalLimitCard(
    title: String,
    icon: ImageVector,
    currentLimit: Int,
    presets: List<Int>,
    onLimitSelect: (Int) -> Unit,
    statusLabel: String,
    statusValue: String,
    progress: Float,
    formatPreset: (Int) -> String,
    isTimeLimit: Boolean
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    val isCustom = currentLimit !in presets

    ScrollivoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            GoalIconContainer(size = 40.dp) {
                Icon(icon, null, tint = Sc.Lime, modifier = Modifier.size(24.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
        }
        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            presets.forEach { preset ->
                LimitButton(
                    text = formatPreset(preset),
                    selected = currentLimit == preset,
                    modifier = Modifier.weight(1f)
                ) { onLimitSelect(preset) }
            }
            LimitButton(
                text = "Custom",
                selected = isCustom,
                modifier = Modifier.weight(1f)
            ) { showCustomDialog = true }
        }
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(statusLabel, color = Sc.TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(statusValue, color = Sc.TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(8.dp))

        LimeProgressBar(progress)
    }

    if (showCustomDialog) {
        if (isTimeLimit) {
            TimeCustomDialog(
                initialMin = currentLimit,
                onDismiss = { showCustomDialog = false },
                onConfirm = { mins ->
                    onLimitSelect(mins)
                    showCustomDialog = false
                }
            )
        } else {
            NumberDialog(
                title = "Custom Video Limit",
                initial = currentLimit,
                min = 1,
                max = 5000,
                onDismiss = { showCustomDialog = false },
                onConfirm = { valValue ->
                    onLimitSelect(valValue)
                    showCustomDialog = false
                }
            )
        }
    }
}

@Composable
fun LimitButton(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() },
        color = if (selected) Sc.Lime else Sc.SurfaceHigh,
        border = if (selected) null else BorderStroke(1.dp, Sc.Outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                color = if (selected) Sc.Black else Sc.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun TimeCustomDialog(initialMin: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var hoursText by remember { mutableStateOf((initialMin / 60).toString()) }
    var minsText by remember { mutableStateOf((initialMin % 60).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Time Limit") },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = hoursText,
                    onValueChange = { hoursText = it.filter(Char::isDigit).take(2) },
                    modifier = Modifier.weight(1f),
                    label = { Text("Hours") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text(":", color = Sc.TextPrimary, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = minsText,
                    onValueChange = { minsText = it.filter(Char::isDigit).take(2) },
                    modifier = Modifier.weight(1f),
                    label = { Text("Mins") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val h = hoursText.toIntOrNull() ?: 0
                val m = minsText.toIntOrNull() ?: 0
                val total = (h * 60) + m
                if (total > 0) onConfirm(total)
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NumberDialog(title: String, initial: Int, min: Int, max: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by remember { mutableStateOf(initial.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in min..max
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it.filter(Char::isDigit).take(5) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = !valid, supportingText = { Text("Between $min and $max") }
            )
        },
        confirmButton = { TextButton(onClick = { if (valid) onConfirm(value!!) }, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
