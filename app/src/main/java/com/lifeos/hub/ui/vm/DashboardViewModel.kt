package com.lifeos.hub.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.CategoryTotal
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.local.TaskEntity
import com.lifeos.hub.data.model.ServiceStatus
import com.lifeos.hub.data.model.ShoppingStatus
import com.lifeos.hub.data.repository.PortfolioOverview
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.DayActivity
import com.lifeos.hub.domain.FitnessMath
import com.lifeos.hub.domain.ShoppingRules
import com.lifeos.hub.domain.TaskGrouping
import com.lifeos.hub.domain.TodayWorkout
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class DashboardState(
    val loading: Boolean = true,
    val firstName: String = "there",
    val greeting: String = "Good evening",
    val dateLabel: String = "",
    val todayTasks: List<TaskEntity> = emptyList(),
    val openTaskCount: Int = 0,
    val completedToday: Int = 0,
    val workout: TodayWorkout? = null,
    val weekActivity: List<DayActivity> = emptyList(),
    val weeklySessions: Int = 0,
    val weeklyTarget: Int = 5,
    val monthSpent: Long = 0L,
    val monthBudget: Long = 0L,
    val topCategories: List<Pair<String, Long>> = emptyList(),
    val shopping: List<ShoppingItemEntity> = emptyList(),
    val shoppingSummary: ShoppingRules.Summary = ShoppingRules.Summary(0, 0, 0),
    val portfolio: PortfolioOverview? = null,
    val connectedServices: Int = 0,
    val serviceTotal: Int = 0,
    val serviceNames: List<String> = emptyList(),
    val pendingApprovals: Int = 0,
    val lastSyncAt: Long? = null,
    val offline: Boolean = false,
    val backupConfigured: Boolean = false,
    val syncing: Boolean = false,
    val lastMessage: String? = null,
)

/** Aggregates the pieces every dashboard card needs into one immutable snapshot. */
class DashboardViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            container.network.online.collect { online ->
                _state.value = _state.value.copy(offline = !online)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val clock = container.clock
            val now = clock.instant()
            val zone = clock.zone
            val today: LocalDate = Dates.localDate(now, zone)
            val settings = container.settings.settings.value
            val allTasks = container.tasks.all.first()
            val weekStart = Dates.startOfWeek(today)
            val sessions = container.fitness.weekSessions(weekStart)
            val workout = container.fitness.todayWorkout(today)
            val monthExpenses = container.expenses.observeMonth(today).first()
            val spent = monthExpenses.filter { it.kind == "expense" }.sumOf { it.amountCents }
            val categories = container.expenses.observeCategoryTotals(today).first()
            val budget = container.expenses.projectBudget()
            val shopping = container.shopping.all.first()
            val portfolio = container.portfolio.overview.first()
            val services = container.services.all.first()
            val pending = container.proposals.pendingCount.first()
            val latestRun = container.history.latest()
            val completedToday = allTasks.count {
                it.isDone && it.completedAt != null &&
                    Dates.localDate(java.time.Instant.ofEpochMilli(it.completedAt!!), zone) == today
            }

