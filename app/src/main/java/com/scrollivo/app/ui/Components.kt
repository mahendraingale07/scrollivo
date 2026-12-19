package com.scrollivo.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Loads a supplied design asset by resource name (e.g. "brain_sleeping"). Looked up at runtime so the app still
 * shows [fallback] if tools/Import-ScrollivoAssets.ps1 hasn't been run yet.
 */
@Composable
fun ScrollivoImage(name: String, modifier: Modifier = Modifier, contentDescription: String? = null, contentScale: ContentScale = ContentScale.Fit, fallback: @Composable () -> Unit = {}) {
    val ctx = LocalContext.current
    val id = remember(name) { ctx.resources.getIdentifier(name, "drawable", ctx.packageName) }
    if (id != 0) Image(painterResource(id), contentDescription, modifier, contentScale = contentScale) else fallback()
}

@Composable
fun LogoMark(size: Dp = 40.dp) {
    ScrollivoImage("scrollivo_mark_app", Modifier.size(size), "Scrollivo", contentScale = ContentScale.Fit) {
        Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(Sc.Lime), contentAlignment = Alignment.Center) {
            Text("S", color = Sc.Black, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
fun TabHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(modifier.fillMaxWidth().defaultMinSize(minHeight = 56.dp).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        LogoMark(40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
            subtitle?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Sc.TextSecondary) }
        }
        trailing?.invoke()
    }
}

@Composable
fun ScreenScaffold(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .fillMaxSize()
        .background(Sc.Black)
        .statusBarsPadding()
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    content = content
)

@Composable
fun ScrollivoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    horizontalPadding: Dp = 18.dp,
    verticalPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = Sc.Surface)
    val shape = RoundedCornerShape(22.dp)
    val border = BorderStroke(1.dp, Sc.Outline)
    val inner: @Composable ColumnScope.() -> Unit = { Column(Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding), verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
    if (onClick != null) Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, content = inner)
    else Card(modifier = modifier.fillMaxWidth(), shape = shape, colors = colors, border = border, content = inner)
}

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Button(
    onClick = onClick, modifier = modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Sc.Lime, contentColor = Sc.Black)
) { Text(text, fontWeight = FontWeight.Bold) }

@Composable
fun SecondaryButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick, modifier = modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(24.dp),
    border = BorderStroke(1.dp, Sc.Lime), colors = ButtonDefaults.outlinedButtonColors(contentColor = Sc.Lime)
) { Text(text, fontWeight = FontWeight.SemiBold) }

@Composable
fun SectionTitle(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Sc.TextPrimary)

@Composable
fun Secondary(text: String, modifier: Modifier = Modifier) = Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = Sc.TextSecondary)

@Composable
fun Tag(text: String) = Box(
    Modifier.clip(RoundedCornerShape(12.dp)).background(Sc.Lime.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 4.dp)
) { Text(text, color = Sc.Lime, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold) }

@Composable
fun EstimatedBadge() = Row(
    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Sc.Lime.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
) {
    Icon(Icons.Default.Star, null, modifier = Modifier.size(12.dp), tint = Sc.Lime)
    Text("Estimated", color = Sc.Lime, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
}

@Composable
fun LimeProgressBar(progress: Float, modifier: Modifier = Modifier, color: Color = Sc.Lime) = Box(
    modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(Sc.Track)
) { Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(color)) }

@Composable
fun ProgressRing(progress: Float, size: Dp, modifier: Modifier = Modifier, color: Color = Sc.Lime, stroke: Dp = 14.dp, content: @Composable BoxScope.() -> Unit) =
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokePx = stroke.toPx()
            val inset = strokePx / 2
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(Sc.Track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(strokePx, cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(strokePx, cap = StrokeCap.Round))
        }
        content()
    }

@Composable
fun StatRow(label: String, value: String, valueColor: Color = Sc.TextPrimary) = Row(
    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
) {
    Text(label, color = Sc.TextPrimary)
    Text(value, color = valueColor, fontWeight = FontWeight.SemiBold)
}

