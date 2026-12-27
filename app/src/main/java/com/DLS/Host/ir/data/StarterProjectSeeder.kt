package com.DLS.Host.ir.data

import android.content.Context
import java.io.File

object StarterProjectSeeder {
    const val WEB_ROOT_FOLDER = "public_html"

    fun getWebRoot(context: Context): File {
        val dir = File(context.filesDir, WEB_ROOT_FOLDER)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun seedIfEmpty(context: Context, forceReset: Boolean = false) {
        val root = getWebRoot(context)
        if (!forceReset && root.listFiles()?.isNotEmpty() == true) return

        val apiDir = File(root, "api").apply { mkdirs() }
        val demoDir = File(root, "portfolio").apply { mkdirs() }

        File(root, "index.html").writeText(INDEX_HTML)
        File(root, "style.css").writeText(STYLE_CSS)
        File(root, "app.js").writeText(APP_JS)
        File(root, "info.php").writeText(INFO_PHP)
        File(root, "node_demo.js").writeText(NODE_DEMO_JS)
        File(root, "python_demo.py").writeText(PYTHON_DEMO_PY)
        File(root, "package.json").writeText(PACKAGE_JSON)
        File(apiDir, "status.json").writeText(STATUS_JSON)
        File(apiDir, "users.php").writeText(API_USERS_PHP)
        File(demoDir, "index.html").writeText(PORTFOLIO_HTML)
    }

    fun ensurePythonDemo(context: Context) {
        val f = File(getWebRoot(context), "python_demo.py")
        if (!f.exists()) f.writeText(PYTHON_DEMO_PY)
    }

    private val INDEX_HTML = """
<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>سرور لوکال | پروژه وب فعال</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="container">
    <header class="hero">
      <div class="badge"><span class="dot"></span> سرور با موفقیت اجرا شد</div>
      <h1>خوش آمدید به سرور لوکال</h1>
      <p>پروژه وب شما به‌صورت محلی روی دستگاه اندروید با پشتیبانی از HTML، CSS، JavaScript، JSON، مفسر سبک PHP و دیتابیس SQLite در حال سرویس‌دهی است.</p>
      <div class="actions">
        <a class="btn primary" href="/phpmyadmin">ورود به phpMyAdmin</a>
        <a class="btn secondary" href="/info.php">صفحه تست PHP</a>
        <a class="btn ghost" href="/portfolio/">پروژه نمونه پورتفولیو</a>
      </div>
    </header>

    <section class="grid">
      <article class="card">
        <h3>پاسخ زنده API</h3>
        <p class="muted">درخواست AJAX واقعی به <code>/api/status.json</code></p>
        <pre id="api-output">در حال بارگذاری...</pre>
        <button class="btn small" onclick="checkApi()">تست دوباره API</button>
      </article>

      <article class="card">
        <h3>اطلاعات درخواست</h3>
        <ul class="info-list">
          <li><span>آدرس:</span><code id="host-info">-</code></li>
          <li><span>پروتکل:</span><code id="proto-info">-</code></li>
          <li><span>زمان مرورگر:</span><code id="time-info">-</code></li>
        </ul>
      </article>
    </section>

    <footer>
      فایل‌های خود را در بخش <strong>مدیریت فایل‌ها</strong> ویرایش یا پروژه‌های جدید را وارد کنید.
    </footer>
  </div>
  <script src="app.js"></script>
</body>
</html>
""".trimIndent()

    private val STYLE_CSS = """
:root {
  --bg: #090b0a;
  --card: #141917;
  --border: #232b28;
  --mint: #7ad6ac;
  --text: #f0f4f2;
  --muted: #9aa8a2;
}
* { box-sizing: border-box; margin: 0; padding: 0; }
body {
  font-family: system-ui, -apple-system, 'Segoe UI', sans-serif;
  background: radial-gradient(circle at top right, #12261e 0%, var(--bg) 52%);
  color: var(--text);
  min-height: 100vh;
  padding: 24px 16px;
}
.container { max-width: 820px; margin: 0 auto; }
.hero {
  background: var(--card);
  border: 1px solid var(--border);
  border-radius: 20px;
  padding: 28px;
  margin-bottom: 16px;
}
.badge {
  display: inline-flex; align-items: center; gap: 8px;
  background: #162c23; color: var(--mint);
  padding: 6px 12px; border-radius: 999px; font-size: 13px; margin-bottom: 16px;
}
.dot { width: 8px; height: 8px; border-radius: 50%; background: var(--mint); }
h1 { font-size: 26px; margin-bottom: 10px; }
p { color: var(--muted); line-height: 1.7; font-size: 14px; }
.actions { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 20px; }
.btn {
  text-decoration: none; border: none; cursor: pointer;
  padding: 10px 18px; border-radius: 999px; font-size: 13px; font-weight: 600;
  display: inline-flex; align-items: center; transition: opacity .15s;
}
.btn:hover { opacity: .9; }
.btn.primary { background: var(--mint); color: #082217; }
.btn.secondary { background: #1c2421; color: var(--text); border: 1px solid var(--border); }
.btn.ghost { background: transparent; color: var(--mint); border: 1px solid #2b3d35; }
.btn.small { margin-top: 12px; background: #1c2421; color: var(--mint); border: 1px solid var(--border); }
.grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(260px, 1fr)); gap: 16px; }
.card {
  background: var(--card); border: 1px solid var(--border);
  border-radius: 18px; padding: 20px;
}
.card h3 { font-size: 16px; margin-bottom: 6px; }
.muted { font-size: 12px; margin-bottom: 12px; }
code, pre {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  direction: ltr; text-align: left;
}
pre {
  background: #0b0e0d; border: 1px solid var(--border); border-radius: 12px;
  padding: 12px; font-size: 12px; color: var(--mint); overflow-x: auto;
}
.info-list { list-style: none; display: grid; gap: 10px; margin-top: 12px; }
.info-list li {
  display: flex; justify-content: space-between; align-items: center;
  border-bottom: 1px solid #1e2623; padding-bottom: 8px; font-size: 13px;
}
footer { text-align: center; color: #6b7973; font-size: 12px; margin-top: 22px; }
""".trimIndent()

    private val APP_JS = """
async function checkApi() {
  const output = document.getElementById('api-output');
  output.textContent = 'Loading...';
  try {
    const res = await fetch('/api/status.json?t=' + Date.now());
    const data = await res.json();
    output.textContent = JSON.stringify(data, null, 2);
  } catch (err) {
    output.textContent = 'Error: ' + err.message;
  }
}

document.getElementById('host-info').textContent = window.location.host;
document.getElementById('proto-info').textContent = window.location.protocol;
document.getElementById('time-info').textContent = new Date().toLocaleTimeString('fa-IR');
checkApi();
""".trimIndent()

    private val INFO_PHP = """
<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>اطلاعات PHP</title>
  <link rel="stylesheet" href="style.css" />
</head>
<body>
  <div class="container">
    <div class="hero">
      <div class="badge"><span class="dot"></span> PHP Active</div>
      <h1>تست اجرای اسکریپت PHP</h1>
      <p>این صفحه با مفسر سبک داخلی PHP اجرا شده است.</p>
      <?php
        ${'$'}serverName = "LocalServer Android HTTP";
        ${'$'}user = isset(${'$'}_GET["user"]) ? ${'$'}_GET["user"] : "توسعه‌دهنده";
        echo "<div class='card' style='margin-top:16px'>";
        echo "<p>سلام <strong>" . ${'$'}user . "</strong> 👋</p>";
        echo "<p style='margin-top:8px'>سرور: <code>" . ${'$'}serverName . "</code></p>";
        echo "<p style='margin-top:8px'>زمان سرور: <code>" . date("Y-m-d H:i:s") . "</code></p>";
        echo "<p style='margin-top:8px'>متد درخواست: <code>" . ${'$'}_SERVER["REQUEST_METHOD"] . "</code></p>";
        echo "</div>";
      ?>
      <div class="actions">
        <a class="btn primary" href="/">بازگشت به صفحه اصلی</a>
        <a class="btn secondary" href="/info.php?user=WAMP">تست پارامتر GET</a>
      </div>
    </div>
    <?php phpinfo(); ?>
  </div>
</body>
</html>
""".trimIndent()

    private val STATUS_JSON = """
{
  "status": "online",
  "server": "LocalServer HTTP/1.1",
  "engine": "Embedded Kotlin Socket + PHP + V8 JS + SQLite",
  "cors": true,
  "projects": ["root (public_html)", "portfolio"]
}
""".trimIndent()

    private val API_USERS_PHP = """
<?php
header('Content-Type: application/json; charset=utf-8');
${'$'}users = db_query("SELECT id, username, email, role FROM users");
${'$'}tables = db_tables();
echo json_encode([
  "ok" => true,
  "engine" => "PHP + SQLite Bridge",
  "time" => date("Y-m-d H:i:s"),
  "tables" => ${'$'}tables,
  "count" => count(${'$'}users),
  "users" => ${'$'}users
]);
?>
""".trimIndent()

    private val NODE_DEMO_JS = """
const os = require('os');
const path = require('path');
const fs = require('fs');

console.log('Hello from Node.js (Embedded V8)!');
console.log('Node Version:', process.version);
console.log('Platform / Arch:', os.platform(), '/', os.arch());
console.log('CWD:', process.cwd());
console.log('Joined path:', path.join('api', 'users.php'));

const files = fs.readdirSync('.');
console.log('Files in web root:', files);

const totalRamMb = Math.round(os.totalmem() / (1024 * 1024));
const freeRamMb = Math.round(os.freemem() / (1024 * 1024));
console.log('JVM Memory Free / Total:', freeRamMb + 'MB / ' + totalRamMb + 'MB');
console.log('Base64 test:', Buffer.from('LocalServer').toString('base64'));
""".trimIndent()

    private val PYTHON_DEMO_PY = """
import math
import json
import os
import sys
import platform

print("Hello from Python!")
print("Version:", sys.version)
print("Platform:", platform.system(), platform.machine())
print("CWD:", os.getcwd())
print("sqrt(144) =", math.sqrt(144), "| pi =", round(math.pi, 4))

def greet(name):
    return f"Salam {name}! 2**10 = {2**10}"

print(greet("Developer"))

tables = db_tables()
info = {
    "engine": "Python (CPython)",
    "tables": tables,
    "files": os.listdir(".")
}
print(json.dumps(info, indent=2))
""".trimIndent()

    private val PACKAGE_JSON = """
{
  "name": "localserver-web-project",
  "version": "1.0.0",
  "main": "node_demo.js",
  "scripts": {
    "start": "node node_demo.js",
    "php-api": "php api/users.php"
  }
}
""".trimIndent()

    private val PORTFOLIO_HTML = """
<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>پروژه نمونه | پورتفولیو</title>
  <style>
    body { margin:0; font-family: system-ui, sans-serif; background:#0c1014; color:#eef2f7; padding:32px 16px; }
    .box { max-width:640px; margin:0 auto; background:#141b22; border:1px solid #24303c; border-radius:20px; padding:28px; }
    h1 { color:#7ad6ac; margin:0 0 12px; font-size:24px; }
    p { color:#9fb0c0; line-height:1.8; }
    a { display:inline-block; margin-top:18px; color:#0c1014; background:#7ad6ac; padding:10px 18px; border-radius:999px; text-decoration:none; font-weight:600; font-size:13px; }
  </style>
</head>
<body>
  <div class="box">
    <h1>پروژه وب چندصفحه‌ای</h1>
    <p>این صفحه در پوشه <code>/portfolio/</code> قرار دارد و نشان می‌دهد که می‌توانید چندین پروژه وب هم‌زمان را روی یک سرور لوکال میزبانی و مدیریت کنید.</p>
    <a href="/">بازگشت به خانه</a>
  </div>
</body>
</html>
""".trimIndent()
}
