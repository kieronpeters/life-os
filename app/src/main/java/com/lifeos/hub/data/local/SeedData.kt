package com.lifeos.hub.data.local

import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.sync.ServiceCatalog
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * First-run content. The seed is deliberately realistic: it is the same shape a
 * returning user's data takes after a few weeks of use, so the dashboard is
 * meaningful on the very first launch and every screen has something to show.
 */
object SeedData {

    suspend fun seedIfEmpty(db: LifeOsDatabase, clock: Clock) {
        val seeded = db.metaDao().get(KEY_SEEDED)
        if (seeded == "1" || db.taskDao().count() > 0) return

        val now = clock.instant()
        val zone = clock.zone
        val today = Dates.localDate(now, zone)

        seedServices(db)
        seedExercises(db)
        seedProgram(db)
        seedTasks(db, today, zone, now)
        seedExpenses(db, today, zone)
        seedShopping(db, now)
        seedPortfolio(db, today, zone, now)
        seedSessions(db, today, zone, now)
        seedNotes(db, now)
        seedBudgets(db)

        db.metaDao().put(MetaEntity(KEY_SEEDED, "1"))
        db.metaDao().put(MetaEntity(KEY_SEEDED_AT, now.toEpochMilli().toString()))
    }

    const val KEY_SEEDED = "seeded"
    const val KEY_SEEDED_AT = "seeded_at"

    // ---------------------------------------------------------------- services

    private suspend fun seedServices(db: LifeOsDatabase) {
        ServiceCatalog.all.forEach { definition ->
            db.serviceDao().insertIfMissing(
                listOf(
                    ServiceEntity(
                        id = definition.id,
                        name = definition.name,
                        kind = definition.kind.key,
                        status = definition.defaultStatus.key,
                        packageName = definition.packageName,
                        detail = definition.detail,
                        accountLabel = definition.accountLabel,
                        position = definition.position,
                    ),
                ),
            )
        }
    }

    // ---------------------------------------------------------------- fitness

    private fun ex(
        id: String,
        name: String,
        primary: String,
        secondary: String,
        equipment: String,
        pattern: String,
        mechanic: String,
        difficulty: Int,
        description: String,
        cues: String,
        position: Int,
    ) = ExerciseEntity(
        id = id,
        name = name,
        primaryMuscle = primary,
        secondaryMuscles = secondary,
        equipment = equipment,
        pattern = pattern,
        mechanic = mechanic,
        difficulty = difficulty,
        description = description,
        cues = cues,
        position = position,
    )

