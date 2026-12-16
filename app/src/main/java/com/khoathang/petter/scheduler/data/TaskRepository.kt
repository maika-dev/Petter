package com.khoathang.petter.scheduler.data

import com.khoathang.petter.scheduler.model.TaskItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * Giao diện (hợp đồng) lưu trữ công việc cho `scheduler`.
 */
interface TaskRepository {
    val tasks: Flow<List<TaskItem>>

    suspend fun addTask(title: String, durationMinutes: Int, priority: Int)

    suspend fun updateTask(task: TaskItem)

    suspend fun markCompleted(taskId: Long)

    suspend fun deleteTask(taskId: Long)
}

/**
 * Bản lưu trữ thật bằng Room (SQLite) — dữ liệu được giữ lại khi tắt app.
 */
class RoomTaskRepository(
    private val taskDao: TaskDao
) : TaskRepository {

    override val tasks: Flow<List<TaskItem>> =
        taskDao.observeAllTasks().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun addTask(title: String, durationMinutes: Int, priority: Int) {
        val entity = TaskEntity(
            title = title.trim(),
            durationMinutes = durationMinutes,
            priority = priority.coerceIn(1, 5)
        )
        taskDao.insertTask(entity)
    }

    override suspend fun updateTask(task: TaskItem) {
        val normalized = task.copy(
            title = task.title.trim(),
            priority = task.priority.coerceIn(1, 5)
        )
        taskDao.updateTask(TaskEntity.fromDomain(normalized))
    }

    override suspend fun markCompleted(taskId: Long) {
        taskDao.markCompleted(taskId)
    }

    override suspend fun deleteTask(taskId: Long) {
        taskDao.deleteTask(taskId)
    }
}

/**
 * Bản lưu tạm trong RAM, giữ lại để chạy Unit Test nhanh trên JVM mà không cần Android/SQLite.
 */
class InMemoryTaskRepository : TaskRepository {

    private val nextId = AtomicLong(1L)
    private val _tasks = MutableStateFlow<List<TaskItem>>(emptyList())
    override val tasks: Flow<List<TaskItem>> = _tasks.asStateFlow()

    override suspend fun addTask(title: String, durationMinutes: Int, priority: Int) {
        val newTask = TaskItem(
            id = nextId.getAndIncrement(),
            title = title.trim(),
            durationMinutes = durationMinutes,
            priority = priority.coerceIn(1, 5),
            isCompleted = false
        )
        _tasks.update { currentList -> currentList + newTask }
    }

    override suspend fun updateTask(task: TaskItem) {
        val normalized = task.copy(
            title = task.title.trim(),
            priority = task.priority.coerceIn(1, 5)
        )
        _tasks.update { currentList ->
            currentList.map { existing ->
                if (existing.id == normalized.id) normalized else existing
            }
        }
    }

    override suspend fun markCompleted(taskId: Long) {
        _tasks.update { currentList ->
            currentList.map { task ->
                if (task.id == taskId) task.copy(isCompleted = true) else task
            }
        }
    }

    override suspend fun deleteTask(taskId: Long) {
        _tasks.update { currentList ->
            currentList.filterNot { it.id == taskId }
        }
    }
}
