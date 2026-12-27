package com.DLS.Host.ir.server

/**
 * Built-in responsive web cPanel-style control console served at /cpanel.
 * Supports login auth, server stats, file manager + inline editor, virtual hosts,
 * runtime version switcher (PHP / Python / Node.js / phpMyAdmin), .env editor,
 * live logs + request inspector, server toggles, and ZIP/SQL backups.
 */
object CpanelHtml {
    const val HTML: String = """<!DOCTYPE html>
<html lang="fa" dir="rtl">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>DLS Host — cPanel Control Panel</title>
<style>
:root{--bg:#0d1117;--card:#161b22;--card2:#1c232d;--border:#2d3643;--accent:#ff6c2c;--mint:#3fb950;--blue:#58a6ff;--red:#f85149;--amber:#d29922;--text:#e6edf3;--muted:#8b949e}
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:system-ui,-apple-system,"Segoe UI",Tahoma,sans-serif;background:var(--bg);color:var(--text);min-height:100vh}
a{color:var(--blue);text-decoration:none}
button,input,select,textarea{font-family:inherit;color:var(--text)}
.btn{background:var(--accent);color:#fff;border:none;border-radius:8px;padding:9px 14px;cursor:pointer;font-weight:600;font-size:13px;display:inline-flex;align-items:center;gap:6px}
.btn:hover{opacity:.92}
.btn-sec{background:var(--card2);border:1px solid var(--border);color:var(--text)}
.btn-mint{background:var(--mint);color:#061209}
.btn-red{background:var(--red);color:#fff}
.btn-sm{padding:6px 10px;font-size:12px}
input,select,textarea{background:var(--bg);border:1px solid var(--border);border-radius:8px;padding:9px 11px;font-size:13px;width:100%}
input:focus,select:focus,textarea:focus{outline:none;border-color:var(--accent)}
.mono{font-family:ui-monospace,SFMono-Regular,Consolas,monospace;direction:ltr;text-align:left}
#loginView{min-height:100vh;display:flex;align-items:center;justify-content:center;padding:20px;background:radial-gradient(circle at top right,#2a1911 0%,var(--bg) 55%)}
.login-box{width:100%;max-width:390px;background:var(--card);border:1px solid var(--border);border-radius:16px;padding:28px;box-shadow:0 20px 60px rgba(0,0,0,.45)}
.brand{display:flex;align-items:center;gap:10px;margin-bottom:20px}
.brand-badge{width:40px;height:40px;border-radius:10px;background:linear-gradient(135deg,#ff6c2c,#ff9b54);display:flex;align-items:center;justify-content:center;font-weight:900;font-size:18px;color:#fff}
.topbar{position:sticky;top:0;z-index:20;background:rgba(22,27,34,.96);backdrop-filter:blur(8px);border-bottom:1px solid var(--border);padding:10px 16px;display:flex;align-items:center;justify-content:space-between;gap:10px;flex-wrap:wrap}
.nav{display:flex;gap:6px;flex-wrap:wrap;padding:10px 16px;background:var(--card);border-bottom:1px solid var(--border);overflow-x:auto}
.nav button{background:transparent;border:1px solid transparent;color:var(--muted);padding:7px 12px;border-radius:8px;cursor:pointer;font-size:13px;white-space:nowrap}
.nav button.active{background:rgba(255,108,44,.14);border-color:rgba(255,108,44,.5);color:#fff;font-weight:600}
.container{max-width:1180px;margin:0 auto;padding:16px}
.grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(175px,1fr));gap:12px;margin-bottom:14px}
.card{background:var(--card);border:1px solid var(--border);border-radius:12px;padding:16px;margin-bottom:14px}
.card h3{font-size:14px;color:var(--muted);margin-bottom:8px;display:flex;align-items:center;justify-content:space-between}
.stat-val{font-size:20px;font-weight:700;color:var(--text)}
.stat-sub{font-size:12px;color:var(--muted);margin-top:4px}
.pill{display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;font-weight:600}
.pill-ok{background:rgba(63,185,80,.15);color:var(--mint)}
.pill-warn{background:rgba(210,153,34,.15);color:var(--amber)}
.pill-err{background:rgba(248,81,73,.15);color:var(--red)}
.pill-blue{background:rgba(88,166,255,.15);color:var(--blue)}
table{width:100%;border-collapse:collapse;font-size:13px}
th,td{padding:9px 8px;border-bottom:1px solid var(--border);text-align:right;vertical-align:middle}
th{color:var(--muted);font-weight:600;font-size:12px}
.row{display:flex;gap:8px;align-items:center;flex-wrap:wrap}
.space{justify-content:space-between}
.switch-row{display:flex;justify-content:space-between;align-items:center;padding:10px 0;border-bottom:1px solid var(--border)}
.switch-row:last-child{border-bottom:none}
.toast{position:fixed;bottom:18px;left:50%;transform:translateX(-50%);background:#222c3a;border:1px solid var(--accent);color:#fff;padding:10px 18px;border-radius:10px;font-size:13px;z-index:99;display:none}
.hidden{display:none!important}
.ver-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(230px,1fr));gap:12px}
.pre-box{background:var(--bg);border:1px solid var(--border);border-radius:8px;padding:10px;max-height:280px;overflow:auto;font-size:12px;white-space:pre-wrap;word-break:break-word}
</style>
</head>
<body>

<div id="loginView">
  <div class="login-box">
    <div class="brand">
      <div class="brand-badge">cP</div>
      <div>
        <div style="font-size:18px;font-weight:800">DLS Host cPanel</div>
        <div style="font-size:12px;color:var(--muted)">مدیریت هاست، فایل‌ها، دیتابیس و سرور</div>
      </div>
    </div>
    <div style="display:grid;gap:12px">
      <div>
        <label style="font-size:12px;color:var(--muted);display:block;margin-bottom:5px">نام کاربری</label>
        <input id="loginUser" class="mono" value="admin" autocomplete="username">
      </div>
      <div>
        <label style="font-size:12px;color:var(--muted);display:block;margin-bottom:5px">رمز عبور</label>
        <input id="loginPass" type="password" class="mono" placeholder="••••••••" autocomplete="current-password">
      </div>
      <div id="loginErr" style="color:var(--red);font-size:12px;min-height:16px"></div>
      <button class="btn" style="width:100%;justify-content:center;padding:11px" onclick="doLogin()">ورود به سی‌پنل</button>
      <div id="loginHint" style="font-size:11px;color:var(--muted);text-align:center">پیش‌فرض اولیه: <span class="mono">admin / admin123</span> (قابل تغییر از داخل اپلیکیشن)</div>
    </div>
  </div>
</div>

<div id="appView" class="hidden">
  <div class="topbar">
    <div class="row">
      <div class="brand-badge" style="width:32px;height:32px;font-size:14px">cP</div>
      <div>
        <div style="font-weight:800;font-size:15px">DLS Host cPanel</div>
        <div id="topHostInfo" class="mono" style="font-size:11px;color:var(--muted)">-</div>
      </div>
    </div>
    <div class="row">
      <a class="btn btn-sec btn-sm" href="/" target="_blank">🌐 مشاهده سایت</a>
      <a class="btn btn-sec btn-sm" href="/phpmyadmin" target="_blank">🗄 phpMyAdmin</a>
      <button class="btn btn-sec btn-sm" onclick="doLogout()">خروج</button>
    </div>
  </div>

  <div class="nav">
    <button data-tab="overview" class="active" onclick="openTab('overview')">📊 داشبورد</button>
    <button data-tab="files" onclick="openTab('files')">📁 فایل‌منیجر</button>
    <button data-tab="domains" onclick="openTab('domains')">🌍 دامنه‌ها</button>
    <button data-tab="runtimes" onclick="openTab('runtimes')">⚙ PHP / Py / Node</button>
    <button data-tab="env" onclick="openTab('env')">🔐 فایل .env</button>
    <button data-tab="databases" onclick="openTab('databases')">🗄 دیتابیس و بکاپ</button>
    <button data-tab="inspector" onclick="openTab('inspector')">🔍 درخواست‌ها و لاگ</button>
    <button data-tab="settings" onclick="openTab('settings')">🛠 تنظیمات سرور</button>
  </div>

  <div class="container">
    <!-- OVERVIEW -->
    <section id="tab-overview" class="tab-pane">
      <div class="grid" id="statsGrid"></div>
      <div class="card">
        <h3><span>دسترسی سریع و لینک عمومی</span><span id="tunnelBadge"></span></h3>
        <div class="row" style="margin-top:8px">
          <a class="btn btn-sm" href="/cpanel/api/backup/zip" target="_blank">📦 دانلود بکاپ ZIP کل پروژه</a>
          <a class="btn btn-mint btn-sm" href="/cpanel/api/backup/sql" target="_blank">🗄 دانلود بکاپ SQL دیتابیس</a>
          <a class="btn btn-sec btn-sm" href="/phpmyadmin" target="_blank">مدیریت جداول در phpMyAdmin</a>
          <button class="btn btn-sec btn-sm" onclick="loadOverview()">↻ تازه‌سازی آمار</button>
        </div>
        <div id="publicUrlBox" style="margin-top:12px;font-size:13px;color:var(--muted)"></div>
      </div>
      <div class="card">
        <h3>وضعیت نسخه‌های فعال</h3>
        <div class="ver-grid" id="overviewRuntimes"></div>
      </div>
    </section>

    <!-- FILE MANAGER -->
    <section id="tab-files" class="tab-pane hidden">
      <div class="card">
        <div class="row space" style="margin-bottom:10px">
          <div class="row">
            <strong>مسیر:</strong>
            <span id="curPath" class="mono" style="color:var(--blue)">/</span>
          </div>
          <div class="row">
            <button class="btn btn-sec btn-sm" onclick="filesUp()">⬆ بالا</button>
            <button class="btn btn-sec btn-sm" onclick="newFilePrompt()">+ فایل</button>
            <button class="btn btn-sec btn-sm" onclick="newFolderPrompt()">+ پوشه</button>
            <button class="btn btn-sec btn-sm" onclick="loadFiles(currentDir)">↻</button>
          </div>
        </div>
        <div style="overflow-x:auto">
          <table>
            <thead><tr><th>نام</th><th>نوع</th><th>حجم</th><th>عملیات</th></tr></thead>
            <tbody id="filesTable"></tbody>
          </table>
        </div>
      </div>
      <div id="editorCard" class="card hidden">
        <div class="row space" style="margin-bottom:8px">
          <strong class="mono" id="editorPath"></strong>
          <div class="row">
            <button class="btn btn-mint btn-sm" onclick="saveFile()">💾 ذخیره</button>
            <button class="btn btn-sec btn-sm" onclick="closeEditor()">بستن</button>
          </div>
        </div>
        <textarea id="editorContent" class="mono" rows="16"></textarea>
      </div>
    </section>

    <!-- DOMAINS / VHOSTS -->
    <section id="tab-domains" class="tab-pane hidden">
      <div class="card">
        <h3>افزودن دامنه / Virtual Host جدید</h3>
        <div class="row" style="margin-top:8px">
          <input id="vhDomain" class="mono" placeholder="shop.local یا demo.example" style="flex:2;min-width:160px">
          <input id="vhFolder" class="mono" placeholder="پوشه داخل public_html (اختیاری)" style="flex:2;min-width:160px">
          <button class="btn" onclick="addVhost()">+ افزودن دامنه</button>
        </div>
      </div>
      <div class="card">
        <h3>لیست هاست‌های مجازی</h3>
        <table>
          <thead><tr><th>دامنه</th><th>پوشه</th><th>وضعیت</th><th>عملیات</th></tr></thead>
          <tbody id="vhostsTable"></tbody>
        </table>
      </div>
    </section>

    <!-- RUNTIMES -->
    <section id="tab-runtimes" class="tab-pane hidden">
      <div class="card">
        <h3>سوییچ نسخه PHP / Python / Node.js / phpMyAdmin</h3>
        <p style="font-size:12px;color:var(--muted);margin-bottom:12px">فقط نسخه‌هایی که در اپلیکیشن دانلود شده‌اند قابل فعال‌سازی هستند.</p>
        <div class="ver-grid" id="runtimesGrid"></div>
      </div>
    </section>

    <!-- ENV EDITOR -->
    <section id="tab-env" class="tab-pane hidden">
      <div class="card">
        <div class="row space" style="margin-bottom:10px">
          <div>
            <strong>مدیریت فایل .env و نسخه اختصاصی پروژه</strong>
            <div style="font-size:12px;color:var(--muted)">پروژه فعال: <span id="envProjectLabel" class="mono">/</span></div>
          </div>
          <button class="btn btn-mint btn-sm" onclick="saveEnv()">💾 ذخیره .env</button>
        </div>
        <textarea id="envEditor" class="mono" rows="12" placeholder="APP_ENV=production&#10;APP_DEBUG=false&#10;DB_NAME=wamp_local"></textarea>
      </div>
      <div class="card">
        <h3>قفل نسخه اختصاصی برای همین پروژه (dls.project.json)</h3>
        <div class="ver-grid" style="margin-top:8px">
          <div><label style="font-size:12px;color:var(--muted)">PHP Override</label><input id="projPhp" class="mono" placeholder="خالی = نسخه پیش‌فرض"></div>
          <div><label style="font-size:12px;color:var(--muted)">Python Override</label><input id="projPy" class="mono" placeholder="خالی = نسخه پیش‌فرض"></div>
          <div><label style="font-size:12px;color:var(--muted)">Node Override</label><input id="projNode" class="mono" placeholder="خالی = نسخه پیش‌فرض"></div>
        </div>
        <button class="btn btn-sm" style="margin-top:10px" onclick="saveProjectBinding()">ذخیره نسخه پروژه</button>
      </div>
    </section>

    <!-- DATABASES -->
    <section id="tab-databases" class="tab-pane hidden">
      <div class="card">
        <div class="row space">
          <div>
            <strong>پایگاه‌های داده محلی</strong>
            <div id="dbActiveInfo" style="font-size:12px;color:var(--muted)">-</div>
          </div>
          <div class="row">
            <a class="btn btn-sm" href="/phpmyadmin" target="_blank">باز کردن phpMyAdmin</a>
            <a class="btn btn-mint btn-sm" href="/cpanel/api/backup/sql" target="_blank">دانلود بکاپ SQL</a>
          </div>
        </div>
        <table style="margin-top:10px">
          <thead><tr><th>نام</th><th>تعداد جدول</th><th>حجم</th><th>وضعیت</th></tr></thead>
          <tbody id="dbTable"></tbody>
        </table>
      </div>
    </section>

    <!-- INSPECTOR & LOGS -->
    <section id="tab-inspector" class="tab-pane hidden">
      <div class="card">
        <div class="row space" style="margin-bottom:8px">
          <strong>بازرس درخواست‌های زنده (Request / Webhook Inspector)</strong>
          <div class="row">
            <button class="btn btn-sec btn-sm" onclick="loadInspector()">↻ تازه‌سازی</button>
            <button class="btn btn-red btn-sm" onclick="clearInspector()">پاک کردن</button>
          </div>
        </div>
        <div style="overflow-x:auto">
          <table>
            <thead><tr><th>زمان</th><th>متد</th><th>مسیر</th><th>کد</th><th>مدت</th><th>جزئیات</th></tr></thead>
            <tbody id="inspectorTable"></tbody>
          </table>
        </div>
        <div id="inspectorDetail" class="pre-box mono hidden" style="margin-top:10px"></div>
      </div>
      <div class="card">
        <div class="row space" style="margin-bottom:8px">
          <strong>آخرین لاگ‌های سرور</strong>
          <button class="btn btn-sec btn-sm" onclick="loadLogs()">↻ تازه‌سازی</button>
        </div>
        <div id="logsBox" class="pre-box mono"></div>
      </div>
    </section>

    <!-- SETTINGS -->
    <section id="tab-settings" class="tab-pane hidden">
      <div class="card">
        <h3>تنظیمات سرویس و وب‌سرور</h3>
        <div id="settingsToggles"></div>
      </div>
    </section>
  </div>
</div>

<div id="toast" class="toast"></div>

<script>
let currentDir = "";
let editingFile = "";
let capturedCache = [];

function toast(msg){
  const el=document.getElementById('toast');
  el.textContent=msg;el.style.display='block';
  setTimeout(()=>el.style.display='none',2800);
}
function esc(s){
  return String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
}
function fmtBytes(b){
  if(b<1024) return b+' B';
  if(b<1048576) return (b/1024).toFixed(1)+' KB';
  return (b/1048576).toFixed(2)+' MB';
}
async function api(path, opts={}){
  const r = await fetch(path, {headers:{'Content-Type':'application/json'}, ...opts});
  const data = await r.json().catch(()=>({}));
  if(r.status===401 && data.needAuth){ showLogin(); throw new Error('needAuth'); }
  return {ok:r.ok, status:r.status, data};
}
function showLogin(){
  document.getElementById('loginView').classList.remove('hidden');
  document.getElementById('appView').classList.add('hidden');
}
function showApp(){
  document.getElementById('loginView').classList.add('hidden');
  document.getElementById('appView').classList.remove('hidden');
  loadOverview();
}
async function checkAuth(){
  const {data} = await api('/cpanel/api/auth/status');
  if(data.authenticated) showApp();
  else {
    document.getElementById('loginUser').value = data.defaultUserHint || 'admin';
    showLogin();
  }
}
async function doLogin(){
  const u=document.getElementById('loginUser').value.trim();
  const p=document.getElementById('loginPass').value;
  document.getElementById('loginErr').textContent='';
  const r=await api('/cpanel/api/auth/login',{method:'POST',body:JSON.stringify({username:u,password:p})});
  if(r.ok && r.data.ok){ toast('خوش آمدید به سی‌پنل'); showApp(); }
  else document.getElementById('loginErr').textContent=r.data.message||'ورود ناموفق';
}
async function doLogout(){
  await api('/cpanel/api/auth/logout',{method:'POST'});
  showLogin();
}
function openTab(id){
  document.querySelectorAll('.nav button').forEach(b=>b.classList.toggle('active',b.dataset.tab===id));
  document.querySelectorAll('.tab-pane').forEach(p=>p.classList.toggle('hidden',p.id!=='tab-'+id));
  if(id==='overview') loadOverview();
  if(id==='files') loadFiles(currentDir);
  if(id==='domains') loadVhosts();
  if(id==='runtimes') loadRuntimes();
  if(id==='env') loadEnv();
  if(id==='databases') loadDatabases();
  if(id==='inspector'){ loadInspector(); loadLogs(); }
  if(id==='settings') loadSettings();
}
async function loadOverview(){
  const {data}=await api('/cpanel/api/overview');
  document.getElementById('topHostInfo').textContent = (data.publicUrl || ('http://127.0.0.1:'+data.port)) + ' • ' + (data.activeProject || '/public_html');
  document.getElementById('statsGrid').innerHTML =
    '<div class="card" style="margin:0"><div class="stat-sub">پورت و پروژه</div><div class="stat-val mono">:'+esc(data.port)+'</div><div class="stat-sub mono">'+esc(data.activeProject||'/public_html')+'</div></div>' +
    '<div class="card" style="margin:0"><div class="stat-sub">تعداد فایل‌ها</div><div class="stat-val">'+data.fileCount+'</div><div class="stat-sub">'+fmtBytes(data.webRootBytes)+'</div></div>' +
    '<div class="card" style="margin:0"><div class="stat-sub">حافظه اپ (RAM)</div><div class="stat-val">'+data.ramUsedMb+' MB</div><div class="stat-sub">کل دستگاه: '+data.ramTotalMb+' MB</div></div>' +
    '<div class="card" style="margin:0"><div class="stat-sub">درخواست‌ها</div><div class="stat-val">'+data.totalRequests+'</div><div class="stat-sub">ترافیک: '+fmtBytes(data.totalBytesSent)+'</div></div>';
  const tb = document.getElementById('tunnelBadge');
  const pb = document.getElementById('publicUrlBox');
  if(data.publicUrl){
    tb.innerHTML = '<span class="pill pill-ok">آنلاین</span>';
    pb.innerHTML = 'لینک عمومی سی‌پنل: <a class="mono" href="'+esc(data.publicUrl)+'/cpanel" target="_blank">'+esc(data.publicUrl)+'/cpanel</a>';
  } else {
    tb.innerHTML = '<span class="pill pill-warn">لوکال</span>';
    pb.innerHTML = 'برای دسترسی آنلاین به سی‌پنل از اینترنت، از داخل برنامه بخش <b>لینک عمومی اینترنت</b> را روشن کنید.';
  }
  document.getElementById('overviewRuntimes').innerHTML =
    '<div class="card" style="margin:0"><div class="stat-sub">PHP فعال</div><div class="stat-val mono">'+esc(data.phpVersion||'-')+'</div></div>' +
    '<div class="card" style="margin:0"><div class="stat-sub">Python فعال</div><div class="stat-val mono">'+esc(data.pythonVersion||'-')+'</div></div>' +
    '<div class="card" style="margin:0"><div class="stat-sub">Node.js فعال</div><div class="stat-val mono">'+esc(data.nodeVersion||'Built-in')+'</div></div>' +
    '<div class="card" style="margin:0"><div class="stat-sub">دیتابیس فعال</div><div class="stat-val mono">'+esc(data.activeDb)+'</div></div>';
}
async function loadFiles(dir){
  currentDir = dir || "";
  const {data}=await api('/cpanel/api/files?dir='+encodeURIComponent(currentDir));
  document.getElementById('curPath').textContent = '/' + (data.dir||'');
  const tbody=document.getElementById('filesTable');
  tbody.innerHTML = (data.items||[]).map(it=>{
    const p=esc(it.path);
    const linkAction = it.isDir ? "loadFiles('"+p+"')" : "editFile('"+p+"')";
    const btns = it.isDir
      ? '<button class="btn btn-sec btn-sm" onclick="zipFolder(\''+p+'\')">ZIP</button>'
      : (it.ext==='zip'
          ? '<button class="btn btn-mint btn-sm" onclick="unzipFile(\''+p+'\')">Extract</button>'
          : '<button class="btn btn-sec btn-sm" onclick="editFile(\''+p+'\')">ویرایش</button>');
    return '<tr>' +
      '<td class="mono">'+(it.isDir?'📁 ':'📄 ')+'<a href="javascript:void(0)" onclick="'+linkAction+'">'+esc(it.name)+'</a></td>' +
      '<td>'+(it.isDir?'پوشه':esc(it.ext||'file'))+'</td>' +
      '<td>'+(it.isDir?'-':fmtBytes(it.size))+'</td>' +
      '<td class="row">'+btns+' <button class="btn btn-red btn-sm" onclick="delFile(\''+p+'\')">حذف</button></td>' +
    '</tr>';
  }).join('') || '<tr><td colspan="4" style="text-align:center;color:var(--muted)">پوشه خالی است</td></tr>';
}
function filesUp(){
  if(!currentDir) return;
  const parts=currentDir.split('/').filter(Boolean);
  parts.pop();
  loadFiles(parts.join('/'));
}
async function editFile(path){
  const {data,ok}=await api('/cpanel/api/files/read?path='+encodeURIComponent(path));
  if(!ok){ toast(data.message||'خطا در خواندن فایل'); return; }
  editingFile=path;
  document.getElementById('editorPath').textContent='/'+path;
  document.getElementById('editorContent').value=data.content||'';
  document.getElementById('editorCard').classList.remove('hidden');
}
function closeEditor(){ document.getElementById('editorCard').classList.add('hidden'); }
async function saveFile(){
  if(!editingFile) return;
  const content=document.getElementById('editorContent').value;
  const {ok,data}=await api('/cpanel/api/files/write',{method:'POST',body:JSON.stringify({path:editingFile,content})});
  if(ok){ toast('ذخیره شد'); loadFiles(currentDir); } else toast(data.message||'خطا در ذخیره');
}
async function newFilePrompt(){
  const name=prompt('نام فایل جدید (مثلاً test.php):');
  if(!name) return;
  const p=currentDir?currentDir+'/'+name:name;
  await api('/cpanel/api/files/write',{method:'POST',body:JSON.stringify({path:p,content:''})});
  loadFiles(currentDir); editFile(p);
}
async function newFolderPrompt(){
  const name=prompt('نام پوشه جدید:');
  if(!name) return;
  const p=currentDir?currentDir+'/'+name:name;
  await api('/cpanel/api/files/mkdir',{method:'POST',body:JSON.stringify({path:p})});
  loadFiles(currentDir);
}
async function delFile(path){
  if(!confirm('حذف شود؟ /'+path)) return;
  const {ok}=await api('/cpanel/api/files/delete',{method:'POST',body:JSON.stringify({path})});
  if(ok){ toast('حذف شد'); loadFiles(currentDir); }
}
async function zipFolder(path){
  const {ok,data}=await api('/cpanel/api/files/zip',{method:'POST',body:JSON.stringify({path})});
  toast(ok?('فایل ZIP ساخته شد: '+data.zipPath):(data.message||'خطا'));
  loadFiles(currentDir);
}
async function unzipFile(path){
  const {ok,data}=await api('/cpanel/api/files/unzip',{method:'POST',body:JSON.stringify({path})});
  toast(ok?('استخراج شد ('+data.count+' فایل)'):(data.message||'خطا'));
  loadFiles(currentDir);
}
async function loadVhosts(){
  const {data}=await api('/cpanel/api/vhosts');
  document.getElementById('vhostsTable').innerHTML=(data.items||[]).map(v=>
    '<tr>' +
      '<td class="mono">'+esc(v.domain)+'</td>' +
      '<td class="mono">/'+esc(v.folder)+'</td>' +
      '<td>'+(v.enabled?'<span class="pill pill-ok">فعال</span>':'<span class="pill pill-warn">غیرفعال</span>')+'</td>' +
      '<td class="row">' +
        '<button class="btn btn-sec btn-sm" onclick="toggleVhost(\''+esc(v.id)+'\')">تغییر وضعیت</button>' +
        '<button class="btn btn-red btn-sm" onclick="delVhost(\''+esc(v.id)+'\')">حذف</button>' +
      '</td>' +
    '</tr>'
  ).join('') || '<tr><td colspan="4" style="text-align:center;color:var(--muted)">هنوز دامنه‌ای تعریف نشده</td></tr>';
}
async function addVhost(){
  const domain=document.getElementById('vhDomain').value.trim();
  const folder=document.getElementById('vhFolder').value.trim();
  if(!domain) return;
  await api('/cpanel/api/vhosts/add',{method:'POST',body:JSON.stringify({domain,folder})});
  document.getElementById('vhDomain').value='';document.getElementById('vhFolder').value='';
  toast('دامنه اضافه شد'); loadVhosts();
}
async function toggleVhost(id){ await api('/cpanel/api/vhosts/toggle',{method:'POST',body:JSON.stringify({id})}); loadVhosts(); }
async function delVhost(id){ await api('/cpanel/api/vhosts/delete',{method:'POST',body:JSON.stringify({id})}); loadVhosts(); }

async function loadRuntimes(){
  const {data}=await api('/cpanel/api/runtimes');
  const groups=[
    {k:'php',t:'PHP Runtime',a:data.active.php},
    {k:'python',t:'Python Runtime',a:data.active.python},
    {k:'node',t:'Node.js Runtime',a:data.active.node},
    {k:'phpmyadmin',t:'phpMyAdmin',a:data.active.phpmyadmin}
  ];
  document.getElementById('runtimesGrid').innerHTML=groups.map(g=>{
    const opts=(data.groups[g.k]||[]).map(item=>{
      const statusHtml = item.version===g.a
        ? '<span class="pill pill-ok">فعال</span>'
        : (item.installed
            ? '<button class="btn btn-sec btn-sm" onclick="switchRuntime(\''+g.k+'\',\''+esc(item.version)+'\')">فعال‌سازی</button>'
            : '<span class="pill pill-warn">نصب‌نشده</span>');
      return '<div class="row space" style="padding:6px 0;border-bottom:1px solid var(--border)"><span class="mono">'+esc(item.version)+'</span>'+statusHtml+'</div>';
    }).join('');
    return '<div class="card" style="margin:0"><h3><span>'+g.t+'</span><span class="pill pill-blue mono">'+esc(g.a||'پیش‌فرض')+'</span></h3>'+opts+'</div>';
  }).join('');
}
async function switchRuntime(group,version){
  const {ok,data}=await api('/cpanel/api/runtimes/activate',{method:'POST',body:JSON.stringify({group,version})});
  toast(ok?('فعال شد: '+group+' '+version):(data.message||'خطا'));
  loadRuntimes();
}
async function loadEnv(){
  const {data}=await api('/cpanel/api/env');
  document.getElementById('envProjectLabel').textContent='/'+(data.project||'');
  document.getElementById('envEditor').value=data.raw||'';
  document.getElementById('projPhp').value=data.binding?.phpVersion||'';
  document.getElementById('projPy').value=data.binding?.pythonVersion||'';
  document.getElementById('projNode').value=data.binding?.nodeVersion||'';
}
async function saveEnv(){
  const raw=document.getElementById('envEditor').value;
  const {ok}=await api('/cpanel/api/env',{method:'POST',body:JSON.stringify({raw})});
  toast(ok?'فایل .env ذخیره شد':'خطا');
}
async function saveProjectBinding(){
  const body={
    phpVersion:document.getElementById('projPhp').value.trim(),
    pythonVersion:document.getElementById('projPy').value.trim(),
    nodeVersion:document.getElementById('projNode').value.trim()
  };
  const {ok}=await api('/cpanel/api/project-runtime',{method:'POST',body:JSON.stringify(body)});
  toast(ok?'نسخه اختصاصی پروژه ذخیره شد':'خطا');
}
async function loadDatabases(){
  const {data}=await api('/cpanel/api/databases');
  document.getElementById('dbActiveInfo').textContent='دیتابیس فعال: '+data.activeDb+' • SQLite '+data.sqliteVersion;
  document.getElementById('dbTable').innerHTML=(data.items||[]).map(d=>
    '<tr><td class="mono">'+esc(d.name)+'</td><td>'+d.tableCount+'</td><td>'+fmtBytes(d.sizeBytes)+'</td><td>'+(d.isActive?'<span class="pill pill-ok">فعال</span>':'-')+'</td></tr>'
  ).join('');
}
async function loadInspector(){
  const {data}=await api('/cpanel/api/inspector');
  capturedCache=data.items||[];
  document.getElementById('inspectorTable').innerHTML=capturedCache.map((r,idx)=>
    '<tr>' +
      '<td class="mono">'+esc(r.timestamp)+'</td>' +
      '<td><span class="pill pill-blue mono">'+esc(r.method)+'</span></td>' +
      '<td class="mono">'+esc(r.path)+'</td>' +
      '<td><span class="pill '+(r.statusCode>=400?'pill-err':'pill-ok')+'">'+r.statusCode+'</span></td>' +
      '<td>'+r.durationMs+'ms</td>' +
      '<td><button class="btn btn-sec btn-sm" onclick="showReq('+idx+')">نمایش</button></td>' +
    '</tr>'
  ).join('') || '<tr><td colspan="6" style="text-align:center;color:var(--muted)">هنوز درخواستی ثبت نشده</td></tr>';
}
function showReq(i){
  const r=capturedCache[i]; if(!r) return;
  const el=document.getElementById('inspectorDetail');
  el.classList.remove('hidden');
  el.textContent = r.method+' '+r.path+(r.query?'?'+r.query:'')+'\nClient: '+r.clientIp+'\n\nHeaders:\n'+JSON.stringify(r.headers,null,2)+(r.body?'\n\nBody:\n'+r.body:'');
}
async function clearInspector(){ await api('/cpanel/api/inspector/clear',{method:'POST'}); document.getElementById('inspectorDetail').classList.add('hidden'); loadInspector(); }
async function loadLogs(){
  const {data}=await api('/cpanel/api/logs');
  document.getElementById('logsBox').textContent=(data.items||[]).map(l=>'['+l.timestamp+'] '+l.method+' '+l.path+' -> '+l.statusCode+' ('+l.durationMs+'ms) '+(l.note||'')).join('\n')||'بدون لاگ';
}
async function loadSettings(){
  const {data}=await api('/cpanel/api/settings');
  const items=[
    ['liveReloadEnabled','Live Reload خودکار صفحات HTML'],
    ['corsEnabled','فعال‌سازی هدرهای CORS'],
    ['spaFallback','حالت SPA Fallback'],
    ['directoryListing','نمایش لیست فایل‌های پوشه'],
    ['phpLiteEnabled','اجرای PHP'],
    ['phpMyAdminEnabled','کنسول phpMyAdmin (/phpmyadmin)']
  ];
  document.getElementById('settingsToggles').innerHTML=items.map(([k,label])=>
    '<div class="switch-row"><span>'+label+'</span><button class="btn btn-sm '+(data[k]?'btn-mint':'btn-sec')+'" onclick="toggleSetting(\''+k+'\','+(!data[k])+')">'+(data[k]?'روشن':'خاموش')+'</button></div>'
  ).join('');
}
async function toggleSetting(key,val){
  const body={}; body[key]=val;
  await api('/cpanel/api/settings',{method:'POST',body:JSON.stringify(body)});
  toast('ذخیره شد'); loadSettings();
}
checkAuth();
</script>
</body>
</html>"""
}