    private fun exercises(): List<ExerciseEntity> = listOf(
        ex(
            "bench-press", "Barbell Bench Press", "chest", "triceps,shoulders", "barbell",
            "horizontal_push", "compound", 2,
            "The benchmark horizontal press for chest strength and size.",
            "Set shoulder blades back and down · Lower to mid-chest with elbows at 45° · Drive feet into the floor",
            0,
        ),
        ex(
            "incline-dumbbell-press", "Incline Dumbbell Press", "chest", "shoulders,triceps", "dumbbell",
            "horizontal_push", "compound", 2,
            "Upper-chest focused press with a friendly shoulder path.",
            "Keep wrists stacked over elbows · Lower until you feel a chest stretch · Leave one rep in reserve",
            1,
        ),
        ex(
            "cable-fly", "Cable Fly", "chest", "shoulders", "cable", "isolation", "isolation", 1,
            "Constant-tension fly with a strong squeeze at the midline.",
            "Pulleys at shoulder height · Soft elbow bend · Meet hands without shrugging",
            2,
        ),
        ex(
            "overhead-press", "Overhead Press", "shoulders", "triceps,core", "barbell",
            "vertical_push", "compound", 2,
            "The main vertical press for shoulder strength.",
            "Brace the trunk hard · Bar path close to the face · Finish with the bar over mid-foot",
            3,
        ),
        ex(
            "lateral-raise", "Dumbbell Lateral Raise", "shoulders", "", "dumbbell", "isolation", "isolation", 1,
            "Builds the side delts with a strict, controlled arc.",
            "Lead with the elbows · Stop at shoulder height · Lower for a two-count",
            4,
        ),
        ex(
            "pull-up", "Pull-Up", "back", "biceps,forearms", "bodyweight", "vertical_pull", "compound", 3,
            "The gold-standard vertical pull for lats and grip.",
            "Start from a dead hang · Pull elbows to ribs · Control the descent",
            5,
        ),
        ex(
            "barbell-row", "Bent-Over Row", "back", "biceps,core", "barbell", "horizontal_pull", "compound", 2,
            "Heavy horizontal pull for back thickness.",
            "Hinge to about 45° · Pull to the lower ribs · Keep the spine neutral",
            6,
        ),
        ex(
            "lat-pulldown", "Lat Pulldown", "back", "biceps", "cable", "vertical_pull", "compound", 1,
            "Scalable vertical pull that grooves the same pattern as a pull-up.",
            "Chest tall, slight lean back · Drive elbows down · Avoid swinging",
            7,
        ),
        ex(
            "face-pull", "Face Pull", "back", "shoulders", "cable", "isolation", "isolation", 1,
            "Posture-friendly upper-back work for the rear delts.",
            "Rope at eye height · Pull toward the forehead · Rotate thumbs back",
            8,
        ),
        ex(
            "biceps-curl", "Dumbbell Biceps Curl", "biceps", "forearms", "dumbbell", "isolation", "isolation", 1,
            "Simple, effective elbow flexion with full control.",
            "Pin elbows to your sides · Squeeze at the top · Lower slowly",
            9,
        ),
        ex(
            "tricep-pushdown", "Triceps Pushdown", "triceps", "", "cable", "isolation", "isolation", 1,
            "High-volume triceps work with constant tension.",
            "Elbows fixed · Extend fully · Keep the shoulders quiet",
            10,
        ),
        ex(
            "squat", "Back Squat", "quads", "glutes,core", "barbell", "squat", "compound", 3,
            "The primary lower-body strength driver.",
            "Brace before descending · Knees track over toes · Hit depth you can own",
            11,
        ),
        ex(
            "romanian-deadlift", "Romanian Deadlift", "hamstrings", "glutes,back", "barbell", "hinge", "compound", 2,
            "Hip-hinge builder for hamstrings and glutes.",
            "Push hips back, bar close · Soft knees · Stop when hamstrings load",
            12,
        ),
        ex(
            "leg-press", "Leg Press", "quads", "glutes", "machine", "squat", "compound", 1,
            "Stable quad volume with minimal technical demand.",
            "Feet shoulder-width · Lower to 90° · Do not lock knees hard",
            13,
        ),
        ex(
            "leg-curl", "Seated Leg Curl", "hamstrings", "calves", "machine", "isolation", "isolation", 1,
            "Direct hamstring work with a controlled range.",
            "Align knee with the pivot · Full flexion · Slow return",
            14,
        ),
        ex(
            "leg-extension", "Leg Extension", "quads", "", "machine", "isolation", "isolation", 1,
            "Quad isolation for the last bit of volume.",
            "Adjust the seat · Pause at lockout · Avoid bouncing",
            15,
        ),
        ex(
            "calf-raise", "Standing Calf Raise", "calves", "", "machine", "isolation", "isolation", 1,
            "Calf work that benefits from slow, full-range reps.",
            "Full stretch at the bottom · Rise onto the big toe · Pause at the top",
            16,
        ),
        ex(
            "hip-thrust", "Barbell Hip Thrust", "glutes", "hamstrings", "barbell", "hinge", "compound", 2,
            "Direct glute loading with a short range and high tension.",
            "Chin tucked, ribs down · Drive through the heels · Squeeze at the top",
            17,
        ),
        ex(
            "hanging-leg-raise", "Hanging Leg Raise", "core", "forearms", "bodyweight", "core", "isolation", 2,
            "Challenging trunk flexion that also trains grip.",
            "Hang tall · Curl the pelvis · Lower without swinging",
            18,
        ),
        ex(
            "plank", "Plank", "core", "shoulders", "bodyweight", "core", "isolation", 1,
            "Isometric trunk stability.",
            "Glutes and abs braced · Ribs stacked · Breathe steadily",
            19,
        ),
        ex(
            "push-up", "Push-Up", "chest", "triceps,core", "bodyweight", "horizontal_push", "compound", 1,
            "A scalable pressing staple that trains the trunk too.",
            "Hands just outside shoulders · Body in one line · Full lockout",
            20,
        ),
        ex(
            "machine-chest-press", "Machine Chest Press", "chest", "triceps,shoulders", "machine",
            "horizontal_push", "compound", 1,
            "Joint-friendly pressing that is easy to take close to failure.",
            "Handles at mid-chest · Back against the pad · Stop just short of lockout",
            21,
        ),
        ex(
            "incline-barbell-bench", "Incline Barbell Bench", "chest", "shoulders,triceps", "barbell",
            "horizontal_push", "compound", 2,
            "Inclined press biased to the upper chest.",
            "Use a 25–35° bench · Touch below the collarbone · Keep the ribcage down",
            22,
        ),
        ex(
            "treadmill-walk", "Incline Walk", "full_body", "calves", "machine", "carry", "isolation", 1,
            "Low-impact conditioning for the end of a session.",
            "Set 10–12% incline · Relaxed shoulders · Nasal breathing",
            23,
        ),
    )