@Composable
fun ToggleRow(title: String, subtitle: String? = null, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
) {
    Column(Modifier.weight(1f)) {
        Text(title, color = Sc.TextPrimary)
        subtitle?.let { Secondary(it) }
    }
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(checkedTrackColor = Sc.Lime, checkedThumbColor = Sc.Black, uncheckedTrackColor = Sc.Track, uncheckedThumbColor = Sc.TextSecondary, uncheckedBorderColor = Sc.Track)
    )
}

@Composable
fun ChipRow(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) = Row(
    Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
    labels.forEachIndexed { i, l ->
        FilterChip(
            selected = i == selectedIndex, onClick = { onSelect(i) }, label = { Text(l) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Sc.Lime, selectedLabelColor = Sc.Black,
                containerColor = Sc.SurfaceHigh, labelColor = Sc.TextPrimary
            )
        )
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Sc.Surface).padding(4.dp)
) {
    options.forEachIndexed { i, o ->
        Box(
            Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                .background(if (i == selected) Sc.Lime else Color.Transparent)
                .clickable { onSelect(i) }.padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) { Text(o, color = if (i == selected) Sc.Black else Sc.TextSecondary, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
fun DonutChart(percentage: Float, size: Dp, modifier: Modifier = Modifier, color: Color = Sc.Lime) = Box(
    modifier.size(size).clip(RoundedCornerShape(size / 2)),
    contentAlignment = Alignment.Center
) {
    Canvas(modifier.fillMaxSize()) {
        val radius = size.toPx() / 2f
        val startAngle = -90f
        val sweepAngle = percentage * 360f
        drawArc(Sc.Track, startAngle, sweepAngle, false, Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(2f, cap = StrokeCap.Round))
        drawArc(color, startAngle, sweepAngle, false, Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(2f, cap = StrokeCap.Round))
    }
}

@Composable
fun DonutChartWithLabel(percentage: Float, size: Dp, label: String, modifier: Modifier = Modifier, color: Color = Sc.Lime) = Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp)
) {
    DonutChart(percentage, size, color = color)
    Text(label, color = Sc.TextPrimary, style = MaterialTheme.typography.bodySmall)
}

@Composable
fun ShortVideoCard(appName: String, iconRes: Int, estimated: Boolean, modifier: Modifier = Modifier) = Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = Sc.Surface)
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(id = iconRes),
            contentDescription = "${appName} icon",
            modifier = Modifier.size(32.dp)
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(appName, color = Sc.TextPrimary, style = MaterialTheme.typography.bodyMedium)
            if (estimated) {
                EstimatedBadge()
            }
        }
    }
}

/**
 * Displays statistics in a row with labels and values.
 * The "Count" label is displayed as an integer with lime color.
 * Duration values are formatted without seconds (e.g., "2 min", "1h 32m", "< 1 min").
 */
@Composable
fun SessionsStats(stats: Map<String, Long>, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)
) {
    stats.forEach { (label, value) ->
        Column(Modifier.weight(1f)) {
            Text(label, color = Sc.TextPrimary)
            Text(
                text = if (label == "Count") value.toString() else formatDuration(value),
                color = if (label == "Count") Sc.Lime else Sc.TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Formats milliseconds into a human-readable duration string without seconds.
 * - Values <= 0ms return "< 1 min"
 * - Under 1 minute returns "< 1 min"
 * - Under 1 hour returns "N min" (e.g., "2 min", "45 min")
 * - 1+ hours returns "Nh Nm" (e.g., "1h 32m")
 */
fun formatDuration(ms: Long): String {
    if (ms <= 0) return "< 1 min"
    val totalSec = ms / 1000
    val totalMin = totalSec / 60
    val hours = totalMin / 60
    val minutes = totalMin % 60
    return when {
        totalMin < 1 -> "< 1 min"
        hours < 1 -> "${minutes} min"
        else -> "${hours}h ${minutes}m"
    }
}

/**
 * Formats a time limit in minutes to a human-readable string.
 * - Under 60 minutes returns "N min"
 * - Exact hour returns "Nh"
 * - Partial hour returns "Nh Nm"
 */
fun formatLimit(min: Int): String = when {
    min < 60 -> "${min} min"
    min % 60 == 0 -> "${min / 60}h"
    else -> "${min / 60}h ${min % 60}m"
}