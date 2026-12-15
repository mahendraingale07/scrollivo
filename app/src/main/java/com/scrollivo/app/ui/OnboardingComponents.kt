package com.scrollivo.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Onboarding design-system constants. */
internal object OnboardingSpec {
    val Margin = 24.dp
    val InnerSpacing = 14.dp
    val CardRadius = 20.dp
    val ButtonHeight = 56.dp
    val ButtonRadius = 28.dp
    val HeadingTextSize = 30.sp
    val BodyTextSize = 15.sp
}

/** Header: logo mark + heading + optional supporting description. */
@Composable
fun OnboardingHeader(title: String, body: String? = null) {
    Column(Modifier.fillMaxWidth()) {
        LogoMark(40.dp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = Sc.TextPrimary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        body?.let { OnboardingSupportingText(it) }
    }
}

/** Primary CTA: #8FBF45 background on #000000 text. */
@Composable
fun OnboardingPrimaryButton(text: String, onClick: () -> Unit) = Button(
    onClick = onClick,
    modifier = Modifier.fillMaxWidth().height(OnboardingSpec.ButtonHeight),
    shape = RoundedCornerShape(OnboardingSpec.ButtonRadius),
    colors = ButtonDefaults.buttonColors(containerColor = Sc.Lime, contentColor = Sc.Black)
) { Text(text, fontWeight = FontWeight.Bold) }

/** Secondary text action. */
@Composable
fun OnboardingSecondaryTextButton(text: String, onClick: () -> Unit) = TextButton(onClick = onClick) { Text(text) }

/** Rounded info card matching the onboarding card spec. */
@Composable
fun OnboardingCard(content: @Composable ColumnScope.() -> Unit) = ScrollivoCard(
    modifier = Modifier.fillMaxWidth(),
    content = content
)

/** Section heading: 28–32sp, bold, primary text. */
@Composable
fun OnboardingSectionHeading(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.titleLarge,
    fontWeight = FontWeight.Bold,
    color = Sc.TextPrimary,
    modifier = Modifier.padding(bottom = 8.dp)
)

/** Supporting description: 15–16sp, secondary text. */
@Composable
fun OnboardingSupportingText(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodyMedium,
    color = Sc.TextSecondary,
    lineHeight = 22.sp
)

/** Small circular icon with a glyph, used beside onboarding card titles. */
@Composable
fun OnboardingCardIcon(glyph: String) = Box(
    modifier = Modifier
        .size(32.dp)
        .clip(CircleShape)
        .background(Sc.SurfaceHigh)
        .border(BorderStroke(1.dp, Sc.Outline), CircleShape),
    contentAlignment = Alignment.Center
) {
    Text(text = glyph, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
}

/** Live status indicator showing Enabled / Not enabled with a colored dot (single line). */
@Composable
fun StatusIndicator(label: String, enabled: Boolean) = Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
) {
    Text(
        text = label,
        color = Sc.TextPrimary,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.weight(1f)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(10.dp).clip(CircleShape).background(if (enabled) Sc.Lime else Sc.TextSecondary)
        )
        Text(
            text = if (enabled) "Enabled" else "Not enabled",
            color = if (enabled) Sc.Lime else Sc.TextSecondary,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1
        )
    }
}

/** Premium selection chip used for daily goal presets.
 *
 * Selected: #8FBF45 background on #000000 text.
 * Unselected: #1B1B1B background on #FFFFFF text with #262626 border.
 */
@Composable
fun SelectionChip(label: String, selected: Boolean, onClick: () -> Unit) = Box(
    modifier = Modifier
        .clip(RoundedCornerShape(20.dp))
        .background(if (selected) Sc.Lime else Color(0xFF1B1B1B))
        .border(BorderStroke(1.dp, Sc.Track), RoundedCornerShape(20.dp))
        .clickable(onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 10.dp),
    contentAlignment = Alignment.Center
) {
    Text(text = label, color = if (selected) Sc.Black else Sc.TextPrimary, fontWeight = FontWeight.Medium)
}

/** Small icon container for feature rows. */
@Composable
private fun FeatureIcon(icon: @Composable () -> Unit) = Box(
    modifier = Modifier
        .size(32.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(Sc.Lime.copy(alpha = 0.12f)),
    contentAlignment = Alignment.Center
) {
    icon()
}

/** A single feature row: icon, bold title, description underneath. */
@Composable
fun FeatureRow(
    icon: @Composable () -> Unit,
    title: String,
    description: String
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 10.dp),
    verticalAlignment = Alignment.Top
) {
    FeatureIcon(icon)
    Spacer(modifier = Modifier.width(12.dp))
    Column(Modifier.weight(1f)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Sc.TextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = Sc.TextSecondary,
            lineHeight = 20.sp
        )
    }
}

