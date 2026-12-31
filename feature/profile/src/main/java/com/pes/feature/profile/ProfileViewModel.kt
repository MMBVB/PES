package com.pes.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pes.feature.profile.data.ProfileRepository
import com.pes.feature.profile.data.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val profile: UserProfile = UserProfile(),
    val nameDraft: String = "",
    val aboutDraft: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false
)

class ProfileViewModel(private val repository: ProfileRepository) : ViewModel() {
    private val drafts = MutableStateFlow<Pair<String?, String?>>(null to null)
    private val saving = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)
    private val saved = MutableStateFlow(false)
    val uiState = combine(repository.profile, drafts, saving, error, saved) { profile, draft, isSaving, message, wasSaved ->
        ProfileUiState(profile, draft.first ?: profile.displayName, draft.second ?: profile.about, false, isSaving, message, wasSaved)
    }.catch { emit(ProfileUiState(isLoading = false, error = "بارگذاری پروفایل انجام نشد.")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun updateName(value: String) { drafts.value = value to drafts.value.second; saved.value = false; error.value = null }
    fun updateAbout(value: String) { drafts.value = drafts.value.first to value; saved.value = false; error.value = null }

    fun save() {
        val state = uiState.value
        val currentDraft = drafts.value
        val name = (currentDraft.first ?: state.profile.displayName).trim()
        val about = (currentDraft.second ?: state.profile.about).trim()
        if (name.isBlank() || saving.value) {
            if (name.isBlank()) error.value = "نام نمایشی را وارد کن."
            return
        }
        viewModelScope.launch {
            saving.value = true
            error.value = null
            try {
                repository.save(name, about)
                drafts.value = name to about
                saved.value = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error.value = "ذخیره پروفایل انجام نشد. دوباره تلاش کن."
            } finally { saving.value = false }
        }
    }

    companion object {
        fun factory(repository: ProfileRepository): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(ProfileViewModel::class.java))
                return ProfileViewModel(repository) as T
            }
        }
    }
}
