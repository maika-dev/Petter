package com.khoathang.petter.scheduler.model

import java.time.LocalTime

/**
 * Đại diện cho một công việc do người dùng nhập vào.
 *
 * @property id Mã định danh duy nhất của công việc.
 * @property title Tên công việc.
 * @property durationMinutes Thời lượng dự kiến (tính bằng phút).
 * @property priority Mức độ ưu tiên từ 1 đến 5 (1 là cao nhất, 5 là thấp nhất).
 * @property isCompleted Đã hoàn thành hay chưa.
 * @property pinnedStartTime Giờ bắt đầu cố định nếu người dùng ghim (null = xếp tự động).
 * @property isForTomorrow True nếu người dùng đã dời việc này sang ngày mai.
 */
data class TaskItem(
    val id: Long,
    val title: String,
    val durationMinutes: Int,
    val priority: Int,
    val isCompleted: Boolean = false,
    val pinnedStartTime: LocalTime? = null,
    val isForTomorrow: Boolean = false
)

/**
 * Một khối thời gian (time block) đã được xếp lịch cụ thể trong ngày.
 */
data class TimeBlock(
    val task: TaskItem,
    val startTime: LocalTime,
    val endTime: LocalTime
)

/**
 * Kết quả trả về sau khi chạy thuật toán xếp lịch.
 *
 * @property blocks Danh sách các khung giờ đã xếp thành công (sắp theo giờ tăng dần).
 * @property unscheduledTasks Các việc chưa xếp được do vượt quá khung giờ hoặc trùng giờ ghim.
 * @property postponedTasks Các việc đã được người dùng dời sang ngày mai.
 * @property shouldShowSleepReminder True nếu có việc bị tràn giờ -> UI sẽ hiện lời khuyên ngủ sớm.
 */
data class ScheduleResult(
    val blocks: List<TimeBlock>,
    val unscheduledTasks: List<TaskItem>,
    val postponedTasks: List<TaskItem> = emptyList(),
    val shouldShowSleepReminder: Boolean = unscheduledTasks.isNotEmpty()
)
