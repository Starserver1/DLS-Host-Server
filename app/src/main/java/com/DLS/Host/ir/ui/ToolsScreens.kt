package com.DLS.Host.ir.ui

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import kotlinx.coroutines.launch
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.input.VisualTransformation
import com.DLS.Host.ir.data.LogLevel
import com.DLS.Host.ir.data.OverlayScreen
import com.DLS.Host.ir.data.ServerState
import com.DLS.Host.ir.data.TerminalLineType
import com.DLS.Host.ir.server.ServerRuntime
import kotlinx.coroutines.flow.drop
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.BlueMetric
import com.DLS.Host.ir.ui.theme.JetBrainsMonoFontFamily
import com.DLS.Host.ir.ui.theme.MintContainer
import com.DLS.Host.ir.ui.theme.MintPrimary
import com.DLS.Host.ir.ui.theme.ObsidianBg
import com.DLS.Host.ir.ui.theme.OnMintPrimary
import com.DLS.Host.ir.ui.theme.RedDanger
import com.DLS.Host.ir.ui.theme.SurfaceBorder
import com.DLS.Host.ir.ui.theme.SurfaceCard
import com.DLS.Host.ir.ui.theme.SurfaceElevated
import com.DLS.Host.ir.ui.theme.SurfaceInput
import com.DLS.Host.ir.ui.theme.LocalAppPalette
import com.DLS.Host.ir.ui.theme.TextMuted
import com.DLS.Host.ir.ui.theme.TextPrimary
import com.DLS.Host.ir.ui.theme.TextSecondary
import com.DLS.Host.ir.ui.theme.appBackdrop
import com.DLS.Host.ir.ui.theme.isPersian
import com.DLS.Host.ir.ui.theme.tr
import com.DLS.Host.ir.ui.theme.iosGlass

@Composable
private fun OverlayTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    Surface(
        modifier = Modifier.fillMaxWidth().iosGlass(RoundedCornerShape(0.dp)),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("overlay_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "بازگشت", tint = TextPrimary)
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!subtitle.isNullOrBlank()) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(
                                text = subtitle,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = MintPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                actions()
            }
        }
    }
}

