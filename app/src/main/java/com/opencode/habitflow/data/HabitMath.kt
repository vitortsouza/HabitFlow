package com.opencode.habitflow.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object HabitMath {

    val weekdayShort = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

    fun bitFor(date: LocalDate): Int = 1 shl (date.dayOfWeek.value - 1)

    fun createdDate(habit: Habit): LocalDate =
        Instant.ofEpochMilli(habit.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()

    fun isScheduled(habit: Habit, date: LocalDate): Boolean {
        if (habit.daysOfWeek == 0) return false
        if (date.isBefore(createdDate(habit))) return false
        return (habit.daysOfWeek and bitFor(date)) != 0
    }

    fun isCompleted(habit: Habit, checkIn: CheckIn?): Boolean =
        checkIn != null && checkIn.count >= habit.targetCount

    fun completedOn(habit: Habit, byDate: Map<String, CheckIn>, date: LocalDate): Boolean =
        isCompleted(habit, byDate[date.toString()])

    fun currentStreak(habit: Habit, byDate: Map<String, CheckIn>, today: LocalDate = LocalDate.now()): Int {
        var day = today
        if (isScheduled(habit, day) && !completedOn(habit, byDate, day)) {
            day = day.minusDays(1)
        }
        var streak = 0
        var guard = 0
        while (!day.isBefore(createdDate(habit)) && guard < 4000) {
            if (isScheduled(habit, day)) {
                if (completedOn(habit, byDate, day)) {
                    streak++
                } else {
                    break
                }
            }
            day = day.minusDays(1)
            guard++
        }
        return streak
    }

    fun bestStreak(habit: Habit, byDate: Map<String, CheckIn>, today: LocalDate = LocalDate.now()): Int {
        var day = createdDate(habit)
        var run = 0
        var best = 0
        var guard = 0
        while (!day.isAfter(today) && guard < 4000) {
            if (isScheduled(habit, day)) {
                if (completedOn(habit, byDate, day)) {
                    run++
                    if (run > best) best = run
                } else if (day != today) {
                    run = 0
                }
            }
            day = day.plusDays(1)
            guard++
        }
        return best
    }

    fun completionRate(
        habit: Habit,
        byDate: Map<String, CheckIn>,
        days: Int,
        today: LocalDate = LocalDate.now(),
    ): Float {
        var scheduled = 0
        var done = 0
        for (i in 0 until days) {
            val day = today.minusDays(i.toLong())
            if (!isScheduled(habit, day)) continue
            val completed = completedOn(habit, byDate, day)
            if (day == today && !completed) continue
            scheduled++
            if (completed) done++
        }
        if (scheduled == 0) return 0f
        return done.toFloat() / scheduled.toFloat()
    }

    fun totalCompletions(habit: Habit, allCheckIns: List<CheckIn>): Int =
        allCheckIns.count { it.habitId == habit.id && it.count >= habit.targetCount }

    fun scheduleLabel(habit: Habit): String {
        val mask = habit.daysOfWeek
        return when {
            mask == 127 -> "Todos os dias"
            mask == 31 -> "Dias úteis"
            mask == 96 -> "Fins de semana"
            mask == 0 -> "Sem dias definidos"
            else -> (0 until 7)
                .filter { (mask and (1 shl it)) != 0 }
                .joinToString(" · ") { weekdayShort[it] }
        }
    }
}
