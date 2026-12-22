package com.example.detect_demo.data.source

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class FingerprintLocalDataSource(
    context: Context,
) {
    private val helper = FingerprintDatabase(context.applicationContext)

    fun indexes(): Set<Int> {
        val used = HashSet<Int>()
        helper.readableDatabase.query(
            TABLE,
            arrayOf("fp_index"),
            null,
            null,
            null,
            null,
            null,
        ).use { cursor ->
            val index = cursor.getColumnIndexOrThrow("fp_index")
            while (cursor.moveToNext()) used.add(cursor.getInt(index))
        }
        return used
    }

    fun remember(index: Int) {
        if (index <= 0) return
        val values = ContentValues().apply { put("fp_index", index) }
        helper.writableDatabase.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun forget(index: Int) {
        if (index <= 0) return
        helper.writableDatabase.delete(TABLE, "fp_index = ?", arrayOf(index.toString()))
    }

    private class FingerprintDatabase(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE (
                    fp_index INTEGER PRIMARY KEY,
                    name TEXT NOT NULL DEFAULT '',
                    number TEXT NOT NULL DEFAULT ''
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE $TABLE ADD COLUMN name TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE $TABLE ADD COLUMN number TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    private companion object {
        const val NAME = "fingerprints.db"
        const val VERSION = 2
        const val TABLE = "fingerprint"
    }
}
