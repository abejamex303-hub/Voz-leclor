package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LectorDocumentEntity::class, ClonedVoiceEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class LectorDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun clonedVoiceDao(): ClonedVoiceDao

    companion object {
        @Volatile
        private var INSTANCE: LectorDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cloned_voices` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `languageTag` TEXT NOT NULL,
                        `ownerType` TEXT NOT NULL,
                        `ownerName` TEXT NOT NULL,
                        `audioFilePath` TEXT NOT NULL,
                        `durationMs` INTEGER NOT NULL,
                        `referenceTranscript` TEXT NOT NULL,
                        `preferredEngine` TEXT NOT NULL,
                        `consentNote` TEXT NOT NULL,
                        `consentGrantedAt` INTEGER NOT NULL,
                        `consentHash` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): LectorDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LectorDatabase::class.java,
                    "lectorvoz.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
