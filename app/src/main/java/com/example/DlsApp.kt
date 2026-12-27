package com.example

import android.app.Application

/** نقطه‌ی شروع برنامه: گزارشگر کرش را پیش از هر چیز دیگر فعال می‌کند. */
class DlsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }
}
