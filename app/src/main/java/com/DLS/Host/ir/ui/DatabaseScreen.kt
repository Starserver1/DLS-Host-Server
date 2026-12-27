package com.DLS.Host.ir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.DbTableInfo
import com.DLS.Host.ir.data.OverlayScreen
import com.DLS.Host.ir.data.PackageDownloadState
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.ui.theme.LocalBottomBarPadding
import com.DLS.Host.ir.ui.theme.SurfaceSolid
import com.DLS.Host.ir.ui.theme.AmberContainer
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedContainer
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.SurfaceInput
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.isPersian
import com.DLS.Host.ir.ui.theme.localizedDigits
import com.DLS.Host.ir.ui.theme.tr

@Composable
fun DatabaseScreen(
    state: ServerUiState,
    onRefresh: () -> Unit,
    onCreateDatabase: (String) -> Unit,
    onSwitchDatabase: (String) -> Unit,
    onDropDatabase: (String) -> Unit,
    onImportSqlUri: (Uri) -> Unit,
    onSelectTable: (String) -> Unit,
    onSqlChange: (String) -> Unit,
    onRunSql: () -> Unit,
    onInsertRow: (String, Map<String, String>) -> Unit,
    onDropTable: (String) -> Unit,
    onExportSql: () -> String,
    onDownloadPackage: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeletePackage: () -> Unit,
    onOpenOverlay: (OverlayScreen) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isFa = isPersian()
    var addRowTable by remember { mutableStateOf<DbTableInfo?>(null) }
    var dropTarget by remember { mutableStateOf<String?>(null) }
    var dropDbTarget by remember { mutableStateOf<String?>(null) }
    var showCreateDbDialog by remember { mutableStateOf(false) }

    val sqlImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportSqlUri(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp + LocalBottomBarPadding.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr("مدیریت پایگاه داده", "Database Manager"), style = MaterialTheme.typography.headlineSmall, fontSize = 19.sp)
                    Text(
                        text = tr(
                            "SQLite ${state.sqliteVersion} • ${state.activeDbName} (${localizedDigits(state.dbTables.size.toString())} جدول)",
                            "SQLite ${state.sqliteVersion} • ${state.activeDbName} (${state.dbTables.size} tables)"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MintPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { sqlImportLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Outlined.UploadFile, contentDescription = "ورود فایل SQL", tint = TextPrimary)
                    }
                    IconButton(onClick = {
                        val dump = onExportSql()
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("sql_dump", dump))
                        onShowToast("خروجی SQL در کلیپ‌بورد کپی شد")
                    }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "کپی خروجی SQL", tint = TextPrimary)
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "بروزرسانی", tint = MintPrimary)
                    }
                }
            }
        }

        // Open Full Web phpMyAdmin Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable {
                        if (state.serverState != ServerState.RUNNING) {
                            onShowToast("برای ورود به phpMyAdmin وب ابتدا سرور را روشن کنید")
                        } else {
                            onOpenOverlay(
                                OverlayScreen.WebPreview(
                                    url = "${state.localUrl}/phpmyadmin",
                                    title = "phpMyAdmin لوکال"
                                )
                            )
                        }
                    }
                    .testTag("open_web_phpmyadmin_button"),
                shape = RoundedCornerShape(16.dp),
                color = MintContainer,
                border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ServiceGlyph(type = "pma", isActive = true)
                        Column {
                            Text(
                                tr("ورود به phpMyAdmin کامل تحت وب", "Open Full Web phpMyAdmin"),
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                tr(
                                    "مرور، ویرایش، جستجو، ساختار، Import/Export و تم کلاسیک",
                                    "Browse, edit, search, structure, Import/Export & classic UI"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                fontSize = 10.5.sp
                            )
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    "${state.localUrl}/phpmyadmin",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MintPrimary
                                )
                            }
                        }
                    }
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // WAMP Default Credentials + Official phpMyAdmin 5.2.3 Real Downloader
        item {
            val pkg = state.pmaPackage
            SectionCard(cornerRadius = 16.dp) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Default WAMP login pill row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "اطلاعات ورود پیش‌فرض (WAMP)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Text(
                                text = if (state.config.dbAdminRequireLogin) "ورود فعال" else "بدون لاگین",
                                style = MaterialTheme.typography.labelSmall,
                                color = MintPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceInput,
                                border = BorderStroke(1.dp, SurfaceBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "User: ${state.config.dbAdminUser}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = MintPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceInput,
                                border = BorderStroke(1.dp, SurfaceBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = if (state.config.dbAdminPassword.isEmpty()) "Pass: (empty)" else "Pass: ••••••",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    // Official phpMyAdmin Package Downloader
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceInput,
                        border = BorderStroke(1.dp, SurfaceBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "بسته رسمی phpMyAdmin ${pkg.version}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = when (pkg.state) {
                                            PackageDownloadState.IDLE -> "دانلود از GitHub رسمی (phpmyadmin/phpmyadmin) + آینه files.phpmyadmin.net (~۱۵.۷ MB)"
                                            PackageDownloadState.DOWNLOADING -> "در حال دانلود: ${formatBytes(pkg.bytesDownloaded)} / ${formatBytes(pkg.totalBytes)} (${pkg.speedKbps} KB/s)"
                                            PackageDownloadState.EXTRACTING -> "در حال استخراج فایل‌ها و تنظیم config.inc.php..."
                                            PackageDownloadState.INSTALLED -> "نصب‌شده • ${toPersianDigits(pkg.extractedFilesCount.toString())} فایل (${formatBytes(pkg.diskSizeBytes)})"
                                            PackageDownloadState.ERROR -> pkg.errorMessage ?: "خطا در دانلود"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when (pkg.state) {
                                            PackageDownloadState.INSTALLED -> MintPrimary
                                            PackageDownloadState.ERROR -> RedDanger
                                            PackageDownloadState.DOWNLOADING, PackageDownloadState.EXTRACTING -> AmberStatus
                                            else -> TextSecondary
                                        }
                                    )
                                }
                                if (pkg.state == PackageDownloadState.INSTALLED) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(20.dp))
                                }
                            }

                            if (pkg.state == PackageDownloadState.DOWNLOADING || pkg.state == PackageDownloadState.EXTRACTING) {
                                val progress = if (pkg.totalBytes > 0L) (pkg.bytesDownloaded.toFloat() / pkg.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                                LinearProgressIndicator(
                                    progress = { if (pkg.state == PackageDownloadState.EXTRACTING) 1f else progress },
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)),
                                    color = MintPrimary,
                                    trackColor = SurfaceElevated
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                when (pkg.state) {
                                    PackageDownloadState.DOWNLOADING, PackageDownloadState.EXTRACTING -> {
                                        Button(
                                            onClick = onCancelDownload,
                                            colors = ButtonDefaults.buttonColors(containerColor = RedContainer, contentColor = RedDanger),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("لغو دانلود")
                                        }
                                    }
                                    PackageDownloadState.INSTALLED -> {
                                        Button(
                                            onClick = onDownloadPackage,
                                            colors = ButtonDefaults.buttonColors(containerColor = SurfaceElevated, contentColor = TextPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("بروزرسانی بسته")
                                        }
                                        Button(
                                            onClick = onDeletePackage,
                                            colors = ButtonDefaults.buttonColors(containerColor = RedContainer, contentColor = RedDanger),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("حذف")
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = onDownloadPackage,
                                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                                            modifier = Modifier.height(48.dp).testTag("download_pma_package_button")
                                        ) {
                                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("دانلود بسته رسمی phpMyAdmin", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Honest technical transparency note
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = AmberContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, AmberStatus.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = AmberStatus,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "بسته رسمی phpMyAdmin 5.2.3 مستقیماً از گیت‌هاب رسمی (phpmyadmin/phpmyadmin) دانلود و همراه config.inc.php ذخیره می‌شود و داخل تب «وضعیت» کنسول وب قابل مشاهده است. کنسول زنده /phpmyadmin نیز با لایه سازگاری MySQL (پشتیبانی از SHOW، DESCRIBE، USE، CREATE TABLE/DATABASE و ایمپورت دامپ‌های MySQL) روی موتور واقعی SQLite 3 اجرا می‌شود.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary.copy(alpha = 0.9f),
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Multi-Database Switcher & Creator
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr(
                        "پایگاه‌های داده (${localizedDigits(state.databases.size.toString())})",
                        "Databases (${state.databases.size})"
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                TextButton(onClick = { showCreateDbDialog = true }, modifier = Modifier.testTag("create_db_button")) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = MintPrimary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("دیتابیس جدید", "New DB"), color = MintPrimary, fontSize = 12.sp)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.databases.forEach { dbInfo ->
                    FilterChip(
                        selected = dbInfo.isActive,
                        onClick = { if (!dbInfo.isActive) onSwitchDatabase(dbInfo.name) },
                        label = {
                            Text(
                                "${dbInfo.name} (${dbInfo.tableCount}t • ${formatBytes(dbInfo.sizeBytes)})",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.5.sp
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Outlined.Storage, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        trailingIcon = if (dbInfo.name != "wamp_local") {
                            {
                                Icon(
                                    Icons.Outlined.Delete,
                                    contentDescription = "حذف دیتابیس",
                                    tint = RedDanger,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { dropDbTarget = dbInfo.name }
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MintContainer,
                            selectedLabelColor = MintPrimary,
                            selectedLeadingIconColor = MintPrimary
                        )
                    )
                }
            }
        }

        // Tables Horizontal Selector
        item {
            Text(tr("جدول‌های دیتابیس فعال", "Active Database Tables"), style = MaterialTheme.typography.titleSmall, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            if (state.dbTables.isEmpty()) {
                SectionCard(cornerRadius = 14.dp) {
                    Text(
                        text = "هنوز جدولی در ${state.activeDbName} ساخته نشده است. از کنسول SQL یا phpMyAdmin وب جدول بسازید.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.dbTables.forEach { table ->
                        val selected = table.name == state.selectedTable
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTable(table.name) },
                            label = {
                                Text("${table.name} (${table.rowCount})", fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                            },
                            leadingIcon = { Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MintContainer,
                                selectedLabelColor = MintPrimary,
                                selectedLeadingIconColor = MintPrimary
                            )
                        )
                    }
                }
            }
        }

        // Selected Table Quick Controls
        val activeTable = state.dbTables.firstOrNull { it.name == state.selectedTable }
        if (activeTable != null) {
            item {
                SectionCard(cornerRadius = 16.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeTable.name,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MintPrimary
                            )
                            Text(
                                text = activeTable.columns.joinToString(" • ") { "${it.name}:${it.type}" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            IconButton(onClick = { addRowTable = activeTable }) {
                                Icon(Icons.Outlined.Add, contentDescription = "افزودن ردیف", tint = MintPrimary)
                            }
                            IconButton(onClick = { dropTarget = activeTable.name }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "حذف جدول", tint = RedDanger)
                            }
                        }
                    }
                }
            }
        }

        // SQL Console
        item {
            SectionCard(cornerRadius = 18.dp) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(tr("کنسول SQL", "SQL Console"), style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = state.sqlInput,
                            onValueChange = onSqlChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .testTag("sql_input_field"),
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 13.sp,
                                color = MintPrimary
                            ),
                            placeholder = { Text("SELECT * FROM projects;", fontFamily = JetBrainsMonoFontFamily) }
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onRunSql,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("run_sql_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(tr("اجرای کوئری", "Run Query"), fontWeight = FontWeight.Bold)
                        }
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    onSqlChange("CREATE TABLE IF NOT EXISTS products (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, price INTEGER DEFAULT 0);")
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = SurfaceElevated,
                            border = BorderStroke(1.dp, SurfaceBorder)
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                                Text("نمونه CREATE", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        // Query Result Table
        state.sqlResult?.let { result ->
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (result.isError) RedContainer else MintContainer,
                    border = BorderStroke(1.dp, if (result.isError) RedDanger.copy(alpha = 0.35f) else MintPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = result.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (result.isError) RedDanger else MintPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (result.columns.isNotEmpty()) {
                item {
                    SectionCard(cornerRadius = 16.dp) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(SurfaceInput)
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    result.columns.forEach { col ->
                                        Text(
                                            text = col,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = MintPrimary,
                                            modifier = Modifier.width(120.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                result.rows.forEach { row ->
                                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        row.forEach { cell ->
                                            Text(
                                                text = cell,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 12.sp,
                                                color = TextPrimary,
                                                modifier = Modifier.width(120.dp),
                                                maxLines = 2,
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
        }
    }

    if (showCreateDbDialog) {
        var newDbName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDbDialog = false },
            containerColor = SurfaceSolid,
            title = { Text("ساخت پایگاه داده جدید") },
            text = {
                OutlinedTextField(
                    value = newDbName,
                    onValueChange = { newDbName = it },
                    label = { Text("نام دیتابیس (انگلیسی، مثل shop_db)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCreateDbDialog = false
                        onCreateDatabase(newDbName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                ) { Text("ساختن") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDbDialog = false }) { Text("انصراف") }
            }
        )
    }

    dropDbTarget?.let { dbName ->
        AlertDialog(
            onDismissRequest = { dropDbTarget = null },
            containerColor = SurfaceSolid,
            title = { Text("حذف دیتابیس $dbName؟") },
            text = { Text("فایل پایگاه داده و همه جدول‌های داخل آن برای همیشه حذف می‌شوند.") },
            confirmButton = {
                Button(
                    onClick = {
                        dropDbTarget = null
                        onDropDatabase(dbName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger, contentColor = Color.Black)
                ) { Text("حذف کامل") }
            },
            dismissButton = {
                TextButton(onClick = { dropDbTarget = null }) { Text("انصراف") }
            }
        )
    }

    addRowTable?.let { tbl ->
        val editableCols = tbl.columns.filter { !it.isPrimaryKey }
        val inputs = remember(tbl.name) { mutableStateMapOf<String, String>() }
        AlertDialog(
            onDismissRequest = { addRowTable = null },
            containerColor = SurfaceSolid,
            title = { Text("افزودن ردیف به ${tbl.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    editableCols.forEach { col ->
                        OutlinedTextField(
                            value = inputs[col.name] ?: "",
                            onValueChange = { inputs[col.name] = it },
                            label = { Text("${col.name} (${col.type})") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        addRowTable = null
                        onInsertRow(tbl.name, inputs.toMap())
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                ) { Text("ثبت") }
            },
            dismissButton = {
                TextButton(onClick = { addRowTable = null }) { Text("انصراف") }
            }
        )
    }

    dropTarget?.let { tblName ->
        AlertDialog(
            onDismissRequest = { dropTarget = null },
            containerColor = SurfaceSolid,
            title = { Text("حذف جدول $tblName؟") },
            text = { Text("تمام داده‌های این جدول برای همیشه حذف خواهند شد.") },
            confirmButton = {
                Button(
                    onClick = {
                        dropTarget = null
                        onDropTable(tblName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger, contentColor = Color.Black)
                ) { Text("حذف جدول") }
            },
            dismissButton = {
                TextButton(onClick = { dropTarget = null }) { Text("انصراف") }
            }
        )
    }
}
