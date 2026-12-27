package com.DLS.Host.ir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.DLS.Host.ir.ui.theme.LocalBottomBarPadding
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
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.SurfaceInput
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.isPersian
import com.DLS.Host.ir.ui.theme.localizedDigits
import com.DLS.Host.ir.ui.theme.localizedLabel
import com.DLS.Host.ir.ui.theme.tr

@Composable
fun DownloadsScreen(
    state: ServerUiState,
    onDownloadModule: (DownloadModuleItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteModule: (DownloadModuleItem) -> Unit,
    onDownloadGitHubOrUrl: (String) -> Unit,
    onInstallNpm: (String) -> Unit,
    onInstallPip: (String) -> Unit,
    onRunInTerminal: (String) -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenRuntimes: () -> Unit = {},
    onDownloadRuntime: (String) -> Unit = {},
    onCancelRuntime: (String) -> Unit = {},
    onDeleteRuntime: (String) -> Unit = {},
    onSetActiveRuntime: (String, String) -> Unit = { _, _ -> },
    onOpenInFiles: (String) -> Unit,
    onRefresh: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isFa = isPersian()
    var selectedCategory by remember { mutableStateOf(ModuleCategory.ALL) }
    var installMode by remember { mutableStateOf("github") } // "github", "npm", "pip"
    var githubInput by remember { mutableStateOf("") }

    val allItems = remember(state.modules, state.customDownloads, state.activeCustomDownload) {
        val active = state.activeCustomDownload
        val customs = if (active != null && state.customDownloads.none { it.id == active.id }) {
            listOf(active) + state.customDownloads
        } else {
            state.customDownloads.map { existing -> if (active?.id == existing.id) active else existing }
        }
        state.modules + customs
    }

    val engineRuntimes = remember(state.runtimes) {
        state.runtimes.filter {
            it.spec.kind == RuntimeKind.PHP ||
                it.spec.kind == RuntimeKind.PYTHON ||
                it.spec.kind == RuntimeKind.NODEJS
        }
    }

    val filtered = remember(allItems, selectedCategory) {
        when (selectedCategory) {
            ModuleCategory.ALL -> allItems
            ModuleCategory.INSTALLED -> allItems.filter { it.state == PackageDownloadState.INSTALLED }
            else -> allItems.filter { it.category == selectedCategory }
        }
    }

    val filteredRuntimes = remember(engineRuntimes, selectedCategory) {
        when (selectedCategory) {
            ModuleCategory.ALL -> engineRuntimes
            ModuleCategory.INSTALLED -> engineRuntimes.filter {
                it.status == RuntimeStatus.INSTALLED || it.status == RuntimeStatus.TESTED_OK
            }
            ModuleCategory.DB_PHP -> engineRuntimes.filter { it.spec.kind == RuntimeKind.PHP }
            ModuleCategory.PYTHON -> engineRuntimes.filter { it.spec.kind == RuntimeKind.PYTHON }
            ModuleCategory.WEB_JS -> engineRuntimes.filter { it.spec.kind == RuntimeKind.NODEJS }
            else -> emptyList()
        }
    }
    val filteredPhpRuntimes = remember(filteredRuntimes) {
        filteredRuntimes.filter { it.spec.kind == RuntimeKind.PHP }
    }
    val filteredPythonRuntimes = remember(filteredRuntimes) {
        filteredRuntimes.filter { it.spec.kind == RuntimeKind.PYTHON }
    }
    val filteredNodeRuntimes = remember(filteredRuntimes) {
        filteredRuntimes.filter { it.spec.kind == RuntimeKind.NODEJS }
    }

    val installedModulesCount = allItems.count { it.state == PackageDownloadState.INSTALLED }
    val installedRuntimesCount = engineRuntimes.count {
        it.status == RuntimeStatus.INSTALLED || it.status == RuntimeStatus.TESTED_OK
    }
    val installedCount = installedModulesCount + installedRuntimesCount
    val installedSize = allItems.filter { it.state == PackageDownloadState.INSTALLED }.sumOf { it.diskSizeBytes } +
        engineRuntimes.filter {
            it.status == RuntimeStatus.INSTALLED || it.status == RuntimeStatus.TESTED_OK
        }.sumOf { it.diskSizeBytes }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + LocalBottomBarPadding.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("کتابخانه‌ها، گیت‌هاب و دانلودها", "Libraries, GitHub & Downloads"), style = MaterialTheme.typography.headlineSmall, fontSize = 18.5.sp)
                    Text(
                        text = tr(
                            "${localizedDigits(installedCount.toString())} بسته نصب‌شده • ${formatBytes(installedSize)}",
                            "$installedCount installed • ${formatBytes(installedSize)}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MintPrimary
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenTerminal, modifier = Modifier.testTag("downloads_open_terminal_button")) {
                        Icon(Icons.Rounded.Terminal, contentDescription = tr("ترمینال کامل", "Full Terminal"), tint = MintPrimary)
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = tr("بروزرسانی لیست", "Refresh"), tint = MintPrimary)
                    }
                }
            }
        }

        // Real PHP & Python WASM Runtimes Banner
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BlueContainer,
                border = BorderStroke(1.dp, BlueMetric.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenRuntimes)
                    .testTag("downloads_open_runtimes_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Outlined.Storage, contentDescription = null, tint = BlueMetric, modifier = Modifier.size(24.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("مدیریت نسخه‌های واقعی و کتابخانه‌ها", "Real Runtimes & Version Switcher"),
                            style = MaterialTheme.typography.titleSmall,
                            color = BlueMetric,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tr(
                                "PHP 7.4–8.5 • Python 3.8–3.13 • Node.js 14–24 • phpMyAdmin • Bootstrap/jQuery/Vue",
                                "PHP 7.4–8.5 • Python 3.8–3.13 • Node.js 14–24 • phpMyAdmin • Bootstrap/jQuery/Vue"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = tr("مدیریت", "Manage"),
                        color = MintPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Unified GitHub / npm / pip Installer Card
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Link, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("نصب کتابخانه و مخزن (گیت‌هاب • npm • pip)", "Install Library or Repo (GitHub • npm • pip)"), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }

                    // Mode Switcher Chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "github" to tr("گیت‌هاب / لینک", "GitHub / URL"),
                            "npm" to "npm (JS/CSS)",
                            "pip" to "pip (Python)"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = installMode == key,
                                onClick = { installMode = key; githubInput = "" },
                                label = { Text(label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MintContainer,
                                    selectedLabelColor = MintPrimary
                                )
                            )
                        }
                    }

                    val placeholderText = when (installMode) {
                        "npm" -> "lodash  یا  dayjs  یا  marked"
                        "pip" -> "colorama  یا  tabulate  یا  six"
                        else -> "owner/repo  یا  https://.../file.zip"
                    }
                    val samples = when (installMode) {
                        "npm" -> listOf("lodash", "dayjs", "marked", "sweetalert2")
                        "pip" -> listOf("colorama", "tabulate", "humanize", "six")
                        else -> listOf("picocss/pico", "h5bp/html5-boilerplate")
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = githubInput,
                            onValueChange = { githubInput = it },
                            placeholder = { Text(placeholderText, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("github_url_input")
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        samples.forEach { sample ->
                            Surface(
                                modifier = Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { githubInput = sample },
                                shape = RoundedCornerShape(999.dp),
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, SurfaceBorder)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        Text(sample, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = BlueMetric)
                                    }
                                }
                            }
                        }
                    }

                    val activeCustom = state.activeCustomDownload
                    val isBusy = activeCustom?.state == PackageDownloadState.DOWNLOADING ||
                        activeCustom?.state == PackageDownloadState.EXTRACTING

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                val trimmed = githubInput.trim()
                                if (trimmed.isEmpty()) {
                                    onShowToast(if (isFa) "نام پکیج یا مخزن را وارد کنید" else "Enter a package or repo name")
                                } else {
                                    when (installMode) {
                                        "npm" -> onInstallNpm(trimmed)
                                        "pip" -> onInstallPip(trimmed)
                                        else -> onDownloadGitHubOrUrl(trimmed)
                                    }
                                    githubInput = ""
                                }
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("github_download_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (isBusy) tr("در حال نصب...", "Installing...") else tr("دانلود و نصب", "Install"),
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val trimmed = githubInput.trim()
                                    val cmd = when (installMode) {
                                        "npm" -> if (trimmed.isEmpty()) "npm list" else "npm install $trimmed"
                                        "pip" -> if (trimmed.isEmpty()) "pip list" else "pip install $trimmed"
                                        else -> if (trimmed.isEmpty()) "pkg list" else "git clone $trimmed"
                                    }
                                    onRunInTerminal(cmd)
                                    githubInput = ""
                                }
                                .testTag("install_via_terminal_button"),
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Terminal, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(17.dp))
                                Text(tr("در ترمینال", "Terminal"), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Category Filters
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModuleCategory.entries.forEach { cat ->
                    val selected = cat == selectedCategory
                    FilterChip(
                        selected = selected,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.localizedLabel()) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MintContainer,
                            selectedLabelColor = MintPrimary
                        )
                    )
                }
            }
        }

        if (filtered.isEmpty() && filteredRuntimes.isEmpty()) {
            item {
                SectionCard(cornerRadius = 16.dp) {
                    Text(
                        text = tr("موردی در این دسته‌بندی یافت نشد.", "No items in this category."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            if (filtered.isNotEmpty()) {
                items(filtered, key = { it.id }) { item ->
                    ModuleCard(
                        item = item,
                        onDownload = { onDownloadModule(item) },
                        onCancel = { onCancelDownload(item.id) },
                        onDelete = { onDeleteModule(item) },
                        onCopySnippet = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("html_snippet", item.htmlSnippet))
                            onShowToast("تگ HTML کپی شد")
                        },
                        onOpenInFiles = { onOpenInFiles(item.installRelativePath) }
                    )
                }
            }

            if (filteredPhpRuntimes.isNotEmpty()) {
                item {
                    Text(
                        text = tr("تمام نسخه‌های واقعی PHP (7.4 تا 8.5)", "All Real PHP Versions (7.4 – 8.5)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MintPrimary,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)
                    )
                }
                items(filteredPhpRuntimes, key = { "rt_${it.spec.id}" }) { rt ->
                    val isActive = state.config.activePhpRuntimeVersion == rt.spec.version
                    RuntimeDownloadCard(
                        rt = rt,
                        isActive = isActive,
                        onDownload = { onDownloadRuntime(rt.spec.id) },
                        onCancel = { onCancelRuntime(rt.spec.id) },
                        onUse = { onSetActiveRuntime(rt.spec.groupKey, rt.spec.version) },
                        onDelete = { onDeleteRuntime(rt.spec.id) }
                    )
                }
            }

            if (filteredPythonRuntimes.isNotEmpty()) {
                item {
                    Text(
                        text = tr("تمام نسخه‌های واقعی Python (3.8 تا 3.13)", "All Real Python Versions (3.8 – 3.13)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = BlueMetric,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)
                    )
                }
                items(filteredPythonRuntimes, key = { "rt_${it.spec.id}" }) { rt ->
                    val isActive = state.config.activePythonRuntimeVersion == rt.spec.version
                    RuntimeDownloadCard(
                        rt = rt,
                        isActive = isActive,
                        onDownload = { onDownloadRuntime(rt.spec.id) },
                        onCancel = { onCancelRuntime(rt.spec.id) },
                        onUse = { onSetActiveRuntime(rt.spec.groupKey, rt.spec.version) },
                        onDelete = { onDeleteRuntime(rt.spec.id) }
                    )
                }
            }

            if (filteredNodeRuntimes.isNotEmpty()) {
                item {
                    Text(
                        text = tr("تمام نسخه‌های Node.js (14 تا 24)", "All Node.js Versions (14 – 24)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = AmberStatus,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp)
                    )
                }
                items(filteredNodeRuntimes, key = { "rt_${it.spec.id}" }) { rt ->
                    val isActive = state.config.activeNodeRuntimeVersion == rt.spec.version
                    RuntimeDownloadCard(
                        rt = rt,
                        isActive = isActive,
                        onDownload = { onDownloadRuntime(rt.spec.id) },
                        onCancel = { onCancelRuntime(rt.spec.id) },
                        onUse = { onSetActiveRuntime(rt.spec.groupKey, rt.spec.version) },
                        onDelete = { onDeleteRuntime(rt.spec.id) }
                    )
                }
            }
        }

        // Compliance / Technical Info Footer
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AmberContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Outlined.Info, contentDescription = null, tint = AmberStatus, modifier = Modifier.size(18.dp))
                    Text(
                        text = "پکیج‌های npm (از jsDelivr)، مخازن گیت‌هاب و کتابخانه‌های پایتون خالص (از PyPI بدون فایل بومی C) مستقیماً در /vendor، /downloads و /py_libs ذخیره می‌شوند و هم از این صفحه و هم از ترمینال قابل نصب و مدیریت هستند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary.copy(alpha = 0.9f),
                        lineHeight = 18.sp
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
}

@Composable
private fun ModuleCard(
    item: DownloadModuleItem,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onCopySnippet: () -> Unit,
    onOpenInFiles: () -> Unit
) {
    val icon = when (item.category) {
        ModuleCategory.DB_PHP -> Icons.Outlined.Storage
        ModuleCategory.GITHUB -> Icons.Outlined.Link
        else -> Icons.Outlined.Code
    }
    val tint = when (item.category) {
        ModuleCategory.DB_PHP -> AmberStatus
        ModuleCategory.GITHUB -> BlueMetric
        else -> MintPrimary
    }
    val isDownloading = item.state == PackageDownloadState.DOWNLOADING
    val isExtracting = item.state == PackageDownloadState.EXTRACTING
    val isInstalled = item.state == PackageDownloadState.INSTALLED

    SectionCard(cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isInstalled) MintContainer else BlueContainer.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = "${item.version} • ${formatBytes(if (isInstalled) item.diskSizeBytes else item.estimatedBytes)}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = if (isInstalled) MintPrimary else TextSecondary
                            )
                        }
                    }
                }
                if (isInstalled) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "نصب‌شده", tint = MintPrimary, modifier = Modifier.size(20.dp))
                }
            }

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (isDownloading || isExtracting) {
                val pct = if (item.totalBytes > 0L) (item.bytesDownloaded.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { if (isExtracting) 1f else pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp)),
                    color = MintPrimary,
                    trackColor = SurfaceElevated
                )
                Text(
                    text = if (isExtracting) "در حال استخراج فایل‌ها..."
                    else "در حال دانلود: ${formatBytes(item.bytesDownloaded)} / ${formatBytes(item.totalBytes)} (${item.speedKbps} KB/s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberStatus
                )
            }

            if (item.state == PackageDownloadState.ERROR && !item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = RedDanger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isDownloading || isExtracting -> {
                        Button(
                            onClick = onCancel,
                            colors = ButtonDefaults.buttonColors(containerColor = RedContainer, contentColor = RedDanger),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("لغو", "Cancel"), fontSize = 12.sp)
                        }
                    }
                    isInstalled -> {
                        if (item.htmlSnippet.isNotBlank()) {
                            Surface(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onCopySnippet),
                                shape = RoundedCornerShape(999.dp),
                                color = MintContainer,
                                border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(15.dp))
                                    Text(tr("کپی تگ HTML", "Copy HTML"), style = MaterialTheme.typography.labelSmall, color = MintPrimary)
                                }
                            }
                        }
                        if (item.installToWebRoot && item.installRelativePath.isNotBlank()) {
                            Surface(
                                modifier = Modifier
                                    .height(44.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onOpenInFiles),
                                shape = RoundedCornerShape(999.dp),
                                color = SurfaceElevated,
                                border = BorderStroke(1.dp, SurfaceBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(15.dp))
                                    Text(tr("فایل‌ها", "Files"), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = tr("حذف ماژول", "Remove"), tint = RedDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                    else -> {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("download_${item.id}_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("دانلود و نصب", "Install"), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuntimeDownloadCard(
    rt: RuntimeState,
    isActive: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onUse: () -> Unit,
    onDelete: () -> Unit
) {
    val isDownloading = rt.status == RuntimeStatus.DOWNLOADING
    val isVerifying = rt.status == RuntimeStatus.VERIFYING
    val isInstalled = rt.status == RuntimeStatus.INSTALLED || rt.status == RuntimeStatus.TESTED_OK
    val isPhp = rt.spec.kind == RuntimeKind.PHP
    val isNode = rt.spec.kind == RuntimeKind.NODEJS
    val accent = when {
        isPhp -> MintPrimary
        isNode -> AmberStatus
        else -> BlueMetric
    }
    val accentContainer = when {
        isPhp -> MintContainer
        isNode -> AmberContainer
        else -> BlueContainer
    }
    val badgeText = when {
        isPhp -> "PHP"
        isNode -> "JS"
        else -> "Py"
    }

    SectionCard(cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isActive) MintContainer else accentContainer.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (isActive) MintPrimary else accent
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
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isActive) {
                                Surface(shape = RoundedCornerShape(999.dp), color = MintContainer) {
                                    Text(
                                        text = tr("فعال", "Active"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MintPrimary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            } else if (rt.spec.isRecommended) {
                                Surface(shape = RoundedCornerShape(999.dp), color = accentContainer) {
                                    Text(
                                        text = tr("پیشنهادی", "REC"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            } else if (rt.spec.isLegacy) {
                                Surface(shape = RoundedCornerShape(999.dp), color = AmberContainer) {
                                    Text(
                                        text = tr("قدیمی", "Legacy"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberStatus,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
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
                }
                if (isInstalled) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = tr("نصب‌شده", "Installed"),
                        tint = MintPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Text(
                text = tr(rt.spec.descriptionFa, rt.spec.descriptionEn),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (isDownloading || isVerifying) {
                val pct = if (rt.totalBytes > 0L) (rt.bytesDownloaded.toFloat() / rt.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                LinearProgressIndicator(
                    progress = { if (isVerifying) 1f else pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp)),
                    color = accent,
                    trackColor = SurfaceElevated
                )
                Text(
                    text = if (isVerifying) tr("در حال بررسی و تست موتور...", "Verifying runtime...")
                    else tr(
                        "در حال دانلود: ${formatBytes(rt.bytesDownloaded)} / ${formatBytes(rt.totalBytes)} (${rt.speedKbps} KB/s)",
                        "Downloading: ${formatBytes(rt.bytesDownloaded)} / ${formatBytes(rt.totalBytes)} (${rt.speedKbps} KB/s)"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberStatus
                )
            }

            if (rt.status == RuntimeStatus.ERROR && !rt.errorMessage.isNullOrBlank()) {
                Text(
                    text = rt.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = RedDanger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    isDownloading || isVerifying -> {
                        Button(
                            onClick = onCancel,
                            colors = ButtonDefaults.buttonColors(containerColor = RedContainer, contentColor = RedDanger),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("لغو", "Cancel"), fontSize = 12.sp)
                        }
                    }
                    isInstalled -> {
                        if (!isActive) {
                            Button(
                                onClick = onUse,
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = OnMintPrimary),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("use_runtime_${rt.spec.id}_button")
                            ) {
                                Text(tr("فعال‌سازی این نسخه", "Use Version"), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MintContainer,
                                border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.35f)),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = tr("نسخه پیش‌فرض فعال", "Active Default"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MintPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Outlined.Delete, contentDescription = tr("حذف نسخه", "Delete"), tint = RedDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                    else -> {
                        Button(
                            onClick = onDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = OnMintPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("download_runtime_${rt.spec.id}_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("دانلود و نصب", "Download"), fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}

