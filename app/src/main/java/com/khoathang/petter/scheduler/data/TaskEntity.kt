package com.khoathang.petter.scheduler.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.khoathang.petter.scheduler.model.TaskItem
import java.time.LocalTime

/**
 * Bảng `tasks` trong SQLite do Room quản lý.
 * Lưu `pinnedStartMinute` dạng Int (số phút từ 00:00) để không cần viết TypeConverter phức tạp.
 */
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val durationMinutes: Int,
    val priority: Int,
    val isCompleted: Boolean = false,
    val pinnedStartMinute: Int? = null,
    val isForTomorrow: Boolean = false
) {
    fun toDomain(): TaskItem {
        val pinnedTime = pinnedStartMinute?.let { totalMinutes ->
            LocalTime.of(totalMinutes / 60, totalMinutes % 60)
        }
        return TaskItem(
            id = id,
            title = title,
            durationMinutes = durationMinutes,
            priority = priority,
            isCompleted = isCompleted,
            pinnedStartTime = pinnedTime,
            isForTomorrow = isForTomorrow
        )
    }

    companion object {
        fun fromDomain(task: TaskItem): TaskEntity {
            val minuteOfDay = task.pinnedStartTime?.let { it.hour * 60 + it.minute }
            return TaskEntity(
                id = task.id,
                title = task.title,
                durationMinutes = task.durationMinutes,
                priority = task.priority,
                isCompleted = task.isCompleted,
                pinnedStartMinute = minuteOfDay,
                isForTomorrow = task.isForTomorrow
            )
        }
    }
}
