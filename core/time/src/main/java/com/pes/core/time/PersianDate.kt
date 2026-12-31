package com.pes.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** A date-only value in the Solar Hijri calendar. */
data class PersianDate(val year: Int, val month: Int, val day: Int) {
    init {
        require(month in 1..12) { "Persian month must be 1..12" }
        require(day in 1..daysInMonth(year, month)) { "Invalid Persian day" }
    }

    companion object {
        fun fromGregorian(date: LocalDate): PersianDate = PersianCalendar.fromGregorian(date)
        fun today(clockInstant: Instant, zoneId: ZoneId = TEHRAN_ZONE): PersianDate =
            fromGregorian(clockInstant.atZone(zoneId).toLocalDate())
        fun daysInMonth(year: Int, month: Int): Int = when (month) {
            in 1..6 -> 31
            in 7..11 -> 30
            12 -> if (PersianCalendar.isLeapYear(year)) 30 else 29
            else -> throw IllegalArgumentException("Persian month must be 1..12")
        }
    }
}

/** Arithmetic Solar Hijri conversion based on the published Jalaali break-year algorithm. */
object PersianCalendar {
    private val breaks = intArrayOf(-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178)

    fun fromGregorian(date: LocalDate): PersianDate {
        var jy = date.year - 621
        val result = jalCal(jy)
        val marchStart = LocalDate.of(result.gregorianYear, 3, result.marchDay)
        var dayOfYear = (date.toEpochDay() - marchStart.toEpochDay()).toInt()
        if (dayOfYear >= 0) {
            if (dayOfYear <= 185) return PersianDate(jy, dayOfYear / 31 + 1, dayOfYear % 31 + 1)
            dayOfYear -= 186
        } else {
            jy -= 1
            dayOfYear += 179
            if (result.leap == 1) dayOfYear += 1
        }
        return PersianDate(jy, 7 + dayOfYear / 30, dayOfYear % 30 + 1)
    }

    fun toGregorian(date: PersianDate): LocalDate {
        val result = jalCal(date.year)
        val offset = (date.month - 1) * 31 - (date.month / 7) * (date.month - 7) + date.day - 1
        return LocalDate.of(result.gregorianYear, 3, result.marchDay).plusDays(offset.toLong())
    }

    fun isLeapYear(year: Int): Boolean = jalCal(year).leap == 0

    private data class JalCalResult(val leap: Int, val gregorianYear: Int, val marchDay: Int)

    private fun jalCal(jy: Int): JalCalResult {
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0
        for (i in 1 until breaks.size) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
        }
        var n = jy - jp
        leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) leapJ += 1
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
        var leap = mod(mod(n + 1, 33) - 1, 4)
        if (leap == -1) leap = 4
        return JalCalResult(leap, gy, march)
    }

    private fun div(a: Int, b: Int): Int = Math.floorDiv(a, b)
    private fun mod(a: Int, b: Int): Int = Math.floorMod(a, b)
}

const val TEHRAN_ZONE_ID: String = "Asia/Tehran"
val TEHRAN_ZONE: ZoneId = ZoneId.of(TEHRAN_ZONE_ID)

data class TehranDateTime(val instant: Instant, val zoned: ZonedDateTime, val persianDate: PersianDate) {
    val hour: Int get() = zoned.hour
    val minute: Int get() = zoned.minute
    val dayOfWeek: Int get() = zoned.dayOfWeek.value

    companion object {
        fun from(instant: Instant): TehranDateTime {
            val zoned = instant.atZone(TEHRAN_ZONE)
            return TehranDateTime(instant, zoned, PersianDate.fromGregorian(zoned.toLocalDate()))
        }
    }
}
