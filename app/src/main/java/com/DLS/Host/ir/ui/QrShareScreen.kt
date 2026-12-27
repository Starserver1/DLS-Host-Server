package com.DLS.Host.ir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.LocalAppPalette
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.appBackdrop
import com.DLS.Host.ir.ui.theme.tr
import com.DLS.Host.ir.utils.QrCodeEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun QrShareScreen(
    state: ServerUiState,
    onExportBackup: (android.net.Uri, String, Boolean) -> Unit,
    onImportBackup: (android.net.Uri, String, Boolean) -> Unit,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = LocalAppPalette.current

    val localhostLabel = tr("لوکال‌هاست", "Localhost")
    val lanLabel = tr("آدرس شبکه LAN", "LAN Address")
    val publicLabel = tr("لینک عمومی اینترنت", "Public HTTPS")
    val urlCopiedMsg = tr("لینک کپی شد", "URL copied")
    val activePublicUrl = if (state.tunnelState.status == com.DLS.Host.ir.data.TunnelStatus.CONNECTED) {
        state.tunnelState.publicUrl
    } else ""
    val targets = remember(
        activePublicUrl,
        state.localUrl,
        state.serverUrl,
        state.config.phpMyAdminEnabled,
        localhostLabel,
        lanLabel,
        publicLabel
    ) {
        buildList {
            if (activePublicUrl.isNotBlank()) {
                add(publicLabel to activePublicUrl)
            }
            add(localhostLabel to state.localUrl)
            if (state.serverUrl != state.localUrl) {
                add(lanLabel to state.serverUrl)
            }
            if (state.config.phpMyAdminEnabled) {
                add("phpMyAdmin" to "${state.serverUrl}/phpmyadmin")
            }
        }
    }
    var selectedTargetIndex by remember(activePublicUrl) { mutableIntStateOf(0) }
    val selectedUrl = targets.getOrNull(selectedTargetIndex)?.second ?: state.serverUrl
    val qrMatrix = remember(selectedUrl) { QrCodeEncoder.encode(selectedUrl) }

    var selectedFolder by remember { mutableStateOf(state.config.activeProjectSubdir) }
    var includeDbDump by remember { mutableStateOf(true) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onExportBackup(uri, selectedFolder, includeDbDump)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportBackup(uri, selectedFolder, includeDbDump)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .appBackdrop(palette)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("qr_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = tr("بازگشت", "Back"),
                    tint = TextPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = MintPrimary)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    tr("QR Code و بکاپ پروژه", "QR Code & Project Backup"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    tr("اشتراک‌گذاری سریع و پشتیبان‌گیری ZIP", "Quick share & ZIP backup/restore"),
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // QR Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(targets.size) { idx ->
                            val selected = selectedTargetIndex == idx
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MintPrimary else SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, if (selected) MintPrimary else SurfaceBorder, RoundedCornerShape(12.dp))
                                    .clickable { selectedTargetIndex = idx }
                            ) {
                                Text(
                                    text = targets[idx].first,
                                    color = if (selected) OnMintPrimary else TextPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Box(
                        modifier = Modifier
                            .size(224.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFE0E4E2), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(1f)
                        ) {
                            val quiet = 2
                            val totalModules = qrMatrix.size + quiet * 2
                            val cell = size.width / totalModules
                            for (y in 0 until qrMatrix.size) {
                                for (x in 0 until qrMatrix.size) {
                                    if (qrMatrix.get(x, y)) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset((x + quiet) * cell, (y + quiet) * cell),
                                            size = Size(cell + 0.5f, cell + 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = selectedUrl,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        color = MintPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (state.config.bindLan) {
                            tr("دستگاه‌های هم‌شبکه Wi-Fi می‌توانند با اسکن باز کنند.", "Devices on the same Wi-Fi can scan and open.")
                        } else {
                            tr("برای دسترسی از گوشی دیگر، LAN Binding را در تنظیمات روشن کنید.", "Enable LAN Binding in Settings for access from other devices.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("DLS Host URL", selectedUrl))
                                onNotify(urlCopiedMsg)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("qr_copy_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("کپی", "Copy"))
                        }
                        Button(
                            onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(Intent.EXTRA_TEXT, selectedUrl)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "DLS Host"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("qr_share_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("اشتراک", "Share"))
                        }
                    }
                }
            }

            // Backup & Restore Card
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = null, tint = MintPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tr("پشتیبان‌گیری و بازیابی ZIP", "ZIP Backup & Restore"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }

                    Text(
                        tr("پوشه پروژه:", "Project folder:"),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )

                    val folders = remember(state.projectFolders) {
                        listOf("") + state.projectFolders
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(folders) { folder ->
                            val isSel = selectedFolder == folder
                            val label = if (folder.isEmpty()) tr("کل public_html", "All public_html") else folder
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) MintPrimary else SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (isSel) MintPrimary else SurfaceBorder, RoundedCornerShape(10.dp))
                                    .clickable { selectedFolder = folder }
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSel) OnMintPrimary else TextPrimary,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { includeDbDump = !includeDbDump }
                            .padding(vertical = 4.dp)
                    ) {
                        Checkbox(
                            checked = includeDbDump,
                            onCheckedChange = { includeDbDump = it },
                            colors = CheckboxDefaults.colors(checkedColor = MintPrimary, checkmarkColor = OnMintPrimary)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            tr("شامل دامپ دیتابیس SQL (_database_dump.sql)", "Include SQLite DB dump (_database_dump.sql)"),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                val name = if (selectedFolder.isBlank()) "dls_host_backup_$stamp.zip"
                                else "dls_${selectedFolder.replace('/', '_')}_$stamp.zip"
                                exportLauncher.launch(name)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_zip_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("خروجی ZIP", "Export ZIP"))
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_zip_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("بازیابی ZIP", "Restore ZIP"))
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
