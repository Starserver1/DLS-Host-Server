package com.DLS.Host.ir.data

enum class ServerState {
    STOPPED,
    STARTING,
    RUNNING,
    ERROR
}

enum class IndexPriority(val label: String, val files: List<String>) {
    INDEX_PHP_FIRST("index.php سپس index.html", listOf("index.php", "index.html", "index.htm")),
    INDEX_HTML_FIRST("index.html سپس index.php", listOf("index.html", "index.htm", "index.php"))
}

enum class AppLanguage(val code: String, val labelFa: String, val labelEn: String) {
    FA("fa", "فارسی", "Persian"),
    AR("ar", "العربية", "Arabic"),
    UR("ur", "اردو", "Urdu"),
    EN("en", "English", "English");

    val isRtl: Boolean get() = this != EN
}

enum class AppThemeMode(val labelFa: String, val labelEn: String) {
    DARK("تاریک", "Dark"),
    LIGHT("روشن", "Light"),
    LIGHT_BLUE_PINK("آبی و صورتی", "Blue & Pink"),
    MIDNIGHT_NEON("نئون بنفش", "Midnight Neon"),
    SUNSET_EMBER("غروب کهربایی", "Sunset Ember"),
    OCEAN_TEAL("اقیانوس فیروزه‌ای", "Ocean Teal"),
    GALAXY_NEBULA("سحابی کهکشانی", "Galaxy Nebula"),
    GALAXY_ANDROMEDA("آندرومدا", "Andromeda"),
    GALAXY_AURORA("شفق کیهانی", "Cosmic Aurora"),
    MARS_DUSK("غروب مریخ", "Mars Dusk"),
    SATURN_RINGS("حلقه‌های زحل", "Saturn Rings"),
    VENUS_GLOW("درخشش زهره", "Venus Glow"),
    NEPTUNE_DEEP("ژرفای نپتون", "Neptune Deep")
}

data class ServerConfig(
    val port: Int = 8080,
    val bindLan: Boolean = false,
    val autoStart: Boolean = false,
    val phpLiteEnabled: Boolean = true,
    val databaseEnabled: Boolean = true,
    val phpMyAdminEnabled: Boolean = true,
    val directoryListing: Boolean = true,
    val spaFallback: Boolean = false,
    val corsEnabled: Boolean = true,
    val indexPriority: IndexPriority = IndexPriority.INDEX_PHP_FIRST,
    val activeProjectSubdir: String = "",
    val dbAdminUser: String = "root",
    val dbAdminPassword: String = "",
    val dbAdminRequireLogin: Boolean = true,
    val runInBackground: Boolean = false,
    val language: AppLanguage = AppLanguage.FA,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val activePhpRuntimeVersion: String = "",
    val activePythonRuntimeVersion: String = "",
    val activeNodeRuntimeVersion: String = "",
    val activePhpMyAdminVersion: String = "",
    val activeBootstrapVersion: String = "",
    val activeJqueryVersion: String = "",
    val activeVueVersion: String = "",
    val cpanelEnabled: Boolean = true,
    val cpanelUser: String = "admin",
    val cpanelPassword: String = "admin123",
    val cpanelRequireLogin: Boolean = true,
    val liveReloadEnabled: Boolean = true,
    val extCpanelUrl: String = "",
    val extCpanelUser: String = "",
    val extCpanelToken: String = "",
    val blockSensitiveFiles: Boolean = true,
    val httpBasicAuthEnabled: Boolean = false,
    val httpBasicAuthUser: String = "demo",
    val httpBasicAuthPassword: String = "",
    val gzipEnabled: Boolean = true,
    val cacheMaxAgeSeconds: Int = 0,
    val rateLimitEnabled: Boolean = false,
    val rateLimitPerMinute: Int = 120,
    val blockedIpsCsv: String = "",
    val smtpCatcherEnabled: Boolean = true,
    val smtpCatcherPort: Int = 2525
)

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val method: String,
    val path: String,
    val statusCode: Int,
    val clientIp: String,
    val durationMs: Long,
    val bytesSent: Long,
    val level: LogLevel = LogLevel.INFO,
    val note: String = ""
)

enum class LogLevel {
    INFO,
    SUCCESS,
    WARN,
    ERROR,
    SYSTEM
}

data class WebFileItem(
    val name: String,
    val relativePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String
)

data class WebRootStats(
    val absolutePath: String,
    val itemCount: Int,
    val totalBytes: Long
)

data class TerminalLine(
    val id: Long,
    val text: String,
    val type: TerminalLineType
)

enum class TerminalLineType {
    COMMAND,
    OUTPUT,
    SUCCESS,
    ERROR,
    INFO
}

data class DbColumnInfo(
    val name: String,
    val type: String,
    val isPrimaryKey: Boolean,
    val notNull: Boolean
)

data class DbDatabaseInfo(
    val name: String,
    val fileName: String,
    val sizeBytes: Long,
    val tableCount: Int,
    val isActive: Boolean
)

data class DbTableInfo(
    val name: String,
    val rowCount: Int,
    val columns: List<DbColumnInfo>
)

data class DbQueryResult(
    val columns: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList(),
    val affectedRows: Int = 0,
    val executionMs: Long = 0L,
    val message: String = "",
    val isError: Boolean = false
)

