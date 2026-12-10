package com.lifeos.hub.data.repository

import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.CategoryTotal
import com.lifeos.hub.data.local.ExpenseDao
import com.lifeos.hub.data.local.ExpenseEntity
import com.lifeos.hub.data.local.NoteDao
import com.lifeos.hub.data.local.NoteEntity
import com.lifeos.hub.data.local.ShoppingDao
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.local.TaskDao
import com.lifeos.hub.data.local.TaskEntity
import com.lifeos.hub.data.model.ShoppingStatus
import com.lifeos.hub.data.model.TaskPriority
import com.lifeos.hub.domain.ShoppingRules
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** Reads and writes for reminders, always through the local database first. */
class TaskRepository(
    private val dao: TaskDao,
    private val clock: Clock,
) {
    val all: Flow<List<TaskEntity>> = dao.observeAll()
    val openCount: Flow<Int> = dao.observeOpenCount()

    fun observeDay(date: LocalDate): Flow<List<TaskEntity>> {
        val zone = clock.zone
        val start = Dates.startOfDayMillis(date, zone)
        val end = Dates.startOfDayMillis(date.plusDays(1), zone)
        return dao.observeBetween(start, end)
    }

    fun observeOpenOn(date: LocalDate): Flow<Int> {
        val zone = clock.zone
        val start = Dates.startOfDayMillis(date, zone)
        val end = Dates.startOfDayMillis(date.plusDays(1), zone)
        return dao.observeOpenCountBetween(start, end)
    }

    suspend fun add(
        title: String,
        notes: String = "",
        dueAt: Long? = null,
        allDay: Boolean = true,
        listKey: String = "personal",
        priority: TaskPriority = TaskPriority.NORMAL,
        sourceServiceId: String? = null,
        origin: String = "local",
    ): Long {
        val trimmed = title.trim()
        require(trimmed.isNotEmpty()) { "A reminder needs a title" }
        val now = clock.millis()
        return dao.insert(
            TaskEntity(
                title = trimmed.take(180),
                notes = notes.trim().take(2000),
                dueAt = dueAt,
                allDay = allDay,
                priority = priority.key,
                listKey = listKey,
                sourceKey = origin,
                sourceServiceId = sourceServiceId,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun toggle(id: Long): Boolean {
        val existing = dao.findById(id) ?: return false
        val now = clock.millis()
        val nextDone = !existing.isDone
        dao.setDone(id, nextDone, if (nextDone) now else null, now)
        return nextDone
    }

    suspend fun setDone(id: Long, done: Boolean) {
        val now = clock.millis()
        dao.setDone(id, done, if (done) now else null, now)
    }

    suspend fun update(task: TaskEntity) {
        dao.update(task.copy(updatedAt = clock.millis()))
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun completedToday(): Int {
        val start = Dates.startOfDayMillis(Dates.localDate(clock.instant(), clock.zone), clock.zone)
        return dao.countCompletedSince(start)
    }

    suspend fun find(id: Long): TaskEntity? = dao.findById(id)
}

/** Shopping list reads/writes with the PWA's normalisation rules applied. */
class ShoppingRepository(
    private val dao: ShoppingDao,
    private val clock: Clock,
) {
    val all: Flow<List<ShoppingItemEntity>> = dao.observeAll()
    val openCount: Flow<Int> = dao.observeOpenCount()

    suspend fun add(text: String, quantity: Int = 1, origin: String = "local"): Long? {
        if (!ShoppingRules.isValidText(text)) return null
        val now = clock.millis()
        return dao.insert(
            ShoppingItemEntity(
                text = ShoppingRules.normalizeText(text),
                quantity = ShoppingRules.clampQuantity(quantity),
                status = ShoppingStatus.TO_BUY.key,
                origin = origin,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun toggle(id: Long) {
        val item = dao.findById(id) ?: return
        val next = ShoppingRules.toggle(ShoppingStatus.fromKey(item.status))
        dao.setStatus(id, next.key, clock.millis())
    }

    suspend fun setStatus(id: Long, status: ShoppingStatus) =
        dao.setStatus(id, status.key, clock.millis())

    suspend fun updateQuantity(id: Long, quantity: Int) {
        val item = dao.findById(id) ?: return
        dao.update(item.copy(quantity = ShoppingRules.clampQuantity(quantity), updatedAt = clock.millis()))
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

/** Expense reads/writes. Sums are always scoped to the month being displayed. */
class ExpenseRepository(
    private val dao: ExpenseDao,
    private val clock: Clock,
) {
    val all: Flow<List<ExpenseEntity>> = dao.observeAll()

    fun observeMonth(date: LocalDate): Flow<List<ExpenseEntity>> {
        val range = Dates.monthRange(date, clock.zone)
        return dao.observeBetween(range.first, range.last + 1)
    }

    fun observeMonthSum(date: LocalDate, kind: String = "expense"): Flow<Long> {
        val range = Dates.monthRange(date, clock.zone)
        return dao.observeSum(kind, range.first, range.last + 1)
    }

    fun observeCategoryTotals(date: LocalDate): Flow<List<CategoryTotal>> {
        val range = Dates.monthRange(date, clock.zone)
        return dao.observeByCategory(range.first, range.last + 1)
    }

    val budgets: Flow<List<com.lifeos.hub.data.local.BudgetEntity>> = dao.observeBudgets()

    suspend fun add(
        amountCents: Long,
        categoryKey: String,
        note: String = "",
        occurredAt: Long = clock.millis(),
        kind: String = "expense",
        origin: String = "local",
        externalId: String? = null,
    ): Long = dao.insert(
        ExpenseEntity(
            amountCents = amountCents.coerceAtLeast(0L),
            kind = kind,
            categoryKey = categoryKey,
            note = note.trim().take(200),
            occurredAt = occurredAt,
            origin = origin,
            externalId = externalId,
            createdAt = clock.millis(),
            updatedAt = clock.millis(),
        ),
    )

    suspend fun update(expense: ExpenseEntity) = dao.update(expense.copy(updatedAt = clock.millis()))

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun setBudget(categoryKey: String, limitCents: Long) =
        dao.upsertBudget(com.lifeos.hub.data.local.BudgetEntity(categoryKey, limitCents.coerceAtLeast(0L)))

    suspend fun projectBudget(): Long = dao.budgetFor("all")?.limitCents ?: 0L

    suspend fun monthSpent(date: LocalDate, kind: String = "expense"): Long {
        val range = Dates.monthRange(date, clock.zone)
        return dao.sum(kind, range.first, range.last + 1)
    }

    suspend fun existsExternal(id: String): Boolean = dao.existsExternal(id) > 0
}

/** Notes: local by default, exported to the Drive folder during backup. */
class NoteRepository(
    private val dao: NoteDao,
    private val clock: Clock,
) {
    val all: Flow<List<NoteEntity>> = dao.observeAll()

    suspend fun add(title: String, body: String = ""): Long {
        val now = clock.millis()
        return dao.insert(
            NoteEntity(
                title = title.trim().ifEmpty { "Untitled note" }.take(120),
                body = body.take(20_000),
                updatedAt = now,
            ),
        )
    }

    suspend fun update(note: NoteEntity) = dao.update(note.copy(updatedAt = clock.millis()))

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun togglePin(note: NoteEntity) = dao.update(note.copy(pinned = !note.pinned, updatedAt = clock.millis()))
}
