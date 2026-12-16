package com.khoathang.petter.scheduler

import com.khoathang.petter.scheduler.data.InMemoryTaskRepository
import com.khoathang.petter.scheduler.domain.TimeBlockScheduler
import com.khoathang.petter.scheduler.ui.SchedulerViewModel
import com.khoathang.petter.shared.CheckInType
import com.khoathang.petter.shared.DailyCheckIn
import com.khoathang.petter.shared.InMemoryEventBus
import com.khoathang.petter.shared.TaskCompleted
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulerViewModelTest {

    @Test
    fun `them va xoa viec cap nhat dung scheduleResult`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val repository = InMemoryTaskRepository()
            val eventBus = InMemoryEventBus()
            val viewModel = SchedulerViewModel(
                repository = repository,
                scheduler = TimeBlockScheduler(),
                eventBus = eventBus,
                externalScope = scope
            )

            viewModel.addTask("Học Kotlin", 45, priority = 1)
            assertEquals(1, viewModel.uiState.value.scheduleResult.blocks.size)
            assertEquals("Học Kotlin", viewModel.uiState.value.scheduleResult.blocks[0].task.title)

            val taskId = viewModel.uiState.value.scheduleResult.blocks[0].task.id
            viewModel.deleteTask(taskId)
            assertTrue(viewModel.uiState.value.scheduleResult.blocks.isEmpty())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `tick hoan thanh phat dung su kien TaskCompleted len AppEventBus`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val repository = InMemoryTaskRepository()
            val eventBus = InMemoryEventBus()
            val viewModel = SchedulerViewModel(
                repository = repository,
                scheduler = TimeBlockScheduler(),
                eventBus = eventBus,
                externalScope = scope
            )

            val receivedEvents = mutableListOf<TaskCompleted>()
            val listenerJob = scope.launch {
                eventBus.taskCompletedEvents.collect { receivedEvents.add(it) }
            }

            viewModel.addTask("Làm bài tập", 30, priority = 2)
            val task = repository.tasks.first().first()

            viewModel.completeTask(task)

            assertEquals(1, receivedEvents.size)
            assertEquals(task.id, receivedEvents[0].taskId)
            assertEquals(2, receivedEvents[0].priority)
            assertEquals(30, receivedEvents[0].durationMinutes)
            assertEquals(1, viewModel.uiState.value.completedCount)
            assertTrue(viewModel.uiState.value.scheduleResult.blocks.isEmpty())

            listenerJob.cancel()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `sua va doi viec sang ngay mai cap nhat dung trang thai`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val repository = InMemoryTaskRepository()
            val viewModel = SchedulerViewModel(
                repository = repository,
                scheduler = TimeBlockScheduler(),
                eventBus = InMemoryEventBus(),
                externalScope = scope
            )

            viewModel.addTask("Làm lab", 30, priority = 3)
            val original = repository.tasks.first().first()

            viewModel.updateTask(
                original.copy(
                    title = "Làm lab (đã sửa)",
                    durationMinutes = 60,
                    isForTomorrow = true
                )
            )

            val result = viewModel.uiState.value.scheduleResult
            assertTrue(result.blocks.isEmpty())
            assertEquals(1, result.postponedTasks.size)
            assertEquals("Làm lab (đã sửa)", result.postponedTasks[0].title)
            assertEquals(60, result.postponedTasks[0].durationMinutes)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `gui daily check-in phat dung su kien DailyCheckIn len AppEventBus`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val eventBus = InMemoryEventBus()
            val viewModel = SchedulerViewModel(
                repository = InMemoryTaskRepository(),
                scheduler = TimeBlockScheduler(),
                eventBus = eventBus,
                externalScope = scope
            )

            val received = mutableListOf<DailyCheckIn>()
            val job = scope.launch {
                eventBus.dailyCheckInEvents.collect { received.add(it) }
            }

            viewModel.submitDailyCheckIn(CheckInType.MORNING, "  Rất sẵn sàng!  ")

            assertEquals(1, received.size)
            assertEquals(CheckInType.MORNING, received[0].type)
            assertEquals("Rất sẵn sàng!", received[0].moodText)

            job.cancel()
        } finally {
            scope.cancel()
        }
    }
}
