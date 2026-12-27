package com.example.ui

import kotlinx.coroutines.delay
import com.example.ui.theme.pressBounce
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.appBackdrop
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import com.example.ui.theme.JetBrainsMonoFontFamily
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.terminal.TerminalMode
import com.example.terminal.TermuxShell
import com.example.ui.theme.tr
import com.example.ui.theme.iosGlass
import androidx.compose.foundation.shape.RoundedCornerShape

/** دو ترمینال: شل واقعی (موتور Termux) و کنسول برنامه (python / php / pip / dls). */
@Composable
fun TerminalHost(
    state: ServerUiState,
    onRunCommand: (String) -> Unit,
    onGetHistory: () -> List<String>,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().appBackdrop(LocalAppPalette.current)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp).iosGlass(RoundedCornerShape(22.dp)),
                horizontalArrangement = Arrangement.Center
            ) {
                listOf(false to tr("شل", "Shell"), true to tr("دستورهای برنامه", "App commands")).forEach { (app, label) ->
                    TextButton(onClick = { TerminalMode.appConsole = app }) {
                        Text(label, color = if (TerminalMode.appConsole == app) Color(0xFF80DEEA) else Color.Gray)
                    }
                }
            }
        }
        if (TerminalMode.appConsole) {
            TerminalScreen(state, onRunCommand, onGetHistory, onBack, Modifier.weight(1f))
        } else {
            ShellScreen(onBack, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ShellScreen(onBack: () -> Unit, modifier: Modifier) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val terminal = remember { TermuxShell.createView(context) }
    DisposableEffect(terminal) { onDispose { TermuxShell.releaseView(terminal) } }
    val entrance = remember { Animatable(0f) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(TermuxShell.outputActivity) {
        if (TermuxShell.outputActivity > 0L) {
            busy = true
            delay(1500)
            busy = false
        }
    }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .imePadding()
                .graphicsLayer {
                    alpha = entrance.value
                    translationY = (1f - entrance.value) * 36f
                }
        ) {
            StatusPill(busy = busy)
            GlassTerminalFrame(modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                AndroidView(factory = { terminal }, modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp))
            }
            val rows = listOf(
                listOf<Pair<String, () -> Unit>>(
                    "ESC" to { TermuxShell.key(KeyEvent.KEYCODE_ESCAPE) },
                    "/" to { TermuxShell.type('/') },
                    "-" to { TermuxShell.type('-') },
                    "HOME" to { TermuxShell.key(KeyEvent.KEYCODE_MOVE_HOME) },
                    "↑" to { TermuxShell.key(KeyEvent.KEYCODE_DPAD_UP) },
                    "END" to { TermuxShell.key(KeyEvent.KEYCODE_MOVE_END) },
                    "PGUP" to { TermuxShell.key(KeyEvent.KEYCODE_PAGE_UP) }
                ),
                listOf<Pair<String, () -> Unit>>(
                    "TAB" to { TermuxShell.key(KeyEvent.KEYCODE_TAB) },
                    "CTRL" to { TermuxShell.ctrl = !TermuxShell.ctrl },
                    "ALT" to { TermuxShell.alt = !TermuxShell.alt },
                    "←" to { TermuxShell.key(KeyEvent.KEYCODE_DPAD_LEFT) },
                    "↓" to { TermuxShell.key(KeyEvent.KEYCODE_DPAD_DOWN) },
                    "→" to { TermuxShell.key(KeyEvent.KEYCODE_DPAD_RIGHT) },
                    "PGDN" to { TermuxShell.key(KeyEvent.KEYCODE_PAGE_DOWN) }
                ),
                listOf<Pair<String, () -> Unit>>(
                    "|" to { TermuxShell.type('|') },
                    "~" to { TermuxShell.type('~') },
                    "\$" to { TermuxShell.type('$') },
                    "&" to { TermuxShell.type('&') },
                    "*" to { TermuxShell.type('*') },
                    ";" to { TermuxShell.type(';') },
                    ":" to { TermuxShell.type(':') },
                    "'" to { TermuxShell.type('\'') },
                    "\"" to { TermuxShell.type('"') },
                    "\\" to { TermuxShell.type('\\') }
                )
            )
            rows.forEach { keys ->
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp).iosGlass(RoundedCornerShape(14.dp))) {
                    keys.forEach { (label, action) ->
                        val active = (label == "CTRL" && TermuxShell.ctrl) || (label == "ALT" && TermuxShell.alt)
                        Box(
                            modifier = Modifier.weight(1f).height(40.dp).pressBounce().clickable {
                                haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                action()
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, fontSize = 12.sp, maxLines = 1, color = if (active) Color(0xFF80DEEA) else Color.White)
                        }
                    }
                }
            }
        }
    }
}

/**
 * قاب شیشه‌ای ترمینال: حاشیه‌ی گرادیان چرخان، گوشه‌ی گرد و لایه‌ی سیاه داخلی.
 * خود ترمینال داخل همین قاب است و خوانایی‌اش دست‌نخورده می‌ماند.
 */
@Composable
private fun GlassTerminalFrame(modifier: Modifier, content: @Composable () -> Unit) {
    val palette = LocalAppPalette.current
    val transition = rememberInfiniteTransition(label = "term_frame")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "term_frame_angle"
    )
    val outer = RoundedCornerShape(22.dp)
    val inner = RoundedCornerShape(20.5.dp)
    Box(
        modifier = modifier
            .clip(outer)
            .drawBehind {
                rotate(angle, pivot = center) {
                    drawRect(
                        brush = Brush.sweepGradient(
                            listOf(
                                palette.mintPrimary,
                                palette.blueMetric,
                                palette.purpleTag,
                                palette.pinkAccent,
                                palette.mintPrimary
                            ),
                            center = center
                        ),
                        topLeft = Offset(-size.width, -size.height),
                        size = Size(size.width * 3f, size.height * 3f)
                    )
                }
            }
            .padding(1.5.dp)
            .clip(inner)
            .background(Color(0xFF05070F))
    ) {
        content()
    }
}

/** نشانگر وضعیت بالای ترمینال با نقطه‌ی ضربان‌دار. */
@Composable
private fun StatusPill(busy: Boolean) {
    val palette = LocalAppPalette.current
    val transition = rememberInfiniteTransition(label = "term_pulse")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "term_shimmer"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "term_pulse_alpha"
    )
    Row(
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .iosGlass(RoundedCornerShape(50)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .padding(start = 12.dp, end = 8.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(palette.mintPrimary.copy(alpha = pulse))
        )
        Text(
            text = if (busy) tr("در حال اجرا…", "Running…") else tr("ترموکس • آماده", "Termux • ready"),
            fontSize = 12.sp,
            color = Color.White,
            modifier = Modifier.padding(end = 10.dp, top = 6.dp, bottom = 6.dp)
        )
        if (busy) {
            Box(
                modifier = Modifier
                    .padding(end = 14.dp)
                    .width(72.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .drawBehind {
                        val w = size.width
                        val x = shimmer * (w + w * 0.6f) - w * 0.6f
                        drawRect(
                            brush = Brush.linearGradient(
                                listOf(Color.Transparent, palette.mintPrimary, palette.blueMetric, Color.Transparent),
                                start = Offset(x, 0f),
                                end = Offset(x + w * 0.6f, 0f)
                            )
                        )
                    }
            )
        }
    }
}
