package com.DLS.Host.ir.ui.theme

import androidx.compose.runtime.Composable
import com.DLS.Host.ir.data.AppLanguage
import com.DLS.Host.ir.data.IndexPriority
import com.DLS.Host.ir.data.ModuleCategory

private val AR_MAP: Map<String, String> = mapOf(
    // Bottom navigation & common
    "Dashboard" to "لوحة التحكم",
    "Files" to "الملفات",
    "Database" to "قاعدة البيانات",
    "Downloads" to "التنزيلات",
    "Settings" to "الإعدادات",
    "Back" to "رجوع",
    "Close" to "إغلاق",
    "Cancel" to "إلغاء",
    "Save" to "حفظ",
    "Apply" to "تطبيق",
    "Reset" to "إعادة ضبط",
    "Delete" to "حذف",
    "Refresh" to "تحديث",
    "Run" to "تشغيل",
    "Verify" to "اختبار",
    "Download" to "تنزيل",
    "Install" to "تثبيت",
    "Manage" to "إدارة",
    "Switch ▸" to "تبديل ◂",
    "All" to "الكل",
    "Installed" to "المثبتة",
    "Not Installed" to "غير مثبت",
    "Active" to "نشط",
    "Legacy" to "قديم",
    "Get" to "تنزيل",
    // Settings
    "Advanced Server Settings" to "إعدادات الخادم المتقدمة",
    "Language, theme, HTTP, network, PHP & database" to "اللغة، المظهر، HTTP، الشبكة، PHP وقاعدة البيانات",
    "Language & Appearance" to "اللغة والمظهر",
    "Language:" to "اللغة:",
    "App Theme" to "مظهر التطبيق",
    "Dark" to "داكن",
    "Light" to "فاتح",
    "Blue & Pink" to "أزرق ووردي",
    "Network & Port (HTTP)" to "الشبكة والمنفذ (HTTP)",
    "Allow LAN Access (0.0.0.0)" to "السماح بالوصول عبر الشبكة المحلية (LAN)",
    "Auto-start on App Launch" to "التشغيل التلقائي عند فتح التطبيق",
    "Automatically start HTTP server when opened" to "تشغيل خادم HTTP تلقائياً عند الفتح",
    "Run in Background (When Closed)" to "التشغيل في الخلفية (عند الإغلاق)",
    "Keep server alive via Android foreground service" to "إبقاء الخادم يعمل عبر خدمة أندرويد في الخلفية",
    "Engine & Routing" to "المحرك والتوجيه",
    "Execute <?php ... ?> and <?= ... ?> tags internally" to "تنفيذ وسوم <?php ... ?> و <?= ... ?> داخلياً",
    "Local SQLite Database" to "قاعدة بيانات SQLite المحلية",
    "Enable built-in SQLite engine" to "تفعيل محرك SQLite المدمج",
    "Web phpMyAdmin Console" to "لوحة تحكم phpMyAdmin على الويب",
    "Accessible at /phpmyadmin" to "متاح عبر المسار /phpmyadmin",
    "Directory Listing" to "عرض قائمة المجلدات",
    "List files when no index page exists" to "عرض الملفات عند عدم وجود صفحة index",
    "SPA Fallback Mode" to "وضع SPA Fallback",
    "Route unknown paths to index.html (React/Vue)" to "توجيه المسارات غير المعروفة إلى index.html",
    "Enable CORS Headers" to "تفعيل ترويسات CORS",
    "Allow cross-origin API requests" to "السماح بطلبات API عبر النطاقات",
    "Default Index Priority" to "أولوية الملف الافتراضي",
    "phpMyAdmin Login (WAMP Default)" to "تسجيل دخول phpMyAdmin (افتراضي WAMP)",
    "Require Login Screen" to "طلب شاشة تسجيل الدخول",
    "Show WAMP-style login form for /phpmyadmin" to "عرض نموذج الدخول بنمط WAMP لـ /phpmyadmin",
    "WAMP Default" to "افتراضي WAMP",
    "Maintenance" to "الصيانة",
    "Reset Demo Files" to "إعادة ضبط الملفات التجريبية",
    "Clear Logs" to "مسح السجلات",
    "Re-open Initial Module Setup" to "إعادة فتح شاشة الإعداد والتنزيلات الافتراضية",
    "Reset Starter Project?" to "إعادة ضبط المشروع التجريبي؟",
    // Dashboard
    "Start" to "تشغيل",
    "Stop" to "إيقاف",
    "Restart" to "إعادة تشغيل",
    "Terminal" to "الطرفية",
    "Full Terminal" to "الطرفية الكاملة",
    "Logs" to "السجلات",
    "Virtual Hosts" to "المضيفون الافتراضيون",
    "Cron Jobs" to "المهام المجدولة (Cron)",
    "New Project" to "مشروع من قالب",
    "Versions & Quick Switch" to "الإصدارات والتبديل السريع",
    // Runtimes & Downloads
    "Version Switcher & Runtimes" to "إدارة وتبديل الإصدارات",
    "Real Runtimes & Version Switcher" to "الإصدارات والمحركات الحقيقية",
    "Libraries, GitHub & Downloads" to "المكتبات وGitHub والتنزيلات",
    "Use Version" to "استخدام هذا الإصدار",
    "Active Default" to "الإصدار النشط",
    "Web / JS" to "الويب / JS",
    "DB / PHP" to "قاعدة البيانات / PHP",
    "Python / pip" to "بايثون / pip",
    "GitHub / URL" to "GitHub / رابط",
    "Web Modules & Libraries" to "وحدات ومكتبات الويب",
    "DLS Host Initial Setup" to "الإعداد الأولي لـ DLS Host",
    "Recommended Presets" to "الباقات المقترحة",
    "Full Default" to "الافتراضي الكامل",
    "Lite Web Pack" to "باقة الويب الخفيفة",
    "Skip & download later" to "تخطي والتنزيل لاحقاً",
    "Continue to Dashboard" to "المتابعة إلى لوحة التحكم",
    "index.php then index.html" to "index.php ثم index.html",
    "index.html then index.php" to "index.html ثم index.php",
    "cPanel & Hosting Tools" to "لوحة cPanel وأدوات الاستضافة",
    "Web cPanel" to "لوحة cPanel للويب",
    "Deploy to cPanel Host" to "النشر على استضافة cPanel",
    "Auto Live Reload" to "التحديث التلقائي المباشر (Live Reload)",
    "Built-in Web cPanel (/cpanel)" to "لوحة cPanel المدمجة (/cpanel)",
    "cPanel Control Panel, Inspector & Deploy" to "لوحة cPanel ومراقب الطلبات والنشر",
    "Live cPanel (/cpanel) & Host Deploy" to "cPanel المباشر (/cpanel) والنشر على الاستضافة",
    "SQL Backup" to "نسخ احتياطي SQL",
    "ZIP Project" to "ضغط المشروع ZIP",
    "Pro Server & Security Tools" to "أدوات الخادم والأمان المتقدمة",
    "Pro Tools (.htaccess, Proxy, Benchmark & SEO)" to "أدوات متقدمة (.htaccess، Proxy، اختبار السرعة وSEO)",
    ".htaccess & Auth" to ".htaccess وقفل الموقع",
    "Reverse Proxy" to "الوكيل العكسي (Proxy)",
    "Benchmark" to "اختبار السرعة",
    "Security & SEO" to "الأمان وSEO",
    "Advanced Hosting Suite" to "مجموعة الاستضافة المتقدمة",
    "SMTP, Firewall, Gzip, WebSocket & GitHub" to "SMTP وجدار الحماية وGzip وWebSocket وGitHub",
    "Firewall & Gzip" to "جدار الحماية وGzip",
    "Uptime" to "وقت التشغيل",
    "GitHub & DB" to "GitHub وتصدير DB"
)

