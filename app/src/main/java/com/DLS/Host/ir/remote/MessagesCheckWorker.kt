package com.DLS.Host.ir.remote

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.NetworkType
import androidx.work.Constraints
import java.util.concurrent.TimeUnit

/**
 * بررسی دوره‌ای پیام مدیر وقتی برنامه بسته است. اندروید حداقل فاصله کار پس‌زمینه را
 * ۱۵ دقیقه اجازه می‌دهد؛ یعنی این اعلان آنی نیست، نهایتاً تا ۱۵ دقیقه دیرتر می‌رسد.
 * برای اعلان آنی واقعی هنگام بسته‌بودن برنامه، باید سمت سرور از Firebase Cloud Messaging
 * استفاده شود (تغییر در PHP هم لازم دارد)؛ فعلاً این نسخه ساده‌تر پیاده شده.
 */
class MessagesCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        runCatching { RemoteControl.checkMessagesOnce(applicationContext) }
        return Result.success()
    }

    companion object {
        private const val NAME = "admin_messages_check"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<MessagesCheckWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
