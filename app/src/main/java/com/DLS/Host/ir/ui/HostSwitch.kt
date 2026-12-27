package com.DLS.Host.ir.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.DLS.Host.ir.data.OverlayScreen
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.tr

/** دو تب بالای داشبورد: میزبان PHP و میزبان پایتون. */
@Composable
fun HostTabs(pythonSelected: Boolean, onSelect: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(SurfaceElevated)
            .padding(4.dp)
    ) {
        listOf(false to "PHP Host", true to "Python Host").forEach { (python, label) ->
            val selected = python == pythonSelected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (selected) MintPrimary else SurfaceElevated)
                    .clickable { onSelect(python) }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (selected) OnMintPrimary else TextPrimary)
            }
        }
    }
}

@Composable
fun PythonHostPanel(installedVersion: String, onOpenOverlay: (OverlayScreen) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(cornerRadius = 18.dp) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Python", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    if (installedVersion.isBlank()) tr("پایتون هنوز نصب نشده است", "Python is not installed yet")
                    else tr("نسخه فعال: $installedVersion", "Active version: $installedVersion"),
                    color = TextSecondary
                )
                Button(onClick = { onOpenOverlay(OverlayScreen.Runtimes) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("نصب و مدیریت نسخه‌ها", "Install and manage versions"))
                }
            }
        }
        listOf(
            tr("ترمینال و نصب بسته (pip)", "Terminal and packages (pip)") to OverlayScreen.Terminal,
            tr("گزارش‌های سرور", "Server logs") to OverlayScreen.Logs,
            tr("آنلاین کردن روی اینترنت", "Go online (public)") to OverlayScreen.PublicTunnel
        ).forEach { (label, screen) ->
            OutlinedButton(onClick = { onOpenOverlay(screen) }, modifier = Modifier.fillMaxWidth()) {
                Text(label)
            }
        }
    }
}
