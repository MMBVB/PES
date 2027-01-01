package com.pes.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.Role
import com.pes.designsystem.theme.PESTheme
import com.pes.feature.life.LifeScreen
import com.pes.feature.life.domain.*
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.runBlocking

class LifeScreenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun lifeAreaCanBeCreatedEditedAndDeletedWithConfirmation() {
        val repository = FakeLifeRepository()
        composeRule.setContent {
            PESTheme {
                LifeScreen(repository = repository, signedIn = true, onLogin = {})
            }
        }

        composeRule.onNodeWithText("حوزه‌ها").performClick()
        composeRule.onNodeWithText("حوزه جدید").performClick()
        composeRule.onNodeWithText("نام حوزه").performTextInput("یادگیری")
        composeRule.onNodeWithText("توضیحات").performTextInput("رشد مهارت‌های فنی")
        composeRule.onNodeWithText("ذخیره").performClick()
        composeRule.waitUntil(5_000) {
            runBlocking { repository.listAreas().any { it.title == "یادگیری" } }
        }
        composeRule.onNodeWithText("یادگیری").assertExists()

        composeRule.onNodeWithContentDescription("ویرایش حوزه").performClick()
        composeRule.onNodeWithText("نام حوزه").performTextClearance()
        composeRule.onNodeWithText("نام حوزه").performTextInput("مهندسی نرم‌افزار")
        composeRule.onNodeWithText("ذخیره").performClick()
        composeRule.waitUntil(5_000) {
            runBlocking { repository.listAreas().any { it.title == "مهندسی نرم‌افزار" } }
        }
        composeRule.onNodeWithText("مهندسی نرم‌افزار").assertExists()

        composeRule.onNodeWithContentDescription("حذف حوزه").performClick()
        composeRule.onNodeWithText("حذف حوزه؟").assertExists()
        composeRule.onNodeWithText("انصراف").performClick()
        composeRule.onNodeWithText("مهندسی نرم‌افزار").assertExists()

        composeRule.onNodeWithContentDescription("حذف حوزه").performClick()
        composeRule.onNodeWithText("حذف").performClick()
        composeRule.waitUntil(5_000) { runBlocking { repository.listAreas().isEmpty() } }
        composeRule.onNodeWithText("مهندسی نرم‌افزار").assertDoesNotExist()
    }

    @Test
    fun taskCanBeCreatedCompletedAndDeletedThroughRepository() {
        val repository = FakeLifeRepository()
        composeRule.setContent {
            PESTheme {
                LifeScreen(repository = repository, signedIn = true, onLogin = {})
            }
        }

        composeRule.onNodeWithText("وظیفه جدید").performClick()
        composeRule.onNodeWithText("عنوان وظیفه").performTextInput("آماده‌سازی PES")
        composeRule.onNodeWithText("ثبت").performClick()

        composeRule.waitUntil(5_000) {
            runBlocking { repository.listTasks().any { it.title == "آماده‌سازی PES" } }
        }
        composeRule.onNodeWithText("آماده‌سازی PES").assertExists()

        composeRule.onNodeWithContentDescription("ویرایش وظیفه").performClick()
        composeRule.onNodeWithText("عنوان وظیفه").performTextClearance()
        composeRule.onNodeWithText("عنوان وظیفه").performTextInput("آماده‌سازی نسخه بعدی PES")
        composeRule.onNodeWithText("ذخیره تغییرات").performClick()
        composeRule.waitUntil(5_000) {
            runBlocking { repository.listTasks().any { it.title == "آماده‌سازی نسخه بعدی PES" } }
        }
        composeRule.onNodeWithText("آماده‌سازی نسخه بعدی PES").assertExists()

        composeRule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)).performClick()
        composeRule.waitUntil(5_000) {
            runBlocking { repository.listTasks().any { it.status == TaskStatus.DONE } }
        }

        composeRule.onNodeWithContentDescription("حذف وظیفه").performClick()
        composeRule.onNodeWithText("حذف وظیفه؟").assertExists()
        composeRule.onNodeWithText("انصراف").performClick()
        composeRule.onNodeWithText("آماده‌سازی نسخه بعدی PES").assertExists()

        composeRule.onNodeWithContentDescription("حذف وظیفه").performClick()
        composeRule.onNodeWithText("حذف").performClick()
        composeRule.waitUntil(5_000) { runBlocking { repository.listTasks().isEmpty() } }
        composeRule.onNodeWithText("آماده‌سازی نسخه بعدی PES").assertDoesNotExist()
    }
}

private class FakeLifeRepository : LifeRepository {
    private val areas = mutableListOf<LifeArea>()
    private val goals = mutableListOf<LifeGoal>()
    private val tasks = mutableListOf<LifeTask>()
    private val events = mutableListOf<LifeEvent>()
    private val habits = mutableListOf<LifeHabit>()
    private val checkIns = mutableListOf<HabitCheckIn>()

    override suspend fun listAreas() = areas.toList()
    override suspend fun saveArea(area: LifeArea): LifeArea {
        areas.removeAll { it.id == area.id }; areas.add(area); return area
    }
    override suspend fun deleteArea(id: String) { areas.removeAll { it.id == id } }

    override suspend fun listGoals(areaId: String?) = goals.filter { areaId == null || it.areaId == areaId }
    override suspend fun saveGoal(goal: LifeGoal): LifeGoal {
        goals.removeAll { it.id == goal.id }; goals.add(goal); return goal
    }
    override suspend fun deleteGoal(id: String) { goals.removeAll { it.id == id } }

    override suspend fun listTasks(areaId: String?, goalId: String?, status: TaskStatus?) =
        tasks.filter {
            (areaId == null || it.areaId == areaId) &&
            (goalId == null || it.goalId == goalId) &&
            (status == null || it.status == status)
        }
    override suspend fun saveTask(task: LifeTask): LifeTask {
        tasks.removeAll { it.id == task.id }; tasks.add(task); return task
    }
    override suspend fun deleteTask(id: String) { tasks.removeAll { it.id == id } }

    override suspend fun listEvents(from: Instant, until: Instant) = events.filter { it.startAt >= from && it.startAt < until }
    override suspend fun saveEvent(event: LifeEvent): LifeEvent {
        events.removeAll { it.id == event.id }; events.add(event); return event
    }
    override suspend fun deleteEvent(id: String) { events.removeAll { it.id == id } }

    override suspend fun listHabits(includeArchived: Boolean) = habits.filter { includeArchived || !it.archived }
    override suspend fun saveHabit(habit: LifeHabit): LifeHabit {
        habits.removeAll { it.id == habit.id }; habits.add(habit); return habit
    }
    override suspend fun deleteHabit(id: String) { habits.removeAll { it.id == id } }

    override suspend fun listCheckIns(habitId: String, from: LocalDate, until: LocalDate) =
        checkIns.filter { it.habitId == habitId && it.date >= from && it.date <= until }
    override suspend fun saveCheckIn(checkIn: HabitCheckIn): HabitCheckIn {
        checkIns.removeAll { it.id == checkIn.id }; checkIns.add(checkIn); return checkIn
    }
    override suspend fun deleteCheckIn(id: String) { checkIns.removeAll { it.id == id } }
}
