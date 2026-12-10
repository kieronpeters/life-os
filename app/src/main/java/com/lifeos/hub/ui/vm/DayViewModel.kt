package com.lifeos.hub.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.TaskEntity
import com.lifeos.hub.data.model.TaskPriority
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.DayFilter
import com.lifeos.hub.domain.TaskGrouping
import com.lifeos.hub.domain.TaskSection
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Quick date presets offered by the reminder editor. */
enum class DuePreset(val label: String) {
    TODAY("Today"),
    TOMORROW("Tomorrow"),
    NEXT_WEEK("Next week"),
    NONE("No date"),
}

data class DayState(
    val loading: Boolean = true,
    val dateLabel: String = "",
    val sections: List<TaskSection> = emptyList(),
    val openCount: Int = 0,
    val todayCount: Int = 0,
    val completedToday: Int = 0,
    val filter: DayFilter = DayFilter.ALL,
    val showCompleted: Boolean = true,
    val allTasks: List<TaskEntity> = emptyList(),
)

class DayViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(DayState())
    val state: StateFlow<DayState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val clock = container.clock
            val today: LocalDate = Dates.localDate(clock.instant(), clock.zone)
            val settings = container.settings.settings.value
            val tasks = container.tasks.all.first()
            val filtered = TaskGrouping.filter(tasks, _state.value.filter, today, clock.zone)
            val sections = TaskGrouping.sections(
                tasks = filtered,
                today = today,
                zone = clock.zone,
                showCompleted = settings.showCompletedTasks,
            )
            _state.value = _state.value.copy(
                loading = false,
                dateLabel = Dates.fullDate(today),
                sections = sections,
                openCount = tasks.count { !it.isDone },
                todayCount = TaskGrouping.todayTasks(tasks, today, clock.zone).size,
                completedToday = tasks.count { task ->
                    task.isDone && task.completedAt != null &&
                        Dates.localDate(
                            java.time.Instant.ofEpochMilli(task.completedAt!!),
                            clock.zone,
                        ) == today
                },
                showCompleted = settings.showCompletedTasks,
                allTasks = tasks,
            )
        }
    }

    fun setFilter(filter: DayFilter) {
        _state.value = _state.value.copy(filter = filter)
        refresh()
    }

    fun toggle(id: Long) {
        viewModelScope.launch {
            container.tasks.toggle(id)
            refresh()
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            container.tasks.delete(id)
            refresh()
        }
    }

    fun dueFor(preset: DuePreset, time: LocalTime? = null): Pair<Long?, Boolean> {
        val clock = container.clock
        val today = Dates.localDate(clock.instant(), clock.zone)
        val date = when (preset) {
            DuePreset.TODAY -> today
            DuePreset.TOMORROW -> today.plusDays(1)
            DuePreset.NEXT_WEEK -> today.plusDays(7)
            DuePreset.NONE -> return null to true
        }
        return if (time == null) {
            Dates.startOfDayMillis(date, clock.zone) to true
        } else {
            Dates.at(date, time, clock.zone).toEpochMilli() to false
        }
    }

    fun addTask(
        title: String,
        notes: String,
        preset: DuePreset,
        time: LocalTime?,
        priority: TaskPriority,
        listKey: String,
        propose: Boolean,
    ): Boolean {
        if (title.isBlank()) return false
        viewModelScope.launch {
            val (dueAt, allDay) = dueFor(preset, time)
            container.tasks.add(
                title = title,
                notes = notes,
                dueAt = dueAt,
                allDay = allDay,
                listKey = listKey,
                priority = priority,
            )
            if (propose && container.settings.settings.value.autoProposeReminders) {
                container.proposals.proposeReminder(
                    title = title.trim(),
                    notes = notes.trim(),
                    dueAt = dueAt,
                    allDay = allDay,
                    priority = priority.key,
                    listKey = listKey,
                )
            }
            refresh()
        }
        return true
    }

    fun propose(task: TaskEntity) {
        viewModelScope.launch {
            container.proposals.proposeReminder(
                title = task.title,
                notes = task.notes,
                dueAt = task.dueAt,
                allDay = task.allDay,
                priority = task.priority,
                listKey = task.listKey,
            )
        }
    }

    fun proposeCalendarEvent(task: TaskEntity) {
        viewModelScope.launch {
            val (begin, end) = container.proposals.calendarWindow(task.dueAt)
            container.proposals.proposeCalendarEvent(
                title = task.title,
                description = task.notes,
                beginMillis = begin,
                endMillis = end,
            )
        }
    }
}
