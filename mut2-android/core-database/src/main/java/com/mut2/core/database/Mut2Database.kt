package com.mut2.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [PostEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class Mut2Database : RoomDatabase() {
    abstract fun feedDao(): FeedDao
}
