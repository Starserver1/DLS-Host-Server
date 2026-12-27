package com.DLS.Host.ir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.BlueMetric
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.LocalAppPalette
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.appBackdrop
import com.DLS.Host.ir.ui.theme.isPersian
import com.DLS.Host.ir.ui.theme.tr
import com.DLS.Host.ir.utils.DiagnosticCheck
import com.DLS.Host.ir.utils.DiagnosticStatus

@Composable
fun DiagnosticsScreen(
    state: ServerUiState,
    onRunDiagnostics: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val isFa = isPersian()
    val report = state.diagnosticsReport
    val shaCopiedMsg = tr("اثر انگشت SHA-256 کپی شد", "SHA-256 fingerprint copied")

    LaunchedEffect(Unit) {
        if (state.diagnosticsReport == null && !state.isRunningDiagnostics) {
            onRunDiagnostics()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .appBackdrop(palette)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("diag_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = tr("بازگشت", "Back"),
                    tint = TextPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.HealthAndSafety, contentDescription = null, tint = MintPrimary)
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("تست، عیب‌یابی و ضد کلون", "Diagnostics & Anti-Clone"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    tr("بررسی سخت‌افزار، اصالت برنامه و تست واقعی موتورها", "Hardware, integrity & real runtime smoke tests"),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            IconButton(
                onClick = onRunDiagnostics,
                enabled = !state.isRunningDiagnostics,
                modifier = Modifier.testTag("diag_rerun_button")
            ) {
                if (state.isRunningDiagnostics) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MintPrimary)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = tr("اجرای مجدد", "Re-run"), tint = MintPrimary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.CenterHorizontally),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (report == null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MintPrimary)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            tr("در حال اجرای تست‌های واقعی دستگاه...", "Running live device diagnostics..."),
                            color = TextSecondary
                        )
                    }
                }
                return@LazyColumn
            }

            // Anti-Clone & Integrity Hero Card
            item {
                val integrity = report.integrity
                val accent = if (integrity.isSafe) MintPrimary else RedDanger
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceCard)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (integrity.isSafe) Icons.Rounded.Security else Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = accent
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tr("سپر ضد کلون و اصالت برنامه", "Anti-Clone & App Integrity"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (integrity.isSafe) {
                                    tr("نسخه اصلی • محیط کلون/شبیه‌ساز غیرمجاز شناسایی نشد", "Verified package • No cloner sandbox detected")
                                } else {
                                    integrity.cloneReason ?: tr("هشدار اصالت برنامه", "Integrity warning")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = accent
                            )
                        }
                    }

                    DiagKvRow("Package", integrity.packageName)
                    DiagKvRow("Installer", integrity.installerPackage)
                    DiagKvRow("Debuggable", if (integrity.isDebuggable) "Yes (Dev/Preview)" else "No (Release)")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SurfaceElevated)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Signing Cert SHA-256", fontSize = 10.5.sp, color = TextSecondary)
                            Text(
                                text = integrity.signingCertSha256,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                color = MintPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("DLS Host SHA-256", integrity.signingCertSha256))
                                onNotify(shaCopiedMsg)
                            }
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy SHA-256", tint = MintPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Hardware Specs Card
            item {
                val s = report.specs
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = BlueMetric, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tr("مشخصات سخت‌افزار و سازگاری", "Device Specs & ABI"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    DiagKvRow(tr("دستگاه", "Model"), s.deviceModel)
                    DiagKvRow("Android / API", "${s.androidVersion} (API ${s.apiLevel})")
                    DiagKvRow("Primary ABI", s.primaryAbi)
                    DiagKvRow("Supported ABIs", s.supportedAbis.joinToString(", "))
                    DiagKvRow("CPU Cores", "${s.cpuCores}")
                    DiagKvRow("RAM (Free / Total)", "${s.availRamMb} MB / ${s.totalRamMb} MB")
                    DiagKvRow("Storage Free", "${s.availStorageMb} MB / ${s.totalStorageMb} MB")
                    DiagKvRow(tr("شبکه", "Network"), s.networkType)
                }
            }

            // Diagnostics Tests Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        tr("گزارش تست واقعی زیرسیستم‌ها", "Live Subsystem Test Results"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Button(
                        onClick = onRunDiagnostics,
                        enabled = !state.isRunningDiagnostics,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("تست مجدد", "Re-test"), fontSize = 12.sp)
                    }
                }
            }

            items(report.checks, key = { it.id }) { check ->
                DiagnosticCheckCard(check = check, isFa = isFa)
            }
        }
    }
}

@Composable
private fun DiagnosticCheckCard(check: DiagnosticCheck, isFa: Boolean) {
    val (color, icon) = when (check.status) {
        DiagnosticStatus.TESTED_OK -> MintPrimary to Icons.Rounded.CheckCircle
        DiagnosticStatus.INSTALLED -> BlueMetric to Icons.Rounded.CheckCircle
        DiagnosticStatus.PARTIAL -> AmberStatus to Icons.Rounded.Warning
        DiagnosticStatus.FAILED -> RedDanger to Icons.Rounded.ErrorOutline
        DiagnosticStatus.NOT_AVAILABLE -> TextSecondary to Icons.Rounded.ErrorOutline
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isFa) check.titleFa else check.titleEn,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (check.status == DiagnosticStatus.TESTED_OK) MintContainer else color.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
            ) {
                Text(
                    text = if (isFa) check.status.labelFa else check.status.labelEn,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Text(
            text = check.detail + if (check.durationMs > 0L) " (${check.durationMs} ms)" else "",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun DiagKvRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.5.sp,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
