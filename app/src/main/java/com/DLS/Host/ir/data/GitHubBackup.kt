package com.DLS.Host.ir.data

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.DLS.Host.ir.server.ServerRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** پشتیبان پوشه سایت و دیتابیس در یک مخزن خصوصی گیت‌هاب (هر پشتیبان یک commit). */
object GitHubBackup {
    private const val FILE = "dls-backup.zip"
    private const val LIMIT = 40L * 1024 * 1024
    private const val ALIAS = "dls_github"

    private fun prefs(c: Context) = c.getSharedPreferences("github_backup", Context.MODE_PRIVATE)

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    fun repo(c: Context) = prefs(c).getString("repo", "").orEmpty()

    fun token(c: Context): String = runCatching {
        val (iv, data) = prefs(c).getString("token", "")!!.split(':').map { Base64.decode(it, Base64.NO_WRAP) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(cipher.doFinal(data))
    }.getOrDefault("")

    private fun save(c: Context, repo: String, token: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val secret = listOf(cipher.iv, cipher.doFinal(token.toByteArray()))
            .joinToString(":") { Base64.encodeToString(it, Base64.NO_WRAP) }
        prefs(c).edit().putString("repo", repo).putString("token", secret).apply()
    }

    private fun request(
        token: String, path: String, method: String = "GET",
        body: String? = null, accept: String = "application/vnd.github+json"
    ): Pair<Int, ByteArray> {
        val connection = URL("https://api.github.com/repos/$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("User-Agent", "DLSHost")
            if (body != null) {
                connection.doOutput = true
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            val code = connection.responseCode
            val stream = if (code < 400) connection.inputStream else connection.errorStream
            return code to (stream?.use { it.readBytes() } ?: ByteArray(0))
        } finally {
            connection.disconnect()
        }
    }

    /** مخزن باید وجود داشته باشد و حتماً خصوصی باشد. */
    private fun checkRepo(repo: String, token: String) {
        require(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+").matches(repo)) { "نام مخزن را به شکل user/repo بنویسید" }
        val (code, body) = request(token, repo)
        check(code == 200) { "دسترسی به مخزن ممکن نیست (کد $code)" }
        check(JSONObject(String(body)).optBoolean("private")) { "مخزن عمومی است؛ یک مخزن خصوصی بسازید" }
    }

    suspend fun backup(context: Context, repo: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        val zip = File(context.cacheDir, FILE)
        runCatching {
            ServerRuntime.ensureInitialized(context)
            checkRepo(repo, token)
            save(context, repo, token)
            ProjectBackupManager.exportProjectToZip(
                context, ServerRuntime.webRootDir, ServerRuntime.dbManager, "", true, Uri.fromFile(zip)
            ).getOrThrow()
            check(zip.length() <= LIMIT) { "حجم پشتیبان بیشتر از ۴۰ مگابایت است" }
            val (found, old) = request(token, "$repo/contents/$FILE", accept = "application/vnd.github.object+json")
            check(found == 200 || found == 404) { "خطای گیت‌هاب: $found" }
            val json = JSONObject()
                .put("message", "DLS Host backup")
                .put("content", Base64.encodeToString(zip.readBytes(), Base64.NO_WRAP))
            if (found == 200) json.put("sha", JSONObject(String(old)).getString("sha"))
            val (code, _) = request(token, "$repo/contents/$FILE", "PUT", json.toString())
            check(code == 200 || code == 201) { "ارسال ناموفق بود (کد $code)" }
            "پشتیبان در گیت‌هاب ذخیره شد"
        }.also { zip.delete() }
    }

    suspend fun restore(context: Context, repo: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        val zip = File(context.cacheDir, FILE)
        runCatching {
            ServerRuntime.ensureInitialized(context)
            checkRepo(repo, token)
            save(context, repo, token)
            val (code, data) = request(token, "$repo/contents/$FILE", accept = "application/vnd.github.raw+json")
            check(code == 200) { "پشتیبانی پیدا نشد (کد $code)" }
            zip.writeBytes(data)
            val result = ProjectBackupManager.importProjectFromZip(
                context, ServerRuntime.webRootDir, ServerRuntime.dbManager, Uri.fromFile(zip), "", false // دیتابیس خودکار برگردانده نمی‌شود
            ).getOrThrow()
            ServerRuntime.notifyFileChanged()
            "${result.fileCount} فایل برگردانده شد"
        }.also { zip.delete() }
    }
}
