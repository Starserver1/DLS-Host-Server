package com.DLS.Host.ir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.CapturedRequest
import com.DLS.Host.ir.data.OverlayScreen
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.data.TunnelStatus
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.BlueMetric
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceDivider
import com.DLS.Host.ir.ui.theme.SurfaceInput
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.tr
import com.DLS.Host.ir.utils.ProjectRuntimeConfig

@Composable
fun CpanelScreen(
    state: ServerUiState,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onOpenOverlay: (OverlayScreen) -> Unit,
    onTestExtCpanel: (String, String, String) -> Unit,
    onDeployToExtCpanel: (String, String, String, String, Boolean) -> Unit,
    onSaveProjectEnv: (String) -> Unit,
    onSaveProjectRuntime: (ProjectRuntimeConfig.Binding) -> Unit,
    onBackupSqlToFolder: () -> Unit,
    onCompressActiveProjectZip: () -> Unit,
    onClearInspector: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var inspectTarget by remember { mutableStateOf<CapturedRequest?>(null) }

    val localCpanelUrl = "${state.localUrl}/cpanel"
    val tunnelLive = state.tunnelState.status == TunnelStatus.CONNECTED && state.tunnelState.publicUrl.isNotBlank()
    val publicCpanelUrl = if (tunnelLive) "${state.tunnelState.publicUrl.trimEnd('/')}/cpanel" else ""

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("cpanel_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("بازگشت", "Back"), tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("کنترل‌پنل cPanel و ابزارهای هاست", "cPanel & Hosting Tools"),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tr("مدیریت وب /cpanel، اتصال واقعی به هاست سی‌پنل و بازرس درخواست", "Web /cpanel, real cPanel UAPI deploy & request inspector"),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                0 to tr("سی‌پنل وب (/cpanel)", "Web cPanel"),
                1 to tr("نصب روی هاست cPanel", "Deploy to cPanel Host"),
                2 to tr("بازرس درخواست‌ها (${state.capturedRequests.size})", "Inspector (${state.capturedRequests.size})")
            )
            tabs.forEach { (idx, label) ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MintContainer,
                        selectedLabelColor = MintPrimary
                    ),
                    modifier = Modifier.testTag("cpanel_tab_$idx")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (selectedTab) {
            0 -> BuiltInCpanelTab(
                state = state,
                localCpanelUrl = localCpanelUrl,
                publicCpanelUrl = publicCpanelUrl,
                onCopy = { label, text ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText(label, text))
                    onNotify(if (state.config.language.code == "en") "Copied" else "کپی شد")
                },
                onUpdateConfig = onUpdateConfig,
                onOpenOverlay = onOpenOverlay,
                onSaveProjectEnv = onSaveProjectEnv,
                onSaveProjectRuntime = onSaveProjectRuntime,
                onBackupSqlToFolder = onBackupSqlToFolder,
                onCompressActiveProjectZip = onCompressActiveProjectZip,
                onNotify = onNotify
            )
            1 -> ExternalCpanelDeployTab(
                state = state,
                onTestConnection = onTestExtCpanel,
                onDeployZip = onDeployToExtCpanel
            )
            2 -> RequestInspectorTab(
                requests = state.capturedRequests,
                onInspect = { inspectTarget = it },
                onClear = onClearInspector
            )
        }
    }

    inspectTarget?.let { req ->
        AlertDialog(
            onDismissRequest = { inspectTarget = null },
            containerColor = SurfaceSolid,
            title = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text("${req.method} ${req.path} (${req.statusCode})", fontFamily = JetBrainsMonoFontFamily, fontSize = 14.sp)
                }
            },
            text = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Client: ${req.clientIp} • ${req.durationMs}ms • ${req.bytesSent}B",
                            fontSize = 11.5.sp,
                            color = TextSecondary,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        if (req.query.isNotBlank()) {
                            Text("Query: ${req.query}", fontSize = 11.sp, color = BlueMetric, fontFamily = JetBrainsMonoFontFamily)
                        }
                        Text("Headers:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Surface(color = SurfaceInput, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                req.headers.entries.joinToString("\n") { "${it.key}: ${it.value}" }.ifBlank { "-" },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.5.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        if (req.body.isNotBlank()) {
                            Text("Body:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Surface(color = SurfaceInput, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    req.body.take(1200),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectTarget = null }) { Text(tr("بستن", "Close")) }
            }
        )
    }
}

