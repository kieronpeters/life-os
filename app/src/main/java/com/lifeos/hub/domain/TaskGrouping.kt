package com.lifeos.hub.domain

import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.TaskEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A group of tasks sharing a heading in the My Day list. */
data class TaskSection(
    val kind: SectionKind,
    val date: LocalDate?,
    val title: String,
    val tasks: List<TaskEntity>,
)

enum class SectionKind { OVERDUE, DATED, NO_DATE, COMPLETED }

/** Filters offered above the My Day list. */
enum class DayFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    UPCOMING("Upcoming"),
    NO_DATE("No date"),
}

/**
 * Ordering rules for My Day, ported from the Todo Planner project:
 *
 * 1. Active dated tasks first, earliest date first, grouped by date.
 * 2. Undated active tasks next, in creation order.
 * 3. Completed tasks last (when shown), most recently completed first.
 * 4. Within a date, creation order is kept so lists are stable between edits.
 */
object TaskGrouping {

    fun sections(
        tasks: List<TaskEntity>,
        today: LocalDate,
        zone: ZoneId,
        showCompleted: Boolean = true,
    ): List<TaskSection> {
        val active = tasks.filterNot { it.isDone }
        val completed = tasks.filter { it.isDone }

        val dated = active.filter { it.dueAt != null }
            .sortedWith(
                compareBy<TaskEntity> { it.dueAt }
                    .thenBy { it.createdAt }
                    .thenBy { it.id },
            )
            .groupBy { Dates.localDate(Instant.ofEpochMilli(it.dueAt!!), zone) }

        val sections = ArrayList<TaskSection>(dated.size + 2)
        dated.forEach { (date, group) ->
            val kind = if (date.isBefore(today)) SectionKind.OVERDUE else SectionKind.DATED
            sections += TaskSection(
                kind = kind,
                date = date,
                title = when {
                    date.isBefore(today) -> "Overdue · ${Dates.dayMonth(date)}"
                    date == today -> "Today"
                    date == today.plusDays(1) -> "Tomorrow"
                    else -> "${Dates.weekdayShort(date)} ${Dates.dayMonth(date)}"
                },
                tasks = group,
            )
        }

        val undated = active.filter { it.dueAt == null }
            .sortedWith(compareBy<TaskEntity> { it.createdAt }.thenBy { it.id })
        if (undated.isNotEmpty()) {
            sections += TaskSection(
                kind = SectionKind.NO_DATE,
                date = null,
                title = "No date",
                tasks = undated,
            )
        }

        if (showCompleted && completed.isNotEmpty()) {
            val ordered = completed.sortedWith(
                compareByDescending<TaskEntity> { it.completedAt ?: Long.MIN_VALUE }
                    .thenByDescending { it.id },
            )
            sections += TaskSection(
                kind = SectionKind.COMPLETED,
                date = null,
                title = "Completed",
                tasks = ordered,
            )
        }
        return sections
    }

    /** Applies the list filter before grouping. Completed tasks are always kept. */
    fun filter(
        tasks: List<TaskEntity>,
        filter: DayFilter,
        today: LocalDate,
        zone: ZoneId,
    ): List<TaskEntity> {
        if (filter == DayFilter.ALL) return tasks
        return tasks.filter { task ->
            if (task.isDone) return@filter true
            val due = task.dueAt
            when (filter) {
                DayFilter.ALL -> true
                DayFilter.TODAY -> due != null &&
                    Dates.localDate(Instant.ofEpochMilli(due), zone) == today

                DayFilter.UPCOMING -> due != null &&
                    Dates.localDate(Instant.ofEpochMilli(due), zone).isAfter(today)

                DayFilter.NO_DATE -> due == null
            }
        }
    }

    fun todayTasks(tasks: List<TaskEntity>, today: LocalDate, zone: ZoneId): List<TaskEntity> {        val start = Dates.startOfDayMillis(today, zone)
        val end = Dates.startOfDayMillis(today.plusDays(1), zone)
        return tasks.filter { task ->
            val due = task.dueAt ?: return@filter false
            due in start until end && !task.isDone
        }.sortedWith(compareBy<TaskEntity> { it.dueAt })
    }

    fun overdue(tasks: List<TaskEntity>, today: LocalDate, zone: ZoneId): List<TaskEntity> {
        val start = Dates.startOfDayMillis(today, zone)
        return tasks.filter { task ->
            val due = task.dueAt ?: return@filter false
            due < start && !task.isDone
        }.sortedBy { it.dueAt }
    }

    fun dueLabel(task: TaskEntity, now: Instant, zone: ZoneId): String? =
        Dates.dueLabel(task.dueAt, task.allDay, now, zone)
}
