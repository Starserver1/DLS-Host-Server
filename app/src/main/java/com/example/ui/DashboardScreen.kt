package com.example.ui

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.derivedStateOf
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppTab
import com.example.data.OverlayScreen
import com.example.data.ServerState
import com.example.ui.theme.LocalBottomBarPadding
import com.example.ui.theme.SurfaceSolid
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BlueContainer
import com.example.ui.theme.BlueMetric
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAppPalette
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.OnMintPrimary
import com.example.ui.theme.PinkAccent
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDivider
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceInput
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.isPersian
import com.example.ui.theme.localizedDigits
import com.example.ui.theme.tr

@Composable
fun DashboardScreen(
    state: ServerUiState,
    onToggleServer: () -> Unit,
    onRestartServer: () -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onOpenOverlay: (OverlayScreen) -> Unit,
    onCreateProject: (com.example.data.ProjectTemplate, String) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val isFa = isPersian()
    val isRunning = state.serverState == ServerState.RUNNING
    val isStarting = state.serverState == ServerState.STARTING
    var showTemplateDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onToggleBackground(true)
        if (!granted) {
            onShowToast(
                if (isFa) "برای نمایش اعلان سرویس پس‌زمینه، مجوز اعلان را فعال کنید"
                else "Enable notifications for the background server service"
            )
        }
    }

    var pythonHost by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val collapse by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp + LocalBottomBarPadding.current),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header (matches screenshot: Logo + Title/Uptime on RTL start, Status Pill on RTL end)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        // هم‌زمان با نوار کوچک: عنوان بزرگ محو، کوچک و کمی بالا می‌رود
                        alpha = 1f - collapse
                        translationY = -collapse * 28.dp.toPx()
                        val sc = 1f - collapse * 0.06f
                        scaleX = sc
                        scaleY = sc
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ServerRackLogo(state = state.serverState)
                    Column {
                        Text(
                            text = "DLS Host",
                            style = MaterialTheme.typography.headlineSmall,
                            fontSize = 19.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val subtitlePrefix = when (state.serverState) {
                            ServerState.RUNNING -> tr("سرور فعال است", "Server is running")
                            ServerState.STARTING -> tr("در حال راه‌اندازی", "Starting up")
                            ServerState.ERROR -> tr("خطا در سرویس", "Service error")
                            ServerState.STOPPED -> tr("سرور غیرفعال است", "Server stopped")
                        }
                        Text(
                            text = "$subtitlePrefix • Uptime: ${formatUptime(state.uptimeSeconds)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.5.sp,
                            color = if (isRunning) MintPrimary else TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                AdminMessagesBell()
            }
        }

        item { HostTabs(pythonSelected = pythonHost, onSelect = { pythonHost = it }) }

        if (pythonHost) {
            item { PythonHostPanel(state.config.activePythonRuntimeVersion, onOpenOverlay) }
        } else {
        // Hero Server Status Card
        item {
            SectionCard(cornerRadius = 22.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("وضعیت سرور", "Server Status"),
                                style = MaterialTheme.typography.titleMedium,
                                fontSize = 16.sp,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = when (state.serverState) {
                                    ServerState.RUNNING -> tr(
                                        "در حال اجرا روی پورت ${localizedDigits(state.config.port.toString())}",
                                        "Running on port ${state.config.port}"
                                    )
                                    ServerState.STARTING -> tr("در حال راه‌اندازی...", "Starting...")
                                    ServerState.ERROR -> state.errorMessage ?: tr("خطا در شروع سرور", "Failed to start")
                                    ServerState.STOPPED -> tr("آماده برای راه‌اندازی", "Ready to launch")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontSize = 12.5.sp,
                                color = when (state.serverState) {
                                    ServerState.RUNNING -> MintPrimary
                                    ServerState.STARTING -> AmberStatus
                                    ServerState.ERROR -> RedDanger
                                    ServerState.STOPPED -> TextSecondary
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CustomServerSwitch(
                            checked = isRunning,
                            isStarting = isStarting,
                            onToggle = onToggleServer
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Copyable URL chip
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("server_url", state.serverUrl))
                                onShowToast(if (isFa) "آدرس سرور کپی شد" else "Server URL copied")
                            }
                            .testTag("copy_url_chip"),
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceInput,
                        border = BorderStroke(1.dp, SurfaceBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = state.serverUrl,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp,
                                    color = if (isRunning) MintPrimary else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "کپی آدرس سرور",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Action Buttons Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    if (!isRunning) {
                                        onToggleServer()
                                        onShowToast(if (isFa) "ابتدا سرور را روشن کنید؛ در حال راه‌اندازی..." else "Starting server first...")
                                    } else {
                                        onOpenOverlay(
                                            OverlayScreen.WebPreview(
                                                url = state.localUrl,
                                                title = if (isFa) "پیش‌نمایش پروژه وب" else "Web Project Preview"
                                            )
                                        )
                                    }
                                }
                                .testTag("open_browser_button"),
                            shape = RoundedCornerShape(999.dp),
                            color = MintPrimary
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = tr("باز کردن در مرورگر", "Open in Browser"),
                                    tint = OnMintPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("باز کردن در مرورگر", "Open Browser"),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = OnMintPrimary,
                                    maxLines = 1
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onRestartServer)
                                .testTag("restart_server_button"),
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = tr("ری‌استارت سرور", "Restart Server"),
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("ری‌استارت سرور", "Restart"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = SurfaceDivider, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(10.dp))

                    // Background execution choice (Foreground Service)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("background_run_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr(
                                    "اجرا در پس‌زمینه (حتی وقتی برنامه بسته است)",
                                    "Run in background (even when closed)"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.5.sp,
                                color = TextPrimary
                            )
                            Text(
                                text = if (state.config.runInBackground) {
                                    tr(
                                        "سرویس پیش‌زمینه فعال — با بستن اپ، سرور روشن می‌ماند",
                                        "Foreground service on — server stays alive"
                                    )
                                } else {
                                    tr(
                                        "با بستن کامل برنامه، سرور متوقف می‌شود",
                                        "Stops automatically when app is closed"
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = if (state.config.runInBackground) MintPrimary else TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = state.config.runInBackground,
                            onCheckedChange = { enable ->
                                if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleBackground(enable)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OnMintPrimary,
                                checkedTrackColor = MintPrimary
                            ),
                            modifier = Modifier.testTag("background_run_switch")
                        )
                    }
                }
            }
        }

        // Services Section Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = tr("سرویس‌های سیستم", "System Services"),
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.5.sp,
                    color = TextPrimary
                )
                Text(
                    text = tr(
                        "${localizedDigits(state.activeServiceCount.toString())} سرویس فعال",
                        "${state.activeServiceCount} active"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 12.sp,
                    color = if (state.activeServiceCount > 0) MintPrimary else TextSecondary
                )
            }
        }

        // Grouped 4-Service Card matching screenshot
        item {
            SectionCard(cornerRadius = 18.dp) {
                ServiceRow(
                    glyphType = "nginx",
                    title = "HTTP / Nginx",
                    subtitle = if (isRunning) {
                        tr("وب‌سرور • فعال (پورت ${state.config.port})", "Web server • Running (port ${state.config.port})")
                    } else {
                        tr("وب‌سرور • متوقف", "Web server • Stopped")
                    },
                    isActive = isRunning,
                    actionLabel = tr("تنظیمات Nginx", "Configure"),
                    onActionClick = { onNavigateTab(AppTab.SETTINGS) },
                    testTag = "service_nginx_button"
                )
                HorizontalDivider(color = SurfaceDivider, thickness = 1.dp)
                ServiceRow(
                    glyphType = "php",
                    title = "PHP • Node V8 • Python 3",
                    subtitle = when {
                        !state.config.phpLiteEnabled -> tr("PHP غیرفعال است", "PHP is off")
                        state.config.activePhpRuntimeVersion.isBlank() -> tr("PHP نصب نشده • از نسخه‌ها دانلود کنید", "PHP not installed • download it below")
                        isRunning -> tr("فعال", "Active")
                        else -> tr("متوقف", "Stopped")
                    },
                    isActive = isRunning && state.config.phpLiteEnabled,
                    actionLabel = if (isRunning && state.config.phpLiteEnabled) tr("تست PHP", "Test PHP") else null,
                    onActionClick = {
                        onOpenOverlay(
                            OverlayScreen.WebPreview(
                                url = "${state.localUrl}/info.php",
                                title = if (isFa) "تست PHP" else "PHP Test"
                            )
                        )
                    },
                    testTag = "service_php_button"
                )
                HorizontalDivider(color = SurfaceDivider, thickness = 1.dp)
                ServiceRow(
                    glyphType = "mariadb",
                    title = "MariaDB / SQLite",
                    subtitle = when {
                        !state.config.databaseEnabled -> tr("پایگاه داده محلی • غیرفعال", "Local DB • Disabled")
                        isRunning -> tr(
                            "پایگاه داده SQL • ${localizedDigits(state.dbTables.size.toString())} جدول",
                            "SQL DB • ${state.dbTables.size} tables"
                        )
                        else -> tr("پایگاه داده محلی • متوقف", "Local DB • Stopped")
                    },
                    isActive = isRunning && state.config.databaseEnabled,
                    actionLabel = null,
                    onActionClick = { onNavigateTab(AppTab.DATABASE) },
                    testTag = "service_db_button"
                )
                HorizontalDivider(color = SurfaceDivider, thickness = 1.dp)
                ServiceRow(
                    glyphType = "pma",
                    title = "phpMyAdmin",
                    subtitle = when {
                        !state.config.phpMyAdminEnabled || !state.config.databaseEnabled -> tr("غیرفعال", "Disabled")
                        isRunning -> tr("فعال • /phpmyadmin", "Active • /phpmyadmin")
                        else -> tr("آماده راه‌اندازی", "Ready")
                    },
                    isActive = isRunning && state.config.databaseEnabled && state.config.phpMyAdminEnabled,
                    actionLabel = tr("ورود به phpMyAdmin", "Open phpMyAdmin"),
                    onActionClick = {
                        if (!isRunning) {
                            onShowToast(
                                if (isFa) "برای باز کردن phpMyAdmin ابتدا سرور را روشن کنید"
                                else "Start the server first to open phpMyAdmin"
                            )
                        } else {
                            onOpenOverlay(
                                OverlayScreen.WebPreview(
                                    url = "${state.localUrl}/phpmyadmin",
                                    title = "phpMyAdmin"
                                )
                            )
                        }
                    },
                    testTag = "service_pma_button"
                )
            }
        }

        // Web Root Card
        item {
            SectionCard(cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = "مسیر وب",
                                tint = if (isRunning) MintPrimary else TextSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("مسیر وب (Web Root)", "Web Root"),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "/${state.webRootStats.absolutePath.substringAfter("files/")}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = tr(
                                    "${localizedDigits(state.webRootStats.itemCount.toString())} مورد • ${formatBytes(state.webRootStats.totalBytes)}",
                                    "${state.webRootStats.itemCount} items • ${formatBytes(state.webRootStats.totalBytes)}"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onNavigateTab(AppTab.FILES) }
                            .testTag("web_root_manage_files_button"),
                        shape = RoundedCornerShape(999.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, SurfaceBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = tr("مدیریت فایل‌ها", "Files"),
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // 3-Column Metrics Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricMiniCard(
                    label = tr("پردازنده (CPU)", "CPU"),
                    value = "${state.cpuPercent}%",
                    progress = state.cpuPercent / 100f,
                    accentColor = MintPrimary,
                    modifier = Modifier.weight(0.9f)
                )
                MetricMiniCard(
                    label = tr("درخواست‌ها", "Requests"),
                    value = "${state.requestsPerSecond} req/s",
                    progress = (state.requestsPerSecond / 20f).coerceIn(0f, 1f),
                    accentColor = BlueMetric,
                    trailingBadge = {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(BlueContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = BlueMetric,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    },
                    modifier = Modifier.weight(1.05f)
                )
            }
        }

        // Runtime versions
        item {
                val cfg = state.config
                val rts = state.runtimes
                val getLabel = tr("دانلود", "Get")
                fun groupActiveOrBusy(groupKey: String, activeVer: String): Triple<String, Boolean, Boolean> {
                    val busy = rts.firstOrNull {
                        it.spec.groupKey == groupKey &&
                            (it.status == com.example.data.RuntimeStatus.DOWNLOADING ||
                                it.status == com.example.data.RuntimeStatus.VERIFYING)
                    }
                    if (busy != null) {
                        val pct = if (busy.totalBytes > 0L) ((busy.bytesDownloaded * 100L) / busy.totalBytes).coerceIn(0L, 100L) else 0L
                        return Triple("${busy.spec.version} ($pct%)", false, true)
                    }
                    return if (activeVer.isNotBlank()) Triple(activeVer, true, false)
                    else Triple(getLabel, false, false)
                }

                val webSummary = listOfNotNull(
                    cfg.activeBootstrapVersion.takeIf { it.isNotBlank() }?.let { "BS" },
                    cfg.activeJqueryVersion.takeIf { it.isNotBlank() }?.let { "jQ" },
                    cfg.activeVueVersion.takeIf { it.isNotBlank() }?.let { "Vue" }
                ).joinToString("/")
                val webBusy = rts.firstOrNull {
                    it.spec.kind == com.example.data.RuntimeKind.WEB_LIBS &&
                        (it.status == com.example.data.RuntimeStatus.DOWNLOADING ||
                            it.status == com.example.data.RuntimeStatus.VERIFYING)
                }
                val webPill = when {
                    webBusy != null -> {
                        val pct = if (webBusy.totalBytes > 0L) ((webBusy.bytesDownloaded * 100L) / webBusy.totalBytes).coerceIn(0L, 100L) else 0L
                        Triple("$pct%", false, true)
                    }
                    webSummary.isNotBlank() -> Triple(webSummary, true, false)
                    else -> Triple(getLabel, false, false)
                }

                val phpPill = groupActiveOrBusy("php", cfg.activePhpRuntimeVersion)
                val pyPill = groupActiveOrBusy("python", cfg.activePythonRuntimeVersion)
                val nodePill = groupActiveOrBusy("node", cfg.activeNodeRuntimeVersion)
                val pmaPill = groupActiveOrBusy("phpmyadmin", cfg.activePhpMyAdminVersion)

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenOverlay(OverlayScreen.Runtimes) }
                        .testTag("quick_runtimes_button"),
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (phpPill.second || pyPill.second || nodePill.second || pmaPill.second) MintPrimary.copy(alpha = 0.35f)
                        else SurfaceBorder
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Memory,
                                    contentDescription = null,
                                    tint = MintPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = tr("نسخه‌ها و سوییچ سریع", "Versions & Quick Switch"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = tr("تغییر نسخه ◂", "Switch ▸"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MintPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            listOf(
                                "PHP" to phpPill,
                                "Py" to pyPill,
                                "Node" to nodePill,
                                "pMA" to pmaPill,
                                "Web" to webPill
                            ).forEach { (label, pill) ->
                                val (valueText, isActive, isDownloading) = pill
                                val pillBg = when {
                                    isDownloading -> BlueContainer
                                    isActive -> MintContainer
                                    else -> SurfaceInput
                                }
                                val pillBorder = when {
                                    isDownloading -> BlueMetric.copy(alpha = 0.45f)
                                    isActive -> MintPrimary.copy(alpha = 0.45f)
                                    else -> SurfaceBorder
                                }
                                val pillFg = when {
                                    isDownloading -> BlueMetric
                                    isActive -> MintPrimary
                                    else -> TextSecondary
                                }
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp),
                                    color = pillBg,
                                    border = BorderStroke(1.dp, pillBorder)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = TextMuted,
                                            maxLines = 1
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            if (isDownloading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(10.dp),
                                                    strokeWidth = 1.5.dp,
                                                    color = BlueMetric
                                                )
                                            } else if (!isActive) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Download,
                                                    contentDescription = null,
                                                    tint = pillFg,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                            }
                                            Text(
                                                text = valueText,
                                                fontSize = 10.sp,
                                                fontFamily = if (isActive) JetBrainsMonoFontFamily else null,
                                                fontWeight = FontWeight.SemiBold,
                                                color = pillFg,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
        }

        // Tools grid (پایگاه داده، فایل و تنظیمات در نوار پایین هستند)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr("ابزارها", "Tools"),
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 15.5.sp,
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionShortcutButton(
                        label = tr("ترمینال", "Terminal"),
                        icon = Icons.Rounded.Terminal,
                        onClick = { onOpenOverlay(OverlayScreen.Terminal) },
                        testTag = "quick_terminal_button",
                        modifier = Modifier.weight(1f)
                    )
                    ActionShortcutButton(
                        label = tr("لاگ‌ها", "Logs"),
                        icon = Icons.Outlined.Description,
                        onClick = { onOpenOverlay(OverlayScreen.Logs) },
                        testTag = "quick_logs_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionShortcutButton(
                        label = tr("دامنه‌ها", "Domains"),
                        icon = Icons.Rounded.Dns,
                        onClick = { onOpenOverlay(OverlayScreen.VirtualHosts) },
                        testTag = "quick_vhosts_button",
                        modifier = Modifier.weight(1f)
                    )
                    ActionShortcutButton(
                        label = tr("لینک عمومی", "Public Link"),
                        icon = Icons.Rounded.Public,
                        onClick = { onOpenOverlay(OverlayScreen.PublicTunnel) },
                        testTag = "quick_tunnel_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionShortcutButton(
                        label = tr("سی‌پنل", "cPanel"),
                        icon = Icons.Rounded.Dns,
                        onClick = { onOpenOverlay(OverlayScreen.Cpanel) },
                        testTag = "quick_cpanel_button",
                        modifier = Modifier.weight(1f)
                    )
                    ActionShortcutButton(
                        label = tr("زمان‌بند", "Cron"),
                        icon = Icons.Rounded.Schedule,
                        onClick = { onOpenOverlay(OverlayScreen.CronJobs) },
                        testTag = "quick_cron_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionShortcutButton(
                        label = tr("تستر API", "API Tester"),
                        icon = Icons.Rounded.Http,
                        onClick = { onOpenOverlay(OverlayScreen.ApiTester) },
                        testTag = "quick_api_button",
                        modifier = Modifier.weight(1f)
                    )
                    ActionShortcutButton(
                        label = tr("QR و بکاپ", "QR & Backup"),
                        icon = Icons.Rounded.QrCode2,
                        onClick = { onOpenOverlay(OverlayScreen.QrShare) },
                        testTag = "quick_qr_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionShortcutButton(
                        label = tr("ابزار حرفه‌ای", "Pro Tools"),
                        icon = Icons.Rounded.Build,
                        onClick = { onOpenOverlay(OverlayScreen.ProTools) },
                        testTag = "quick_pro_tools_button",
                        modifier = Modifier.weight(1f)
                    )
                    ActionShortcutButton(
                        label = tr("ایمیل و فایروال", "Mail & Firewall"),
                        icon = Icons.Rounded.Public,
                        onClick = { onOpenOverlay(OverlayScreen.HostingExtras) },
                        testTag = "quick_hosting_extras_button",
                        modifier = Modifier.weight(1f)
                    )
                }
                ActionShortcutButton(
                    label = tr("پروژه جدید از قالب", "New Project"),
                    icon = Icons.Rounded.CreateNewFolder,
                    onClick = { showTemplateDialog = true },
                    testTag = "quick_new_project_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Subtle external browser launch helper row when running
        if (isRunning) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(state.serverUrl))
                                context.startActivity(intent)
                            }.onFailure {
                                onShowToast(if (isFa) "مرورگر سیستم در دسترس نیست" else "No external browser found")
                            }
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = MintContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tr(
                                "باز کردن در مرورگر بیرونی سیستم • مجموع درخواست‌ها: ${localizedDigits(state.totalRequests.toString())}",
                                "Open in system browser • Total requests: ${state.totalRequests}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MintPrimary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = MintPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        }

        item { Spacer(modifier = Modifier.height(6.dp)) }
    }
    CollapsingTitleBar(title = tr("داشبورد", "Dashboard"), progress = collapse)
    }

    if (showTemplateDialog) {
        var projName by remember { mutableStateOf("my-app") }
        var selectedTpl by remember { mutableStateOf(com.example.data.ProjectTemplate.HTML) }
        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            containerColor = SurfaceSolid,
            title = { Text(tr("ساخت پروژه جدید از قالب", "New Project from Template"), color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = projName,
                        onValueChange = { projName = it },
                        singleLine = true,
                        label = { Text(tr("نام پوشه پروژه (انگلیسی)", "Project folder name")) },
                        modifier = Modifier.fillMaxWidth().testTag("template_project_name_input")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.example.data.ProjectTemplate.entries.forEach { tpl ->
                            val isSel = selectedTpl == tpl
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSel) MintContainer else SurfaceElevated,
                                border = BorderStroke(1.dp, if (isSel) MintPrimary else SurfaceBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedTpl = tpl }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isFa) tpl.labelFa else tpl.labelEn,
                                        color = if (isSel) MintPrimary else TextPrimary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = tpl.entryFile,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (projName.isNotBlank()) {
                            onCreateProject(selectedTpl, projName)
                            showTemplateDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                    modifier = Modifier.testTag("template_create_confirm_button")
                ) {
                    Text(tr("ساخت پروژه", "Create"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTemplateDialog = false }) {
                    Text(tr("انصراف", "Cancel"), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ServiceRow(
    glyphType: String,
    title: String,
    subtitle: String,
    isActive: Boolean,
    actionLabel: String?,
    onActionClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onActionClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            ServiceGlyph(type = glyphType, isActive = isActive)
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) MintPrimary else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (actionLabel != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onActionClick),
                shape = RoundedCornerShape(999.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, SurfaceBorder)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 11.5.sp,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    maxLines = 1
                )
            }
        }
    }
}
