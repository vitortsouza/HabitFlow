package com.opencode.habitflow.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.opencode.habitflow.util.ReminderScheduler
import com.opencode.habitflow.widget.HabitWidgetProvider
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class HabitRepository(private val context: Context) {

    private val appContext = context.applicationContext
    private val helper = HabitDbHelper(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _habits = MutableStateFlow<List<Habit>>(emptyList())
    val habits: StateFlow<List<Habit>> = _habits.asStateFlow()

    private val _checkIns = MutableStateFlow<List<CheckIn>>(emptyList())
    val checkIns: StateFlow<List<CheckIn>> = _checkIns.asStateFlow()

    private val _reminders = MutableStateFlow<List<Reminder>>(emptyList())
    val reminders: StateFlow<List<Reminder>> = _reminders.asStateFlow()

    private val _archivedHabits = MutableStateFlow<List<Habit>>(emptyList())
    val archivedHabits: StateFlow<List<Habit>> = _archivedHabits.asStateFlow()

    private val _icons = MutableStateFlow<List<AppIcon>>(emptyList())
    val icons: StateFlow<List<AppIcon>> = _icons.asStateFlow()

    private val _badHabits = MutableStateFlow<List<BadHabit>>(emptyList())
    val badHabits: StateFlow<List<BadHabit>> = _badHabits.asStateFlow()

    private val _relapses = MutableStateFlow<List<Relapse>>(emptyList())
    val relapses: StateFlow<List<Relapse>> = _relapses.asStateFlow()

    private val _urges = MutableStateFlow<List<Urge>>(emptyList())
    val urges: StateFlow<List<Urge>> = _urges.asStateFlow()

    init {
        scope.launch { reloadNow() }
    }

    fun refreshAsync() {
        scope.launch { reloadNow() }
    }

    suspend fun reload() = withContext(Dispatchers.IO) { reloadNow() }

    private fun reloadNow() {
        _habits.value = readHabits(includeArchived = false)
        _archivedHabits.value = readHabits(includeArchived = true).filter { it.archived }
        _checkIns.value = readCheckIns()
        _reminders.value = readReminders()
        _icons.value = readIcons()
        _badHabits.value = readBadHabits()
        _relapses.value = readRelapses()
        _urges.value = readUrges()
    }

    suspend fun saveHabit(habit: Habit, reminderTimes: List<Pair<Int, Int>>): Long =
        withContext(Dispatchers.IO) {
            val db = helper.writableDatabase
            var id = habit.id
            val now = System.currentTimeMillis()
            val toSave = if (id == 0L && habit.order == 0L) {
                val max = db.rawQuery("SELECT COALESCE(MAX(sortOrder), -1) FROM habits", null).use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }
                habit.copy(order = max + 1, updatedAt = now)
            } else {
                habit.copy(updatedAt = now)
            }
            db.beginTransaction()
            try {
                if (id == 0L) {
                    id = db.insertOrThrow("habits", null, HabitDbHelper.habitValues(toSave))
                } else {
                    db.update("habits", HabitDbHelper.habitValues(toSave), "id=?", arrayOf(id.toString()))
                }
                db.delete("reminders", "habitId=?", arrayOf(id.toString()))
                reminderTimes.distinct().forEach { (hour, minute) ->
                    val values = ContentValues().apply {
                        put("habitId", id)
                        put("hour", hour)
                        put("minute", minute)
                        put("enabled", 1)
                    }
                    db.insertOrThrow("reminders", null, values)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            reloadNow()
            ReminderScheduler.rescheduleAll(appContext, readEnabledReminders())
            HabitWidgetProvider.refresh(appContext)
            id
        }

    suspend fun setArchived(habitId: Long, archived: Boolean) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply { put("archived", if (archived) 1 else 0) }
        helper.writableDatabase.update("habits", values, "id=?", arrayOf(habitId.toString()))
        if (archived) {
            readRemindersForHabit(habitId).forEach { ReminderScheduler.cancel(appContext, it.id) }
        } else {
            ReminderScheduler.rescheduleAll(appContext, readEnabledReminders())
        }
        reloadNow()
        HabitWidgetProvider.refresh(appContext)
    }

    suspend fun deleteHabit(habitId: Long) = withContext(Dispatchers.IO) {
        readRemindersForHabit(habitId).forEach { ReminderScheduler.cancel(appContext, it.id) }
        val db = helper.writableDatabase
        // tombstones for related items
        readCheckIns().filter { it.habitId == habitId }.forEach { recordTombstone(db, "check_ins", it.id) }
        readRemindersForHabit(habitId).forEach { recordTombstone(db, "reminders", it.id) }
        recordTombstone(db, "habits", habitId)
        db.delete("habits", "id=?", arrayOf(habitId.toString()))
        reloadNow()
        HabitWidgetProvider.refresh(appContext)
    }

    suspend fun toggleToday(habitId: Long, date: LocalDate = LocalDate.now()) =
        withContext(Dispatchers.IO) {
            val habit = readHabit(habitId) ?: return@withContext
            val existing = readCheckIn(habitId, date.toString())
            val done = existing != null && existing.count >= habit.targetCount
            val newCount = if (done) 0 else habit.targetCount
            writeCheckIn(
                CheckIn(
                    id = existing?.id ?: 0L,
                    habitId = habitId,
                    date = date.toString(),
                    count = newCount,
                    note = existing?.note.orEmpty(),
                    mood = existing?.mood ?: 0,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            reloadNow()
            HabitWidgetProvider.refresh(appContext)
        }

    suspend fun setCount(habitId: Long, count: Int, date: LocalDate = LocalDate.now()) =
        withContext(Dispatchers.IO) {
            val habit = readHabit(habitId) ?: return@withContext
            val existing = readCheckIn(habitId, date.toString())
            val clamped = count.coerceIn(0, habit.targetCount)
            writeCheckIn(
                CheckIn(
                    id = existing?.id ?: 0L,
                    habitId = habitId,
                    date = date.toString(),
                    count = clamped,
                    note = existing?.note.orEmpty(),
                    mood = existing?.mood ?: 0,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            reloadNow()
            HabitWidgetProvider.refresh(appContext)
        }

    suspend fun saveJournal(habitId: Long, date: LocalDate, note: String, mood: Int) =
        withContext(Dispatchers.IO) {
            val existing = readCheckIn(habitId, date.toString())
            writeCheckIn(
                CheckIn(
                    id = existing?.id ?: 0L,
                    habitId = habitId,
                    date = date.toString(),
                    count = existing?.count ?: 0,
                    note = note,
                    mood = mood,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            reloadNow()
            HabitWidgetProvider.refresh(appContext)
        }

    suspend fun deleteAllData() = withContext(Dispatchers.IO) {
        readReminders().forEach { ReminderScheduler.cancel(appContext, it.id) }
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete("urges", null, null)
            db.delete("relapses", null, null)
            db.delete("bad_habits", null, null)
            db.delete("check_ins", null, null)
            db.delete("reminders", null, null)
            db.delete("habits", null, null)
            db.delete("icons", null, null)
            seedDefaultIcons(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        reloadNow()
        HabitWidgetProvider.refresh(appContext)
    }

    private fun seedDefaultIcons(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        DEFAULT_ICONS.forEachIndexed { index, emoji ->
            HabitDbHelper.insertIconIfMissing(db, emoji, index, now + index)
        }
    }

    suspend fun habitById(habitId: Long): Habit? = withContext(Dispatchers.IO) {
        readHabit(habitId)
    }

    suspend fun todaySnapshot(): TodaySnapshot = withContext(Dispatchers.IO) {
        todaySnapshotNow()
    }

    fun todaySnapshotNow(): TodaySnapshot {
        val today = LocalDate.now()
        val active = readHabits(includeArchived = false)
        val scheduled = active.filter { HabitMath.isScheduled(it, today) }
        val checkIns = readCheckInsForDate(today.toString())
        return TodaySnapshot(scheduled, checkIns.associateBy { it.habitId })
    }

    suspend fun remindersForHabit(habitId: Long): List<Reminder> = withContext(Dispatchers.IO) {
        readRemindersForHabit(habitId)
    }

    suspend fun enabledReminders(): List<Reminder> = withContext(Dispatchers.IO) {
        readEnabledReminders()
    }

    suspend fun addIcon(emoji: String): Boolean = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val next = db.rawQuery("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM icons", null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }
        val values = ContentValues().apply {
            put("emoji", emoji)
            put("sortOrder", next)
            put("createdAt", System.currentTimeMillis())
        }
        val id = db.insertWithOnConflict("icons", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        if (id == -1L) return@withContext false
        reloadNow()
        true
    }

    suspend fun renameIcon(iconId: Long, newEmoji: String): Boolean = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        val oldEmoji = db.rawQuery(
            "SELECT emoji FROM icons WHERE id=?", arrayOf(iconId.toString())
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: return@withContext false
        if (oldEmoji == newEmoji) return@withContext true
        val duplicate = db.rawQuery(
            "SELECT 1 FROM icons WHERE emoji=? AND id<>?", arrayOf(newEmoji, iconId.toString())
        ).use { it.moveToFirst() }
        if (duplicate) return@withContext false
        db.beginTransaction()
        try {
            db.update(
                "icons",
                ContentValues().apply { put("emoji", newEmoji) },
                "id=?",
                arrayOf(iconId.toString()),
            )
            db.update("habits", ContentValues().apply { put("emoji", newEmoji) }, "emoji=?", arrayOf(oldEmoji))
            db.update("bad_habits", ContentValues().apply { put("emoji", newEmoji) }, "emoji=?", arrayOf(oldEmoji))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        reloadNow()
        HabitWidgetProvider.refresh(appContext)
        true
    }

    suspend fun deleteIcon(iconId: Long) = withContext(Dispatchers.IO) {
        helper.writableDatabase.delete("icons", "id=?", arrayOf(iconId.toString()))
        reloadNow()
    }

    suspend fun saveBadHabit(badHabit: BadHabit): Long = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        var id = badHabit.id
        val now = System.currentTimeMillis()
        val toSave = if (id == 0L && badHabit.order == 0L) {
            val max = db.rawQuery("SELECT COALESCE(MAX(sortOrder), -1) FROM bad_habits", null).use { c -> if (c.moveToFirst()) c.getLong(0) else -1L }
            badHabit.copy(order = max + 1, updatedAt = now)
        } else {
            badHabit.copy(updatedAt = now)
        }
        if (id == 0L) {
            id = db.insertOrThrow("bad_habits", null, HabitDbHelper.badHabitValues(toSave))
        } else {
            db.update("bad_habits", HabitDbHelper.badHabitValues(toSave), "id=?", arrayOf(id.toString()))
        }
        reloadNow()
        id
    }

    suspend fun setBadHabitArchived(badHabitId: Long, archived: Boolean) =
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply { put("archived", if (archived) 1 else 0) }
            helper.writableDatabase.update("bad_habits", values, "id=?", arrayOf(badHabitId.toString()))
            reloadNow()
        }

    suspend fun deleteBadHabit(badHabitId: Long) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        readRelapses().filter { it.badHabitId == badHabitId }.forEach { recordTombstone(db, "relapses", it.id) }
        readUrges().filter { it.badHabitId == badHabitId }.forEach { recordTombstone(db, "urges", it.id) }
        recordTombstone(db, "bad_habits", badHabitId)
        db.delete("bad_habits", "id=?", arrayOf(badHabitId.toString()))
        reloadNow()
    }

    suspend fun registerRelapse(
        badHabitId: Long,
        note: String = "",
        occurredAt: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        readBadHabit(badHabitId) ?: return@withContext
        val values = ContentValues().apply {
            put("badHabitId", badHabitId)
            put("occurredAt", occurredAt)
            put("streakDays", 0)
            put("note", note)
                        put("createdAt", System.currentTimeMillis())
            put("updatedAt", System.currentTimeMillis())
        }
        helper.writableDatabase.insertOrThrow(
            "relapses", null, values)
        recalculateRelapseStreaks(badHabitId)
        reloadNow()
    }

    suspend fun updateRelapse(relapse: Relapse) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("occurredAt", relapse.occurredAt)
            put("note", relapse.note)
        }
        helper.writableDatabase.update(
            "relapses",
            values,
            "id=?",
            arrayOf(relapse.id.toString()),
        )
        recalculateRelapseStreaks(relapse.badHabitId)
        reloadNow()
    }

    suspend fun deleteRelapse(relapseId: Long) = withContext(Dispatchers.IO) {
        val badHabitId = helper.readableDatabase.rawQuery(
            "SELECT badHabitId FROM relapses WHERE id=?",
            arrayOf(relapseId.toString()),
        ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
        val db = helper.writableDatabase
        recordTombstone(db, "relapses", relapseId)
        db.delete("relapses", "id=?", arrayOf(relapseId.toString()))
        if (badHabitId != null) recalculateRelapseStreaks(badHabitId)
        reloadNow()
    }

    private fun recalculateRelapseStreaks(badHabitId: Long) {
        val habit = readBadHabit(badHabitId) ?: return
        val db = helper.writableDatabase
        var previous = habit.startedAt
        readRelapsesForHabit(badHabitId).forEach { relapse ->
            val streak = ((relapse.occurredAt - previous).coerceAtLeast(0L) / BadHabitMath.DAY_MILLIS).toInt()
            db.update(
                "relapses",
                ContentValues().apply { put("streakDays", streak) },
                "id=?",
                arrayOf(relapse.id.toString()),
            )
            previous = maxOf(previous, relapse.occurredAt)
        }
    }

    suspend fun registerUrge(
        badHabitId: Long,
        note: String = "",
        occurredAt: Long = System.currentTimeMillis(),
    ) = withContext(Dispatchers.IO) {
        readBadHabit(badHabitId) ?: return@withContext
        helper.writableDatabase.insertOrThrow(
            "urges",
            null,
            HabitDbHelper.urgeValues(
                Urge(badHabitId = badHabitId, occurredAt = occurredAt, note = note)
            ),
        )
        reloadNow()
    }

    suspend fun deleteUrge(urgeId: Long) = withContext(Dispatchers.IO) {
        val db = helper.writableDatabase
        recordTombstone(db, "urges", urgeId)
        db.delete("urges", "id=?", arrayOf(urgeId.toString()))
        reloadNow()
    }

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("app", "HabitFlow")
        root.put("version", 4)
        root.put("exportedAt", System.currentTimeMillis())

        val habitsArray = JSONArray()
        readHabits(includeArchived = true).forEach { h ->
            habitsArray.put(JSONObject().apply {
                put("id", h.id)
                put("name", h.name)
                put("emoji", h.emoji)
                put("color", h.color)
                put("targetCount", h.targetCount)
                put("daysOfWeek", h.daysOfWeek)
                put("createdAt", h.createdAt)
                put("archived", h.archived)
                put("order", h.order)
                put("sortOrder", h.order)
                put("updatedAt", h.updatedAt)
            })
        }
        root.put("habits", habitsArray)

        val checkInsArray = JSONArray()
        readCheckIns().forEach { c ->
            checkInsArray.put(JSONObject().apply {
                put("id", c.id)
                put("habitId", c.habitId)
                put("date", c.date)
                put("count", c.count)
                put("note", c.note)
                put("mood", c.mood)
                put("createdAt", c.createdAt)
                put("updatedAt", c.updatedAt)
            })
        }
        root.put("checkIns", checkInsArray)

        val remindersArray = JSONArray()
        readReminders().forEach { r ->
            remindersArray.put(JSONObject().apply {
                put("id", r.id)
                put("habitId", r.habitId)
                put("hour", r.hour)
                put("minute", r.minute)
                put("enabled", r.enabled)
                put("createdAt", System.currentTimeMillis())
                put("updatedAt", System.currentTimeMillis())
            })
        }
        root.put("reminders", remindersArray)

        val iconsArray = JSONArray()
        readIcons().forEach { icon ->
            iconsArray.put(JSONObject().apply {
                put("id", icon.id)
                put("emoji", icon.emoji)
                put("sortOrder", icon.sortOrder)
                put("createdAt", icon.createdAt)
                put("updatedAt", icon.createdAt)
            })
        }
        root.put("icons", iconsArray)

        val badHabitsArray = JSONArray()
        readBadHabits().forEach { habit ->
            badHabitsArray.put(JSONObject().apply {
                put("id", habit.id)
                put("name", habit.name)
                put("emoji", habit.emoji)
                put("color", habit.color)
                put("startedAt", habit.startedAt)
                if (habit.goalDays == null) put("goalDays", JSONObject.NULL) else put("goalDays", habit.goalDays)
                put("archived", habit.archived)
                put("note", habit.note)
                put("reason", habit.reason)
                put("order", habit.order)
                put("sortOrder", habit.order)
                put("createdAt", habit.createdAt)
                put("updatedAt", habit.updatedAt)
            })
        }
        root.put("badHabits", badHabitsArray)

        val relapsesArray = JSONArray()
        readRelapses().forEach { relapse ->
            relapsesArray.put(JSONObject().apply {
                put("id", relapse.id)
                put("badHabitId", relapse.badHabitId)
                put("occurredAt", relapse.occurredAt)
                put("streakDays", relapse.streakDays)
                put("note", relapse.note)
                put("createdAt", relapse.createdAt)
                put("updatedAt", relapse.updatedAt)
            })
        }
        root.put("relapses", relapsesArray)

        val urgesArray = JSONArray()
        readUrges().forEach { urge ->
            urgesArray.put(JSONObject().apply {
                put("id", urge.id)
                put("badHabitId", urge.badHabitId)
                put("occurredAt", urge.occurredAt)
                put("note", urge.note)
                put("createdAt", urge.createdAt)
                put("updatedAt", urge.updatedAt)
            })
        }
        root.put("urges", urgesArray)
        root.toString(2)
    }

    suspend fun importJson(text: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(text)
        if (root.optString("app") != "HabitFlow") {
            throw IllegalArgumentException("Arquivo não é um backup do HabitFlow")
        }
        val habitsArray = root.optJSONArray("habits") ?: JSONArray()
        val checkInsArray = root.optJSONArray("checkIns") ?: JSONArray()
        val remindersArray = root.optJSONArray("reminders") ?: JSONArray()
        val iconsArray = root.optJSONArray("icons")
        val badHabitsArray = root.optJSONArray("badHabits") ?: JSONArray()
        val relapsesArray = root.optJSONArray("relapses") ?: JSONArray()
        val urgesArray = root.optJSONArray("urges") ?: JSONArray()

        val oldReminders = readReminders()
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete("urges", null, null)
            db.delete("relapses", null, null)
            db.delete("bad_habits", null, null)
            db.delete("reminders", null, null)
            db.delete("check_ins", null, null)
            db.delete("habits", null, null)
            db.delete("icons", null, null)

            for (i in 0 until habitsArray.length()) {
                val o = habitsArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.getLong("id"))
                    put("name", o.getString("name"))
                    put("emoji", o.optString("emoji", "✅"))
                    put("color", o.optInt("color", DEFAULT_COLOR))
                    put("targetCount", o.optInt("targetCount", 1))
                    put("daysOfWeek", o.optInt("daysOfWeek", 127))
                    put("createdAt", o.optLong("createdAt", System.currentTimeMillis()))
                    put("archived", if (o.optBoolean("archived", false)) 1 else 0)
                    put("sortOrder", o.optInt("order", o.optInt("sortOrder", i)))
                    put("updatedAt", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("habits", null, values)
            }
            for (i in 0 until checkInsArray.length()) {
                val o = checkInsArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.getLong("id"))
                    put("habitId", o.getLong("habitId"))
                    put("date", o.getString("date"))
                    put("count", o.optInt("count", 0))
                    put("note", o.optString("note", ""))
                    put("mood", o.optInt("mood", 0))
                    put("createdAt", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updatedAt", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertWithOnConflict("check_ins", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            for (i in 0 until remindersArray.length()) {
                val o = remindersArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.getLong("id"))
                    put("habitId", o.getLong("habitId"))
                    put("hour", o.getInt("hour"))
                    put("minute", o.getInt("minute"))
                    put("enabled", if (o.optBoolean("enabled", true)) 1 else 0)
                }
                db.insertWithOnConflict("reminders", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }

            if (iconsArray != null && iconsArray.length() > 0) {
                for (i in 0 until iconsArray.length()) {
                    val o = iconsArray.getJSONObject(i)
                    val values = ContentValues().apply {
                        put("emoji", o.getString("emoji"))
                        put("sortOrder", o.optInt("sortOrder", i))
                        put("createdAt", o.optLong("createdAt", System.currentTimeMillis()))
                    }
                    db.insertWithOnConflict("icons", null, values, SQLiteDatabase.CONFLICT_IGNORE)
                }
            } else {
                seedDefaultIcons(db)
            }

            for (i in 0 until badHabitsArray.length()) {
                val o = badHabitsArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("id", o.getLong("id"))
                    put("name", o.getString("name"))
                    put("emoji", o.optString("emoji", "🚫"))
                    put("color", o.optInt("color", DEFAULT_COLOR))
                    put("startedAt", o.optLong("startedAt", System.currentTimeMillis()))
                    if (o.isNull("goalDays")) putNull("goalDays") else put("goalDays", o.optInt("goalDays"))
                    put("archived", if (o.optBoolean("archived", false)) 1 else 0)
                    put("note", o.optString("note", ""))
                    put("reason", o.optString("reason", ""))
                    put("sortOrder", o.optInt("order", o.optInt("sortOrder", i)))
                    put("createdAt", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updatedAt", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("bad_habits", null, values)
            }
            for (i in 0 until relapsesArray.length()) {
                val o = relapsesArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("badHabitId", o.getLong("badHabitId"))
                    put("occurredAt", o.optLong("occurredAt", System.currentTimeMillis()))
                    put("streakDays", o.optInt("streakDays", 0))
                    put("note", o.optString("note", ""))
                    put("createdAt", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updatedAt", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("relapses", null, values)
            }
            for (i in 0 until urgesArray.length()) {
                val o = urgesArray.getJSONObject(i)
                val values = ContentValues().apply {
                    put("badHabitId", o.getLong("badHabitId"))
                    put("occurredAt", o.optLong("occurredAt", System.currentTimeMillis()))
                    put("note", o.optString("note", ""))
                    put("createdAt", o.optLong("createdAt", System.currentTimeMillis()))
                    put("updatedAt", o.optLong("updatedAt", System.currentTimeMillis()))
                }
                db.insertOrThrow("urges", null, values)
            }

            var iconOrder = db.rawQuery("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM icons", null).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
            for (i in 0 until habitsArray.length()) {
                val emoji = habitsArray.getJSONObject(i).optString("emoji", "✅")
                HabitDbHelper.insertIconIfMissing(db, emoji, iconOrder++, System.currentTimeMillis())
            }
            for (i in 0 until badHabitsArray.length()) {
                val emoji = badHabitsArray.getJSONObject(i).optString("emoji", "🚫")
                HabitDbHelper.insertIconIfMissing(db, emoji, iconOrder++, System.currentTimeMillis())
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        oldReminders.forEach { ReminderScheduler.cancel(appContext, it.id) }
        reloadNow()
        ReminderScheduler.rescheduleAll(appContext, readEnabledReminders())
        HabitWidgetProvider.refresh(appContext)
        habitsArray.length()
    }

    private fun writeCheckIn(checkIn: CheckIn) {
        helper.writableDatabase.insertWithOnConflict(
            "check_ins",
            null,
            HabitDbHelper.checkInValues(checkIn),
            SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private fun readHabits(includeArchived: Boolean): List<Habit> {
        val cursor = helper.readableDatabase.query(
            "habits",
            null,
            if (includeArchived) null else "archived=0",
            null,
            null,
            null,
            "sortOrder ASC, id ASC",
        )
        val out = ArrayList<Habit>()
        cursor.use { c ->
            while (c.moveToNext()) {
                out.add(
                    Habit(
                        id = c.getLong("id"),
                        name = c.getString("name"),
                        emoji = c.getString("emoji"),
                        color = c.getInt("color"),
                        targetCount = c.getInt("targetCount").coerceAtLeast(1),
                        daysOfWeek = c.getInt("daysOfWeek"),
                        createdAt = c.getLong("createdAt"),
                        archived = c.getInt("archived") == 1,
                        order = c.getLong("sortOrder"),
                        updatedAt = c.getLong("updatedAt"),
                    )
                )
            }
        }
        return out
    }

    private fun readHabit(habitId: Long): Habit? {
        val cursor = helper.readableDatabase.query(
            "habits", null, "id=?", arrayOf(habitId.toString()), null, null, null
        )
        cursor.use { c ->
            if (c.moveToFirst()) {
                return Habit(
                    id = c.getLong("id"),
                    name = c.getString("name"),
                    emoji = c.getString("emoji"),
                    color = c.getInt("color"),
                    targetCount = c.getInt("targetCount").coerceAtLeast(1),
                    daysOfWeek = c.getInt("daysOfWeek"),
                    createdAt = c.getLong("createdAt"),
                    archived = c.getInt("archived") == 1,
                    order = c.getLong("sortOrder"),
                    updatedAt = c.getLong("updatedAt"),
                )
            }
        }
        return null
    }

    private fun readCheckIns(): List<CheckIn> {
        val cursor = helper.readableDatabase.query(
            "check_ins", null, null, null, null, null, "date ASC"
        )
        val out = ArrayList<CheckIn>()
        cursor.use { c ->
            while (c.moveToNext()) out.add(c.toCheckIn())
        }
        return out
    }

    private fun readCheckInsForDate(date: String): List<CheckIn> {
        val cursor = helper.readableDatabase.query(
            "check_ins", null, "date=?", arrayOf(date), null, null, null
        )
        val out = ArrayList<CheckIn>()
        cursor.use { c ->
            while (c.moveToNext()) out.add(c.toCheckIn())
        }
        return out
    }

    private fun readCheckIn(habitId: Long, date: String): CheckIn? {
        val cursor = helper.readableDatabase.query(
            "check_ins",
            null,
            "habitId=? AND date=?",
            arrayOf(habitId.toString(), date),
            null,
            null,
            null,
        )
        cursor.use { c ->
            if (c.moveToFirst()) return c.toCheckIn()
        }
        return null
    }

    private fun Cursor.toCheckIn(): CheckIn = CheckIn(
        id = getLong("id"),
        habitId = getLong("habitId"),
        date = getString("date"),
        count = getInt("count"),
        note = getString("note") ?: "",
        mood = getInt("mood"),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
    )

    private fun readIcons(): List<AppIcon> {
        val cursor = helper.readableDatabase.query(
            "icons", null, null, null, null, null, "sortOrder ASC, id ASC"
        )
        val out = ArrayList<AppIcon>()
        cursor.use { c ->
            while (c.moveToNext()) {
                out.add(
                    AppIcon(
                        id = c.getLong("id"),
                        emoji = c.getString("emoji"),
                        sortOrder = c.getInt("sortOrder"),
                        createdAt = c.getLong("createdAt"),
                    )
                )
            }
        }
        return out
    }

    private fun readBadHabits(): List<BadHabit> {
        val cursor = helper.readableDatabase.query(
            "bad_habits", null, null, null, null, null, "sortOrder ASC, id ASC"
        )
        val out = ArrayList<BadHabit>()
        cursor.use { c ->
            while (c.moveToNext()) out.add(c.toBadHabit())
        }
        return out
    }

    private fun readBadHabit(badHabitId: Long): BadHabit? {
        val cursor = helper.readableDatabase.query(
            "bad_habits", null, "id=?", arrayOf(badHabitId.toString()), null, null, null
        )
        cursor.use { c ->
            if (c.moveToFirst()) return c.toBadHabit()
        }
        return null
    }

    private fun readRelapses(): List<Relapse> {
        val cursor = helper.readableDatabase.query(
            "relapses", null, null, null, null, null, "occurredAt ASC, id ASC"
        )
        val out = ArrayList<Relapse>()
        cursor.use { c ->
            while (c.moveToNext()) out.add(c.toRelapse())
        }
        return out
    }

    private fun readRelapsesForHabit(badHabitId: Long): List<Relapse> {
        val cursor = helper.readableDatabase.query(
            "relapses", null, "badHabitId=?", arrayOf(badHabitId.toString()),
            null, null, "occurredAt ASC, id ASC"
        )
        val out = ArrayList<Relapse>()
        cursor.use { c ->
            while (c.moveToNext()) out.add(c.toRelapse())
        }
        return out
    }

    private fun Cursor.toBadHabit(): BadHabit {
        val goalIndex = getColumnIndexOrThrow("goalDays")
        val goal = if (isNull(goalIndex)) null else getInt(goalIndex)
        return BadHabit(
            id = getLong("id"),
            name = getString("name"),
            emoji = getString("emoji"),
            color = getInt("color"),
            startedAt = getLong("startedAt"),
            goalDays = goal,
            archived = getInt("archived") == 1,
            note = (getString("note") ?: ""),
            reason = (getString("reason") ?: ""),
            order = getLong("sortOrder"),
            createdAt = getLong("createdAt"),
            updatedAt = getLong("updatedAt"),
        )
    }

    private fun readUrges(): List<Urge> {
        val cursor = helper.readableDatabase.query(
            "urges", null, null, null, null, null, "occurredAt ASC, id ASC"
        )
        val out = ArrayList<Urge>()
        cursor.use { c ->
            while (c.moveToNext()) out.add(c.toUrge())
        }
        return out
    }

    private fun Cursor.toUrge(): Urge = Urge(
        id = getLong("id"),
        badHabitId = getLong("badHabitId"),
        occurredAt = getLong("occurredAt"),
        note = (getString("note") ?: ""),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
    )

    private fun Cursor.toRelapse(): Relapse = Relapse(
        id = getLong("id"),
        badHabitId = getLong("badHabitId"),
        occurredAt = getLong("occurredAt"),
        streakDays = getInt("streakDays"),
        note = (getString("note") ?: ""),
        createdAt = getLong("createdAt"),
        updatedAt = getLong("updatedAt"),
    )

    private fun readReminders(): List<Reminder> {
        val cursor = helper.readableDatabase.query(
            "reminders", null, null, null, null, null, "hour ASC, minute ASC"
        )
        val out = ArrayList<Reminder>()
        cursor.use { c ->
            while (c.moveToNext()) {
                out.add(
                    Reminder(
                        id = c.getLong("id"),
                        habitId = c.getLong("habitId"),
                        hour = c.getInt("hour"),
                        minute = c.getInt("minute"),
                        enabled = c.getInt("enabled") == 1,
                    )
                )
            }
        }
        return out
    }

    private fun readRemindersForHabit(habitId: Long): List<Reminder> {
        val cursor = helper.readableDatabase.query(
            "reminders", null, "habitId=?", arrayOf(habitId.toString()), null, null, null
        )
        val out = ArrayList<Reminder>()
        cursor.use { c ->
            while (c.moveToNext()) {
                out.add(
                    Reminder(
                        id = c.getLong("id"),
                        habitId = c.getLong("habitId"),
                        hour = c.getInt("hour"),
                        minute = c.getInt("minute"),
                        enabled = c.getInt("enabled") == 1,
                    )
                )
            }
        }
        return out
    }

    private fun readEnabledReminders(): List<Reminder> =
        readReminders().filter { it.enabled }

    suspend fun moveHabitUp(habitId: Long) = moveHabit(habitId, -1)
    suspend fun moveHabitDown(habitId: Long) = moveHabit(habitId, 1)
    suspend fun moveHabitToTop(habitId: Long) = moveHabit(habitId, Int.MIN_VALUE)
    suspend fun moveHabitToBottom(habitId: Long) = moveHabit(habitId, Int.MAX_VALUE)

    private suspend fun moveHabit(habitId: Long, delta: Int) = withContext(Dispatchers.IO) {
        val list = readHabits(includeArchived = false).toMutableList()
        val idx = list.indexOfFirst { it.id == habitId }
        if (idx < 0) return@withContext
        val target = when (delta) {
            Int.MIN_VALUE -> 0
            Int.MAX_VALUE -> list.lastIndex
            else -> (idx + delta).coerceIn(0, list.lastIndex)
        }
        if (target == idx) return@withContext
        val item = list.removeAt(idx)
        list.add(target, item)
        val db = helper.writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            list.forEachIndexed { i, h ->
                val values = android.content.ContentValues().apply {
                    put("sortOrder", i.toLong())
                    put("updatedAt", now)
                }
                db.update("habits", values, "id=?", arrayOf(h.id.toString()))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        reloadNow()
        HabitWidgetProvider.refresh(appContext)
    }

    suspend fun moveBadHabitUp(id: Long) = moveBadHabit(id, -1)
    suspend fun moveBadHabitDown(id: Long) = moveBadHabit(id, 1)
    suspend fun moveBadHabitToTop(id: Long) = moveBadHabit(id, Int.MIN_VALUE)
    suspend fun moveBadHabitToBottom(id: Long) = moveBadHabit(id, Int.MAX_VALUE)

    private suspend fun moveBadHabit(badHabitId: Long, delta: Int) = withContext(Dispatchers.IO) {
        val list = readBadHabits().toMutableList()
        val idx = list.indexOfFirst { it.id == badHabitId }
        if (idx < 0) return@withContext
        val target = when (delta) {
            Int.MIN_VALUE -> 0
            Int.MAX_VALUE -> list.lastIndex
            else -> (idx + delta).coerceIn(0, list.lastIndex)
        }
        if (target == idx) return@withContext
        val item = list.removeAt(idx)
        list.add(target, item)
        val db = helper.writableDatabase
        val now = System.currentTimeMillis()
        db.beginTransaction()
        try {
            list.forEachIndexed { i, h ->
                val values = android.content.ContentValues().apply {
                    put("sortOrder", i.toLong())
                    put("updatedAt", now)
                }
                db.update("bad_habits", values, "id=?", arrayOf(h.id.toString()))
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        reloadNow()
    }

    private fun recordTombstone(db: SQLiteDatabase, kind: String, itemId: Long) {
        val values = android.content.ContentValues().apply {
            put("kind", kind)
            put("itemId", itemId)
            put("deletedAt", System.currentTimeMillis())
        }
        db.insertWithOnConflict("sync_tombstones", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    companion object {
        const val DEFAULT_COLOR = 0xFF2E7D5B.toInt()
    }
}

private fun Cursor.getLong(columnName: String): Long = getLong(getColumnIndexOrThrow(columnName))

private fun Cursor.getInt(columnName: String): Int = getInt(getColumnIndexOrThrow(columnName))

private fun Cursor.getString(columnName: String): String = getString(getColumnIndexOrThrow(columnName))
