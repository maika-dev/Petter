package com.khoathang.petter.scheduler.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.khoathang.petter.scheduler.data.TaskRepository
import com.khoathang.petter.scheduler.domain.TimeBlockScheduler
import com.khoathang.petter.scheduler.model.ScheduleResult
import com.khoathang.petter.scheduler.model.TaskItem
import com.khoathang.petter.shared.AppEventBus
import com.khoathang.petter.shared.CheckInType
import com.khoathang.petter.shared.DailyCheckIn
import com.khoathang.petter.shared.TaskCompleted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Toàn bộ trạng thái cần thiết để vẽ màn hình Scheduler.
 */
data class SchedulerUiState(
    val scheduleResult: ScheduleResult = ScheduleResult(emptyList(), emptyList()),
    val completedCount: Int = 0
)

/**
 * ViewModel quản lý logic màn hình Scheduler.
 * Truyền dependency thủ công qua constructor (không dùng Hilt/Dagger).
 */
class SchedulerViewModel(
    private val repository: TaskRepository,
    private val scheduler: TimeBlockScheduler,
    private val eventBus: AppEventBus,
    externalScope: CoroutineScope? = null
) : ViewModel() {

    private val scope: CoroutineScope = externalScope ?: viewModelScope

    private val _uiState = MutableStateFlow(SchedulerUiState())
    val uiState: StateFlow<SchedulerUiState> = _uiState.asStateFlow()

    init {
        scope.launch {
            repository.tasks.collect { taskList ->
                val result = scheduler.schedule(taskList)
                val doneCount = taskList.count { it.isCompleted }
                _uiState.value = SchedulerUiState(
                    scheduleResult = result,
                    completedCount = doneCount
                )
            }
        }
    }

    fun addTask(title: String, durationMinutes: Int, priority: Int) {
        if (title.isBlank() || durationMinutes <= 0) return
        scope.launch {
            repository.addTask(
                title = title,
                durationMinutes = durationMinutes,
                priority = priority
            )
        }
    }

    fun updateTask(updatedTask: TaskItem) {
        if (updatedTask.title.isBlank() || updatedTask.durationMinutes <= 0) return
        scope.launch {
            repository.updateTask(updatedTask)
        }
    }

    fun moveTaskToToday(task: TaskItem) {
        scope.launch {
            repository.updateTask(task.copy(isForTomorrow = false))
        }
    }

    fun completeTask(task: TaskItem) {
        scope.launch {
            repository.markCompleted(task.id)
            eventBus.emitTaskCompleted(
                TaskCompleted(
                    taskId = task.id,
                    priority = task.priority,
                    durationMinutes = task.durationMinutes
                )
            )
        }
    }

    fun deleteTask(taskId: Long) {
        scope.launch {
            repository.deleteTask(taskId)
        }
    }

    fun submitDailyCheckIn(type: CheckInType, moodText: String?) {
        val cleanedMood = moodText?.trim()?.takeIf { it.isNotEmpty() }
        scope.launch {
            eventBus.emitDailyCheckIn(
                DailyCheckIn(
                    type = type,
                    moodText = cleanedMood
                )
            )
        }
    }
}

/**
 * Factory thủ công để Android biết cách tạo `SchedulerViewModel` có tham số constructor.
 */
class SchedulerViewModelFactory(
    private val repository: TaskRepository,
    private val scheduler: TimeBlockScheduler,
    private val eventBus: AppEventBus
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SchedulerViewModel::class.java)) {
            return SchedulerViewModel(repository, scheduler, eventBus) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
