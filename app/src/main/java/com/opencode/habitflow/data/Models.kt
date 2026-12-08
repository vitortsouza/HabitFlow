package com.opencode.habitflow.data

data class Habit(
    val id: Long = 0L,
    val name: String,
    val emoji: String,
    val color: Int,
    val targetCount: Int = 1,
    val daysOfWeek: Int = 127,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val archived: Boolean = false,
    val order: Long = 0L,
)

data class CheckIn(
    val id: Long = 0L,
    val habitId: Long,
    val date: String,
    val count: Int = 0,
    val note: String = "",
    val mood: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class Reminder(
    val id: Long = 0L,
    val habitId: Long,
    val hour: Int,
    val minute: Int,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class TodaySnapshot(
    val habits: List<Habit>,
    val checkIns: Map<Long, CheckIn>,
)

data class AppIcon(
    val id: Long = 0L,
    val emoji: String,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

data class BadHabit(
    val id: Long = 0L,
    val name: String,
    val emoji: String,
    val color: Int,
    val startedAt: Long = System.currentTimeMillis(),
    val goalDays: Int? = null,
    val archived: Boolean = false,
    val note: String = "",
    val reason: String = "",
    val order: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class Relapse(
    val id: Long = 0L,
    val badHabitId: Long,
    val occurredAt: Long,
    val streakDays: Int,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class Urge(
    val id: Long = 0L,
    val badHabitId: Long,
    val occurredAt: Long = System.currentTimeMillis(),
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)
