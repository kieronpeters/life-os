package com.lifeos.hub.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CategoryTotal(val categoryKey: String, val totalCents: Long)

data class WeekVolume(val weekStart: Long, val volumeKg: Double)

@Dao
interface TaskDao {

    @Query(
        """
        SELECT * FROM tasks
        ORDER BY isDone ASC,
                 CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END ASC,
                 dueAt ASC,
                 createdAt ASC
        """,
    )
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE dueAt >= :start AND dueAt < :end ORDER BY dueAt ASC, createdAt ASC")
    fun observeBetween(start: Long, end: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun findById(id: Long): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks WHERE isDone = 0")
    fun observeOpenCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isDone = 0 AND dueAt >= :start AND dueAt < :end")
    fun observeOpenCountBetween(start: Long, end: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isDone = 1 AND completedAt >= :since")
    suspend fun countCompletedSince(since: Long): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(tasks: List<TaskEntity>)

    @Update
    suspend fun update(task: TaskEntity)

    @Query("UPDATE tasks SET isDone = :done, completedAt = :completedAt, updatedAt = :now WHERE id = :id")
    suspend fun setDone(id: Long, done: Boolean, completedAt: Long?, now: Long)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM tasks")
    suspend fun count(): Int

    @Query("SELECT * FROM tasks ORDER BY id ASC")
    suspend fun allOnce(): List<TaskEntity>

    @Query("DELETE FROM tasks")
    suspend fun clear()
}

@Dao
interface FitnessDao {

    @Query("SELECT * FROM exercises ORDER BY position ASC")
    fun observeExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises ORDER BY position ASC")
    suspend fun exercisesOnce(): List<ExerciseEntity>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun findExercise(id: String): ExerciseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<ExerciseEntity>)

    @Query("SELECT * FROM program_days ORDER BY position ASC")
    fun observeDays(): Flow<List<ProgramDayEntity>>

    @Query("SELECT * FROM program_days ORDER BY position ASC")
    suspend fun daysOnce(): List<ProgramDayEntity>

    @Query("SELECT * FROM program_days WHERE weekday = :weekday LIMIT 1")
    suspend fun dayForWeekday(weekday: Int): ProgramDayEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDay(day: ProgramDayEntity): Long

    @Query("SELECT * FROM program_exercises WHERE dayId = :dayId ORDER BY position ASC")
    fun observeProgramExercises(dayId: Long): Flow<List<ProgramExerciseEntity>>

    @Query("SELECT * FROM program_exercises WHERE dayId = :dayId ORDER BY position ASC")
    suspend fun programExercisesOnce(dayId: Long): List<ProgramExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProgramExercises(rows: List<ProgramExerciseEntity>)

    @Query("SELECT * FROM workout_sessions ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecentSessions(limit: Int = 12): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE startedAt >= :start AND startedAt < :end ORDER BY startedAt ASC")
    suspend fun sessionsBetween(start: Long, end: Long): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    suspend fun sessionById(id: Long): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Update
    suspend fun updateSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSet(set: WorkoutSetEntity): Long

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY exerciseId, setIndex")
    suspend fun setsForSession(sessionId: Long): List<WorkoutSetEntity>

    @Query("SELECT COALESCE(SUM(weightKg * reps), 0.0) FROM workout_sets WHERE sessionId = :sessionId")
    suspend fun volumeForSession(sessionId: Long): Double

    @Query("SELECT COALESCE(SUM(reps), 0) FROM workout_sets WHERE sessionId = :sessionId")
    suspend fun repsForSession(sessionId: Long): Int

    @Query("SELECT COUNT(*) FROM workout_sets WHERE sessionId = :sessionId")
    suspend fun setCountForSession(sessionId: Long): Int

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE finishedAt IS NOT NULL")
    suspend fun completedSessionCount(): Int

    @Query("SELECT COUNT(*) FROM workout_sessions")
    suspend fun sessionCount(): Int

    @Query("SELECT * FROM workout_sessions ORDER BY id ASC")
    suspend fun sessionsOnce(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sets ORDER BY id ASC")
    suspend fun allSetsOnce(): List<WorkoutSetEntity>

    @Query("DELETE FROM workout_sets")
    suspend fun clearSets()

    @Query("DELETE FROM workout_sessions")
    suspend fun clearSessions()
}

@Dao
interface ExpenseDao {

    @Query("SELECT * FROM expenses ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE occurredAt >= :start AND occurredAt < :end ORDER BY occurredAt DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE occurredAt >= :start AND occurredAt < :end ORDER BY occurredAt DESC")
    suspend fun between(start: Long, end: Long): List<ExpenseEntity>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM expenses WHERE kind = :kind AND occurredAt >= :start AND occurredAt < :end")
    fun observeSum(kind: String, start: Long, end: Long): Flow<Long>

    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM expenses WHERE kind = :kind AND occurredAt >= :start AND occurredAt < :end")
    suspend fun sum(kind: String, start: Long, end: Long): Long

    @Query(
        """
        SELECT categoryKey AS categoryKey, COALESCE(SUM(amountCents), 0) AS totalCents
        FROM expenses
        WHERE kind = 'expense' AND occurredAt >= :start AND occurredAt < :end
        GROUP BY categoryKey
        ORDER BY totalCents DESC
        """,
    )
    fun observeByCategory(start: Long, end: Long): Flow<List<CategoryTotal>>

    @Query("SELECT COUNT(*) FROM expenses WHERE externalId = :externalId")
    suspend fun existsExternal(externalId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(expenses: List<ExpenseEntity>)

    @Update
    suspend fun update(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM budgets ORDER BY categoryKey ASC")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE categoryKey = :key")
    suspend fun budgetFor(key: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBudget(budget: BudgetEntity)

    @Query("SELECT COUNT(*) FROM expenses")
    suspend fun count(): Int

    @Query("SELECT * FROM expenses ORDER BY id ASC")
    suspend fun allOnce(): List<ExpenseEntity>

    @Query("SELECT * FROM budgets ORDER BY categoryKey ASC")
    suspend fun budgetsOnce(): List<BudgetEntity>

    @Query("DELETE FROM expenses")
    suspend fun clearTransactions()

    @Query("DELETE FROM budgets")
    suspend fun clearBudgets()
}

@Dao
interface ShoppingDao {

    @Query(
        """
        SELECT * FROM shopping_items
        ORDER BY CASE WHEN status = 'to-buy' THEN 0 ELSE 1 END ASC,
                 createdAt ASC
        """,
    )
    fun observeAll(): Flow<List<ShoppingItemEntity>>

    @Query("SELECT COUNT(*) FROM shopping_items WHERE status = 'to-buy'")
    fun observeOpenCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM shopping_items WHERE externalId = :externalId")
    suspend fun existsExternal(externalId: String): Int

    @Query("SELECT * FROM shopping_items WHERE id = :id")
    suspend fun findById(id: Long): ShoppingItemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(item: ShoppingItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(items: List<ShoppingItemEntity>)

    @Update
    suspend fun update(item: ShoppingItemEntity)

    @Query("UPDATE shopping_items SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: Long, status: String, now: Long)

    @Query("DELETE FROM shopping_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM shopping_items")
    suspend fun count(): Int

    @Query("SELECT * FROM shopping_items ORDER BY id ASC")
    suspend fun allOnce(): List<ShoppingItemEntity>

    @Query("DELETE FROM shopping_items")
    suspend fun clear()
}

@Dao
interface PortfolioDao {

    @Query("SELECT * FROM holdings ORDER BY providerKey DESC, priceCents * quantity DESC")
    fun observeHoldings(): Flow<List<HoldingEntity>>

    @Query("SELECT * FROM holdings ORDER BY providerKey DESC, priceCents * quantity DESC")
    suspend fun latestHoldings(): List<HoldingEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertHoldings(holdings: List<HoldingEntity>)

    @Query("SELECT * FROM portfolio_snapshots ORDER BY takenAt ASC")
    fun observeSnapshots(): Flow<List<PortfolioSnapshotEntity>>

    @Query("SELECT * FROM portfolio_snapshots ORDER BY takenAt DESC LIMIT 1")
    suspend fun latestSnapshot(): PortfolioSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSnapshot(snapshot: PortfolioSnapshotEntity): Long

    @Query("SELECT COUNT(*) FROM portfolio_snapshots")
    suspend fun snapshotCount(): Int

    @Query("SELECT COUNT(*) FROM holdings")
    suspend fun holdingCount(): Int

    @Query("SELECT * FROM holdings ORDER BY id ASC")
    suspend fun holdingsOnce(): List<HoldingEntity>

    @Query("SELECT * FROM portfolio_snapshots ORDER BY takenAt ASC")
    suspend fun snapshotsOnce(): List<PortfolioSnapshotEntity>

    @Query("DELETE FROM holdings")
    suspend fun clearHoldings()

    @Query("DELETE FROM portfolio_snapshots")
    suspend fun clearSnapshots()
}

@Dao
interface ServiceDao {

    @Query("SELECT * FROM services ORDER BY position ASC, name ASC")
    fun observeAll(): Flow<List<ServiceEntity>>

    @Query("SELECT * FROM services WHERE id = :id")
    suspend fun findById(id: String): ServiceEntity?

    @Query("SELECT * FROM services")
    suspend fun all(): List<ServiceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(service: ServiceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(services: List<ServiceEntity>)

    @Query(
        "UPDATE services SET status = :status, accountLabel = :accountLabel, " +
            "discoveredVersion = :version WHERE id = :id",
    )
    suspend fun updateLink(
        id: String,
        status: String,
        accountLabel: String?,
        version: String?,
    )

    @Query("UPDATE services SET detected = :detected, discoveredVersion = :version WHERE id = :id")
    suspend fun updateDetection(id: String, detected: Boolean, version: String?)

    @Query("UPDATE services SET status = :status WHERE id = :id")
    suspend fun setStatus(id: String, status: String)

    @Query(
        "UPDATE services SET lastSyncAt = :at, lastOutcome = :outcome, lastMessage = :message " +
            "WHERE id = :id",
    )
    suspend fun updateSync(id: String, at: Long, outcome: String, message: String)

    @Query("UPDATE services SET status = :status, detail = :detail WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, detail: String)

    @Query("SELECT COUNT(*) FROM services WHERE status = 'connected'")
    fun observeConnectedCount(): Flow<Int>
}

@Dao
interface SyncDao {

    @Query("SELECT * FROM sync_runs ORDER BY startedAt DESC LIMIT :limit")
    fun observeRuns(limit: Int = 20): Flow<List<SyncRunEntity>>

    @Query("SELECT * FROM sync_runs ORDER BY startedAt DESC LIMIT 1")
    fun observeLatestRun(): Flow<SyncRunEntity?>

    @Query("SELECT * FROM sync_runs ORDER BY startedAt DESC LIMIT 1")
    suspend fun latestRun(): SyncRunEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRun(run: SyncRunEntity): Long

    @Update
    suspend fun updateRun(run: SyncRunEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvents(events: List<SyncEventEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEvent(event: SyncEventEntity): Long

    @Query("SELECT * FROM sync_events ORDER BY at DESC LIMIT :limit")
    fun observeEvents(limit: Int = 40): Flow<List<SyncEventEntity>>

    @Query("SELECT * FROM sync_events ORDER BY at DESC LIMIT :limit")
    suspend fun recentEvents(limit: Int = 10): List<SyncEventEntity>

    @Query("DELETE FROM sync_events WHERE at < :before")
    suspend fun deleteEventsBefore(before: Long)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertConflict(conflict: ConflictEntity)

    @Query("SELECT * FROM conflicts ORDER BY at DESC")
    fun observeConflicts(): Flow<List<ConflictEntity>>

    @Query("SELECT COUNT(*) FROM sync_events")
    suspend fun eventCount(): Int
}

@Dao
interface ProposalDao {

    @Query("SELECT * FROM proposals ORDER BY CASE WHEN status = 'pending' THEN 0 ELSE 1 END, createdAt DESC")
    fun observeAll(): Flow<List<ProposalEntity>>

    @Query("SELECT * FROM proposals WHERE status = 'pending' ORDER BY createdAt ASC")
    fun observePending(): Flow<List<ProposalEntity>>

    @Query("SELECT COUNT(*) FROM proposals WHERE status = 'pending'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM proposals WHERE id = :id")
    suspend fun findById(id: Long): ProposalEntity?

    @Query("SELECT * FROM proposals WHERE status = 'pending'")
    suspend fun pending(): List<ProposalEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(proposal: ProposalEntity): Long

    @Query(
        "UPDATE proposals SET status = :status, decidedAt = :decidedAt, appliedAt = :appliedAt, " +
            "resultMessage = :result WHERE id = :id",
    )
    suspend fun setStatus(
        id: Long,
        status: String,
        decidedAt: Long?,
        appliedAt: Long?,
        result: String?,
    )

    @Query("SELECT COUNT(*) FROM proposals")
    suspend fun count(): Int
}

@Dao
interface NoteDao {

    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(note: NoteEntity): Long

    @Update
    suspend fun update(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int

    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC")
    suspend fun allOnce(): List<NoteEntity>

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Dao
interface MetaDao {

    @Query("SELECT value FROM meta WHERE key = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(meta: MetaEntity)

    @Query("DELETE FROM meta WHERE key = :key")
    suspend fun remove(key: String)
}
