package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeWindowConditionTest {
    @Test
    fun sameDayWindowIncludesStartAndExcludesEnd() {
        val start = LocalTime.of(9, 0)
        val end = LocalTime.of(17, 0)

        assertFalse(TimeWindowCondition.containsTime(LocalTime.of(8, 59), start, end))
        assertTrue(TimeWindowCondition.containsTime(LocalTime.of(9, 0), start, end))
        assertTrue(TimeWindowCondition.containsTime(LocalTime.of(16, 59), start, end))
        assertFalse(TimeWindowCondition.containsTime(LocalTime.of(17, 0), start, end))
    }

    @Test
    fun overnightWindowWrapsPastMidnight() {
        val start = LocalTime.of(22, 0)
        val end = LocalTime.of(7, 0)

        assertTrue(TimeWindowCondition.containsTime(LocalTime.of(22, 0), start, end))
        assertTrue(TimeWindowCondition.containsTime(LocalTime.of(23, 30), start, end))
        assertTrue(TimeWindowCondition.containsTime(LocalTime.of(0, 30), start, end))
        assertTrue(TimeWindowCondition.containsTime(LocalTime.of(6, 59), start, end))
        assertFalse(TimeWindowCondition.containsTime(LocalTime.of(7, 0), start, end))
        assertFalse(TimeWindowCondition.containsTime(LocalTime.of(12, 0), start, end))
    }

    @Test
    fun equalStartAndEndNeverMatches() {
        val time = LocalTime.of(10, 0)

        assertFalse(TimeWindowCondition.containsTime(time, time, time))
    }

    @Test
    fun matchesUsesThePostedTimeInTheLocalZone() {
        val condition = TimeWindowCondition(start = "22:00", end = "07:00")

        assertTrue(condition.matches(notificationAt(LocalTime.of(23, 30))))
        assertFalse(condition.matches(notificationAt(LocalTime.of(12, 0))))
    }

    @Test
    fun invalidTimesNeverMatch() {
        val notification = notificationAt(LocalTime.of(10, 0))

        assertFalse(TimeWindowCondition("9:00", "17:00").matches(notification))
        assertFalse(TimeWindowCondition("09:00", "25:00").matches(notification))
        assertFalse(TimeWindowCondition("24:00", "25:00").matches(notification))
    }

    @Test
    fun validTimeFormatIsStrictHoursAndMinutes() {
        assertTrue(TimeWindowCondition.isValidTime("00:00"))
        assertTrue(TimeWindowCondition.isValidTime("23:59"))
        assertFalse(TimeWindowCondition.isValidTime("24:00"))
        assertFalse(TimeWindowCondition.isValidTime("9:00"))
        assertFalse(TimeWindowCondition.isValidTime("09:60"))
        assertFalse(TimeWindowCondition.isValidTime("09:00:00"))
        assertFalse(TimeWindowCondition.isValidTime(" 09:00"))
    }

    private fun notificationAt(time: LocalTime) = CapturedNotification(
        key = "key",
        packageName = "example.app",
        applicationLabel = "Example",
        title = null,
        text = null,
        postedAtMillis = LocalDate.of(2026, 12, 10)
            .atTime(time)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli(),
        sender = null,
    )
}

