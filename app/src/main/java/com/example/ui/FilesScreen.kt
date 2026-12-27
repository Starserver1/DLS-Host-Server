package com.example.ui

import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OverlayScreen
import com.example.data.ServerState
import com.example.data.WebFileItem
import com.example.ui.theme.LocalBottomBarPadding
import com.example.ui.theme.iosGlass
import com.example.ui.theme.SurfaceSolid
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.BlueMetric
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.OnMintPrimary
import com.example.ui.theme.PurpleTag
import com.example.ui.theme.RedDanger
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.isPersian
import com.example.ui.theme.localizedDigits
import com.example.ui.theme.tr

@Composable
fun FilesScreen(
    state: ServerUiState,
    onNavigateDir: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onCreateFile: (String, String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onImportUris: (List<android.net.Uri>) -> Unit,
    onSetActiveProject: (String) -> Unit,
    onRunScript: (String) -> Unit,
    onCompressZip: (String) -> Unit = {},
    onExtractZip: (String) -> Unit = {},
    onSetFileClipboard: (List<String>, Boolean) -> Unit = { _, _ -> },
    onPasteClipboard: () -> Unit = {},
    onZipSelection: (List<String>) -> Unit = {},
    onExtractSelection: (List<String>) -> Unit = {},
    onDeleteSelection: (List<String>) -> Unit = {},
    onOpenOverlay: (OverlayScreen) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFa = isPersian()
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WebFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<WebFileItem?>(null) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var confirmDeleteSelection by remember { mutableStateOf(false) }

    // با تغییر پوشه یا حذف موارد، انتخاب‌های نامعتبر پاک می‌شوند
    LaunchedEffect(state.currentDirRelative) { selected = emptySet() }
    LaunchedEffect(state.files) {
        val existing = state.files.map { it.relativePath }.toSet()
        selected = selected.filterTo(mutableSetOf()) { it in existing }
    }
    BackHandler(enabled = selected.isNotEmpty()) { selected = emptySet() }

    val safImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportUris(uris)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(tr("مدیریت فایل‌ها و پروژه‌ها", "Files & Projects"), style = MaterialTheme.typography.headlineSmall, fontSize = 19.sp)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = "/public_html${if (state.currentDirRelative.isEmpty()) "" else "/${state.currentDirRelative}"}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.5.sp,
                        color = MintPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (state.currentDirRelative.isNotEmpty()) {
                IconButton(onClick = onNavigateUp, modifier = Modifier.testTag("files_up_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "پوشه قبلی", tint = TextPrimary)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Active Project Switcher Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isRootActive = state.config.activeProjectSubdir.isBlank()
            FilterChip(
                selected = isRootActive,
                onClick = { onSetActiveProject("") },
                label = { Text(tr("پروژه اصلی (root)", "Main (root)")) },
                leadingIcon = if (isRootActive) {
                    { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MintContainer,
                    selectedLabelColor = MintPrimary,
                    selectedLeadingIconColor = MintPrimary
                )
            )
            state.projectFolders.forEach { folder ->
                val selected = state.config.activeProjectSubdir == folder
                FilterChip(
                    selected = selected,
                    onClick = { onSetActiveProject(folder) },
                    label = { Text("/$folder") },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MintContainer,
                        selectedLabelColor = MintPrimary,
                        selectedLeadingIconColor = MintPrimary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Action Bar (Create File, Create Folder, Import from Device SAF)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MiniToolPill(
                label = tr("فایل جدید", "New File"),
                icon = Icons.Outlined.NoteAdd,
                onClick = { showNewFileDialog = true },
                testTag = "create_file_button",
                modifier = Modifier.weight(1f)
            )
            MiniToolPill(
                label = tr("پوشه جدید", "New Folder"),
                icon = Icons.Outlined.CreateNewFolder,
                onClick = { showNewFolderDialog = true },
                testTag = "create_folder_button",
                modifier = Modifier.weight(1f)
            )
            MiniToolPill(
                label = tr("وارد کردن", "Import"),
                icon = Icons.Outlined.UploadFile,
                onClick = { safImportLauncher.launch(arrayOf("*/*")) },
                accent = MintPrimary,
                testTag = "import_file_button",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (selected.isNotEmpty()) {
            SelectionBar(
                count = selected.size,
                hasZip = state.files.any { it.relativePath in selected && !it.isDirectory && it.extension == "zip" },
                onCopy = { onSetFileClipboard(selected.toList(), false); selected = emptySet() },
                onCut = { onSetFileClipboard(selected.toList(), true); selected = emptySet() },
                onZip = { onZipSelection(selected.toList()); selected = emptySet() },
                onExtract = { onExtractSelection(selected.toList()); selected = emptySet() },
                onDelete = { confirmDeleteSelection = true },
                onSelectAll = { selected = state.files.map { it.relativePath }.toSet() },
                onClear = { selected = emptySet() }
            )
            Spacer(modifier = Modifier.height(10.dp))
        } else if (state.fileClipboard.isNotEmpty()) {
            ClipboardBar(
                count = state.fileClipboard.size,
                isMove = state.fileClipboardIsMove,
                onPaste = onPasteClipboard,
                onCancel = { onSetFileClipboard(emptyList(), false) }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        if (state.files.isEmpty()) {
            SectionCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = TextMuted, modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(tr("این پوشه خالی است", "This folder is empty"), style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                    Text(tr("فایل HTML/CSS/JS/PHP بسازید یا از دستگاه وارد کنید.", "Create an HTML/CSS/JS/PHP file or import from device."), style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp + LocalBottomBarPadding.current)
            ) {
                itemsIndexed(state.files, key = { _, it -> it.relativePath }) { index, item ->
                    // ورود تدریجی: هر فایل کمی بعد از قبلی با حرکت نرم ظاهر می‌شود
                    val appear = remember(item.relativePath) { Animatable(0f) }
                    LaunchedEffect(item.relativePath) {
                        delay(index.coerceAtMost(12) * 45L)
                        appear.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
                    }
                    Box(
                        modifier = Modifier.graphicsLayer {
                            alpha = appear.value
                            translationY = (1f - appear.value) * 24.dp.toPx()
                        }
                    ) {
                    FileItemCard(
                        item = item,
                        selected = item.relativePath in selected,
                        selectionMode = selected.isNotEmpty(),
                        onClick = {
                            if (selected.isNotEmpty()) {
                                selected = if (item.relativePath in selected) {
                                    selected - item.relativePath
                                } else {
                                    selected + item.relativePath
                                }
                            } else if (item.isDirectory) {
                                onNavigateDir(item.relativePath)
                            } else {
                                onOpenOverlay(OverlayScreen.CodeEditor(item.relativePath, item.name))
                            }
                        },
                        onLongClick = { selected = selected + item.relativePath },
                        onPreview = {
                            if (state.serverState != ServerState.RUNNING) {
                                onShowToast(if (isFa) "ابتدا سرور را از داشبورد روشن کنید" else "Start the server from Dashboard first")
                            } else {
                                val url = "${state.localUrl}/${item.relativePath}${if (item.isDirectory) "/" else ""}"
                                onOpenOverlay(OverlayScreen.WebPreview(url, item.name))
                            }
                        },
                        onRun = if (!item.isDirectory && item.extension in listOf("js", "mjs", "php", "py", "sql")) {
                            { onRunScript(item.relativePath) }
                        } else null,
                        onZip = if (item.isDirectory) { { onCompressZip(item.relativePath) } } else null,
                        onExtract = if (!item.isDirectory && item.extension == "zip") { { onExtractZip(item.relativePath) } } else null,
                        onRename = { renameTarget = item },
                        onDelete = { deleteTarget = item }
                    )
                    }
                }
            }
        }
    }

    if (confirmDeleteSelection) {
        AlertDialog(
            onDismissRequest = { confirmDeleteSelection = false },
            containerColor = SurfaceSolid,
            title = { Text(tr("حذف موارد انتخاب‌شده؟", "Delete selected items?")) },
            text = { Text(tr("این کار قابل بازگشت نیست.", "This action cannot be undone.")) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteSelection = false
                        onDeleteSelection(selected.toList())
                        selected = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger, contentColor = OnMintPrimary)
                ) { Text(tr("حذف", "Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteSelection = false }) { Text(tr("انصراف", "Cancel")) }
            }
        )
    }

    if (showNewFileDialog) {
        NewFileDialog(
            onDismiss = { showNewFileDialog = false },
            onCreate = { name, template ->
                showNewFileDialog = false
                onCreateFile(name, template)
            }
        )
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            containerColor = SurfaceSolid,
            title = { Text("ساخت پوشه جدید") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("نام پوشه (انگلیسی)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewFolderDialog = false
                        onCreateFolder(folderName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                ) { Text("ساختن") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("انصراف") }
            }
        )
    }

    renameTarget?.let { target ->
        var newName by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = SurfaceSolid,
            title = { Text("تغییر نام") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("نام جدید") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        renameTarget = null
                        onRenameFile(target.relativePath, newName)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                ) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("انصراف") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = SurfaceSolid,
            title = { Text("حذف ${target.name}؟") },
            text = { Text("این عملیات قابل بازگشت نیست.") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        onDeleteFile(target.relativePath)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RedDanger, contentColor = Color.Black)
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun MiniToolPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
    accent: Color = TextPrimary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, SurfaceBorder)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun FileItemCard(
    item: WebFileItem,
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit,
    onPreview: () -> Unit,
    onRun: (() -> Unit)?,
    onZip: (() -> Unit)? = null,
    onExtract: (() -> Unit)? = null,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val (icon, tint) = when {
        item.isDirectory -> Icons.Outlined.Folder to AmberStatus
        item.extension in listOf("html", "htm") -> Icons.Outlined.Code to MintPrimary
        item.extension == "php" -> Icons.Outlined.Code to PurpleTag
        item.extension == "py" -> Icons.Outlined.Code to AmberStatus
        item.extension in listOf("css", "js", "mjs") -> Icons.Outlined.Code to BlueMetric
        item.extension == "json" -> Icons.Rounded.DataObject to AmberStatus
        item.extension in listOf("png", "jpg", "jpeg", "svg", "webp", "gif") -> Icons.Rounded.Image to MintPrimary
        else -> Icons.Outlined.Description to TextSecondary
    }

    SectionCard(cornerRadius = 16.dp, containerColor = if (selected) MintContainer else SurfaceCard) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(22.dp))
                } else {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = item.name,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = if (item.isDirectory) tr("${localizedDigits(item.sizeBytes.toString())} مورد", "${item.sizeBytes} items") else formatBytes(item.sizeBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            if (!selectionMode) {
            if (onRun != null) {
                IconButton(onClick = onRun) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "اجرا در ترمینال", tint = AmberStatus, modifier = Modifier.size(20.dp))
                }
            }
            if (onZip != null) {
                IconButton(onClick = onZip) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = "فشرده‌سازی ZIP", tint = BlueMetric, modifier = Modifier.size(18.dp))
                }
            }
            if (onExtract != null) {
                IconButton(onClick = onExtract) {
                    Icon(Icons.Rounded.Unarchive, contentDescription = "استخراج ZIP", tint = MintPrimary, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onPreview) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "پیش‌نمایش", tint = MintPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Outlined.Edit, contentDescription = "تغییر نام", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "حذف", tint = RedDanger, modifier = Modifier.size(18.dp))
            }
            }
        }
    }
}

@Composable
private fun NewFileDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("page.html") }
    var templateType by remember { mutableStateOf("html") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceSolid,
        title = { Text("ساخت فایل جدید") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام فایل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("html", "php", "py", "css", "js", "json").forEach { ext ->
                        FilterChip(
                            selected = templateType == ext,
                            onClick = {
                                templateType = ext
                                val base = name.substringBeforeLast(".").ifBlank { "page" }
                                name = "$base.$ext"
                            },
                            label = { Text(ext.uppercase()) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val template = when (templateType) {
                        "html" -> "<!DOCTYPE html>\n<html lang=\"fa\" dir=\"rtl\">\n<head><meta charset=\"UTF-8\"><title>صفحه جدید</title></head>\n<body style=\"background:#090b0a;color:#f0f4f2;font-family:sans-serif;padding:24px\"><h1>سلام دنیا!</h1></body>\n</html>"
                        "php" -> "<?php\n\$msg = 'اجرای زنده PHP!';\necho '<h2>' . \$msg . '</h2>';\necho '<p>' . date('Y-m-d H:i:s') . '</p>';\n?>"
                        "py" -> "print('Hello from Python!')\nfor i in range(3):\n    print(f'Item #{i + 1}')\n"
                        "css" -> "body {\n  margin: 0;\n  background: #090b0a;\n  color: #f0f4f2;\n}\n"
                        "js" -> "console.log('LocalServer JS loaded');\n"
                        "json" -> "{\n  \"ok\": true,\n  \"items\": []\n}\n"
                        else -> ""
                    }
                    onCreate(name, template)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
            ) { Text("ساختن") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

@Composable
private fun SelectionBar(
    count: Int,
    hasZip: Boolean,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onZip: () -> Unit,
    onExtract: () -> Unit,
    onDelete: () -> Unit,
    onSelectAll: () -> Unit,
    onClear: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().iosGlass(RoundedCornerShape(18.dp))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClear) {
                Icon(Icons.Rounded.Close, contentDescription = tr("لغو انتخاب", "Clear"), tint = TextPrimary)
            }
            Text(
                text = tr("${localizedDigits(count.toString())} انتخاب", "$count selected"),
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                modifier = Modifier.padding(end = 6.dp)
            )
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Rounded.SelectAll, contentDescription = tr("انتخاب همه", "Select all"), tint = TextPrimary)
            }
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = tr("کپی", "Copy"), tint = BlueMetric)
            }
            IconButton(onClick = onCut) {
                Icon(Icons.Rounded.ContentCut, contentDescription = tr("انتقال", "Move"), tint = AmberStatus)
            }
            IconButton(onClick = onZip) {
                Icon(Icons.Rounded.FolderZip, contentDescription = tr("فشرده‌سازی", "Zip"), tint = MintPrimary)
            }
            if (hasZip) {
                IconButton(onClick = onExtract) {
                    Icon(Icons.Rounded.Unarchive, contentDescription = tr("استخراج", "Extract"), tint = MintPrimary)
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = tr("حذف", "Delete"), tint = RedDanger)
            }
        }
    }
}

@Composable
private fun ClipboardBar(
    count: Int,
    isMove: Boolean,
    onPaste: () -> Unit,
    onCancel: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().iosGlass(RoundedCornerShape(18.dp))) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isMove) Icons.Rounded.ContentCut else Icons.Rounded.ContentCopy,
                contentDescription = null,
                tint = if (isMove) AmberStatus else BlueMetric,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isMove) tr("${localizedDigits(count.toString())} مورد برای انتقال", "$count item(s) ready to move") else tr("${localizedDigits(count.toString())} مورد کپی‌شده", "$count item(s) copied"),
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCancel) { Text(tr("لغو", "Cancel")) }
            Button(
                onClick = onPaste,
                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(tr("چسباندن", "Paste"))
            }
        }
    }
}
