package com.pes.feature.home

import com.pes.core.time.PersianDate
import java.time.DayOfWeek
import java.time.LocalTime

data class HomeUiState(
    val dayOfWeek: DayOfWeek,
    val localTime: LocalTime,
    val persianDate: PersianDate,
    val isClockAvailable: Boolean = true
)
