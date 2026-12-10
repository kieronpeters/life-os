package com.lifeos.hub.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * All date maths for LifeOS, written as pure functions with an explicit zone so
 * behaviour is identical in tests and on device.
 */
object Dates {

    fun zone(clock: java.time.Clock): ZoneId = clock.zone

    fun localDate(instant: Instant, zone: ZoneId): LocalDate = instant.atZone(zone).toLocalDate()

    fun localTime(instant: Instant, zone: ZoneId): LocalTime = instant.atZone(zone).toLocalTime()

    fun startOfDay(date: LocalDate, zone: ZoneId): Instant =
        date.atStartOfDay(zone).toInstant()

    fun endOfDay(date: LocalDate, zone: ZoneId): Instant =
        date.plusDays(1).atStartOfDay(zone).toInstant()

    fun dayRange(date: LocalDate, zone: ZoneId): LongRange =
        startOfDay(date, zone).toEpochMilli() until endOfDay(date, zone).toEpochMilli()

    fun at(date: LocalDate, time: LocalTime, zone: ZoneId): Instant =
        date.atTime(time).atZone(zone).toInstant()

    fun today(zone: ZoneId): LocalDate = LocalDate.now(zone)

    fun startOfWeek(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun startOfMonth(date: LocalDate): LocalDate = date.withDayOfMonth(1)

    fun weekRange(weekStart: LocalDate, zone: ZoneId): LongRange =
        startOfDay(weekStart, zone).toEpochMilli() until
            startOfDay(weekStart.plusDays(7), zone).toEpochMilli()

    fun monthRange(date: LocalDate, zone: ZoneId): LongRange =
        startOfDay(startOfMonth(date), zone).toEpochMilli() until
            startOfDay(startOfMonth(date).plusMonths(1), zone).toEpochMilli()

    /** "Good morning" before noon, "Good afternoon" until 18:00, evening after. */
    fun greeting(hour: Int): String = when {
        hour < 5 -> "Good evening"
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }

    fun greeting(instant: Instant, zone: ZoneId): String = greeting(instant.atZone(zone).hour)

    fun timeLabel(instant: Instant, zone: ZoneId): String =
        instant.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))

    fun weekdayShort(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))

    fun dayMonth(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

    fun fullDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

    /** "Today", "Tomorrow", "Yesterday", else "Mon 15 Dec". */
    fun relativeDayLabel(date: LocalDate, reference: LocalDate): String = when {
        date == reference -> "Today"
        date == reference.plusDays(1) -> "Tomorrow"
        date == reference.minusDays(1) -> "Yesterday"
        date.year == reference.year -> date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
        else -> date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
    }

    /** Compact label for task rows: "16:30" when timed, else "Today"/date. */
    fun dueLabel(dueAt: Long?, allDay: Boolean, now: Instant, zone: ZoneId): String? {
        if (dueAt == null) return null
        val date = localDate(Instant.ofEpochMilli(dueAt), zone)
        val today = localDate(now, zone)
        val day = relativeDayLabel(date, today)
        return if (allDay) day else "${timeLabel(Instant.ofEpochMilli(dueAt), zone)}"
    }

    fun minuteOfDay(instant: Instant, zone: ZoneId): Int {
        val time = localTime(instant, zone)
        return time.hour * 60 + time.minute
    }

    fun startOfDayMillis(date: LocalDate, zone: ZoneId): Long = startOfDay(date, zone).toEpochMilli()

    fun localDateTime(instant: Instant, zone: ZoneId): LocalDateTime = instant.atZone(zone).toLocalDateTime()

    fun isSameDay(a: Instant, b: Instant, zone: ZoneId): Boolean =
        localDate(a, zone) == localDate(b, zone)
}
