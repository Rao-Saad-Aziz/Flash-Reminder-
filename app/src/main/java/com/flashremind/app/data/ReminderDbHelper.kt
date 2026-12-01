package com.flashremind.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ReminderDbHelper private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_REMINDERS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TITLE TEXT NOT NULL,
                $COL_TRIGGER_AT INTEGER NOT NULL,
                $COL_HOUR INTEGER NOT NULL,
                $COL_MINUTE INTEGER NOT NULL,
                $COL_COLOR INTEGER NOT NULL,
                $COL_SOUND_TYPE TEXT NOT NULL,
                $COL_SOUND_URI TEXT NOT NULL,
                $COL_SOUND_LABEL TEXT NOT NULL,
                $COL_ENABLED INTEGER NOT NULL,
                $COL_VIBRATE INTEGER NOT NULL,
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_LAST_TRIGGERED INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_REMINDERS")
        onCreate(db)
    }

    fun insertReminder(reminder: Reminder): Long {
        val values = toContentValues(reminder)
        return writableDatabase.insert(TABLE_REMINDERS, null, values)
    }

    fun updateReminder(reminder: Reminder): Int {
        val values = toContentValues(reminder)
        return writableDatabase.update(
            TABLE_REMINDERS,
            values,
            "$COL_ID = ?",
            arrayOf(reminder.id.toString())
        )
    }

    fun setReminderEnabled(id: Long, enabled: Boolean, newTriggerAtMillis: Long? = null) {
        val values = ContentValues().apply {
            put(COL_ENABLED, if (enabled) 1 else 0)
            if (newTriggerAtMillis != null) {
                put(COL_TRIGGER_AT, newTriggerAtMillis)
            }
        }
        writableDatabase.update(TABLE_REMINDERS, values, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun markTriggered(id: Long, triggeredAt: Long) {
        val values = ContentValues().apply {
            put(COL_ENABLED, 0)
            put(COL_LAST_TRIGGERED, triggeredAt)
        }
        writableDatabase.update(TABLE_REMINDERS, values, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deleteReminder(id: Long) {
        writableDatabase.delete(TABLE_REMINDERS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun getReminder(id: Long): Reminder? {
        readableDatabase.query(
            TABLE_REMINDERS,
            null,
            "$COL_ID = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) fromCursor(cursor) else null
        }
    }

    fun getAllReminders(): List<Reminder> {
        val list = mutableListOf<Reminder>()
        readableDatabase.query(
            TABLE_REMINDERS,
            null,
            null,
            null,
            null,
            null,
            "$COL_ENABLED DESC, $COL_TRIGGER_AT DESC, $COL_CREATED_AT DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(fromCursor(cursor))
            }
        }
        return list
    }

    fun getEnabledFutureReminders(nowMillis: Long = System.currentTimeMillis()): List<Reminder> {
        val list = mutableListOf<Reminder>()
        readableDatabase.query(
            TABLE_REMINDERS,
            null,
            "$COL_ENABLED = 1 AND $COL_TRIGGER_AT > ?",
            arrayOf(nowMillis.toString()),
            null,
            null,
            "$COL_TRIGGER_AT ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                list.add(fromCursor(cursor))
            }
        }
        return list
    }

    private fun toContentValues(r: Reminder): ContentValues {
        return ContentValues().apply {
            put(COL_TITLE, r.title)
            put(COL_TRIGGER_AT, r.triggerAtMillis)
            put(COL_HOUR, r.hour)
            put(COL_MINUTE, r.minute)
            put(COL_COLOR, r.colorHex)
            put(COL_SOUND_TYPE, r.soundType)
            put(COL_SOUND_URI, r.soundUri)
            put(COL_SOUND_LABEL, r.soundLabel)
            put(COL_ENABLED, if (r.isEnabled) 1 else 0)
            put(COL_VIBRATE, if (r.vibrate) 1 else 0)
            put(COL_CREATED_AT, r.createdAtMillis)
            put(COL_LAST_TRIGGERED, r.lastTriggeredMillis)
        }
    }

    private fun fromCursor(c: Cursor): Reminder {
        return Reminder(
            id = c.getLong(c.getColumnIndexOrThrow(COL_ID)),
            title = c.getString(c.getColumnIndexOrThrow(COL_TITLE)),
            triggerAtMillis = c.getLong(c.getColumnIndexOrThrow(COL_TRIGGER_AT)),
            hour = c.getInt(c.getColumnIndexOrThrow(COL_HOUR)),
            minute = c.getInt(c.getColumnIndexOrThrow(COL_MINUTE)),
            colorHex = c.getInt(c.getColumnIndexOrThrow(COL_COLOR)),
            soundType = c.getString(c.getColumnIndexOrThrow(COL_SOUND_TYPE)),
            soundUri = c.getString(c.getColumnIndexOrThrow(COL_SOUND_URI)),
            soundLabel = c.getString(c.getColumnIndexOrThrow(COL_SOUND_LABEL)),
            isEnabled = c.getInt(c.getColumnIndexOrThrow(COL_ENABLED)) == 1,
            vibrate = c.getInt(c.getColumnIndexOrThrow(COL_VIBRATE)) == 1,
            createdAtMillis = c.getLong(c.getColumnIndexOrThrow(COL_CREATED_AT)),
            lastTriggeredMillis = c.getLong(c.getColumnIndexOrThrow(COL_LAST_TRIGGERED))
        )
    }

    companion object {
        private const val DB_NAME = "flash_remind.db"
        private const val DB_VERSION = 1

        private const val TABLE_REMINDERS = "reminders"
        private const val COL_ID = "id"
        private const val COL_TITLE = "title"
        private const val COL_TRIGGER_AT = "trigger_at"
        private const val COL_HOUR = "hour"
        private const val COL_MINUTE = "minute"
        private const val COL_COLOR = "color"
        private const val COL_SOUND_TYPE = "sound_type"
        private const val COL_SOUND_URI = "sound_uri"
        private const val COL_SOUND_LABEL = "sound_label"
        private const val COL_ENABLED = "enabled"
        private const val COL_VIBRATE = "vibrate"
        private const val COL_CREATED_AT = "created_at"
        private const val COL_LAST_TRIGGERED = "last_triggered"

        @Volatile
        private var instance: ReminderDbHelper? = null

        fun getInstance(context: Context): ReminderDbHelper {
            return instance ?: synchronized(this) {
                instance ?: ReminderDbHelper(context).also { instance = it }
            }
        }
    }
}
