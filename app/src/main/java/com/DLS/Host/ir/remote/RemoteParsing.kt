package com.DLS.Host.ir.remote

/** توابع خالص (بدون وابستگی به اندروید) برای پاسخ‌های سرور و دامنه دلخواه. */
object RemoteParsing {
    /** true = قفل، false = آزاد، null = پاسخ نامعتبر (وضعیت قبلی حفظ می‌شود). */
    fun parseLock(body: String): Boolean? =
        when (clean(body).trim('"').trim().lowercase()) {
            "yes" -> true
            "no" -> false
            else -> null
        }

    fun clean(body: String): String = body.removePrefix("\uFEFF").trim()

    /** ورودی مثل https://MyShop.ir:80/page را به myshop.ir تبدیل می‌کند. */
    fun normalizeDomain(raw: String): String =
        raw.trim().lowercase()
            .substringAfter("://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore(':')
            .replace(Regex("[^a-z0-9.-]"), "")
            .trim('.', '-')

    fun hostMatches(domain: String, host: String): Boolean =
        host.equals(domain, ignoreCase = true) || host.equals("www.$domain", ignoreCase = true)

    /** درخواست حالت پراکسی: http://host[:port]/path?query -> (host[:port], /path?query) */
    fun splitProxyTarget(target: String): Pair<String, String>? {
        if (!target.startsWith("http://", ignoreCase = true)) return null
        val rest = target.substring(7)
        val cut = rest.indexOfFirst { it == '/' || it == '?' }
        val authority = if (cut < 0) rest else rest.substring(0, cut)
        var path = if (cut < 0) "/" else rest.substring(cut)
        if (path.startsWith("?")) path = "/$path"
        if (authority.isEmpty()) return null
        return authority to path
    }
}
