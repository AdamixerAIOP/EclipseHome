package com.adamixeraiop.android.eclipsehome.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedDeviceEntity::class,
        CachedSensorEntity::class,
        CachedRoutineEntity::class,
        CachedRuleEntity::class,
        CachedAdminEntity::class,
        CachedAlertEntity::class,
        CacheMetaEntity::class,
        CachedAiThreadEntity::class,
        CachedActivityLogEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class EclipseCacheDatabase : RoomDatabase() {
    abstract fun cacheDao(): OfflineCacheDao

    companion object {
        @Volatile
        private var INSTANCE: EclipseCacheDatabase? = null

        fun getInstance(context: Context): EclipseCacheDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EclipseCacheDatabase::class.java,
                    "eclipse_home_cache.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
