package com.DLS.Host.ir.server

/**
 * Authentic WAMP Server phpMyAdmin 5.2 (pmahomme) styled single-page web console
 * backed directly by PhpMyAdminWebHandler APIs (real SQLite 3 + MySQL-Compat layer).
 * Supports classic light pmahomme (default) & dark mode, plus EN/FA language toggle.
 */
internal object PhpMyAdminHtml {
    val ADMIN_HTML: String = """<!DOCTYPE html>
<html lang="en" dir="ltr">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>127.0.0.1 / wamp_local | phpMyAdmin 5.2.3</title>
<style>
  :root {
    --bg:#ffffff; --sidebar:#f3f3f3; --sidebar-b:#d0d4da; --bar-top:#f6f7f9; --bar-bot:#dfe3e8;
    --tab-bg:#e8ebef; --tab-hover:#ffffff; --tab-active:#ffffff; --tab-b:#c5cbd3;
    --card:#f8f9fa; --card-head:#e6ebf0; --border:#ccc; --border-light:#e2e5e9;
    --text:#222222; --muted:#555555; --link:#235a81; --link-hover:#0e3350;
    --pma-blue:#6c78af; --pma-orange:#f89c0e;
    --th-top:#efefef; --th-bot:#d3dce3; --row-odd:#ffffff; --row-even:#f5f6f8; --row-hover:#e6f2fa;
    --input-bg:#ffffff; --input-b:#b5bcc4; --btn-top:#ffffff; --btn-bot:#e4e7eb; --btn-b:#b0b7bf;
    --ok-bg:#e7f5e9; --ok-b:#7bc686; --ok-t:#1f5c28;
    --err-bg:#fdeaea; --err-b:#e08686; --err-t:#8c1d1d;
    --sql-bg:#eef4fa; --sql-b:#9ebad6; --sql-code:#102a43;
    --modal-bg:rgba(0,0,0,.45);
  }
  body.dark {
    --bg:#111614; --sidebar:#151b18; --sidebar-b:#26302c; --bar-top:#1c2420; --bar-bot:#151b18;
    --tab-bg:#1b221f; --tab-hover:#222c28; --tab-active:#111614; --tab-b:#2b3631;
    --card:#161d1a; --card-head:#1e2723; --border:#2b3631; --border-light:#222c28;
    --text:#e9efec; --muted:#9aa8a2; --link:#7ad6ac; --link-hover:#9ce4c3;
    --pma-blue:#8fa0e8; --pma-orange:#f89c0e;
    --th-top:#1f2925; --th-bot:#171f1c; --row-odd:#141917; --row-even:#18201d; --row-hover:#1e3129;
    --input-bg:#0d1210; --input-b:#313e38; --btn-top:#222d28; --btn-bot:#19221e; --btn-b:#36443e;
    --ok-bg:#142d21; --ok-b:#3b825e; --ok-t:#7ad6ac;
    --err-bg:#311616; --err-b:#a14646; --err-t:#f69393;
    --sql-bg:#13202c; --sql-b:#335a7d; --sql-code:#b7d9f7;
    --modal-bg:rgba(0,0,0,.72);
  }
  * { box-sizing:border-box; margin:0; padding:0; }
  body { font-family: Tahoma, 'Segoe UI', system-ui, -apple-system, sans-serif; font-size:12.5px; color:var(--text); background:var(--bg); min-height:100vh; }
  a { color:var(--link); text-decoration:none; }
  a:hover { color:var(--link-hover); text-decoration:underline; }
  code, pre, .mono { font-family: Consolas, 'JetBrains Mono', ui-monospace, monospace; }

  /* Layout */
  .shell { display:flex; min-height:100vh; }
  #sidebar {
    width:242px; min-width:242px; background:var(--sidebar); border-right:1px solid var(--sidebar-b);
    display:flex; flex-direction:column; transition:margin .18s ease;
  }
  body[dir="rtl"] #sidebar { border-right:none; border-left:1px solid var(--sidebar-b); }
  #sidebar.collapsed { display:none; }
  @media (max-width:760px) {
    #sidebar { position:fixed; inset-block:0; inset-inline-start:0; z-index:60; box-shadow:0 0 28px rgba(0,0,0,.28); }
  }
  .pma-logo-box { padding:10px 12px 6px; text-align:center; border-bottom:1px solid var(--border-light); background:var(--sidebar); }
  .pma-logo { display:inline-flex; align-items:center; gap:2px; font-size:21px; font-weight:700; letter-spacing:-.3px; cursor:pointer; }
  .pma-logo .php { color:var(--pma-blue); font-style:italic; }
  .pma-logo .mya { color:var(--pma-orange); }
  .side-icons { display:flex; justify-content:center; gap:6px; padding:7px 8px; border-bottom:1px solid var(--border-light); }
  .icon-btn {
    background:linear-gradient(var(--btn-top), var(--btn-bot)); border:1px solid var(--btn-b);
    border-radius:4px; padding:4px 7px; font-size:11px; color:var(--text); cursor:pointer; display:inline-flex; align-items:center; gap:4px;
  }
  .icon-btn:hover { filter:brightness(.96); }
  .filter-box { padding:7px 8px; border-bottom:1px solid var(--border-light); }
  .filter-box input { width:100%; padding:5px 7px; font-size:11.5px; background:var(--input-bg); color:var(--text); border:1px solid var(--input-b); border-radius:3px; }
  .nav-tree { padding:6px 6px 20px; overflow-y:auto; flex:1; }
  .nav-new { display:flex; align-items:center; gap:6px; padding:5px 7px; font-weight:700; color:var(--link); cursor:pointer; border-radius:3px; }
  .nav-new:hover { background:var(--row-hover); }
  .nav-db { margin-top:2px; }
  .nav-db-row {
    display:flex; align-items:center; gap:5px; padding:4px 6px; border-radius:3px; cursor:pointer;
    color:var(--text); font-size:12px;
  }
  .nav-db-row:hover { background:var(--row-hover); }
  .nav-db-row.active { background:var(--card-head); font-weight:700; color:var(--link); }
  .nav-toggle { width:14px; text-align:center; font-family:monospace; color:var(--muted); font-size:11px; border:1px solid var(--border); background:var(--bg); border-radius:2px; line-height:12px; flex-shrink:0; }
  .nav-tbls { padding-inline-start:18px; margin-top:2px; }
  .nav-tbl-row {
    display:flex; align-items:center; justify-content:space-between; gap:5px; padding:3px 6px; border-radius:3px;
    cursor:pointer; font-size:11.5px; color:var(--text);
  }
  .nav-tbl-row:hover { background:var(--row-hover); }
  .nav-tbl-row.active { background:var(--sql-bg); color:var(--link); font-weight:700; }
  .tbl-cnt { font-size:10px; color:var(--muted); font-family:monospace; }

  /* Main area */
  .main { flex:1; min-width:0; display:flex; flex-direction:column; }
  .crumb-bar {
    background:linear-gradient(var(--bar-top), var(--bar-bot));
    border-bottom:1px solid var(--border); padding:7px 12px;
    display:flex; align-items:center; justify-content:space-between; gap:8px; flex-wrap:wrap;
    font-size:12px;
  }
  .crumb-left { display:flex; align-items:center; gap:8px; flex-wrap:wrap; }
  .crumb-path { color:var(--text); }
  .crumb-path b { color:var(--link); }
  .crumb-sep { color:var(--muted); }
  .tabs-bar {
    background:linear-gradient(var(--tab-bg), var(--bar-bot));
    border-bottom:1px solid var(--tab-b); padding:6px 10px 0;
    display:flex; flex-wrap:wrap; gap:3px;
  }
  .tab {
    background:linear-gradient(#f4f5f7, var(--tab-bg)); border:1px solid var(--tab-b); border-bottom:none;
    border-radius:4px 4px 0 0; padding:6px 10px; font-size:11.5px; font-weight:700; color:var(--text);
    cursor:pointer; display:inline-flex; align-items:center; gap:4px;
  }
  body.dark .tab { background:var(--tab-bg); }
  .tab:hover { background:var(--tab-hover); color:var(--link); }
  .tab.active { background:var(--tab-active); color:var(--link); position:relative; top:1px; padding-bottom:7px; }

  .content { padding:12px; display:grid; gap:12px; }
  .pma-card { background:var(--card); border:1px solid var(--border); border-radius:4px; overflow:hidden; }
  .pma-card-head {
    background:linear-gradient(var(--bar-top), var(--card-head)); border-bottom:1px solid var(--border);
    padding:7px 12px; font-weight:700; font-size:12.5px; color:var(--text);
    display:flex; align-items:center; justify-content:space-between; gap:8px; flex-wrap:wrap;
  }
  .pma-card-body { padding:12px; display:grid; gap:10px; }
  .home-grid { display:grid; grid-template-columns:repeat(auto-fit, minmax(290px, 1fr)); gap:12px; }
  .kv-list { display:grid; gap:5px; font-size:12px; }
  .kv-list div { border-bottom:1px dashed var(--border-light); padding-bottom:4px; }
  .kv-list b { color:var(--text); }

  .notice { padding:8px 12px; border-radius:4px; border:1px solid var(--ok-b); background:var(--ok-bg); color:var(--ok-t); font-size:12px; font-weight:600; }
  .notice.err { border-color:var(--err-b); background:var(--err-bg); color:var(--err-t); }
  .sql-banner { background:var(--sql-bg); border:1px solid var(--sql-b); border-left:4px solid var(--link); padding:8px 10px; font-size:12px; border-radius:3px; direction:ltr; text-align:left; }
  .sql-banner code { color:var(--sql-code); font-weight:600; }

  /* Buttons & Inputs */
  .btn {
    background:linear-gradient(var(--btn-top), var(--btn-bot)); border:1px solid var(--btn-b);
    color:var(--text); border-radius:4px; padding:5px 11px; font-size:11.5px; font-weight:700;
    cursor:pointer; display:inline-flex; align-items:center; gap:4px; text-decoration:none;
  }
  .btn:hover { filter:brightness(.96); text-decoration:none; }
  .btn.primary { background:linear-gradient(#2d6f9e, #1f5378); color:#fff; border-color:#184260; }
  .btn.danger { background:linear-gradient(#c94b4b, #a13232); color:#fff; border-color:#7d2323; }
  .btn.sm { padding:3px 7px; font-size:11px; }
  input[type=text], input[type=password], input[type=number], select, textarea {
    background:var(--input-bg); color:var(--text); border:1px solid var(--input-b);
    border-radius:3px; padding:5px 8px; font-size:12px;
  }
  textarea.sql-editor {
    width:100%; min-height:130px; font-family:Consolas, ui-monospace, monospace; font-size:12.5px;
    background:#fffdf4; color:#111; border:1px solid var(--input-b); padding:9px; direction:ltr; text-align:left; line-height:1.5;
  }
  body.dark textarea.sql-editor { background:#0d1210; color:#7ad6ac; }

  /* Tables */
  .tbl-wrap { overflow-x:auto; border:1px solid var(--border); background:var(--bg); }
  table.pma { width:100%; border-collapse:collapse; font-size:12px; direction:ltr; text-align:left; }
  table.pma th {
    background:linear-gradient(var(--th-top), var(--th-bot)); border-bottom:1px solid var(--border);
    border-right:1px solid var(--border-light); padding:6px 9px; color:var(--link); font-weight:700;
    white-space:nowrap; cursor:pointer; user-select:none;
  }
  table.pma td {
    border-bottom:1px solid var(--border-light); border-right:1px solid var(--border-light);
    padding:5px 9px; white-space:nowrap; max-width:260px; overflow:hidden; text-overflow:ellipsis;
  }
  table.pma tbody tr:nth-child(odd) td { background:var(--row-odd); }
  table.pma tbody tr:nth-child(even) td { background:var(--row-even); }
  table.pma tbody tr:hover td { background:var(--row-hover); }
  .act-links { display:flex; gap:8px; font-size:11px; font-weight:700; }
  .act-links a.del { color:#c0392b; }
  .toolbar { display:flex; flex-wrap:wrap; align-items:center; justify-content:space-between; gap:8px; }
  .form-grid { display:grid; grid-template-columns:repeat(auto-fit, minmax(190px, 1fr)); gap:10px; }
  label.fld { display:grid; gap:3px; font-size:11.5px; color:var(--muted); font-weight:700; }

  /* Modals */
  .modal-bg { position:fixed; inset:0; background:var(--modal-bg); display:none; align-items:center; justify-content:center; padding:16px; z-index:90; }
  .modal-bg.open { display:flex; }
  .modal { max-width:520px; width:100%; max-height:86vh; overflow-y:auto; background:var(--bg); border:1px solid var(--border); border-radius:5px; box-shadow:0 12px 36px rgba(0,0,0,.3); }
  .modal-head { background:linear-gradient(var(--bar-top), var(--card-head)); border-bottom:1px solid var(--border); padding:9px 14px; font-weight:700; display:flex; justify-content:space-between; align-items:center; }
  .modal-body { padding:14px; display:grid; gap:10px; }

  /* Login page matching WAMP phpMyAdmin */
  #login-screen {
    position:fixed; inset:0; background:var(--bg); z-index:120; display:none;
    align-items:center; justify-content:center; padding:20px;
  }
  #login-screen.open { display:flex; }
  .login-box { width:100%; max-width:440px; display:grid; gap:14px; }
  .login-head { text-align:center; }
  .login-head h1 { font-size:28px; margin-top:4px; }
  .login-row { display:grid; grid-template-columns:130px 1fr; align-items:center; gap:8px; }
  .login-row label { font-weight:700; font-size:12px; color:var(--text); }
  .pma-footer { margin-top:auto; padding:8px 12px; border-top:1px solid var(--border-light); font-size:11px; color:var(--muted); display:flex; justify-content:space-between; flex-wrap:wrap; gap:6px; background:var(--sidebar); }
  .badge-ok { display:inline-block; background:var(--ok-bg); color:var(--ok-t); border:1px solid var(--ok-b); padding:1px 6px; border-radius:3px; font-size:10.5px; font-weight:700; }
  .badge-warn { display:inline-block; background:#fff6e5; color:#9c6500; border:1px solid #ecc67c; padding:1px 6px; border-radius:3px; font-size:10.5px; font-weight:700; }
</style>
</head>
<body>

<div class="shell" id="app-shell">
  <aside id="sidebar">
    <div class="pma-logo-box">
      <div class="pma-logo" onclick="showTab('home')" title="phpMyAdmin Home">
        <span class="php">php</span><span class="mya">MyAdmin</span>
        <svg width="24" height="20" viewBox="0 0 28 24" style="margin-inline-start:3px"><path d="M13 2L4 17h9V2z" fill="#6c78af"/><path d="M15 5v12h9L15 5z" fill="#f89c0e"/><path d="M2 19h24l-3 3H5l-3-3z" fill="#6c78af"/></svg>
      </div>
      <div style="font-size:10px;color:var(--muted);margin-top:2px">WAMP-Style Console • v5.2.3</div>
    </div>
    <div class="side-icons">
      <button class="icon-btn" onclick="showTab('home')" title="Home">Home</button>
      <button class="icon-btn" onclick="refreshAll()" title="Reload">↻</button>
      <button class="icon-btn" onclick="toggleTheme()" title="Theme">◐</button>
      <button class="icon-btn" onclick="toggleLang()" id="lang-btn" title="Language">FA</button>
      <button class="icon-btn" id="logout-btn" style="display:none" onclick="logout()" title="Log out">Exit</button>
    </div>
    <div class="filter-box">
      <input type="text" id="nav-filter" placeholder="Type to filter tables..." oninput="renderNav()" />
    </div>
    <div class="nav-tree" id="nav-tree"></div>
  </aside>

  <main class="main">
    <div class="crumb-bar">
      <div class="crumb-left">
        <button class="icon-btn" onclick="toggleSidebar()" title="Toggle Navigation">☰</button>
        <div class="crumb-path" id="crumb">Server: <b>127.0.0.1</b></div>
      </div>
      <div style="display:flex;gap:6px;align-items:center">
        <a class="icon-btn" href="/">← Site</a>
        <button class="icon-btn" onclick="refreshAll()">↻ Reload</button>
      </div>
    </div>

    <nav class="tabs-bar" id="tabs-bar"></nav>

    <div class="content">
      <div id="notice" class="notice" style="display:none"></div>
      <div id="view"></div>
    </div>

    <footer class="pma-footer">
      <span>DLS Host Local Server • Engine: <b>SQLite 3 + MySQL-Compat</b></span>
      <span id="foot-pkg">Official phpMyAdmin 5.2.3</span>
    </footer>
  </main>
</div>

<!-- Classic WAMP phpMyAdmin Login Screen -->
<div id="login-screen">
  <div class="login-box">
    <div class="login-head">
      <div class="pma-logo" style="font-size:30px">
        <span class="php">php</span><span class="mya">MyAdmin</span>
        <svg width="32" height="26" viewBox="0 0 28 24" style="margin-inline-start:4px"><path d="M13 2L4 17h9V2z" fill="#6c78af"/><path d="M15 5v12h9L15 5z" fill="#f89c0e"/><path d="M2 19h24l-3 3H5l-3-3z" fill="#6c78af"/></svg>
      </div>
      <h1 style="font-size:15px;color:var(--muted);font-weight:400">Welcome to phpMyAdmin</h1>
    </div>

    <div class="pma-card">
      <div class="pma-card-head">Language</div>
      <div class="pma-card-body">
        <select id="login-lang" onchange="setLang(this.value)">
          <option value="en">English</option>
          <option value="fa">فارسی - Persian</option>
        </select>
      </div>
    </div>

    <div class="pma-card">
      <div class="pma-card-head">Log in</div>
      <div class="pma-card-body">
        <div id="login-err" class="notice err" style="display:none"></div>
        <div class="login-row">
          <label for="login-user">Username:</label>
          <input type="text" id="login-user" value="root" autocomplete="username" />
        </div>
        <div class="login-row">
          <label for="login-pass">Password:</label>
          <input type="password" id="login-pass" placeholder="(empty for WAMP default)" autocomplete="current-password" onkeydown="if(event.key==='Enter')doLogin()" />
        </div>
        <div class="login-row">
          <label>Server choice:</label>
          <span style="font-size:12px;color:var(--muted)">127.0.0.1 (SQLite 3 / MySQL-Compat)</span>
        </div>
        <div style="text-align:right;padding-top:4px">
          <button class="btn primary" onclick="doLogin()">Log in</button>
        </div>
      </div>
    </div>

    <div id="login-hint" style="font-size:11.5px;color:var(--muted);text-align:center;display:none">
      WAMP Default: Username <b>root</b> with empty password
    </div>
  </div>
</div>

<!-- Row Edit Modal -->
<div class="modal-bg" id="edit-modal">
  <div class="modal">
    <div class="modal-head">
      <span id="edit-modal-title">Edit Row</span>
      <button class="btn sm" onclick="closeEditModal()">✕</button>
    </div>
    <div class="modal-body" id="edit-modal-body"></div>
  </div>
</div>

<script>
const S = {
  info: null,
  activeDb: 'wamp_local',
  activeTable: '',
  tab: 'home',
  lang: localStorage.getItem('pma_lang') || 'en',
  theme: localStorage.getItem('pma_theme') || 'pmahomme',
  page: 1,
  limit: 50,
  orderBy: '',
  orderDir: 'ASC',
  searchCol: '',
  searchOp: 'LIKE',
  searchVal: '',
  lastBrowseSql: '',
  lastRows: [],
  lastCols: [],
  lastPkCol: '',
  sqlText: 'SELECT * FROM projects;'
};

if (S.theme === 'dark') document.body.classList.add('dark');
applyLang();

function T(en, fa) { return S.lang === 'fa' ? fa : en; }
function esc(s) {
  return String(s == null ? '' : s)
    .replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
}

function applyLang() {
  document.documentElement.lang = S.lang;
  document.documentElement.dir = S.lang === 'fa' ? 'rtl' : 'ltr';
  const lb = document.getElementById('lang-btn');
  if (lb) lb.textContent = S.lang === 'fa' ? 'EN' : 'FA';
  const ll = document.getElementById('login-lang');
  if (ll) ll.value = S.lang;
}

function setLang(l) {
  S.lang = l;
  localStorage.setItem('pma_lang', l);
  applyLang();
  renderTabs();
  renderCurrent();
}
function toggleLang() { setLang(S.lang === 'en' ? 'fa' : 'en'); }
function toggleTheme() {
  document.body.classList.toggle('dark');
  S.theme = document.body.classList.contains('dark') ? 'dark' : 'pmahomme';
  localStorage.setItem('pma_theme', S.theme);
}
function toggleSidebar() { document.getElementById('sidebar').classList.toggle('collapsed'); }

function showNotice(msg, isErr) {
  const el = document.getElementById('notice');
  el.textContent = msg;
  el.className = isErr ? 'notice err' : 'notice';
  el.style.display = 'block';
}
function clearNotice() { document.getElementById('notice').style.display = 'none'; }

async function api(url, opts) {
  const res = await fetch(url, opts);
  let data = {};
  try { data = await res.json(); } catch(_) {}
  if (res.status === 401 && data.needAuth) checkAuthAndBoot();
  return { ok: res.ok, status: res.status, data };
}

async function refreshAll() {
  const { ok, data } = await api('/phpmyadmin/api/info');
  if (!ok) return;
  S.info = data;
  S.activeDb = data.activeDb;
  const tables = data.tables || [];
  if (S.activeTable && !tables.some(t => t.name === S.activeTable)) S.activeTable = '';
  const pkgEl = document.getElementById('foot-pkg');
  if (pkgEl) {
    pkgEl.innerHTML = data.officialPackageInstalled
      ? '<span class="badge-ok">Official 5.2.3 Installed</span> ' + esc(data.officialPackageSummary)
      : '<span class="badge-warn">Official ZIP not downloaded</span>';
  }
  renderNav();
  renderCrumb();
  renderTabs();
  renderCurrent();
}

function renderCrumb() {
  let html = T('Server:', 'سرور:') + ' <b>127.0.0.1</b>';
  html += ' <span class="crumb-sep">»</span> ' + T('Database:', 'دیتابیس:') + ' <b onclick="S.activeTable=\'\';showTab(\'home\')" style="cursor:pointer">' + esc(S.activeDb) + '</b>';
  if (S.activeTable) {
    html += ' <span class="crumb-sep">»</span> ' + T('Table:', 'جدول:') + ' <b>' + esc(S.activeTable) + '</b>';
  }
  document.getElementById('crumb').innerHTML = html;
}

function renderNav() {
  const tree = document.getElementById('nav-tree');
  const q = (document.getElementById('nav-filter').value || '').toLowerCase();
  const dbs = (S.info && S.info.databases) || [];
  const tbls = ((S.info && S.info.tables) || []).filter(t => !q || t.name.toLowerCase().includes(q));
  let html = '<div class="nav-new" onclick="showTab(\'databases\')"><span>[+]</span> ' + T('New', 'جدید') + '</div>';
  dbs.forEach(db => {
    const isAct = db.name === S.activeDb;
    html += '<div class="nav-db">';
    html += '<div class="nav-db-row ' + (isAct ? 'active' : '') + '" onclick="switchDb(\'' + esc(db.name) + '\')">';
    html += '<span class="nav-toggle">' + (isAct ? '-' : '+') + '</span>';
    html += '<span>🗄 ' + esc(db.name) + '</span>';
    html += '</div>';
    if (isAct) {
      html += '<div class="nav-tbls">';
      html += '<div class="nav-tbl-row" onclick="showTab(\'operations\')" style="color:var(--link);font-weight:700">+ ' + T('New Table', 'جدول جدید') + '</div>';
      tbls.forEach(t => {
        const ta = t.name === S.activeTable;
        html += '<div class="nav-tbl-row ' + (ta ? 'active' : '') + '" onclick="openTable(\'' + esc(t.name) + '\')">';
        html += '<span>▤ ' + esc(t.name) + '</span><span class="tbl-cnt">' + t.rowCount + '</span></div>';
      });
      html += '</div>';
    }
    html += '</div>';
  });
  tree.innerHTML = html;
}

async function switchDb(name) {
  if (name === S.activeDb && S.tab !== 'home') { S.activeTable = ''; showTab('home'); return; }
  await api('/phpmyadmin/api/databases/switch', {
    method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ name })
  });
  S.activeTable = '';
  S.page = 1;
  clearNotice();
  await refreshAll();
  showTab('home');
}

function openTable(name) {
  S.activeTable = name;
  S.page = 1;
  S.orderBy = '';
  S.searchVal = '';
  S.sqlText = 'SELECT * FROM `' + name + '` LIMIT 50;';
  if (window.innerWidth <= 760) document.getElementById('sidebar').classList.add('collapsed');
  showTab('browse');
}

function renderTabs() {
  const defs = [
    ['home', T('Home', 'خانه')],
    ['browse', T('Browse', 'مرور')],
    ['structure', T('Structure', 'ساختار')],
    ['sql', 'SQL'],
    ['search', T('Search', 'جستجو')],
    ['insert', T('Insert', 'درج')],
    ['export', T('Export', 'خروجی')],
    ['import', T('Import', 'ورود')],
    ['operations', T('Operations', 'عملیات')],
    ['databases', T('Databases', 'دیتابیس‌ها')],
    ['status', T('Status', 'وضعیت')]
  ];
  document.getElementById('tabs-bar').innerHTML = defs.map(([id, label]) =>
    '<button class="tab ' + (S.tab === id ? 'active' : '') + '" onclick="showTab(\'' + id + '\')">' + label + '</button>'
  ).join('');
}

function showTab(tab) {
  S.tab = tab;
  clearNotice();
  renderCrumb();
  renderNav();
  renderTabs();
  renderCurrent();
}

function renderCurrent() {
  const v = document.getElementById('view');
  if (S.tab === 'home') renderHome(v);
  else if (S.tab === 'browse') renderBrowse(v);
  else if (S.tab === 'structure') renderStructure(v);
  else if (S.tab === 'sql') renderSql(v);
  else if (S.tab === 'search') renderSearch(v);
  else if (S.tab === 'insert') renderInsert(v);
  else if (S.tab === 'export') renderExport(v);
  else if (S.tab === 'import') renderImport(v);
  else if (S.tab === 'operations') renderOperations(v);
  else if (S.tab === 'databases') renderDatabases(v);
  else if (S.tab === 'status') renderStatus(v);
}

function renderHome(v) {
  const info = S.info || {};
  const tbls = info.tables || [];
  let html = '<div class="home-grid">';
  html += '<div class="pma-card"><div class="pma-card-head">' + T('Database server', 'سرور پایگاه داده') + '</div><div class="pma-card-body"><div class="kv-list">' +
    '<div><b>Server:</b> 127.0.0.1 (Local Embedded)</div>' +
    '<div><b>Server type:</b> SQLite 3 + MySQL-Compat</div>' +
    '<div><b>Server version:</b> ' + esc(info.sqliteVersion || '3.x') + '</div>' +
    '<div><b>User:</b> root@localhost</div>' +
    '<div><b>Server charset:</b> UTF-8 Unicode (utf8mb4)</div>' +
    '<div><b>Active DB:</b> ' + esc(S.activeDb) + '</div>' +
    '</div></div></div>';
  html += '<div class="pma-card"><div class="pma-card-head">' + T('Web server & phpMyAdmin', 'وب‌سرور و phpMyAdmin') + '</div><div class="pma-card-body"><div class="kv-list">' +
    '<div><b>Web server:</b> DLS Host Embedded HTTP</div>' +
    '<div><b>PHP runtime:</b> ' + esc(info.phpMode || 'PHP WASM') + '</div>' +
    '<div><b>Official GitHub ZIP:</b> ' + (info.officialPackageInstalled ? '<span class="badge-ok">Installed</span> ' + esc(info.officialPackageSummary) : '<span class="badge-warn">Not downloaded</span>') + '</div>' +
    '<div><b>Theme:</b> <button class="btn sm" onclick="toggleTheme()">' + (S.theme === 'dark' ? 'pmahomme (Light)' : 'DLS Dark') + '</button></div>' +
    '<div><b>Language:</b> <button class="btn sm" onclick="toggleLang()">' + (S.lang === 'en' ? 'فارسی' : 'English') + '</button></div>' +
    '</div></div></div>';
  html += '</div>';

  html += '<div class="pma-card"><div class="pma-card-head"><span>' + T('Tables in', 'جدول‌های دیتابیس') + ' ' + esc(S.activeDb) + '</span><button class="btn sm primary" onclick="showTab(\'operations\')">+ ' + T('Create Table', 'ساخت جدول') + '</button></div>';
  if (!tbls.length) {
    html += '<div class="pma-card-body">' + T('No tables found in database.', 'جدولی در این دیتابیس یافت نشد.') + '</div></div>';
  } else {
    html += '<div class="tbl-wrap"><table class="pma"><thead><tr><th>Table</th><th>Action</th><th>Rows</th><th>Columns</th></tr></thead><tbody>';
    tbls.forEach(t => {
      html += '<tr><td><a href="#" onclick="openTable(\'' + esc(t.name) + '\');return false"><b>' + esc(t.name) + '</b></a></td>' +
        '<td class="act-links"><a href="#" onclick="openTable(\'' + esc(t.name) + '\');return false">Browse</a>' +
        '<a href="#" onclick="S.activeTable=\'' + esc(t.name) + '\';showTab(\'structure\');return false">Structure</a>' +
        '<a href="#" onclick="S.activeTable=\'' + esc(t.name) + '\';showTab(\'insert\');return false">Insert</a>' +
        '<a class="del" href="#" onclick="dropTableByName(\'' + esc(t.name) + '\');return false">Drop</a></td>' +
        '<td>' + t.rowCount + '</td><td>' + (t.columns ? t.columns.length : 0) + '</td></tr>';
    });
    html += '</tbody></table></div></div>';
  }
  v.innerHTML = html;
}

async function renderBrowse(v) {
  if (!S.activeTable) { renderHome(v); return; }
  const qs = new URLSearchParams({
    table: S.activeTable, page: S.page, limit: S.limit,
    orderBy: S.orderBy, orderDir: S.orderDir,
    searchCol: S.searchCol, searchOp: S.searchOp, searchVal: S.searchVal
  });
  const { ok, data } = await api('/phpmyadmin/api/browse?' + qs.toString());
  if (!ok || data.isError) { showNotice(data.message || 'Query error', true); v.innerHTML = ''; return; }
  S.lastRows = data.rows || [];
  S.lastCols = data.columns || [];
  S.lastPkCol = data.pkColumn || '';
  const total = data.totalRows || 0;
  const maxPage = Math.max(1, Math.ceil(total / S.limit));
  const sqlPreview = 'SELECT * FROM `' + S.activeTable + '`' + (S.orderBy ? ' ORDER BY `' + S.orderBy + '` ' + S.orderDir : '') + ' LIMIT ' + S.limit + ';';

  let html = '<div class="sql-banner">Showing rows ' + (S.lastRows.length ? ((S.page - 1) * S.limit + 1) : 0) + ' - ' + ((S.page - 1) * S.limit + S.lastRows.length) + ' (' + total + ' total)<br/><code>' + esc(sqlPreview) + '</code> &nbsp; <a href="#" onclick="S.sqlText=\'' + esc(sqlPreview) + '\';showTab(\'sql\');return false">[Edit]</a></div>';
  html += '<div class="toolbar"><div>' +
    '<button class="btn sm" ' + (S.page <= 1 ? 'disabled' : '') + ' onclick="S.page--;renderBrowse(document.getElementById(\'view\'))">◀ Prev</button> ' +
    '<span style="font-size:11.5px;margin:0 6px">Page <b>' + S.page + '</b> / ' + maxPage + '</span> ' +
    '<button class="btn sm" ' + (S.page >= maxPage ? 'disabled' : '') + ' onclick="S.page++;renderBrowse(document.getElementById(\'view\'))">Next ▶</button>' +
    '</div><div style="display:flex;gap:6px">' +
    '<a class="btn sm" href="/phpmyadmin/api/export?format=csv&download=1&table=' + encodeURIComponent(S.activeTable) + '">Export CSV</a>' +
    '<button class="btn sm primary" onclick="showTab(\'insert\')">+ Insert</button></div></div>';

  html += '<div class="tbl-wrap"><table class="pma"><thead><tr>';
  if (S.lastPkCol) html += '<th>Action</th>';
  S.lastCols.forEach(c => {
    const arrow = S.orderBy === c ? (S.orderDir === 'ASC' ? ' ▲' : ' ▼') : '';
    html += '<th onclick="sortBy(\'' + esc(c) + '\')">' + esc(c) + arrow + '</th>';
  });
  html += '</tr></thead><tbody>';
  if (!S.lastRows.length) {
    html += '<tr><td colspan="' + (S.lastCols.length + 1) + '" style="text-align:center;color:var(--muted);padding:16px">Empty result set</td></tr>';
  } else {
    S.lastRows.forEach((row, idx) => {
      html += '<tr>';
      if (S.lastPkCol) {
        html += '<td class="act-links"><a href="#" onclick="openEditRow(' + idx + ');return false">Edit</a><a class="del" href="#" onclick="deleteRow(' + idx + ');return false">Delete</a></td>';
      }
      row.forEach(cell => {
        const isNull = cell === 'NULL';
        html += '<td title="' + esc(cell) + '">' + (isNull ? '<i style="color:var(--muted)">NULL</i>' : esc(cell)) + '</td>';
      });
      html += '</tr>';
    });
  }
  html += '</tbody></table></div>';
  v.innerHTML = html;
}

function sortBy(col) {
  if (S.orderBy === col) S.orderDir = S.orderDir === 'ASC' ? 'DESC' : 'ASC';
  else { S.orderBy = col; S.orderDir = 'ASC'; }
  renderBrowse(document.getElementById('view'));
}

function openEditRow(idx) {
  const row = S.lastRows[idx];
  if (!row) return;
  const pkIdx = S.lastCols.indexOf(S.lastPkCol);
  const pkVal = pkIdx >= 0 ? row[pkIdx] : '';
  document.getElementById('edit-modal-title').textContent = 'Edit row (' + S.lastPkCol + ' = ' + pkVal + ')';
  let html = '<div class="form-grid">';
  S.lastCols.forEach((c, i) => {
    const dis = c === S.lastPkCol ? 'readonly' : '';
    html += '<label class="fld">' + esc(c) + '<input type="text" id="ed-' + i + '" value="' + esc(row[i]) + '" ' + dis + ' /></label>';
  });
  html += '</div><div style="display:flex;gap:8px;justify-content:flex-end"><button class="btn" onclick="closeEditModal()">Cancel</button><button class="btn primary" onclick="saveEditRow(\'' + esc(pkVal) + '\')">Go (Save)</button></div>';
  document.getElementById('edit-modal-body').innerHTML = html;
  document.getElementById('edit-modal').classList.add('open');
}
function closeEditModal() { document.getElementById('edit-modal').classList.remove('open'); }
async function saveEditRow(pkVal) {
  const values = {};
  S.lastCols.forEach((c, i) => { if (c !== S.lastPkCol) values[c] = document.getElementById('ed-' + i).value; });
  const { ok, data } = await api('/phpmyadmin/api/row/update', {
    method:'POST', headers:{'Content-Type':'application/json'},
    body:JSON.stringify({ table:S.activeTable, pkColumn:S.lastPkCol, pkValue:pkVal, values })
  });
  closeEditModal();
  showNotice(data.message || (ok ? 'Row updated' : 'Error'), !ok);
  renderBrowse(document.getElementById('view'));
}
async function deleteRow(idx) {
  const row = S.lastRows[idx];
  const pkIdx = S.lastCols.indexOf(S.lastPkCol);
  const pkVal = pkIdx >= 0 ? row[pkIdx] : '';
  if (!confirm('Delete row ' + S.lastPkCol + ' = ' + pkVal + '?')) return;
  const { ok, data } = await api('/phpmyadmin/api/row/delete', {
    method:'POST', headers:{'Content-Type':'application/json'},
    body:JSON.stringify({ table:S.activeTable, pkColumn:S.lastPkCol, pkValue:pkVal })
  });
  showNotice(data.message || (ok ? 'Deleted' : 'Error'), !ok);
  refreshAll();
}

function renderStructure(v) {
  const tbl = ((S.info && S.info.tables) || []).find(t => t.name === S.activeTable);
  if (!tbl) { renderOperations(v); return; }
  let html = '<div class="pma-card"><div class="pma-card-head">Table structure: ' + esc(tbl.name) + '</div>';
  html += '<div class="tbl-wrap"><table class="pma"><thead><tr><th>#</th><th>Name</th><th>Type</th><th>Null</th><th>Key</th></tr></thead><tbody>';
  tbl.columns.forEach((c, i) => {
    html += '<tr><td>' + (i + 1) + '</td><td><b>' + esc(c.name) + '</b></td><td class="mono">' + esc(c.type || 'TEXT') + '</td><td>' + (c.notNull ? 'No' : 'Yes') + '</td><td>' + (c.pk ? '🔑 PRIMARY' : '') + '</td></tr>';
  });
  html += '</tbody></table></div></div>';
  html += '<div class="pma-card"><div class="pma-card-head">Add column</div><div class="pma-card-body"><div class="form-grid">' +
    '<label class="fld">Column Name<input type="text" id="ac-name" /></label>' +
    '<label class="fld">Type<select id="ac-type"><option>TEXT</option><option>INTEGER</option><option>REAL</option><option>BLOB</option></select></label>' +
    '<label class="fld">Default<input type="text" id="ac-def" /></label></div>' +
    '<div><button class="btn primary" onclick="addCol()">Go</button></div></div></div>';
  v.innerHTML = html;
}
async function addCol() {
  const { ok, data } = await api('/phpmyadmin/api/table/add-column', {
    method:'POST', headers:{'Content-Type':'application/json'},
    body:JSON.stringify({ table:S.activeTable, name:document.getElementById('ac-name').value, type:document.getElementById('ac-type').value, defaultVal:document.getElementById('ac-def').value })
  });
  showNotice(data.message || (ok ? 'Column added' : 'Error'), !ok);
  if (ok) refreshAll();
}

function renderSql(v) {
  v.innerHTML = '<div class="pma-card"><div class="pma-card-head">Run SQL query/queries on database <b>' + esc(S.activeDb) + '</b></div><div class="pma-card-body">' +
    '<textarea id="sql-box" class="sql-editor">' + esc(S.sqlText) + '</textarea>' +
    '<div class="toolbar"><div style="display:flex;flex-wrap:wrap;gap:4px">' +
    '<button class="btn sm" onclick="setSql(\'SHOW DATABASES;\')">SHOW DATABASES</button>' +
    '<button class="btn sm" onclick="setSql(\'SHOW TABLES;\')">SHOW TABLES</button>' +
    '<button class="btn sm" onclick="setSql(\'SELECT VERSION();\')">VERSION()</button>' +
    (S.activeTable ? '<button class="btn sm" onclick="setSql(\'SELECT * FROM `' + esc(S.activeTable) + '` LIMIT 50;\')">SELECT *</button><button class="btn sm" onclick="setSql(\'DESCRIBE `' + esc(S.activeTable) + '`;\')">DESCRIBE</button>' : '') +
    '<button class="btn sm" onclick="setSql(\'\')">Clear</button>' +
    '</div><button class="btn primary" onclick="runSql()">Go</button></div></div></div><div id="sql-out"></div>';
}
function setSql(q) { S.sqlText = q; document.getElementById('sql-box').value = q; }
async function runSql() {
  S.sqlText = document.getElementById('sql-box').value;
  const { ok, data } = await api('/phpmyadmin/api/query', {
    method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ sql:S.sqlText })
  });
  showNotice(data.message || (ok ? 'OK' : 'Error'), !ok);
  const out = document.getElementById('sql-out');
  if (ok && data.columns && data.columns.length) {
    let html = '<div class="tbl-wrap"><table class="pma"><thead><tr>' + data.columns.map(c => '<th>' + esc(c) + '</th>').join('') + '</tr></thead><tbody>';
    (data.rows || []).forEach(r => { html += '<tr>' + r.map(x => '<td>' + esc(x) + '</td>').join('') + '</tr>'; });
    html += '</tbody></table></div>';
    out.innerHTML = html;
  } else { out.innerHTML = ''; }
  const infoRes = await api('/phpmyadmin/api/info');
  if (infoRes.ok) { S.info = infoRes.data; S.activeDb = infoRes.data.activeDb; renderNav(); renderCrumb(); }
}

function renderSearch(v) {
  const tbl = ((S.info && S.info.tables) || []).find(t => t.name === S.activeTable);
  if (!tbl) { showNotice('Select a table first.', true); v.innerHTML = ''; return; }
  v.innerHTML = '<div class="pma-card"><div class="pma-card-head">Search table `' + esc(tbl.name) + '`</div><div class="pma-card-body"><div class="form-grid">' +
    '<label class="fld">Column<select id="sc-col">' + tbl.columns.map(c => '<option>' + esc(c.name) + '</option>').join('') + '</select></label>' +
    '<label class="fld">Operator<select id="sc-op"><option>LIKE</option><option>=</option><option>!=</option><option>&gt;</option><option>&lt;</option></select></label>' +
    '<label class="fld">Value<input type="text" id="sc-val" /></label></div>' +
    '<div><button class="btn primary" onclick="doSearch()">Go</button></div></div></div>';
}
function doSearch() {
  S.searchCol = document.getElementById('sc-col').value;
  S.searchOp = document.getElementById('sc-op').value;
  S.searchVal = document.getElementById('sc-val').value;
  S.page = 1;
  showTab('browse');
}

function renderInsert(v) {
  const tbl = ((S.info && S.info.tables) || []).find(t => t.name === S.activeTable);
  if (!tbl) { showNotice('Select a table first.', true); v.innerHTML = ''; return; }
  let html = '<div class="pma-card"><div class="pma-card-head">Insert into `' + esc(tbl.name) + '`</div><div class="pma-card-body"><div class="form-grid">';
  tbl.columns.forEach(c => {
    html += '<label class="fld">' + esc(c.name) + ' <span style="font-weight:400">(' + esc(c.type || 'TEXT') + ')</span><input type="text" id="ins-' + esc(c.name) + '" placeholder="' + (c.pk ? 'auto' : '') + '" /></label>';
  });
  html += '</div><div><button class="btn primary" onclick="doInsert()">Go</button></div></div></div>';
  v.innerHTML = html;
}
async function doInsert() {
  const tbl = ((S.info && S.info.tables) || []).find(t => t.name === S.activeTable);
  const values = {};
  tbl.columns.forEach(c => { values[c.name] = document.getElementById('ins-' + c.name).value; });
  const { ok, data } = await api('/phpmyadmin/api/row/insert', {
    method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ table:S.activeTable, values })
  });
  showNotice(data.message || (ok ? 'Row inserted' : 'Error'), !ok);
  if (ok) refreshAll();
}

function renderOperations(v) {
  const tbl = S.activeTable;
  let html = '<div class="pma-card"><div class="pma-card-head">Create new table</div><div class="pma-card-body">' +
    '<textarea id="ct-sql" class="sql-editor" style="min-height:110px">CREATE TABLE `items` (\n  `id` INT NOT NULL AUTO_INCREMENT,\n  `title` VARCHAR(120) NOT NULL,\n  `price` DOUBLE DEFAULT 0,\n  `created_at` DATETIME DEFAULT CURRENT_TIMESTAMP,\n  PRIMARY KEY (`id`)\n) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;</textarea>' +
    '<div><button class="btn primary" onclick="createTableSql()">Go (Create Table)</button></div></div></div>';
  if (tbl) {
    html += '<div class="pma-card"><div class="pma-card-head">Table maintenance: `' + esc(tbl) + '`</div><div class="pma-card-body">' +
      '<div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">' +
      '<input type="text" id="ren-name" value="' + esc(tbl) + '" />' +
      '<button class="btn" onclick="renameTable()">Rename table</button>' +
      '<button class="btn" onclick="truncateTable()">Empty (TRUNCATE)</button>' +
      '<button class="btn danger" onclick="dropTableByName(\'' + esc(tbl) + '\')">Delete table (DROP)</button>' +
      '</div></div></div>';
  }
  v.innerHTML = html;
}
async function createTableSql() {
  const sql = document.getElementById('ct-sql').value;
  const { ok, data } = await api('/phpmyadmin/api/table/create', { method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ sql }) });
  showNotice(data.message || (ok ? 'Table created' : 'Error'), !ok);
  if (ok) refreshAll();
}
async function renameTable() {
  const newName = document.getElementById('ren-name').value.trim();
  const { ok, data } = await api('/phpmyadmin/api/table/rename', { method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ oldName:S.activeTable, newName }) });
  showNotice(data.message || '', !ok);
  if (ok) { S.activeTable = newName; refreshAll(); }
}
async function truncateTable() {
  if (!confirm('Empty table ' + S.activeTable + '?')) return;
  const { ok, data } = await api('/phpmyadmin/api/table/truncate', { method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ table:S.activeTable }) });
  showNotice(data.message || '', !ok);
  if (ok) refreshAll();
}
async function dropTableByName(t) {
  if (!confirm('Drop table `' + t + '` permanently?')) return;
  const { ok, data } = await api('/phpmyadmin/api/table/drop', { method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ table:t }) });
  showNotice(data.message || '', !ok);
  if (ok) { if (S.activeTable === t) S.activeTable = ''; refreshAll(); }
}

function renderDatabases(v) {
  const dbs = (S.info && S.info.databases) || [];
  let html = '<div class="pma-card"><div class="pma-card-head">Create database</div><div class="pma-card-body"><div style="display:flex;gap:8px;flex-wrap:wrap">' +
    '<input type="text" id="new-db" placeholder="Database name" /><button class="btn primary" onclick="createDb()">Create</button></div></div></div>';
  html += '<div class="pma-card"><div class="pma-card-head">Databases</div><div class="tbl-wrap"><table class="pma"><thead><tr><th>Database</th><th>Tables</th><th>Size</th><th>Action</th></tr></thead><tbody>';
  dbs.forEach(d => {
    html += '<tr><td><a href="#" onclick="switchDb(\'' + esc(d.name) + '\');return false"><b>' + esc(d.name) + '</b></a></td><td>' + d.tableCount + '</td><td>' + (d.sizeBytes / 1024).toFixed(1) + ' KB</td>' +
      '<td class="act-links"><a href="#" onclick="switchDb(\'' + esc(d.name) + '\');return false">Open</a>' + (d.name !== 'wamp_local' ? '<a class="del" href="#" onclick="dropDb(\'' + esc(d.name) + '\');return false">Drop</a>' : '') + '</td></tr>';
  });
  html += '</tbody></table></div></div>';
  v.innerHTML = html;
}
async function createDb() {
  const name = document.getElementById('new-db').value.trim();
  const { ok, data } = await api('/phpmyadmin/api/databases/create', { method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ name }) });
  showNotice(data.message || '', !ok);
  if (ok) refreshAll();
}
async function dropDb(name) {
  if (!confirm('Drop database ' + name + '?')) return;
  const { ok, data } = await api('/phpmyadmin/api/databases/drop', { method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ name }) });
  showNotice(data.message || '', !ok);
  if (ok) refreshAll();
}

function renderImport(v) {
  v.innerHTML = '<div class="pma-card"><div class="pma-card-head">Importing into database `' + esc(S.activeDb) + '` (MySQL-Compat supported)</div><div class="pma-card-body">' +
    '<input type="file" accept=".sql,.txt" onchange="loadSqlFile(this)" />' +
    '<textarea id="imp-sql" class="sql-editor" placeholder="Paste phpMyAdmin / MySQL .sql dump here..."></textarea>' +
    '<div><button class="btn primary" onclick="doImport()">Go (Import)</button></div></div></div>';
}
function loadSqlFile(inp) {
  const f = inp.files && inp.files[0]; if (!f) return;
  const r = new FileReader(); r.onload = () => { document.getElementById('imp-sql').value = r.result; }; r.readAsText(f);
}
async function doImport() {
  const sql = document.getElementById('imp-sql').value;
  const { ok, data } = await api('/phpmyadmin/api/import', { method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ sql }) });
  showNotice(data.message || '', !ok);
  if (ok) refreshAll();
}

function renderExport(v) {
  const tbl = S.activeTable;
  v.innerHTML = '<div class="pma-card"><div class="pma-card-head">Exporting from `' + esc(S.activeDb) + '`</div><div class="pma-card-body"><div style="display:flex;gap:8px;flex-wrap:wrap">' +
    '<a class="btn primary" href="/phpmyadmin/api/export?format=sql&download=1">Export DB (.sql)</a>' +
    '<a class="btn" href="/phpmyadmin/api/export?format=json&download=1">Export DB (.json)</a>' +
    (tbl ? '<a class="btn" href="/phpmyadmin/api/export?format=sql&download=1&table=' + encodeURIComponent(tbl) + '">Table `' + esc(tbl) + '` (.sql)</a>' +
           '<a class="btn" href="/phpmyadmin/api/export?format=csv&download=1&table=' + encodeURIComponent(tbl) + '">Table `' + esc(tbl) + '` (.csv)</a>' : '') +
    '</div></div></div>';
}

function renderStatus(v) {
  const info = S.info || {};
  v.innerHTML = '<div class="pma-card"><div class="pma-card-head">Server Status & Official Package</div><div class="tbl-wrap"><table class="pma"><tbody>' +
    '<tr><th>Database Engine</th><td>' + esc(info.engine) + '</td></tr>' +
    '<tr><th>SQLite Version</th><td>' + esc(info.sqliteVersion) + '</td></tr>' +
    '<tr><th>MySQL-Compat</th><td>SHOW DATABASES, SHOW TABLES, DESCRIBE, USE, CREATE TABLE/DATABASE, AUTO_INCREMENT, ENGINE=InnoDB, INSERT IGNORE, REPLACE, NOW()</td></tr>' +
    '<tr><th>Official phpMyAdmin 5.2.3</th><td>' + (info.officialPackageInstalled ? '<span class="badge-ok">Installed</span> ' + esc(info.officialPackageSummary) + ' • ' + esc(info.officialPackageSource || 'GitHub') : '<span class="badge-warn">Not downloaded</span>') + '</td></tr>' +
    '</tbody></table></div></div>' +
    (info.officialPackageInstalled ? '<div class="pma-card"><div class="pma-card-head"><span>config.inc.php</span><button class="btn sm" onclick="loadConfigPhp()">Show config.inc.php</button></div><div class="pma-card-body"><pre id="cfg-php" style="display:none;overflow-x:auto;font-size:11.5px;background:var(--sql-bg);padding:10px;border:1px solid var(--sql-b)"></pre></div></div>' : '') +
    '<div class="pma-card"><div class="pma-card-head">Technical Note</div><div class="pma-card-body" style="color:var(--muted);line-height:1.7">Official <b>phpMyAdmin 5.2.3</b> source files are downloaded from GitHub (<code>phpmyadmin/phpmyadmin</code>). Because Android 10+ and Google Play disallow downloading and executing native <code>mysqld</code> / Zend PHP binaries at runtime, this local WAMP-style <code>pmahomme</code> console runs on embedded <b>SQLite 3</b> with a <b>MySQL-Compat</b> translation layer.</div></div>';
}
async function loadConfigPhp() {
  const el = document.getElementById('cfg-php');
  const { data } = await api('/phpmyadmin/api/config-php');
  el.textContent = data.exists ? data.content : 'config.inc.php not found';
  el.style.display = 'block';
}

async function checkAuthAndBoot() {
  const { data } = await api('/phpmyadmin/api/auth/status');
  if (data.requireLogin && !data.authenticated) {
    document.getElementById('login-user').value = data.defaultUserHint || 'root';
    document.getElementById('login-hint').style.display = data.isDefaultNoPassword ? 'block' : 'none';
    document.getElementById('login-screen').classList.add('open');
    document.getElementById('logout-btn').style.display = 'none';
    return;
  }
  document.getElementById('login-screen').classList.remove('open');
  document.getElementById('logout-btn').style.display = data.requireLogin ? 'inline-flex' : 'none';
  await refreshAll();
}
async function doLogin() {
  const username = document.getElementById('login-user').value.trim();
  const password = document.getElementById('login-pass').value;
  const errBox = document.getElementById('login-err');
  errBox.style.display = 'none';
  const { ok, data } = await api('/phpmyadmin/api/auth/login', {
    method:'POST', headers:{'Content-Type':'application/json'}, body:JSON.stringify({ username, password })
  });
  if (!ok) { errBox.textContent = data.message || 'Access denied'; errBox.style.display = 'block'; return; }
  document.getElementById('login-screen').classList.remove('open');
  document.getElementById('logout-btn').style.display = 'inline-flex';
  await refreshAll();
}
async function logout() {
  await api('/phpmyadmin/api/auth/logout', { method:'POST' });
  document.getElementById('login-pass').value = '';
  checkAuthAndBoot();
}

checkAuthAndBoot();
</script>
</body>
</html>"""
}