enum class PackageDownloadState {
    IDLE,
    DOWNLOADING,
    EXTRACTING,
    INSTALLED,
    ERROR
}

data class PackageProgressInfo(
    val state: PackageDownloadState = PackageDownloadState.IDLE,
    val version: String = "5.2.3",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 15_700_000L,
    val speedKbps: Long = 0L,
    val extractedFilesCount: Int = 0,
    val diskSizeBytes: Long = 0L,
    val installPath: String = "",
    val errorMessage: String? = null
)

enum class ModuleCategory(val label: String) {
    ALL("همه"),
    INSTALLED("نصب‌شده"),
    WEB_JS("وب / JS"),
    DB_PHP("دیتابیس / PHP"),
    PYTHON("پایتون / pip"),
    GITHUB("گیت‌هاب / لینک")
}

data class DownloadModuleItem(
    val id: String,
    val title: String,
    val version: String,
    val description: String,
    val category: ModuleCategory,
    val urls: List<Pair<String, String>>, // url to relative filename inside targetDir
    val isZipArchive: Boolean,
    val installToWebRoot: Boolean,
    val folderName: String,
    val estimatedBytes: Long,
    val htmlSnippet: String = "",
    val state: PackageDownloadState = PackageDownloadState.IDLE,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedKbps: Long = 0L,
    val installedFilesCount: Int = 0,
    val diskSizeBytes: Long = 0L,
    val installRelativePath: String = "",
    val errorMessage: String? = null
)

enum class AppTab(val route: String) {
    DASHBOARD("dashboard"),
    FILES("files"),
    DATABASE("database"),
    DOWNLOADS("downloads"),
    SETTINGS("settings")
}

sealed class OverlayScreen {
    data object None : OverlayScreen()
    data object Logs : OverlayScreen()
    data object Terminal : OverlayScreen()
    data object QrShare : OverlayScreen()
    data object ApiTester : OverlayScreen()
    data object VirtualHosts : OverlayScreen()
    data object CronJobs : OverlayScreen()
    data object PublicTunnel : OverlayScreen()
    data object Diagnostics : OverlayScreen()
    data object Runtimes : OverlayScreen()
    data object Cpanel : OverlayScreen()
    data object ProTools : OverlayScreen()
    data object HostingExtras : OverlayScreen()
    data class CodeEditor(val relativePath: String, val fileName: String) : OverlayScreen()
    data class WebPreview(val url: String, val title: String) : OverlayScreen()
}

data class VirtualHost(
    val id: String,
    val domain: String,
    val folder: String,
    val spaFallback: Boolean = false,
    val corsEnabled: Boolean = true,
    val phpEnabled: Boolean = true,
    val enabled: Boolean = true
)

enum class CronTargetType(val labelFa: String, val labelEn: String) {
    PHP("اسکریپت PHP", "PHP Script"),
    PYTHON("اسکریپت Python", "Python Script"),
    NODE("اسکریپت Node.js", "Node.js Script"),
    DB_BACKUP("بکاپ دیتابیس SQL", "DB SQL Backup")
}

data class CronJob(
    val id: String,
    val name: String,
    val targetType: CronTargetType,
    val targetPath: String,
    val intervalSeconds: Long = 60L,
    val enabled: Boolean = true,
    val lastRunAt: String = "",
    val lastStatus: String = "IDLE",
    val lastOutput: String = ""
)

data class ApiRequestLog(
    val id: Long,
    val method: String,
    val url: String,
    val statusCode: Int,
    val durationMs: Long,
    val timestamp: String
)

enum class TunnelStatus {
    STOPPED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class PublicTunnelState(
    val status: TunnelStatus = TunnelStatus.STOPPED,
    val publicUrl: String = "",
    val assignedSubdomain: String = "",
    val requestedSubdomain: String = "",
    val tunnelHost: String = "localtunnel.me",
    val targetVhostDomain: String = "",
    val tunnelPassword: String = "",
    val activeSockets: Int = 0,
    val totalConnections: Long = 0L,
    val bytesTransferred: Long = 0L,
    val startedAtMs: Long = 0L,
    val errorMessage: String? = null
)

data class CapturedRequest(
    val id: Long,
    val timestamp: String,
    val method: String,
    val path: String,
    val query: String,
    val headers: Map<String, String>,
    val body: String,
    val statusCode: Int,
    val durationMs: Long,
    val bytesSent: Long,
    val clientIp: String
)

data class ProxyRule(
    val id: String,
    val pathPrefix: String,
    val targetBaseUrl: String,
    val stripPrefix: Boolean = false,
    val enabled: Boolean = true
)

data class BenchmarkReport(
    val url: String,
    val totalRequests: Int,
    val concurrency: Int,
    val successCount: Int,
    val errorCount: Int,
    val durationMs: Long,
    val requestsPerSec: Double,
    val avgLatencyMs: Double,
    val minLatencyMs: Long,
    val maxLatencyMs: Long,
    val p95LatencyMs: Long,
    val totalBytes: Long
)

data class AuditFinding(
    val title: String,
    val detail: String,
    val severity: String // "OK", "WARN", "HIGH"
)

data class ProjectAuditReport(
    val score: Int,
    val scannedFiles: Int,
    val findings: List<AuditFinding>
)



