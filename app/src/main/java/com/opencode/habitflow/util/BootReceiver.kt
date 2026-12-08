package com.opencode.habitflow.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.opencode.habitflow.HabitFlowApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? HabitFlowApp ?: return@launch
                ReminderScheduler.rescheduleAll(context, app.repository.enabledReminders())
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }
    }
}
