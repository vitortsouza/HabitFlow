package com.opencode.habitflow.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class HabitDbHelper(context: Context) : SQLiteOpenHelper(context, "habitflow.db", null, 3) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createBaseTables(db)
        createIconTable(db)
        createBadHabitTables(db)
        seedIcons(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createIconTable(db)
            createBadHabitTables(db)
            seedIcons(db)
        }
        if (oldVersion < 3) {
            if (oldVersion == 2) {
                db.execSQL("ALTER TABLE bad_habits ADD COLUMN reason TEXT NOT NULL DEFAULT ''")
            }
            createUrgeTable(db)
        }
    }

    private fun createBaseTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS habits (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                emoji TEXT NOT NULL,
                color INTEGER NOT NULL,
                targetCount INTEGER NOT NULL DEFAULT 1,
                daysOfWeek INTEGER NOT NULL DEFAULT 127,
                createdAt INTEGER NOT NULL,
                archived INTEGER NOT NULL DEFAULT 0,
                sortOrder INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS check_ins (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                habitId INTEGER NOT NULL,
                date TEXT NOT NULL,
                count INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                mood INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL,
                UNIQUE(habitId, date),
                FOREIGN KEY(habitId) REFERENCES habits(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS reminders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                habitId INTEGER NOT NULL,
                hour INTEGER NOT NULL,
                minute INTEGER NOT NULL,
                enabled INTEGER NOT NULL DEFAULT 1,
                FOREIGN KEY(habitId) REFERENCES habits(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    private fun createIconTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS icons (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                emoji TEXT NOT NULL UNIQUE,
                sortOrder INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createBadHabitTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS bad_habits (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                emoji TEXT NOT NULL,
                color INTEGER NOT NULL,
                startedAt INTEGER NOT NULL,
                goalDays INTEGER,
                archived INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                reason TEXT NOT NULL DEFAULT '',
                sortOrder INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS relapses (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                badHabitId INTEGER NOT NULL,
                occurredAt INTEGER NOT NULL,
                streakDays INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                createdAt INTEGER NOT NULL,
                FOREIGN KEY(badHabitId) REFERENCES bad_habits(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        createUrgeTable(db)
    }

    private fun createUrgeTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS urges (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                badHabitId INTEGER NOT NULL,
                occurredAt INTEGER NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                createdAt INTEGER NOT NULL,
                FOREIGN KEY(badHabitId) REFERENCES bad_habits(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    private fun seedIcons(db: SQLiteDatabase) {
        val now = System.currentTimeMillis()
        DEFAULT_ICONS.forEachIndexed { index, emoji ->
            insertIconIfMissing(db, emoji, index, now + index)
        }
        var order = DEFAULT_ICONS.size
        val sql = "SELECT emoji FROM habits UNION SELECT emoji FROM bad_habits"
        db.rawQuery(sql, null).use { cursor ->
            while (cursor.moveToNext()) {
                insertIconIfMissing(db, cursor.getString(0), order, now + order)
                order++
            }
        }
    }

    companion object {
        fun insertIconIfMissing(db: SQLiteDatabase, emoji: String, sortOrder: Int, createdAt: Long) {
            val values = ContentValues().apply {
                put("emoji", emoji)
                put("sortOrder", sortOrder)
                put("createdAt", createdAt)
            }
            db.insertWithOnConflict("icons", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        }

        fun habitValues(habit: Habit): ContentValues = ContentValues().apply {
            put("name", habit.name)
            put("emoji", habit.emoji)
            put("color", habit.color)
            put("targetCount", habit.targetCount)
            put("daysOfWeek", habit.daysOfWeek)
            put("createdAt", habit.createdAt)
            put("archived", if (habit.archived) 1 else 0)
            put("sortOrder", habit.sortOrder)
        }

        fun checkInValues(checkIn: CheckIn): ContentValues = ContentValues().apply {
            put("habitId", checkIn.habitId)
            put("date", checkIn.date)
            put("count", checkIn.count)
            put("note", checkIn.note)
            put("mood", checkIn.mood)
            put("createdAt", checkIn.createdAt)
        }

        fun badHabitValues(badHabit: BadHabit): ContentValues = ContentValues().apply {
            put("name", badHabit.name)
            put("emoji", badHabit.emoji)
            put("color", badHabit.color)
            put("startedAt", badHabit.startedAt)
            if (badHabit.goalDays == null) putNull("goalDays") else put("goalDays", badHabit.goalDays)
            put("archived", if (badHabit.archived) 1 else 0)
            put("note", badHabit.note)
            put("reason", badHabit.reason)
            put("sortOrder", badHabit.sortOrder)
            put("createdAt", badHabit.createdAt)
        }

        fun urgeValues(urge: Urge): ContentValues = ContentValues().apply {
            put("badHabitId", urge.badHabitId)
            put("occurredAt", urge.occurredAt)
            put("note", urge.note)
            put("createdAt", urge.createdAt)
        }

        fun relapseValues(relapse: Relapse): ContentValues = ContentValues().apply {
            put("id", relapse.id)
            put("badHabitId", relapse.badHabitId)
            put("occurredAt", relapse.occurredAt)
            put("streakDays", relapse.streakDays)
            put("note", relapse.note)
            put("createdAt", relapse.createdAt)
        }
    }
}
