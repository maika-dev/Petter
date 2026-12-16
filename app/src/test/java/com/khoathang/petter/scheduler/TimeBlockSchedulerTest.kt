package com.khoathang.petter.scheduler

import com.khoathang.petter.scheduler.domain.TimeBlockScheduler
import com.khoathang.petter.scheduler.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class TimeBlockSchedulerTest {

    private val scheduler = TimeBlockScheduler()

    @Test
    fun `danh sach rong tra ve ket qua rong`() {
        val result = scheduler.schedule(emptyList())

        assertTrue(result.blocks.isEmpty())
        assertTrue(result.unscheduledTasks.isEmpty())
        assertFalse(result.shouldShowSleepReminder)
    }

    @Test
    fun `xep theo uu tien 1 truoc 5 va chen nghi 5 phut`() {
        val lowPriority = TaskItem(id = 1, title = "Dọn bàn", durationMinutes = 30, priority = 5)
        val highPriority = TaskItem(id = 2, title = "Ôn thi C++", durationMinutes = 60, priority = 1)

        val result = scheduler.schedule(listOf(lowPriority, highPriority))

        assertEquals(2, result.blocks.size)
        // Việc ưu tiên 1 phải lên đầu: 08:00 - 09:00
        assertEquals(highPriority, result.blocks[0].task)
        assertEquals(LocalTime.of(8, 0), result.blocks[0].startTime)
        assertEquals(LocalTime.of(9, 0), result.blocks[0].endTime)

        // Nghỉ 5 phút -> việc ưu tiên 5 bắt đầu 09:05 - 09:35
        assertEquals(lowPriority, result.blocks[1].task)
        assertEquals(LocalTime.of(9, 5), result.blocks[1].startTime)
        assertEquals(LocalTime.of(9, 35), result.blocks[1].endTime)
        assertFalse(result.shouldShowSleepReminder)
    }

    @Test
    fun `tu dong chen nghi trua 15 phut khong de gio trua`() {
        // Việc 1: 08:00 - 11:50 (230 phút), cộng 5 phút nghỉ -> 11:55
        val morningTask = TaskItem(id = 1, title = "Làm bài tập lớn", durationMinutes = 230, priority = 1)
        // Việc 2 dài 30 phút: nếu bắt đầu 11:55 sẽ đè 12:00-12:15 -> phải đẩy sang 12:15 - 12:45
        val afternoonTask = TaskItem(id = 2, title = "Đọc tài liệu", durationMinutes = 30, priority = 2)

        val result = scheduler.schedule(listOf(morningTask, afternoonTask))

        assertEquals(2, result.blocks.size)
        assertEquals(LocalTime.of(8, 0), result.blocks[0].startTime)
        assertEquals(LocalTime.of(11, 50), result.blocks[0].endTime)

        assertEquals(LocalTime.of(12, 15), result.blocks[1].startTime)
        assertEquals(LocalTime.of(12, 45), result.blocks[1].endTime)
    }

    @Test
    fun `viec tran qua 22h duoc dua vao unscheduled va bat nhac ngu som`() {
        // Việc 1 dài 550 phút: nếu bắt đầu 08:00 sẽ đè qua giờ nghỉ trưa 12:00,
        // nên được đẩy sang sau nghỉ trưa: 12:15 -> 21:25 (còn kịp trước 22:00).
        // Sau 5 phút nghỉ là 21:30 -> việc 2 dài 60 phút sẽ tràn qua 22:00.
        val longTask = TaskItem(id = 1, title = "Code dự án", durationMinutes = 550, priority = 1)
        val overflowTask = TaskItem(id = 2, title = "Xem thêm bài giảng", durationMinutes = 60, priority = 2)

        val result = scheduler.schedule(listOf(longTask, overflowTask))

        assertEquals(1, result.blocks.size)
        assertEquals(1, result.unscheduledTasks.size)
        assertEquals(overflowTask, result.unscheduledTasks[0])
        assertTrue(result.shouldShowSleepReminder)
    }

    @Test
    fun `bo qua viec da hoan thanh va viec co thoi luong khong hop le`() {
        val doneTask = TaskItem(id = 1, title = "Đã xong", durationMinutes = 30, priority = 1, isCompleted = true)
        val zeroTask = TaskItem(id = 2, title = "Lỗi thời lượng", durationMinutes = 0, priority = 1)
        val validTask = TaskItem(id = 3, title = "Việc hợp lệ", durationMinutes = 45, priority = 2)

        val result = scheduler.schedule(listOf(doneTask, zeroTask, validTask))

        assertEquals(1, result.blocks.size)
        assertEquals(validTask, result.blocks[0].task)
        assertEquals(LocalTime.of(8, 0), result.blocks[0].startTime)
        assertEquals(LocalTime.of(8, 45), result.blocks[0].endTime)
    }

    @Test
    fun `viec ghim gio duoc xep dung gio va viec tu dong ne gio ghim`() {
        val autoTask = TaskItem(id = 1, title = "Đọc sách", durationMinutes = 90, priority = 1)
        val pinnedTask = TaskItem(
            id = 2,
            title = "Họp nhóm",
            durationMinutes = 60,
            priority = 3,
            pinnedStartTime = LocalTime.of(9, 0)
        )

        val result = scheduler.schedule(listOf(autoTask, pinnedTask))

        assertEquals(2, result.blocks.size)
        // Việc ghim giờ 09:00 - 10:00 đứng trước
        assertEquals(pinnedTask, result.blocks[0].task)
        assertEquals(LocalTime.of(9, 0), result.blocks[0].startTime)
        assertEquals(LocalTime.of(10, 0), result.blocks[0].endTime)

        // Việc tự động 90 phút nếu đặt lúc 08:00 sẽ đè lên 09:00 -> bị đẩy sang 10:05 - 11:35
        assertEquals(autoTask, result.blocks[1].task)
        assertEquals(LocalTime.of(10, 5), result.blocks[1].startTime)
        assertEquals(LocalTime.of(11, 35), result.blocks[1].endTime)
    }

    @Test
    fun `viec doi sang ngay mai nam trong postponedTasks`() {
        val tomorrowTask = TaskItem(
            id = 1,
            title = "Chuẩn bị slide",
            durationMinutes = 45,
            priority = 1,
            isForTomorrow = true
        )

        val result = scheduler.schedule(listOf(tomorrowTask))

        assertTrue(result.blocks.isEmpty())
        assertTrue(result.unscheduledTasks.isEmpty())
        assertEquals(1, result.postponedTasks.size)
        assertEquals(tomorrowTask, result.postponedTasks[0])
    }
}
