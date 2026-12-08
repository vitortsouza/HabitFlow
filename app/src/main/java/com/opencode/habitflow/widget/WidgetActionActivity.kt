package com.opencode.habitflow.widget

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.opencode.habitflow.HabitFlowApp
import com.opencode.habitflow.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WidgetActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
        val toggle = intent.getBooleanExtra(EXTRA_TOGGLE, false)
        if (habitId <= 0L) {
            finish()
            return
        }
        if (toggle) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    (application as HabitFlowApp).repository.toggleToday(habitId)
                }
                runOnUiThread {
                    finish()
                    overridePendingTransition(0, 0)
                }
            }
        } else {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            )
            finish()
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val EXTRA_HABIT_ID = "widgetActionHabitId"
        const val EXTRA_TOGGLE = "widgetActionToggle"
    }
}
