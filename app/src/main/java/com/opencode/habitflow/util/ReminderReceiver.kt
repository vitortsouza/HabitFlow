package com.opencode.habitflow.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.opencode.habitflow.HabitFlowApp
import com.opencode.habitflow.data.Reminder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
        val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        val hour = intent.getIntExtra(EXTRA_HOUR, -1)
        val minute = intent.getIntExtra(EXTRA_MINUTE, -1)
        if (habitId <= 0L) return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? HabitFlowApp
                val habit = app?.repository?.habitById(habitId)
                if (habit != null && !habit.archived) {
                    NotificationHelper.showReminder(context, habitId, habit.name, habit.emoji)
                }
                if (reminderId > 0L && hour in 0..23 && minute in 0..59) {
                    ReminderScheduler.schedule(
                        context,
                        Reminder(reminderId, habitId, hour, minute),
                    )
                }
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_HABIT_ID = "habitId"
        const val EXTRA_REMINDER_ID = "reminderId"
        const val EXTRA_HOUR = "hour"
        const val EXTRA_MINUTE = "minute"
    }
}