@Composable
fun LogsScreen(
    state: ServerUiState,
    onClearLogs: () -> Unit,
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val palette = LocalAppPalette.current
    val isFa = isPersian()
    var filter by remember { mutableStateOf("ALL") }

    val filtered = remember(state.logs, filter) {
        when (filter) {
            "2XX" -> state.logs.filter { it.statusCode in 200..299 && it.level != LogLevel.SYSTEM }
            "ERR" -> state.logs.filter { it.statusCode >= 400 || it.level == LogLevel.ERROR }
            "SYS" -> state.logs.filter { it.level == LogLevel.SYSTEM }
            else -> state.logs
        }
    }

    Column(modifier = modifier.fillMaxSize().appBackdrop(palette)) {
        OverlayTopBar(
            title = tr("لاگ‌های زنده سرور", "Live Server Logs"),
            subtitle = "${state.logs.size} events",
            onBack = onBack,
            actions = {
                IconButton(onClick = {
                    val text = filtered.joinToString("\n") {
                        "[${it.timestamp}] ${it.method} ${it.path} -> ${it.statusCode} (${it.durationMs}ms) ${it.note}"
                    }
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("server_logs", text))
                    onShowToast(if (isFa) "لاگ‌ها کپی شدند" else "Logs copied")
                }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = tr("کپی لاگ", "Copy logs"), tint = TextPrimary)
                }
                IconButton(onClick = onClearLogs) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = tr("پاک کردن", "Clear"), tint = RedDanger)
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "ALL" to tr("همه", "All"),
                "2XX" to tr("موفق 2xx", "OK 2xx"),
                "ERR" to tr("خطاها", "Errors"),
                "SYS" to tr("سیستم", "System")
            ).forEach { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MintContainer,
                        selectedLabelColor = MintPrimary
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(tr("هنوز درخواستی ثبت نشده است.", "No requests recorded yet."), style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.id }) { log ->
                    val statusColor = when {
                        log.level == LogLevel.SYSTEM -> BlueMetric
                        log.statusCode >= 500 -> RedDanger
                        log.statusCode >= 400 -> AmberStatus
                        else -> MintPrimary
                    }
                    SectionCard(cornerRadius = 12.dp) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${log.method} ${log.path}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${log.statusCode}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = statusColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${log.timestamp} • ${log.clientIp} • ${log.durationMs}ms • ${formatBytes(log.bytesSent)}" +
                                        if (log.note.isNotBlank()) " • ${log.note}" else "",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.5.sp,
                                    color = TextSecondary,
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

@Composable
fun TerminalScreen(
    state: ServerUiState,
    onRunCommand: (String) -> Unit,
    onGetHistory: () -> List<String>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var field by remember { mutableStateOf(TextFieldValue("")) }
    var historyIndex by remember { mutableIntStateOf(-1) }
    var fontSizeSp by remember { mutableIntStateOf(13) }
    var ctrl by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val prompt = if (state.terminalCwd.isEmpty()) "~ $ " else "~/${state.terminalCwd} $ "

    // آخرین آیتم لیست خط ورودی است
    LaunchedEffect(state.terminalLines.size) {
        listState.scrollToItem(state.terminalLines.size)
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    fun setInput(text: String) {
        field = TextFieldValue(text, TextRange(text.length))
    }

    fun insert(text: String) {
        val start = field.selection.min
        val next = field.text.replaceRange(start, field.selection.max, text)
        field = TextFieldValue(next, TextRange(start + text.length))
    }

    fun moveCursor(position: Int) {
        field = field.copy(selection = TextRange(position.coerceIn(0, field.text.length)))
    }

    fun submit() {
        val command = field.text
        if (command.isNotBlank()) onRunCommand(command)
        setInput("")
        historyIndex = -1
    }

    fun history(step: Int) {
        val hist = onGetHistory()
        if (hist.isEmpty()) return
        val next = if (historyIndex == -1) {
            if (step < 0) hist.lastIndex else return
        } else {
            historyIndex + step
        }
        if (next > hist.lastIndex) {
            historyIndex = -1
            setInput("")
        } else {
            historyIndex = next.coerceAtLeast(0)
            setInput(hist[historyIndex])
        }
    }

    fun complete() {
        val token = field.text.substringAfterLast(' ')
        val commands = listOf("cd ", "cat ", "clear", "help", "ls ", "mkdir ", "node ", "npm ", "php ", "pip ", "pkg ", "python ", "rm ", "git ", "mysql ", "dls ")
        val hit = commands.firstOrNull { token.isNotEmpty() && it.startsWith(token, ignoreCase = true) }
        if (hit != null) setInput(field.text.dropLast(token.length) + hit)
    }

    /** CTRL + حرف، مثل Termux */
    fun control(key: Char) {
        when (key.lowercaseChar()) {
            'c', 'u' -> { setInput(""); historyIndex = -1 }
            'l' -> onRunCommand("clear")
            'a' -> moveCursor(0)
            'e' -> moveCursor(field.text.length)
            'd' -> onBack()
            '+', '=' -> fontSizeSp = (fontSizeSp + 1).coerceAtMost(22)
            '-' -> fontSizeSp = (fontSizeSp - 1).coerceAtLeast(8)
        }
        ctrl = false
    }

    val textStyle = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 5).sp,
        color = Color.White
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .imePadding()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        focus.requestFocus()
                        keyboard?.show()
                    }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                items(state.terminalLines, key = { it.id }) { line ->
                    val color = when (line.type) {
                        TerminalLineType.ERROR -> Color(0xFFFF6B6B)
                        TerminalLineType.SUCCESS -> Color(0xFF7CFC7C)
                        TerminalLineType.INFO -> Color(0xFF6CB6FF)
                        else -> Color.White
                    }
                    Text(text = line.text, style = textStyle, color = color)
                }
                item(key = "prompt") {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(text = prompt, style = textStyle)
                        BasicTextField(
                            value = field,
                            onValueChange = { new ->
                                val typed = if (new.text.length == field.text.length + 1 && new.selection.start > 0) {
                                    new.text[new.selection.start - 1]
                                } else null
                                if (ctrl && typed != null) {
                                    control(typed)
                                } else {
                                    field = new
                                    historyIndex = -1
                                }
                            },
                            textStyle = textStyle,
                            cursorBrush = SolidColor(Color.White),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.None,
                                autoCorrectEnabled = false,
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(onSend = { submit() }),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focus)
                                .testTag("terminal_input_field")
                        )
                    }
                }
            }

            // دو ردیف کلید اضافه به سبک Termux
            val keyRows = listOf(
                listOf<Pair<String, () -> Unit>>(
                    "ESC" to { setInput(""); ctrl = false },
                    "/" to { insert("/") },
                    "-" to { if (ctrl) control('-') else insert("-") },
                    "HOME" to { moveCursor(0) },
                    "↑" to { history(-1) },
                    "END" to { moveCursor(field.text.length) },
                    "PGUP" to { scope.launch { listState.animateScrollBy(-600f) } }
                ),
                listOf<Pair<String, () -> Unit>>(
                    "TAB" to { complete() },
                    "CTRL" to { ctrl = !ctrl },
                    "|" to { insert("|") },
                    "←" to { moveCursor(field.selection.start - 1) },
                    "↓" to { history(1) },
                    "→" to { moveCursor(field.selection.start + 1) },
                    "PGDN" to { scope.launch { listState.animateScrollBy(600f) } }
                )
            )
            keyRows.forEach { keys ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    keys.forEach { (label, action) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .background(if (label == "CTRL" && ctrl) Color(0xFF444444) else Color.Black)
                                .clickable(onClick = action),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                label,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = if (label == "CTRL" && ctrl) Color(0xFF80DEEA) else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CodeEditorScreen(
    overlay: OverlayScreen.CodeEditor,
    state: ServerUiState,
    onContentChange: (String) -> Unit,
    onSave: () -> Unit,
    onPreview: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalAppPalette.current
    val isDirty = state.editorContent != state.editorOriginalContent
    var syntaxEnabled by remember { mutableStateOf(true) }
    var showSearchBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    val ext = remember(overlay.fileName) { overlay.fileName.substringAfterLast('.', "") }
    val highlighter = remember(ext, palette.isLight) {
        CodeSyntaxVisualTransformation(ext, isDark = !palette.isLight)
    }
    val matchCount = remember(state.editorContent, findQuery) {
        if (findQuery.isEmpty()) 0
        else Regex.escape(findQuery).toRegex(RegexOption.IGNORE_CASE).findAll(state.editorContent).count()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .appBackdrop(palette)
            .imePadding()
    ) {
        OverlayTopBar(
            title = if (isDirty) "${overlay.fileName} •" else overlay.fileName,
            subtitle = "/public_html/${overlay.relativePath}",
            onBack = onBack,
            actions = {
                IconButton(
                    onClick = { syntaxEnabled = !syntaxEnabled },
                    modifier = Modifier.testTag("editor_syntax_toggle")
                ) {
                    Icon(
                        Icons.Rounded.Code,
                        contentDescription = tr("هایلایت کد", "Syntax Highlight"),
                        tint = if (syntaxEnabled) MintPrimary else TextMuted
                    )
                }
                IconButton(
                    onClick = { showSearchBar = !showSearchBar },
                    modifier = Modifier.testTag("editor_search_toggle")
                ) {
                    Icon(
                        Icons.Rounded.FindReplace,
                        contentDescription = tr("جستجو و جایگزینی", "Find & Replace"),
                        tint = if (showSearchBar) MintPrimary else TextPrimary
                    )
                }
                IconButton(
                    onClick = {
                        onSave()
                        if (state.serverState == ServerState.RUNNING) onPreview()
                    }
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "ذخیره و پیش‌نمایش", tint = MintPrimary)
                }
                Button(
                    onClick = onSave,
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .height(40.dp)
                        .testTag("editor_save_button")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(tr("ذخیره", "Save"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        )

        if (showSearchBar) {
            Surface(
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth().iosGlass(RoundedCornerShape(0.dp))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it },
                            placeholder = { Text(tr("جستجو...", "Find..."), fontSize = 12.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = TextPrimary),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (findQuery.isEmpty()) "0" else "$matchCount",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = if (matchCount > 0) MintPrimary else TextMuted
                        )
                        IconButton(onClick = { showSearchBar = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = tr("بستن", "Close"), tint = TextSecondary)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replaceQuery,
                            onValueChange = { replaceQuery = it },
                            placeholder = { Text(tr("جایگزین با...", "Replace with..."), fontSize = 12.sp) },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = TextPrimary),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (findQuery.isNotEmpty() && matchCount > 0) {
                                    val updated = Regex.escape(findQuery)
                                        .toRegex(RegexOption.IGNORE_CASE)
                                        .replace(state.editorContent, Regex.escapeReplacement(replaceQuery))
                                    onContentChange(updated)
                                }
                            },
                            enabled = findQuery.isNotEmpty() && matchCount > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(tr("همه", "All"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        val currentWord = remember(state.editorContent) { EditorAutocomplete.currentWord(state.editorContent) }
        val suggestions = remember(currentWord, ext) { EditorAutocomplete.suggest(ext, currentWord) }
        if (suggestions.isNotEmpty()) {
            EditorSuggestionBar(
                suggestions = suggestions,
                onPick = { picked ->
                    onContentChange(EditorAutocomplete.apply(state.editorContent, currentWord, picked))
                }
            )
        }

        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val lineCount = remember(state.editorContent) { state.editorContent.count { it == '\n' } + 1 }
            val lineNumbers = remember(lineCount) { (1..lineCount).joinToString("\n") }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .iosGlass(RoundedCornerShape(18.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = lineNumbers,
                        modifier = Modifier.padding(end = 10.dp),
                        textAlign = TextAlign.End,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 20.sp,
                        color = TextMuted
                    )
                    BasicTextField(
                        value = state.editorContent,
                        onValueChange = onContentChange,
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 20.sp,
                            color = TextPrimary
                        ),
                        visualTransformation = if (syntaxEnabled) highlighter else VisualTransformation.None,
                        cursorBrush = SolidColor(MintPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("code_editor_field")
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPreviewScreen(
    overlay: OverlayScreen.WebPreview,
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var currentUrl by remember(overlay.url) { mutableStateOf(overlay.url) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var liveReloadEnabled by remember { mutableStateOf(true) }
    var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    // دامنه دلخواه: فقط WebView همین صفحه آن را به سرور داخل گوشی می‌فرستد
    val customDomain = remember(overlay.url) {
        Uri.parse(overlay.url).host?.takeIf { host ->
            ServerRuntime.virtualHosts.value.any { it.enabled && it.domain.equals(host, ignoreCase = true) }
        }
    }

    val isLocalUrl = remember(currentUrl) {
        currentUrl.contains("127.0.0.1") || currentUrl.contains("localhost") ||
            (customDomain != null && Uri.parse(currentUrl).host == customDomain)
    }

    DisposableEffect(customDomain) {
        onDispose {
            if (customDomain != null && WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                ProxyController.getInstance().clearProxyOverride({ it.run() }, {})
            }
        }
    }

    LaunchedEffect(liveReloadEnabled, isLocalUrl) {
        if (liveReloadEnabled && isLocalUrl) {
            ServerRuntime.fileRevision.drop(1).collect {
                webViewRef?.reload()
            }
        }
    }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        filePathCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        filePathCallback = null
    }

    val palette = LocalAppPalette.current
    Column(modifier = modifier.fillMaxSize().appBackdrop(palette)) {
        OverlayTopBar(
            title = overlay.title,
            subtitle = currentUrl,
            onBack = onBack,
            actions = {
                if (isLocalUrl) {
                    FilterChip(
                        selected = liveReloadEnabled,
                        onClick = { liveReloadEnabled = !liveReloadEnabled },
                        label = { Text(tr("زنده", "Live"), fontSize = 11.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MintContainer,
                            selectedLabelColor = MintPrimary,
                            selectedLeadingIconColor = MintPrimary
                        ),
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .testTag("preview_live_reload_chip")
                    )
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "بارگذاری مجدد", tint = TextPrimary)
                }
                IconButton(onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl)))
                    }.onFailure {
                        onShowToast("مرورگر بیرونی در دسترس نیست")
                    }
                }) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "باز کردن در مرورگر بیرونی", tint = MintPrimary)
                }
            }
        )

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = MintPrimary,
                trackColor = SurfaceCard
            )
        }

        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val url = request?.url?.toString() ?: return false
                            currentUrl = url
                            return false
                        }
                    }
                    setDownloadListener { url, _, _, _, _ ->
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            onShowToast("دانلود در مرورگر سیستم آغاز شد")
                        }.onFailure {
                            onShowToast("مرورگر برای دانلود در دسترس نیست")
                        }
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            progress = newProgress
                        }
                        override fun onShowFileChooser(
                            webView: WebView?,
                            callback: ValueCallback<Array<Uri>>?,
                            params: FileChooserParams?
                        ): Boolean {
                            filePathCallback?.onReceiveValue(null)
                            filePathCallback = callback
                            fileChooserLauncher.launch(arrayOf("*/*"))
                            return true
                        }
                    }
                    webViewRef = this
                    if (customDomain == null) {
                        loadUrl(overlay.url)
                    } else if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE) &&
                        WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE_REVERSE_BYPASS)
                    ) {
                        // Reverse bypass: فقط همین دامنه از پراکسی رد می‌شود
                        val proxy = ProxyConfig.Builder()
                            .addProxyRule("127.0.0.1:${ServerRuntime.prefs.loadConfig().port}")
                            .addBypassRule(customDomain)
                            .setReverseBypassEnabled(true)
                            .build()
                        ProxyController.getInstance().setProxyOverride(proxy, { post(it) }) {
                            loadUrl(overlay.url)
                        }
                    } else {
                        onShowToast("WebView گوشی قدیمی است؛ آن را به‌روزرسانی کنید")
                    }
                }
            }
        )
    }
}
