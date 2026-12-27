package com.DLS.Host.ir.data

import java.io.File

enum class ProjectTemplate(
    val id: String,
    val labelFa: String,
    val labelEn: String,
    val entryFile: String
) {
    HTML("html", "سایت HTML", "HTML Website", "index.html"),
    RTL_LANDING("rtl_landing", "لندینگ فارسی RTL", "Persian RTL Landing", "index.html"),
    PHP("php", "پروژه PHP", "PHP Project", "index.php"),
    REST_API("rest_api", "REST API (PHP + SQLite)", "REST API (PHP + SQLite)", "index.php"),
    PYTHON("python", "اسکریپت Python", "Python Project", "main.py"),
    NODE("node", "پروژه Node.js (V8)", "Node.js App (V8)", "index.js")
}

/**
 * Generates real multi-file starter projects and clones existing project folders
 * safely inside `/public_html/`.
 */
object ProjectTemplateFactory {

    fun sanitizeName(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9_-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-')
            .take(40)
    }

    fun createProject(
        webRootDir: File,
        template: ProjectTemplate,
        rawName: String
    ): Result<File> = runCatching {
        val name = sanitizeName(rawName)
        require(name.isNotEmpty()) { "Invalid project name" }
        val target = File(webRootDir, name).canonicalFile
        require(target.startsWith(webRootDir.canonicalFile)) { "Invalid path" }
        require(!target.exists()) { "Project '$name' already exists" }
        target.mkdirs()

        when (template) {
            ProjectTemplate.HTML -> {
                File(target, "index.html").writeText(
                    """<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$name</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <main class="card">
    <h1>$name</h1>
    <p>Served locally by DLS Host.</p>
    <button id="btn">Click me</button>
    <p id="out"></p>
  </main>
  <script src="app.js"></script>
</body>
</html>""".trimIndent(),
                    Charsets.UTF_8
                )
                File(target, "style.css").writeText(
                    """body { margin:0; font-family:system-ui,sans-serif; background:#0b1020; color:#eaf2ff; display:grid; place-items:center; min-height:100vh; }
.card { background:#131b33; border:1px solid #263561; border-radius:18px; padding:28px; max-width:420px; width:90%; text-align:center; }
button { background:#38bdf8; color:#06121f; border:none; border-radius:10px; padding:10px 18px; font-weight:700; cursor:pointer; }""".trimIndent(),
                    Charsets.UTF_8
                )
                File(target, "app.js").writeText(
                    """let count = 0;
document.getElementById('btn').addEventListener('click', () => {
  count++;
  document.getElementById('out').textContent = 'Clicked ' + count + ' times';
});""".trimIndent(),
                    Charsets.UTF_8
                )
            }

            ProjectTemplate.RTL_LANDING -> {
                File(target, "index.html").writeText(
                    """<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>$name | DLS Host</title>
  <style>
    body { margin:0; font-family:Tahoma,system-ui,sans-serif; background:linear-gradient(135deg,#090d1a,#111d3a); color:#f2f6ff; min-height:100vh; display:flex; align-items:center; justify-content:center; padding:20px; }
    .hero { max-width:560px; width:100%; background:rgba(255,255,255,.06); border:1px solid rgba(56,189,248,.35); border-radius:22px; padding:32px; text-align:center; }
    h1 { color:#38bdf8; margin:0 0 12px; }
    p { line-height:1.9; color:#cbd5e1; }
    .cta { display:inline-block; margin-top:16px; background:#38bdf8; color:#04121f; padding:11px 22px; border-radius:12px; text-decoration:none; font-weight:700; }
  </style>
</head>
<body>
  <section class="hero">
    <h1>$name</h1>
    <p>صفحه فرود واکنش‌گرا ساخته‌شده روی سرور محلی DLS Host. این فایل را می‌توانید مستقیم در ویرایشگر داخلی تغییر دهید.</p>
    <a class="cta" href="/">بازگشت به ریشه</a>
  </section>
</body>
</html>""".trimIndent(),
                    Charsets.UTF_8
                )
            }

            ProjectTemplate.PHP -> {
                File(target, "index.php").writeText(
                    """<?php
header('Content-Type: text/html; charset=utf-8');
${'$'}name = "$name";
${'$'}now = date('Y-m-d H:i:s');
echo "<!DOCTYPE html><html lang='fa' dir='rtl'><head><meta charset='UTF-8'><title>${'$'}name</title>";
echo "<style>body{font-family:system-ui;background:#0b1020;color:#eef4ff;padding:24px;} .box{background:#151d36;border:1px solid #2b3c6e;border-radius:16px;padding:20px;max-width:520px;margin:auto;}</style></head>";
echo "<body><div class='box'><h2>پروژه PHP: ${'$'}name</h2><p>زمان سرور: ${'$'}now</p><p><a style='color:#38bdf8' href='api.php'>تست خروجی JSON</a></p></div></body></html>";
?>""".trimIndent(),
                    Charsets.UTF_8
                )
                File(target, "api.php").writeText(
                    """<?php
header('Content-Type: application/json; charset=utf-8');
echo json_encode([
    'project' => '$name',
    'engine' => 'DLS Host PHP',
    'time' => date('Y-m-d H:i:s')
]);
?>""".trimIndent(),
                    Charsets.UTF_8
                )
            }

            ProjectTemplate.REST_API -> {
                File(target, "index.php").writeText(
                    """<?php
header('Content-Type: application/json; charset=utf-8');
${'$'}method = ${'$'}_SERVER['REQUEST_METHOD'];
db_query("CREATE TABLE IF NOT EXISTS api_items (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, created_at TEXT DEFAULT CURRENT_TIMESTAMP);");
if (${'$'}method === 'POST') {
    ${'$'}title = trim(${'$'}_POST['title'] ?? 'New Item');
    db_query("INSERT INTO api_items (title) VALUES ('" . str_replace("'", "''", ${'$'}title) . "');");
    echo json_encode(['ok' => true, 'created' => ${'$'}title]);
} else {
    ${'$'}rows = db_query("SELECT id, title, created_at FROM api_items ORDER BY id DESC LIMIT 20;");
    echo json_encode(['ok' => true, 'project' => '$name', 'items' => ${'$'}rows]);
}
?>""".trimIndent(),
                    Charsets.UTF_8
                )
                File(target, "README.txt").writeText(
                    "REST API ($name)\nGET  /$name/index.php\nPOST /$name/index.php  (form field: title=Hello)\nBacked by real SQLite 3 database.\n",
                    Charsets.UTF_8
                )
            }

            ProjectTemplate.PYTHON -> {
                File(target, "helpers.py").writeText(
                    """def greet(name):
    return f"Hello from {name} on DLS Host Python 3!"
""".trimIndent(),
                    Charsets.UTF_8
                )
                File(target, "main.py").writeText(
                    """import datetime
from helpers import greet

print(greet("$name"))
print("Now:", datetime.datetime.now().isoformat())
""".trimIndent(),
                    Charsets.UTF_8
                )
            }

            ProjectTemplate.NODE -> {
                File(target, "package.json").writeText(
                    """{
  "name": "$name",
  "version": "1.0.0",
  "main": "index.js",
  "scripts": {
    "start": "node index.js"
  }
}""".trimIndent(),
                    Charsets.UTF_8
                )
                File(target, "index.js").writeText(
                    """console.log("Hello from $name running on DLS Host V8!");
console.log("Timestamp:", new Date().toISOString());
""".trimIndent(),
                    Charsets.UTF_8
                )
            }
        }
        target
    }

    fun cloneProject(
        webRootDir: File,
        sourceName: String,
        destRawName: String
    ): Result<File> = runCatching {
        val cleanDest = sanitizeName(destRawName)
        require(cleanDest.isNotEmpty()) { "Invalid target name" }
        val root = webRootDir.canonicalFile
        val src = File(root, sourceName.trim().trimStart('/')).canonicalFile
        val dst = File(root, cleanDest).canonicalFile
        require(src.startsWith(root) && src.isDirectory) { "Source project not found: $sourceName" }
        require(dst.startsWith(root)) { "Invalid destination path" }
        require(!dst.exists()) { "Destination '$cleanDest' already exists" }
        src.copyRecursively(dst, overwrite = false)
        dst
    }
}
