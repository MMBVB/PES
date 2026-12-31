package com.pes.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pes.core.time.PersianDate
import com.pes.core.time.TEHRAN_ZONE
import java.time.Clock
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class HomeViewModel : ViewModel() {
    private val clock: Clock = Clock.system(TEHRAN_ZONE)
    private val _uiState = MutableStateFlow(clock.nowState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                _uiState.value = clock.nowState()
            }
        }
    }

    private fun Clock.nowState(): HomeUiState {
        val now = ZonedDateTime.now(this)
        return HomeUiState(dayOfWeek = now.dayOfWeek, localTime = now.toLocalTime(), persianDate = PersianDate.fromGregorian(now.toLocalDate()))
    }
}
