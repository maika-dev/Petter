package com.khoathang.petter.shared

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Bộ công cụ "fake" giúp Khoa và Thắng chạy thử phần của mình độc lập
 * khi phần của bạn còn lại chưa làm xong.
 */
class FakeEventSource(
    private val eventBus: AppEventBus
) {
    /**
     * Dùng cho Thắng (package `pet`): giả lập `scheduler` vừa báo hoàn thành 1 việc.
     */
    suspend fun emitFakeTaskCompleted(
        taskId: Long = 1L,
        priority: Int = 2,
        durationMinutes: Int = 30
    ) {
        eventBus.emitTaskCompleted(
            TaskCompleted(
                taskId = taskId,
                priority = priority,
                durationMinutes = durationMinutes
            )
        )
    }

    /**
     * Dùng cho Thắng (package `pet`): giả lập người dùng vừa check-in buổi sáng hoặc tối.
     */
    suspend fun emitFakeDailyCheckIn(
        type: CheckInType = CheckInType.MORNING,
        moodText: String? = "Hôm nay tinh thần rất tốt!"
    ) {
        eventBus.emitDailyCheckIn(
            DailyCheckIn(
                type = type,
                moodText = moodText
            )
        )
    }

    /**
     * Dùng cho Khoa (package `scheduler`): giả lập `pet` đang lắng nghe sự kiện
     * và ghi lại danh sách sự kiện đã nhận được (phục vụ kiểm tra / unit test).
     */
    fun startFakePetListener(
        scope: CoroutineScope,
        onTaskReceived: (TaskCompleted) -> Unit = {},
        onCheckInReceived: (DailyCheckIn) -> Unit = {}
    ): Job {
        return scope.launch {
            // Chạy 2 coroutine con song song để lắng nghe cả 2 luồng sự kiện
            launch {
                eventBus.taskCompletedEvents.collect { event ->
                    onTaskReceived(event)
                }
            }
            launch {
                eventBus.dailyCheckInEvents.collect { event ->
                    onCheckInReceived(event)
                }
            }
        }
    }
}