    private suspend fun seedExercises(db: LifeOsDatabase) {
        db.fitnessDao().insertExercises(exercises())
    }

    private suspend fun seedProgram(db: LifeOsDatabase) {
        val library = exercises().associateBy { it.id }
        val days = listOf(
            Triple(1, "Push", "Chest · shoulders · triceps") to listOf(
                "bench-press" to listOf(3, 8, 10),
                "incline-dumbbell-press" to listOf(3, 8, 10),
                "overhead-press" to listOf(3, 8, 10),
                "lateral-raise" to listOf(3, 12, 15),
                "tricep-pushdown" to listOf(3, 10, 12),
            ),
            Triple(2, "Pull", "Back · biceps · rear delts") to listOf(
                "pull-up" to listOf(4, 6, 8),
                "barbell-row" to listOf(4, 8, 10),
                "lat-pulldown" to listOf(3, 10, 12),
                "face-pull" to listOf(3, 12, 15),
                "biceps-curl" to listOf(3, 10, 12),
            ),
            Triple(3, "Legs", "Quads · hamstrings · calves") to listOf(
                "squat" to listOf(4, 6, 8),
                "romanian-deadlift" to listOf(3, 8, 10),
                "leg-press" to listOf(3, 10, 12),
                "leg-curl" to listOf(3, 12, 15),
                "calf-raise" to listOf(4, 12, 15),
            ),
            Triple(4, "Upper Body", "Chest · back · shoulders · arms") to listOf(
                "bench-press" to listOf(4, 8, 10),
                "barbell-row" to listOf(4, 8, 10),
                "overhead-press" to listOf(3, 10, 12),
                "lat-pulldown" to listOf(3, 10, 12),
                "biceps-curl" to listOf(3, 12, 15),
            ),
            Triple(5, "Lower Body", "Glutes · hamstrings · core") to listOf(
                "romanian-deadlift" to listOf(4, 6, 8),
                "hip-thrust" to listOf(3, 10, 12),
                "leg-extension" to listOf(3, 12, 15),
                "calf-raise" to listOf(4, 12, 15),
                "hanging-leg-raise" to listOf(3, 8, 12),
            ),
        )
        days.forEachIndexed { index, (meta, plan) ->
            val (weekday, name, focus) = meta
            val dayId = db.fitnessDao().insertDay(
                ProgramDayEntity(
                    name = name,
                    focus = focus,
                    weekday = weekday,
                    position = index,
                ),
            )
            db.fitnessDao().insertProgramExercises(
                plan.mapIndexed { position, (exerciseId, prescription) ->
                    val (sets, repsMin, repsMax) = prescription
                    ProgramExerciseEntity(
                        dayId = dayId,
                        exerciseId = exerciseId,
                        sets = sets,
                        repsMin = repsMin,
                        repsMax = repsMax,
                        restSec = 90,
                        position = position,
                    )
                }.filter { library.containsKey(it.exerciseId) },
            )
        }
    }

    // ------------------------------------------------------------------- tasks

