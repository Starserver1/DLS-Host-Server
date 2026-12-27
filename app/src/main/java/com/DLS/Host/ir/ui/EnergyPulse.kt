package com.DLS.Host.ir.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.DLS.Host.ir.ui.theme.AppPalette
import com.DLS.Host.ir.ui.theme.LocalAppPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** یک موج انرژی: از نقطه‌ی origin (مختصات ریشه) و برای روشن (starting) یا خاموش شدن سرور. */
class EnergyEvent(val id: Long, val origin: Offset, val starting: Boolean)

object EnergyPulse {
    var event: EnergyEvent? by mutableStateOf(null)
        private set

    fun fire(origin: Offset, starting: Boolean) {
        event = EnergyEvent(System.nanoTime(), origin, starting)
    }
}

/**
 * لایه‌ی افکت روی کل اپ. روشن شدن: موج از دکمه به بیرون پخش می‌شود.
 * خاموش شدن: موج از لبه‌های صفحه به داخل دکمه جمع می‌شود.
 * وضعیت در مرحله‌ی رسم خوانده می‌شود و لمس‌ها را نمی‌گیرد.
 */
@Composable
fun EnergyPulseOverlay(modifier: Modifier = Modifier) {
    val id = EnergyPulse.event?.id
    val progress = remember { Animatable(1f) }
    LaunchedEffect(id) {
        val ev = EnergyPulse.event ?: return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(1f, tween(if (ev.starting) 1500 else 1100, easing = FastOutSlowInEasing))
    }
    val palette = LocalAppPalette.current
    Canvas(modifier = modifier.zIndex(100f).fillMaxSize()) {
        val p = progress.value
        val ev = EnergyPulse.event ?: return@Canvas
        if (p <= 0f || p >= 1f) return@Canvas
        drawEnergy(ev, p, palette)
    }
}

private fun DrawScope.drawEnergy(e: EnergyEvent, p: Float, palette: AppPalette) {
    // اگر مختصات دکمه هنوز اندازه‌گیری نشده، از مرکز صفحه شروع می‌کند
    val o = if (e.origin == Offset.Zero) Offset(size.width / 2f, size.height * 0.4f) else e.origin
    val maxR = hypot(size.width, size.height)
    val fade = sin(PI.toFloat() * p)
    val main = if (e.starting) palette.mintPrimary else palette.purpleTag
    val second = if (e.starting) palette.blueMetric else palette.pinkAccent

    // بازتاب نور روی کل صفحه
    drawRect(color = main.copy(alpha = 0.10f * fade))

    // امواج هم‌مرکز با تأخیر
    for (i in 0 until 4) {
        val local = (p - i * 0.11f).coerceIn(0f, 1f)
        if (local <= 0f) continue
        val r = if (e.starting) maxR * local else maxR * (1f - local)
        val a = (sin(PI.toFloat() * local) * 0.85f).coerceIn(0f, 1f)
        drawCircle(
            color = (if (i % 2 == 0) main else second).copy(alpha = a),
            radius = r.coerceAtLeast(1f),
            center = o,
            style = Stroke(width = (2.5f + 7f * (1f - local)).dp.toPx())
        )
    }

    // هسته‌ی درخشان روی دکمه
    val coreR = maxR * 0.22f * (0.35f + 0.65f * fade)
    drawCircle(
        brush = Brush.radialGradient(
            0f to main.copy(alpha = 0.7f * fade),
            1f to Color.Transparent,
            center = o,
            radius = coreR
        ),
        radius = coreR,
        center = o
    )

    // ذرات: روشن شدن به بیرون، خاموش شدن به داخل
    val alpha = (fade * 0.9f).coerceIn(0f, 1f)
    for (k in 0 until 72) {
        val ang = k * 5f * PI.toFloat() / 180f
        val speed = 0.55f + 0.45f * ((k * 13) % 17) / 16f
        val spread = 0.8f + 0.4f * ((k * 37) % 72) / 72f
        val local = (p * spread).coerceIn(0f, 1f)
        val dist = if (e.starting) maxR * speed * local else maxR * speed * (1f - local)
        val pos = o + Offset(cos(ang), sin(ang)) * dist
        drawCircle(
            color = (if (k % 3 == 0) second else main).copy(alpha = alpha),
            radius = (2.2f + 2.2f * fade).dp.toPx(),
            center = pos
        )
    }
}
