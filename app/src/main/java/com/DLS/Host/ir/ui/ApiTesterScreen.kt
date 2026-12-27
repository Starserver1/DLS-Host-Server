package com.DLS.Host.ir.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.DLS.Host.ir.data.ApiRequestLog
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
import com.DLS.Host.ir.ui.theme.AmberStatus
import com.DLS.Host.ir.ui.theme.appBackdrop
import com.DLS.Host.ir.ui.theme.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class ApiResponseState(
    val statusCode: Int = 0,
    val statusMessage: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Int = 0,
    val headers: List<Pair<String, String>> = emptyList(),
    val body: String = "",
    val error: String? = null
)

@Composable
fun ApiTesterScreen(
    state: ServerUiState,
    onNotify: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val client = remember {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    val methods = remember { listOf("GET", "POST", "PUT", "DELETE", "PATCH", "HEAD") }
    var method by remember { mutableStateOf("GET") }
    var url by remember(state.localUrl) { mutableStateOf("${state.localUrl}/info.php") }
    var headersRaw by remember { mutableStateOf("Accept: application/json\nContent-Type: application/json") }
    var bodyRaw by remember { mutableStateOf("{\n  \"hello\": \"DLS Host\"\n}") }
    var showHeadersEditor by remember { mutableStateOf(false) }
    var showBodyEditor by remember { mutableStateOf(false) }
    var isSending by remember { mutableStateOf(false) }
    var responseTab by remember { mutableIntStateOf(0) } // 0 = Body, 1 = Headers
    var response by remember { mutableStateOf<ApiResponseState?>(null) }
    var history by remember { mutableStateOf<List<ApiRequestLog>>(emptyList()) }

    val presets = remember(state.localUrl) {
        listOf(
            "info.php" to "${state.localUrl}/info.php",
            "Live Reload" to "${state.localUrl}/__dls_live_reload",
            "API Users" to "${state.localUrl}/api/users.php",
            "phpMyAdmin" to "${state.localUrl}/phpmyadmin"
        )
    }

    fun sendRequest() {
        val targetUrl = url.trim()
        if (targetUrl.isEmpty() || isSending) return
        isSending = true
        val curMethod = method
        val curHeaders = headersRaw
        val curBody = bodyRaw
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                val start = System.currentTimeMillis()
                try {
                    val reqBuilder = Request.Builder().url(targetUrl)
                    var contentType = "application/json; charset=utf-8"
                    curHeaders.lines().forEach { line ->
                        val idx = line.indexOf(':')
                        if (idx > 0) {
                            val k = line.substring(0, idx).trim()
                            val v = line.substring(idx + 1).trim()
                            if (k.isNotEmpty()) {
                                reqBuilder.addHeader(k, v)
                                if (k.equals("Content-Type", ignoreCase = true)) contentType = v
                            }
                        }
                    }
                    val needsBody = curMethod in setOf("POST", "PUT", "PATCH")
                    val reqBody = if (needsBody) {
                        curBody.toRequestBody(contentType.toMediaTypeOrNull())
                    } else null
                    reqBuilder.method(curMethod, reqBody)

                    client.newCall(reqBuilder.build()).execute().use { httpRes ->
                        val rawBytes = if (curMethod == "HEAD") ByteArray(0) else (httpRes.body?.bytes() ?: ByteArray(0))
                        val rawText = rawBytes.toString(Charsets.UTF_8)
                        val pretty = formatPrettyJsonIfValid(rawText)
                        val hdrs = httpRes.headers.map { it.first to it.second }
                        ApiResponseState(
                            statusCode = httpRes.code,
                            statusMessage = httpRes.message,
                            durationMs = System.currentTimeMillis() - start,
                            sizeBytes = rawBytes.size,
                            headers = hdrs,
                            body = pretty
                        )
                    }
                } catch (e: Exception) {
                    ApiResponseState(
                        durationMs = System.currentTimeMillis() - start,
                        error = e.message ?: "Request failed"
                    )
                }
            }
            response = res
            val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            history = (listOf(
                ApiRequestLog(
                    id = System.currentTimeMillis(),
                    method = curMethod,
                    url = targetUrl,
                    statusCode = res.statusCode,
                    durationMs = res.durationMs,
                    timestamp = stamp
                )
            ) + history).take(12)
            isSending = false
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
                modifier = Modifier.testTag("api_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = tr("بازگشت", "Back"),
                    tint = TextPrimary
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.Http, contentDescription = null, tint = MintPrimary)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    tr("تستر API (داخلی)", "Built-in API Tester"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    tr("ارسال درخواست HTTP و بررسی JSON", "Send HTTP requests & inspect JSON"),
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceCard)
                        .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(methods) { m ->
                            val selected = method == m
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MintPrimary else SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, if (selected) MintPrimary else SurfaceBorder, RoundedCornerShape(10.dp))
                                    .clickable {
                                        method = m
                                        if (m in setOf("POST", "PUT", "PATCH")) showBodyEditor = true
                                    }
                            ) {
                                Text(
                                    text = m,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (selected) OnMintPrimary else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }

                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("URL") },
                            singleLine = true,
                            textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp, color = TextPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("api_url_input")
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presets) { (label, presetUrl) ->
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = SurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .border(1.dp, SurfaceBorder, RoundedCornerShape(9.dp))
                                    .clickable { url = presetUrl }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    // Collapsible Headers
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showHeadersEditor = !showHeadersEditor }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            tr("هدرهای درخواست (Headers)", "Request Headers"),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Icon(
                            if (showHeadersEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }
                    AnimatedVisibility(visible = showHeadersEditor) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = headersRaw,
                                onValueChange = { headersRaw = it },
                                minLines = 2,
                                maxLines = 6,
                                placeholder = { Text("Key: Value") },
                                textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = TextPrimary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Collapsible Body
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showBodyEditor = !showBodyEditor }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            tr("بدنه درخواست (JSON Body)", "Request Body (JSON)"),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Icon(
                            if (showBodyEditor) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = TextSecondary
                        )
                    }
                    AnimatedVisibility(visible = showBodyEditor) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            OutlinedTextField(
                                value = bodyRaw,
                                onValueChange = { bodyRaw = it },
                                minLines = 4,
                                maxLines = 10,
                                textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = TextPrimary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Button(
                        onClick = { sendRequest() },
                        enabled = !isSending,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("api_send_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = OnMintPrimary)
                    ) {
                        if (isSending) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = OnMintPrimary
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("ارسال درخواست", "Send Request"), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Response card
            response?.let { res ->
                item {
                    val statusColor = when {
                        res.error != null || res.statusCode >= 500 -> RedDanger
                        res.statusCode >= 400 -> AmberStatus
                        else -> MintPrimary
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (res.error != null) "ERR" else "${res.statusCode} ${res.statusMessage}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "${res.durationMs} ms • ${res.sizeBytes} B",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                            if (res.body.isNotEmpty()) {
                                val copiedMsg = tr("پاسخ کپی شد", "Response copied")
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("API Response", res.body))
                                        onNotify(copiedMsg)
                                    }
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = tr("کپی", "Copy"), tint = TextSecondary)
                                }
                            }
                        }

                        if (res.error != null) {
                            Text(res.error, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, color = RedDanger)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (responseTab == 0) MintPrimary else SurfaceElevated,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { responseTab = 0 }
                                ) {
                                    Text(
                                        text = "Body",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (responseTab == 0) OnMintPrimary else TextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (responseTab == 1) MintPrimary else SurfaceElevated,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { responseTab = 1 }
                                ) {
                                    Text(
                                        text = "Headers (${res.headers.size})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (responseTab == 1) OnMintPrimary else TextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = SurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    if (responseTab == 0) {
                                        Text(
                                            text = res.body.ifEmpty { "(empty response)" },
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = 12.sp,
                                            color = TextPrimary,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    } else {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            res.headers.forEach { (k, v) ->
                                                Text(
                                                    text = "$k: $v",
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontSize = 11.sp,
                                                    color = TextPrimary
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

            // Recent History
            if (history.isNotEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(SurfaceCard)
                            .border(1.dp, SurfaceBorder, RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                tr("تاریخچه درخواست‌ها", "Recent History"),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                        }
                        history.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        method = item.method
                                        url = item.url
                                    }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.method,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = MintPrimary,
                                    modifier = Modifier.width(50.dp)
                                )
                                Text(
                                    text = item.url,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (item.statusCode > 0) "${item.statusCode}" else "ERR",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = if (item.statusCode in 200..299) MintPrimary else TextMuted
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun formatPrettyJsonIfValid(raw: String): String {
    val trimmed = raw.trim()
    return try {
        when {
            trimmed.startsWith("{") -> JSONObject(trimmed).toString(2)
            trimmed.startsWith("[") -> JSONArray(trimmed).toString(2)
            else -> raw
        }
    } catch (_: Exception) {
        raw
    }
}
