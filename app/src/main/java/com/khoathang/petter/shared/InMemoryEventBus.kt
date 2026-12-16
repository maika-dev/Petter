package com.khoathang.petter.shared

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Cài đặt thật của [AppEventBus] chạy trong bộ nhớ (RAM) khi app đang mở.
 * Dùng `MutableSharedFlow` để phát sự kiện theo kiểu Publish-Subscribe:
 * một bên phát (`emit`), bên kia lắng nghe (`collect`).
 */
class InMemoryEventBus : AppEventBus {

    // extraBufferCapacity = 16 giúp giữ tạm tối đa 16 sự kiện nếu bên nhận xử lý chậm,
    // replay = 0 để không phát lại sự kiện cũ khi người dùng xoay màn hình.
    private val _taskCompletedEvents = MutableSharedFlow<TaskCompleted>(
        replay = 0,
        extraBufferCapacity = 16
    )
    override val taskCompletedEvents: Flow<TaskCompleted> = _taskCompletedEvents.asSharedFlow()

    private val _dailyCheckInEvents = MutableSharedFlow<DailyCheckIn>(
        replay = 0,
        extraBufferCapacity = 16
    )
    override val dailyCheckInEvents: Flow<DailyCheckIn> = _dailyCheckInEvents.asSharedFlow()

    override suspend fun emitTaskCompleted(event: TaskCompleted) {
        _taskCompletedEvents.emit(event)
    }

    override suspend fun emitDailyCheckIn(event: DailyCheckIn) {
        _dailyCheckInEvents.emit(event)
    }
}
