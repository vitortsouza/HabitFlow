package com.opencode.habitflow.data

data class DurationParts(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val seconds: Long,
)

object BadHabitMath {
    const val DAY_MILLIS = 86_400_000L
    private const val HOUR_MILLIS = 3_600_000L
    private const val MINUTE_MILLIS = 60_000L

    fun anchor(badHabit: BadHabit, relapses: List<Relapse>): Long {
        val lastRelapse = relapses.maxOfOrNull { it.occurredAt } ?: Long.MIN_VALUE
        return maxOf(badHabit.startedAt, lastRelapse)
    }

    fun currentMillis(
        badHabit: BadHabit,
        relapses: List<Relapse>,
        now: Long = System.currentTimeMillis(),
    ): Long = (now - anchor(badHabit, relapses)).coerceAtLeast(0L)

    fun currentDays(
        badHabit: BadHabit,
        relapses: List<Relapse>,
        now: Long = System.currentTimeMillis(),
    ): Int = (currentMillis(badHabit, relapses, now) / DAY_MILLIS).toInt()

    fun attempts(relapses: List<Relapse>): Int = relapses.size + 1

    fun bestDays(
        badHabit: BadHabit,
        relapses: List<Relapse>,
        now: Long = System.currentTimeMillis(),
    ): Int = maxOf(
        currentDays(badHabit, relapses, now),
        relapses.maxOfOrNull { it.streakDays } ?: 0,
    )

    fun goalDays(
        badHabit: BadHabit,
        relapses: List<Relapse>,
        now: Long = System.currentTimeMillis(),
    ): Int {
        badHabit.goalDays?.let { return it.coerceAtLeast(1) }
        val days = currentDays(badHabit, relapses, now)
        return AUTO_MILESTONES.firstOrNull { it > days } ?: days.coerceAtLeast(1)
    }

    fun progress(
        badHabit: BadHabit,
        relapses: List<Relapse>,
        now: Long = System.currentTimeMillis(),
    ): Float {
        val goal = goalDays(badHabit, relapses, now)
        val current = currentMillis(badHabit, relapses, now)
        return (current.toDouble() / (goal * DAY_MILLIS).toDouble()).toFloat().coerceIn(0f, 1f)
    }

    fun split(millis: Long): DurationParts {
        val total = millis.coerceAtLeast(0L)
        val days = total / DAY_MILLIS
        val hours = (total % DAY_MILLIS) / HOUR_MILLIS
        val minutes = (total % HOUR_MILLIS) / MINUTE_MILLIS
        val seconds = (total % MINUTE_MILLIS) / 1000L
        return DurationParts(days, hours, minutes, seconds)
    }
}
