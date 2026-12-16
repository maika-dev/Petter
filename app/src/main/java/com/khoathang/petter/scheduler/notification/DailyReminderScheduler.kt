package com.khoathang.petter.scheduler.notification

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.khoathang.petter.shared.CheckInType
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Đặt lịch thông báo lặp hằng ngày (07:30 sáng và 21:30 tối) bằng WorkManager.
 */
object DailyReminderScheduler {

    private const val MORNING_WORK_NAME = "petter_morning_reminder"
    private const val EVENING_WORK_NAME = "petter_evening_reminder"

    fun scheduleDailyReminders(context: Context) {
        val workManager = WorkManager.getInstance(context.applicationContext)

        schedulePeriodic(
            workManager = workManager,
            uniqueName = MORNING_WORK_NAME,
            targetTime = LocalTime.of(7, 30),
            type = CheckInType.MORNING
        )

        schedulePeriodic(
            workManager = workManager,
            uniqueName = EVENING_WORK_NAME,
            targetTime = LocalTime.of(21, 30),
            type = CheckInType.EVENING
        )
    }

    /**
     * Gửi thử 1 thông báo ngay lập tức để kiểm tra trên Emulator.
     */
    fun triggerTestNotificationNow(context: Context, type: CheckInType = CheckInType.MORNING) {
        val request = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInputData(workDataOf(DailyReminderWorker.KEY_CHECKIN_TYPE to type.name))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueue(request)
    }

    private fun schedulePeriodic(
        workManager: WorkManager,
        uniqueName: String,
        targetTime: LocalTime,
        type: CheckInType
    ) {
        val initialDelayMinutes = calculateInitialDelayMinutes(targetTime)
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMinutes, TimeUnit.MINUTES)
            .setInputData(workDataOf(DailyReminderWorker.KEY_CHECKIN_TYPE to type.name))
            .build()

        workManager.enqueueUniquePeriodicWork(
            uniqueName,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun calculateInitialDelayMinutes(targetTime: LocalTime): Long {
        val now = LocalDateTime.now()
        var nextRun = now.toLocalDate().atTime(targetTime)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMinutes().coerceAtLeast(1L)
    }
}