@Composable
private fun BuiltInCpanelTab(
    state: ServerUiState,
    localCpanelUrl: String,
    publicCpanelUrl: String,
    onCopy: (String, String) -> Unit,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onOpenOverlay: (OverlayScreen) -> Unit,
    onSaveProjectEnv: (String) -> Unit,
    onSaveProjectRuntime: (ProjectRuntimeConfig.Binding) -> Unit,
    onBackupSqlToFolder: () -> Unit,
    onCompressActiveProjectZip: () -> Unit,
    onNotify: (String) -> Unit
) {
    val cfg = state.config
    var userInput by remember(cfg.cpanelUser) { mutableStateOf(cfg.cpanelUser) }
    var passInput by remember(cfg.cpanelPassword) { mutableStateOf(cfg.cpanelPassword) }
    var envText by remember(state.activeProjectEnvRaw) { mutableStateOf(state.activeProjectEnvRaw) }
    var projPhp by remember(state.activeProjectBinding) { mutableStateOf(state.activeProjectBinding.phpVersion) }
    var projPy by remember(state.activeProjectBinding) { mutableStateOf(state.activeProjectBinding.pythonVersion) }
    var projNode by remember(state.activeProjectBinding) { mutableStateOf(state.activeProjectBinding.nodeVersion) }
    val startServerFirstMsg = tr("ابتدا سرور را از داشبورد روشن کنید", "Start the server first")
    val credsSavedMsg = tr("اطلاعات ورود سی‌پنل ذخیره شد", "cPanel credentials saved")

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Access URLs Card
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("سی‌پنل داخلی وب (/cpanel)", "Built-in Web cPanel"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                            Text(
                                tr("کنترل کامل سرور، فایل‌ها، دامنه‌ها، PHP/Python/Node و .env از مرورگر", "Manage server, files, domains, runtimes & .env from browser"),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = cfg.cpanelEnabled,
                            onCheckedChange = { v -> onUpdateConfig({ it.copy(cpanelEnabled = v) }, false) },
                            colors = SwitchDefaults.colors(checkedThumbColor = OnMintPrimary, checkedTrackColor = MintPrimary)
                        )
                    }

                    // Local URL
                    UrlCopyRow(
                        label = tr("آدرس لوکال:", "Local URL:"),
                        url = localCpanelUrl,
                        onCopy = { onCopy("cpanel_local", localCpanelUrl) }
                    )

                    // Public Tunnel URL
                    if (publicCpanelUrl.isNotBlank()) {
                        UrlCopyRow(
                            label = tr("آدرس عمومی آنلاین:", "Public Online URL:"),
                            url = publicCpanelUrl,
                            accent = MintPrimary,
                            onCopy = { onCopy("cpanel_public", publicCpanelUrl) }
                        )
                    } else {
                        Text(
                            tr("وقتی لینک عمومی اینترنت را روشن کنید، سی‌پنل به‌صورت آنلاین روی همان دامنه در مسیر /cpanel در دسترس خواهد بود.", "When Public Tunnel is online, cPanel is also accessible at /cpanel on your public URL."),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberStatus
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (state.serverState != ServerState.RUNNING) {
                                    onNotify(startServerFirstMsg)
                                } else {
                                    onOpenOverlay(OverlayScreen.WebPreview(localCpanelUrl, "DLS Host cPanel"))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.weight(1f).testTag("open_cpanel_web_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("باز کردن cPanel", "Open cPanel"), maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onOpenOverlay(OverlayScreen.PublicTunnel) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr("لینک عمومی", "Public Tunnel"), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Security Credentials
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("امنیت ورود به سی‌پنل", "cPanel Login Security"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    CpanelToggleRow(
                        title = tr("نیاز به رمز عبور", "Require Login"),
                        subtitle = tr("محافظت از /cpanel هنگام انتشار عمومی روی اینترنت", "Protect /cpanel when published online"),
                        checked = cfg.cpanelRequireLogin,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(cpanelRequireLogin = v) }, false) }
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = userInput,
                                onValueChange = { userInput = it },
                                label = { Text("User") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = passInput,
                                onValueChange = { passInput = it },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onUpdateConfig({ it.copy(cpanelUser = userInput.ifBlank { "admin" }, cpanelPassword = passInput) }, false)
                            onNotify(credsSavedMsg)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("ذخیره نام کاربری و رمز", "Save Credentials"))
                    }
                }
            }
        }

        // One-tap Backups & Live Reload
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("بکاپ سریع و Live Reload", "Quick Backup & Live Reload"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    CpanelToggleRow(
                        title = tr("Live Reload خودکار", "Auto Live Reload"),
                        subtitle = tr("تازه‌سازی خودکار صفحات HTML پس از ذخیره فایل", "Auto-refresh HTML pages when files change"),
                        checked = cfg.liveReloadEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(liveReloadEnabled = v) }, false) }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onBackupSqlToFolder, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("بکاپ SQL", "SQL Backup"), maxLines = 1)
                        }
                        OutlinedButton(onClick = onCompressActiveProjectZip, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("بکاپ ZIP پروژه", "ZIP Project"), maxLines = 1)
                        }
                    }
                }
            }
        }

        // Per-Project .env & Runtime Version Override
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val projLabel = cfg.activeProjectSubdir.ifBlank { "root (/public_html)" }
                    Text(tr("فایل .env و نسخه اختصاصی پروژه", "Project .env & Runtime Override"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    Text(tr("پروژه فعال: $projLabel", "Active project: $projLabel"), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = envText,
                            onValueChange = { envText = it },
                            label = { Text(".env") },
                            minLines = 4,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("APP_ENV=local\nAPP_DEBUG=true") }
                        )
                    }
                    Button(
                        onClick = { onSaveProjectEnv(envText) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                    ) {
                        Text(tr("ذخیره فایل .env", "Save .env"))
                    }
                    HorizontalDivider(color = SurfaceDivider)
                    Text(tr("قفل نسخه برای همین پروژه (dls.project.json)", "Pin runtime version for this project"), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = projPhp, onValueChange = { projPhp = it }, label = { Text("PHP") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = projPy, onValueChange = { projPy = it }, label = { Text("Py") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = projNode, onValueChange = { projNode = it }, label = { Text("Node") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                    }
                    OutlinedButton(
                        onClick = { onSaveProjectRuntime(ProjectRuntimeConfig.Binding(projPhp.trim(), projPy.trim(), projNode.trim())) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(tr("ذخیره نسخه اختصاصی پروژه", "Save Project Versions"))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExternalCpanelDeployTab(
    state: ServerUiState,
    onTestConnection: (String, String, String) -> Unit,
    onDeployZip: (String, String, String, String, Boolean) -> Unit
) {
    val cfg = state.config
    var hostUrl by remember(cfg.extCpanelUrl) { mutableStateOf(cfg.extCpanelUrl) }
    var username by remember(cfg.extCpanelUser) { mutableStateOf(cfg.extCpanelUser) }
    var apiToken by remember(cfg.extCpanelToken) { mutableStateOf(cfg.extCpanelToken) }
    var remoteDir by remember { mutableStateOf("public_html") }
    var extractZip by remember { mutableStateOf(true) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Dns, contentDescription = null, tint = MintPrimary)
                        Text(tr("اتصال واقعی به هاست سی‌پنل (UAPI)", "Real cPanel Host Connection (UAPI)"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    Text(
                        tr("توکن API را از بخش Security → Manage API Tokens داخل هاست سی‌پنل خود بسازید و اینجا وارد کنید.", "Generate an API Token in your cPanel under Security → Manage API Tokens and paste it below."),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = hostUrl,
                            onValueChange = { hostUrl = it },
                            label = { Text("cPanel Host URL (https://domain.com:2083)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ext_cpanel_url_input")
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = { username = it },
                            label = { Text("cPanel Username") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("ext_cpanel_user_input")
                        )
                        OutlinedTextField(
                            value = apiToken,
                            onValueChange = { apiToken = it },
                            label = { Text("cPanel API Token") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth().testTag("ext_cpanel_token_input")
                        )
                        OutlinedTextField(
                            value = remoteDir,
                            onValueChange = { remoteDir = it },
                            label = { Text("Remote Folder (e.g. public_html)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    CpanelToggleRow(
                        title = tr("استخراج خودکار ZIP روی هاست", "Auto-extract ZIP on Host"),
                        subtitle = tr("اجرای Fileman::extract_archive پس از آپلود", "Calls UAPI Fileman::extract_archive after upload"),
                        checked = extractZip,
                        onCheckedChange = { extractZip = it }
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onTestConnection(hostUrl, username, apiToken) },
                            enabled = !state.isExtCpanelBusy,
                            modifier = Modifier.weight(1f).testTag("ext_cpanel_test_button")
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("تست اتصال", "Test Host"), maxLines = 1)
                        }
                        Button(
                            onClick = { onDeployZip(hostUrl, username, apiToken, remoteDir, extractZip) },
                            enabled = !state.isExtCpanelBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.weight(1.2f).testTag("ext_cpanel_deploy_button")
                        ) {
                            if (state.isExtCpanelBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = OnMintPrimary)
                            } else {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("نصب روی سی‌پنل", "Deploy Now"), maxLines = 1)
                        }
                    }
                }
            }
        }

        if (state.extCpanelStatusMessage.isNotBlank()) {
            item {
                SectionCard(cornerRadius = 16.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            tr("نتیجه آخرین عملیات:", "Last Operation Result:"),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Text(
                            state.extCpanelStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.extCpanelIsError) RedDanger else MintPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestInspectorTab(
    requests: List<CapturedRequest>,
    onInspect: (CapturedRequest) -> Unit,
    onClear: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Radar, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                Text(tr("درخواست‌های HTTP ضبط‌شده", "Captured HTTP Requests"), style = MaterialTheme.typography.titleSmall)
            }
            TextButton(onClick = onClear) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tr("پاک کردن", "Clear"))
            }
        }
        if (requests.isEmpty()) {
            SectionCard(modifier = Modifier.padding(16.dp)) {
                Text(
                    tr("هنوز درخواستی ثبت نشده است. با باز کردن سایت یا ارسال Webhook، هدر و بدنه درخواست اینجا نمایش داده می‌شود.", "No requests captured yet. Open your site or send a webhook to inspect headers & body here."),
                    modifier = Modifier.padding(20.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(requests, key = { it.id }) { req ->
                    SectionCard(cornerRadius = 14.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onInspect(req) }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (req.statusCode >= 400) RedDanger.copy(alpha = 0.16f) else MintContainer
                            ) {
                                Text(
                                    req.method,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (req.statusCode >= 400) RedDanger else MintPrimary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        req.path,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 12.5.sp,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    "${req.timestamp} • ${req.durationMs}ms • ${req.clientIp}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted
                                )
                            }
                            Text(
                                req.statusCode.toString(),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (req.statusCode >= 400) RedDanger else MintPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UrlCopyRow(
    label: String,
    url: String,
    accent: androidx.compose.ui.graphics.Color = TextPrimary,
    onCopy: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onCopy),
        color = SurfaceInput,
        border = BorderStroke(1.dp, SurfaceBorder),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(label, fontSize = 11.5.sp, color = TextSecondary)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Text(
                    url,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun CpanelToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = OnMintPrimary, checkedTrackColor = MintPrimary)
        )
    }
}
