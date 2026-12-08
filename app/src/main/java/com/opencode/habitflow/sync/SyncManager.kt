package com.opencode.habitflow.sync

import android.content.Context
import android.content.SharedPreferences
import com.opencode.habitflow.data.Habit
import com.opencode.habitflow.data.HabitDbHelper
import com.opencode.habitflow.data.BadHabit
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class SyncManager(private val context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("sync_prefs", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString("serverUrl", "") ?: ""
        set(v) { prefs.edit().putString("serverUrl", v.trim().trimEnd('/')).apply() }
    var email: String
        get() = prefs.getString("email", "") ?: ""
        set(v) { prefs.edit().putString("email", v).apply() }
    var token: String
        get() = prefs.getString("token", "") ?: ""
        set(v) { prefs.edit().putString("token", v).apply() }
    var userId: Long
        get() = prefs.getLong("userId", 0L)
        set(v) { prefs.edit().putLong("userId", v).apply() }
    var lastSyncAt: Long
        get() = prefs.getLong("lastSyncAt", 0L)
        set(v) { prefs.edit().putLong("lastSyncAt", v).apply() }

    fun isConfigured(): Boolean = serverUrl.isNotBlank() && token.isNotBlank()

    fun statusText(): String = when {
        !isConfigured() -> "Não configurado"
        else -> "Última sync: " + if (lastSyncAt == 0L) "nunca" else java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.getDefault()).format(java.util.Date(lastSyncAt))
    }

    private fun http(method: String, path: String, body: String? = null): Pair<Int, String> {
        val base = serverUrl.trimEnd('/')
        val conn = URL(base + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        if (token.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.readText() ?: ""
        conn.disconnect()
        return code to text
    }

    fun register(email: String, password: String): Result<String> {
        return try {
            val (code, text) = http("POST", "/auth/register", JSONObject().put("email", email).put("password", password).toString())
            if (code !in 200..299) return Result.failure(Exception(parseError(text, code)))
            val o = JSONObject(text)
            this.email = email
            this.token = o.getString("token")
            this.userId = o.getLong("userId")
            Result.success("ok")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun login(email: String, password: String): Result<String> {
        return try {
            val (code, text) = http("POST", "/auth/login", JSONObject().put("email", email).put("password", password).toString())
            if (code !in 200..299) return Result.failure(Exception(parseError(text, code)))
            val o = JSONObject(text)
            this.email = email
            this.token = o.getString("token")
            this.userId = o.getLong("userId")
            Result.success("ok")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun sync(): Result<String> {
        if (!isConfigured()) return Result.failure(Exception("not configured"))
        return try {
            pushAll()
            pullAll()
            lastSyncAt = System.currentTimeMillis()
            Result.success("ok")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private val helper = HabitDbHelper(context)

    private fun db() = helper.writableDatabase

    // ---------- push ----------
    private fun pushAll() {
        val kinds = listOf("habits", "check_ins", "reminders", "bad_habits", "relapses", "urges")
        for (kind in kinds) {
            val table = kind // same names except check_ins already
            val cursor = db().query(table, null, null, null, null, null, null)
            cursor.use { c ->
                val cols = c.columnNames
                while (c.moveToNext()) {
                    val id = c.getLong(c.getColumnIndexOrThrow("id"))
                    val updatedAt = getLongCol(c, "updatedAt")
                    val data = JSONObject()
                    for (col in cols) {
                        val idx = c.getColumnIndex(col)
                        when (c.getType(idx)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> data.put(col, c.getLong(idx))
                            android.database.Cursor.FIELD_TYPE_STRING -> data.put(col, c.getString(idx))
                            android.database.Cursor.FIELD_TYPE_FLOAT -> data.put(col, c.getDouble(idx))
                            android.database.Cursor.FIELD_TYPE_NULL -> data.put(col, JSONObject.NULL)
                        }
                    }
                    // normalize order key
                    if (data.has("sortOrder")) { data.put("order", data.getLong("sortOrder")); }
                    val body = JSONObject().put("data", data).put("updatedAt", updatedAt).toString()
                    val (code, _) = http("PUT", "/items/$kind/$id", body)
                    if (code !in 200..299) throw Exception("push $kind/$id failed $code")
                }
            }
        }
        // tombstones
        val tc = db().query("sync_tombstones", null, null, null, null, null, null)
        tc.use { c ->
            while (c.moveToNext()) {
                val kind = c.getString(c.getColumnIndexOrThrow("kind"))
                val itemId = c.getLong(c.getColumnIndexOrThrow("itemId"))
                val deletedAt = c.getLong(c.getColumnIndexOrThrow("deletedAt"))
                val (code, _) = http("DELETE", "/items/$kind/$itemId?updatedAt=$deletedAt")
                if (code !in 200..299) throw Exception("delete $kind/$itemId failed $code")
            }
        }
        // clear tombstones after successful push
        db().delete("sync_tombstones", null, null)
    }

    private fun parseError(text: String, code: Int): String {
        val msg = try {
            org.json.JSONObject(text).optString("error", "").ifBlank { null }
        } catch (e: Exception) { null }
        return msg ?: "erro $code: $text"
    }

    private fun getLongCol(c: android.database.Cursor, col: String): Long {
        val idx = c.getColumnIndex(col)
        return if (idx >= 0 && !c.isNull(idx)) c.getLong(idx) else System.currentTimeMillis()
    }

    // ---------- pull ----------
    private fun pullAll() {
        val (code, text) = http("GET", "/items?since=${lastSyncAt}")
        if (code !in 200..299) throw Exception("pull failed $code")
        val o = JSONObject(text)
        val arr = o.getJSONArray("items")
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val kind = item.getString("kind")
            val id = item.getLong("id")
            val updatedAt = item.getLong("updatedAt")
            val deleted = item.optBoolean("deleted", false)
            if (deleted) {
                deleteLocal(kind, id)
                // record tombstone? server already has; local delete enough
                continue
            }
            val data = item.getJSONObject("data")
            upsertLocal(kind, id, data, updatedAt)
        }
    }

    private fun deleteLocal(kind: String, id: Long) {
        val table = kind
        db().delete(table, "id=?", arrayOf(id.toString()))
        // cascades? check_ins for habit won't auto via raw delete; handle basic
    }

    private fun upsertLocal(kind: String, id: Long, data: JSONObject, updatedAt: Long) {
        val table = kind
        // check existing
        val existingUpdated = db().query(table, arrayOf("updatedAt"), "id=?", arrayOf(id.toString()), null, null, null).use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        }
        if (existingUpdated > updatedAt) return // local newer, skip
        val values = android.content.ContentValues()
        // map columns from data
        val cursor = db().query(table, null, "1=0", null, null, null, null) // empty to get columns
        val cols = cursor.columnNames
        cursor.close()
        for (col in cols) {
            if (col == "id") { values.put("id", id); continue }
            if (!data.has(col) && !(col == "sortOrder" && data.has("order"))) continue
            val key = if (col == "sortOrder" && !data.has(col) && data.has("order")) "order" else col
            if (!data.has(key)) continue
            val v = data.get(key)
            if (v === JSONObject.NULL) values.putNull(col)
            else when (v) {
                is Int, is Long -> values.put(col, (v as Number).toLong())
                is Double -> values.put(col, v)
                is Boolean -> values.put(col, if (v) 1 else 0)
                else -> values.put(col, v.toString())
            }
        }
        if (!values.containsKey("updatedAt")) values.put("updatedAt", updatedAt)
        // ensure updatedAt
        values.put("updatedAt", updatedAt)
        // insert or replace
        db().insertWithOnConflict(table, null, values, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }
}
