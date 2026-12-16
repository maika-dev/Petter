package com.khoathang.petter.scheduler.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.khoathang.petter.shared.CheckInType

/**
 * Worker chạy nền của WorkManager để hiển thị thông báo nhắc nhở sáng / tối.
 */
class DailyReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val typeName = inputData.getString(KEY_CHECKIN_TYPE) ?: CheckInType.MORNING.name
        val type = runCatching { CheckInType.valueOf(typeName) }.getOrDefault(CheckInType.MORNING)

        NotificationHelper.showDailyReminder(applicationContext, type)
        return Result.success()
    }

    companion object {
        const val KEY_CHECKIN_TYPE = "checkin_type"
    }
}
