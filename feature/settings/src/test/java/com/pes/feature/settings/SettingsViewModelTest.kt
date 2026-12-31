package com.pes.feature.settings

import com.pes.feature.settings.data.SettingsRepository
import com.pes.feature.settings.data.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeSettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = FakeSettingsRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun preferenceUpdatesUiState() = runTest(dispatcher) {
        val viewModel = SettingsViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect { } }
        runCurrent()
        assertTrue(viewModel.uiState.value.usePersianDigits)
        viewModel.setPersianDigits(false)
        runCurrent()
        assertFalse(viewModel.uiState.value.usePersianDigits)
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val mutableSettings = MutableStateFlow(UserSettings())
        override val settings: Flow<UserSettings> = mutableSettings
        override suspend fun setPersianDigits(enabled: Boolean) {
            mutableSettings.value = UserSettings(usePersianDigits = enabled)
        }
    }
}
