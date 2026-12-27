package com.DLS.Host.ir.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.RuntimeKind
import com.DLS.Host.ir.data.RuntimeState
import com.DLS.Host.ir.data.RuntimeStatus
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.AmberContainer
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.BlueContainer
import com.DLS.Host.ir.ui.theme.BlueMetric
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedContainer
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.isPersian
import com.DLS.Host.ir.ui.theme.tr
import java.util.Locale

@Composable
fun RuntimesScreen(
    state: ServerUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDownload: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit,
    onVerify: (String) -> Unit,
    onSetActive: (String, String) -> Unit, // (groupKey, version)
    onRunSandbox: (RuntimeKind, String, String) -> Unit,
    onClearSandbox: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedKind by remember { mutableStateOf(RuntimeKind.PHP) }
    var sandboxTarget by remember { mutableStateOf<RuntimeState?>(null) }
    val isFa = isPersian()

    val items = remember(state.runtimes, selectedKind) {
        state.runtimes.filter { it.spec.kind == selectedKind }
    }
    val grouped = remember(items) { items.groupBy { it.spec.groupKey } }

    val installedCount = state.runtimes.count {
        it.status == RuntimeStatus.INSTALLED || it.status == RuntimeStatus.TESTED_OK
    }
    val totalDiskBytes = state.runtimes.sumOf { it.diskSizeBytes }

    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("runtimes_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = tr("بازگشت", "Back"),
                    tint = TextPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("مدیریت و سوییچ نسخه‌ها", "Version Switcher & Runtimes"),
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tr(
                        "$installedCount نسخه نصب‌شده • ${fmtBytes(totalDiskBytes)}",
                        "$installedCount installed • ${fmtBytes(totalDiskBytes)}"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MintPrimary
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("runtimes_refresh_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = tr("بروزرسانی", "Refresh"), tint = TextSecondary)
            }
        }

        // Scrollable Category Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RuntimeKind.entries.forEach { kind ->
                val count = state.runtimes.count {
                    it.spec.kind == kind && (it.status == RuntimeStatus.INSTALLED || it.status == RuntimeStatus.TESTED_OK)
                }
                val selected = selectedKind == kind
                FilterChip(
                    selected = selected,
                    onClick = { selectedKind = kind },
                    modifier = Modifier.testTag("runtime_tab_${kind.name.lowercase(Locale.US)}"),
                    label = {
                        Text(
                            text = "${if (isFa) kind.labelFa else kind.labelEn} ($count)",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MintContainer,
                        selectedLabelColor = MintPrimary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Quick Switcher Pill Strips per Group (Oldest → Newest)
            grouped.forEach { (groupKey, groupItems) ->
                item(key = "switcher_$groupKey") {
                    VersionPillStrip(
                        groupTitle = groupDisplayTitle(groupKey, isFa),
                        activeVersion = activeVersionForGroup(state.config, groupKey),
                        items = groupItems,
                        onPillClick = { rt ->
                            when (rt.status) {
                                RuntimeStatus.NOT_INSTALLED, RuntimeStatus.ERROR -> onDownload(rt.spec.id)
                                RuntimeStatus.DOWNLOADING, RuntimeStatus.VERIFYING -> onCancel(rt.spec.id)
                                RuntimeStatus.INSTALLED, RuntimeStatus.TESTED_OK -> onSetActive(groupKey, rt.spec.version)
                            }
                        }
                    )
                }
            }

            // Explanation Card
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BlueContainer,
                    border = BorderStroke(1.dp, BlueMetric.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = BlueMetric, modifier = Modifier.size(20.dp))
                        Text(
                            text = tr(
                                "روی هر نسخه بزنید: اگر نصب نشده باشد آیکون دانلود دارد و دانلود را شروع می‌کند؛ در حال دانلود پیشرفت را نشان می‌دهد؛ پس از تکمیل دانلود بلافاصله می‌توانید سوییچ و استفاده کنید.",
                                "Tap any version pill: un-installed versions show a download icon and start downloading; active downloads show live progress; completed versions switch immediately."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Detailed Version Cards
            items(items, key = { it.spec.id }) { rt ->
                val activeVer = activeVersionForGroup(state.config, rt.spec.groupKey)
                val isActive = activeVer == rt.spec.version &&
                    (rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK)
                RuntimeCard(
                    rt = rt,
                    isActive = isActive,
                    isTesting = state.verifyingRuntimeId == rt.spec.id,
                    isFa = isFa,
                    onDownload = { onDownload(rt.spec.id) },
                    onCancel = { onCancel(rt.spec.id) },
                    onDelete = { onDelete(rt.spec.id) },
                    onVerify = { onVerify(rt.spec.id) },
                    onSetActive = { onSetActive(rt.spec.groupKey, rt.spec.version) },
                    onOpenSandbox = {
                        onClearSandbox()
                        sandboxTarget = rt
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    val target = sandboxTarget
    if (target != null) {
        RuntimeSandboxDialog(
            runtime = target,
            isRunning = state.isRunningRuntimeSandbox,
            output = state.runtimeSandboxOutput,
            isError = state.runtimeSandboxIsError,
            onDismiss = { sandboxTarget = null },
            onRun = { code -> onRunSandbox(target.spec.kind, target.spec.version, code) }
        )
    }
}

@Composable
private fun VersionPillStrip(
    groupTitle: String,
    activeVersion: String,
    items: List<RuntimeState>,
    onPillClick: (RuntimeState) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, SurfaceBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = groupTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = if (activeVersion.isNotBlank()) "v$activeVersion" else tr("انتخاب نشده", "Default"),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activeVersion.isNotBlank()) MintPrimary else TextMuted,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { rt ->
                        val isActive = activeVersion == rt.spec.version &&
                            (rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK)
                        val isDownloading = rt.status == RuntimeStatus.DOWNLOADING || rt.status == RuntimeStatus.VERIFYING
                        val isInstalled = rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK
                        val pct = if (rt.totalBytes > 0L) ((rt.bytesDownloaded * 100L) / rt.totalBytes).coerceIn(0L, 100L) else 0L

                        val bg = when {
                            isActive -> MintPrimary
                            isDownloading -> AmberContainer
                            isInstalled -> MintContainer
                            rt.status == RuntimeStatus.ERROR -> RedContainer
                            else -> SurfaceElevated
                        }
                        val fg = when {
                            isActive -> OnMintPrimary
                            isDownloading -> AmberStatus
                            isInstalled -> MintPrimary
                            rt.status == RuntimeStatus.ERROR -> RedDanger
                            else -> TextSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = bg,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isActive -> MintPrimary
                                    isDownloading -> AmberStatus.copy(alpha = 0.5f)
                                    isInstalled -> MintPrimary.copy(alpha = 0.4f)
                                    else -> SurfaceBorder
                                }
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onPillClick(rt) }
                                .testTag("version_pill_${rt.spec.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                when {
                                    isDownloading -> {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(13.dp),
                                            strokeWidth = 2.dp,
                                            color = fg
                                        )
                                        Text("${rt.spec.version} ($pct%)", color = fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFamily = JetBrainsMonoFontFamily)
                                    }
                                    isActive -> {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                                        Text(rt.spec.version, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                                    }
                                    isInstalled -> {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
                                        Text(rt.spec.version, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = JetBrainsMonoFontFamily)
                                    }
                                    else -> {
                                        Icon(Icons.Rounded.Download, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
                                        Text(rt.spec.version, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium, fontFamily = JetBrainsMonoFontFamily)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuntimeCard(
    rt: RuntimeState,
    isActive: Boolean,
    isTesting: Boolean,
    isFa: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onVerify: () -> Unit,
    onSetActive: () -> Unit,
    onOpenSandbox: () -> Unit
) {
    val badgeBg: Color
    val badgeFg: Color
    when {
        isActive -> { badgeBg = MintPrimary; badgeFg = OnMintPrimary }
        rt.status == RuntimeStatus.TESTED_OK -> { badgeBg = MintContainer; badgeFg = MintPrimary }
        rt.status == RuntimeStatus.INSTALLED -> { badgeBg = BlueContainer; badgeFg = BlueMetric }
        rt.status == RuntimeStatus.DOWNLOADING || rt.status == RuntimeStatus.VERIFYING -> { badgeBg = AmberContainer; badgeFg = AmberStatus }
        rt.status == RuntimeStatus.ERROR -> { badgeBg = RedContainer; badgeFg = RedDanger }
        else -> { badgeBg = SurfaceElevated; badgeFg = TextMuted }
    }

    val isExecutableRuntime = rt.spec.kind == RuntimeKind.PHP ||
        rt.spec.kind == RuntimeKind.PYTHON ||
        rt.spec.kind == RuntimeKind.NODEJS

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCard,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) MintPrimary else SurfaceBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("runtime_card_${rt.spec.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = rt.spec.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (rt.spec.isRecommended) {
                            Surface(shape = RoundedCornerShape(6.dp), color = MintContainer) {
                                Text(
                                    text = if (isFa) "پیشنهادی" else "REC",
                                    color = MintPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else if (rt.spec.isLegacy) {
                            Surface(shape = RoundedCornerShape(6.dp), color = SurfaceElevated) {
                                Text(
                                    text = if (isFa) "قدیمی" else "LEGACY",
                                    color = TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = rt.resolvedVersion.ifBlank { rt.spec.engineLabel },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isActive || rt.status == RuntimeStatus.TESTED_OK) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = badgeFg, modifier = Modifier.size(13.dp))
                        } else if (rt.status == RuntimeStatus.NOT_INSTALLED) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = badgeFg, modifier = Modifier.size(13.dp))
                        }
                        Text(
                            text = if (isActive) {
                                if (isFa) "فعال" else "ACTIVE"
                            } else {
                                if (isFa) rt.status.labelFa else rt.status.labelEn
                            },
                            color = badgeFg,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = if (isFa) rt.spec.descriptionFa else rt.spec.descriptionEn,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                lineHeight = 18.sp
            )

            if (rt.status == RuntimeStatus.DOWNLOADING || rt.status == RuntimeStatus.VERIFYING) {
                val frac = if (rt.totalBytes > 0L) (rt.bytesDownloaded.toFloat() / rt.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MintPrimary,
                        trackColor = SurfaceElevated
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = rt.currentFile.ifBlank { tr("در حال دریافت...", "Downloading...") },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${fmtBytes(rt.bytesDownloaded)} • ${rt.speedKbps} KB/s",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberStatus,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }

            if (rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = buildString {
                            append("${rt.installedFilesCount} files • ${fmtBytes(rt.diskSizeBytes)}")
                            if (rt.verifiedEngineVersion.isNotBlank()) append(" • ${rt.verifiedEngineVersion}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MintPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = tr("حجم تقریبی: ${fmtBytes(rt.spec.estimatedBytes)}", "Est. size: ${fmtBytes(rt.spec.estimatedBytes)}"),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            if (!rt.errorMessage.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(10.dp), color = RedContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(text = rt.errorMessage, color = RedDanger, fontSize = 11.5.sp, modifier = Modifier.padding(10.dp))
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (rt.status) {
                    RuntimeStatus.NOT_INSTALLED, RuntimeStatus.ERROR -> {
                        Button(
                            onClick = onDownload,
                            modifier = Modifier.testTag("runtime_download_${rt.spec.id}"),
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("دانلود", "Download"))
                        }
                    }
                    RuntimeStatus.DOWNLOADING, RuntimeStatus.VERIFYING -> {
                        OutlinedButton(onClick = onCancel, modifier = Modifier.testTag("runtime_cancel_${rt.spec.id}")) {
                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("لغو", "Cancel"))
                        }
                    }
                    RuntimeStatus.INSTALLED, RuntimeStatus.TESTED_OK -> {
                        if (!isActive) {
                            Button(
                                onClick = onSetActive,
                                modifier = Modifier.testTag("runtime_activate_${rt.spec.id}"),
                                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(tr("سوییچ به این نسخه", "Use Version"))
                            }
                        }
                        if (isExecutableRuntime) {
                            OutlinedButton(
                                onClick = onVerify,
                                enabled = !isTesting,
                                modifier = Modifier.testTag("runtime_verify_${rt.spec.id}")
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp, color = MintPrimary)
                                } else {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(5.dp))
                                Text(tr("تست", "Verify"))
                            }
                            OutlinedButton(onClick = onOpenSandbox, modifier = Modifier.testTag("runtime_run_${rt.spec.id}")) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(tr("اجرای کد", "Run"))
                            }
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.testTag("runtime_delete_${rt.spec.id}")) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = tr("حذف", "Delete"), tint = RedDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuntimeSandboxDialog(
    runtime: RuntimeState,
    isRunning: Boolean,
    output: String,
    isError: Boolean,
    onDismiss: () -> Unit,
    onRun: (String) -> Unit
) {
    val defaultCode = remember(runtime.spec.id) {
        when (runtime.spec.kind) {
            RuntimeKind.PHP -> """<?php
echo "Zend PHP " . PHP_VERSION . "\n";
echo "SAPI: " . PHP_SAPI . "\n";
echo "Extensions: " . implode(", ", array_slice(get_loaded_extensions(), 0, 12)) . "\n";
class Greeter {
    public function hello(string ${'$'}name): string {
        return "Hello, ${'$'}name from REAL PHP!";
    }
}
echo (new Greeter())->hello("DLS Host");
?>"""
            RuntimeKind.NODEJS -> """const path = require('path');
const os = require('os');
console.log("Node.js:", process.version, "| platform:", os.platform());
console.log("Project path:", path.join('/www', 'app.js'));
const nums = [1, 2, 3, 4, 5].map(n => n * n);
console.log("Squares:", JSON.stringify(nums));"""
            else -> """import sys, math, json
print("CPython:", sys.version.split()[0])
data = {"engine": "real-cpython", "sqrt_144": math.sqrt(144)}
print(json.dumps(data, indent=2))
print("Squares:", [x*x for x in range(1, 6)])"""
        }
    }
    var code by remember(runtime.spec.id) { mutableStateOf(defaultCode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceSolid,
        title = {
            Text(
                text = tr("تست واقعی ${runtime.spec.displayName}", "Run on ${runtime.spec.displayName}"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .testTag("runtime_sandbox_input"),
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp
                        ),
                        label = {
                            Text(
                                when (runtime.spec.kind) {
                                    RuntimeKind.PHP -> "PHP Code"
                                    RuntimeKind.NODEJS -> "Node.js (JS) Code"
                                    else -> "Python Code"
                                }
                            )
                        }
                    )
                    if (output.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0A0F0D),
                            border = BorderStroke(1.dp, if (isError) RedDanger else MintPrimary.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = output,
                                color = if (isError) Color(0xFFFF8A80) else Color(0xFF8BE9B5),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onRun(code) },
                enabled = !isRunning && code.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                modifier = Modifier.testTag("runtime_sandbox_run_btn")
            ) {
                if (isRunning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = OnMintPrimary)
                    Spacer(Modifier.width(6.dp))
                }
                Text(tr("اجرا", "Run"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("بستن", "Close"))
            }
        }
    )
}

private fun activeVersionForGroup(cfg: ServerConfig, groupKey: String): String = when (groupKey) {
    "php" -> cfg.activePhpRuntimeVersion
    "python" -> cfg.activePythonRuntimeVersion
    "node" -> cfg.activeNodeRuntimeVersion
    "phpmyadmin" -> cfg.activePhpMyAdminVersion
    "bootstrap" -> cfg.activeBootstrapVersion
    "jquery" -> cfg.activeJqueryVersion
    "vue" -> cfg.activeVueVersion
    else -> ""
}

private fun groupDisplayTitle(groupKey: String, isFa: Boolean): String = when (groupKey) {
    "php" -> if (isFa) "نسخه‌های PHP (قدیمی تا جدید)" else "PHP Versions (Oldest → Latest)"
    "python" -> if (isFa) "نسخه‌های Python (قدیمی تا جدید)" else "Python Versions (Oldest → Latest)"
    "node" -> if (isFa) "نسخه‌های Node.js (قدیمی تا جدید)" else "Node.js Versions (Oldest → Latest)"
    "phpmyadmin" -> if (isFa) "نسخه‌های phpMyAdmin (رسمی)" else "phpMyAdmin Versions (Official)"
    "bootstrap" -> if (isFa) "نسخه‌های Bootstrap" else "Bootstrap Versions"
    "jquery" -> if (isFa) "نسخه‌های jQuery" else "jQuery Versions"
    "vue" -> if (isFa) "نسخه‌های Vue.js" else "Vue.js Versions"
    else -> groupKey.uppercase(Locale.US)
}

private fun fmtBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 B"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
