package com.pes.feature.life.domain

import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class LifeModelsTest {
    private val now = Instant.parse("2027-01-01T10:00:00Z")

    @Test fun areaRejectsBlankTitleAndInvalidColorToken() {
        assertThrows(IllegalArgumentException::class.java) {
            LifeArea("area-1", " ", createdAt = now, updatedAt = now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LifeArea("area-1", "Study", colorKey = "#ffffff", createdAt = now, updatedAt = now)
        }
    }

    @Test fun taskRequiresCompletionTimestampOnlyWhenDone() {
        assertThrows(IllegalArgumentException::class.java) {
            LifeTask("task-1", title = "Read", status = TaskStatus.DONE, createdAt = now, updatedAt = now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LifeTask("task-2", title = "Read", status = TaskStatus.TODO, completedAt = now, createdAt = now, updatedAt = now)
        }
        val completed = LifeTask("task-3", title = "Read", status = TaskStatus.DONE,
            completedAt = now, createdAt = now, updatedAt = now)
        assertEquals(TaskStatus.DONE, completed.status)
    }

    @Test fun eventCannotEndBeforeItStarts() {
        assertThrows(IllegalArgumentException::class.java) {
            LifeEvent("event-1", "Exam", startAt = now, endAt = now.minusSeconds(1),
                createdAt = now, updatedAt = now)
        }
    }

    @Test fun customHabitRequiresValidWeekdaysAndAtLeastOneDay() {
        assertThrows(IllegalArgumentException::class.java) {
            LifeHabit("habit-1", title = "Exercise", frequency = HabitFrequency.CUSTOM,
                weekdays = emptySet(), activeFrom = LocalDate.parse("2027-01-01"),
                createdAt = now, updatedAt = now)
        }
        assertThrows(IllegalArgumentException::class.java) {
            LifeHabit("habit-2", title = "Exercise", frequency = HabitFrequency.CUSTOM,
                weekdays = setOf(0, 8), activeFrom = LocalDate.parse("2027-01-01"),
                createdAt = now, updatedAt = now)
        }
        val habit = LifeHabit("habit-3", title = "Exercise", frequency = HabitFrequency.CUSTOM,
            weekdays = setOf(1, 3, 5), activeFrom = LocalDate.parse("2027-01-01"),
            createdAt = now, updatedAt = now)
        assertEquals(setOf(1, 3, 5), habit.weekdays)
    }

    @Test fun checkInNoteIsBounded() {
        assertThrows(IllegalArgumentException::class.java) {
            HabitCheckIn("check-1", "habit-1", LocalDate.parse("2027-01-01"),
                CheckInValue.COMPLETED, note = "x".repeat(1_001), createdAt = now, updatedAt = now)
        }
    }
}
