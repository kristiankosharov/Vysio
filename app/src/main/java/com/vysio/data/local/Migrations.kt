package com.vysio.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Day 17: the search test questions. Notes are kept as they are. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `probes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`question` TEXT NOT NULL, `noteId` INTEGER NOT NULL)"
        )
    }
}
