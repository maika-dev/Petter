package com.khoathang.petter.shared

import kotlinx.coroutines.flow.Flow

/**
 * Loại check-in hằng ngày (buổi sáng hoặc buổi tối).
 * Tương đương `enum class` trong C++.
 */
enum class CheckInType {
    MORNING,
    EVENING
}

/**
 * Sự kiện phát ra khi người dùng hoàn thành một công việc trong `scheduler`.
 * `pet` sẽ lắng nghe sự kiện này để cộng điểm và đồ ăn cho thú cưng.
 *
 * `data class` giống `struct` trong C++, nhưng Kotlin tự sinh sẵn
 * `equals`, `hashCode`, `toString` và `copy`.
 */
data class TaskCompleted(
    val taskId: Long,
    val priority: Int,
    val durationMinutes: Int
)

/**
 * Sự kiện phát ra khi người dùng check-in đầu ngày hoặc cuối ngày.
 * `String?` nghĩa là chuỗi có thể `null` (giống con trỏ có thể `nullptr` trong C++,
 * nhưng trình biên dịch Kotlin bắt buộc phải kiểm tra null trước khi dùng).
 */
data class DailyCheckIn(
    val type: CheckInType,
    val moodText: String? = null
)

/**
 * Hợp đồng giao tiếp giữa package `scheduler` (Khoa) và `pet` (Thắng).
 * Hai package KHÔNG gọi trực tiếp code của nhau mà chỉ giao tiếp qua interface này.
 * (Giống pure virtual class trong C++).
 *
 * CHÚ Ý: Không tự ý thay đổi file này nếu chưa có sự đồng ý của cả hai bạn.
 */
interface AppEventBus {
    // Luồng sự kiện hoàn thành công việc (chỉ đọc từ bên ngoài)
    val taskCompletedEvents: Flow<TaskCompleted>

    // Luồng sự kiện check-in sáng/tối (chỉ đọc từ bên ngoài)
    val dailyCheckInEvents: Flow<DailyCheckIn>

    // `suspend` đánh dấu hàm bất đồng bộ (có thể tạm dừng chờ mà không đơ giao diện)
    suspend fun emitTaskCompleted(event: TaskCompleted)

    suspend fun emitDailyCheckIn(event: DailyCheckIn)
}
