package com.DLS.Host.ir.ui

import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.server.CapturedEmail
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.BlueMetric
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceDivider
import com.DLS.Host.ir.ui.theme.SurfaceInput
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.tr
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun HostingExtrasScreen(
    state: ServerUiState,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onSendTestEmail: () -> Unit,
    onClearEmails: () -> Unit,
    onResetFirewallStats: () -> Unit,
    onPingUptime: (String) -> Unit,
    onClearUptime: () -> Unit,
    onCloneGitHub: (String, String) -> Unit,
    onExportDbCsv: (String) -> Unit,
    onExportDbJson: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedTab by remember { mutableIntStateOf(0) }
    var viewEmail by remember { mutableStateOf<CapturedEmail?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("extras_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("بازگشت", "Back"), tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("امکانات پیشرفته هاست", "Advanced Hosting Suite"),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tr("SMTP، فایروال، Gzip، WebSocket، آپتایم، GitHub و CSV/JSON", "SMTP, Firewall, Gzip, WebSocket, Uptime, GitHub & DB Export"),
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
                0 to tr("ایمیل SMTP (${state.capturedEmails.size})", "SMTP (${state.capturedEmails.size})"),
                1 to tr("فایروال و Gzip", "Firewall & Gzip"),
                2 to tr("WebSocket", "WebSocket"),
                3 to tr("مانیتور آپتایم", "Uptime"),
                4 to tr("GitHub و خروجی DB", "GitHub & DB")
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
                    modifier = Modifier.testTag("extras_tab_$idx")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (selectedTab) {
            0 -> SmtpCatcherTab(state, onUpdateConfig, onSendTestEmail, onClearEmails) { viewEmail = it }
            1 -> FirewallAndGzipTab(state, onUpdateConfig, onResetFirewallStats, onNotify)
            2 -> WebSocketTesterTab(onNotify)
            3 -> UptimeMonitorTab(state, onPingUptime, onClearUptime)
            4 -> GitHubAndDbExportTab(state, onCloneGitHub, onExportDbCsv, onExportDbJson, onNotify)
        }
    }

    viewEmail?.let { mail ->
        AlertDialog(
            onDismissRequest = { viewEmail = null },
            containerColor = SurfaceSolid,
            title = { Text(mail.subject, fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("From: ${mail.from}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = TextSecondary)
                    Text("To: ${mail.to}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, color = TextSecondary)
                    Text("Time: ${mail.timestamp}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TextMuted)
                    HorizontalDivider(color = SurfaceDivider)
                    Surface(color = SurfaceInput, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            mail.body.ifBlank { "(Empty body)" },
                            fontSize = 12.5.sp,
                            color = TextPrimary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewEmail = null }) { Text(tr("بستن", "Close")) }
            }
        )
    }
}

@Composable
private fun SmtpCatcherTab(
    state: ServerUiState,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onSendTestEmail: () -> Unit,
    onClearEmails: () -> Unit,
    onOpenEmail: (CapturedEmail) -> Unit
) {
    val cfg = state.config
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Email, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("صندوق ایمیل لوکال (Mailpit / SMTP)", "Local SMTP Email Catcher"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    ExtrasToggleRow(
                        title = tr("فعال‌سازی سرور SMTP لوکال", "Enable Local SMTP Server"),
                        subtitle = tr(
                            "آدرس: 127.0.0.1:${cfg.smtpCatcherPort} • وضعیت: ${if (state.isSmtpRunning) "روشن" else "خاموش"}",
                            "Host: 127.0.0.1:${cfg.smtpCatcherPort} • Status: ${if (state.isSmtpRunning) "Running" else "Stopped"}"
                        ),
                        checked = cfg.smtpCatcherEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(smtpCatcherEnabled = v) }, false) }
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text(
                            "HTTP API: POST /__dls_send_mail {from, to, subject, body}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = BlueMetric
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = onSendTestEmail,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.weight(1f).testTag("smtp_send_test_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(tr("ارسال ایمیل تستی", "Send Test Mail"), maxLines = 1)
                        }
                        OutlinedButton(onClick = onClearEmails) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        if (state.capturedEmails.isEmpty()) {
            item {
                SectionCard {
                    Text(
                        tr("صندوق ایمیل خالی است. یک ایمیل تستی ارسال کنید یا از SMTP پورت ${cfg.smtpCatcherPort} استفاده کنید.", "Inbox is empty. Send a test email or point your app to SMTP 127.0.0.1:${cfg.smtpCatcherPort}."),
                        modifier = Modifier.padding(18.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(state.capturedEmails, key = { it.id }) { mail ->
                SectionCard(cornerRadius = 14.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEmail(mail) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(mail.subject, fontWeight = FontWeight.SemiBold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(mail.timestamp, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TextMuted)
                        }
                        Text("${mail.from} → ${mail.to}", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = BlueMetric, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(mail.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun FirewallAndGzipTab(
    state: ServerUiState,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onResetStats: () -> Unit,
    onNotify: (String) -> Unit
) {
    val cfg = state.config
    var rpmInput by remember(cfg.rateLimitPerMinute) { mutableStateOf(cfg.rateLimitPerMinute.toString()) }
    var blockedInput by remember(cfg.blockedIpsCsv) { mutableStateOf(cfg.blockedIpsCsv) }
    val savedMsg = tr("تنظیمات فایروال ذخیره شد", "Firewall settings saved")

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("فشرده‌سازی Gzip و کش HTTP", "Gzip Compression & HTTP Cache"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    ExtrasToggleRow(
                        title = tr("فشرده‌سازی خودکار Gzip", "Enable Gzip Compression"),
                        subtitle = tr("کاهش حجم فایل‌های HTML/CSS/JS/JSON تا ۷۰٪", "Compress text/JSON/JS/CSS responses > 512B"),
                        checked = cfg.gzipEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(gzipEnabled = v) }, false) }
                    )
                    Text(tr("مدت کش مرورگر (Cache-Control max-age):", "Browser Cache max-age:"), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0 to "no-cache", 300 to "5 min", 3600 to "1 hour", 86400 to "1 day").forEach { (sec, label) ->
                            FilterChip(
                                selected = cfg.cacheMaxAgeSeconds == sec,
                                onClick = { onUpdateConfig({ it.copy(cacheMaxAgeSeconds = sec) }, false) },
                                label = { Text(label, fontSize = 11.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MintContainer, selectedLabelColor = MintPrimary)
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("فایروال و محدودکننده سرعت (Rate Limit)", "Firewall & Rate Limiter"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(tr("IPهای مسدودشده: ${state.firewallBlockedHits}", "Blocked hits: ${state.firewallBlockedHits}"), color = RedDanger, fontSize = 12.sp)
                        Text(tr("محدودشده (429): ${state.firewallRateHits}", "Rate-limited: ${state.firewallRateHits}"), color = AmberStatus, fontSize = 12.sp)
                    }
                    ExtrasToggleRow(
                        title = tr("فعال‌سازی Rate Limit", "Enable Rate Limit"),
                        subtitle = tr("جلوگیری از درخواست‌های رگباری با پاسخ 429", "Block abusive traffic with HTTP 429"),
                        checked = cfg.rateLimitEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(rateLimitEnabled = v) }, false) }
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = rpmInput,
                            onValueChange = { if (it.all(Char::isDigit) && it.length <= 4) rpmInput = it },
                            label = { Text("Max Requests / Minute / IP") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = blockedInput,
                            onValueChange = { blockedInput = it },
                            label = { Text("Blocked IPs (comma separated)") },
                            minLines = 2,
                            maxLines = 4,
                            placeholder = { Text("203.0.113.10, 198.51.100.4") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                val rpm = (rpmInput.toIntOrNull() ?: 120).coerceIn(5, 5000)
                                onUpdateConfig({ it.copy(rateLimitPerMinute = rpm, blockedIpsCsv = blockedInput.trim()) }, false)
                                onNotify(savedMsg)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("ذخیره فایروال", "Save Firewall")) }
                        OutlinedButton(onClick = onResetStats) {
                            Text(tr("ریست آمار", "Reset"))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WebSocketTesterTab(onNotify: (String) -> Unit) {
    var wsUrl by remember { mutableStateOf("wss://echo.websocket.events") }
    var msgInput by remember { mutableStateOf("""{"hello":"DLS Host"}""") }
    var connected by remember { mutableStateOf(false) }
    var socketRef by remember { mutableStateOf<WebSocket?>(null) }
    val logs = remember { mutableStateListOf<String>() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val client = remember {
        OkHttpClient.Builder().readTimeout(0, TimeUnit.MILLISECONDS).build()
    }
    val disconnectedMsg = tr("قطع شد", "Disconnected")

    DisposableEffect(Unit) {
        onDispose { runCatching { socketRef?.close(1000, "Closed") } }
    }

    fun push(line: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        logs.add(0, "[$ts] $line")
        if (logs.size > 60) logs.removeAt(logs.lastIndex)
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("تستر زنده WebSocket", "Live WebSocket Tester"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = wsUrl,
                            onValueChange = { wsUrl = it },
                            label = { Text("ws:// or wss:// URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (connected) {
                                    socketRef?.close(1000, "User disconnect")
                                    socketRef = null
                                    connected = false
                                    push("DISCONNECTED")
                                    onNotify(disconnectedMsg)
                                } else {
                                    runCatching {
                                        val req = Request.Builder().url(wsUrl.trim()).build()
                                        socketRef = client.newWebSocket(req, object : WebSocketListener() {
                                            override fun onOpen(webSocket: WebSocket, response: Response) {
                                                mainHandler.post {
                                                    connected = true
                                                    push("CONNECTED (${response.code})")
                                                }
                                            }
                                            override fun onMessage(webSocket: WebSocket, text: String) {
                                                mainHandler.post {
                                                    push("← $text")
                                                }
                                            }
                                            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                                                mainHandler.post {
                                                    connected = false
                                                    socketRef = null
                                                    push("ERROR: ${t.message}")
                                                }
                                            }
                                            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                                                mainHandler.post {
                                                    connected = false
                                                    socketRef = null
                                                    push("CLOSED ($code) $reason")
                                                }
                                            }
                                        })
                                    }.onFailure { push("INVALID URL: ${it.message}") }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (connected) RedDanger else MintPrimary,
                                contentColor = OnMintPrimary
                            ),
                            modifier = Modifier.weight(1f).testTag("ws_connect_button")
                        ) { Text(if (connected) tr("قطع اتصال", "Disconnect") else tr("اتصال", "Connect")) }
                        OutlinedButton(onClick = { logs.clear() }) { Text(tr("پاک", "Clear")) }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = msgInput,
                            onValueChange = { msgInput = it },
                            label = { Text("Message / JSON") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            val ok = socketRef?.send(msgInput) == true
                            push(if (ok) "→ $msgInput" else "NOT CONNECTED")
                        },
                        enabled = connected,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("ارسال پیام", "Send Frame")) }
                }
            }
        }

        items(logs) { line ->
            Surface(color = SurfaceInput, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        line,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = when {
                            line.contains("←") -> MintPrimary
                            line.contains("→") -> BlueMetric
                            line.contains("ERROR") -> RedDanger
                            else -> TextSecondary
                        },
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun UptimeMonitorTab(
    state: ServerUiState,
    onPing: (String) -> Unit,
    onClear: () -> Unit
) {
    val defaultUrl = if (state.tunnelState.publicUrl.isNotBlank()) state.tunnelState.publicUrl else "${state.localUrl}/"
    var urlInput by remember(defaultUrl) { mutableStateOf(defaultUrl) }
    val hist = state.uptimeHistory
    val pct = if (hist.isEmpty()) 100 else ((hist.count { it.ok } * 100) / hist.size)

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.MonitorHeart, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                            Text(tr("مانیتور سلامت و آپتایم", "Uptime & Health Monitor"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                        }
                        Text("$pct%", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = if (pct >= 90) MintPrimary else AmberStatus)
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = urlInput,
                            onValueChange = { urlInput = it },
                            label = { Text("Health Check URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onPing(urlInput.trim()) },
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.weight(1f).testTag("uptime_ping_button")
                        ) { Text(tr("بررسی الان (Ping)", "Check Now")) }
                        OutlinedButton(onClick = onClear) { Text(tr("پاک", "Clear")) }
                    }
                }
            }
        }

        items(hist) { e ->
            SectionCard(cornerRadius = 12.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (e.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (e.ok) MintPrimary else RedDanger,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(e.url, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text("${e.timestamp} • ${e.latencyMs}ms • ${e.note}", style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
                    }
                    Text(e.statusCode.toString(), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = if (e.ok) MintPrimary else RedDanger)
                }
            }
        }
    }
}

@Composable
private fun GitHubAndDbExportTab(
    state: ServerUiState,
    onCloneGitHub: (String, String) -> Unit,
    onExportDbCsv: (String) -> Unit,
    onExportDbJson: () -> Unit,
    onNotify: (String) -> Unit
) {
    var repoUrl by remember { mutableStateOf("") }
    var branch by remember { mutableStateOf("main") }
    var tableInput by remember(state.selectedTable) {
        mutableStateOf(state.selectedTable ?: state.dbTables.firstOrNull()?.name.orEmpty())
    }
    val fillRepoMsg = tr("آدرس مخزن GitHub را وارد کنید", "Enter a GitHub repository URL")
    val fillTableMsg = tr("نام جدول را وارد کنید", "Enter a table name")

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("کلون / آپدیت مستقیم از GitHub", "GitHub Quick Clone / Pull"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    Text(
                        tr("سورس هر مخزن عمومی GitHub را دانلود و داخل public_html/<repo>/ استخراج می‌کند.", "Downloads any public GitHub repo archive and extracts it into public_html/<repo>/."),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = repoUrl,
                            onValueChange = { repoUrl = it },
                            label = { Text("owner/repo or https://github.com/owner/repo") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = branch,
                            onValueChange = { branch = it },
                            label = { Text("Branch (main / master)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(
                        onClick = {
                            if (repoUrl.isBlank()) onNotify(fillRepoMsg)
                            else onCloneGitHub(repoUrl.trim(), branch.trim().ifBlank { "main" })
                        },
                        enabled = !state.isGitHubBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("github_clone_button")
                    ) {
                        if (state.isGitHubBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = OnMintPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(tr("دریافت از GitHub", "Clone / Pull Repo"))
                    }
                }
            }
        }

        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("خروجی CSV و JSON از دیتابیس", "Database CSV & JSON Export"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    Text(
                        tr("دیتابیس فعال: ${state.activeDbName} • ذخیره در /public_html/backups/", "Active DB: ${state.activeDbName} • Saved to /public_html/backups/"),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (state.dbTables.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.dbTables.forEach { t ->
                                FilterChip(
                                    selected = tableInput == t.name,
                                    onClick = { tableInput = t.name },
                                    label = { Text(t.name, fontSize = 11.5.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MintContainer, selectedLabelColor = MintPrimary)
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (tableInput.isBlank()) onNotify(fillTableMsg) else onExportDbCsv(tableInput)
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("خروجی CSV جدول", "Export CSV"), maxLines = 1) }
                        Button(
                            onClick = onExportDbJson,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.weight(1f)
                        ) { Text(tr("خروجی JSON کل DB", "Export JSON"), maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtrasToggleRow(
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
