package com.opencode.habitflow.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class HabitDbHelper(context: Context) : SQLiteOpenHelper(context, "habitflow.db", null, 4) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        createBaseTables(db)
        createIconTable(db)
        createBadHabitTables(db)
        createSyncTombstones(db)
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
        if (oldVersion < 4) {
            // add updatedAt columns
            addColumnIfMissing(db, "habits", "updatedAt INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "check_ins", "updatedAt INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "reminders", "updatedAt INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "bad_habits", "updatedAt INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "relapses", "updatedAt INTEGER NOT NULL DEFAULT 0")
            addColumnIfMissing(db, "urges", "updatedAt INTEGER NOT NULL DEFAULT 0")
            // backfill updatedAt from createdAt where 0
            db.execSQL("UPDATE habits SET updatedAt = createdAt WHERE updatedAt = 0 OR updatedAt IS NULL")
            db.execSQL("UPDATE check_ins SET updatedAt = createdAt WHERE updatedAt = 0 OR updatedAt IS NULL")
            db.execSQL("UPDATE reminders SET updatedAt = createdAt WHERE updatedAt = 0 OR updatedAt IS NULL")
            db.execSQL("UPDATE bad_habits SET updatedAt = createdAt WHERE updatedAt = 0 OR updatedAt IS NULL")
            db.execSQL("UPDATE relapses SET updatedAt = createdAt WHERE updatedAt = 0 OR updatedAt IS NULL")
            db.execSQL("UPDATE urges SET updatedAt = createdAt WHERE updatedAt = 0 OR updatedAt IS NULL")
            createSyncTombstones(db)
        }
    }

    private fun addColumnIfMissing(db: SQLiteDatabase, table: String, columnDef: String) {
        val col = columnDef.split(" ")[0]
        val cursor = db.rawQuery("PRAGMA table_info($table)", null)
        var exists = false
        cursor.use { c ->
            while (c.moveToNext()) {
                if (c.getString(1) == col) { exists = true; break }
            }
        }
        if (!exists) db.execSQL("ALTER TABLE $table ADD COLUMN $columnDef")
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
                updatedAt INTEGER NOT NULL DEFAULT 0,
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
                updatedAt INTEGER NOT NULL DEFAULT 0,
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
                createdAt INTEGER NOT NULL DEFAULT 0,
                updatedAt INTEGER NOT NULL DEFAULT 0,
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
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL DEFAULT 0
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
                updatedAt INTEGER NOT NULL DEFAULT 0,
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
                updatedAt INTEGER NOT NULL DEFAULT 0,
                FOREIGN KEY(badHabitId) REFERENCES bad_habits(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    private fun createSyncTombstones(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS sync_tombstones (
                kind TEXT NOT NULL,
                itemId INTEGER NOT NULL,
                deletedAt INTEGER NOT NULL,
                PRIMARY KEY (kind, itemId)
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
            put("updatedAt", habit.updatedAt)
            put("archived", if (habit.archived) 1 else 0)
            put("sortOrder", habit.order)
        }

        fun checkInValues(checkIn: CheckIn): ContentValues = ContentValues().apply {
            put("habitId", checkIn.habitId)
            put("date", checkIn.date)
            put("count", checkIn.count)
            put("note", checkIn.note)
            put("mood", checkIn.mood)
            put("createdAt", checkIn.createdAt)
            put("updatedAt", checkIn.updatedAt)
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
            put("sortOrder", badHabit.order)
            put("createdAt", badHabit.createdAt)
            put("updatedAt", badHabit.updatedAt)
        }

        fun urgeValues(urge: Urge): ContentValues = ContentValues().apply {
            put("badHabitId", urge.badHabitId)
            put("occurredAt", urge.occurredAt)
            put("note", urge.note)
            put("createdAt", urge.createdAt)
            put("updatedAt", urge.updatedAt)
        }

        fun relapseValues(relapse: Relapse): ContentValues = ContentValues().apply {
            put("id", relapse.id)
            put("badHabitId", relapse.badHabitId)
            put("occurredAt", relapse.occurredAt)
            put("streakDays", relapse.streakDays)
            put("note", relapse.note)
            put("createdAt", relapse.createdAt)
            put("updatedAt", relapse.updatedAt)
        }
    }
}