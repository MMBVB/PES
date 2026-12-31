package com.pes.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pes.feature.settings.data.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

class SettingsViewModel(
    private val repository: SettingsRepository
) : ViewModel() {
    private val writeError = MutableStateFlow<String?>(null)

    val uiState = combine(repository.settings, writeError) { preferences, error ->
        SettingsUiState(
            usePersianDigits = preferences.usePersianDigits,
            isLoading = false,
            errorMessage = error,
            canEdit = true
        )
    }
        .catch { emit(SettingsUiState(isLoading = false, errorMessage = "بارگذاری تنظیمات انجام نشد.", canEdit = false)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setPersianDigits(enabled: Boolean) {
        viewModelScope.launch {
            try {
                repository.setPersianDigits(enabled)
                writeError.value = null
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                writeError.value = "ذخیره تنظیمات انجام نشد."
            }
        }
    }

    companion object {
        fun factory(repository: SettingsRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    require(modelClass.isAssignableFrom(SettingsViewModel::class.java))
                    return SettingsViewModel(repository) as T
                }
            }
    }
}
