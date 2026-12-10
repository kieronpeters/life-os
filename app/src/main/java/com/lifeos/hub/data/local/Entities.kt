package com.lifeos.hub.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A reminder / task. [dueAt] is epoch millis in the local zone; a null value means
 * the task lives in the inbox with no date. [sourceKey] records whether the row was
 * created here, imported, or proposed by a linked companion app.
 */
@Entity(
    tableName = "tasks",
    indices = [Index(value = ["dueAt"]), Index(value = ["isDone"]), Index(value = ["listKey"])],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val notes: String = "",
    val dueAt: Long? = null,
    val allDay: Boolean = true,
    val isDone: Boolean = false,
    val completedAt: Long? = null,
    val priority: String = "normal",
    val listKey: String = "personal",
    val sourceKey: String = "local",
    val sourceServiceId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/** One entry of the exercise library, ported from Form Fitness. */
@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val primaryMuscle: String,
    val secondaryMuscles: String = "",
    val equipment: String = "barbell",
    val pattern: String = "isolation",
    val mechanic: String = "compound",
    val difficulty: Int = 1,
    val description: String = "",
    val cues: String = "",
    val position: Int = 0,
)

/** A training day inside the active programme. [weekday] is 1 = Monday .. 7 = Sunday. */
@Entity(tableName = "program_days")
data class ProgramDayEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val focus: String,
    val weekday: Int,
    val position: Int = 0,
)

@Entity(
    tableName = "program_exercises",
    indices = [Index(value = ["dayId"]), Index(value = ["exerciseId"])],
)
data class ProgramExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dayId: Long,
    val exerciseId: String,
    val sets: Int,
    val repsMin: Int,
    val repsMax: Int,
    val restSec: Int = 90,
    val position: Int = 0,
)

/** A logged workout. Volume is computed when the session is completed. */
@Entity(tableName = "workout_sessions", indices = [Index(value = ["startedAt"])])
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val dayId: Long?,
    val title: String,
    val focus: String,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val totalSets: Int = 0,
    val totalReps: Int = 0,
    val volumeKg: Double = 0.0,
    val origin: String = "local",
    val notes: String = "",
)

@Entity(
    tableName = "workout_sets",
    indices = [Index(value = ["sessionId"]), Index(value = ["exerciseId"])],
)
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val isWarmup: Boolean = false,
    val completedAt: Long,
)

/** Money in or out. Amounts are positive minor units (cents); [kind] carries direction. */
@Entity(
    tableName = "expenses",
    indices = [Index(value = ["occurredAt"]), Index(value = ["categoryKey"]), Index(value = ["externalId"])],
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amountCents: Long,
    val kind: String = "expense",
    val categoryKey: String = "other",
    val note: String = "",
    val occurredAt: Long,
    val origin: String = "local",
    val externalId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey val categoryKey: String,
    val limitCents: Long,
    val periodKey: String = "month",
)

/** Shopping list row; statuses mirror the My Shopping List PWA schema v2. */
@Entity(tableName = "shopping_items", indices = [Index(value = ["status"]), Index(value = ["externalId"])])
data class ShoppingItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val quantity: Int = 1,
    val status: String = "to-buy",
    val externalId: String? = null,
    val origin: String = "local",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

/** A broker position. [priceCents] is the unit price in EUR cents. */
@Entity(tableName = "holdings", indices = [Index(value = ["providerKey"])])
data class HoldingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val providerKey: String,
    val symbol: String,
    val name: String,
    val quantity: Double,
    val priceCents: Long,
    val dayChangeBp: Int = 0,
    val currency: String = "EUR",
    val updatedAt: Long = System.currentTimeMillis(),
)

/** A dated point-in-time valuation, used for the portfolio trend chart. */
@Entity(tableName = "portfolio_snapshots", indices = [Index(value = ["takenAt"])])
data class PortfolioSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val takenAt: Long,
    val totalCents: Long,
    val xtbCents: Long,
    val revolutCents: Long,
    val note: String = "",
)

/** Registry row for every service LifeOS knows about, discovered or linked. */
@Entity(tableName = "services")
data class ServiceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val status: String,
    val packageName: String? = null,
    val detail: String = "",
    val accountLabel: String? = null,
    val detected: Boolean = false,
    val discoveredVersion: String? = null,
    val lastSyncAt: Long? = null,
    val lastOutcome: String? = null,
    val lastMessage: String? = null,
    val position: Int = 0,
)

@Entity(tableName = "sync_runs", indices = [Index(value = ["startedAt"])])
data class SyncRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val trigger: String = "manual",
    val scope: String = "all",
    val outcome: String = "success",
    val servicesSynced: Int = 0,
    val changes: Int = 0,
    val summary: String = "",
)

@Entity(tableName = "sync_events", indices = [Index(value = ["runId"]), Index(value = ["at"])])
data class SyncEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val runId: Long? = null,
    val serviceId: String,
    val action: String,
    val summary: String,
    val at: Long,
)

/** Recorded when a pull and a local edit disagree; resolution is surfaced to the user. */
@Entity(tableName = "conflicts", indices = [Index(value = ["serviceId"])])
data class ConflictEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val serviceId: String,
    val entityType: String,
    val localSummary: String,
    val remoteSummary: String,
    val resolution: String,
    val at: Long,
)

/** A cross-app change held back until the user explicitly approves it. */
@Entity(tableName = "proposals", indices = [Index(value = ["status"]), Index(value = ["targetServiceId"])])
data class ProposalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val kind: String,
    val title: String,
    val detail: String,
    val payloadJson: String,
    val targetServiceId: String,
    val status: String = "pending",
    val createdAt: Long = System.currentTimeMillis(),
    val decidedAt: Long? = null,
    val appliedAt: Long? = null,
    val resultMessage: String? = null,
)

/** A simple local note, optionally mirrored to the Drive folder on backup. */
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val body: String = "",
    val pinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

/** Small key/value table for bootstrap flags and sync bookkeeping. */
@Entity(tableName = "meta")
data class MetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
