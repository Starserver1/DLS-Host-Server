package com.example

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * گزارشگر کرش داخلی: هنگام کرش، جزئیات را در فایل داخلی اپ ذخیره می‌کند.
 * دفعه‌ی بعد که اپ باز شود، متن کرش در یک پنجره نشان داده می‌شود تا کپی و ارسال شود.
 */
object CrashReporter {
    private const val FILE_NAME = "last_crash.txt"

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                val version = runCatching {
                    app.packageManager.getPackageInfo(app.packageName, 0).versionName
                }.getOrNull() ?: "?"
                val report = buildString {
                    appendLine("time: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                    appendLine("app: ${app.packageName} $version")
                    appendLine("device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    appendLine("thread: ${thread.name}")
                    appendLine()
                    append(trace)
                }
                File(app.filesDir, FILE_NAME).writeText(report)
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** اگر گزارش کرش قبلی هست، آن را نشان می‌دهد (با دکمه‌ی کپی). */
    fun showPending(activity: Activity) {
        val file = File(activity.filesDir, FILE_NAME)
        if (!file.exists()) return
        val text = runCatching { file.readText() }.getOrDefault("")
        runCatching { file.delete() }
        if (text.isBlank()) return
        runCatching {
            AlertDialog.Builder(activity)
                .setTitle("گزارش کرش اجرای قبلی")
                .setMessage(text.take(3500))
                .setPositiveButton("کپی") { _, _ ->
                    val cm = activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("crash", text))
                }
                .setNegativeButton("بستن", null)
                .show()
        }
    }
}
