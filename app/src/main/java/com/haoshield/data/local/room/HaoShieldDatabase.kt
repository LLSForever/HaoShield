package com.haoshield.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [JournalEntryEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class HaoShieldDatabase : RoomDatabase() {
    abstract fun journalEntryDao(): JournalEntryDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE journal_entries ADD COLUMN title TEXT")
        db.execSQL(
            "ALTER TABLE journal_entries ADD COLUMN updatedAtEpochMillis INTEGER NOT NULL DEFAULT 0",
        )
        db.execSQL(
            "UPDATE journal_entries SET updatedAtEpochMillis = createdAtEpochMillis " +
                "WHERE updatedAtEpochMillis = 0",
        )
    }
}
