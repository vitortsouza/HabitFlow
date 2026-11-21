package com.opencode.habitflow

import android.app.Application
import com.opencode.habitflow.data.HabitRepository
import com.opencode.habitflow.util.NotificationHelper
import com.opencode.habitflow.util.SettingsRepository
import com.opencode.habitflow.widget.HabitWidgetProvider

class HabitFlowApp : Application() {

    lateinit var repository: HabitRepository
        private set
    lateinit var settings: SettingsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        repository = HabitRepository(this)
        settings = SettingsRepository(this)
        NotificationHelper.createChannels(this)
        repository.refreshAsync()
        HabitWidgetProvider.refresh(this)
    }

    companion object {
        lateinit var instance: HabitFlowApp
            private set
    }
}