    private fun task(
        title: String,
        dueAt: Long?,
        allDay: Boolean,
        now: Long,
        listKey: String = "personal",
        priority: String = "normal",
        notes: String = "",
        done: Boolean = false,
        completedAt: Long? = null,
        sourceServiceId: String? = null,
    ) = TaskEntity(
        title = title,
        notes = notes,
        dueAt = dueAt,
        allDay = allDay,
        isDone = done,
        completedAt = completedAt,
        priority = priority,
        listKey = listKey,
        sourceKey = if (sourceServiceId != null) "companion" else "seed",
        sourceServiceId = sourceServiceId,
        createdAt = now,
        updatedAt = now,
    )

    private suspend fun seedTasks(db: LifeOsDatabase, today: LocalDate, zone: java.time.ZoneId, now: Instant) {
        val nowMillis = now.toEpochMilli()
        fun at(time: String): Long =
            Dates.at(today, LocalTime.parse(time), zone).toEpochMilli()

        val rows = listOf(
            task(
                title = "Review project update",
                dueAt = at("09:00"),
                allDay = false,
                now = nowMillis,
            ),
            task(
                title = "Gym — Upper Body",
                dueAt = at("16:30"),
                allDay = false,
                now = nowMillis,
                listKey = "fitness",
                notes = "Bench · Row · Press · Pulldown · Curls",
                sourceServiceId = "fitness",
            ),
            task(
                title = "Team meeting",
                dueAt = at("18:00"),
                allDay = false,
                now = nowMillis,
                listKey = "work",
                notes = "Google Calendar · 18:00–18:45",
                sourceServiceId = "google",
            ),
            task(
                title = "Book dentist appointment",
                dueAt = Dates.startOfDayMillis(today.plusDays(1), zone),
                allDay = true,
                now = nowMillis,
                listKey = "health",
            ),
            task(
                title = "Send Q4 invoice",
                dueAt = Dates.startOfDayMillis(today.minusDays(1), zone),
                allDay = true,
                now = nowMillis,
                listKey = "work",
                priority = "high",
            ),
            task(
                title = "Plan weekend hike",
                dueAt = Dates.startOfDayMillis(today.plusDays(2), zone),
                allDay = true,
                now = nowMillis,
                listKey = "personal",
            ),
            task(
                title = "Order new running shoes",
                dueAt = null,
                allDay = true,
                now = nowMillis,
                listKey = "personal",
                priority = "low",
            ),
            task(
                title = "Renew gym membership",
                dueAt = Dates.startOfDayMillis(today.plusDays(4), zone),
                allDay = true,
                now = nowMillis,
                listKey = "fitness",
            ),
            task(
                title = "Morning mobility",
                dueAt = at("07:10"),
                allDay = false,
                now = nowMillis,
                listKey = "fitness",
                done = true,
                completedAt = at("07:35"),
            ),
        )
        db.taskDao().insertAll(rows)
    }

    // ----------------------------------------------------------------- expenses

    private suspend fun seedExpenses(db: LifeOsDatabase, today: LocalDate, zone: java.time.ZoneId) {
        val monthStart = Dates.startOfMonth(today)
        fun day(offset: Int, time: String): Long {
            // Offsets 1..9 map to the nine days before today, clamped to the month
            // start so a first run never shows a transaction dated in the future.
            val candidate = today.minusDays((10 - offset).toLong())
            val date = if (candidate.isBefore(monthStart)) monthStart else candidate
            return Dates.at(date, LocalTime.parse(time), zone).toEpochMilli()
        }
        val rows = listOf(
            ExpenseEntity(amountCents = Money.of(725.30), categoryKey = "home", note = "Rent share", occurredAt = day(1, "08:00")),
            ExpenseEntity(amountCents = Money.of(96.40), categoryKey = "groceries", note = "Waitrose weekly shop", occurredAt = day(2, "18:12")),
            ExpenseEntity(amountCents = Money.of(42.80), categoryKey = "eating-out", note = "Dinner with Sam", occurredAt = day(3, "20:40")),
            ExpenseEntity(amountCents = Money.of(58.00), categoryKey = "transport", note = "Monthly travel card", occurredAt = day(3, "07:55")),
            ExpenseEntity(amountCents = Money.of(120.00), categoryKey = "bills", note = "Electricity", occurredAt = day(4, "09:20")),
            ExpenseEntity(amountCents = Money.of(45.00), categoryKey = "health", note = "Pharmacy", occurredAt = day(5, "12:30")),
            ExpenseEntity(amountCents = Money.of(38.90), categoryKey = "fun", note = "Cinema tickets", occurredAt = day(6, "19:15")),
            ExpenseEntity(amountCents = Money.of(68.00), categoryKey = "groceries", note = "Farmers market", occurredAt = day(7, "10:05")),
            ExpenseEntity(amountCents = Money.of(24.50), categoryKey = "eating-out", note = "Coffee & pastries", occurredAt = day(8, "08:45")),
            ExpenseEntity(amountCents = Money.of(30.00), categoryKey = "health", note = "Gym top-up", occurredAt = day(9, "17:20")),
        )
        db.expenseDao().insertAll(rows)
    }

