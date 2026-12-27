package com.DLS.Host.ir.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.DownloadModuleItem
import com.DLS.Host.ir.data.ModuleCategory
import com.DLS.Host.ir.data.PackageDownloadState
import com.DLS.Host.ir.data.RuntimeKind
import com.DLS.Host.ir.data.RuntimeState
import com.DLS.Host.ir.data.RuntimeStatus
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.ui.theme.AmberContainer
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.BlueContainer
import com.DLS.Host.ir.ui.theme.BlueMetric
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.MintSubtle
import com.DLS.Host.ir.ui.theme.NavBarSurface
import com.DLS.Host.ir.ui.theme.ObsidianBg
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedContainer
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceDivider
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.localizedDigits
import com.DLS.Host.ir.ui.theme.tr

private val RECOMMENDED_DEFAULT_IDS = setOf(
    "php-8.4",
    "py-3.12",
    "node-20",
    "phpmyadmin",
    "bootstrap-rtl",
    "jquery",
    "alpinejs",
    "axios"
)

private val LITE_DEFAULT_IDS = setOf(
    "bootstrap-rtl",
    "jquery",
    "alpinejs",
    "axios"
)

@Composable
fun InitialSetupScreen(
    state: ServerUiState,
    onStartSetup: (Set<String>) -> Unit,
    onCancelSetup: () -> Unit,
    onSkipSetup: () -> Unit,
    onEnterApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modules = state.modules
    val phpRuntimes = remember(state.runtimes) {
        state.runtimes.filter { it.spec.kind == RuntimeKind.PHP }
    }
    val pythonRuntimes = remember(state.runtimes) {
        state.runtimes.filter { it.spec.kind == RuntimeKind.PYTHON }
    }
    val nodeRuntimes = remember(state.runtimes) {
        state.runtimes.filter { it.spec.kind == RuntimeKind.NODEJS }
    }
    val engineRuntimes = remember(phpRuntimes, pythonRuntimes, nodeRuntimes) {
        phpRuntimes + pythonRuntimes + nodeRuntimes
    }

    var selectedIds by remember(modules.isEmpty(), engineRuntimes.isEmpty()) {
        val availableIds = modules.map { it.id }.toSet() + engineRuntimes.map { it.spec.id }.toSet()
        mutableStateOf(
            RECOMMENDED_DEFAULT_IDS.intersect(availableIds).ifEmpty { availableIds }
        )
    }

    val pendingSelectedModules = remember(modules, selectedIds) {
        modules.filter { it.id in selectedIds && it.state != PackageDownloadState.INSTALLED }
    }
    val pendingSelectedRuntimes = remember(engineRuntimes, selectedIds) {
        engineRuntimes.filter {
            it.spec.id in selectedIds &&
                it.status != RuntimeStatus.INSTALLED &&
                it.status != RuntimeStatus.TESTED_OK
        }
    }
    val pendingTotalCount = pendingSelectedModules.size + pendingSelectedRuntimes.size
    val failedSelectedIds = remember(modules, engineRuntimes, selectedIds) {
        modules.filter { it.id in selectedIds && it.state == PackageDownloadState.ERROR }.map { it.id }.toSet() +
            engineRuntimes.filter { it.spec.id in selectedIds && it.status == RuntimeStatus.ERROR }.map { it.spec.id }.toSet()
    }
    val estimatedTotalBytes = remember(pendingSelectedModules, pendingSelectedRuntimes) {
        pendingSelectedModules.sumOf { it.estimatedBytes } +
            pendingSelectedRuntimes.sumOf { it.spec.estimatedBytes }
    }

    val isRunning = state.isInitialSetupRunning
    val isFinished = state.initialSetupFinished

    val overallTarget = remember(state.initialSetupCompletedCount, state.initialSetupFailedCount, state.initialSetupTotalCount) {
        if (state.initialSetupTotalCount > 0) {
            ((state.initialSetupCompletedCount + state.initialSetupFailedCount).toFloat() / state.initialSetupTotalCount.toFloat())
                .coerceIn(0f, 1f)
        } else 0f
    }
    val animatedOverall by animateFloatAsState(targetValue = overallTarget, label = "setup_progress")

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(MintPrimary.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.5f, size.height * 0.08f)
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero header
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(MintSubtle)
                                .border(1.5.dp, MintPrimary.copy(alpha = 0.35f), RoundedCornerShape(24.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            ServerRackLogo(
                                state = if (isRunning) ServerState.STARTING else ServerState.RUNNING,
                                modifier = Modifier.size(64.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = tr("راه‌اندازی اولیه DLS Host", "DLS Host Initial Setup"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = tr(
                                "ماژول‌های پیش‌فرض وب و تمام نسخه‌های PHP، Python و Node.js را برای اجرای آفلاین پروژه‌ها دانلود کنید.",
                                "Download default web modules and all PHP, Python & Node.js runtime versions for offline projects."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }

                // Real Device Hardware & Space Compatibility Card
                item {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val specs = remember {
                        com.DLS.Host.ir.utils.DeviceDiagnostics.collectDeviceSpecs(context, context.filesDir)
                    }
                    SectionCard(cornerRadius = 16.dp) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = tr("سازگاری دستگاه", "Device Compatibility"),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "Android ${specs.androidVersion} (API ${specs.apiLevel}) • ${specs.primaryAbi} • ${specs.cpuCores} cores",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MintPrimary
                                )
                                Text(
                                    text = "RAM: ${specs.availRamMb}/${specs.totalRamMb} MB free • Disk: ${specs.availStorageMb} MB free • ${specs.networkType}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }

                // Live Overall Progress Card (during or after download)
                item {
                    AnimatedVisibility(
                        visible = isRunning || isFinished,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val accentColor = when {
                            isFinished && state.initialSetupFailedCount > 0 -> AmberStatus
                            isFinished -> MintPrimary
                            else -> MintPrimary
                        }
                        SectionCard(cornerRadius = 18.dp, containerColor = MintSubtle) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = when {
                                            isRunning -> "در حال دریافت ماژول‌ها..."
                                            state.initialSetupFailedCount == 0 -> "نصب اولیه با موفقیت انجام شد"
                                            else -> "نصب با ${toPersianDigits(state.initialSetupFailedCount.toString())} خطا به پایان رسید"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accentColor
                                    )
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(
                                            text = "${state.initialSetupCompletedCount}/${state.initialSetupTotalCount}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = TextPrimary
                                        )
                                    }
                                }

                                LinearProgressIndicator(
                                    progress = { if (isFinished && state.initialSetupFailedCount == 0) 1f else animatedOverall },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = accentColor,
                                    trackColor = SurfaceElevated
                                )

                                if (isRunning && state.initialSetupCurrentTitle.isNotBlank()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "در حال نصب: ${state.initialSetupCurrentTitle}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (state.initialSetupCurrentSpeedKbps > 0L) {
                                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                                Text(
                                                    text = "${state.initialSetupCurrentSpeedKbps} KB/s",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 11.sp,
                                                    color = AmberStatus
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Preset Selector Row + Estimated Size Summary
                item {
                    SectionCard(cornerRadius = 16.dp) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tr("بسته‌های پیشنهادی", "Recommended Presets"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = if (pendingTotalCount == 0) "Ready" else "~${formatBytes(estimatedTotalBytes)}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MintPrimary
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val allIds = modules.map { it.id }.toSet() + engineRuntimes.map { it.spec.id }.toSet()
                                val allEnginesIds = engineRuntimes.map { it.spec.id }.toSet()
                                FilterChip(
                                    selected = selectedIds == RECOMMENDED_DEFAULT_IDS.intersect(allIds),
                                    enabled = !isRunning,
                                    onClick = { selectedIds = RECOMMENDED_DEFAULT_IDS.intersect(allIds) },
                                    label = { Text(tr("پیش‌فرض کامل", "Full Default")) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MintContainer,
                                        selectedLabelColor = MintPrimary
                                    )
                                )
                                FilterChip(
                                    selected = selectedIds == LITE_DEFAULT_IDS.intersect(allIds),
                                    enabled = !isRunning,
                                    onClick = { selectedIds = LITE_DEFAULT_IDS.intersect(allIds) },
                                    label = { Text(tr("پک سبک وب", "Lite Web Pack")) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MintContainer,
                                        selectedLabelColor = MintPrimary
                                    )
                                )
                                FilterChip(
                                    selected = allEnginesIds.isNotEmpty() && selectedIds == allEnginesIds,
                                    enabled = !isRunning,
                                    onClick = { selectedIds = allEnginesIds },
                                    label = { Text(tr("همه PHP + Py + Node", "All PHP + Py + Node")) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BlueContainer,
                                        selectedLabelColor = BlueMetric
                                    )
                                )
                                FilterChip(
                                    selected = selectedIds.size == allIds.size && allIds.isNotEmpty(),
                                    enabled = !isRunning,
                                    onClick = { selectedIds = allIds },
                                    label = { Text(tr("همه (${localizedDigits(allIds.size.toString())})", "All (${allIds.size})")) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MintContainer,
                                        selectedLabelColor = MintPrimary
                                    )
                                )
                            }
                        }
                    }
                }

                // Web Modules & phpMyAdmin Checklist
                item {
                    Text(
                        text = tr("ماژول‌ها و کتابخانه‌های وب", "Web Modules & Libraries"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MintPrimary,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp)
                    )
                }
                items(modules, key = { "mod_${it.id}" }) { item ->
                    val isRecommended = item.id in RECOMMENDED_DEFAULT_IDS
                    val isChecked = item.state == PackageDownloadState.INSTALLED || item.id in selectedIds
                    SetupModuleRow(
                        item = item,
                        isRecommended = isRecommended,
                        checked = isChecked,
                        enabled = !isRunning && item.state != PackageDownloadState.INSTALLED,
                        onToggle = {
                            selectedIds = if (item.id in selectedIds) {
                                selectedIds - item.id
                            } else {
                                selectedIds + item.id
                            }
                        }
                    )
                }

                // All PHP Versions (7.4 -> 8.5)
                if (phpRuntimes.isNotEmpty()) {
                    item {
                        Text(
                            text = tr("تمام نسخه‌های واقعی PHP (7.4 تا 8.5)", "All Real PHP Versions (7.4 – 8.5)"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MintPrimary,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                        )
                    }
                    items(phpRuntimes, key = { "rt_${it.spec.id}" }) { rt ->
                        val isInstalled = rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK
                        SetupRuntimeRow(
                            rt = rt,
                            isRecommended = rt.spec.id in RECOMMENDED_DEFAULT_IDS,
                            checked = isInstalled || rt.spec.id in selectedIds,
                            enabled = !isRunning && !isInstalled,
                            onToggle = {
                                selectedIds = if (rt.spec.id in selectedIds) {
                                    selectedIds - rt.spec.id
                                } else {
                                    selectedIds + rt.spec.id
                                }
                            }
                        )
                    }
                }

                // All Python Versions (3.8 -> 3.13)
                if (pythonRuntimes.isNotEmpty()) {
                    item {
                        Text(
                            text = tr("تمام نسخه‌های واقعی Python (3.8 تا 3.13)", "All Real Python Versions (3.8 – 3.13)"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BlueMetric,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                        )
                    }
                    items(pythonRuntimes, key = { "rt_${it.spec.id}" }) { rt ->
                        val isInstalled = rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK
                        SetupRuntimeRow(
                            rt = rt,
                            isRecommended = rt.spec.id in RECOMMENDED_DEFAULT_IDS,
                            checked = isInstalled || rt.spec.id in selectedIds,
                            enabled = !isRunning && !isInstalled,
                            onToggle = {
                                selectedIds = if (rt.spec.id in selectedIds) {
                                    selectedIds - rt.spec.id
                                } else {
                                    selectedIds + rt.spec.id
                                }
                            }
                        )
                    }
                }

                // All Node.js Versions (14 -> 24)
                if (nodeRuntimes.isNotEmpty()) {
                    item {
                        Text(
                            text = tr("تمام نسخه‌های Node.js (14 تا 24)", "All Node.js Versions (14 – 24)"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = AmberStatus,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                        )
                    }
                    items(nodeRuntimes, key = { "rt_${it.spec.id}" }) { rt ->
                        val isInstalled = rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK
                        SetupRuntimeRow(
                            rt = rt,
                            isRecommended = rt.spec.id in RECOMMENDED_DEFAULT_IDS,
                            checked = isInstalled || rt.spec.id in selectedIds,
                            enabled = !isRunning && !isInstalled,
                            onToggle = {
                                selectedIds = if (rt.spec.id in selectedIds) {
                                    selectedIds - rt.spec.id
                                } else {
                                    selectedIds + rt.spec.id
                                }
                            }
                        )
                    }
                }

                // Honest compliance note
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AmberContainer.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Outlined.Info,
                                contentDescription = null,
                                tint = AmberStatus,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tr(
                                    "تمام نسخه‌های PHP (موتور واقعی Zend) و Python (CPython واقعی Pyodide) به صورت WebAssembly آفلاین و امن ذخیره می‌شوند و بعداً نیز از تب دانلودها قابل دانلود، سوییچ یا حذف هستند.",
                                    "All PHP (Zend) and Python (CPython Pyodide) versions run offline via safe WebAssembly and can also be downloaded, switched, or removed anytime from Downloads."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary.copy(alpha = 0.9f),
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(6.dp)) }
            }

            // Sticky bottom action bar
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = NavBarSurface
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = SurfaceDivider, thickness = 1.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when {
                            isRunning -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = onCancelSetup,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RedContainer,
                                            contentColor = RedDanger
                                        ),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(50.dp)
                                            .testTag("setup_cancel_button")
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("لغو دانلود", fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(
                                        onClick = onSkipSetup,
                                        modifier = Modifier
                                            .height(50.dp)
                                            .testTag("setup_skip_running_button")
                                    ) {
                                        Text("ورود به پنل", color = TextSecondary)
                                    }
                                }
                            }
                            isFinished -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = onEnterApp,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MintPrimary,
                                            contentColor = OnMintPrimary
                                        ),
                                        shape = RoundedCornerShape(999.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("setup_enter_app_button")
                                    ) {
                                        Text("ورود به داشبورد", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                                    }
                                    if (failedSelectedIds.isNotEmpty()) {
                                        Surface(
                                            modifier = Modifier
                                                .height(52.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { onStartSetup(failedSelectedIds) }
                                                .testTag("setup_retry_button"),
                                            shape = RoundedCornerShape(999.dp),
                                            color = SurfaceElevated,
                                            border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.45f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Outlined.Refresh, contentDescription = null, tint = AmberStatus, modifier = Modifier.size(18.dp))
                                                Text("تلاش مجدد", color = AmberStatus, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            else -> {
                                Button(
                                    onClick = {
                                        if (pendingTotalCount == 0) onEnterApp()
                                        else onStartSetup(selectedIds)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MintPrimary,
                                        contentColor = OnMintPrimary
                                    ),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("setup_start_button")
                                ) {
                                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(19.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val label = if (pendingTotalCount == 0) {
                                        tr("ادامه و ورود به داشبورد", "Continue to Dashboard")
                                    } else {
                                        tr(
                                            "شروع دانلود (${localizedDigits(pendingTotalCount.toString())} بسته • ${formatBytes(estimatedTotalBytes)})",
                                            "Start Download ($pendingTotalCount items • ${formatBytes(estimatedTotalBytes)})"
                                        )
                                    }
                                    Text(label, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }

                                TextButton(
                                    onClick = onSkipSetup,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("setup_skip_button")
                                ) {
                                    Text(tr("رد کردن و دانلود در زمان دیگر", "Skip & download later"), color = TextSecondary, fontSize = 13.sp)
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
private fun SetupModuleRow(
    item: DownloadModuleItem,
    isRecommended: Boolean,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val isDownloading = item.state == PackageDownloadState.DOWNLOADING
    val isExtracting = item.state == PackageDownloadState.EXTRACTING
    val isInstalled = item.state == PackageDownloadState.INSTALLED
    val isError = item.state == PackageDownloadState.ERROR

    val borderColor = when {
        isDownloading || isExtracting -> MintPrimary.copy(alpha = 0.6f)
        isInstalled -> MintPrimary.copy(alpha = 0.35f)
        isError -> RedDanger.copy(alpha = 0.5f)
        checked -> MintPrimary.copy(alpha = 0.25f)
        else -> SurfaceBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .testTag("setup_module_${item.id}"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isInstalled) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "نصب‌شده",
                            tint = MintPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { if (enabled) onToggle() },
                        enabled = enabled,
                        colors = CheckboxDefaults.colors(
                            checkedColor = MintPrimary,
                            checkmarkColor = OnMintPrimary,
                            uncheckedColor = TextMuted
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (item.category == ModuleCategory.DB_PHP) AmberContainer
                            else if (isInstalled) MintContainer
                            else BlueContainer.copy(alpha = 0.6f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.category == ModuleCategory.DB_PHP) Icons.Outlined.Storage else Icons.Outlined.Code,
                        contentDescription = null,
                        tint = if (item.category == ModuleCategory.DB_PHP) AmberStatus else MintPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isRecommended && !isInstalled) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MintContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "پیش‌فرض",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MintPrimary
                                )
                            }
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            text = "${item.version} • ${formatBytes(if (isInstalled) item.diskSizeBytes else item.estimatedBytes)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (isInstalled) MintPrimary else TextSecondary
                        )
                    }
                }

                if (isError) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = "خطا",
                        tint = RedDanger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 56.dp, end = 6.dp)
            )

            if (isDownloading || isExtracting) {
                val pct = if (item.totalBytes > 0L) {
                    (item.bytesDownloaded.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(
                    modifier = Modifier.padding(start = 56.dp, end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { if (isExtracting) 1f else pct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MintPrimary,
                        trackColor = SurfaceElevated
                    )
                    Text(
                        text = if (isExtracting) "در حال استخراج فایل‌ها..."
                        else "${formatBytes(item.bytesDownloaded)} / ${formatBytes(item.totalBytes)} (${item.speedKbps} KB/s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStatus
                    )
                }
            } else if (isError && !item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = RedDanger,
                    modifier = Modifier.padding(start = 56.dp, end = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SetupRuntimeRow(
    rt: RuntimeState,
    isRecommended: Boolean,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val isDownloading = rt.status == RuntimeStatus.DOWNLOADING
    val isVerifying = rt.status == RuntimeStatus.VERIFYING
    val isInstalled = rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK
    val isError = rt.status == RuntimeStatus.ERROR
    val isPhp = rt.spec.kind == RuntimeKind.PHP
    val isNode = rt.spec.kind == RuntimeKind.NODEJS
    val accent = when {
        isPhp -> MintPrimary
        isNode -> AmberStatus
        else -> BlueMetric
    }
    val accentBg = when {
        isPhp -> MintContainer
        isNode -> AmberContainer
        else -> BlueContainer
    }
    val badgeText = when {
        isPhp -> "PHP"
        isNode -> "JS"
        else -> "Py"
    }

    val borderColor = when {
        isDownloading || isVerifying -> MintPrimary.copy(alpha = 0.6f)
        isInstalled -> MintPrimary.copy(alpha = 0.35f)
        isError -> RedDanger.copy(alpha = 0.5f)
        checked -> accent.copy(alpha = 0.35f)
        else -> SurfaceBorder
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onToggle)
            .testTag("setup_runtime_${rt.spec.id}"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isInstalled) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = tr("نصب‌شده", "Installed"),
                            tint = MintPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                } else {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { if (enabled) onToggle() },
                        enabled = enabled,
                        colors = CheckboxDefaults.colors(
                            checkedColor = accent,
                            checkmarkColor = OnMintPrimary,
                            uncheckedColor = TextMuted
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = accent
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = rt.spec.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isRecommended && !isInstalled) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MintContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = tr("پیش‌فرض", "REC"),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MintPrimary
                                )
                            }
                        } else if (rt.spec.isLegacy && !isInstalled) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(AmberContainer)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = tr("قدیمی", "Legacy"),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberStatus
                                )
                            }
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val sizeBytes = if (isInstalled && rt.diskSizeBytes > 0L) rt.diskSizeBytes else rt.spec.estimatedBytes
                        Text(
                            text = "${rt.spec.engineLabel} • ${formatBytes(sizeBytes)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (isInstalled) MintPrimary else TextSecondary
                        )
                    }
                }

                if (isError) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = tr("خطا", "Error"),
                        tint = RedDanger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (isDownloading || isVerifying) {
                val pct = if (rt.totalBytes > 0L) {
                    (rt.bytesDownloaded.toFloat() / rt.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(
                    modifier = Modifier.padding(start = 56.dp, end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { if (isVerifying) 1f else pct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = accent,
                        trackColor = SurfaceElevated
                    )
                    Text(
                        text = if (isVerifying) tr("در حال بررسی...", "Verifying...")
                        else "${formatBytes(rt.bytesDownloaded)} / ${formatBytes(rt.totalBytes)} (${rt.speedKbps} KB/s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberStatus
                    )
                }
            } else if (isError && !rt.errorMessage.isNullOrBlank()) {
                Text(
                    text = rt.errorMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = RedDanger,
                    modifier = Modifier.padding(start = 56.dp, end = 6.dp)
                )
            }
        }
    }
}

