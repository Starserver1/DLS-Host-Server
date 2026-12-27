package com.DLS.Host.ir.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.ProxyRule
import com.DLS.Host.ir.data.ServerConfig
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.BlueMetric
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceDivider
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.tr
import java.util.Locale

@Composable
fun ProToolsScreen(
    state: ServerUiState,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onSaveHtaccess: (String) -> Unit,
    onAddProxyRule: (String, String, Boolean) -> Unit,
    onToggleProxyRule: (String) -> Unit,
    onDeleteProxyRule: (String) -> Unit,
    onRunBenchmark: (String, Int, Int) -> Unit,
    onRunAudit: () -> Unit,
    onGenerateSeoFile: (String) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("pro_tools_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("بازگشت", "Back"), tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    tr("ابزارهای حرفه‌ای سرور و امنیت", "Pro Server & Security Tools"),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tr(".htaccess، قفل سایت، Reverse Proxy، بنچمارک و اسکنر سئو", ".htaccess, Basic Auth, Proxy, Benchmark & SEO Audit"),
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
                0 to tr(".htaccess و قفل سایت", ".htaccess & Auth"),
                1 to tr("پروکسی معکوس (Proxy)", "Reverse Proxy"),
                2 to tr("تست سرعت (Benchmark)", "Benchmark"),
                3 to tr("امنیت و سئو", "Security & SEO")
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
                    modifier = Modifier.testTag("pro_tab_$idx")
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (selectedTab) {
            0 -> HtaccessAndSecurityTab(state, onUpdateConfig, onSaveHtaccess, onNotify)
            1 -> ReverseProxyTab(state.proxyRules, onAddProxyRule, onToggleProxyRule, onDeleteProxyRule, onNotify)
            2 -> BenchmarkTab(state, onRunBenchmark)
            3 -> SecuritySeoAuditTab(state, onRunAudit, onGenerateSeoFile)
        }
    }
}

@Composable
private fun HtaccessAndSecurityTab(
    state: ServerUiState,
    onUpdateConfig: ((ServerConfig) -> ServerConfig, Boolean) -> Unit,
    onSaveHtaccess: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val cfg = state.config
    var htText by remember(state.activeProjectHtaccessRaw) { mutableStateOf(state.activeProjectHtaccessRaw) }
    var authUser by remember(cfg.httpBasicAuthUser) { mutableStateOf(cfg.httpBasicAuthUser) }
    var authPass by remember(cfg.httpBasicAuthPassword) { mutableStateOf(cfg.httpBasicAuthPassword) }
    val savedMsg = tr("تنظیمات قفل سایت ذخیره شد", "Basic Auth saved")

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("سپر امنیتی و قفل رمز سایت", "Security Shield & Basic Auth"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    ProToggleRow(
                        title = tr("مسدودسازی فایل‌های حساس", "Block Sensitive Files"),
                        subtitle = tr("جلوگیری از دانلود .env و .htaccess و دیتابیس‌ها از وب", "Block .env, .htaccess, .git, *.sqlite, *.db"),
                        checked = cfg.blockSensitiveFiles,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(blockSensitiveFiles = v) }, false) }
                    )
                    HorizontalDivider(color = SurfaceDivider)
                    ProToggleRow(
                        title = tr("قفل HTTP Basic Auth روی کل سایت", "Password-Protect Site (Basic Auth)"),
                        subtitle = tr("مناسب هنگام اشتراک‌گذاری لینک تست با مشتریان یا دوستان", "Require browser login on public staging URL"),
                        checked = cfg.httpBasicAuthEnabled,
                        onCheckedChange = { v -> onUpdateConfig({ it.copy(httpBasicAuthEnabled = v) }, false) }
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = authUser,
                                onValueChange = { authUser = it },
                                label = { Text("User") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = authPass,
                                onValueChange = { authPass = it },
                                label = { Text("Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onUpdateConfig({ it.copy(httpBasicAuthUser = authUser.ifBlank { "demo" }, httpBasicAuthPassword = authPass) }, false)
                            onNotify(savedMsg)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("ذخیره تنظیمات Basic Auth", "Save Basic Auth")) }
                }
            }
        }

        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("ویرایشگر زنده .htaccess", "Live .htaccess Rules Engine"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    Text(
                        tr("پشتیبانی واقعی از ErrorDocument، Redirect، RewriteRule، Header set، Options -Indexes و Deny from all", "Supports ErrorDocument, Redirect, RewriteRule, Header set, Options -Indexes & Deny from all"),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(onClick = {
                            htText = (htText.trimEnd() + "\nOptions -Indexes\nErrorDocument 404 /404.html\n").trimStart()
                        }) { Text("No-Index + 404", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            htText = (htText.trimEnd() + "\nHeader set X-Frame-Options \"SAMEORIGIN\"\nHeader set X-Content-Type-Options \"nosniff\"\n").trimStart()
                        }) { Text("Security Headers", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            htText = (htText.trimEnd() + "\nRedirect 301 /old /index.html\nRewriteRule ^home$ /index.html [L]\n").trimStart()
                        }) { Text("Redirect / Rewrite", fontSize = 11.sp) }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = htText,
                            onValueChange = { htText = it },
                            label = { Text(".htaccess") },
                            minLines = 6,
                            maxLines = 12,
                            modifier = Modifier.fillMaxWidth().testTag("htaccess_editor_input"),
                            placeholder = { Text("Options -Indexes\nErrorDocument 404 /404.html") }
                        )
                    }
                    Button(
                        onClick = { onSaveHtaccess(htText) },
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("htaccess_save_button")
                    ) { Text(tr("ذخیره و اعمال .htaccess", "Save & Apply .htaccess")) }
                }
            }
        }
    }
}

