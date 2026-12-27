package com.DLS.Host.ir.remote

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(val percent: Int) : ApkDownloadState
    data object ReadyToInstall : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

/**
 * دانلود درون‌برنامه‌ای فایل apk آپدیت و باز کردن نصب‌کننده اندروید.
 * فقط وقتی لینک مستقیم به یک فایل .apk باشد کار می‌کند (نه صفحه مایکت یا هر صفحه دیگر).
 * اندروید اجازه نصب کاملاً خودکار و بی‌صدا را به برنامه‌های عادی نمی‌دهد؛ کاربر باید در صفحه
 * نصب‌کننده خودِ اندروید یک‌بار «نصب» را بزند — این محدودیت امنیتی سیستم‌عامل است.
 */
object ApkUpdateInstaller {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val state: StateFlow<ApkDownloadState> = _state.asStateFlow()

    fun isDirectApkLink(link: String): Boolean = link.substringBefore('?').endsWith(".apk", ignoreCase = true)

    private fun file(context: Context) = File(context.cacheDir, "updates").apply { mkdirs() }
        .let { File(it, "update.apk") }

    suspend fun download(context: Context, url: String) = withContext(Dispatchers.IO) {
        _state.update { ApkDownloadState.Downloading(0) }
        val dest = file(context)
        runCatching {
            val request = Request.Builder().url(url).header("User-Agent", "DLSHost-Updater").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("empty response")
                val total = body.contentLength().takeIf { it > 0 }
                dest.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        var done = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            out.write(buffer, 0, read)
                            done += read
                            val pct = total?.let { ((done * 100) / it).toInt() } ?: -1
                            _state.update { ApkDownloadState.Downloading(pct.coerceIn(0, 99)) }
                        }
                    }
                }
            }
            _state.update { ApkDownloadState.ReadyToInstall }
        }.onFailure { e ->
            dest.delete()
            _state.update { ApkDownloadState.Failed(e.message ?: "download failed") }
        }
    }

    /** باز کردن صفحه نصب اندروید؛ کاربر همان‌جا باید «نصب» را تایید کند. */
    fun promptInstall(context: Context) {
        val dest = file(context)
        if (!dest.isFile) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", dest)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun reset() {
        _state.update { ApkDownloadState.Idle }
    }
}
