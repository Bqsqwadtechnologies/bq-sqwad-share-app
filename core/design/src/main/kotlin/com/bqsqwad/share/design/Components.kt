package com.bqsqwad.share.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The Receive QR and Scan camera viewport share this dimension. */
val QR_SIZE: Dp = 260.dp

/** Deep navy canvas with two soft aurora glows. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.fillMaxSize().background(Bq.Bg).drawBehind {
            drawCircle(
                Brush.radialGradient(listOf(Bq.Blue.copy(alpha = if (Bq.isDark) 0.30f else 0.10f), Color.Transparent), center = Offset(size.width * 0.1f, size.height * 0.05f), radius = size.width * 0.95f),
                radius = size.width * 0.95f, center = Offset(size.width * 0.1f, size.height * 0.05f),
            )
            drawCircle(
                Brush.radialGradient(listOf(Bq.Cyan.copy(alpha = if (Bq.isDark) 0.16f else 0.08f), Color.Transparent), center = Offset(size.width * 0.95f, size.height * 0.45f), radius = size.width * 0.8f),
                radius = size.width * 0.8f, center = Offset(size.width * 0.95f, size.height * 0.45f),
            )
            drawCircle(
                Brush.radialGradient(listOf(Bq.Violet.copy(alpha = if (Bq.isDark) 0.14f else 0.06f), Color.Transparent), center = Offset(size.width * 0.2f, size.height * 0.95f), radius = size.width * 0.8f),
                radius = size.width * 0.8f, center = Offset(size.width * 0.2f, size.height * 0.95f),
            )
        },
        content = content,
    )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    corner: Dp = 22.dp,
    padding: Dp = 18.dp,
    brush: Brush? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    var m = (if (!Bq.isDark && brush == null) modifier.shadow(6.dp, shape, ambientColor = Color(0x220B2A6B), spotColor = Color(0x220B2A6B)) else modifier).clip(shape)
        .background(brush ?: SolidColor(Bq.Card))
        .border(BorderStroke(1.dp, Bq.Stroke), shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(padding), content = content)
}

@Composable
fun IconBubble(icon: ImageVector, brush: Brush = Bq.Primary, size: Dp = 44.dp, iconSize: Dp = 22.dp, corner: Dp = size * 0.32f) {
    Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(brush), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(iconSize))
    }
}

/** Primary action. Always used inside a [ButtonRow] or alone — never stacked. */
@Composable
fun GradientButton(
    text: String,
    modifier: Modifier = Modifier,
    brush: Brush = Bq.Primary,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(height / 2)
    Row(
        modifier.height(height).clip(shape).background(brush).alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    height: Dp = 52.dp,
    enabled: Boolean = true,
    tint: Color = Bq.Text,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(height / 2)
    Row(
        modifier.height(height).clip(shape).background(Bq.Card).border(1.dp, Bq.Stroke, shape).alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(7.dp)) }
        Text(text, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Buttons sit side by side. Give children Modifier.weight(1f). */
@Composable
fun ButtonRow(modifier: Modifier = Modifier, spacing: Dp = 10.dp, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing), verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
fun TopBar(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = if (onBack != null) 6.dp else 20.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Bq.Text) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = Bq.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = Bq.Text)
        trailing()
    }
}

/** Square tool tile for grids. */
@Composable
fun ToolTile(title: String, subtitle: String?, icon: ImageVector, brush: Brush, modifier: Modifier = Modifier, badge: String? = null, onClick: () -> Unit) {
    GlassCard(modifier, corner = 20.dp, padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.Top) {
            IconBubble(icon, brush, 42.dp, 21.dp)
            Spacer(Modifier.weight(1f))
            if (badge != null) Text(
                badge, style = MaterialTheme.typography.labelSmall, color = Bq.Ink,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Bq.Yellow).padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Kept for older screens. */
@Composable
fun ActionTile(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    ToolTile(title, subtitle, icon, Bq.Primary, modifier.heightIn(min = 112.dp), onClick = onClick)

@Composable
fun GradientHero(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    GlassCard(modifier.fillMaxWidth(), corner = 28.dp, padding = 20.dp, brush = Bq.Primary, content = content)

@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    brush: Brush = Bq.Primary,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    var m = modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
    if (onClick != null) m = m.clickable(onClick = onClick)
    Row(m.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { IconBubble(icon, brush, 40.dp, 20.dp); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Bq.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Bq.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            trailing != null -> trailing()
            onClick != null -> Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Bq.Faint)
        }
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Bq.Text)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Bq.Muted)
        }
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Bq.Blue, checkedThumbColor = Color.White, uncheckedTrackColor = Bq.Track, uncheckedBorderColor = Bq.Stroke, uncheckedThumbColor = Bq.Muted),
        )
    }
}

