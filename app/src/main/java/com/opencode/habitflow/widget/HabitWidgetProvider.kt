package com.opencode.habitflow.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.opencode.habitflow.HabitFlowApp
import com.opencode.habitflow.MainActivity
import com.opencode.habitflow.R
import com.opencode.habitflow.data.HabitMath
import com.opencode.habitflow.data.TodaySnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class HabitWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_CONFIGURATION_CHANGED) {
            refresh(context)
            return
        }
        if (intent.action == ACTION_TOGGLE) {
            val habitId = intent.getLongExtra(EXTRA_HABIT_ID, -1L)
            if (habitId > 0L) {
                val pending = goAsync()
                val app = context.applicationContext as? HabitFlowApp
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        app?.repository?.toggleToday(habitId)
                    } catch (_: Throwable) {
                    } finally {
                        refresh(context)
                        pending.finish()
                    }
                }
                return
            }
        }
        super.onReceive(context, intent)
    }

    companion object {
        const val ACTION_TOGGLE = "com.opencode.habitflow.widget.TOGGLE"
        const val EXTRA_HABIT_ID = "widgetHabitId"

        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun refresh(context: Context) {
            val app = context.applicationContext as? HabitFlowApp ?: return
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, HabitWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            scope.launch {
                try {
                    val snapshot = app.repository.todaySnapshot()
                    ids.forEach { id ->
                        manager.updateAppWidget(id, buildViews(context, snapshot))
                    }
                    manager.notifyAppWidgetViewDataChanged(ids, android.R.id.list)
                } catch (_: Throwable) {
                }
            }
        }

        private fun buildViews(context: Context, snapshot: TodaySnapshot): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_habits)
            val total = snapshot.habits.size
            val done = snapshot.habits.count {
                HabitMath.isCompleted(it, snapshot.checkIns[it.id])
            }
            views.setTextViewText(R.id.widget_count, "$done/$total")

            val openIntent = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_header, openIntent)
            views.setRemoteAdapter(
                android.R.id.list,
                Intent(context, HabitWidgetService::class.java),
            )
            val itemTemplate = PendingIntent.getActivity(
                context,
                1,
                Intent(context, WidgetActionActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
            )
            views.setPendingIntentTemplate(android.R.id.list, itemTemplate)
            views.setEmptyView(android.R.id.list, R.id.widget_empty)
            return views
        }
    }
}
