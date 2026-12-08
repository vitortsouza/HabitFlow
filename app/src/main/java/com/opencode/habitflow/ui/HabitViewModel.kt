package com.opencode.habitflow.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.opencode.habitflow.HabitFlowApp
import com.opencode.habitflow.data.AppIcon
import com.opencode.habitflow.data.BadHabit
import com.opencode.habitflow.data.CheckIn
import com.opencode.habitflow.data.Habit
import com.opencode.habitflow.data.HabitMath
import com.opencode.habitflow.data.Relapse
import com.opencode.habitflow.data.Reminder
import com.opencode.habitflow.data.Urge
import com.opencode.habitflow.ui.theme.ThemeMode
import com.opencode.habitflow.util.AppIconChanger
import com.opencode.habitflow.util.AppIconStyle
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val habits: List<Habit> = emptyList(),
    val checkIns: List<CheckIn> = emptyList(),
    val reminders: List<Reminder> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val archivedHabits: List<Habit> = emptyList(),
    val icons: List<AppIcon> = emptyList(),
    val badHabits: List<BadHabit> = emptyList(),
    val relapses: List<Relapse> = emptyList(),
    val urges: List<Urge> = emptyList(),
) {
    fun checkIn(habitId: Long, date: LocalDate = today): CheckIn? =
        checkIns.firstOrNull { it.habitId == habitId && it.date == date.toString() }

    fun byDateFor(habitId: Long): Map<String, CheckIn> =
        checkIns.filter { it.habitId == habitId }.associateBy { it.date }

    fun todayHabits(): List<Habit> = habits.filter { HabitMath.isScheduled(it, today) }

    fun remindersFor(habitId: Long): List<Reminder> =
        reminders.filter { it.habitId == habitId }
            .sortedWith(compareBy({ it.hour }, { it.minute }))

    fun activeBadHabits(): List<BadHabit> = badHabits.filter { !it.archived }

    fun archivedBadHabits(): List<BadHabit> = badHabits.filter { it.archived }

    fun badHabit(id: Long): BadHabit? = badHabits.firstOrNull { it.id == id }

    fun relapsesFor(badHabitId: Long): List<Relapse> =
        relapses.filter { it.badHabitId == badHabitId }
            .sortedByDescending { it.occurredAt }

    fun urgesFor(badHabitId: Long): List<Urge> =
        urges.filter { it.badHabitId == badHabitId }
            .sortedByDescending { it.occurredAt }
}

class HabitViewModel(app: Application) : AndroidViewModel(app) {

    private val repository = (app as HabitFlowApp).repository
    private val settings = (app as HabitFlowApp).settings
    private val appContext = app.applicationContext
    private val todayFlow = MutableStateFlow(LocalDate.now())

    private data class CoreState(
        val habits: List<Habit>,
        val checkIns: List<CheckIn>,
        val reminders: List<Reminder>,
        val archivedHabits: List<Habit>,
        val icons: List<AppIcon>,
    )

    private val coreState = combine(
        repository.habits,
        repository.checkIns,
        repository.reminders,
        repository.archivedHabits,
        repository.icons,
    ) { habits, checkIns, reminders, archived, icons ->
        CoreState(habits, checkIns, reminders, archived, icons)
    }

    val uiState: StateFlow<UiState> = combine(
        coreState,
        repository.badHabits,
        repository.relapses,
        repository.urges,
        todayFlow,
    ) { core, badHabits, relapses, urges, today ->
        UiState(
            habits = core.habits,
            checkIns = core.checkIns,
            reminders = core.reminders,
            today = today,
            archivedHabits = core.archivedHabits,
            icons = core.icons,
            badHabits = badHabits,
            relapses = relapses,
            urges = urges,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    val themeMode: StateFlow<ThemeMode> = settings.themeMode.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ThemeMode.SYSTEM,
    )

    val appIcon: StateFlow<AppIconStyle> = settings.appIcon.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AppIconStyle.LEAF,
    )