            _state.value = DashboardState(
                loading = false,
                firstName = settings.firstName,
                greeting = Dates.greeting(now, zone),
                dateLabel = Dates.fullDate(today),
                todayTasks = TaskGrouping.todayTasks(allTasks, today, zone),
                openTaskCount = allTasks.count { !it.isDone },
                completedToday = completedToday,
                workout = workout,
                weekActivity = FitnessMath.weekActivity(
                    sessions = sessions,
                    weekStart = weekStart,
                    today = today,
                    plannedWeekdays = container.fitness.plannedWeekdays().first(),
                    zone = zone,
                ),
                weeklySessions = sessions.size,
                weeklyTarget = settings.weeklyWorkoutTarget,
                monthSpent = spent,
                monthBudget = budget,
                topCategories = categories.take(3).map { it.categoryKey to it.totalCents },
                shopping = shopping,
                shoppingSummary = ShoppingRules.summary(shopping),
                portfolio = portfolio,
                connectedServices = services.count { it.status == ServiceStatus.CONNECTED.key },
                serviceTotal = services.size,
                serviceNames = services
                    .filter { it.status == ServiceStatus.CONNECTED.key }
                    .sortedBy { it.position }
                    .mapNotNull { com.lifeos.hub.sync.ServiceCatalog.byId(it.id)?.shortLabel },
                pendingApprovals = pending,
                lastSyncAt = latestRun?.finishedAt ?: settings.lastSyncAt,
                offline = !container.network.isOnline(),
                backupConfigured = settings.backupConfigured,
                syncing = _state.value.syncing,
                lastMessage = _state.value.lastMessage,
            )
        }
    }

    fun syncNow() {
        if (_state.value.syncing) return
        viewModelScope.launch {
            _state.value = _state.value.copy(syncing = true)
            val result = runCatching { container.sync.run() }
            container.settings.update { it.copy(lastSyncAt = container.clock.millis()) }
            _state.value = _state.value.copy(
                syncing = false,
                lastMessage = result.fold(
                    onSuccess = { it.summary },
                    onFailure = { it.message ?: "Sync failed" },
                ),
            )
            refresh()
        }
    }

    fun scanServices() {
        viewModelScope.launch {
            val result = runCatching { container.services.scan() }
            _state.value = _state.value.copy(
                lastMessage = result.fold(
                    onSuccess = { "Scan complete · ${it.detected} services detected" },
                    onFailure = { it.message ?: "Scan failed" },
                ),
            )
            refresh()
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(lastMessage = null)
    }

    fun toggleTask(id: Long) {
        viewModelScope.launch {
            container.tasks.toggle(id)
            refresh()
        }
    }

    fun toggleShopping(id: Long) {
        viewModelScope.launch {
            container.shopping.toggle(id)
            refresh()
        }
    }

    fun addTask(title: String, dueToday: Boolean) {
        viewModelScope.launch {
            val clock = container.clock
            val today = Dates.localDate(clock.instant(), clock.zone)
            val due = if (dueToday) Dates.startOfDayMillis(today, clock.zone) else null
            container.tasks.add(title = title, dueAt = due, allDay = true)
            refresh()
        }
    }

    fun addExpense(amountText: String, categoryKey: String, note: String): Boolean {
        val cents = parseAmount(amountText) ?: return false
        viewModelScope.launch {
            container.expenses.add(
                amountCents = cents,
                categoryKey = categoryKey,
                note = note,
                occurredAt = container.clock.millis(),
            )
            refresh()
        }
        return true
    }

    fun addShoppingItem(text: String): Boolean {
        if (text.isBlank()) return false
        viewModelScope.launch {
            container.shopping.add(text)
            refresh()
        }
        return true
    }

    fun completeWorkoutSet(taskTitle: String) {
        viewModelScope.launch {
            val all = container.tasks.all.first()
            all.firstOrNull { !it.isDone && it.title.equals(taskTitle, true) }
                ?.let { container.tasks.toggle(it.id) }
            refresh()
        }
    }

    private fun parseAmount(text: String): Long? {
        val cleaned = text.replace(',', '.').replace("€", "").trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0) return null
        return Math.round(value * 100.0)
    }

    /** Convenience for quick-action chips. */
    fun addTaskDetailed(
        title: String,
        notes: String,
        preset: com.lifeos.hub.ui.vm.DuePreset,
        time: java.time.LocalTime?,
        priority: com.lifeos.hub.data.model.TaskPriority,
        listKey: String,
        propose: Boolean,
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val clock = container.clock
            val today = Dates.localDate(clock.instant(), clock.zone)
            val date = when (preset) {
                com.lifeos.hub.ui.vm.DuePreset.TODAY -> today
                com.lifeos.hub.ui.vm.DuePreset.TOMORROW -> today.plusDays(1)
                com.lifeos.hub.ui.vm.DuePreset.NEXT_WEEK -> today.plusDays(7)
                com.lifeos.hub.ui.vm.DuePreset.NONE -> null
            }
            val dueAt = when {
                date == null -> null
                time == null -> Dates.startOfDayMillis(date, clock.zone)
                else -> Dates.at(date, time, clock.zone).toEpochMilli()
            }
            val allDay = time == null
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
    }

    fun pendingShopping(): List<ShoppingItemEntity> =
        _state.value.shopping.filter { ShoppingStatus.fromKey(it.status) == ShoppingStatus.TO_BUY }

    fun categoryLabel(key: String): String = com.lifeos.hub.domain.ExpenseCategories.label(key)

    fun categoryTotals(): List<CategoryTotal> = _state.value.topCategories.map {
        CategoryTotal(it.first, it.second)
    }
}
