package com.opencode.habitflow.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.opencode.habitflow.HabitFlowApp
import com.opencode.habitflow.R
import com.opencode.habitflow.data.HabitMath
import com.opencode.habitflow.data.TodaySnapshot

class HabitWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        HabitWidgetFactory(applicationContext)
}

private class HabitWidgetFactory(private val context: Context) :
    RemoteViewsService.RemoteViewsFactory {

    private var snapshot = TodaySnapshot(emptyList(), emptyMap())

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        snapshot = runCatching {
            (context.applicationContext as HabitFlowApp).repository.todaySnapshotNow()
        }.getOrElse { TodaySnapshot(emptyList(), emptyMap()) }
    }

    override fun onDestroy() = Unit

    override fun getCount(): Int = snapshot.habits.size

    override fun getViewAt(position: Int): RemoteViews {
        val habit = snapshot.habits[position]
        val checkIn = snapshot.checkIns[habit.id]
        val completed = HabitMath.isCompleted(habit, checkIn)

        val views = RemoteViews(context.packageName, R.layout.widget_habit_item)
        views.setTextViewText(R.id.widget_item_emoji, habit.emoji)
        val progress = if (habit.targetCount > 1) {
            "  ${checkIn?.count ?: 0}/${habit.targetCount}"
        } else {
            ""
        }
        views.setTextViewText(R.id.widget_item_name, habit.name + progress)
        views.setImageViewResource(
            R.id.widget_item_check,
            if (completed) R.drawable.widget_check_done else R.drawable.widget_check_empty,
        )

        val openFillIn = Intent()
            .putExtra(WidgetActionActivity.EXTRA_HABIT_ID, habit.id)
            .putExtra(WidgetActionActivity.EXTRA_TOGGLE, false)
        views.setOnClickFillInIntent(R.id.widget_item, openFillIn)

        val toggleFillIn = Intent()
            .putExtra(WidgetActionActivity.EXTRA_HABIT_ID, habit.id)
            .putExtra(WidgetActionActivity.EXTRA_TOGGLE, true)
        views.setOnClickFillInIntent(R.id.widget_item_check, toggleFillIn)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = snapshot.habits[position].id

    override fun hasStableIds(): Boolean = true
}
