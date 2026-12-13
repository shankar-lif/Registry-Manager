package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Centralized 9-module relational SQLite database for Bihar Registry Manager (Sashi & Company).
 * Supports foreign keys, indexed queries, atomic transactions, and explicit schema migrations.
 */
@Database(
    entities = [
        UserEntity::class,
        RegistryApplicationEntity::class,
        BuyerEntity::class,
        SellerEntity::class,
        WitnessEntity::class,
        OcrRecordEntity::class,
        DocumentEntity::class,
        AuditLogEntity::class,
        AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun applicationDao(): RegistryApplicationDao
    abstract fun partyDao(): PartyDao
    abstract fun ocrRecordDao(): OcrRecordDao
    abstract fun documentDao(): DocumentDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        private const val DB_NAME = "sashi_bihar_registry_v1.db"

        @Volatile
        private var INSTANCE: AppDatabase? = null

        // Explicit migration registry ready for future schema versions (v1 -> v2, etc.)
        private val MIGRATIONS: Array<Migration> = arrayOf(
            // Future migrations registered here to preserve production data safely.
        )

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(*MIGRATIONS)
                    .addCallback(object : Callback() {
                        override fun onOpen(db: SupportSQLiteDatabase) {
                            super.onOpen(db)
                            db.execSQL("PRAGMA foreign_keys=ON;")
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