/** Supporting info section (Privacy / Good to know) with icon and text. */
@Composable
fun SupportingInfoSection(
    icon: @Composable () -> Unit,
    title: String,
    description: String
) = Row(
    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
    verticalAlignment = Alignment.Top
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Sc.Lime.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
    Spacer(modifier = Modifier.width(10.dp))
    Column(Modifier.weight(1f)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Sc.TextPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = Sc.TextSecondary,
            lineHeight = 18.sp
        )
    }
}

/** Divider used within the info card. */
@Composable
fun CardDivider() = Box(
    modifier = Modifier
        .fillMaxWidth()
        .height(1.dp)
        .background(Sc.Outline.copy(alpha = 0.4f))
        .padding(vertical = 4.dp)
)

/**
 * Reusable permission information card for onboarding screens.
 * Contains: status row, feature rows, and supporting info section.
 */
@Composable
fun PermissionInfoCard(
    permissionName: String,
    isEnabled: Boolean,
    featureHeading: String,
    features: List<FeatureItem>,
    supportingInfo: SupportingInfoItem? = null
) {
    val surfaceColor = Color(0xFF111411)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.dp, Sc.Outline.copy(alpha = 0.5f))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Permission status row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = permissionName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Sc.TextPrimary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isEnabled) Sc.Lime else Sc.TextSecondary.copy(alpha = 0.5f))
                    )
                    Text(
                        text = if (isEnabled) "Enabled" else "Not enabled",
                        color = if (isEnabled) Sc.Lime else Sc.TextSecondary,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            CardDivider()

            // Feature section heading
            Text(
                text = featureHeading,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Sc.TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )

            // Feature rows
            features.forEachIndexed { index, feature ->
                FeatureRow(
                    icon = feature.icon,
                    title = feature.title,
                    description = feature.description
                )
                if (index < features.lastIndex) {
                    CardDivider()
                }
            }

            supportingInfo?.let { info ->
                // Supporting info section (privacy / good to know)
                Spacer(modifier = Modifier.height(4.dp))
                CardDivider()
                SupportingInfoSection(
                    icon = info.icon,
                    title = info.title,
                    description = info.description
                )
            }
        }
    }
}

/** Data class for a feature row item. */
data class FeatureItem(
    val icon: @Composable () -> Unit,
    val title: String,
    val description: String
)

/** Data class for supporting info section. */
data class SupportingInfoItem(
    val icon: @Composable () -> Unit,
    val title: String,
    val description: String
)

/** Wraps children onto multiple lines instead of clipping them with horizontal scroll. */
@Composable
fun WrapRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val hSpacing = with(density) { horizontalSpacing.toPx().toInt() }
    val vSpacing = with(density) { verticalSpacing.toPx().toInt() }
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Int.MAX_VALUE
        val positions = mutableListOf<IntOffset>()
        var x = 0
        var y = 0
        var rowHeight = 0
        for (placeable in placeables) {
            if (x > 0 && x + placeable.width > maxWidth) {
                x = 0
                y += rowHeight + vSpacing
                rowHeight = 0
            }
            positions.add(IntOffset(x, y))
            x += placeable.width + hSpacing
            rowHeight = maxOf(rowHeight, placeable.height)
        }
        val totalWidth = if (constraints.hasBoundedWidth) constraints.maxWidth
            else (placeables.maxOfOrNull { it.width } ?: 0)
        layout(totalWidth, y + rowHeight) {
            for (i in placeables.indices) {
                placeables[i].placeRelative(positions[i].x, positions[i].y)
            }
        }
    }
}

/** Square icon container with a subtle border. */
@Composable
fun IconContainer(size: Dp = 56.dp, content: @Composable BoxScope.() -> Unit) = Box(
    modifier = Modifier
        .size(size)
        .clip(RoundedCornerShape(16.dp))
        .background(Sc.SurfaceHigh)
        .border(BorderStroke(1.dp, Sc.Outline), RoundedCornerShape(16.dp)),
    contentAlignment = Alignment.Center,
    content = content
)

/** Bottom action stack: primary CTA followed by optional secondary action. */
@Composable
fun OnboardingBottomActions(primary: @Composable () -> Unit, secondary: @Composable (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        primary()
        secondary?.invoke()
    }
}

/* ---------------- Illustrations (drawn with Compose primitives) ---------------- */

