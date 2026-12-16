package com.khoathang.petter

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.khoathang.petter.scheduler.data.PetterDatabase
import com.khoathang.petter.scheduler.data.RoomTaskRepository
import com.khoathang.petter.scheduler.data.TaskRepository
import com.khoathang.petter.scheduler.domain.TimeBlockScheduler
import com.khoathang.petter.scheduler.notification.DailyReminderScheduler
import com.khoathang.petter.scheduler.ui.SchedulerScreen
import com.khoathang.petter.scheduler.ui.SchedulerViewModel
import com.khoathang.petter.scheduler.ui.SchedulerViewModelFactory
import com.khoathang.petter.shared.InMemoryEventBus
import com.khoathang.petter.ui.theme.PetterTheme

/**
 * Giữ các dependency dùng chung để không bị tạo lại khi xoay màn hình.
 * Ở Bước 3, TaskRepository được nối với Room (SQLite) thông qua applicationContext.
 */
private object AppContainer {
    val eventBus = InMemoryEventBus()
    val scheduler = TimeBlockScheduler()

    @Volatile
    private var repository: TaskRepository? = null

    fun getTaskRepository(context: Context): TaskRepository {
        return repository ?: synchronized(this) {
            val db = PetterDatabase.getInstance(context)
            RoomTaskRepository(db.taskDao()).also { repository = it }
        }
    }
}

class MainActivity : ComponentActivity() {

    private val schedulerViewModel: SchedulerViewModel by viewModels {
        SchedulerViewModelFactory(
            repository = AppContainer.getTaskRepository(applicationContext),
            scheduler = AppContainer.scheduler,
            eventBus = AppContainer.eventBus
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DailyReminderScheduler.scheduleDailyReminders(applicationContext)
        enableEdgeToEdge()
        setContent {
            PetterTheme {
                SchedulerScreen(
                    viewModel = schedulerViewModel,
                    eventBus = AppContainer.eventBus
                )
            }
        }
    }
}
