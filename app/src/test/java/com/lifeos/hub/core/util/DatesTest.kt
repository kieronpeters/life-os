package com.lifeos.hub.core.util

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Test

class DatesTest {

    private val zone = ZoneId.of("Europe/Lisbon")

    @Test
    fun greetingSwitchesOnTheClock() {
        assertThat(Dates.greeting(4)).isEqualTo("Good evening")
        assertThat(Dates.greeting(5)).isEqualTo("Good morning")
        assertThat(Dates.greeting(11)).isEqualTo("Good morning")
        assertThat(Dates.greeting(12)).isEqualTo("Good afternoon")
        assertThat(Dates.greeting(17)).isEqualTo("Good afternoon")
        assertThat(Dates.greeting(18)).isEqualTo("Good evening")
        assertThat(Dates.greeting(23)).isEqualTo("Good evening")
    }

    @Test
    fun relativeDayLabelsCoverWeekAndYearBoundaries() {
        val today = LocalDate.of(2026, 12, 10)
        assertThat(Dates.relativeDayLabel(LocalDate.of(2026, 12, 10), today)).isEqualTo("Today")
        assertThat(Dates.relativeDayLabel(LocalDate.of(2026, 12, 11), today)).isEqualTo("Tomorrow")
        assertThat(Dates.relativeDayLabel(LocalDate.of(2026, 12, 9), today)).isEqualTo("Yesterday")
        assertThat(Dates.relativeDayLabel(LocalDate.of(2026, 12, 14), today)).isEqualTo("Mon 14 Dec")
        assertThat(Dates.relativeDayLabel(LocalDate.of(2027, 1, 4), today)).contains("2027")
    }

    @Test
    fun weeksStartOnMonday() {
        val thursday = LocalDate.of(2026, 12, 10)
        assertThat(Dates.startOfWeek(thursday)).isEqualTo(LocalDate.of(2026, 12, 7))
        assertThat(Dates.startOfWeek(LocalDate.of(2026, 12, 7))).isEqualTo(LocalDate.of(2026, 12, 7))
        val range = Dates.weekRange(LocalDate.of(2026, 12, 7), zone)
        val span = range.last + 1 - range.first
        assertThat(span).isEqualTo(7L * 24 * 60 * 60 * 1000)
    }

    @Test
    fun monthRangeStartsAtTheFirstInstantOfTheMonth() {
        val range = Dates.monthRange(LocalDate.of(2026, 12, 10), zone)
        val first = Instant.ofEpochMilli(range.first).atZone(zone)
        val lastExclusive = Instant.ofEpochMilli(range.last + 1).atZone(zone)
        assertThat(first.toLocalDate()).isEqualTo(LocalDate.of(2026, 12, 1))
        assertThat(first.toLocalTime()).isEqualTo(LocalTime.MIDNIGHT)
        assertThat(lastExclusive.toLocalDate()).isEqualTo(LocalDate.of(2027, 1, 1))
    }

    @Test
    fun timedAndAllDayLabelsDiffer() {
        val now = Dates.at(LocalDate.of(2026, 12, 10), LocalTime.of(8, 0), zone)
        val timed = Dates.at(LocalDate.of(2026, 12, 10), LocalTime.of(16, 30), zone).toEpochMilli()
        val allDay = Dates.startOfDayMillis(LocalDate.of(2026, 12, 11), zone)
        assertThat(Dates.dueLabel(timed, allDay = false, now = now, zone = zone)).isEqualTo("16:30")
        assertThat(Dates.dueLabel(allDay, allDay = true, now = now, zone = zone)).isEqualTo("Tomorrow")
        assertThat(Dates.dueLabel(null, allDay = true, now = now, zone = zone)).isNull()
    }

    @Test
    fun dayRangesAreHalfOpen() {
        val today = LocalDate.of(2026, 12, 10)
        val range = Dates.dayRange(today, zone)
        assertThat(Instant.ofEpochMilli(range.first).atZone(zone).toLocalDate()).isEqualTo(today)
        val end = Instant.ofEpochMilli(range.last + 1).atZone(zone)
        assertThat(end.toLocalDate()).isEqualTo(today.plusDays(1))
        assertThat(end.toLocalTime()).isEqualTo(LocalTime.MIDNIGHT)
    }

    @Test
    fun timeLabelsUseTwentyFourHourClock() {
        val instant = Dates.at(LocalDate.of(2026, 12, 10), LocalTime.of(16, 5), zone)
        assertThat(Dates.timeLabel(instant, zone)).isEqualTo("16:05")
    }
}