    private suspend fun seedBudgets(db: LifeOsDatabase) {
        db.expenseDao().upsertBudget(BudgetEntity(categoryKey = "all", limitCents = Money.of(2000.00)))
        db.expenseDao().upsertBudget(BudgetEntity(categoryKey = "groceries", limitCents = Money.of(320.00)))
        db.expenseDao().upsertBudget(BudgetEntity(categoryKey = "eating-out", limitCents = Money.of(120.00)))
        db.expenseDao().upsertBudget(BudgetEntity(categoryKey = "transport", limitCents = Money.of(90.00)))
        db.expenseDao().upsertBudget(BudgetEntity(categoryKey = "fun", limitCents = Money.of(80.00)))
    }

    // ----------------------------------------------------------------- shopping

    private suspend fun seedShopping(db: LifeOsDatabase, now: Instant) {
        val base = now.toEpochMilli()
        val rows = listOf(
            ShoppingItemEntity(text = "Milk", quantity = 1, status = "to-buy", createdAt = base - 5_000),
            ShoppingItemEntity(text = "Eggs", quantity = 12, status = "to-buy", createdAt = base - 4_000),
            ShoppingItemEntity(text = "Rice", quantity = 1, status = "to-buy", createdAt = base - 3_000),
            ShoppingItemEntity(text = "Olive oil", quantity = 1, status = "to-buy", createdAt = base - 2_000),
            ShoppingItemEntity(text = "Coffee", quantity = 1, status = "bought", createdAt = base - 1_000),
        )
        db.shoppingDao().insertAll(rows)
    }

    // ---------------------------------------------------------------- portfolio

    private suspend fun seedPortfolio(db: LifeOsDatabase, today: LocalDate, zone: java.time.ZoneId, now: Instant) {
        val holdings = listOf(
            HoldingEntity(
                providerKey = "xtb", symbol = "VWCE", name = "Vanguard FTSE All-World",
                quantity = 120.0, priceCents = Money.of(132.40), dayChangeBp = 68,
            ),
            HoldingEntity(
                providerKey = "xtb", symbol = "AAPL", name = "Apple Inc.",
                quantity = 10.0, priceCents = Money.of(254.25), dayChangeBp = 72,
            ),
            HoldingEntity(
                providerKey = "revolut", symbol = "CASH", name = "Cash balance",
                quantity = 1.0, priceCents = Money.of(1000.00), dayChangeBp = 0,
            ),
            HoldingEntity(
                providerKey = "revolut", symbol = "EUNL", name = "iShares Core MSCI World",
                quantity = 30.0, priceCents = Money.of(120.00), dayChangeBp = 54,
            ),
            HoldingEntity(
                providerKey = "revolut", symbol = "ETH", name = "Ethereum",
                quantity = 0.55, priceCents = Money.of(2326.95), dayChangeBp = -138,
            ),
            HoldingEntity(
                providerKey = "revolut", symbol = "BTC", name = "Bitcoin",
                quantity = 0.0325, priceCents = Money.of(16923.08), dayChangeBp = 102,
            ),
        )
        db.portfolioDao().insertHoldings(holdings)

        val total = holdings.sumOf { Math.round(it.quantity * it.priceCents) }
        val xtb = holdings.filter { it.providerKey == "xtb" }.sumOf { Math.round(it.quantity * it.priceCents) }
        val revolut = total - xtb

        // The 30-day series ends at today's total and starts exactly €567.20 lower,
        // which makes the window delta on the dashboard match the product story.
        val startValue = total - WINDOW_DELTA_CENTS
        val random = Random(seed = 20260101)
        for (index in 0 until 30) {
            val progress = index / 29.0
            val base = startValue + (total - startValue) * progress
            val noise = if (index == 0 || index == 29) {
                0.0
            } else {
                (sin(index * 1.37) * 0.0045) + (cos(index * 0.61) * 0.0032) +
                    random.nextDouble(-0.0018, 0.0018)
            }
            val value = Math.round(base * (1.0 + noise))
            val date = today.minusDays((29 - index).toLong())
            val takenAt = if (index == 29) {
                now.toEpochMilli() - 60_000L
            } else {
                Dates.at(date, LocalTime.of(18, 0), zone).toEpochMilli()
            }
            val xtbShare = if (total == 0L) 0L else Math.round(value.toDouble() * xtb / total)
            db.portfolioDao().insertSnapshot(
                PortfolioSnapshotEntity(
                    takenAt = takenAt,
                    totalCents = value,
                    xtbCents = xtbShare,
                    revolutCents = value - xtbShare,
                    note = "Daily snapshot",
                ),
            )
        }
    }

