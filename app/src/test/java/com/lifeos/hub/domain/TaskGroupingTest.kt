package com.lifeos.hub.domain

import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.TaskEntity
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Test

class TaskGroupingTest {

    private val zone = ZoneId.of("Europe/Lisbon")
    private val today = LocalDate.of(2026, 12, 10)

    private fun task(
        id: Long,
        title: String,
        due: LocalDate? = null,
        done: Boolean = false,
        createdAt: Long = id,
    ): TaskEntity {
        val dueAt = due?.let { Dates.at(it, LocalTime.of(9, 0), zone).toEpochMilli() }
        return TaskEntity(
            id = id,
            title = title,
            dueAt = dueAt,
            allDay = true,
            isDone = done,
            completedAt = if (done) createdAt + 1000 else null,
            createdAt = createdAt,
        )
    }

    @Test
    fun sectionsOrderOverdueThenDatedThenUndatedThenCompleted() {
        val tasks = listOf(
            task(1, "Tomorrow", today.plusDays(1)),
            task(2, "No date", null),
            task(3, "Overdue", today.minusDays(1)),
            task(4, "Done", today, done = true),
            task(5, "Today", today),
        )

        val sections = TaskGrouping.sections(tasks, today, zone, showCompleted = true)

        assertThat(sections.map { it.title })
            .containsExactly("Overdue · 9 Dec", "Today", "Tomorrow", "No date", "Completed")
            .inOrder()
        assertThat(sections.first().kind).isEqualTo(SectionKind.OVERDUE)
        assertThat(sections.first().tasks.single().title).isEqualTo("Overdue")
    }

    @Test
    fun tasksWithoutDatesKeepCreationOrder() {
        val tasks = listOf(
            task(7, "Later", null, createdAt = 700),
            task(3, "Earlier", null, createdAt = 300),
        )
        val undated = TaskGrouping.sections(tasks, today, zone, showCompleted = false)
            .single { it.kind == SectionKind.NO_DATE }
        assertThat(undated.tasks.map { it.title }).containsExactly("Earlier", "Later").inOrder()
    }

    @Test
    fun completedAreHiddenWhenDisabled() {
        val tasks = listOf(task(1, "Done", today, done = true))
        val sections = TaskGrouping.sections(tasks, today, zone, showCompleted = false)
        assertThat(sections).isEmpty()
    }

    @Test
    fun todayAndOverdueFiltersAreIndependent() {
        val tasks = listOf(
            task(1, "Today", today),
            task(2, "Overdue", today.minusDays(2)),
            task(3, "Future", today.plusDays(3)),
            task(4, "Undated", null),
        )
        assertThat(TaskGrouping.todayTasks(tasks, today, zone).map { it.title })
            .containsExactly("Today")
        assertThat(TaskGrouping.overdue(tasks, today, zone).map { it.title })
            .containsExactly("Overdue")
    }

    @Test
    fun filterKeepsCompletedTasksAndRespectsThePreset() {
        val tasks = listOf(
            task(1, "Today", today),
            task(2, "Undated", null),
            task(3, "Done", null, done = true),
        )
        val todayOnly = TaskGrouping.filter(tasks, DayFilter.TODAY, today, zone)
        assertThat(todayOnly.map { it.title }).containsExactly("Today", "Done")

        val noDate = TaskGrouping.filter(tasks, DayFilter.NO_DATE, today, zone)
        assertThat(noDate.map { it.title }).containsExactly("Undated", "Done")
    }

    @Test
    fun dueLabelsUseTimesForTimedTasks() {
        val timed = TaskEntity(
            id = 1,
            title = "Gym",
            dueAt = Dates.at(today, LocalTime.of(16, 30), zone).toEpochMilli(),
            allDay = false,
        )
        val label = TaskGrouping.dueLabel(timed, Dates.at(today, LocalTime.of(8, 0), zone), zone)
        assertThat(label).isEqualTo("16:30")
    }
}