@Composable
private fun ReverseProxyTab(
    rules: List<ProxyRule>,
    onAdd: (String, String, Boolean) -> Unit,
    onToggle: (String) -> Unit,
    onDelete: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    var prefix by remember { mutableStateOf("/api") }
    var target by remember { mutableStateOf("https://jsonplaceholder.typicode.com") }
    var strip by remember { mutableStateOf(true) }
    val fillMsg = tr("مسیر و آدرس مقصد را وارد کنید", "Enter path prefix and target URL")

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("افزودن قانون Reverse Proxy", "Add Reverse Proxy Rule"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    Text(
                        tr("درخواست‌های یک مسیر (مثلاً /api) را بدون مشکل CORS به بک‌اند لوکال یا API خارجی هدایت کنید.", "Forward requests (e.g. /api) to another local port or remote HTTPS API with zero CORS issues."),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = prefix,
                            onValueChange = { prefix = it },
                            label = { Text("Path Prefix (e.g. /api)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = target,
                            onValueChange = { target = it },
                            label = { Text("Target Base URL (https://... or http://127.0.0.1:5000)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    ProToggleRow(
                        title = tr("حذف پیشوند مسیر (Strip Prefix)", "Strip Path Prefix"),
                        subtitle = tr("مثلاً /api/users به /users در مقصد ارسال شود", "Forward /api/users as /users to target"),
                        checked = strip,
                        onCheckedChange = { strip = it }
                    )
                    Button(
                        onClick = {
                            if (prefix.isBlank() || target.isBlank()) onNotify(fillMsg)
                            else onAdd(prefix.trim(), target.trim(), strip)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("proxy_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(tr("افزودن Proxy", "Add Proxy Rule"))
                    }
                }
            }
        }

        if (rules.isEmpty()) {
            item {
                SectionCard {
                    Text(
                        tr("هنوز قانونی تعریف نشده است.", "No reverse proxy rules configured yet."),
                        modifier = Modifier.padding(18.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                SectionCard(cornerRadius = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "${rule.pathPrefix}  →  ${rule.targetBaseUrl}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = if (rule.enabled) MintPrimary else TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                if (rule.stripPrefix) tr("پیشوند حذف می‌شود", "Strip prefix ON")
                                else tr("پیشوند حفظ می‌شود", "Keep prefix"),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { onToggle(rule.id) })
                        IconButton(onClick = { onDelete(rule.id) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = tr("حذف", "Delete"), tint = RedDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BenchmarkTab(
    state: ServerUiState,
    onRunBenchmark: (String, Int, Int) -> Unit
) {
    var url by remember(state.localUrl) { mutableStateOf("${state.localUrl}/") }
    var reqCount by remember { mutableStateOf("40") }
    var conc by remember { mutableStateOf("8") }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Speed, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("تست فشار و سرعت سرور (HTTP Benchmark)", "HTTP Load Benchmark"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("Target URL") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = reqCount,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) reqCount = it },
                                label = { Text("Requests (1-300)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = conc,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 2) conc = it },
                                label = { Text("Concurrency (1-24)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onRunBenchmark(
                                url.trim(),
                                (reqCount.toIntOrNull() ?: 40).coerceIn(1, 300),
                                (conc.toIntOrNull() ?: 8).coerceIn(1, 24)
                            )
                        },
                        enabled = !state.isBenchmarkRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("benchmark_run_button")
                    ) {
                        if (state.isBenchmarkRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = OnMintPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(tr("شروع بنچمارک واقعی", "Run Live Benchmark"))
                    }
                }
            }
        }

        state.benchmarkReport?.let { rep ->
            item {
                SectionCard(cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(tr("نتیجه واقعی بنچمارک", "Benchmark Results"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Req/sec", color = TextSecondary)
                                Text(String.format(Locale.US, "%.1f req/s", rep.requestsPerSec), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = MintPrimary)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Avg / P95 / Max", color = TextSecondary)
                                Text(
                                    String.format(Locale.US, "%.1f / %d / %d ms", rep.avgLatencyMs, rep.p95LatencyMs, rep.maxLatencyMs),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = TextPrimary
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Success / Errors", color = TextSecondary)
                                Text(
                                    "${rep.successCount} OK • ${rep.errorCount} ERR",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = if (rep.errorCount > 0) AmberStatus else MintPrimary
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total Time / Data", color = TextSecondary)
                                Text("${rep.durationMs} ms • ${rep.totalBytes / 1024} KB", fontFamily = JetBrainsMonoFontFamily, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecuritySeoAuditTab(
    state: ServerUiState,
    onRunAudit: () -> Unit,
    onGenerateSeoFile: (String) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Build, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Text(tr("اسکنر امنیت و سئو + سازنده خودکار", "Security/SEO Scanner & Generators"), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                    }
                    Button(
                        onClick = onRunAudit,
                        enabled = !state.isAuditRunning,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                        modifier = Modifier.fillMaxWidth().testTag("seo_audit_run_button")
                    ) {
                        if (state.isAuditRunning) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = OnMintPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(tr("اسکن فایل‌های پروژه فعال", "Scan Active Project"))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onGenerateSeoFile("robots") }, modifier = Modifier.weight(1f)) {
                            Text("robots.txt", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(onClick = { onGenerateSeoFile("sitemap") }, modifier = Modifier.weight(1f)) {
                            Text("sitemap.xml", fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(onClick = { onGenerateSeoFile("404") }, modifier = Modifier.weight(1f)) {
                            Text("404.html", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        state.auditReport?.let { rep ->
            item {
                SectionCard(cornerRadius = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(tr("امتیاز سلامت پروژه", "Project Health Score"), style = MaterialTheme.typography.titleSmall)
                            Text(tr("${rep.scannedFiles} فایل بررسی شد", "${rep.scannedFiles} files scanned"), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (rep.score >= 80) MintContainer else AmberStatus.copy(alpha = 0.18f)
                        ) {
                            Text(
                                "${rep.score}/100",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = if (rep.score >= 80) MintPrimary else AmberStatus,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            items(rep.findings) { f ->
                val (icon, color) = when (f.severity) {
                    "OK" -> Icons.Rounded.CheckCircle to MintPrimary
                    "HIGH" -> Icons.Rounded.ErrorOutline to RedDanger
                    else -> Icons.Rounded.WarningAmber to AmberStatus
                }
                SectionCard(cornerRadius = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(f.title, fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 13.sp)
                            Text(f.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProToggleRow(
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