private val UR_MAP: Map<String, String> = mapOf(
    // Bottom navigation & common
    "Dashboard" to "ڈیش بورڈ",
    "Files" to "فائلیں",
    "Database" to "ڈیٹا بیس",
    "Downloads" to "ڈاؤن لوڈز",
    "Settings" to "ترتیبات",
    "Back" to "واپس",
    "Close" to "بند کریں",
    "Cancel" to "منسوخ",
    "Save" to "محفوظ کریں",
    "Apply" to "لاگو کریں",
    "Reset" to "ری سیٹ",
    "Delete" to "حذف کریں",
    "Refresh" to "تازہ کریں",
    "Run" to "چلائیں",
    "Verify" to "ٹیسٹ کریں",
    "Download" to "ڈاؤن لوڈ",
    "Install" to "انسٹال کریں",
    "Manage" to "انتظام",
    "Switch ▸" to "تبدیل کریں ◂",
    "All" to "سب",
    "Installed" to "انسٹال شدہ",
    "Not Installed" to "انسٹال نہیں",
    "Active" to "فعال",
    "Legacy" to "پرانا",
    "Get" to "حاصل کریں",
    // Settings
    "Advanced Server Settings" to "جدید سرور ترتیبات",
    "Language, theme, HTTP, network, PHP & database" to "زبان، تھیم، HTTP، نیٹ ورک، PHP اور ڈیٹا بیس",
    "Language & Appearance" to "زبان اور ظاہری شکل",
    "Language:" to "زبان:",
    "App Theme" to "ایپ تھیم",
    "Dark" to "ڈارک",
    "Light" to "لائٹ",
    "Blue & Pink" to "نیلا اور گلابی",
    "Network & Port (HTTP)" to "نیٹ ورک اور پورٹ (HTTP)",
    "Allow LAN Access (0.0.0.0)" to "مقامی نیٹ ورک (LAN) تک رسائی کی اجازت",
    "Auto-start on App Launch" to "ایپ کھلنے پر خودکار شروع کریں",
    "Automatically start HTTP server when opened" to "ایپ کھلنے پر HTTP سرور خود بخود چلائیں",
    "Run in Background (When Closed)" to "پس منظر میں چلائیں (بند ہونے پر بھی)",
    "Keep server alive via Android foreground service" to "اینڈرائیڈ فورگراؤنڈ سروس کے ذریعے سرور فعال رکھیں",
    "Engine & Routing" to "انجن اور روٹنگ",
    "Execute <?php ... ?> and <?= ... ?> tags internally" to "<?php ... ?> اور <?= ... ?> ٹیگز اندرونی طور پر چلائیں",
    "Local SQLite Database" to "مقامی SQLite ڈیٹا بیس",
    "Enable built-in SQLite engine" to "بلٹ ان SQLite انجن فعال کریں",
    "Web phpMyAdmin Console" to "ویب phpMyAdmin کنسول",
    "Accessible at /phpmyadmin" to "/phpmyadmin پر دستیاب",
    "Directory Listing" to "فولڈر فہرست دکھائیں",
    "List files when no index page exists" to "index صفحہ نہ ہونے پر فائلوں کی فہرست دکھائیں",
    "SPA Fallback Mode" to "SPA Fallback موڈ",
    "Route unknown paths to index.html (React/Vue)" to "نامعلوم راستے index.html پر بھیجیں",
    "Enable CORS Headers" to "CORS ہیڈرز فعال کریں",
    "Allow cross-origin API requests" to "کراس ڈومین API درخواستوں کی اجازت دیں",
    "Default Index Priority" to "ڈیفالٹ انڈیکس ترجیح",
    "phpMyAdmin Login (WAMP Default)" to "phpMyAdmin لاگ ان (WAMP ڈیفالٹ)",
    "Require Login Screen" to "لاگ ان اسکرین درکار ہو",
    "Show WAMP-style login form for /phpmyadmin" to "/phpmyadmin کے لیے WAMP طرز کا لاگ ان فارم دکھائیں",
    "WAMP Default" to "WAMP ڈیفالٹ",
    "Maintenance" to "دیکھ بھال",
    "Reset Demo Files" to "ڈیمو فائلیں ری سیٹ کریں",
    "Clear Logs" to "لاگز صاف کریں",
    "Re-open Initial Module Setup" to "ابتدائی ڈیفالٹ ڈاؤن لوڈ اسکرین دوبارہ کھولیں",
    "Reset Starter Project?" to "نمونہ پروجیکٹ ری سیٹ کریں؟",
    // Dashboard
    "Start" to "شروع",
    "Stop" to "روکیں",
    "Restart" to "دوبارہ شروع",
    "Terminal" to "ٹرمینل",
    "Full Terminal" to "مکمل ٹرمینل",
    "Logs" to "لاگز",
    "Virtual Hosts" to "ورچوئل ہوسٹس",
    "Cron Jobs" to "کرون جابز",
    "New Project" to "نیا پروجیکٹ",
    "Versions & Quick Switch" to "ورژنز اور تیز تبدیلی",
    // Runtimes & Downloads
    "Version Switcher & Runtimes" to "ورژن سوئچر اور رن ٹائمز",
    "Real Runtimes & Version Switcher" to "حقیقی رن ٹائمز اور ورژن سوئچر",
    "Libraries, GitHub & Downloads" to "لائبریریز، GitHub اور ڈاؤن لوڈز",
    "Use Version" to "یہ ورژن استعمال کریں",
    "Active Default" to "فعال ڈیفالٹ",
    "Web / JS" to "ویب / JS",
    "DB / PHP" to "ڈیٹا بیس / PHP",
    "Python / pip" to "پائتھون / pip",
    "GitHub / URL" to "GitHub / لنک",
    "Web Modules & Libraries" to "ویب ماڈیولز اور لائبریریز",
    "DLS Host Initial Setup" to "DLS Host ابتدائی سیٹ اپ",
    "Recommended Presets" to "تجویز کردہ پیکجز",
    "Full Default" to "مکمل ڈیفالٹ",
    "Lite Web Pack" to "ہلکا ویب پیک",
    "Skip & download later" to "چھوڑیں اور بعد میں ڈاؤن لوڈ کریں",
    "Continue to Dashboard" to "ڈیش بورڈ پر جائیں",
    "index.php then index.html" to "index.php پھر index.html",
    "index.html then index.php" to "index.html پھر index.php",
    "cPanel & Hosting Tools" to "cPanel اور ہوسٹنگ ٹولز",
    "Web cPanel" to "ویب cPanel",
    "Deploy to cPanel Host" to "cPanel ہوسٹ پر انسٹال کریں",
    "Auto Live Reload" to "خودکار لائیو ری لوڈ (Live Reload)",
    "Built-in Web cPanel (/cpanel)" to "بلٹ ان ویب cPanel (/cpanel)",
    "cPanel Control Panel, Inspector & Deploy" to "cPanel کنٹرول پینل، انسپکٹر اور ڈپلائے",
    "Live cPanel (/cpanel) & Host Deploy" to "لائیو cPanel (/cpanel) اور ہوسٹ ڈپلائے",
    "SQL Backup" to "SQL بیک اپ",
    "ZIP Project" to "پروجیکٹ ZIP",
    "Pro Server & Security Tools" to "پرو سرور اور سیکیورٹی ٹولز",
    "Pro Tools (.htaccess, Proxy, Benchmark & SEO)" to "پرو ٹولز (.htaccess، Proxy، بینچ مارک اور SEO)",
    ".htaccess & Auth" to ".htaccess اور سائٹ لاک",
    "Reverse Proxy" to "ریورس پراکسی (Proxy)",
    "Benchmark" to "اسپیڈ ٹیسٹ",
    "Security & SEO" to "سیکیورٹی اور SEO",
    "Advanced Hosting Suite" to "ایڈوانسڈ ہوسٹنگ سوٹ",
    "SMTP, Firewall, Gzip, WebSocket & GitHub" to "SMTP، فائر وال، Gzip، WebSocket اور GitHub",
    "Firewall & Gzip" to "فائر وال اور Gzip",
    "Uptime" to "اپ ٹائم",
    "GitHub & DB" to "GitHub اور DB ایکسپورٹ"
)

