package com.DLS.Host.ir.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.VirtualHost
import com.DLS.Host.ir.remote.RemoteParsing
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.LocalAppPalette
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.appBackdrop
import com.DLS.Host.ir.ui.theme.tr
import java.util.UUID

@Composable
fun VirtualHostsScreen(
    state: ServerUiState,
    onAddVhost: (VirtualHost) -> Unit,
    onToggleVhost: (String, Boolean) -> Unit,
    onDeleteVhost: (String) -> Unit,
    onPreviewVhost: (String, String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalAppPalette.current
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .appBackdrop(palette)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("vhosts_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = tr("بازگشت", "Back"),
                        tint = TextPrimary
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.Dns, contentDescription = null, tint = MintPrimary)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        tr("هاست‌های مجازی (Virtual Hosts)", "Virtual Hosts"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        tr("مسیریابی چند سایت با Host و /__vhost/", "Multi-site routing via Host & /__vhost/"),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .align(Alignment.CenterHorizontally),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceCard,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(16.dp))
                    ) {
                        Text(
                            text = tr(
                                "دامنه دلخواه (مثلاً myshop.ir) را اضافه کنید. برای باز شدن در مرورگر: در تنظیمات Wi‑Fi دستگاه، پراکسی دستی را روی IP گوشی سرور (روی همین گوشی: 127.0.0.1) و پورت ${state.config.port} بگذارید و http://myshop.ir را باز کنید. برای دستگاه دیگر دسترسی شبکه محلی (LAN) باید روشن باشد. فقط HTTP است و بعد از کار، پراکسی را خاموش کنید.",
                                "Add any domain (e.g. myshop.ir). To open it in a browser, set the device Wi-Fi manual proxy to the server phone IP (same phone: 127.0.0.1), port ${state.config.port}, then visit http://myshop.ir. Other devices need LAN access on. HTTP only; turn the proxy off afterwards."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            lineHeight = 20.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (state.virtualHosts.isEmpty()) {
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
                            Icon(
                                Icons.Rounded.Language,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                tr("هنوز هاست مجازی تعریف نشده", "No virtual hosts yet"),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                tr("برای افزودن اولین دامنه لوکال دکمه + را بزنید", "Tap + to add your first local domain"),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                items(state.virtualHosts, key = { it.id }) { vh ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(SurfaceCard)
                            .border(1.dp, if (vh.enabled) MintPrimary.copy(alpha = 0.4f) else SurfaceBorder, RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "http://${vh.domain}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MintPrimary
                                )
                                Text(
                                    text = "/public_html/${vh.folder.trimStart('/')}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = vh.enabled,
                                onCheckedChange = { onToggleVhost(vh.id, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = OnMintPrimary,
                                    checkedTrackColor = MintPrimary
                                )
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (vh.phpEnabled) VhostBadge("PHP")
                            if (vh.spaFallback) VhostBadge("SPA")
                            if (vh.corsEnabled) VhostBadge("CORS")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    onPreviewVhost("http://${vh.domain}/", vh.domain)
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp), tint = MintPrimary)
                                Spacer(Modifier.width(4.dp))
                                Text(tr("باز کردن", "Preview"), color = MintPrimary)
                            }
                            IconButton(
                                onClick = { onDeleteVhost(vh.id) },
                                modifier = Modifier.testTag("delete_vhost_${vh.domain}")
                            ) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = tr("حذف", "Delete"),
                                    tint = RedDanger
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = MintPrimary,
            contentColor = OnMintPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("add_vhost_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = tr("افزودن هاست مجازی", "Add Virtual Host"))
        }
    }

    if (showAddDialog) {
        var domain by remember { mutableStateOf("") }
        var folder by remember { mutableStateOf(state.projectFolders.firstOrNull() ?: "") }
        var phpEnabled by remember { mutableStateOf(true) }
        var spaFallback by remember { mutableStateOf(false) }
        var corsEnabled by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = SurfaceSolid,
            title = { Text(tr("افزودن هاست مجازی", "New Virtual Host"), color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it.trim().lowercase() },
                        label = { Text(tr("دامنه (مثال: shop.local)", "Domain (e.g. shop.local)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        tr("پوشه پروژه:", "Project Folder:"),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    val choices = remember(state.projectFolders) { listOf("") + state.projectFolders }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(choices) { c ->
                            val sel = folder == c
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) MintPrimary else SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (sel) MintPrimary else SurfaceBorder, RoundedCornerShape(10.dp))
                                    .clickable { folder = c }
                            ) {
                                Text(
                                    text = if (c.isEmpty()) "/" else c,
                                    color = if (sel) OnMintPrimary else TextPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = phpEnabled, onCheckedChange = { phpEnabled = it }, colors = CheckboxDefaults.colors(checkedColor = MintPrimary, checkmarkColor = OnMintPrimary))
                        Text("PHP", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(8.dp))
                        Checkbox(checked = spaFallback, onCheckedChange = { spaFallback = it }, colors = CheckboxDefaults.colors(checkedColor = MintPrimary, checkmarkColor = OnMintPrimary))
                        Text("SPA", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.width(8.dp))
                        Checkbox(checked = corsEnabled, onCheckedChange = { corsEnabled = it }, colors = CheckboxDefaults.colors(checkedColor = MintPrimary, checkmarkColor = OnMintPrimary))
                        Text("CORS", color = TextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanDomain = RemoteParsing.normalizeDomain(domain)
                        if (cleanDomain.isNotEmpty()) {
                            onAddVhost(
                                VirtualHost(
                                    id = UUID.randomUUID().toString(),
                                    domain = cleanDomain,
                                    folder = folder,
                                    spaFallback = spaFallback,
                                    corsEnabled = corsEnabled,
                                    phpEnabled = phpEnabled,
                                    enabled = true
                                )
                            )
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                ) {
                    Text(tr("ذخیره", "Save"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(tr("انصراف", "Cancel"), color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun VhostBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = SurfaceElevated,
        modifier = Modifier.border(1.dp, SurfaceBorder, RoundedCornerShape(8.dp))
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
