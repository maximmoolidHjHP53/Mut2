package com.mut2.core.database

import android.content.Context
import androidx.room.Room

object CacheWipe {
    /** Clears every cached table (feed, messages, and so on) without deleting the database file. */
    fun clearDatabase(context: Context) {
        val db = Room.databaseBuilder(context, Mut2Database::class.java, "mut2.db").build()
        try {
            db.clearAllTables()
        } finally {
            db.close()
        }
    }
}