@Composable
fun Chip(text: String, selected: Boolean, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier.height(36.dp).clip(shape)
            .background(if (selected) Bq.Primary else SolidColor(Bq.Card))
            .border(1.dp, if (selected) Color.Transparent else Bq.Stroke, shape)
            .clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = if (selected) Color.White else Bq.Muted, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (selected) Color.White else Bq.Muted, maxLines = 1)
    }
}

@Composable
fun StatPill(value: String, label: String, modifier: Modifier = Modifier) {
    GlassCard(modifier, corner = 18.dp, padding = 12.dp) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = Bq.Text, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Bq.Muted, maxLines = 1)
    }
}

@Composable
fun LinearBar(progress: Float, modifier: Modifier = Modifier, brush: Brush = Bq.Primary, height: Dp = 8.dp) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(400), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(50)).background(Bq.Track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(p).clip(RoundedCornerShape(50)).background(brush))
    }
}

@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier, size: Dp = 56.dp, stroke: Dp = 6.dp, content: @Composable BoxScope.() -> Unit = {}) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), tween(400), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = Stroke(stroke.toPx(), cap = StrokeCap.Round)
            drawArc(Bq.Track, 0f, 360f, false, style = s)
            drawArc(Brush.sweepGradient(listOf(Bq.Blue, Bq.Cyan, Bq.Mint, Bq.Blue)), -90f, 360f * p, false, style = s)
        }
        content()
    }
}

@Composable
fun RadarPulse(modifier: Modifier = Modifier, animate: Boolean = true, color: Color = Bq.Cyan) {
    val transition = rememberInfiniteTransition(label = "radar")
    val progress by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "progress")
    Canvas(modifier.size(200.dp)) {
        val center = Offset(size.width / 2, size.height / 2)
        val maxRadius = size.minDimension / 2
        listOf(0f, 0.33f, 0.66f).forEach { offset ->
            val f = if (animate) (progress + offset) % 1f else 0.3f + offset
            drawCircle(color.copy(alpha = (1f - f).coerceIn(0f, 1f) * 0.30f), radius = maxRadius * f, center = center)
            drawCircle(color.copy(alpha = (1f - f).coerceIn(0f, 1f) * 0.5f), radius = maxRadius * f, center = center, style = Stroke(1.5.dp.toPx()))
        }
    }
}

/** Four corner brackets overlay the square camera viewport. */
@Composable
fun ScanFrame(modifier: Modifier = Modifier, color: Color = Bq.Cyan) {
    val transition = rememberInfiniteTransition(label = "scan")
    val line by transition.animateFloat(0.08f, 0.92f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "line")
    Canvas(modifier) {
        val length = 38.dp.toPx()
        val w = 5.dp.toPx()
        val pad = 12.dp.toPx()
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(color, Offset(x, y), Offset(x + dx * length, y), w, StrokeCap.Round)
            drawLine(color, Offset(x, y), Offset(x, y + dy * length), w, StrokeCap.Round)
        }
        corner(pad, pad, 1f, 1f)
        corner(size.width - pad, pad, -1f, 1f)
        corner(pad, size.height - pad, 1f, -1f)
        corner(size.width - pad, size.height - pad, -1f, -1f)
        val y = size.height * line
        drawLine(Brush.horizontalGradient(listOf(Color.Transparent, color, Color.Transparent)), Offset(pad * 2, y), Offset(size.width - pad * 2, y), 3.dp.toPx())
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String, modifier: Modifier = Modifier, action: (@Composable RowScope.() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(Bq.Card), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Bq.Cyan, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = Bq.Text)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodySmall, color = Bq.Muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(16.dp)); ButtonRow(content = action) }
    }
}

@Suppress("unused")
private val unusedWeight = FontWeight.Normal
