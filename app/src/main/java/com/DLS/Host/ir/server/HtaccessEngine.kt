package com.DLS.Host.ir.server

import android.util.Base64
import java.io.File
import java.security.MessageDigest

/**
 * Lightweight real .htaccess rules parser & HTTP Basic Auth / Sensitive File guard
 * applied on every incoming HTTP request inside EmbeddedHttpServer.
 */
object HtaccessEngine {
    data class RedirectRule(val statusCode: Int, val fromPath: String, val toUrl: String)
    data class RewriteRule(val regex: Regex, val target: String, val redirectStatus: Int?, val last: Boolean)

    data class Rules(
        val disableDirectoryListing: Boolean = false,
        val denyAll: Boolean = false,
        val directoryIndexes: List<String> = emptyList(),
        val errorDocuments: Map<Int, String> = emptyMap(),
        val redirects: List<RedirectRule> = emptyList(),
        val rewrites: List<RewriteRule> = emptyList(),
        val headers: Map<String, String> = emptyMap()
    )

    fun loadForDocRoot(docRoot: File): Rules {
        val file = File(docRoot, ".htaccess")
        if (!file.isFile) return Rules()
        return runCatching { parse(file.readText(Charsets.UTF_8)) }.getOrDefault(Rules())
    }

    fun parse(raw: String): Rules {
        var noIndexes = false
        var denyAll = false
        val indexes = mutableListOf<String>()
        val errors = mutableMapOf<Int, String>()
        val redirects = mutableListOf<RedirectRule>()
        val rewrites = mutableListOf<RewriteRule>()
        val headers = linkedMapOf<String, String>()

        raw.lineSequence().forEach { orig ->
            val line = orig.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val tokens = tokenize(line)
            if (tokens.isEmpty()) return@forEach
            val directive = tokens[0].lowercase()
            when (directive) {
                "options" -> {
                    if (tokens.any { it.equals("-indexes", ignoreCase = true) }) noIndexes = true
                }
                "deny" -> {
                    if (tokens.size >= 3 && tokens[1].equals("from", true) && tokens[2].equals("all", true)) {
                        denyAll = true
                    }
                }
                "directoryindex" -> {
                    if (tokens.size >= 2) {
                        indexes.addAll(tokens.drop(1))
                    }
                }
                "errordocument" -> {
                    if (tokens.size >= 3) {
                        val code = tokens[1].toIntOrNull()
                        if (code != null) errors[code] = tokens[2]
                    }
                }
                "redirect" -> {
                    if (tokens.size >= 4 && tokens[1].toIntOrNull() != null) {
                        redirects.add(RedirectRule(tokens[1].toInt(), tokens[2], tokens[3]))
                    } else if (tokens.size >= 3) {
                        val status = when (tokens[1].lowercase()) {
                            "permanent" -> 301
                            "temp" -> 302
                            else -> null
                        }
                        if (status != null && tokens.size >= 4) {
                            redirects.add(RedirectRule(status, tokens[2], tokens[3]))
                        } else {
                            redirects.add(RedirectRule(302, tokens[1], tokens[2]))
                        }
                    }
                }
                "rewriterule" -> {
                    if (tokens.size >= 3) {
                        val pattern = tokens[1]
                        val target = tokens[2]
                        val flags = tokens.getOrNull(3).orEmpty().removePrefix("[").removeSuffix("]")
                        var rStatus: Int? = null
                        var isLast = false
                        flags.split(",").forEach { f ->
                            val ft = f.trim().uppercase()
                            when {
                                ft == "L" -> isLast = true
                                ft == "R" -> rStatus = 302
                                ft.startsWith("R=") -> rStatus = ft.substringAfter("R=").toIntOrNull() ?: 302
                            }
                        }
                        runCatching { Regex(pattern) }.getOrNull()?.let { rx ->
                            rewrites.add(RewriteRule(rx, target, rStatus, isLast))
                        }
                    }
                }
                "header" -> {
                    if (tokens.size >= 4 && (tokens[1].equals("set", true) || tokens[1].equals("always", true))) {
                        val nameIdx = if (tokens[1].equals("always", true) && tokens.getOrNull(2)?.equals("set", true) == true) 3 else 2
                        val name = tokens.getOrNull(nameIdx)
                        val value = tokens.getOrNull(nameIdx + 1)
                        if (!name.isNullOrBlank() && value != null) {
                            headers[name] = value
                        }
                    }
                }
            }
        }
        return Rules(
            disableDirectoryListing = noIndexes,
            denyAll = denyAll,
            directoryIndexes = indexes,
            errorDocuments = errors,
            redirects = redirects,
            rewrites = rewrites,
            headers = headers
        )
    }

    private fun tokenize(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuote = false
        var quoteChar = '"'
        for (c in line) {
            when {
                inQuote && c == quoteChar -> inQuote = false
                !inQuote && (c == '"' || c == '\'') -> {
                    inQuote = true
                    quoteChar = c
                }
                !inQuote && c.isWhitespace() -> {
                    if (sb.isNotEmpty()) {
                        out.add(sb.toString())
                        sb.setLength(0)
                    }
                }
                else -> sb.append(c)
            }
        }
        if (sb.isNotEmpty()) out.add(sb.toString())
        return out
    }

    /**
     * Blocks direct public HTTP downloads of sensitive secrets & internal files.
     */
    fun isSensitivePath(relativePath: String): Boolean {
        val clean = relativePath.trim().trimStart('/').lowercase()
        if (clean.isEmpty()) return false
        val name = clean.substringAfterLast('/')
        return name == ".env" ||
            name.startsWith(".env.") ||
            name == ".htaccess" ||
            name == ".htpasswd" ||
            name == "dls.project.json" ||
            clean.startsWith(".git/") ||
            clean == ".git" ||
            name.endsWith(".sqlite") ||
            name.endsWith(".sqlite3") ||
            name.endsWith(".db") ||
            name.endsWith(".bak")
    }

    /**
     * Constant-time HTTP Basic Auth verification.
     */
    fun verifyBasicAuth(authHeader: String?, expectedUser: String, expectedPass: String): Boolean {
        if (authHeader.isNullOrBlank() || !authHeader.startsWith("Basic ", ignoreCase = true)) return false
        val decoded = runCatching {
            val b64 = authHeader.substring(6).trim()
            String(Base64.decode(b64, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrNull() ?: return false
        val colon = decoded.indexOf(':')
        if (colon < 0) return false
        val u = decoded.substring(0, colon)
        val p = decoded.substring(colon + 1)
        val uOk = MessageDigest.isEqual(u.toByteArray(Charsets.UTF_8), expectedUser.toByteArray(Charsets.UTF_8))
        val pOk = MessageDigest.isEqual(p.toByteArray(Charsets.UTF_8), expectedPass.toByteArray(Charsets.UTF_8))
        return uOk && pOk
    }
}
