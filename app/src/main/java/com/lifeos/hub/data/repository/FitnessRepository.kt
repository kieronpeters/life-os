package com.lifeos.hub.data.repository

import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.ExerciseEntity
import com.lifeos.hub.data.local.FitnessDao
import com.lifeos.hub.data.local.ProgramDayEntity
import com.lifeos.hub.data.local.ProgramExerciseEntity
import com.lifeos.hub.data.local.WorkoutSessionEntity
import com.lifeos.hub.domain.PlannedExercise
import com.lifeos.hub.domain.TodayWorkout
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Training plan and session logging. */
class FitnessRepository(
    private val dao: FitnessDao,
    private val clock: Clock,
) {
    val exercises: Flow<List<ExerciseEntity>> = dao.observeExercises()
    val days: Flow<List<ProgramDayEntity>> = dao.observeDays()
    val recentSessions: Flow<List<WorkoutSessionEntity>> = dao.observeRecentSessions(20)

    fun programExercises(dayId: Long): Flow<List<ProgramExerciseEntity>> =
        dao.observeProgramExercises(dayId)

    fun plannedWeekdays(): Flow<Set<Int>> = days.map { list -> list.map { it.weekday }.toSet() }

    suspend fun todayWorkout(
        date: LocalDate = Dates.localDate(clock.instant(), clock.zone),
    ): TodayWorkout? {
        val weekday = date.dayOfWeek.value
        val day = dao.dayForWeekday(weekday) ?: return null
        val rows = dao.programExercisesOnce(day.id)
        val library = dao.exercisesOnce().associateBy { it.id }
        val planned = rows.mapNotNull { row ->
            val exercise = library[row.exerciseId] ?: return@mapNotNull null
            PlannedExercise(
                exerciseId = row.exerciseId,
                name = exercise.name,
                primaryMuscle = exercise.primaryMuscle,
                equipment = exercise.equipment,
                sets = row.sets,
                repsMin = row.repsMin,
                repsMax = row.repsMax,
                restSec = row.restSec,
                cues = exercise.cues,
            )
        }
        return TodayWorkout(
            dayId = day.id,
            name = day.name,
            focus = day.focus,
            weekday = weekday,
            planned = planned,
        )
    }

    suspend fun startSession(day: TodayWorkout, startedAt: Long = clock.millis()): Long =
        dao.insertSession(
            WorkoutSessionEntity(
                dayId = day.dayId,
                title = day.name,
                focus = day.focus,
                startedAt = startedAt,
            ),
        )

    suspend fun logSet(
        sessionId: Long,
        exerciseId: String,
        exerciseName: String,
        setIndex: Int,
        weightKg: Double,
        reps: Int,
        isWarmup: Boolean = false,
    ) = dao.insertSet(
        com.lifeos.hub.data.local.WorkoutSetEntity(
            sessionId = sessionId,
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            setIndex = setIndex,
            weightKg = weightKg.coerceAtLeast(0.0),
            reps = reps.coerceAtLeast(0),
            isWarmup = isWarmup,
            completedAt = clock.millis(),
        ),
    )

    suspend fun finishSession(sessionId: Long, notes: String = ""): WorkoutSessionEntity? {
        val session = dao.sessionById(sessionId) ?: return null
        val finished = session.copy(
            finishedAt = clock.millis(),
            volumeKg = dao.volumeForSession(sessionId),
            totalReps = dao.repsForSession(sessionId),
            totalSets = dao.setCountForSession(sessionId),
            notes = notes,
        )
        dao.updateSession(finished)
        return finished
    }

    suspend fun activeSessionForToday(): WorkoutSessionEntity? {
        val today = Dates.localDate(clock.instant(), clock.zone)
        val start = Dates.startOfDayMillis(today, clock.zone)
        val end = Dates.startOfDayMillis(today.plusDays(1), clock.zone)
        return dao.sessionsBetween(start, end).lastOrNull { it.finishedAt == null }
    }

    suspend fun weekSessions(weekStart: LocalDate): List<WorkoutSessionEntity> {
        val zone = clock.zone
        val range = Dates.weekRange(weekStart, zone)
        return dao.sessionsBetween(range.first, range.last + 1)
    }

    suspend fun sessionCount(): Int = dao.sessionCount()

    suspend fun loggedSets(sessionId: Long): List<com.lifeos.hub.data.local.WorkoutSetEntity> =
        dao.setsForSession(sessionId)

    suspend fun loggedSetCounts(sessionId: Long): Map<String, Int> =
        dao.setsForSession(sessionId).groupingBy { it.exerciseId }.eachCount()

    /** Recomputes totals for finished sessions whose set count is missing, so a
     * partially logged or imported session still contributes to the weekly chart.
     */
    suspend fun repairSessionTotals(): Int {        var repaired = 0
        dao.sessionsOnce()
            .filter { it.finishedAt != null && it.totalSets == 0 }
            .forEach { session ->
                val sets = dao.setCountForSession(session.id)
                if (sets > 0) {
                    dao.updateSession(
                        session.copy(
                            totalSets = sets,
                            totalReps = dao.repsForSession(session.id),
                            volumeKg = dao.volumeForSession(session.id),
                        ),
                    )
                    repaired++
                }
            }
        return repaired
    }
}
