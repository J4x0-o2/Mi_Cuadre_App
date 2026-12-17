package com.micuadre.app.data.local

import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * FlowTa identifies each income by its trip id and drops repeated ones. A reinstall, a restored copy
 * or Android's own backup can bring an old counter back, and the next trips would repeat ids already
 * sent. Counting on from the current time in seconds is always ahead: no one ends a trip per second.
 */
object TripIds {

    /** The counter only moves forward. Existing trips keep their ids. */
    fun skipUsed(db: SupportSQLiteDatabase, nowMs: Long) {
        // SQLite only has a row here once the table has had one.
        db.execSQL(
            "INSERT INTO sqlite_sequence (name, seq) SELECT 'trips', 0 " +
                "WHERE NOT EXISTS (SELECT 1 FROM sqlite_sequence WHERE name = 'trips')"
        )
        db.execSQL(
            "UPDATE sqlite_sequence SET seq = MAX(seq, ?) WHERE name = 'trips'", arrayOf<Any?>(nowMs / 1_000)
        )
    }

    /** On every open, not only on creation: data restored by Android is never created here. */
    val callback: RoomDatabase.Callback = object : RoomDatabase.Callback() {
        override fun onOpen(db: SupportSQLiteDatabase) = skipUsed(db, System.currentTimeMillis())
    }
}
