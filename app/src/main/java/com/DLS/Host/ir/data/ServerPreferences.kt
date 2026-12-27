package com.DLS.Host.ir.data

import android.content.Context
import android.content.SharedPreferences

class ServerPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("local_server_prefs", Context.MODE_PRIVATE)

    fun loadConfig(): ServerConfig {
        val priorityName = prefs.getString(KEY_INDEX_PRIORITY, IndexPriority.INDEX_PHP_FIRST.name)
        val priority = runCatching { IndexPriority.valueOf(priorityName ?: "") }
            .getOrDefault(IndexPriority.INDEX_PHP_FIRST)
        val langName = prefs.getString(KEY_LANGUAGE, AppLanguage.FA.name)
        val language = runCatching { AppLanguage.valueOf(langName ?: "") }
            .getOrDefault(AppLanguage.FA)
        val themeName = prefs.getString(KEY_THEME_MODE, AppThemeMode.LIGHT.name)
        val themeMode = runCatching { AppThemeMode.valueOf(themeName ?: "") }
            .getOrDefault(AppThemeMode.LIGHT)
        return ServerConfig(
            port = prefs.getInt(KEY_PORT, 8080).coerceIn(1024, 65535),
            bindLan = prefs.getBoolean(KEY_BIND_LAN, false),
            autoStart = prefs.getBoolean(KEY_AUTO_START, false),
            phpLiteEnabled = prefs.getBoolean(KEY_PHP_ENABLED, true),
            databaseEnabled = prefs.getBoolean(KEY_DB_ENABLED, true),
            phpMyAdminEnabled = prefs.getBoolean(KEY_PMA_ENABLED, true),
            directoryListing = prefs.getBoolean(KEY_DIR_LISTING, true),
            spaFallback = prefs.getBoolean(KEY_SPA_FALLBACK, false),
            corsEnabled = prefs.getBoolean(KEY_CORS, true),
            indexPriority = priority,
            activeProjectSubdir = prefs.getString(KEY_ACTIVE_PROJECT, "") ?: "",
            dbAdminUser = prefs.getString(KEY_DB_USER, "root") ?: "root",
            dbAdminPassword = prefs.getString(KEY_DB_PASS, "") ?: "",
            dbAdminRequireLogin = prefs.getBoolean(KEY_DB_AUTH_REQUIRED, true),
            runInBackground = prefs.getBoolean(KEY_RUN_IN_BACKGROUND, false),
            language = language,
            themeMode = themeMode,
            activePhpRuntimeVersion = prefs.getString(KEY_ACTIVE_PHP_RUNTIME, "") ?: "",
            activePythonRuntimeVersion = prefs.getString(KEY_ACTIVE_PYTHON_RUNTIME, "") ?: "",
            activeNodeRuntimeVersion = prefs.getString(KEY_ACTIVE_NODE_RUNTIME, "") ?: "",
            activePhpMyAdminVersion = prefs.getString(KEY_ACTIVE_PMA_VER, "") ?: "",
            activeBootstrapVersion = prefs.getString(KEY_ACTIVE_BS_VER, "") ?: "",
            activeJqueryVersion = prefs.getString(KEY_ACTIVE_JQ_VER, "") ?: "",
            activeVueVersion = prefs.getString(KEY_ACTIVE_VUE_VER, "") ?: "",
            cpanelEnabled = prefs.getBoolean(KEY_CPANEL_ENABLED, true),
            cpanelUser = prefs.getString(KEY_CPANEL_USER, "admin") ?: "admin",
            cpanelPassword = prefs.getString(KEY_CPANEL_PASS, "admin123") ?: "admin123",
            cpanelRequireLogin = prefs.getBoolean(KEY_CPANEL_REQUIRE_LOGIN, true),
            liveReloadEnabled = prefs.getBoolean(KEY_LIVE_RELOAD, true),
            extCpanelUrl = prefs.getString(KEY_EXT_CPANEL_URL, "") ?: "",
            extCpanelUser = prefs.getString(KEY_EXT_CPANEL_USER, "") ?: "",
            extCpanelToken = prefs.getString(KEY_EXT_CPANEL_TOKEN, "") ?: "",
            blockSensitiveFiles = prefs.getBoolean(KEY_BLOCK_SENSITIVE, true),
            httpBasicAuthEnabled = prefs.getBoolean(KEY_BASIC_AUTH_ENABLED, false),
            httpBasicAuthUser = prefs.getString(KEY_BASIC_AUTH_USER, "demo") ?: "demo",
            httpBasicAuthPassword = prefs.getString(KEY_BASIC_AUTH_PASS, "") ?: "",
            gzipEnabled = prefs.getBoolean(KEY_GZIP_ENABLED, true),
            cacheMaxAgeSeconds = prefs.getInt(KEY_CACHE_MAX_AGE, 0),
            rateLimitEnabled = prefs.getBoolean(KEY_RATE_LIMIT_ENABLED, false),
            rateLimitPerMinute = prefs.getInt(KEY_RATE_LIMIT_RPM, 120).coerceIn(5, 5000),
            blockedIpsCsv = prefs.getString(KEY_BLOCKED_IPS, "") ?: "",
            smtpCatcherEnabled = prefs.getBoolean(KEY_SMTP_ENABLED, true),
            smtpCatcherPort = prefs.getInt(KEY_SMTP_PORT, 2525).coerceIn(1025, 65535)
        )
    }

    fun saveConfig(config: ServerConfig) {
        prefs.edit()
            .putInt(KEY_PORT, config.port.coerceIn(1024, 65535))
            .putBoolean(KEY_BIND_LAN, config.bindLan)
            .putBoolean(KEY_AUTO_START, config.autoStart)
            .putBoolean(KEY_PHP_ENABLED, config.phpLiteEnabled)
            .putBoolean(KEY_DB_ENABLED, config.databaseEnabled)
            .putBoolean(KEY_PMA_ENABLED, config.phpMyAdminEnabled)
            .putBoolean(KEY_DIR_LISTING, config.directoryListing)
            .putBoolean(KEY_SPA_FALLBACK, config.spaFallback)
            .putBoolean(KEY_CORS, config.corsEnabled)
            .putString(KEY_INDEX_PRIORITY, config.indexPriority.name)
            .putString(KEY_ACTIVE_PROJECT, config.activeProjectSubdir)
            .putString(KEY_DB_USER, config.dbAdminUser.ifBlank { "root" })
            .putString(KEY_DB_PASS, config.dbAdminPassword)
            .putBoolean(KEY_DB_AUTH_REQUIRED, config.dbAdminRequireLogin)
            .putBoolean(KEY_RUN_IN_BACKGROUND, config.runInBackground)
            .putString(KEY_LANGUAGE, config.language.name)
            .putString(KEY_THEME_MODE, config.themeMode.name)
            .putString(KEY_ACTIVE_PHP_RUNTIME, config.activePhpRuntimeVersion)
            .putString(KEY_ACTIVE_PYTHON_RUNTIME, config.activePythonRuntimeVersion)
            .putString(KEY_ACTIVE_NODE_RUNTIME, config.activeNodeRuntimeVersion)
            .putString(KEY_ACTIVE_PMA_VER, config.activePhpMyAdminVersion)
            .putString(KEY_ACTIVE_BS_VER, config.activeBootstrapVersion)
            .putString(KEY_ACTIVE_JQ_VER, config.activeJqueryVersion)
            .putString(KEY_ACTIVE_VUE_VER, config.activeVueVersion)
            .putBoolean(KEY_CPANEL_ENABLED, config.cpanelEnabled)
            .putString(KEY_CPANEL_USER, config.cpanelUser.ifBlank { "admin" })
            .putString(KEY_CPANEL_PASS, config.cpanelPassword)
            .putBoolean(KEY_CPANEL_REQUIRE_LOGIN, config.cpanelRequireLogin)
            .putBoolean(KEY_LIVE_RELOAD, config.liveReloadEnabled)
            .putString(KEY_EXT_CPANEL_URL, config.extCpanelUrl.trim())
            .putString(KEY_EXT_CPANEL_USER, config.extCpanelUser.trim())
            .putString(KEY_EXT_CPANEL_TOKEN, config.extCpanelToken.trim())
            .putBoolean(KEY_BLOCK_SENSITIVE, config.blockSensitiveFiles)
            .putBoolean(KEY_BASIC_AUTH_ENABLED, config.httpBasicAuthEnabled)
            .putString(KEY_BASIC_AUTH_USER, config.httpBasicAuthUser.ifBlank { "demo" })
            .putString(KEY_BASIC_AUTH_PASS, config.httpBasicAuthPassword)
            .putBoolean(KEY_GZIP_ENABLED, config.gzipEnabled)
            .putInt(KEY_CACHE_MAX_AGE, config.cacheMaxAgeSeconds.coerceAtLeast(0))
            .putBoolean(KEY_RATE_LIMIT_ENABLED, config.rateLimitEnabled)
            .putInt(KEY_RATE_LIMIT_RPM, config.rateLimitPerMinute.coerceIn(5, 5000))
            .putString(KEY_BLOCKED_IPS, config.blockedIpsCsv)
            .putBoolean(KEY_SMTP_ENABLED, config.smtpCatcherEnabled)
            .putInt(KEY_SMTP_PORT, config.smtpCatcherPort.coerceIn(1025, 65535))
            .apply()
    }

    fun isInitialSetupDone(): Boolean = prefs.getBoolean(KEY_INITIAL_SETUP_DONE, false)

    fun setInitialSetupDone(done: Boolean) {
        prefs.edit().putBoolean(KEY_INITIAL_SETUP_DONE, done).apply()
    }

    fun loadVirtualHosts(): List<VirtualHost> {
        val raw = prefs.getString(KEY_VIRTUAL_HOSTS, null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        VirtualHost(
                            id = o.optString("id"),
                            domain = o.optString("domain"),
                            folder = o.optString("folder"),
                            spaFallback = o.optBoolean("spaFallback", false),
                            corsEnabled = o.optBoolean("corsEnabled", true),
                            phpEnabled = o.optBoolean("phpEnabled", true),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveVirtualHosts(list: List<VirtualHost>) {
        val arr = org.json.JSONArray()
        list.forEach { vh ->
            arr.put(
                org.json.JSONObject()
                    .put("id", vh.id)
                    .put("domain", vh.domain)
                    .put("folder", vh.folder)
                    .put("spaFallback", vh.spaFallback)
                    .put("corsEnabled", vh.corsEnabled)
                    .put("phpEnabled", vh.phpEnabled)
                    .put("enabled", vh.enabled)
            )
        }
        prefs.edit().putString(KEY_VIRTUAL_HOSTS, arr.toString()).apply()
    }

    fun loadCronJobs(): List<CronJob> {
        val raw = prefs.getString(KEY_CRON_JOBS, null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val type = runCatching { CronTargetType.valueOf(o.optString("targetType")) }
                        .getOrDefault(CronTargetType.PHP)
                    add(
                        CronJob(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            targetType = type,
                            targetPath = o.optString("targetPath"),
                            intervalSeconds = o.optLong("intervalSeconds", 60L).coerceAtLeast(10L),
                            enabled = o.optBoolean("enabled", true),
                            lastRunAt = o.optString("lastRunAt", ""),
                            lastStatus = o.optString("lastStatus", "IDLE"),
                            lastOutput = o.optString("lastOutput", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveCronJobs(list: List<CronJob>) {
        val arr = org.json.JSONArray()
        list.forEach { job ->
            arr.put(
                org.json.JSONObject()
                    .put("id", job.id)
                    .put("name", job.name)
                    .put("targetType", job.targetType.name)
                    .put("targetPath", job.targetPath)
                    .put("intervalSeconds", job.intervalSeconds)
                    .put("enabled", job.enabled)
                    .put("lastRunAt", job.lastRunAt)
                    .put("lastStatus", job.lastStatus)
                    .put("lastOutput", job.lastOutput)
            )
        }
        prefs.edit().putString(KEY_CRON_JOBS, arr.toString()).apply()
    }

    fun loadTunnelSubdomain(): String = prefs.getString(KEY_TUNNEL_SUBDOMAIN, "") ?: ""

    fun loadTunnelHost(): String =
        (prefs.getString(KEY_TUNNEL_HOST, "localtunnel.me") ?: "localtunnel.me").ifBlank { "localtunnel.me" }

    fun loadTunnelVhost(): String = prefs.getString(KEY_TUNNEL_VHOST, "") ?: ""

    fun saveTunnelPrefs(subdomain: String, host: String, vhostDomain: String) {
        prefs.edit()
            .putString(KEY_TUNNEL_SUBDOMAIN, subdomain)
            .putString(KEY_TUNNEL_HOST, host.ifBlank { "localtunnel.me" })
            .putString(KEY_TUNNEL_VHOST, vhostDomain)
            .apply()
    }

    fun loadProxyRules(): List<ProxyRule> {
        val raw = prefs.getString(KEY_PROXY_RULES, null) ?: return emptyList()
        return runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ProxyRule(
                            id = o.optString("id"),
                            pathPrefix = o.optString("pathPrefix"),
                            targetBaseUrl = o.optString("targetBaseUrl"),
                            stripPrefix = o.optBoolean("stripPrefix", false),
                            enabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveProxyRules(rules: List<ProxyRule>) {
        val arr = org.json.JSONArray()
        rules.forEach { r ->
            arr.put(
                org.json.JSONObject()
                    .put("id", r.id)
                    .put("pathPrefix", r.pathPrefix)
                    .put("targetBaseUrl", r.targetBaseUrl)
                    .put("stripPrefix", r.stripPrefix)
                    .put("enabled", r.enabled)
            )
        }
        prefs.edit().putString(KEY_PROXY_RULES, arr.toString()).apply()
    }

    private companion object {
        const val KEY_INITIAL_SETUP_DONE = "initial_setup_done"
        const val KEY_PORT = "port"
        const val KEY_BIND_LAN = "bind_lan"
        const val KEY_AUTO_START = "auto_start"
        const val KEY_PHP_ENABLED = "php_enabled"
        const val KEY_DB_ENABLED = "db_enabled"
        const val KEY_PMA_ENABLED = "pma_enabled"
        const val KEY_DIR_LISTING = "dir_listing"
        const val KEY_SPA_FALLBACK = "spa_fallback"
        const val KEY_CORS = "cors"
        const val KEY_INDEX_PRIORITY = "index_priority"
        const val KEY_ACTIVE_PROJECT = "active_project"
        const val KEY_DB_USER = "db_admin_user"
        const val KEY_DB_PASS = "db_admin_pass"
        const val KEY_DB_AUTH_REQUIRED = "db_admin_auth_required"
        const val KEY_RUN_IN_BACKGROUND = "run_in_background"
        const val KEY_LANGUAGE = "app_language"
        const val KEY_THEME_MODE = "app_theme_mode"
        const val KEY_VIRTUAL_HOSTS = "virtual_hosts_json"
        const val KEY_CRON_JOBS = "cron_jobs_json"
        const val KEY_TUNNEL_SUBDOMAIN = "tunnel_subdomain"
        const val KEY_TUNNEL_HOST = "tunnel_host"
        const val KEY_TUNNEL_VHOST = "tunnel_vhost"
        const val KEY_ACTIVE_PHP_RUNTIME = "active_php_runtime_ver"
        const val KEY_ACTIVE_PYTHON_RUNTIME = "active_python_runtime_ver"
        const val KEY_ACTIVE_NODE_RUNTIME = "active_node_runtime_ver"
        const val KEY_ACTIVE_PMA_VER = "active_pma_ver"
        const val KEY_ACTIVE_BS_VER = "active_bootstrap_ver"
        const val KEY_ACTIVE_JQ_VER = "active_jquery_ver"
        const val KEY_ACTIVE_VUE_VER = "active_vue_ver"
        const val KEY_CPANEL_ENABLED = "cpanel_enabled"
        const val KEY_CPANEL_USER = "cpanel_user"
        const val KEY_CPANEL_PASS = "cpanel_pass"
        const val KEY_CPANEL_REQUIRE_LOGIN = "cpanel_require_login"
        const val KEY_LIVE_RELOAD = "live_reload_enabled"
        const val KEY_EXT_CPANEL_URL = "ext_cpanel_url"
        const val KEY_EXT_CPANEL_USER = "ext_cpanel_user"
        const val KEY_EXT_CPANEL_TOKEN = "ext_cpanel_token"
        const val KEY_BLOCK_SENSITIVE = "block_sensitive_files"
        const val KEY_BASIC_AUTH_ENABLED = "http_basic_auth_enabled"
        const val KEY_BASIC_AUTH_USER = "http_basic_auth_user"
        const val KEY_BASIC_AUTH_PASS = "http_basic_auth_pass"
        const val KEY_PROXY_RULES = "reverse_proxy_rules_json"
        const val KEY_GZIP_ENABLED = "gzip_enabled"
        const val KEY_CACHE_MAX_AGE = "cache_max_age_sec"
        const val KEY_RATE_LIMIT_ENABLED = "rate_limit_enabled"
        const val KEY_RATE_LIMIT_RPM = "rate_limit_rpm"
        const val KEY_BLOCKED_IPS = "blocked_ips_csv"
        const val KEY_SMTP_ENABLED = "smtp_catcher_enabled"
        const val KEY_SMTP_PORT = "smtp_catcher_port"
    }
}