    val lockEnabled: StateFlow<Boolean?> = settings.lockEnabled
        .map<Boolean, Boolean?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            settings.appIcon.collect { style ->
                AppIconChanger.ensure(appContext, style)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                val now = LocalDate.now()
                if (now != todayFlow.value) todayFlow.value = now
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setAppIcon(style: AppIconStyle) {
        viewModelScope.launch { settings.setAppIcon(style) }
    }

    fun setLockEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setLockEnabled(enabled) }
    }

    fun addIcon(emoji: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(repository.addIcon(emoji)) }
    }

    fun renameIcon(iconId: Long, emoji: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(repository.renameIcon(iconId, emoji)) }
    }

    fun deleteIcon(iconId: Long) {
        viewModelScope.launch { repository.deleteIcon(iconId) }
    }

    fun saveBadHabit(badHabit: BadHabit, onSaved: (Long) -> Unit) {
        viewModelScope.launch { onSaved(repository.saveBadHabit(badHabit)) }
    }

    fun archiveBadHabit(badHabitId: Long, archived: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.setBadHabitArchived(badHabitId, archived)
            onDone()
        }
    }

    fun deleteBadHabit(badHabitId: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteBadHabit(badHabitId)
            onDone()
        }
    }

    fun registerRelapse(badHabitId: Long, note: String, occurredAt: Long) {
        viewModelScope.launch { repository.registerRelapse(badHabitId, note.trim(), occurredAt) }
    }

    fun updateRelapse(relapse: Relapse, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateRelapse(relapse)
            onDone()
        }
    }

    fun deleteRelapse(relapseId: Long) {
        viewModelScope.launch { repository.deleteRelapse(relapseId) }
    }

    fun registerUrge(badHabitId: Long, note: String) {
        viewModelScope.launch { repository.registerUrge(badHabitId, note.trim()) }
    }

    fun deleteUrge(urgeId: Long) {
        viewModelScope.launch { repository.deleteUrge(urgeId) }
    }

    fun restoreHabit(habitId: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.setArchived(habitId, false)
            onDone()
        }
    }

    fun toggleHabit(habitId: Long) {
        viewModelScope.launch { repository.toggleToday(habitId, todayFlow.value) }
    }

    fun setCount(habitId: Long, count: Int) {
        viewModelScope.launch { repository.setCount(habitId, count, todayFlow.value) }
    }

    fun saveJournal(habitId: Long, note: String, mood: Int) {
        viewModelScope.launch {
            repository.saveJournal(habitId, todayFlow.value, note.trim(), mood)
        }
    }

    fun saveHabit(
        habit: Habit,
        reminderTimes: List<Pair<Int, Int>>,
        onSaved: (Long) -> Unit,
    ) {
        viewModelScope.launch {
            val id = repository.saveHabit(habit, reminderTimes)
            onSaved(id)
        }
    }

    fun archiveHabit(habitId: Long, archived: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.setArchived(habitId, archived)
            onDone()
        }
    }

    fun deleteHabit(habitId: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteHabit(habitId)
            onDone()
        }
    }

    fun moveHabitUp(habitId: Long) { viewModelScope.launch { repository.moveHabitUp(habitId) } }
    fun moveHabitDown(habitId: Long) { viewModelScope.launch { repository.moveHabitDown(habitId) } }
    fun moveHabitToTop(habitId: Long) { viewModelScope.launch { repository.moveHabitToTop(habitId) } }
    fun moveHabitToBottom(habitId: Long) { viewModelScope.launch { repository.moveHabitToBottom(habitId) } }

    fun deleteAllData(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.deleteAllData()
            onDone()
        }
    }

    fun exportBackup(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val json = repository.exportJson()
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Não foi possível abrir o arquivo")
                }
                onResult("Backup exportado com sucesso")
            } catch (t: Throwable) {
                onResult("Falha ao exportar: ${t.message ?: "erro desconhecido"}")
            }
        }
    }

    fun importBackup(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                        reader.readText()
                    } ?: error("Não foi possível abrir o arquivo")
                }
                repository.importJson(text)
                onResult("Backup restaurado com sucesso")
            } catch (t: Throwable) {
                onResult("Falha ao importar: ${t.message ?: "arquivo inválido"}")
            }
        }
    }
}
