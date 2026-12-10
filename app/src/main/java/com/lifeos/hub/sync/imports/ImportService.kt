package com.lifeos.hub.sync.imports

import com.lifeos.hub.data.local.ExpenseEntity
import com.lifeos.hub.data.local.LifeOsDatabase
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.local.WorkoutSessionEntity
import com.lifeos.hub.data.local.WorkoutSetEntity
import com.lifeos.hub.domain.ShoppingRules
import java.time.Clock
import kotlin.math.roundToLong

data class ImportReport(
    val source: String,
    val imported: Int,
    val skipped: Int,
    val message: String,
)

/**
 * Pulls data out of the companion apps' own export formats and into the LifeOS
 * mirror. Every import is idempotent: rows that already exist are skipped.
 */
class ImportService(
    private val db: LifeOsDatabase,
    private val clock: Clock,
) {

    suspend fun importExpensesCsv(text: String): ImportReport {
        val (rows, malformed) = ImportParsers.parseExpensesCsv(text, clock.zone)
        var imported = 0
        var skipped = malformed
        rows.forEach { parsed ->
            if (db.expenseDao().existsExternal(parsed.externalId) > 0) {
                skipped++
                return@forEach
            }
            db.expenseDao().insert(
                ExpenseEntity(
                    amountCents = parsed.amountCents,
                    kind = parsed.kind,
                    categoryKey = parsed.categoryKey,
                    note = parsed.note,
                    occurredAt = parsed.occurredAt,
                    origin = "imported",
                    externalId = parsed.externalId,
                    createdAt = clock.millis(),
                    updatedAt = clock.millis(),
                ),
            )
            imported++
        }
        return ImportReport(
            source = "Personal Expenses CSV",
            imported = imported,
            skipped = skipped,
            message = if (imported > 0) {
                "Imported $imported transactions from Personal Expenses."
            } else {
                "No new transactions found — the file may already be imported."
            },
        )
    }

    suspend fun importShoppingJson(text: String): ImportReport {
        val (rows, malformed) = ImportParsers.parseShoppingJson(text)
        var imported = 0
        var skipped = malformed
        rows.forEach { parsed ->
            val externalId = parsed.externalId
            if (externalId != null && db.shoppingDao().existsExternal(externalId) > 0) {
                skipped++
                return@forEach
            }
            val clean = ShoppingRules.normalizeText(parsed.text)
            if (clean.isEmpty()) {
                skipped++
                return@forEach
            }
            db.shoppingDao().insert(
                ShoppingItemEntity(
                    text = clean,
                    quantity = ShoppingRules.clampQuantity(parsed.quantity),
                    status = parsed.status,
                    externalId = externalId,
                    origin = "imported",
                    createdAt = parsed.createdAt ?: clock.millis(),
                    updatedAt = clock.millis(),
                ),
            )
            imported++
        }
        return ImportReport(
            source = "My Shopping List",
            imported = imported,
            skipped = skipped,
            message = if (imported > 0) {
                "Imported $imported shopping items."
            } else {
                "No new shopping items found in that file."
            },
        )
    }

    suspend fun importFitnessJson(text: String): ImportReport {
        val parsed = ImportParsers.parseFitnessJson(text)
        if (parsed.sessions.isEmpty()) {
            return ImportReport(
                source = "Form Fitness backup",
                imported = 0,
                skipped = 0,
                message = "No completed sessions were found in that backup.",
            )
        }
        val library = db.fitnessDao().exercisesOnce().associateBy { it.id }
        var imported = 0
        var skipped = 0
        parsed.sessions.forEach { session ->
            val existing = db.fitnessDao().sessionsBetween(session.startedAt, session.startedAt + 1)
            if (existing.any { it.startedAt == session.startedAt }) {
                skipped++
                return@forEach
            }
            val volume = session.sets.sumOf { it.weightKg * it.reps }
            val sessionId = db.fitnessDao().insertSession(
                WorkoutSessionEntity(
                    dayId = null,
                    title = session.name,
                    focus = "Imported from Form Fitness",
                    startedAt = session.startedAt,
                    finishedAt = session.finishedAt ?: session.startedAt,
                    totalSets = session.sets.size,
                    totalReps = session.sets.sumOf { it.reps },
                    volumeKg = volume.roundToLong().toDouble(),
                    origin = "imported",
                    notes = session.notes,
                ),
            )
            val sets = session.sets.map { set ->
                val name = library[set.exerciseId]?.name
                    ?: parsed.exerciseNames[set.exerciseId]
                    ?: set.exerciseId
                WorkoutSetEntity(
                    sessionId = sessionId,
                    exerciseId = set.exerciseId,
                    exerciseName = name,
                    setIndex = set.setIndex,
                    weightKg = set.weightKg,
                    reps = set.reps,
                    isWarmup = set.warmup,
                    completedAt = session.startedAt,
                )
            }
            if (sets.isNotEmpty()) db.fitnessDao().insertSets(sets)
            imported++
        }
        return ImportReport(
            source = "Form Fitness backup",
            imported = imported,
            skipped = skipped,
            message = if (imported > 0) {
                "Imported $imported workouts${if (skipped > 0) " · $skipped already present" else ""}."
            } else {
                "Those workouts are already in LifeOS."
            },
        )
    }
}
