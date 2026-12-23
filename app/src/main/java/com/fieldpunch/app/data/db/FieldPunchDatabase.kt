package com.fieldpunch.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ProjectEntity::class, PunchItemEntity::class, PhotoEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class FieldPunchDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun punchItemDao(): PunchItemDao
    abstract fun photoDao(): PhotoDao

    companion object {
        const val NAME = "fieldpunch.db"

        fun create(context: Context): FieldPunchDatabase =
            Room.databaseBuilder(context.applicationContext, FieldPunchDatabase::class.java, NAME)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()

        fun createInMemory(context: Context): FieldPunchDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, FieldPunchDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }
}
