package com.DLS.Host.ir.ui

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
import com.DLS.Host.ir.terminal.TerminalMode
import com.DLS.Host.ir.terminal.TermuxShell
import com.DLS.Host.ir.ui.theme.tr
import com.DLS.Host.ir.ui.theme.iosGlass
import androidx.compose.foundation.shape.RoundedCornerShape

/** دو ترمینال: شل واقعی (موتور Termux) و کنسول برنامه (python / php / pip / dls). */
@Composable
fun TerminalHost(
    state: ServerUiState,
    onRunCommand: (String) -> Unit,
    onGetHistory: () -> List<String>,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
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
    val terminal = remember { TermuxShell.createView(context) }
    DisposableEffect(terminal) { onDispose { TermuxShell.releaseView(terminal) } }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier.imePadding()) {
            AndroidView(factory = { terminal }, modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp))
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
                )
            )
            rows.forEach { keys ->
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp).iosGlass(RoundedCornerShape(14.dp))) {
                    keys.forEach { (label, action) ->
                        val active = (label == "CTRL" && TermuxShell.ctrl) || (label == "ALT" && TermuxShell.alt)
                        Box(
                            modifier = Modifier.weight(1f).height(40.dp).clickable(onClick = action),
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
