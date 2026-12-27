package com.DLS.Host.ir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.DLS.Host.ir.data.TunnelStatus
import com.DLS.Host.ir.server.PublicTunnelManager
import com.DLS.Host.ir.ui.theme.AmberStatus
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
import com.DLS.Host.ir.ui.theme.tr
import java.util.Locale

@Composable
fun PublicTunnelScreen(
    state: ServerUiState,
    onStartTunnel: (subdomain: String, tunnelHost: String, targetVhostDomain: String) -> Unit,
    onStopTunnel: () -> Unit,
    onRefreshPassword: () -> Unit,
    onOpenQrShare: () -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val tunnel = state.tunnelState

    var subdomainInput by remember(tunnel.requestedSubdomain) { mutableStateOf(tunnel.requestedSubdomain) }
    var tunnelHostInput by remember(tunnel.tunnelHost) { mutableStateOf(tunnel.tunnelHost.ifBlank { "localtunnel.me" }) }
    var selectedVhost by remember(tunnel.targetVhostDomain) { mutableStateOf(tunnel.targetVhostDomain) }
    var showAdvanced by remember { mutableStateOf(false) }

    val sanitizedPreview = remember(subdomainInput) { PublicTunnelManager.sanitizeSubdomain(subdomainInput) }
    val previewUrl = remember(sanitizedPreview, tunnelHostInput) {
        val cleanHost = tunnelHostInput.trim().removePrefix("https://").removePrefix("http://")
            .substringBefore('/').ifBlank { "localtunnel.me" }
        val suffix = if (cleanHost.equals("localtunnel.me", ignoreCase = true)) "loca.lt" else cleanHost
        if (sanitizedPreview.isNotEmpty()) "https://$sanitizedPreview.$suffix" else "https://<auto>.$suffix"
    }

    val isConnected = tunnel.status == TunnelStatus.CONNECTED
    val isConnecting = tunnel.status == TunnelStatus.CONNECTING
    val isError = tunnel.status == TunnelStatus.ERROR

    val copiedLinkMsg = tr("لینک عمومی کپی شد", "Public URL copied")
    val copiedPassMsg = tr("رمز عبور تونل (IP عمومی) کپی شد", "Tunnel password (Public IP) copied")
    val noBrowserMsg = tr("مرورگر سیستم در دسترس نیست", "No browser app found")
    val shareTitle = tr("اشتراک لینک سایت", "Share public link")
    val defaultSiteLabel = tr("سایت اصلی", "Main site")

    val statusColor = when (tunnel.status) {
        TunnelStatus.CONNECTED -> MintPrimary
        TunnelStatus.CONNECTING -> AmberStatus
        TunnelStatus.ERROR -> RedDanger
        TunnelStatus.STOPPED -> TextSecondary
    }
    val statusLabel = when (tunnel.status) {
        TunnelStatus.CONNECTED -> tr("آنلاین در اینترنت", "Live on Internet")
        TunnelStatus.CONNECTING -> tr("در حال اتصال...", "Connecting...")
        TunnelStatus.ERROR -> tr("خطا در اتصال", "Connection Error")
        TunnelStatus.STOPPED -> tr("آفلاین (متوقف)", "Offline (Stopped)")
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
                modifier = Modifier.testTag("tunnel_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = tr("بازگشت", "Back"),
                    tint = TextPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.Public, contentDescription = null, tint = MintPrimary)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    tr("لینک عمومی اینترنت", "Public Internet Tunnel"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    tr("اشتراک سایت لوکال با ساب‌دامین دلخواه", "Share local site with a custom subdomain"),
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Status Hero Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceCard)
                        .border(
                            1.dp,
                            if (isConnected) MintPrimary.copy(alpha = 0.5f) else SurfaceBorder,
                            RoundedCornerShape(22.dp)
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isConnected) MintPrimary else TextPrimary
                            )
                        }
                        if (isConnected) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MintContainer
                            ) {
                                Text(
                                    text = "HTTPS",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MintPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Active URL or Preview URL box
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, if (isConnected) MintPrimary.copy(alpha = 0.35f) else SurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Link,
                                contentDescription = null,
                                tint = if (isConnected) MintPrimary else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isConnected && tunnel.publicUrl.isNotBlank()) tunnel.publicUrl else previewUrl,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isConnected) MintPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (isError && !tunnel.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RedDanger.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, RedDanger.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = tunnel.errorMessage,
                                color = RedDanger,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    // Actions when live
                    AnimatedVisibility(visible = isConnected && tunnel.publicUrl.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("Public URL", tunnel.publicUrl))
                                        onNotify(copiedLinkMsg)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tunnel_copy_url_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(tr("کپی", "Copy"), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            putExtra(Intent.EXTRA_TEXT, tunnel.publicUrl)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(send, shareTitle))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tunnel_share_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(tr("اشتراک", "Share"), maxLines = 1)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(tunnel.publicUrl)))
                                        }.onFailure { onNotify(noBrowserMsg) }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tunnel_open_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(tr("باز کردن", "Open"), maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenQrShare,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("tunnel_qr_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("QR Code", maxLines = 1)
                                }
                            }
                        }
                    }

                    // Live Stats
                    if (isConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TunnelStatChip(
                                label = tr("سوکت فعال", "Sockets"),
                                value = tunnel.activeSockets.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            TunnelStatChip(
                                label = tr("بازدید", "Requests"),
                                value = tunnel.totalConnections.toString(),
                                modifier = Modifier.weight(1f)
                            )
                            TunnelStatChip(
                                label = tr("حجم داده", "Traffic"),
                                value = formatTunnelBytes(tunnel.bytesTransferred),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Subdomain & Target Configuration Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        tr("انتخاب نام آدرس عمومی (ساب‌دامین)", "Choose Custom Subdomain"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )

                    OutlinedTextField(
                        value = subdomainInput,
                        onValueChange = { subdomainInput = it.lowercase() },
                        enabled = !isConnected && !isConnecting,
                        singleLine = true,
                        label = {
                            Text(tr("نام دلخواه انگلیسی (خالی = تصادفی)", "Custom name (empty = random)"))
                        },
                        placeholder = { Text("my-test-shop", fontFamily = JetBrainsMonoFontFamily) },
                        supportingText = {
                            Text(
                                text = tr("پیش‌نمایش: $previewUrl", "Preview: $previewUrl"),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp,
                                color = MintPrimary
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tunnel_subdomain_input")
                    )

                    // Optional VirtualHost selector
                    val enabledVhosts = remember(state.virtualHosts) {
                        state.virtualHosts.filter { it.enabled }
                    }
                    if (enabledVhosts.isNotEmpty()) {
                        Text(
                            tr("پروژه مقصد:", "Target site:"),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                val sel = selectedVhost.isBlank()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) MintPrimary else SurfaceElevated,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, if (sel) MintPrimary else SurfaceBorder, RoundedCornerShape(10.dp))
                                        .clickable(enabled = !isConnected && !isConnecting) { selectedVhost = "" }
                                ) {
                                    Text(
                                        text = defaultSiteLabel,
                                        color = if (sel) OnMintPrimary else TextPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                            items(enabledVhosts, key = { it.id }) { vh ->
                                val sel = selectedVhost == vh.domain
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) MintPrimary else SurfaceElevated,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, if (sel) MintPrimary else SurfaceBorder, RoundedCornerShape(10.dp))
                                        .clickable(enabled = !isConnected && !isConnecting) { selectedVhost = vh.domain }
                                ) {
                                    Text(
                                        text = vh.domain,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = if (sel) OnMintPrimary else TextPrimary,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Advanced self-hosted tunnel server toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            tr("سرور تونل سفارشی (پیشرفته)", "Custom tunnel host (Advanced)"),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Icon(
                            if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        OutlinedTextField(
                            value = tunnelHostInput,
                            onValueChange = { tunnelHostInput = it.trim() },
                            enabled = !isConnected && !isConnecting,
                            singleLine = true,
                            label = { Text(tr("آدرس سرور localtunnel", "localtunnel server host")) },
                            placeholder = { Text("localtunnel.me", fontFamily = JetBrainsMonoFontFamily) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tunnel_host_input")
                        )
                    }

                    // Primary Start / Stop CTA
                    if (isConnected || isConnecting) {
                        Button(
                            onClick = onStopTunnel,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("tunnel_stop_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RedDanger,
                                contentColor = Color.White
                            )
                        ) {
                            if (isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(tr("لغو اتصال", "Cancel"))
                            } else {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tr("قطع لینک عمومی", "Stop Public Tunnel"))
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                onStartTunnel(subdomainInput, tunnelHostInput, selectedVhost)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("tunnel_start_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintPrimary,
                                contentColor = OnMintPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                tr("انتشار در اینترنت (شروع تونل)", "Go Live on Internet"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Visitor Password (Public IP) Card for loca.lt splash page
            if (isConnected) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = AmberStatus, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    tr("رمز ورود بازدیدکنندگان (Tunnel Password)", "Visitor Tunnel Password (Public IP)"),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            }
                            IconButton(
                                onClick = onRefreshPassword,
                                modifier = Modifier.testTag("tunnel_refresh_pass_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = tr("بروزرسانی", "Refresh"),
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = tr(
                                "سرویس رایگان loca.lt در اولین بازدید یک صفحه تأیید امنیتی نمایش می‌دهد. دوستانتان این IP را وارد کنند تا وارد سایت شوند:",
                                "Free loca.lt shows a one-time security page to visitors. Share this public IP so friends can proceed:"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            lineHeight = 19.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tunnel.tunnelPassword.ifBlank { tr("در حال دریافت...", "Fetching...") },
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (tunnel.tunnelPassword.isNotBlank()) MintPrimary else TextSecondary
                            )
                            IconButton(
                                enabled = tunnel.tunnelPassword.isNotBlank(),
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Tunnel Password", tunnel.tunnelPassword))
                                    onNotify(copiedPassMsg)
                                },
                                modifier = Modifier.testTag("tunnel_copy_pass_button")
                            ) {
                                Icon(
                                    Icons.Rounded.ContentCopy,
                                    contentDescription = tr("کپی رمز", "Copy password"),
                                    tint = if (tunnel.tunnelPassword.isNotBlank()) MintPrimary else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Honest Explanation Card (Domains & Google Search)
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tr("نکته فنی درباره دامنه و جستجوی گوگل", "Note on Custom Domains & Google Search"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = tr(
                            "• ثبت دامنه غیرموجود (مثل .com یا .ir) روی اینترنت جهانی و ایندکس شدن فوری در گوگل از داخل گوشی امکان‌پذیر نیست (نیازمند خرید دامنه، سرور دائمی و Google Search Console است).\n" +
                                "• با این ابزار می‌توانید هر نام آزاد زیرمجموعه .loca.lt را انتخاب کنید تا تا وقتی گوشی به اینترنت وصل است (و ترجیحاً «اجرا در پس‌زمینه» روشن باشد)، سایت شما از سراسر دنیا با HTTPS در دسترس دوستان باشد.",
                            "• Registering an unowned root domain (like .com/.ir) globally or forcing instant Google Search indexing from a phone is not technically possible (it requires a registered domain, persistent host, and Google Search Console).\n" +
                                "• With this real HTTPS tunnel, any available *.loca.lt link goes live worldwide immediately while your phone is online — ideal for public testing and sharing with friends."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun TunnelStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceElevated)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1
        )
    }
}

private fun formatTunnelBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}