@Composable
fun tr(fa: String, en: String): String = trLang(LocalAppLanguage.current, fa, en)

@Composable
fun tr4(fa: String, ar: String, ur: String, en: String): String = when (LocalAppLanguage.current) {
    AppLanguage.FA -> fa
    AppLanguage.AR -> ar
    AppLanguage.UR -> ur
    AppLanguage.EN -> en
}

fun trLang(language: AppLanguage, fa: String, en: String): String = when (language) {
    AppLanguage.FA -> fa
    AppLanguage.EN -> en
    AppLanguage.AR -> AR_MAP[en] ?: fa
    AppLanguage.UR -> UR_MAP[en] ?: fa
}

@Composable
fun isPersian(): Boolean = LocalAppLanguage.current.isRtl

@Composable
fun isRtl(): Boolean = LocalAppLanguage.current.isRtl

@Composable
fun localizedDigits(input: String): String {
    val lang = LocalAppLanguage.current
    if (lang == AppLanguage.EN) return input
    val digits = if (lang == AppLanguage.AR) {
        charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
    } else {
        charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    }
    val sb = StringBuilder(input.length)
    for (c in input) {
        if (c in '0'..'9') sb.append(digits[c - '0']) else sb.append(c)
    }
    return sb.toString()
}

@Composable
fun IndexPriority.localizedLabel(): String = when (this) {
    IndexPriority.INDEX_PHP_FIRST -> tr("index.php سپس index.html", "index.php then index.html")
    IndexPriority.INDEX_HTML_FIRST -> tr("index.html سپس index.php", "index.html then index.php")
}

@Composable
fun ModuleCategory.localizedLabel(): String = when (this) {
    ModuleCategory.ALL -> tr("همه", "All")
    ModuleCategory.INSTALLED -> tr("نصب‌شده", "Installed")
    ModuleCategory.WEB_JS -> tr("وب / JS", "Web / JS")
    ModuleCategory.DB_PHP -> tr("دیتابیس / PHP", "DB / PHP")
    ModuleCategory.PYTHON -> tr("پایتون / pip", "Python / pip")
    ModuleCategory.GITHUB -> tr("گیت‌هاب / لینک", "GitHub / URL")
}
