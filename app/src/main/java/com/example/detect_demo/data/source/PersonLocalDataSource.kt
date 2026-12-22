package com.example.detect_demo.data.source

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.detect_demo.data.model.Person

class PersonLocalDataSource(
    context: Context,
) {
    private val helper = PersonDatabase(context.applicationContext)

    fun exists(number: String): Boolean {
        helper.readableDatabase.query(
            TABLE,
            arrayOf("id"),
            "number = ?",
            arrayOf(number),
            null,
            null,
            null,
        ).use { cursor ->
            return cursor.moveToFirst()
        }
    }

    fun insert(person: Person) {
        val values = ContentValues().apply {
            put("name", person.name)
            put("number", person.number)
            put("photo_path", person.photoPath)
            put("feature", person.feature)
            put("palm_enrolled", if (person.palmEnrolled) 1 else 0)
            put("fingerprint_index", person.fingerprintIndex)
        }
        helper.writableDatabase.insertOrThrow(TABLE, null, values)
    }

    fun delete(number: String) {
        helper.writableDatabase.delete(TABLE, "number = ?", arrayOf(number))
    }

    fun all(): List<Person> {
        val people = ArrayList<Person>()
        helper.readableDatabase.query(
            TABLE,
            arrayOf("name", "number", "photo_path", "feature", "palm_enrolled", "fingerprint_index"),
            null,
            null,
            null,
            null,
            "id",
        ).use { cursor ->
            val name = cursor.getColumnIndexOrThrow("name")
            val number = cursor.getColumnIndexOrThrow("number")
            val photo = cursor.getColumnIndexOrThrow("photo_path")
            val feature = cursor.getColumnIndexOrThrow("feature")
            val palm = cursor.getColumnIndexOrThrow("palm_enrolled")
            val fingerprint = cursor.getColumnIndexOrThrow("fingerprint_index")
            while (cursor.moveToNext()) {
                people.add(
                    Person(
                        name = cursor.getString(name),
                        number = cursor.getString(number),
                        photoPath = cursor.getString(photo),
                        feature = cursor.getBlob(feature),
                        palmEnrolled = cursor.getInt(palm) != 0,
                        fingerprintIndex = cursor.getInt(fingerprint),
                    ),
                )
            }
        }
        return people
    }

    private class PersonDatabase(context: Context) : SQLiteOpenHelper(context, NAME, null, VERSION) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    number TEXT NOT NULL UNIQUE,
                    photo_path TEXT NOT NULL,
                    feature BLOB NOT NULL,
                    palm_enrolled INTEGER NOT NULL DEFAULT 0,
                    fingerprint_index INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE $TABLE ADD COLUMN palm_enrolled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE $TABLE ADD COLUMN fingerprint_index INTEGER NOT NULL DEFAULT 0")
            }
        }
    }

    private companion object {
        const val NAME = "people.db"
        const val VERSION = 2
        const val TABLE = "person"
    }
}
