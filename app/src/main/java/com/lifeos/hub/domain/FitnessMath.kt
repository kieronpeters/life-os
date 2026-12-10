package com.lifeos.hub.domain

import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.WorkoutSessionEntity
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** One day column in the weekly training chart. */
data class DayActivity(
    val date: LocalDate,
    val label: String,
    val sessions: Int,
    val volumeKg: Double,
    val planned: Boolean,
    val isToday: Boolean,
) {
    val done: Boolean get() = sessions > 0
}

/** Pure training-week maths used by the fitness screen and the dashboard card. */
object FitnessMath {

    fun weekActivity(
        sessions: List<WorkoutSessionEntity>,
        weekStart: LocalDate,
        today: LocalDate,
        plannedWeekdays: Set<Int>,
        zone: ZoneId,
    ): List<DayActivity> = (0 until 7).map { offset ->
        val date = weekStart.plusDays(offset.toLong())
        val daySessions = sessions.filter { session ->
            Dates.localDate(java.time.Instant.ofEpochMilli(session.startedAt), zone) == date
        }
        DayActivity(
            date = date,
            label = Dates.weekdayShort(date).take(1),
            sessions = daySessions.size,
            volumeKg = daySessions.sumOf { it.volumeKg },
            planned = date.dayOfWeek.value in plannedWeekdays,
            isToday = date == today,
        )
    }

    fun weeklyFraction(completed: Int, target: Int): Float =
        if (target <= 0) 0f else (completed.toDouble() / target.toDouble()).toFloat().coerceIn(0f, 1f)

    fun volumeLabel(kg: Double): String = when {
        kg >= 1000 -> "${formatThousands(kg / 1000.0, 1)}k kg"
        kg <= 0.0 -> "—"
        else -> "${kg.roundToInt()} kg"
    }

    fun volumeShort(kg: Double): String = when {
        kg >= 1000 -> "${formatThousands(kg / 1000.0, 1)}k"
        kg <= 0.0 -> "0"
        else -> kg.roundToInt().toString()
    }

    fun setVolume(weightKg: Double, reps: Int): Double = weightKg * reps

    private fun formatThousands(value: Double, decimals: Int): String {
        val rounded = Math.round(value * 10.0) / 10.0
        return if (decimals == 0 || rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.1f", rounded)
        }
    }

    fun weekLabel(weekStart: LocalDate): String {
        val end = weekStart.plusDays(6)
        return "${Dates.dayMonth(weekStart)} – ${Dates.dayMonth(end)}"
    }
}
