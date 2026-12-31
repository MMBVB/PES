package com.pes.feature.home

import java.time.DayOfWeek
import java.time.LocalTime
import com.pes.core.time.PersianDate
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeUiStateTest {
    @Test
    fun stateKeepsClockValuesImmutableAndExplicit() {
        val state = HomeUiState(dayOfWeek = DayOfWeek.MONDAY, localTime = LocalTime.of(9, 5), persianDate = PersianDate(1404, 1, 1))
        assertEquals(DayOfWeek.MONDAY, state.dayOfWeek)
        assertEquals(LocalTime.of(9, 5), state.localTime)
        assertEquals(PersianDate(1404, 1, 1), state.persianDate)
    }
}
