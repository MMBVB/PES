package com.pes.feature.life.domain

import java.time.Instant
import java.time.LocalDate

/**
 * P5 Life OS domain contracts. These are user-owned records; timestamps are instants,
 * while due dates and event dates are calendar dates with no implicit timezone.
 */
enum class LifeAreaStatus { ACTIVE, PAUSED, ARCHIVED }
enum class GoalStatus { ACTIVE, COMPLETED, PAUSED, ARCHIVED }
enum class TaskStatus { TODO, IN_PROGRESS, DONE, CANCELLED }
enum class TaskPriority { LOW, NORMAL, HIGH, URGENT }
enum class HabitFrequency { DAILY, WEEKLY, CUSTOM }
enum class CheckInValue { COMPLETED, SKIPPED, MISSED }

data class LifeArea(
    val id: String,
    val title: String,
    val description: String = "",
    val colorKey: String? = null,
    val status: LifeAreaStatus = LifeAreaStatus.ACTIVE,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    init {
        require(id.isNotBlank())
        require(title.isNotBlank() && title.length <= 80)
        require(description.length <= 1_000)
        require(colorKey == null || colorKey.matches(Regex("[a-z0-9_-]{1,32}")))
    }
}

data class LifeGoal(
    val id: String,
    val areaId: String,
    val title: String,
    val description: String = "",
    val targetDate: LocalDate? = null,
    val status: GoalStatus = GoalStatus.ACTIVE,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    init {
        require(id.isNotBlank() && areaId.isNotBlank())
        require(title.isNotBlank() && title.length <= 120)
        require(description.length <= 2_000)
    }
}

data class LifeTask(
    val id: String,
    val areaId: String? = null,
    val goalId: String? = null,
    val title: String,
    val notes: String = "",
    val dueDate: LocalDate? = null,
    val status: TaskStatus = TaskStatus.TODO,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val createdAt: Instant,
    val updatedAt: Instant,
    val completedAt: Instant? = null
) {
    init {
        require(id.isNotBlank())
        require(areaId == null || areaId.isNotBlank())
        require(goalId == null || goalId.isNotBlank())
        require(title.isNotBlank() && title.length <= 160)
        require(notes.length <= 4_000)
        require((status == TaskStatus.DONE) == (completedAt != null))
    }
}

data class LifeEvent(
    val id: String,
    val title: String,
    val description: String = "",
    val startAt: Instant,
    val endAt: Instant? = null,
    val areaId: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    init {
        require(id.isNotBlank())
        require(title.isNotBlank() && title.length <= 160)
        require(description.length <= 2_000)
        require(endAt == null || endAt >= startAt)
    }
}

data class LifeHabit(
    val id: String,
    val areaId: String? = null,
    val title: String,
    val description: String = "",
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    /** ISO weekday numbers (1=Monday..7=Sunday), used only for CUSTOM frequency. */
    val weekdays: Set<Int> = emptySet(),
    val activeFrom: LocalDate,
    val activeUntil: LocalDate? = null,
    val archived: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant
) {
    init {
        require(id.isNotBlank())
        require(areaId == null || areaId.isNotBlank())
        require(title.isNotBlank() && title.length <= 120)
        require(description.length <= 1_000)
        require(weekdays.all { it in 1..7 })
        require((frequency == HabitFrequency.CUSTOM) == weekdays.isNotEmpty())
        require(activeUntil == null || activeUntil >= activeFrom)
    }
}

data class HabitCheckIn(
    val id: String,
    val habitId: String,
    val date: LocalDate,
    val value: CheckInValue,
    val note: String = "",
    val createdAt: Instant,
    val updatedAt: Instant
) {
    init {
        require(id.isNotBlank() && habitId.isNotBlank())
        require(note.length <= 1_000)
    }
}

/** Backend-backed repository contract; implementations must enforce owner scoping server-side. */
interface LifeRepository {
    suspend fun listAreas(): List<LifeArea>
    suspend fun saveArea(area: LifeArea): LifeArea
    suspend fun deleteArea(id: String)

    suspend fun listGoals(areaId: String? = null): List<LifeGoal>
    suspend fun saveGoal(goal: LifeGoal): LifeGoal
    suspend fun deleteGoal(id: String)

    suspend fun listTasks(areaId: String? = null, goalId: String? = null, status: TaskStatus? = null): List<LifeTask>
    suspend fun saveTask(task: LifeTask): LifeTask
    suspend fun deleteTask(id: String)

    suspend fun listEvents(from: Instant, until: Instant): List<LifeEvent>
    suspend fun saveEvent(event: LifeEvent): LifeEvent
    suspend fun deleteEvent(id: String)

    suspend fun listHabits(includeArchived: Boolean = false): List<LifeHabit>
    suspend fun saveHabit(habit: LifeHabit): LifeHabit
    suspend fun deleteHabit(id: String)

    suspend fun listCheckIns(habitId: String, from: LocalDate, until: LocalDate): List<HabitCheckIn>
    suspend fun saveCheckIn(checkIn: HabitCheckIn): HabitCheckIn
    suspend fun deleteCheckIn(id: String)
}
