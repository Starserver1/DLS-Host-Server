package com.DLS.Host.ir.remote

import android.content.Context
import android.content.SharedPreferences
import com.DLS.Host.ir.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdate(val link: String, val notes: String)

data class AdminMessage(val title: String, val text: String) {
    val key: String get() = "$title\u0001$text"
}

/** یک پیام مدیر با زمان دریافت، برای تاریخچه زنگوله. */
data class AdminMessageItem(val message: AdminMessage, val receivedAt: Long, val read: Boolean)

data class RemoteState(
    val locked: Boolean = false,
    val update: AppUpdate? = null,
    val history: List<AdminMessageItem> = emptyList()
) {
    val unreadCount: Int get() = history.count { !it.read }
}

/** کنترل از راه دور مدیر: قفل برنامه، آپدیت اجباری و پیام‌ها (با تاریخچه و اعلان سیستم). */
object RemoteControl {
    private const val BASE = "https://gapnoo.ir/webserver"
    private const val LOCK_URL = "$BASE/lok.php"
    private const val UPDATE_URL = "$BASE/updet.php"
    private const val MESSAGES_URL = "$BASE/not.php"
    const val INTERVAL_MS = 60_000L
    private const val KEY_LOCKED = "locked"
    private const val KEY_HISTORY = "message_history"
    private const val MAX_HISTORY = 100

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(RemoteState())
    val state: StateFlow<RemoteState> = _state.asStateFlow()

    private var prefs: SharedPreferences? = null
    private var onLock: (() -> Unit)? = null
    private var appContext: Context? = null

    val isLocked: Boolean get() = _state.value.locked

    @Synchronized
    fun init(context: Context, onLocked: () -> Unit) {
        appContext = context.applicationContext
        if (prefs != null) {
            onLock = onLocked
            return
        }
        val p = context.applicationContext.getSharedPreferences("dls_remote", Context.MODE_PRIVATE)
        prefs = p
        onLock = onLocked
        // آخرین وضعیت ذخیره می‌شود تا با قطع اینترنت قفل دور زده نشود
        _state.update { it.copy(locked = p.getBoolean(KEY_LOCKED, false), history = loadHistory(p)) }
        scope.launch {
            while (isActive) {
                refresh()
                delay(INTERVAL_MS)
            }
        }
    }

    fun refreshNow() {
        scope.launch { refresh() }
    }

    fun markAllRead() {
        val p = prefs ?: return
        val updated = _state.value.history.map { it.copy(read = true) }
        saveHistory(p, updated)
        _state.update { it.copy(history = updated) }
    }

    private fun refresh() {
        checkLock()
        checkUpdate()
        checkMessagesOnce(appContext, prefs)
    }

    private fun checkLock() {
        val locked = fetch(LOCK_URL)?.let { RemoteParsing.parseLock(it) } ?: return
        prefs?.edit()?.putBoolean(KEY_LOCKED, locked)?.apply()
        _state.update { it.copy(locked = locked) }
        if (locked) runCatching { onLock?.invoke() }
    }

    private fun checkUpdate() {
        val body = fetch(UPDATE_URL) ?: return
        runCatching {
            val item: JSONObject? = JSONArray(RemoteParsing.clean(body)).optJSONObject(0)
            val link = item?.optString("link").orEmpty().trim()
            // فیلد اختیاری code: اگر نسخه نصب‌شده همان یا جدیدتر باشد، صفحه آپدیت نمی‌آید
            val code = item?.optInt("code", 0) ?: 0
            val show = item?.optString("up").orEmpty().trim().equals("yes", ignoreCase = true) &&
                (link.startsWith("https://") || link.startsWith("http://")) &&
                (code == 0 || code > BuildConfig.VERSION_CODE)
            val update = if (show) AppUpdate(link, item?.optString("ver").orEmpty()) else null
            _state.update { it.copy(update = update) }
        }
    }

    /**
     * یک‌بار پیام‌ها را می‌گیرد، تاریخچه را به‌روز می‌کند و برای هر پیام تازه اعلان سیستم می‌فرستد.
     * هم از حلقه داخل برنامه و هم از MessagesCheckWorker (وقتی برنامه بسته است) صدا زده می‌شود.
     */
    fun checkMessagesOnce(context: Context?, prefsOverride: SharedPreferences? = null) {
        val body = fetch(MESSAGES_URL) ?: return
        val p = prefsOverride ?: context?.applicationContext
            ?.getSharedPreferences("dls_remote", Context.MODE_PRIVATE) ?: return
        runCatching {
            val arr = JSONArray(RemoteParsing.clean(body))
            val incoming = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val msg = AdminMessage(o.optString("titer"), o.optString("text"))
                if (msg.title.isBlank() && msg.text.isBlank()) null else msg
            }.distinctBy { it.key }

            val existing = loadHistory(p)
            val knownKeys = existing.map { it.message.key }.toSet()
            val now = System.currentTimeMillis()
            val fresh = incoming.filterNot { it.key in knownKeys }
                .map { AdminMessageItem(it, now, read = false) }
            if (fresh.isEmpty()) return@runCatching

            val merged = (fresh + existing).take(MAX_HISTORY)
            saveHistory(p, merged)
            _state.update { it.copy(history = merged) }
            context?.let { c -> fresh.forEach { item -> AdminNotifier.notify(c, item.message) } }
        }
    }

    private fun loadHistory(p: SharedPreferences): List<AdminMessageItem> = runCatching {
        val arr = JSONArray(p.getString(KEY_HISTORY, "[]"))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            AdminMessageItem(
                AdminMessage(o.getString("title"), o.getString("text")),
                o.getLong("at"),
                o.getBoolean("read")
            )
        }
    }.getOrDefault(emptyList())

    private fun saveHistory(p: SharedPreferences, items: List<AdminMessageItem>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("title", it.message.title)
                    .put("text", it.message.text)
                    .put("at", it.receivedAt)
                    .put("read", it.read)
            )
        }
        p.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    private fun fetch(url: String): String? = runCatching {
        val conn = URL("$url?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            conn.useCaches = false
            conn.setRequestProperty("Cache-Control", "no-cache")
            conn.setRequestProperty("User-Agent", "DLSHost/${BuildConfig.VERSION_NAME} (Android)")
            if (conn.responseCode != 200) null
            else conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