/** Premium phone illustration: abstract short-video feed with a floating counter badge. */
@Composable
fun PhoneIllustration() = Box(modifier = Modifier.size(300.dp, 510.dp)) {
    Canvas(modifier = Modifier.matchParentSize()) {
        val w = size.width
        val h = size.height
        val phoneW = w * 0.72f
        val phoneH = h * 0.84f
        val phoneX = (w - phoneW) / 2f
        val phoneY = (h - phoneH) / 2f
        val radius = phoneW * 0.18f
        // Phone body
        drawRoundRect(
            color = Sc.SurfaceHigh,
            topLeft = Offset(phoneX, phoneY),
            size = Size(phoneW, phoneH),
            cornerRadius = CornerRadius(radius, radius)
        )
        // Screen
        val screenInset = 7.dp.toPx()
        val screenW = phoneW - screenInset * 2
        val screenH = phoneH - screenInset - 16.dp.toPx()
        val screenX = (w - screenW) / 2f
        val screenY = phoneY + screenInset
        drawRoundRect(
            color = Sc.Black,
            topLeft = Offset(screenX, screenY),
            size = Size(screenW, screenH),
            cornerRadius = CornerRadius(screenW * 0.12f, screenW * 0.12f)
        )
        val feedW = screenW * 0.88f
        val feedH = screenH * 0.48f
        val feedX = screenX + (screenW - feedW) / 2f
        val feedY = screenY + screenH * 0.14f
        val offsetStep = 6.dp.toPx()
        // Abstract stacked video feed (three cards, offset like a scrollable list)
        for (i in 2 downTo 0) {
            val off = i * offsetStep
            drawRoundRect(
                color = Sc.Track,
                topLeft = Offset(feedX + off, feedY + off),
                size = Size(feedW, feedH),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
        }
        // Play marker on the front video card
        val playCx = feedX + feedW * 0.44f
        val playCy = feedY + feedH / 2f
        val pr = 9.dp.toPx()
        val path = Path().apply {
            moveTo(playCx - pr * 0.7f, playCy - pr)
            lineTo(playCx - pr * 0.7f, playCy + pr)
            lineTo(playCx + pr, playCy)
            close()
        }
        drawPath(path, Sc.Lime)
        // Scrolling indicator: a row of dots beneath the feed
        val indicatorY = feedY + feedH + 2 * offsetStep + 14.dp.toPx()
        val dotSpacing = 12.dp.toPx()
        val dotStartX = feedX + feedW * 0.5f - dotSpacing * 1.5f
        repeat(4) { i ->
            drawCircle(
                color = if (i == 1) Sc.Lime else Sc.TextSecondary.copy(alpha = 0.5f),
                center = Offset(dotStartX + i * dotSpacing, indicatorY),
                radius = 2.5.dp.toPx()
            )
        }
        // Home indicator pill at the bottom of the phone
        val homeW = 36.dp.toPx()
        drawRoundRect(
            color = Sc.TextSecondary.copy(alpha = 0.35f),
            topLeft = Offset((w - homeW) / 2f, phoneY + phoneH - 11.dp.toPx()),
            size = Size(homeW, 5.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
    }
    // Floating counter badge at the top-right of the phone.
    // phoneX = 21.dp, phoneW = 108.dp, phoneY = 23.dp for this 150x290dp box.
    Box(
        modifier = Modifier
            .offset(x = 265.dp, y = 50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Sc.Lime)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = "12",
            color = Sc.Black,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Simple shield with a check drawn as lines. */
@Composable
fun ShieldIllustration() = Box(Modifier.size(110.dp, 110.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.matchParentSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(color = Sc.Lime, center = Offset(cx, cy), radius = 38.dp.toPx())
        drawLine(
            color = Sc.Black,
            start = Offset(cx - 18.dp.toPx(), cy + 1.dp.toPx()),
            end = Offset(cx - 7.dp.toPx(), cy + 13.dp.toPx()),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Sc.Black,
            start = Offset(cx - 7.dp.toPx(), cy + 13.dp.toPx()),
            end = Offset(cx + 18.dp.toPx(), cy - 12.dp.toPx()),
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

/** Simple check badge. */
@Composable
fun CheckIllustration() = Box(Modifier.size(110.dp, 110.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.matchParentSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        drawCircle(color = Sc.Lime, center = Offset(cx, cy), radius = 42.dp.toPx())
        drawLine(
            color = Sc.Black,
            start = Offset(cx - 14.dp.toPx(), cy + 6.dp.toPx()),
            end = Offset(cx - 4.dp.toPx(), cy + 16.dp.toPx()),
            strokeWidth = 7.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Sc.Black,
            start = Offset(cx - 4.dp.toPx(), cy + 16.dp.toPx()),
            end = Offset(cx + 18.dp.toPx(), cy - 10.dp.toPx()),
            strokeWidth = 7.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

