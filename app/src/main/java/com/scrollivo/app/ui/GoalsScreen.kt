package com.scrollivo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val timePresets = listOf(30, 45, 60, 90, 120, 180)
private val countPresets = listOf(25, 50, 100, 150, 200)

@Composable
fun GoalsScreen(vm: MainViewModel) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val summary by vm.todaySummary.collectAsStateWithLifecycle()
    val counts by vm.todayCounts.collectAsStateWithLifecycle()
    val used = summary?.totalMs ?: 0L

    ScreenScaffold {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LogoMark(48.dp)
            Text("Goals", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
        }

        ScrollivoCard {
            ToggleRow("Daily time limit", "Instagram + YouTube + TikTok combined", settings.timeGoalEnabled) { v -> vm.update { it.copy(timeGoalEnabled = v) } }
            if (settings.timeGoalEnabled) {
                TimeLimitPicker(settings.timeLimitMin) { m -> vm.update { it.copy(timeLimitMin = m) } }
                StatRow("Today", "${formatDuration(used)} / ${formatLimit(settings.timeLimitMin)}")
                LimeProgressBar(used.toFloat() / (settings.timeLimitMin * 60_000f))
            }
        }

        ScrollivoCard {
            ToggleRow("Short-video limit", "Instagram + YouTube + TikTok + Snapchat + Facebook videos per day", settings.countGoalEnabled) { v -> vm.update { it.copy(countGoalEnabled = v) } }
            if (settings.countGoalEnabled) {
                CountLimitPicker(settings.countGoal) { c -> vm.update { it.copy(countGoal = c) } }
                val total = counts.values.sum()
                StatRow("Today (estimated)", "$total / ${settings.countGoal}")
                LimeProgressBar(total.toFloat() / settings.countGoal)
                Secondary("This goal depends on the optional counter, whose counts are estimates.")
            }
        }

        ScrollivoCard {
            SectionTitle("When you reach a goal")
            Secondary("Scrollivo never blocks your apps. You'll see a friendly reminder and stay in control. Reminder notifications are planned for a later update.")
        }
    }
}

@Composable
fun TimeLimitPicker(current: Int, onSelect: (Int) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val idx = timePresets.indexOf(current).let { if (it < 0) timePresets.size else it }
    ChipRow(timePresets.map { formatLimit(it) } + (if (idx == timePresets.size) "Custom ${formatLimit(current)}" else "Custom"), idx) { i ->
        if (i < timePresets.size) onSelect(timePresets[i]) else custom = true
    }
    if (custom) NumberDialog("Daily limit in minutes", current, 1, 1440, { custom = false }) { onSelect(it); custom = false }
}

@Composable
fun CountLimitPicker(current: Int, onSelect: (Int) -> Unit) {
    var custom by remember { mutableStateOf(false) }
    val idx = countPresets.indexOf(current).let { if (it < 0) countPresets.size else it }
    ChipRow(countPresets.map { it.toString() } + (if (idx == countPresets.size) "Custom $current" else "Custom"), idx) { i ->
        if (i < countPresets.size) onSelect(countPresets[i]) else custom = true
    }
    if (custom) NumberDialog("Daily short-video limit", current, 1, 5000, { custom = false }) { onSelect(it); custom = false }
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
