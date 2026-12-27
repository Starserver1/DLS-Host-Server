package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.foundation.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ServerState
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.glassBorderBrush
import com.example.ui.theme.glassSheenBrush
import com.example.ui.theme.pressBounce
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BlueMetric
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MetricTrackBg
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.RedContainer
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SwitchThumbOff
import com.example.ui.theme.SwitchThumbOn
import com.example.ui.theme.SwitchTrackOff
import com.example.ui.theme.SwitchTrackOn
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.tr

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    containerColor: Color = SurfaceCard,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.2.dp, glassBorderBrush(LocalAppPalette.current))
    ) {
        Column(modifier = Modifier.background(glassSheenBrush(LocalAppPalette.current)), content = content)
    }
}

@Composable
fun ServerRackLogo(
    state: ServerState,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = when (state) {
            ServerState.RUNNING -> MintPrimary
            ServerState.STARTING -> AmberStatus
            ServerState.ERROR -> RedDanger
            ServerState.STOPPED -> TextMuted
        },
        label = "server_logo_dot"
    )
    Box(modifier = modifier.size(40.dp)) {
        Image(
            painter = painterResource(id = R.drawable.dls_host_logo),
            contentDescription = "DLS Host",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(11.dp))
                .border(1.dp, SurfaceBorder, RoundedCornerShape(11.dp))
        )
        Box(
            modifier = Modifier
                .size(11.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
                .clip(CircleShape)
                .background(SurfaceCard)
                .padding(1.8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.4.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@Composable
fun StatusPillChip(
    state: ServerState,
    modifier: Modifier = Modifier
) {
    val (bg, dot, text) = when (state) {
        ServerState.RUNNING -> Triple(MintContainer, MintPrimary, tr("فعال", "Running"))
        ServerState.STARTING -> Triple(AmberContainer, AmberStatus, tr("در حال راه‌اندازی", "Starting"))
        ServerState.ERROR -> Triple(RedContainer, RedDanger, tr("خطا", "Error"))
        ServerState.STOPPED -> Triple(SurfaceElevated, TextMuted, tr("متوقف", "Stopped"))
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, dot.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dot)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun CustomServerSwitch(
    checked: Boolean,
    isStarting: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val trackColor by animateColorAsState(
        targetValue = when {
            checked -> SwitchTrackOn
            isStarting -> AmberStatus.copy(alpha = 0.45f)
            else -> SwitchTrackOff
        },
        label = "switch_track"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) SwitchThumbOn else SwitchThumbOff,
        label = "switch_thumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 32.dp else 4.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "switch_offset"
    )

    // مرکز دکمه در مختصات ریشه؛ افکت انرژی از همین نقطه پخش یا جمع می‌شود
    var origin by remember { mutableStateOf(Offset.Zero) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    // Keep switch movement left-to-right consistent and crisp
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = modifier
                .size(width = 74.dp, height = 48.dp)
                .onGloballyPositioned { c ->
                    origin = c.positionInRoot() + Offset(c.size.width / 2f, c.size.height / 2f)
                }
                .pressBounce()
                .clip(RoundedCornerShape(999.dp))
                .clickable {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    EnergyPulse.fire(origin, starting = !checked)
                    onToggle()
                }
                .testTag("server_power_switch"),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(trackColor)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(thumbOffset.roundToPx(), 0) }
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(thumbColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = tr("روشن یا خاموش کردن سرور", "Toggle server"),
                        tint = if (checked) SwitchTrackOn else Color(0xFF4B5563),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ServiceGlyph(type: String, isActive: Boolean, modifier: Modifier = Modifier) {
    val color = if (isActive) MintPrimary else TextSecondary
    Box(
        modifier = modifier.size(38.dp),
        contentAlignment = Alignment.Center
    ) {
        when (type) {
            "nginx" -> {
                Canvas(modifier = Modifier.size(30.dp)) {
                    val w = size.width
                    val h = size.height
                    val hex = Path().apply {
                        moveTo(w * 0.5f, h * 0.06f)
                        lineTo(w * 0.90f, h * 0.28f)
                        lineTo(w * 0.90f, h * 0.72f)
                        lineTo(w * 0.5f, h * 0.94f)
                        lineTo(w * 0.10f, h * 0.72f)
                        lineTo(w * 0.10f, h * 0.28f)
                        close()
                    }
                    drawPath(hex, color = color, style = Stroke(width = w * 0.08f, join = StrokeJoin.Round))
                    val nPath = Path().apply {
                        moveTo(w * 0.34f, h * 0.66f)
                        lineTo(w * 0.34f, h * 0.34f)
                        lineTo(w * 0.66f, h * 0.66f)
                        lineTo(w * 0.66f, h * 0.34f)
                    }
                    drawPath(nPath, color = color, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            "php" -> {
                Text(
                    text = "php",
                    color = color,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp,
                    maxLines = 1
                )
            }
            "mariadb" -> {
                Canvas(modifier = Modifier.size(28.dp)) {
                    val w = size.width
                    val h = size.height
                    val s = Stroke(width = w * 0.08f)
                    drawOval(color = color, topLeft = Offset(w * 0.12f, h * 0.12f), size = Size(w * 0.76f, h * 0.26f), style = s)
                    drawLine(color = color, start = Offset(w * 0.12f, h * 0.25f), end = Offset(w * 0.12f, h * 0.75f), strokeWidth = w * 0.08f)
                    drawLine(color = color, start = Offset(w * 0.88f, h * 0.25f), end = Offset(w * 0.88f, h * 0.75f), strokeWidth = w * 0.08f)
                    drawArc(color = color, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.12f, h * 0.38f), size = Size(w * 0.76f, h * 0.26f), style = s)
                    drawArc(color = color, startAngle = 0f, sweepAngle = 180f, useCenter = false, topLeft = Offset(w * 0.12f, h * 0.62f), size = Size(w * 0.76f, h * 0.26f), style = s)
                }
            }
            else -> { // phpmyadmin sailboat
                Canvas(modifier = Modifier.size(28.dp)) {
                    val w = size.width
                    val h = size.height
                    val sail = Path().apply {
                        moveTo(w * 0.50f, h * 0.12f)
                        lineTo(w * 0.80f, h * 0.62f)
                        lineTo(w * 0.50f, h * 0.62f)
                        close()
                    }
                    val leftSail = Path().apply {
                        moveTo(w * 0.44f, h * 0.26f)
                        lineTo(w * 0.44f, h * 0.62f)
                        lineTo(w * 0.20f, h * 0.62f)
                        close()
                    }
                    val hull = Path().apply {
                        moveTo(w * 0.14f, h * 0.70f)
                        lineTo(w * 0.86f, h * 0.70f)
                        lineTo(w * 0.74f, h * 0.86f)
                        lineTo(w * 0.26f, h * 0.86f)
                        close()
                    }
                    drawPath(sail, color = color)
                    drawPath(leftSail, color = color.copy(alpha = 0.75f))
                    drawPath(hull, color = color)
                }
            }
        }
    }
}

@Composable
fun MetricMiniCard(
    label: String,
    value: String,
    progress: Float,
    accentColor: Color,
    trailingBadge: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    SectionCard(modifier = modifier, cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = value,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                trailingBadge?.invoke()
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MetricTrackBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor)
                )
            }
        }
    }
}

@Composable
fun ActionShortcutButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    accentTint: Color = TextPrimary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .pressBounce()
            .height(54.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(999.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, glassBorderBrush(LocalAppPalette.current))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentTint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format(java.util.Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}

fun formatUptime(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d:%02d", h, m, s)
}

fun toPersianDigits(input: String): String {
    val persian = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    val sb = StringBuilder(input.length)
    for (c in input) {
        if (c in '0'..'9') sb.append(persian[c - '0']) else sb.append(c)
    }
    return sb.toString()
}