    private const val WINDOW_DELTA_CENTS = 56_720L // +€567.20 over 30 days

    // ---------------------------------------------------------------- workouts

    private suspend fun seedSessions(db: LifeOsDatabase, today: LocalDate, zone: java.time.ZoneId, now: Instant) {
        // Sessions are seeded against the planned days found by weekday.
        val monday = Dates.startOfWeek(today)
        val schedule = listOf(
            monday to Triple("Push", "Chest · shoulders · triceps", 12_480.0),
            monday.plusDays(1) to Triple("Pull", "Back · biceps · rear delts", 9_860.0),
            monday.plusDays(2) to Triple("Legs", "Quads · hamstrings · calves", 14_240.0),
        )
        schedule.forEach { (date, meta) ->
            val (title, focus, volume) = meta
            val started = Dates.at(date, LocalTime.of(17, 30), zone).toEpochMilli()
            if (started > now.toEpochMilli()) return@forEach
            val weekday = date.dayOfWeek.value
            val day = db.fitnessDao().dayForWeekday(weekday)
            val sessionId = db.fitnessDao().insertSession(
                WorkoutSessionEntity(
                    dayId = day?.id,
                    title = title,
                    focus = focus,
                    startedAt = started,
                    finishedAt = started + 58 * 60_000L,
                    totalSets = 18,
                    totalReps = 168,
                    volumeKg = volume,
                    origin = "seed",
                ),
            )
            val exercises = if (day != null) db.fitnessDao().programExercisesOnce(day.id) else emptyList()
            val sets = ArrayList<WorkoutSetEntity>()
            exercises.forEachIndexed { index, row ->
                val exerciseName = row.exerciseId
                    .split('-')
                    .joinToString(" ") { token -> token.replaceFirstChar { it.uppercase() } }
                for (setIndex in 0 until row.sets) {
                    sets += WorkoutSetEntity(
                        sessionId = sessionId,
                        exerciseId = row.exerciseId,
                        exerciseName = exerciseName,
                        setIndex = setIndex,
                        weightKg = 40.0 + index * 12.5 + setIndex * 2.5,
                        reps = row.repsMin + (setIndex % (row.repsMax - row.repsMin + 1)),
                        completedAt = started + (index * row.sets + setIndex + 1) * 120_000L,
                    )
                }
            }
            if (sets.isNotEmpty()) db.fitnessDao().insertSets(sets)
        }
    }

    // ------------------------------------------------------------------- notes

    private suspend fun seedNotes(db: LifeOsDatabase, now: Instant) {
        val base = now.toEpochMilli()
        db.noteDao().insert(
            NoteEntity(
                title = "LifeOS setup",
                body = "Link the services you already use, then run a manual sync from the Sync tab. " +
                    "Everything stays on-device until you approve a change.",
                pinned = true,
                updatedAt = base - 60_000,
            ),
        )
        db.noteDao().insert(
            NoteEntity(
                title = "Trip planning — Lisbon",
                body = "Flights in March · stay near Alfama · book the food tour · carry the small camera.",
                updatedAt = base - 120_000,
            ),
        )
        db.noteDao().insert(
            NoteEntity(
                title = "Weekly review",
                body = "What moved forward? What is stuck? What is the one thing for next week?",
                updatedAt = base - 180_000,
            ),
        )
    }
}
