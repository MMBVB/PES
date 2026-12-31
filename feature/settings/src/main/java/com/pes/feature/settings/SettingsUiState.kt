package com.pes.feature.settings

data class SettingsUiState(
    val usePersianDigits: Boolean = true,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val canEdit: Boolean = false
)
