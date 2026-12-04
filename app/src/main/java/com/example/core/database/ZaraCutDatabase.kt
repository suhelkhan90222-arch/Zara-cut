package com.example.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class, ProjectVersionEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ZaraCutDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
}
