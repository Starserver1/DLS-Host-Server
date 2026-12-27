# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# محدودسازی خروجی سازنده: فقط نام برنامه، آیکون و applicationId قابل تغییر در build.gradle.kts
# هستند؛ کلاس‌ها و متدها فشرده و تغییرنام داده می‌شوند و رشته‌های داخل کد، در صورت استفاده از
# کتابخانه رمزگذاری رشته (مثل DexGuard/عبور از R8 ساده) قابل مخفی‌سازی بیشتر هستند.
# این کار بازخوانی سریع کد را سخت‌تر می‌کند، اما decompile را به‌طور کامل غیرممکن نمی‌کند؛
# APK هر برنامه اندرویدی از نظر فنی باز‌شدنی است.
-repackageclasses 'o'
-allowaccessmodification
-overloadaggressively
