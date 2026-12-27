package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ServerState
import com.example.data.TunnelStatus
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.iosGlass
import com.example.ui.theme.tr
import androidx.compose.animation.core.Spring

/**
 * کپسول وضعیت شبیه Dynamic Island: وضعیت سرور و پورت.
 * با لمس بزرگ می‌شود و لینک محلی و وضعیت لینک عمومی را نشان می‌دهد.
 * آمار رم/دما عمداً اینجا نیست؛ فقط داخل ویجت نمایش داده می‌شود.
 */
@Composable
fun StatusCapsule(state: ServerUiState, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    val isRunning = state.serverState == ServerState.RUNNING
    var expanded by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (expanded) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "capsule_scale"
    )
    val transition = rememberInfiniteTransition(label = "capsule_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "capsule_pulse_alpha"
    )
    val tunnelOn = state.tunnelState.status == TunnelStatus.CONNECTED

    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .iosGlass(RoundedCornerShape(26.dp))
            .clickable { expanded = !expanded }
            .animateContentSize(animationSpec = spring(dampingRatio = 0.6f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (isRunning) palette.mintPrimary.copy(alpha = pulse)
                        else Color(0xFF9AA8A2)
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = (if (isRunning) tr("روشن", "Running") else tr("خاموش", "Stopped")) + " • :${state.config.port}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "http://localhost:${state.config.port}",
                    fontSize = 11.sp,
                    color = palette.textSecondary
                )
                Text(
                    text = if (tunnelOn) tr("لینک عمومی فعال است", "Public link active")
                    else tr("لینک عمومی غیرفعال", "Public link off"),
                    fontSize = 11.sp,
                    color = if (tunnelOn) palette.mintPrimary else palette.textMuted
                )
            }
        }
    }
}

/**
 * عنوان کوچک شیشه‌ای که وقتی صفحه پایین کشیده شود ظاهر می‌شود (مثل تنظیمات آیفون).
 * progress بین ۰ (بالای صفحه) و ۱ (کاملاً پایین کشیده).
 */
@Composable
fun CollapsingTitleBar(title: String, progress: Float, modifier: Modifier = Modifier) {
    val p = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = p
                translationY = (1f - p) * -24f
            }
            .padding(top = 8.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            modifier = Modifier
                .iosGlass(RoundedCornerShape(50))
                .padding(horizontal = 18.dp, vertical = 8.dp)
        )
    }
}
