package com.pes.core.time

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianCalendarTest {
    @Test fun knownNowruzBoundaries() {
        assertEquals(PersianDate(1404, 1, 1), PersianCalendar.fromGregorian(LocalDate.of(2025, 3, 21)))
        assertEquals(PersianDate(1405, 1, 1), PersianCalendar.fromGregorian(LocalDate.of(2026, 3, 21)))
        assertEquals(LocalDate.of(2025, 3, 21), PersianCalendar.toGregorian(PersianDate(1404, 1, 1)))
    }

    @Test fun roundTripsAcrossGregorianRange() {
        var date = LocalDate.of(1900, 1, 1)
        val end = LocalDate.of(2101, 1, 1)
        while (date.isBefore(end)) {
            assertEquals(date, PersianCalendar.toGregorian(PersianCalendar.fromGregorian(date)))
            date = date.plusDays(1)
        }
    }

    @Test fun monthLengthsAndLeapYearAreConsistent() {
        for (year in 1300..1500) {
            val nextYear = PersianCalendar.toGregorian(PersianDate(year + 1, 1, 1))
            val start = PersianCalendar.toGregorian(PersianDate(year, 1, 1))
            assertTrue(nextYear.toEpochDay() - start.toEpochDay() in 365L..366L)
            assertEquals(if (PersianCalendar.isLeapYear(year)) 30 else 29, PersianDate.daysInMonth(year, 12))
        }
    }

    @Test fun instantUsesTehranCalendarDate() {
        val value = TehranDateTime.from(Instant.parse("2025-03-20T20:45:00Z"))
        assertEquals(PersianDate(1404, 1, 1), value.persianDate)
        assertEquals(0, value.hour)
        assertEquals(15, value.minute)
    }
}
