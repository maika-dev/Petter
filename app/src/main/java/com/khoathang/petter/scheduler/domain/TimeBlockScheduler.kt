package com.khoathang.petter.scheduler.domain

import com.khoathang.petter.scheduler.model.ScheduleResult
import com.khoathang.petter.scheduler.model.TaskItem
import com.khoathang.petter.scheduler.model.TimeBlock
import java.time.LocalTime

/**
 * Thuật toán xếp lịch theo phương pháp Time Blocking.
 *
 * Quy tắc:
 * - Khung giờ làm việc mặc định: 08:00 đến 22:00.
 * - Các việc dời sang ngày mai (`isForTomorrow = true`) tách riêng vào `postponedTasks`.
 * - Các việc có ghim giờ (`pinnedStartTime != null`) được ưu tiên đặt đúng giờ trước.
 * - Các việc tự động xếp theo ưu tiên 1 (cao nhất) -> 5 (thấp nhất), né giờ ghim và nghỉ trưa 12:00-12:15.
 * - Tự động chèn nghỉ 5 phút giữa các công việc.
 */
class TimeBlockScheduler(
    private val dayStart: LocalTime = LocalTime.of(8, 0),
    private val dayEnd: LocalTime = LocalTime.of(22, 0),
    private val breakBetweenTasksMinutes: Int = 5,
    private val lunchStart: LocalTime = LocalTime.of(12, 0),
    private val lunchBreakMinutes: Int = 15
) {

    private data class BusyInterval(val start: Int, val end: Int)

    fun schedule(tasks: List<TaskItem>): ScheduleResult {
        val activeTasks = tasks.filter { !it.isCompleted && it.durationMinutes > 0 }
        val postponedTasks = activeTasks.filter { it.isForTomorrow }
        val todayTasks = activeTasks.filter { !it.isForTomorrow }

        if (todayTasks.isEmpty()) {
            return ScheduleResult(
                blocks = emptyList(),
                unscheduledTasks = emptyList(),
                postponedTasks = postponedTasks
            )
        }

        val dayStartMinute = dayStart.toMinuteOfDay()
        val dayEndMinute = dayEnd.toMinuteOfDay()
        val lunchStartMinute = lunchStart.toMinuteOfDay()
        val lunchEndMinute = lunchStartMinute + lunchBreakMinutes

        // Danh sách các khoảng bận không được phép xếp việc tự động đè lên
        val busyIntervals = mutableListOf(
            BusyInterval(start = lunchStartMinute, end = lunchEndMinute)
        )

        val blocks = mutableListOf<TimeBlock>()
        val unscheduled = mutableListOf<TaskItem>()

        // 1. Đặt các việc được ghim giờ cố định trước
        val pinnedTasks = todayTasks
            .filter { it.pinnedStartTime != null }
            .sortedWith(compareBy({ it.pinnedStartTime }, { it.priority }))

        for (task in pinnedTasks) {
            val start = task.pinnedStartTime!!.toMinuteOfDay()
            val end = start + task.durationMinutes

            val fitsDay = start >= dayStartMinute && end <= dayEndMinute
            val overlapsExisting = busyIntervals.any { busy -> start < busy.end && end > busy.start }

            if (fitsDay && !overlapsExisting) {
                blocks.add(
                    TimeBlock(
                        task = task,
                        startTime = minuteToLocalTime(start),
                        endTime = minuteToLocalTime(end)
                    )
                )
                // Chừa 5 phút nghỉ trước và sau việc đã ghim để việc tự động không dính sát
                busyIntervals.add(
                    BusyInterval(
                        start = maxOf(dayStartMinute, start - breakBetweenTasksMinutes),
                        end = end + breakBetweenTasksMinutes
                    )
                )
            } else {
                unscheduled.add(task)
            }
        }

        busyIntervals.sortBy { it.start }

        // 2. Xếp các việc tự động (không ghim) theo mức ưu tiên 1 -> 5
        val flexibleTasks = todayTasks
            .filter { it.pinnedStartTime == null }
            .sortedBy { it.priority }

        var currentMinute = dayStartMinute

        for (task in flexibleTasks) {
            var candidateStart = currentMinute

            // Đẩy qua mọi khoảng bận (giờ trưa hoặc việc ghim) nếu bị chồng lấn
            for (busy in busyIntervals) {
                val candidateEnd = candidateStart + task.durationMinutes
                if (candidateStart < busy.end && candidateEnd > busy.start) {
                    candidateStart = maxOf(candidateStart, busy.end)
                }
            }

            val candidateEnd = candidateStart + task.durationMinutes
            if (candidateEnd <= dayEndMinute) {
                blocks.add(
                    TimeBlock(
                        task = task,
                        startTime = minuteToLocalTime(candidateStart),
                        endTime = minuteToLocalTime(candidateEnd)
                    )
                )
                currentMinute = candidateEnd + breakBetweenTasksMinutes
            } else {
                unscheduled.add(task)
            }
        }

        return ScheduleResult(
            blocks = blocks.sortedBy { it.startTime },
            unscheduledTasks = unscheduled,
            postponedTasks = postponedTasks
        )
    }

    private fun LocalTime.toMinuteOfDay(): Int = hour * 60 + minute

    private fun minuteToLocalTime(totalMinutes: Int): LocalTime {
        return LocalTime.of(totalMinutes / 60, totalMinutes % 60)
    }
}
